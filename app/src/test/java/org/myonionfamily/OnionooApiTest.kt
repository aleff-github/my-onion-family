// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Rule
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.myonionfamily.data.remote.OnionooApi
import org.myonionfamily.model.*

class OnionooApiTest {
    @get:Rule val folder = TemporaryFolder()
    private val fp = "A".repeat(40)
    private val other = "B".repeat(40)
    private val published = "2026-01-01 01:00:00"
    private fun relay(id: String = fp) = """{"fingerprint":"$id","nickname":"Test","running":true}"""
    private fun response(nodes: String = relay(), extra: String = "") =
        """{"version":"8.3","relays_published":"$published","relays":[$nodes]$extra}"""
    private fun withApi(block: suspend (MockWebServer, OnionooApi) -> Unit) = runBlocking {
        MockWebServer().use { server -> block(server, OnionooApi(
            OkHttpClient.Builder().callTimeout(2, TimeUnit.SECONDS).followRedirects(false).build(), server.url("/"))) }
    }

    @Test fun nicknameSearchIsBoundedAndOnlyRequestsPublicRelays() = withApi { server, api ->
        server.enqueue(MockResponse().setBody(response(extra = ",\"relays_truncated\":3")))
        assertEquals(3, api.search(" Test ").truncated)
        val url = server.takeRequest().requestUrl!!
        assertEquals("/details", url.encodedPath)
        assertEquals("relay", url.queryParameter("type"))
        assertEquals("50", url.queryParameter("limit"))
        assertEquals("Test", url.queryParameter("search"))
    }

    @Test fun extendedDetailsRemainOptionalAndRejectInvalidData() = withApi { server, api ->
        val extended = relay().dropLast(1) + ""","last_restarted":"2026-01-01 00:00:00","advertised_bandwidth":100,"observed_bandwidth":200,"measured":true,"effective_family":["${other.lowercase()}","$other"]}"""
        server.enqueue(MockResponse().setBody(response(extended)))
        val result = api.search(fp).relays.single()
        assertEquals(100L, result.advertisedBandwidth); assertEquals(200L, result.observedBandwidth)
        assertEquals(listOf(other), result.effectiveFamily); assertEquals(true, result.measured)
        listOf(extended.replace(":100", ":-1"), extended.replace(":200", ":-1"),
            extended.replace("2026-01-01 00:00:00", "bad"), extended.replace(other.lowercase(), "bad")).forEach { invalid ->
            server.enqueue(MockResponse().setBody(response(invalid)))
            assertSuspendThrows(IOException::class.java) { api.search(fp) }
        }
    }

    @Test fun invalidInputNeverMakesARequest() = withApi { server, api ->
        listOf("", "name with spaces", "a".repeat(39), "host:foo", "../details").forEach {
            assertSuspendThrows(IllegalArgumentException::class.java) { api.search(it) }
        }
        assertEquals(0, server.requestCount)
    }

    @Test fun optionalFieldsAndDuplicateResultsAreSafe() = withApi { server, api ->
        server.enqueue(MockResponse().setBody(response("""{"fingerprint":"${fp.lowercase()}","nickname":"Test"},${relay()}""")))
        val result = api.search("Test")
        assertEquals(1, result.relays.size)
        assertEquals(fp, result.relays.single().fingerprint)
        assertEquals(published, result.relays.single().published)
    }

    @Test fun malformedProtocolIdentityTimestampAndIncompleteResultsAreRejected() = withApi { server, api ->
        val invalid = listOf("{", "{}", response().replace("8.3", "9.0"),
            response().replace(fp, "bad"), response().replace(published, "2026-02-30 01:00:00"),
            response().replace("\"relays_published\":\"$published\",", ""),
            response(extra = ",\"relays_skipped\":1"), response(extra = ",\"relays_truncated\":-1"))
        invalid.forEach { body ->
            server.enqueue(MockResponse().setBody(body))
            assertSuspendThrows(IOException::class.java) { api.search("Test") }
        }
    }

    @Test fun failuresAndRedirectsAreNotTreatedAsRelayData() = withApi { server, api ->
        listOf(301, 400, 404, 429, 500, 503).forEach { code ->
            server.enqueue(MockResponse().setResponseCode(code).addHeader("Location", server.url("/elsewhere")))
            assertSuspendThrows(IOException::class.java) { api.search(fp) }
        }
        assertEquals(6, server.requestCount)
    }

    @Test fun oversizedResponseIsRejected() = withApi { server, api ->
        server.enqueue(MockResponse().setBody(" ".repeat(4_194_305)))
        assertSuspendThrows(IOException::class.java) { api.search(fp) }
    }

    @Test fun fullFingerprintLookupCannotReturnAnotherRelayOrPartialData() = withApi { server, api ->
        listOf(response(relay(other)), response(extra = ",\"relays_truncated\":1")).forEach { body ->
            server.enqueue(MockResponse().setBody(body))
            assertSuspendThrows(IOException::class.java) { api.search(fp) }
        }
    }

    @Test fun familyUsesPublicIdentityAndImportsOnlyTheReturnedMutualSnapshot() = withApi { server, api ->
        server.enqueue(MockResponse().setBody(response("${relay()},${relay(other)}")))
        val result = api.family(Relay(fp.lowercase(), "Test"))
        assertEquals(listOf(fp, other), result.map { it.fingerprint })
        assertEquals(fp, server.takeRequest().requestUrl!!.queryParameter("family"))
    }

    @Test fun singletonFamilyWorksButMissingSeedAndTruncationFail() = withApi { server, api ->
        server.enqueue(MockResponse().setBody(response()))
        assertEquals(1, api.family(Relay(fp, "Test")).size)
        listOf(response(relay(other)), response(extra = ",\"relays_truncated\":1")).forEach { body ->
            server.enqueue(MockResponse().setBody(body))
            assertSuspendThrows(IOException::class.java) { api.family(Relay(fp, "Test")) }
        }
    }

    @Test fun refreshRejectsTruncationInsteadOfClearingCachedMetrics() = withApi { server, api ->
        server.enqueue(MockResponse().setBody(response("", ",\"relays_truncated\":1")))
        assertSuspendThrows(IOException::class.java) { api.refresh(listOf(Relay(fp, "Test", true))) }; Unit
    }

    @Test fun refreshUsesHashedBatchesAndMissingRelaysBecomeUnknown() = withApi { server, api ->
        val nodes = (1..51).map { Relay(it.toString(16).padStart(40, '0').uppercase(), "Test", true) }
        repeat(2) { server.enqueue(MockResponse().setBody(response(""))) }
        val updated = api.refresh(nodes)
        assertEquals(51, updated.size)
        assertTrue(updated.all { it.running == null && it.consensusWeight == null && it.published == published })
        val first = server.takeRequest().requestUrl!!.queryParameter("lookup")!!.split(',')
        assertEquals(nodes.take(50).map { RelayIdentity.lookupHash(it.fingerprint) }, first)
        assertEquals(RelayIdentity.lookupHash(nodes.last().fingerprint),
            server.takeRequest().requestUrl!!.queryParameter("lookup"))
    }

    @Test fun olderHttpSnapshotDoesNotReplaceNewerSavedData() = withApi { server, api ->
        val saved = Relay(fp, "Test", true, consensusWeight = 123, published = "2026-01-02 01:00:00")
        server.enqueue(MockResponse().setBody(response("")))
        assertEquals(listOf(saved), api.refresh(listOf(saved)))
    }

    @Test fun conditionalHttpCachingReusesTheBodyOn304() = runBlocking {
        Cache(folder.newFolder(), 1024 * 1024).use { cache ->
            MockWebServer().use { server ->
                val api = OnionooApi(OkHttpClient.Builder().cache(cache).build(), server.url("/"))
                server.enqueue(MockResponse().setBody(response()).addHeader("Cache-Control", "max-age=0")
                    .addHeader("Last-Modified", "Thu, 01 Jan 2026 01:00:00 GMT"))
                server.enqueue(MockResponse().setResponseCode(304))
                assertEquals(api.search(fp), api.search(fp))
                server.takeRequest()
                assertEquals("Thu, 01 Jan 2026 01:00:00 GMT", server.takeRequest().getHeader("If-Modified-Since"))
            }
        }
    }
}
