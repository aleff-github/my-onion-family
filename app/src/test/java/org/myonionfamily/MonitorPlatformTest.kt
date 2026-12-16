// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.myonionfamily.model.*
import org.myonionfamily.monitor.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35], manifest = Config.NONE)
class MonitorPlatformTest {
    @Test fun scheduleIsUniqueHourlyConstrainedAndCanBeDisabled() {
        val context = RuntimeEnvironment.getApplication()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
        val manager = WorkManager.getInstance(context)
        val scheduler = MonitorScheduler(manager)
        val prefs = AppPreferences(background = true, frequencyHours = 3, wifiOnly = true)
        val request = MonitorScheduler.request(prefs)
        assertEquals(TimeUnit.HOURS.toMillis(3), request.workSpec.intervalDuration)
        assertEquals(NetworkType.UNMETERED, request.workSpec.constraints.requiredNetworkType)
        assertEquals(TimeUnit.HOURS.toMillis(1), request.workSpec.initialDelay)
        scheduler.apply(prefs); scheduler.apply(prefs.copy(frequencyHours = 6))
        val work = manager.getWorkInfosForUniqueWork(MonitorScheduler.WORK_NAME).get(10, TimeUnit.SECONDS)
        assertEquals(1, work.count { !it.state.isFinished })
        scheduler.apply(prefs.copy(background = false))
        manager.cancelUniqueWork(MonitorScheduler.WORK_NAME).result.get(10, TimeUnit.SECONDS)
        assertTrue(manager.getWorkInfosForUniqueWork(MonitorScheduler.WORK_NAME).get().all { it.state == WorkInfo.State.CANCELLED })
        WorkManagerTestInitHelper.closeWorkDatabase()
    }
    @Test fun notificationsCombineChangesUseLocalLanguageAndReplaceTheSameRelaySlot() {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val manager = context.getSystemService(NotificationManager::class.java)
        val notifier = RelayNotifier(context)
        val relay = Relay("A".repeat(40), "Test", false)
        val alert = RelayAlert(relay, setOf(AlertKind.OFFLINE, AlertKind.WEIGHT))
        val prefs = AppPreferences(language = AppLanguage.ITALIAN).withAlias(relay.fingerprint, "Alias")
        notifier.post(listOf(alert), prefs); notifier.post(listOf(alert), prefs)
        val notifications = shadowOf(manager).allNotifications
        assertEquals(1, notifications.size)
        val notice = notifications.single()
        assertEquals(Notification.VISIBILITY_PRIVATE, notice.visibility)
        assertTrue(notice.extras.getString(Notification.EXTRA_TITLE)!!.contains("Alias"))
        assertTrue(notice.extras.getString(Notification.EXTRA_BIG_TEXT)!!.contains("non è più attivo"))
        assertTrue(notice.extras.getString(Notification.EXTRA_BIG_TEXT)!!.contains("Fonte:"))
        assertNotNull(notice.contentIntent)
        val intent = shadowOf(notice.contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, intent.component!!.className)
        assertEquals(relay.fingerprint, intent.getStringExtra(RELAY_EXTRA))
        if (android.os.Build.VERSION.SDK_INT >= 31) assertTrue(notice.contentIntent.isImmutable)
        manager.cancelAll()
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
            notifier.post(listOf(alert), prefs)
            assertFalse(notifier.allowed())
            assertTrue(shadowOf(manager).allNotifications.isEmpty())
            shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        }
        manager.createNotificationChannel(android.app.NotificationChannel(RelayNotifier.CHANNEL, "Test", NotificationManager.IMPORTANCE_NONE))
        assertFalse(notifier.allowed())
        notifier.post(listOf(alert), prefs)
        assertTrue(shadowOf(manager).allNotifications.isEmpty())
    }
}
