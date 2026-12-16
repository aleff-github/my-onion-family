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
import org.myonionfamily.data.StorageException
import org.myonionfamily.data.HistoryResult
import org.myonionfamily.model.*
import org.myonionfamily.monitor.onUnmeteredWifi
import kotlinx.coroutines.flow.first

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
    private val services = (application as org.myonionfamily.OnionApplication).services
    private val repository = services.monitor
    private val historyRepository = services.history
    val preferences = services.settings
    private val savingError = MutableStateFlow(false)
    val preferencesError = savingError.asStateFlow()
    private val monitorMutable = MutableStateFlow(MonitorLedger())
    val monitorStatus = monitorMutable.asStateFlow()
    val monitorStorageFault = repository.storageFault
    private val monitorReadFailed = MutableStateFlow(false)
    val monitorReadError = monitorReadFailed.asStateFlow()
    private var opening = false
    private val historyMutable = MutableStateFlow(HistoryState())
    val history = historyMutable.asStateFlow()
    private var historyJob: Job? = null
    private val mutable = MutableStateFlow(HomeState())
    val state = mutable.asStateFlow()
    init {
        load()
        viewModelScope.launch {
            repository.nodes.collect { nodes -> if (nodes != null) mutable.value = mutable.value.copy(nodes = nodes, storageReady = true) }
        }
        viewModelScope.launch {
            try { repository.status.collect { monitorMutable.value = it } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { monitorReadFailed.value = true }
        }
    }
    fun updatePreferences(change: (AppPreferences) -> AppPreferences) {
        if (!preferences.value.ready) return
        viewModelScope.launch {
            savingError.value = false
            try { services.preferences.updateData { change(it).also(AppPreferences::validate) } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { savingError.value = true }
        }
    }
    fun retryPreferences() { savingError.value = false; services.retryPreferences() }
    fun notificationsAllowed() = services.notifier.allowed()
    fun onForeground() {
        if (opening) return
        opening = true
        viewModelScope.launch {
            try {
                val settings = services.preferences.data.first()
                if (settings.refreshOnOpen && (!settings.wifiOnly || getApplication<Application>().onUnmeteredWifi())) {
                    repository.refresh(settings, automatic = true)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.value = mutable.value.copy(notice = Notice.FAILED) }
            finally { opening = false }
        }
    }

    fun retryStorage() {
        if (!mutable.value.busy && !mutable.value.storageReady) load()
    }

    private fun load() {
        mutable.value = mutable.value.copy(busy = true, notice = Notice.NONE)
        viewModelScope.launch {
            try {
                val nodes = repository.load()
                mutable.value = HomeState(nodes = repository.nodes.value ?: nodes, busy = false, storageReady = true)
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
            val result = withContext(Dispatchers.IO) { services.api.search(query) }
            mutable.value = mutable.value.copy(candidates = result.relays,
                notice = if (result.relays.isEmpty()) Notice.EMPTY else if (result.truncated > 0) Notice.TRUNCATED else Notice.NONE)
        }
    }
    fun previewFamily(relay: Relay) = operation {
        require(relay in mutable.value.candidates && !mutable.value.familyPreview)
        val result = withContext(Dispatchers.IO) { services.api.family(relay) }
        mutable.value = mutable.value.copy(candidates = result, familyPreview = true)
    }
    private suspend fun updateNodes(block: suspend () -> List<Relay>) {
        val nodes = block()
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
        updateNodes { repository.refresh(services.preferences.data.first(), automatic = false) }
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

}
