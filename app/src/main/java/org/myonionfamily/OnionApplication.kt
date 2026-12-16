// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStoreFactory
import androidx.work.WorkManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.myonionfamily.data.*
import org.myonionfamily.data.local.*
import org.myonionfamily.data.remote.*
import org.myonionfamily.model.*
import org.myonionfamily.monitor.*
import java.io.File

class OnionApplication : Application() {
    val services by lazy { AppServices(this) }
    override fun onCreate() { super.onCreate(); services.startScheduling() }
}
data class PreferencesState(val value: AppPreferences = AppPreferences(), val ready: Boolean = false, val failed: Boolean = false)

/** One owner per process for DataStore, HTTP cache, repository and serialized monitor operations. */
class AppServices(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val preferences = preferencesStore(context.noBackupFilesDir, scope)
    private val retries = MutableStateFlow(0)
    @OptIn(ExperimentalCoroutinesApi::class)
    val settings = retries.flatMapLatest {
        preferences.data.map { PreferencesState(it, ready = true) }
            .catch { emit(PreferencesState(failed = true)) }
    }.stateIn(scope, SharingStarted.Eagerly, PreferencesState())
    private val client = onionooClient(context.cacheDir)
    val api = OnionooApi(client)
    private val repository = RelayRepository(RelayStore(context.noBackupFilesDir), api)
    private val ledger = DataStoreFactory.create(serializer = JsonStoreSerializer(MonitorLedger(), MonitorLedger.serializer(), MonitorLedger::validate),
        scope = scope, produceFile = { File(context.noBackupFilesDir, "monitor.json") })
    val notifier = RelayNotifier(context)
    val monitor = MonitorCoordinator(repository, ledger, { alerts, _ ->
        val current = settings.value
        if (current.ready) notifier.post(alerts.mapNotNull { alert ->
            val enabled = alert.kinds.intersect(current.value.alerts)
            if (enabled.isEmpty()) null else alert.copy(kinds = enabled)
        }, current.value)
    })
    val history = HistoryRepository(HistoryStore(context.noBackupFilesDir), api::history)
    fun retryPreferences() { retries.value++ }
    fun startScheduling() {
        scope.launch {
            settings.filter { it.ready }.map { Triple(it.value.background, it.value.frequencyHours, it.value.wifiOnly) }
                .distinctUntilChanged().collect { (enabled, hours, wifi) ->
                    MonitorScheduler(WorkManager.getInstance(context)).apply(AppPreferences(background = enabled, frequencyHours = hours, wifiOnly = wifi))
                }
        }
    }
}
