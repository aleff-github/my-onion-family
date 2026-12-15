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
import org.myonionfamily.model.Relay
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
            awaitNode { it.text?.toString() == sample.fingerprint }
            capture("details-light.png")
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
}
