// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import org.junit.Assert.*
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.myonionfamily.model.*
import org.myonionfamily.data.remote.OnionooApi
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer

class RelayTest {
    private val fp = "0000000000000000000000000000000000000000"
    @Test fun binaryIdentityHash() = runBlocking {
        assertEquals("6768033E216468247BD031A0A2D9876D79818F8F", RelayIdentity.lookupHash(fp))
        assertNull(RelayIdentity.fingerprint("bad"))
    }
    @Test fun mergeDeduplicates() = runBlocking {
        val old = Relay(fp, "old")
        assertEquals(listOf(Relay(fp, "new")), mergeRelays(listOf(old), listOf(Relay(fp, "new"))))
    }
    @Test fun duplicateImportsNormalizeIdentityAndKeepTheNewestSnapshot() = runBlocking {
        val fresh = Relay("A".repeat(40), "Fresh", true, published = "2026-01-02 01:00:00")
        val stale = fresh.copy(fingerprint = "a".repeat(40), nickname = "Old", published = "2026-01-01 01:00:00")
        assertEquals(listOf(fresh), mergeRelays(listOf(fresh), listOf(stale)))
        assertEquals(listOf(fresh), mergeRelays(listOf(stale), listOf(fresh)))
        assertEquals(listOf(fresh), mergeRelays(listOf(fresh), listOf(stale.copy(published = null))))
    }
    @Test fun searchHashesAndParses() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""{"version":"8.3","relays_published":"2026-01-01 01:00:00","relays":[{"fingerprint":"$fp","nickname":"Test","running":true,"future_field":1}]}"""))
            val api = OnionooApi(OkHttpClient(), server.url("/"))
            val result = api.search(fp)
            assertEquals(true, result.relays.single().running)
            assertEquals(RelayIdentity.lookupHash(fp), server.takeRequest().requestUrl?.queryParameter("lookup"))
        }
    }
    @Test fun missingRelayIsUnknown() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""{"version":"8.3","relays":[],"relays_published":"2026-01-01 01:00:00"}"""))
            val api = OnionooApi(OkHttpClient(), server.url("/"))
            assertNull(api.refresh(listOf(Relay(fp, "Test", true))).single().running)
        }
    }
}
