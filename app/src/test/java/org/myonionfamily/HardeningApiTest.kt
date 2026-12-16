// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import okio.GzipSink
import okio.buffer
import org.junit.Assert.*
import org.junit.Test
import org.myonionfamily.data.remote.OnionooApi

class HardeningApiTest {
    private val fp = "A".repeat(40)
    private val relay = """{"fingerprint":"$fp","nickname":"Test"}"""
    private fun response(extra: String = "") =
        """{"version":"8.0","relays_published":"2026-01-01 01:00:00","relays":[$relay]$extra}"""

    @Test fun cancellingHeadersAndBodyCancelsTheCallAndReleasesDispatcher() = runBlocking {
        for (headers in listOf(true, false)) MockWebServer().use { server ->
            var cancelled = false
            val client = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS)
                .eventListener(object : EventListener() {
                    override fun canceled(call: Call) { cancelled = true }
                }).build()
            try {
                server.enqueue(if (headers) MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE)
                    else MockResponse().setBody(response()).setBodyDelay(5, TimeUnit.SECONDS))
                val request = async(start = CoroutineStart.UNDISPATCHED) { OnionooApi(client, server.url("/")).search(fp) }
                assertNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                if (!headers) delay(100) // Let onResponse start its body read.
                val start = System.nanoTime()
                withTimeout(2000) {
                    request.cancelAndJoin()
                    while (client.dispatcher.runningCallsCount() != 0) delay(10)
                }
                assertTrue(cancelled)
                assertTrue(request.isCancelled)
                println("CANCEL headers=$headers release_ms=${(System.nanoTime() - start) / 1_000_000}")
            } finally { client.dispatcher.executorService.shutdown(); client.connectionPool.evictAll() }
        }
    }

    @Test fun malformedEncodingNestingAndOversizedDisplayFieldsAreRejected() = runBlocking {
        MockWebServer().use { server ->
            val api = OnionooApi(OkHttpClient(), server.url("/"))
            val malformed = Buffer().writeUtf8(response().dropLast(1) + ",\"future\":\"")
                .writeByte(0xc3).writeByte(0x28).writeUtf8("\"}")
            server.enqueue(MockResponse().setBody(malformed))
            assertSuspendThrows(IOException::class.java) { api.search(fp) }
            val cases = listOf(response(",\"future\":" + "[".repeat(1000) + "0" + "]".repeat(1000)),
                response().replace("\"nickname\":\"Test\"", "\"nickname\":\"Test\",\"version\":\"${"x".repeat(129)}\""),
                response().replace("\"nickname\":\"Test\"", "\"nickname\":\"Test\",\"flags\":[\"bad\\nflag\"]"))
            for (text in cases) {
                server.enqueue(MockResponse().setBody(text))
                assertSuspendThrows(IOException::class.java) { api.search(fp) }
            }
        }
    }

    @Test fun gzipLimitAppliesToExpandedBytesAndUnknownFieldsStillWork() = runBlocking {
        MockWebServer().use { server ->
            val api = OnionooApi(OkHttpClient(), server.url("/"))
            val compressed = Buffer()
            GzipSink(compressed).buffer().use { it.writeUtf8(" ".repeat(4_194_305)) }
            assertTrue(compressed.size < 10_000)
            server.enqueue(MockResponse().setHeader("Content-Encoding", "gzip").setBody(compressed))
            assertSuspendThrows(IOException::class.java) { api.search(fp) }
            server.enqueue(MockResponse().setBody(response(",\"future\":{\"nested\":[1,null,\"[}\\\"\"]}")))
            assertEquals(fp, api.search(fp).relays.single().fingerprint)
        }
    }
}
