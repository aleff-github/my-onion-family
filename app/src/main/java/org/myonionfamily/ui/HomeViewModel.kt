// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import org.myonionfamily.data.local.RelayStore
import org.myonionfamily.data.remote.OnionooApi
import org.myonionfamily.model.*
import java.io.File
import java.util.concurrent.TimeUnit

enum class Notice { NONE, INVALID, FAILED, EMPTY, TRUNCATED, STORAGE }
data class HomeState(
    val nodes: List<Relay> = emptyList(),
    val candidates: List<Relay> = emptyList(),
    val familyPreview: Boolean = false,
    val busy: Boolean = true,
    val notice: Notice = Notice.NONE,
    val storageReady: Boolean = false
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val store = RelayStore(application.noBackupFilesDir)
    private val api = OnionooApi(OkHttpClient.Builder()
        .cache(Cache(File(application.cacheDir, "onionoo"), 8L * 1024 * 1024))
        .callTimeout(30, TimeUnit.SECONDS).followRedirects(false).build())
    private val mutable = MutableStateFlow(HomeState())
    val state = mutable.asStateFlow()
    init {
        viewModelScope.launch {
            try {
                val nodes = withContext(Dispatchers.IO) { store.load() }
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
            val result = withContext(Dispatchers.IO) { api.search(query) }
            mutable.value = mutable.value.copy(candidates = result.relays,
                notice = if (result.relays.isEmpty()) Notice.EMPTY else if (result.truncated > 0) Notice.TRUNCATED else Notice.NONE)
        }
    }
    fun previewFamily(relay: Relay) = operation {
        val result = withContext(Dispatchers.IO) { api.family(relay) }
        mutable.value = mutable.value.copy(candidates = result, familyPreview = true)
    }
    private suspend fun persist(nodes: List<Relay>) {
        withContext(Dispatchers.IO) { store.save(nodes) }
        mutable.value = mutable.value.copy(nodes = nodes)
    }
    fun add(nodes: List<Relay>) = operation {
        persist(mergeRelays(mutable.value.nodes, nodes))
        mutable.value = mutable.value.copy(candidates = emptyList(), familyPreview = false)
    }
    fun remove(relay: Relay) = operation {
        persist(mutable.value.nodes.filterNot { it.fingerprint == relay.fingerprint })
    }
    fun refresh() = operation {
        val nodes = withContext(Dispatchers.IO) { api.refresh(mutable.value.nodes) }
        persist(nodes)
    }
}
