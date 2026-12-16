// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data

import java.io.IOException
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import kotlinx.coroutines.runBlocking
import org.myonionfamily.assertSuspendThrows
import org.junit.Test
import org.myonionfamily.data.local.RelayStorage
import org.myonionfamily.data.remote.OnionooApi
import org.myonionfamily.model.Relay

class RelayRepositoryTest {
    private val relay = Relay("A".repeat(40), "Test", true, consensusWeight = 123)
    private class MemoryStore(var saved: List<Relay> = emptyList()) : RelayStorage {
        var failLoad = false
        var failSave = false
        var writes = 0
        override fun load(): List<Relay> { if (failLoad) throw IOException(); return saved }
        override fun save(nodes: List<Relay>) { if (failSave) throw IOException(); writes++; saved = nodes }
    }
    private fun repository(store: RelayStorage) = RelayRepository(store, OnionooApi(OkHttpClient()))

    @Test fun unchangedImportsDoNotRewriteTheWatchlist() {
        val store = MemoryStore(listOf(relay))
        val repo = repository(store)
        repo.load()
        repeat(20) { repo.add(listOf(relay)) }
        assertEquals(0, store.writes)
        repo.add(listOf(relay.copy(nickname = "Updated")))
        assertEquals(1, store.writes)
    }

    @Test fun familyImportDeduplicatesAndSurvivesRestartThenRemoval() = runBlocking {
        val store = MemoryStore(listOf(relay))
        val repo = repository(store)
        repo.load()
        assertEquals(1, repo.add(listOf(relay.copy(fingerprint = relay.fingerprint.lowercase()), relay)).size)
        val restarted = repository(store)
        assertEquals(listOf(relay), restarted.load())
        assertTrue(restarted.remove(relay.copy(fingerprint = relay.fingerprint.lowercase())).isEmpty())
        assertTrue(repository(store).load().isEmpty())
    }

    @Test fun failedSaveDoesNotChangeTheSnapshotOrDiskAndCanBeRetried() = runBlocking {
        val store = MemoryStore(listOf(relay))
        val repo = repository(store)
        repo.load()
        store.failSave = true
        assertSuspendThrows(StorageException::class.java) { repo.remove(relay) }
        assertEquals(listOf(relay), store.saved)
        store.failSave = false
        assertEquals(listOf(relay), repo.add(emptyList()))
        assertTrue(repo.remove(relay).isEmpty())
    }

    @Test fun failedLoadCannotBeOverwrittenAndCanBeRetried() = runBlocking {
        val store = MemoryStore(listOf(relay)).apply { failLoad = true }
        val repo = repository(store)
        assertSuspendThrows(StorageException::class.java) { repo.load() }
        assertSuspendThrows(IllegalStateException::class.java) { repo.add(emptyList()) }
        assertEquals(listOf(relay), store.saved)
        store.failLoad = false
        assertEquals(listOf(relay), repo.load())
    }

    @Test fun failureInLaterRefreshBatchPreservesTheEntireSnapshot() = runBlocking {
        MockWebServer().use { server ->
            val nodes = (1..51).map { relay.copy(fingerprint = it.toString(16).padStart(40, '0').uppercase()) }
            val store = MemoryStore(nodes)
            val repo = RelayRepository(store, OnionooApi(OkHttpClient(), server.url("/")))
            repo.load()
            server.enqueue(MockResponse().setBody("""{"version":"8.3","relays_published":"2026-01-01 01:00:00","relays":[]}"""))
            server.enqueue(MockResponse().setResponseCode(503))
            assertSuspendThrows(IOException::class.java) { repo.refresh() }
            assertEquals(nodes, store.saved)
            assertEquals(nodes, repo.add(emptyList()))
        }
    }
}
