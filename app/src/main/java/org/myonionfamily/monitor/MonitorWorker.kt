// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.monitor

import android.content.Context
import androidx.work.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import org.myonionfamily.OnionApplication
import org.myonionfamily.model.AppPreferences
import java.util.concurrent.TimeUnit

class MonitorWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        val services = (applicationContext as OnionApplication).services
        val preferences = services.preferences.data.first()
        if (preferences.background && (!preferences.wifiOnly || applicationContext.onUnmeteredWifi())) {
            services.monitor.refresh(preferences, automatic = true)
        }
        // Next periodic opportunity, not rapid retries on network errors or missing Wi-Fi.
        Result.success()
    } catch (e: CancellationException) { throw e }
      catch (_: Exception) { Result.failure() }
}
class MonitorScheduler(private val manager: WorkManager) {
    fun apply(preferences: AppPreferences) {
        if (!preferences.background) { manager.cancelUniqueWork(WORK_NAME); return }
        manager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request(preferences))
    }
    companion object {
        const val WORK_NAME = "relay-monitor"
        fun request(preferences: AppPreferences): PeriodicWorkRequest {
            preferences.validate()
            return PeriodicWorkRequestBuilder<MonitorWorker>(preferences.frequencyHours.toLong(), TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(
                    if (preferences.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED).build())
                .setInitialDelay(1, TimeUnit.HOURS).build()
        }
    }
}
