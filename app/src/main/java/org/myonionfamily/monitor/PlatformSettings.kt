// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.monitor

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.net.toUri
import android.provider.Settings
import org.myonionfamily.model.AppLanguage
import java.util.Locale

fun Context.inLanguage(language: AppLanguage): Context {
    if (language == AppLanguage.SYSTEM) return this
    return createConfigurationContext(Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(language.tag)) })
}
fun Context.onUnmeteredWifi(): Boolean {
    val manager = getSystemService(ConnectivityManager::class.java)
    val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
    return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !manager.isActiveNetworkMetered
}
enum class ProjectLink(val url: String) {
    REPOSITORY("https://github.com/aleff-github/my-onion-family"),
    BUGS("https://github.com/aleff-github/my-onion-family/issues/new"),
    TRANSLATIONS("https://github.com/aleff-github/my-onion-family/blob/develop/TRANSLATING.md")
}
enum class LocalDocument(val path: String) {
    GPL("licenses/LICENSE"), DEPENDENCIES("licenses/README.md"),
    APACHE("licenses/Apache-2.0.txt"), MPL("licenses/MPL-2.0.txt"), NOTICE("licenses/OkHttp-Public-Suffix-NOTICE.txt")
}
fun Context.openProjectLink(link: ProjectLink): Boolean = try {
    startActivity(Intent(Intent.ACTION_VIEW, link.url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
} catch (_: android.content.ActivityNotFoundException) { false }
fun Context.openNotificationSettings() {
    startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
const val RELAY_EXTRA = "relay_fingerprint"
