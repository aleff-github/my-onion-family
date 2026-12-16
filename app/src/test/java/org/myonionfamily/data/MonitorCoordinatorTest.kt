// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data

import androidx.datastore.core.DataStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test
import org.myonionfamily.data.local.RelayStorage
import org.myonionfamily.data.remote.RelayGateway
import org.myonionfamily.model.*
import java.io.IOException
import java.time.Instant

class MonitorCoordinatorTest {
    private val fp = "A".repeat(40)
    private val old = Relay(fp, "Test", true, published = "2026-01-02 01:00:00")
    private val fresh = old.copy(running = false, published = "2026-01-02 02:00:00")
    private val preferences = AppPreferences(alerts = AlertKind.entries.toSet())
    private val time = Instant.parse("2026-01-02T03:00:00Z").toEpochMilli()
    private class Ledger : DataStore<MonitorLedger> {
        val state = MutableStateFlow(MonitorLedger()); var fail = false; var failOn = Int.MAX_VALUE; var updates = 0
        override val data: Flow<MonitorLedger> = state
        override suspend fun updateData(transform: suspend (MonitorLedger) -> MonitorLedger): MonitorLedger {
            updates++; if (fail || updates == failOn) throw IOException("Failed ledger")
            return transform(state.value).also { state.value = it }
        }
    }
    private class Storage(var nodes: List<Relay>) : RelayStorage {
        var fail = false
        override fun load() = nodes
        override fun save(nodes: List<Relay>) { if (fail) throw IOException(); this.nodes = nodes }
    }
    private class Gateway(var snapshot: Relay) : RelayGateway {
        var calls = 0; var fail = false
        override suspend fun search(query: String): RelayResponse = error("Unused")
        override suspend fun family(relay: Relay): List<Relay> = error("Unused")
        override suspend fun refresh(nodes: List<Relay>): List<Relay> { calls++; if (fail) throw IOException(); return nodes.map { snapshot.copy(fingerprint = it.fingerprint) } }
    }
    @Test fun persistedCheckpointPreventsDuplicateAlertsAcrossRestarts() = runBlocking {
        val storage = Storage(listOf(old)); val ledger = Ledger(); val gateway = Gateway(old)
        val sent = mutableListOf<RelayAlert>()
        fun monitor() = MonitorCoordinator(RelayRepository(storage, gateway), ledger, { alerts, _ ->
            assertEquals(fresh, ledger.state.value.baseline[fp]); sent += alerts
        }) { time }
        val first = MonitorCoordinator(RelayRepository(storage, gateway), ledger, { _, _ -> }) { time }
        first.refresh(preferences, automatic = false)
        gateway.snapshot = fresh
        monitor().refresh(preferences, automatic = false)
        monitor().refresh(preferences, automatic = false)
        assertEquals(1, sent.size); assertEquals(setOf(AlertKind.OFFLINE), sent.single().kinds)
    }
    @Test fun networkOrStorageFailureCannotProduceOfflineEvents() = runBlocking {
        val storage = Storage(listOf(old)); val ledger = Ledger().apply { state.value = MonitorLedger(baseline = mapOf(fp to old)) }
        val gateway = Gateway(fresh); val sent = mutableListOf<RelayAlert>()
        val monitor = MonitorCoordinator(RelayRepository(storage, gateway), ledger, { a, _ -> sent += a }) { time }
        gateway.fail = true
        try { monitor.refresh(preferences, false); fail() } catch (_: IOException) { }
        assertEquals(MonitorOutcome.NETWORK_ERROR, ledger.state.value.outcome)
        gateway.fail = false; storage.fail = true
        try { monitor.refresh(preferences, false); fail() } catch (_: StorageException) { }
        assertEquals(MonitorOutcome.STORAGE_ERROR, ledger.state.value.outcome)
        assertEquals(listOf(old), storage.nodes); assertTrue(sent.isEmpty())
    }
    @Test fun concurrentAutomaticLoadsAreCoalescedAndRemovalCannotBeResurrected() = runBlocking {
        val storage = Storage(listOf(old)); val ledger = Ledger(); val gateway = Gateway(fresh)
        val monitor = MonitorCoordinator(RelayRepository(storage, gateway), ledger, { _, _ -> }) { time }
        coroutineScope { (1..5).map { async(Dispatchers.Default) { monitor.refresh(preferences, true) } }.awaitAll() }
        assertEquals(1, gateway.calls)
        monitor.remove(fresh)
        monitor.refresh(preferences, false)
        assertTrue(storage.nodes.isEmpty()); assertTrue(monitor.nodes.value!!.isEmpty())
        assertFalse(fp in ledger.state.value.baseline)
    }
    @Test fun aFailedCheckpointBlocksPostingAndDoesNotAdvanceTheBaseline() = runBlocking {
        val storage = Storage(listOf(old)); val ledger = Ledger().apply { state.value = MonitorLedger(baseline = mapOf(fp to old)) }
        val gateway = Gateway(fresh); var posts = 0
        val monitor = MonitorCoordinator(RelayRepository(storage, gateway), ledger, { _, _ -> posts++ }) { time }
        ledger.failOn = 2
        try { monitor.refresh(preferences, false); fail() } catch (_: IOException) { }
        assertEquals(0, posts); assertEquals(old, ledger.state.value.baseline[fp])
    }

    @Test fun cancellationReleasesTheLockAndDoesNotCommitOrNotify() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val storage = Storage(listOf(old))
        val ledger = Ledger()
        val gateway = object : RelayGateway {
            override suspend fun search(query: String): RelayResponse = error("Unused")
            override suspend fun family(relay: Relay): List<Relay> = error("Unused")
            override suspend fun refresh(nodes: List<Relay>): List<Relay> {
                started.complete(Unit)
                awaitCancellation()
            }
        }
        var posts = 0
        val monitor = MonitorCoordinator(RelayRepository(storage, gateway), ledger, { _, _ -> posts++ }) { time }
        val updating = launch { monitor.refresh(preferences, automatic = true) }
        started.await()
        withTimeout(2000) {
            updating.cancelAndJoin()
            assertEquals(listOf(old), storage.nodes)
            assertTrue(monitor.remove(old).isEmpty())
        }
        assertEquals(0, posts)
        assertEquals(MonitorOutcome.NEVER, ledger.state.value.outcome)
        assertTrue(ledger.state.value.baseline.isEmpty())
    }
}
