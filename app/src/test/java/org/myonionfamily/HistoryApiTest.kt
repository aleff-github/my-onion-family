// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.myonionfamily.data.remote.OnionooApi
import org.myonionfamily.model.*

class HistoryApiTest {
    private val fp = "A".repeat(40)
    private fun body(graph: String = """{"first":"2026-01-01 00:00:00","last":"2026-01-01 02:00:00","interval":3600,"factor":0,"values":[0,null,999]}""") =
        """{"version":"8.0","relays_published":"2026-01-01 03:00:00","relays":[{"fingerprint":"$fp","read_history":{"1_month":$graph}}]}"""
    @Test fun historyUsesHashedLookupAllPeriodsAndConditionalRevalidation() = runBlocking {
        MockWebServer().use { server ->
            val api = OnionooApi(OkHttpClient(), server.url("/"))
            HistoryEndpoint.entries.forEach { endpoint ->
                server.enqueue(MockResponse().setBody(body()))
                val result = api.history(fp.lowercase(), endpoint, revalidate = true)
                assertEquals(fp, result.fingerprint)
                assertEquals(listOf(0.0, null, 0.0), result.relay!!.read["1_month"]!!.points().map { it.value })
                val request = server.takeRequest(); val url = request.requestUrl!!
                assertEquals("/${endpoint.path}", url.encodedPath)
                assertEquals("relay", url.queryParameter("type"))
                assertEquals(RelayIdentity.lookupHash(fp), url.queryParameter("lookup"))
                assertNull(url.queryParameter("fields"))
                assertEquals("max-age=0", request.getHeader("Cache-Control"))
            }
        }
    }
    @Test fun invalidTruncatedAndUnexpectedHistoryNeverBecomeAValidSnapshot() = runBlocking {
        MockWebServer().use { server ->
            val api = OnionooApi(OkHttpClient(), server.url("/"))
            listOf("{", body().replace(fp, "B".repeat(40)), body().replace("8.0", "9.0"),
                body().replace("\"relays\":", "\"relays_truncated\":1,\"relays\":"),
                body().replace("02:00:00", "03:00:00"), body().replace("\"factor\":0", "\"factor\":-1"),
                " ".repeat(4_194_305)).forEach {
                server.enqueue(MockResponse().setBody(it))
                assertSuspendThrows(IOException::class.java) { api.history(fp, HistoryEndpoint.BANDWIDTH) }
            }
            server.enqueue(MockResponse().setResponseCode(503))
            assertSuspendThrows(IOException::class.java) { api.history(fp, HistoryEndpoint.UPTIME) }
        }
    }
    @Test fun absentRelayIsMissingDataNotZero() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""{"version":"8.0","relays_published":"2026-01-01 00:00:00","relays":[]}"""))
            val result = OnionooApi(OkHttpClient(), server.url("/")).history(fp, HistoryEndpoint.UPTIME)
            assertNull(result.relay)
            assertNull(result.graph(HistoryMetric.UPTIME, HistoryPeriod.MONTH))
        }
    }
    /** Explicitly opt-in local integration check; never runs during the deterministic suite. */
    @Test fun liveOnionooDetailsAndAllHistoryEndpoints() = runBlocking {
        assumeTrue(System.getenv("ONIONOO_LIVE_TEST") == "1")
        val client = OkHttpClient.Builder().callTimeout(45, TimeUnit.SECONDS).followRedirects(false).build()
        try {
            val api = OnionooApi(client)
            val publicRelay = api.search("00045153816F644E78AD61BD2EDEFC7DA28587A4").relays.single()
            assertNotNull(publicRelay.published)
            assertNotNull(publicRelay.lastRestarted)
            HistoryEndpoint.entries.forEach { endpoint ->
                val result = api.history(publicRelay.fingerprint, endpoint)
                result.validate(); assertNotNull(result.relay)
                val metrics = HistoryMetric.entries.filter { it.endpoint == endpoint }
                assertTrue(metrics.any { result.graph(it, HistoryPeriod.MONTH) != null })
                metrics.forEach { metric -> result.relay!!.series(metric).values.forEach { graph ->
                    assertEquals(graph.values.size, graph.points().size)
                    summarize(graph, metric.bandwidth)
                } }
                println("LIVE ${endpoint.path}: ${result.published}, ${metrics.sumOf { result.relay!!.series(it).size }} series validated")
            }
        } finally { client.dispatcher.executorService.shutdown(); client.connectionPool.evictAll() }
    }
}
