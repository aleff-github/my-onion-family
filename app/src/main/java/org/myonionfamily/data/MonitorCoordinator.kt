// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data

import androidx.datastore.core.DataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.myonionfamily.model.*
import java.time.Instant

/** Single-process owner shared by the UI and WorkManager: serializes writes and alert checkpoints. */
class MonitorCoordinator(private val repository: RelayRepository, private val ledger: DataStore<MonitorLedger>,
    private val notify: (List<RelayAlert>, AppPreferences) -> Unit,
    private val now: () -> Long = System::currentTimeMillis) {
    private val lock = Mutex()
    private val mutable = MutableStateFlow<List<Relay>?>(null)
    val nodes = mutable.asStateFlow()
    private val fault = MutableStateFlow(false)
    val storageFault = fault.asStateFlow()
    val status = ledger.data
    private suspend fun <T> checkpoint(block: suspend () -> T): T = try {
        block().also { fault.value = false }
    } catch (e: CancellationException) { throw e }
      catch (e: Exception) { fault.value = true; throw StorageException(e) }
    suspend fun load(): List<Relay> = lock.withLock { withContext(Dispatchers.IO) { repository.load() }.also { mutable.value = it } }
    suspend fun add(nodes: List<Relay>): List<Relay> = lock.withLock {
        withContext(Dispatchers.IO) { repository.load(); repository.add(nodes) }.also { mutable.value = it }
    }
    suspend fun remove(relay: Relay): List<Relay> = lock.withLock {
        withContext(Dispatchers.IO) { repository.load(); repository.remove(relay) }.also { nodes ->
            mutable.value = nodes
            try { checkpoint { ledger.updateData { it.copy(baseline = it.baseline - relay.fingerprint) } } }
            catch (_: StorageException) { /* Removal is already durable; report ledger health separately. */ }
        }
    }
    suspend fun refresh(preferences: AppPreferences, automatic: Boolean): List<Relay> = lock.withLock {
        val current = withContext(Dispatchers.IO) { repository.load() }
        val saved = checkpoint { ledger.data.first() }
        if (current.isEmpty() || (automatic && !automaticRefreshDue(saved.attemptedAt, now()))) {
            mutable.value = current; return@withLock current
        }
        checkpoint { ledger.updateData { it.copy(attemptedAt = now()) } }
        val updated = try { withContext(Dispatchers.IO) { repository.refresh() } }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            checkpoint { ledger.updateData { it.copy(outcome = if (e is StorageException) MonitorOutcome.STORAGE_ERROR else MonitorOutcome.NETWORK_ERROR) } }
            throw e
        }
        mutable.value = updated
        val alerts = updated.mapNotNull { relay ->
            val kinds = relayAlerts(saved.baseline[relay.fingerprint], relay, preferences, Instant.ofEpochMilli(now()))
            if (kinds.isEmpty()) null else RelayAlert(relay, kinds)
        }
        // Persist the checkpoint BEFORE posting: at-most-once across crashes/retries, never replay old alerts.
        checkpoint { ledger.updateData { it.copy(succeededAt = now(), outcome = MonitorOutcome.SUCCESS,
            baseline = updated.associateBy(Relay::fingerprint)) } }
        notify(alerts, preferences)
        updated
    }
}
