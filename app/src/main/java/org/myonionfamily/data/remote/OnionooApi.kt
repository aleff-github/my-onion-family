// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data.remote

import org.myonionfamily.model.*
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class OnionooApi(
    private val client: OkHttpClient,
    private val base: HttpUrl = "https://onionoo.torproject.org/".toHttpUrl()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private fun details(vararg parameters: Pair<String, String>): RelayResponse {
        val url = base.newBuilder().addPathSegment("details")
            .addQueryParameter("type", "relay")
            .addQueryParameter("fields", "fingerprint,nickname,running,flags,consensus_weight,version,or_addresses,effective_family,recommended_version")
        parameters.forEach { (key, value) -> url.addQueryParameter(key, value) }
        client.newCall(Request.Builder().url(url.build()).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP " + response.code)
            val source = response.body?.source() ?: throw IOException("Empty body")
            if (source.request(4_194_305L)) throw IOException("Response too large")
            val result = json.decodeFromString<RelayResponse>(source.readUtf8())
            if (result.version.substringBefore('.') != "8") throw IOException("Unsupported protocol")
            return result.copy(relays = result.relays.map {
                it.copy(fingerprint = requireNotNull(RelayIdentity.fingerprint(it.fingerprint)),
                    published = result.published)
            })
        }
    }

    fun search(query: String): RelayResponse {
        val fp = RelayIdentity.fingerprint(query)
        return if (fp != null) details("lookup" to RelayIdentity.lookupHash(fp))
        else {
            require(RelayIdentity.validNickname(query))
            details("search" to query.trim(), "limit" to "50")
        }
    }

    // Only call for a confirmed public relay returned by Onionoo.
    fun family(relay: Relay): List<Relay> {
        val result = details("family" to requireNotNull(RelayIdentity.fingerprint(relay.fingerprint)))
        if (result.relays.none { it.fingerprint == relay.fingerprint } || result.truncated > 0)
            throw IOException("Incomplete family")
        return result.relays
    }

    fun refresh(nodes: List<Relay>): List<Relay> = nodes.chunked(50).flatMap { batch ->
        val response = details("lookup" to batch.joinToString(",") { RelayIdentity.lookupHash(it.fingerprint) })
        val found = response.relays.associateBy { it.fingerprint }
        batch.map { found[it.fingerprint] ?: Relay(fingerprint = it.fingerprint, nickname = it.nickname, published = response.published) }
    }
}
