// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import android.os.Build
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Test
import org.myonionfamily.model.*
import org.myonionfamily.ui.RelayScreen
import org.myonionfamily.ui.SettingsContent
import org.myonionfamily.monitor.inLanguage
import kotlinx.coroutines.flow.first
import org.myonionfamily.ui.HistoryState
import org.myonionfamily.data.HistoryResult
import org.myonionfamily.ui.AddRelayDialog
import org.myonionfamily.ui.HomeContent
import org.myonionfamily.ui.HomeState
import org.myonionfamily.ui.MyOnionFamilyTheme

/** UI fixtures only: callbacks never reach the repository or change the real watchlist. */
class UiPresentationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private val sample = Relay(
        fingerprint = "A1B2".repeat(10), nickname = "NorthernLights", running = true,
        consensusWeight = 14387, flags = listOf("Fast", "Guard", "Running", "Stable", "V2Dir", "Valid"),
        version = "0.4.8.21", recommendedVersion = true,
        addresses = listOf("192.0.2.10:9001", "[2001:db8::10]:9001"),
        published = LocalDateTime.now(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
    )
    private val nodes = listOf(sample, sample.copy(fingerprint = "B".repeat(40), nickname = "SilentHarbor",
        running = false, consensusWeight = null, published = "2025-01-01 01:00:00"))

    private fun root(): AccessibilityNodeInfo? {
        // Refresh virtual Compose nodes after scrolling, including when capturing screenshots.
        if (Build.VERSION.SDK_INT >= 33) instrumentation.uiAutomation.clearCache()
        return instrumentation.uiAutomation.rootInActiveWindow
    }

    private fun find(node: AccessibilityNodeInfo?, predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        node ?: return null
        if (predicate(node)) return node
        for (index in 0 until node.childCount) find(node.getChild(index), predicate)?.let { return it }
        return null
    }

    private fun awaitNode(predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < deadline) {
            find(root(), predicate)?.let { return it }
            SystemClock.sleep(50)
        }
        capture("failure-node.png")
        throw AssertionError("Expected UI element not found")
    }

    private fun click(text: String) {
        repeat(10) {
            val node = find(root()) { it.text?.toString() == text }
            if (node != null) {
                clickNode(node)
                return
            }
            swipe(up = true)
        }
        capture("failure-action.png")
        throw AssertionError("Action not reachable: $text")
    }

    private fun swipe(up: Boolean) {
        val bounds = Rect()
        requireNotNull(root()).getBoundsInScreen(bounds)
        val x = bounds.exactCenterX()
        val from = bounds.top + bounds.height() * if (up) 0.7f else 0.35f
        val to = bounds.top + bounds.height() * if (up) 0.35f else 0.7f
        val started = SystemClock.uptimeMillis()
        fun event(action: Int, y: Float) {
            val motion = MotionEvent.obtain(started, SystemClock.uptimeMillis(), action, x, y, 0)
            motion.source = InputDevice.SOURCE_TOUCHSCREEN
            instrumentation.uiAutomation.injectInputEvent(motion, true)
            motion.recycle()
        }
        event(MotionEvent.ACTION_DOWN, from)
        for (step in 1..8) {
            SystemClock.sleep(25)
            event(MotionEvent.ACTION_MOVE, from + (to - from) * step / 8)
        }
        event(MotionEvent.ACTION_UP, to)
        SystemClock.sleep(250)
    }

    private fun clickNode(node: AccessibilityNodeInfo) {
        var target = node
        while (!target.isClickable) target = target.parent ?: throw AssertionError("Missing click action")
        assertTrue(target.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        instrumentation.waitForIdleSync()
        SystemClock.sleep(350)
    }

    private fun toggleSetting(label: String) {
        // Android's accessibility bridge may expose the merged label/role as child nodes.
        var node = reachable { it.text?.toString() == label }
        while (!node.isCheckable) node = node.parent ?: throw AssertionError("Missing toggle state for $label")
        assertTrue(node.isClickable)
        assertTrue(node.isFocusable)
        val checked = node.isChecked
        val bounds = Rect().also(node::getBoundsInScreen)
        assertTrue(bounds.height() >= 48 * instrumentation.targetContext.resources.displayMetrics.density)
        clickNode(node)
        var updated = awaitNode { it.text?.toString() == label }
        while (!updated.isCheckable) updated = updated.parent ?: throw AssertionError("Missing updated state for $label")
        assertEquals(!checked, updated.isChecked)
    }

    private fun capture(name: String) {
        if (InstrumentationRegistry.getArguments().getString("screenshots") != "true") return
        instrumentation.waitForIdleSync()
        SystemClock.sleep(400)
        val image = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        val directory = File(instrumentation.targetContext.cacheDir, "ui-review").apply { mkdirs() }
        File(directory, name).outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
    }

    private fun launch() = instrumentation.startActivitySync(Intent(instrumentation.targetContext, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity

    @Test fun technicalDetailsExpandAndActionsWorkInBothThemes() {
        val activity = launch()
        val expanded = mutableStateOf<String?>(null)
        val dark = mutableStateOf(false)
        val removals = AtomicInteger()
        try {
            instrumentation.runOnMainSync {
                activity.setContent {
                    MyOnionFamilyTheme(darkTheme = dark.value) {
                        HomeContent(HomeState(nodes = nodes, busy = false, storageReady = true), expanded.value,
                            showNotice = true, onAdd = {}, onRefresh = {}, onRetry = {},
                            onToggleDetails = { expanded.value = if (expanded.value == it.fingerprint) null else it.fingerprint },
                            onRemove = { removals.incrementAndGet() })
                    }
                }
            }
            awaitNode { it.text?.toString() == sample.nickname }
            assertNull(find(root()) { it.text?.toString() == sample.fingerprint })
            capture("home-light.png")
            click(activity.getString(R.string.details))
            reachable { it.text?.toString() == sample.fingerprint }
            capture("details-light.png")
            repeat(2) { swipe(up = false) }
            click(activity.getString(R.string.hide_details))
            instrumentation.runOnMainSync {
                dark.value = true
                WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
            repeat(3) { swipe(up = false) }
            awaitNode { it.text?.toString() == sample.nickname }
            capture("home-dark.png")
            val remove = awaitNode { it.contentDescription?.toString() == activity.getString(R.string.remove_node) }
            clickNode(remove)
            instrumentation.waitForIdleSync()
            assertEquals(1, removals.get())
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }

    @Suppress("DEPRECATION")
    @Test fun familyDialogKeepsSelectionAndConfirmationReachableAtLargeFontSize() {
        val activity = launch()
        val originalConfiguration = Configuration(activity.resources.configuration)
        val state = mutableStateOf(HomeState(candidates = nodes, busy = false, storageReady = true))
        val confirmations = AtomicInteger()
        try {
            instrumentation.runOnMainSync {
                activity.resources.updateConfiguration(Configuration(originalConfiguration).apply { fontScale = 1.6f },
                    activity.resources.displayMetrics)
                activity.setContent {
                    MyOnionFamilyTheme {
                        AddRelayDialog(state.value, sample.nickname, family = true,
                            onQueryChange = {}, onFamilyChange = {}, onSearch = {},
                            onSelect = { state.value = state.value.copy(familyPreview = true) },
                            onConfirmFamily = { confirmations.incrementAndGet() }, onDismiss = {})
                    }
                }
            }
            awaitNode { it.text?.toString() == activity.getString(R.string.add_node_family) }
            capture("search-large-font.png")
            click(activity.getString(R.string.preview_family))
            awaitNode { it.text?.toString() == activity.getString(R.string.family_preview) }
            capture("family-large-font.png")
            click(activity.getString(R.string.add_family))
            instrumentation.waitForIdleSync()
            assertEquals(1, confirmations.get())
        } finally { instrumentation.runOnMainSync {
            activity.resources.updateConfiguration(originalConfiguration, activity.resources.displayMetrics)
            activity.finish()
        } }
    }

    private fun drag(fromX: Float, fromY: Float, toX: Float, toY: Float) {
        val started = SystemClock.uptimeMillis()
        fun event(action: Int, x: Float, y: Float) {
            val motion = MotionEvent.obtain(started, SystemClock.uptimeMillis(), action, x, y, 0)
            motion.source = InputDevice.SOURCE_TOUCHSCREEN
            instrumentation.uiAutomation.injectInputEvent(motion, true)
            motion.recycle()
        }
        event(MotionEvent.ACTION_DOWN, fromX, fromY)
        for (step in 1..16) {
            SystemClock.sleep(20)
            event(MotionEvent.ACTION_MOVE, fromX + (toX - fromX) * step / 16, fromY + (toY - fromY) * step / 16)
        }
        event(MotionEvent.ACTION_UP, toX, toY)
        SystemClock.sleep(500)
    }

    private fun reachable(predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo {
        repeat(8) {
            find(root(), predicate)?.let { return it }
            swipe(up = true)
        }
        throw AssertionError("Element not reachable by scrolling")
    }

    @Test fun cardSwipesButtonsAndPullToRefreshRemainAvailable() {
        val activity = launch()
        val stats = AtomicInteger(); val removed = AtomicInteger(); val refreshed = AtomicInteger()
        try {
            instrumentation.runOnMainSync { activity.setContent { MyOnionFamilyTheme {
                HomeContent(HomeState(nodes = nodes, busy = false, storageReady = true), null, true,
                    onAdd = {}, onRefresh = { refreshed.incrementAndGet() }, onRetry = {}, onToggleDetails = {},
                    onRemove = { removed.incrementAndGet() }, onStatistics = { stats.incrementAndGet() })
            } } }
            val screen = Rect(); requireNotNull(root()).getBoundsInScreen(screen)
            val name = reachable { it.text?.toString() == sample.nickname }
            val bounds = Rect(); name.getBoundsInScreen(bounds)
            drag(screen.width() * 0.25f, bounds.exactCenterY(), screen.width() * 0.8f, bounds.exactCenterY())
            assertEquals(1, stats.get())
            drag(screen.width() * 0.8f, bounds.exactCenterY(), screen.width() * 0.25f, bounds.exactCenterY())
            assertEquals(1, removed.get())
            clickNode(reachable { it.contentDescription?.toString() == activity.getString(R.string.statistics) })
            assertEquals(2, stats.get())
            repeat(3) { swipe(up = false) }
            refreshed.set(0)
            drag(screen.exactCenterX(), screen.height() * 0.25f, screen.exactCenterX(), screen.height() * 0.8f)
            assertEquals(1, refreshed.get())
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }

    @Test fun relayTabsChartScrubbingAndHeaderNavigationDoNotConflict() {
        val activity = launch()
        val index = mutableStateOf(0)
        val dark = mutableStateOf(false)
        val back = AtomicInteger()
        val graph = GraphHistory("2026-12-01 00:00:00", "2026-12-01 04:00:00", 3600, 1000.0, listOf(10, null, 30, 20, 40))
        try {
            instrumentation.runOnMainSync { activity.setContent { MyOnionFamilyTheme(darkTheme = dark.value) {
                val relay = nodes[index.value]
                val snapshot = HistorySnapshot(HistoryEndpoint.BANDWIDTH, relay.fingerprint, sample.published!!, 1,
                    RelayHistory(relay.fingerprint, read = mapOf("1_month" to graph)))
                RelayScreen(nodes, index.value, HistoryState(relay.fingerprint, false,
                    HistoryResult(mapOf(HistoryEndpoint.BANDWIDTH to snapshot))), 1,
                    onBack = { back.incrementAndGet() }, onSelect = { chosen -> index.value = nodes.indexOf(chosen) }, onRefresh = {})
            } } }
            awaitNode { it.text?.toString() == activity.getString(R.string.metric_read) }
            capture("statistics-light.png")
            val chart = reachable { it.contentDescription?.toString()?.startsWith(activity.getString(R.string.metric_read) + ".") == true }
            val bounds = Rect(); chart.getBoundsInScreen(bounds)
            drag(bounds.left + bounds.width() * 0.88f, bounds.exactCenterY(),
                bounds.left + bounds.width() * 0.12f, bounds.exactCenterY())
            capture("chart-after-drag.png")
            // Scrubbing keeps the Statistics tab selected and does not change the relay.
            assertEquals(0, index.value)
            assertNotNull(find(root()) { it.contentDescription?.toString()?.startsWith(activity.getString(R.string.metric_read) + ".") == true })
            click(activity.getString(R.string.next_sample))
            reachable { it.text?.toString()?.contains(activity.getString(R.string.missing_sample)) == true }
            click(activity.getString(R.string.information))
            clickNode(awaitNode { it.text?.toString() == activity.getString(R.string.copy_fingerprint) })
            awaitNode { it.text?.toString() == activity.getString(R.string.fingerprint_copied) }
            val header = awaitNode { it.text?.toString() == activity.getString(R.string.relay_position, 1, 2) }
            header.getBoundsInScreen(bounds)
            val screen = Rect(); requireNotNull(root()).getBoundsInScreen(screen)
            drag(screen.width() * 0.75f, bounds.exactCenterY(), screen.width() * 0.25f, bounds.exactCenterY())
            assertEquals(1, index.value)
            awaitNode { it.text?.toString() == nodes[1].nickname }
            clickNode(awaitNode { it.contentDescription?.toString() == activity.getString(R.string.previous_relay) })
            assertEquals(0, index.value)
            click(activity.getString(R.string.overview))
            awaitNode { it.text?.toString() == activity.getString(R.string.uptime_session) }
            // Swipe over ordinary content changes section, not relay.
            val content = awaitNode { it.text?.toString() == activity.getString(R.string.uptime_session) }
            content.getBoundsInScreen(bounds)
            drag(screen.width() * 0.8f, bounds.exactCenterY(), screen.width() * 0.2f, bounds.exactCenterY())
            repeat(3) { swipe(up = false) }
            awaitNode { it.text?.toString() == activity.getString(R.string.metric_read) }
            assertEquals(0, index.value)
            instrumentation.runOnMainSync { dark.value = true }
            capture("statistics-dark.png")
            click(activity.getString(R.string.period_five_years))
            awaitNode { it.text?.toString() == activity.getString(R.string.history_missing) }
            clickNode(awaitNode { it.contentDescription?.toString() == activity.getString(R.string.back) })
            assertEquals(1, back.get())
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }


    @Suppress("DEPRECATION")
    @Test fun italianRelayInformationRemainsReachableWithLargeText() {
        val activity = launch()
        val original = Configuration(activity.resources.configuration)
        try {
            instrumentation.runOnMainSync {
                activity.resources.updateConfiguration(Configuration(original).apply {
                    fontScale = 1.6f; setLocale(java.util.Locale.ITALIAN)
                }, activity.resources.displayMetrics)
                activity.setContent { MyOnionFamilyTheme(darkTheme = true) {
                    RelayScreen(listOf(sample.copy(effectiveFamily = emptyList())), 0, HistoryState(), 2,
                        onBack = {}, onSelect = {}, onRefresh = {})
                } }
            }
            clickNode(awaitNode { it.text?.toString() == activity.getString(R.string.copy_fingerprint) })
            awaitNode { it.text?.toString() == activity.getString(R.string.fingerprint_copied) }
            reachable { it.text?.toString() == activity.getString(R.string.effective_family) }
            reachable { it.text?.toString() == activity.getString(R.string.no_family_members) }
            capture("information-italian-large-font.png")
        } finally { instrumentation.runOnMainSync {
            activity.resources.updateConfiguration(original, activity.resources.displayMetrics)
            activity.finish()
        } }
    }

    @Test fun settingsPersistThemeAndLanguageAcrossActivityRestart() {
        val services = (instrumentation.targetContext.applicationContext as OnionApplication).services
        val original = kotlinx.coroutines.runBlocking { services.preferences.data.first() }
        kotlinx.coroutines.runBlocking { services.preferences.updateData { AppPreferences() } }
        var activity = launch()
        try {
            clickNode(awaitNode { it.contentDescription?.toString() == activity.getString(R.string.settings) })
            click(activity.getString(R.string.theme))
            click(activity.getString(R.string.theme_dark))
            kotlinx.coroutines.runBlocking { kotlinx.coroutines.withTimeout(5_000) { services.preferences.data.first { it.theme == AppTheme.DARK } } }
            click(activity.getString(R.string.language))
            click(activity.getString(R.string.language_italian))
            val italian = activity.inLanguage(AppLanguage.ITALIAN)
            awaitNode { it.text?.toString() == italian.getString(R.string.settings) }
            instrumentation.runOnMainSync { activity.finish() }
            activity = launch()
            clickNode(awaitNode { it.contentDescription?.toString() == italian.getString(R.string.settings) })
            awaitNode { it.text?.toString() == italian.getString(R.string.theme_dark) }
            awaitNode { it.text?.toString() == italian.getString(R.string.language_italian) }
            capture("settings-dark-italian.png")
        } finally {
            kotlinx.coroutines.runBlocking { services.preferences.updateData { original } }
            instrumentation.runOnMainSync { activity.finish() }
        }
    }

    @Test fun settingsControlsAliasesPrivacyAndLicenseDocumentsAreReachable() {
        val activity = launch()
        val preferences = mutableStateOf(AppPreferences())
        val permissionRequests = AtomicInteger()
        try {
            instrumentation.runOnMainSync { activity.setContent { MyOnionFamilyTheme {
                SettingsContent(preferences.value, true, false, false, nodes, MonitorLedger(), false,
                    onBack = {}, onChange = { change -> preferences.value = change(preferences.value) }, onRetry = {},
                    onPermission = { permissionRequests.incrementAndGet() }, onSystemNotifications = {})
            } } }
            awaitNode { it.text?.toString() == activity.getString(R.string.settings) }
            capture("settings-light.png")
            toggleSetting(activity.getString(R.string.background_monitoring))
            assertTrue(preferences.value.background)
            click(activity.getString(R.string.frequency))
            click(activity.getString(R.string.frequency_hours, 12))
            assertEquals(12, preferences.value.frequencyHours)
            toggleSetting(activity.getString(R.string.wifi_only))
            assertFalse(preferences.value.wifiOnly)
            toggleSetting(activity.getString(R.string.notify_offline))
            assertEquals(setOf(AlertKind.OFFLINE), preferences.value.alerts)
            assertEquals(1, permissionRequests.get())
            click(activity.getString(R.string.aliases))
            clickNode(awaitNode { it.contentDescription?.toString() == activity.getString(R.string.edit_alias, sample.nickname) })
            val editor = awaitNode { it.isEditable }
            assertTrue(editor.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, android.os.Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "Home relay")
            }))
            click(activity.getString(R.string.save))
            awaitNode { it.text?.toString() == "Home relay" }
            assertEquals("Home relay", preferences.value.aliases[sample.fingerprint])
            clickNode(awaitNode { it.contentDescription?.toString() == activity.getString(R.string.back) })
            toggleSetting(activity.getString(R.string.haptics))
            assertFalse(preferences.value.haptics)
            click(activity.getString(R.string.privacy_policy))
            awaitNode { it.text?.toString() == activity.getString(R.string.privacy_text) }
            clickNode(awaitNode { it.contentDescription?.toString() == activity.getString(R.string.back) })
            click(activity.getString(R.string.gpl_license))
            awaitNode { it.text?.toString()?.contains("GNU GENERAL PUBLIC LICENSE") == true }
            clickNode(awaitNode { it.contentDescription?.toString() == activity.getString(R.string.back) })
            click(activity.getString(R.string.dependency_licenses))
            awaitNode { it.text?.toString()?.contains("Third-party software notices") == true }
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }

}
