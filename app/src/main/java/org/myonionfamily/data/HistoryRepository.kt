// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.myonionfamily.data.local.HistoryStorage
import org.myonionfamily.model.*

/** Serializes loads and rechecks cache freshness inside the lock to coalesce duplicate requests. */
class HistoryRepository(
    private val store: HistoryStorage,
    private val fetch: suspend (String, HistoryEndpoint, Boolean) -> HistorySnapshot,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val mutex = Mutex()
    private val failedAt = mutableMapOf<Pair<String, HistoryEndpoint>, Long>()
    suspend fun load(fingerprint: String, force: Boolean = false, onUpdate: (HistoryResult) -> Unit = {}): HistoryResult = mutex.withLock {
        val fp = requireNotNull(RelayIdentity.fingerprint(fingerprint))
        val snapshots = mutableMapOf<HistoryEndpoint, HistorySnapshot>()
        val failed = mutableSetOf<HistoryEndpoint>()
        var storageFailure = false
        for (endpoint in HistoryEndpoint.entries) {
            try { withContext(Dispatchers.IO) { store.load(fp, endpoint) }?.let { snapshots[endpoint] = it } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { storageFailure = true }
        }
        fun result() = HistoryResult(snapshots.toMap(), failed.toSet(), storageFailure)
        onUpdate(result())
        for (endpoint in HistoryEndpoint.entries) {
            val cached = snapshots[endpoint]
            val key = fp to endpoint
            val age = cached?.let { now() - it.fetchedAt }
            if (!force && age != null && age in 0 until 3_600_000) continue
            if (!force && failedAt[key]?.let { now() - it in 0 until 60_000 } == true) {
                failed += endpoint; onUpdate(result()); continue
            }
            try {
                val fresh = withContext(Dispatchers.IO) {
                    fetch(fp, endpoint, force).also {
                        it.validate(); require(it.fingerprint == fp && it.endpoint == endpoint)
                    }
                }
                // Remember a successful revalidation even if the server returned an older source.
                // Source freshness remains the original published time, never the fetch time.
                val accepted = if (cached != null && requireNotNull(sourceInstant(fresh.published))
                    .isBefore(sourceInstant(cached.published))) cached.copy(fetchedAt = now()) else fresh
                snapshots[endpoint] = accepted
                try { withContext(Dispatchers.IO) { store.save(accepted) } }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { storageFailure = true }
                failedAt.remove(key)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                failed += endpoint
                if (failedAt.size >= 128) failedAt.remove(failedAt.keys.first())
                failedAt[key] = now()
            }
            onUpdate(result())
        }
        result()
    }
}

data class HistoryResult(val snapshots: Map<HistoryEndpoint, HistorySnapshot> = emptyMap(),
    val failed: Set<HistoryEndpoint> = emptySet(), val storageFailure: Boolean = false)
