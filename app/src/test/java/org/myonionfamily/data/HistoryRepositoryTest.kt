// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data

import java.io.IOException
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.myonionfamily.data.local.HistoryStorage
import org.myonionfamily.model.*

class HistoryRepositoryTest {
    private val fp = "A".repeat(40)
    private var time = 10_000_000L
    private fun snapshot(endpoint: HistoryEndpoint) = HistorySnapshot(endpoint, fp, "2026-01-01 00:00:00", time, RelayHistory(fp))
    private class Store : HistoryStorage {
        val data = mutableMapOf<HistoryEndpoint, HistorySnapshot>()
        var fail = false
        override fun load(fingerprint: String, endpoint: HistoryEndpoint) = data[endpoint]
        override fun save(snapshot: HistorySnapshot) { if (fail) throw IOException(); data[snapshot.endpoint] = snapshot }
    }
    @Test fun concurrentAndRepeatedLoadsSharePersistedFreshCache() = runBlocking {
        val store = Store(); var requests = 0
        val fetch: suspend (String, HistoryEndpoint, Boolean) -> HistorySnapshot = { _: String, endpoint: HistoryEndpoint, _: Boolean -> requests++; snapshot(endpoint) }
        val repository = HistoryRepository(store, fetch) { time }
        coroutineScope { (1..5).map { async { repository.load(fp) } }.awaitAll() }
        assertEquals(3, requests)
        HistoryRepository(store, fetch) { time }.load(fp)
        assertEquals(3, requests)
        time += 3_600_000
        repository.load(fp)
        assertEquals(6, requests)
    }
    @Test fun partialFailureRetainsCachedEndpointAndBacksOffButForceRetries() = runBlocking {
        val store = Store(); HistoryEndpoint.entries.forEach { store.save(snapshot(it).copy(fetchedAt = 0)) }
        var requests = 0
        val repository = HistoryRepository(store, { _, endpoint, _ ->
            requests++; if (endpoint == HistoryEndpoint.WEIGHTS) throw IOException()
            snapshot(endpoint)
        }) { time }
        val first = repository.load(fp)
        assertEquals(setOf(HistoryEndpoint.WEIGHTS), first.failed)
        assertEquals(0L, first.snapshots[HistoryEndpoint.WEIGHTS]!!.fetchedAt)
        assertEquals(3, first.snapshots.size)
        repository.load(fp); assertEquals(3, requests)
        repository.load(fp, force = true); assertEquals(6, requests)
        time += 60_000; repository.load(fp); assertEquals(7, requests)
    }
    @Test fun cacheWriteFailureDoesNotHideFreshData() = runBlocking {
        val store = Store().apply { fail = true }
        val result = HistoryRepository(store, { _, e, _ -> snapshot(e) }) { time }.load(fp)
        assertTrue(result.storageFailure); assertEquals(3, result.snapshots.size); assertTrue(result.failed.isEmpty())
    }
    @Test fun olderSourceCannotReplaceNewerPersistedHistory() = runBlocking {
        val store = Store(); HistoryEndpoint.entries.forEach { store.save(snapshot(it)) }
        var requests = 0
        time += 3_600_000
        val repository = HistoryRepository(store, { _, e, _ -> requests++; snapshot(e).copy(published = "2025-01-01 00:00:00") }) { time }
        val result = repository.load(fp, force = true)
        assertTrue(result.snapshots.values.all { it.published == "2026-01-01 00:00:00" })
        repeat(5) { repository.load(fp) }
        assertEquals(3, requests)
        assertTrue(store.data.values.all { it.fetchedAt == time })
    }
    @Test fun cancellationIsNotReportedAsNetworkFailure() = runBlocking {
        val repository = HistoryRepository(Store(), { _, _, _ -> throw CancellationException() })
        try { repository.load(fp); fail("Expected cancellation") } catch (_: CancellationException) { }
        Unit
    }
}
