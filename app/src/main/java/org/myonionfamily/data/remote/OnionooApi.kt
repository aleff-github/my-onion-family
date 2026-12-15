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
import kotlinx.serialization.SerializationException

fun onionooClient(cacheDirectory: File): OkHttpClient = OkHttpClient.Builder()
    .cache(Cache(File(cacheDirectory, "onionoo"), 8L * 1024 * 1024))
    .callTimeout(30, TimeUnit.SECONDS).followRedirects(false).build()

class OnionooApi(
    private val client: OkHttpClient,
    private val base: HttpUrl = "https://onionoo.torproject.org/".toHttpUrl()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private fun details(vararg parameters: Pair<String, String>): RelayResponse {
        val url = base.newBuilder().addPathSegment("details")
            .addQueryParameter("type", "relay")
            .addQueryParameter("fields", "fingerprint,nickname,running,flags,consensus_weight,version,or_addresses,recommended_version")
        parameters.forEach { (key, value) -> url.addQueryParameter(key, value) }
        client.newCall(Request.Builder().url(url.build()).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP " + response.code)
            val source = response.body?.source() ?: throw IOException("Empty body")
            if (source.request(4_194_305L)) throw IOException("Response too large")
            try {
                val result = json.decodeFromString<RelayResponse>(source.readUtf8())
                if (!Regex("8\\.[0-9]+").matches(result.version)) throw IOException("Unsupported protocol")
                if (sourceInstant(result.published) == null) throw IOException("Invalid source timestamp")
                if (result.skipped != 0 || result.truncated < 0) throw IOException("Incomplete response")
                return result.copy(relays = mergeRelays(emptyList(), result.relays.map {
                    require(RelayIdentity.validNickname(it.nickname))
                    require(it.consensusWeight == null || it.consensusWeight >= 0)
                    it.copy(published = result.published)
                }))
            } catch (e: SerializationException) {
                throw IOException("Malformed response", e)
            } catch (e: IllegalArgumentException) {
                throw IOException("Invalid relay data", e)
            }
        }
    }

    fun search(query: String): RelayResponse {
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
    fun family(relay: Relay): List<Relay> {
        val fingerprint = requireNotNull(RelayIdentity.fingerprint(relay.fingerprint))
        val result = details("family" to fingerprint)
        if (result.relays.none { it.fingerprint == fingerprint } || result.truncated > 0)
            throw IOException("Incomplete family")
        return result.relays
    }

    fun refresh(nodes: List<Relay>): List<Relay> = mergeRelays(emptyList(), nodes).chunked(50).flatMap { batch ->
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
