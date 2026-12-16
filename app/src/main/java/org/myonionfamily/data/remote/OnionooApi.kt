// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data.remote

import org.myonionfamily.model.*
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Cache
import okhttp3.Request
import java.io.IOException
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import org.myonionfamily.data.readBoundedJson

fun onionooClient(cacheDirectory: File): OkHttpClient = OkHttpClient.Builder()
    .cache(Cache(File(cacheDirectory, "onionoo"), 8L * 1024 * 1024))
    .callTimeout(30, TimeUnit.SECONDS).followRedirects(false).followSslRedirects(false)
    .retryOnConnectionFailure(false).build()

class OnionooApi(
    private val client: OkHttpClient,
    private val base: HttpUrl = "https://onionoo.torproject.org/".toHttpUrl()
) : RelayGateway {
    private val json = Json { ignoreUnknownKeys = true }
    private val protocol = Regex("8\\.[0-9]+")

    /** The callback owns/closes the response; cancellation immediately cancels the socket call. */
    private suspend fun <T> readJson(request: Request, decode: (String) -> T): T = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { continuation.resumeWith(Result.failure(e)) }
            override fun onResponse(call: Call, response: Response) {
                val result = runCatching {
                    response.use {
                        if (!it.isSuccessful) throw IOException("HTTP " + it.code)
                        val body = it.body ?: throw IOException("Empty response")
                        val text = body.byteStream().readBoundedJson()
                        if (!continuation.isActive) throw IOException("Request cancelled")
                        decode(text)
                    }
                }
                continuation.resumeWith(result)
            }
        })
    }
    private suspend fun details(vararg parameters: Pair<String, String>): RelayResponse {
        val url = base.newBuilder().addPathSegment("details")
            .addQueryParameter("type", "relay")
            .addQueryParameter("fields", "fingerprint,nickname,running,flags,consensus_weight,version,or_addresses,recommended_version,last_restarted,advertised_bandwidth,observed_bandwidth,effective_family,measured")
        parameters.forEach { (key, value) -> url.addQueryParameter(key, value) }
        return readJson(Request.Builder().url(url.build()).build()) { text ->
            try {
                val result = json.decodeFromString<RelayResponse>(text)
                if (!protocol.matches(result.version)) throw IOException("Unsupported protocol")
                if (sourceInstant(result.published) == null) throw IOException("Invalid source timestamp")
                if (result.skipped != 0 || result.truncated < 0) throw IOException("Incomplete response")
                result.copy(relays = mergeRelays(emptyList(), result.relays.map {
                    it.validate()
                    it.copy(published = result.published,
                        effectiveFamily = it.effectiveFamily?.map { member -> requireNotNull(RelayIdentity.fingerprint(member)) }?.distinct())
                }))
            } catch (e: IllegalArgumentException) {
                throw IOException("Invalid relay data", e)
            }
        }
    }

    suspend fun history(fingerprint: String, endpoint: HistoryEndpoint, revalidate: Boolean = false): HistorySnapshot {
        val fp = requireNotNull(RelayIdentity.fingerprint(fingerprint))
        val url = base.newBuilder().addPathSegment(endpoint.path).addQueryParameter("type", "relay")
            .addQueryParameter("lookup", RelayIdentity.lookupHash(fp)).build()
        val request = Request.Builder().url(url).apply {
            if (revalidate) cacheControl(okhttp3.CacheControl.Builder().maxAge(0, TimeUnit.SECONDS).build())
        }.build()
        return readJson(request) { text ->
            try {
                val result = json.decodeFromString<HistoryResponse>(text)
                require(protocol.matches(result.version))
                require(result.truncated == 0 && result.skipped == 0 && result.relays.size <= 1)
                val relay = result.relays.singleOrNull()?.let {
                    it.copy(fingerprint = requireNotNull(RelayIdentity.fingerprint(it.fingerprint)))
                }
                HistorySnapshot(endpoint, fp, result.published, System.currentTimeMillis(), relay).also { it.validate() }
            } catch (e: IllegalArgumentException) { throw IOException("Invalid history", e) }
        }
    }

    override suspend fun search(query: String): RelayResponse {
        val fp = RelayIdentity.fingerprint(query)
        return if (fp != null) details("lookup" to RelayIdentity.lookupHash(fp)).also { result ->
            if (result.truncated != 0 || result.relays.any { it.fingerprint != fp })
                throw IOException("Invalid lookup response")
        }
        else {
            require(RelayIdentity.validNickname(query))
            details("search" to query.trim(), "limit" to "50")
        }
    }

    // Only call for a confirmed public relay returned by Onionoo.
    override suspend fun family(relay: Relay): List<Relay> {
        val fingerprint = requireNotNull(RelayIdentity.fingerprint(relay.fingerprint))
        val result = details("family" to fingerprint)
        if (result.relays.none { it.fingerprint == fingerprint } || result.truncated > 0)
            throw IOException("Incomplete family")
        return result.relays
    }

    override suspend fun refresh(nodes: List<Relay>): List<Relay> = mergeRelays(emptyList(), nodes).chunked(50).flatMap { batch ->
        val response = details("lookup" to batch.joinToString(",") { RelayIdentity.lookupHash(it.fingerprint) })
        if (response.truncated != 0 || response.relays.any { result -> batch.none { it.fingerprint == result.fingerprint } })
            throw IOException("Incomplete or unexpected lookup response")
        val found = response.relays.associateBy { it.fingerprint }
        batch.map { previous ->
            // A cached HTTP response must not roll a newer local snapshot backwards.
            if (sourceInstant(previous.published)?.isAfter(sourceInstant(response.published)) == true) previous
            else found[previous.fingerprint] ?: Relay(fingerprint = previous.fingerprint,
                nickname = previous.nickname, published = response.published)
        }
    }
}
