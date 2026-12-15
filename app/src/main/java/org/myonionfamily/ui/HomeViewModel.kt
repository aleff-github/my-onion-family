// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.myonionfamily.data.local.RelayStore
import org.myonionfamily.data.RelayRepository
import org.myonionfamily.data.StorageException
import org.myonionfamily.data.HistoryRepository
import org.myonionfamily.data.HistoryResult
import org.myonionfamily.data.local.HistoryStore
import org.myonionfamily.data.remote.OnionooApi
import org.myonionfamily.data.remote.onionooClient
import org.myonionfamily.model.*

enum class Notice { NONE, INVALID, FAILED, EMPTY, TRUNCATED, STORAGE, SAVE_FAILED }
data class HomeState(
    val nodes: List<Relay> = emptyList(),
    val candidates: List<Relay> = emptyList(),
    val familyPreview: Boolean = false,
    val busy: Boolean = true,
    val notice: Notice = Notice.NONE,
    val storageReady: Boolean = false
)

data class HistoryState(val fingerprint: String? = null, val loading: Boolean = false,
    val result: HistoryResult = HistoryResult())

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val client = onionooClient(application.cacheDir)
    private val repository = RelayRepository(RelayStore(application.noBackupFilesDir), OnionooApi(client))
    private val historyRepository = HistoryRepository(HistoryStore(application.noBackupFilesDir), OnionooApi(client)::history)
    private val historyMutable = MutableStateFlow(HistoryState())
    val history = historyMutable.asStateFlow()
    private var historyJob: Job? = null
    private val mutable = MutableStateFlow(HomeState())
    val state = mutable.asStateFlow()
    init { load() }

    fun retryStorage() {
        if (!mutable.value.busy && !mutable.value.storageReady) load()
    }

    private fun load() {
        mutable.value = mutable.value.copy(busy = true, notice = Notice.NONE)
        viewModelScope.launch {
            try {
                val nodes = withContext(Dispatchers.IO) { repository.load() }
                mutable.value = HomeState(nodes = nodes, busy = false, storageReady = true)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.value = HomeState(busy = false, notice = Notice.STORAGE) }
        }
    }
    private fun operation(block: suspend () -> Unit) {
        if (mutable.value.busy || !mutable.value.storageReady) return
        mutable.value = mutable.value.copy(busy = true, notice = Notice.NONE)
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (_: StorageException) { mutable.value = mutable.value.copy(notice = Notice.SAVE_FAILED) }
            catch (_: Exception) { mutable.value = mutable.value.copy(notice = Notice.FAILED) }
            finally { mutable.value = mutable.value.copy(busy = false) }
        }
    }
    fun clearSearch() {
        if (!mutable.value.busy) mutable.value = mutable.value.copy(candidates = emptyList(), familyPreview = false, notice = Notice.NONE)
    }
    fun search(query: String) {
        if (mutable.value.busy || !mutable.value.storageReady) return
        clearSearch()
        if (RelayIdentity.fingerprint(query) == null && !RelayIdentity.validNickname(query)) {
            mutable.value = mutable.value.copy(notice = Notice.INVALID); return
        }
        operation {
            val result = withContext(Dispatchers.IO) { repository.search(query) }
            mutable.value = mutable.value.copy(candidates = result.relays,
                notice = if (result.relays.isEmpty()) Notice.EMPTY else if (result.truncated > 0) Notice.TRUNCATED else Notice.NONE)
        }
    }
    fun previewFamily(relay: Relay) = operation {
        require(relay in mutable.value.candidates && !mutable.value.familyPreview)
        val result = withContext(Dispatchers.IO) { repository.family(relay) }
        mutable.value = mutable.value.copy(candidates = result, familyPreview = true)
    }
    private suspend fun updateNodes(block: () -> List<Relay>) {
        val nodes = withContext(Dispatchers.IO) { block() }
        mutable.value = mutable.value.copy(nodes = nodes)
    }
    fun add(nodes: List<Relay>) = operation {
        require(nodes.all { it in mutable.value.candidates })
        updateNodes { repository.add(nodes) }
        mutable.value = mutable.value.copy(candidates = emptyList(), familyPreview = false)
    }
    fun remove(relay: Relay) = operation {
        updateNodes { repository.remove(relay) }
    }
    fun refresh() = operation {
        updateNodes { repository.refresh() }
    }

    fun loadHistory(fingerprint: String, force: Boolean = false) {
        if (mutable.value.nodes.none { it.fingerprint == fingerprint }) return
        if (historyMutable.value.fingerprint == fingerprint && historyMutable.value.loading) return
        historyJob?.cancel()
        val previous = historyMutable.value.takeIf { it.fingerprint == fingerprint }?.result ?: HistoryResult()
        historyMutable.value = HistoryState(fingerprint, true, previous)
        historyJob = viewModelScope.launch {
            try {
                val result = historyRepository.load(fingerprint, force) {
                    historyMutable.value = HistoryState(fingerprint, true, it)
                }
                historyMutable.value = HistoryState(fingerprint, false, result)
            } catch (e: CancellationException) { throw e }
        }
    }

    fun closeHistory() { historyJob?.cancel(); historyMutable.value = HistoryState() }

    override fun onCleared() {
        client.dispatcher.cancelAll()
        client.connectionPool.evictAll()
        client.cache?.close()
        super.onCleared()
    }
}
