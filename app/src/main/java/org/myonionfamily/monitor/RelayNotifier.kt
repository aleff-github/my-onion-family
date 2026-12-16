// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.monitor

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.myonionfamily.MainActivity
import org.myonionfamily.R
import org.myonionfamily.model.*
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class RelayNotifier(private val context: Context) {
    fun allowed(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        val manager = context.getSystemService(NotificationManager::class.java)
        return NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }
    fun post(alerts: List<RelayAlert>, preferences: AppPreferences) {
        val localized = context.inLanguage(preferences.language)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, localized.getString(R.string.notification_channel),
            NotificationManager.IMPORTANCE_DEFAULT).apply { description = localized.getString(R.string.notification_channel_description) })
        if (!allowed()) return
        alerts.forEach { alert ->
            val relay = alert.relay
            val intent = Intent(context, MainActivity::class.java).apply {
                data = "myonionfamily://relay/${relay.fingerprint}".toUri()
                putExtra(RELAY_EXTRA, relay.fingerprint)
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val body = alert.kinds.sortedBy { it.ordinal }.joinToString("\n") { kind ->
                localized.getString(when (kind) {
                    AlertKind.OFFLINE -> R.string.alert_offline
                    AlertKind.ONLINE -> R.string.alert_online
                    AlertKind.VERSION -> R.string.alert_version
                    AlertKind.FLAGS -> R.string.alert_flags
                    AlertKind.WEIGHT -> R.string.alert_weight
                })
            }
            val source = sourceInstant(relay.published)?.atZone(ZoneId.systemDefault())?.format(
                DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                    .withLocale(localized.resources.configuration.locales[0])) ?: localized.getString(R.string.unknown)
            val detail = body + "\n" + localized.getString(R.string.history_source, source)
            val notification = NotificationCompat.Builder(localized, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(localized.getString(R.string.notification_relay, preferences.displayName(relay), relay.fingerprint.take(8)))
                .setContentText(body).setStyle(NotificationCompat.BigTextStyle().bigText(detail))
                .setContentIntent(pending).setAutoCancel(true).setOnlyAlertOnce(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).build()
            try { manager.notify(relay.fingerprint, 0, notification) }
            catch (_: SecurityException) { /* Permission can be revoked between checking and posting. */ }
        }
    }
    companion object { const val CHANNEL = "relay_changes" }
}
