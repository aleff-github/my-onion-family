// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkInfo
import org.myonionfamily.monitor.MonitorWorker
import java.util.concurrent.TimeUnit
import org.myonionfamily.data.local.RelayStore
import org.myonionfamily.model.Relay

/** Uses public Android accessibility APIs; no remote requests or watchlist changes. */
class LocalSmokeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun awaitNode(predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo {
        fun find(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
            if (predicate(node)) return node
            for (index in 0 until node.childCount) {
                val child = node.getChild(index) ?: continue
                find(child)?.let { return it }
            }
            return null
        }
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < deadline) {
            instrumentation.uiAutomation.rootInActiveWindow?.let { find(it) }?.let { return it }
            SystemClock.sleep(50)
        }
        throw AssertionError("Expected accessible UI node was not displayed")
    }

    private fun click(text: String) {
        var node = awaitNode { it.text?.toString() == text }
        while (!node.isClickable) node = node.parent ?: throw AssertionError("Missing clickable ancestor")
        assertTrue(node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    @Test fun addDialogRejectsInvalidInputAndCanBeDismissed() {
        val context = instrumentation.targetContext
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        try {
            fun text(id: Int) = activity.getString(id)
            click(text(R.string.add_node_family))
            val editor = awaitNode { it.isEditable }
            assertTrue(editor.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "invalid input")
            }))
            click(text(R.string.search))
            awaitNode { it.text?.toString() == text(R.string.invalid) }
            click(text(R.string.cancel))
            awaitNode { it.text?.toString() == text(R.string.add_node_family) }
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }

    @Test fun atomicStorageSurvivesReopeningOnAndroid() {
        val directory = File(instrumentation.targetContext.cacheDir, "storage-smoke-${System.nanoTime()}")
            .apply { check(mkdirs()) }
        try {
            val relay = Relay("A".repeat(40), "Test", true)
            RelayStore(directory).save(listOf(relay, relay.copy(fingerprint = relay.fingerprint.lowercase())))
            assertEquals(listOf(relay), RelayStore(directory).load())
            RelayStore(directory).save(emptyList())
            assertTrue(RelayStore(directory).load().isEmpty())
        } finally { directory.deleteRecursively() }
    }

    @Test fun disabledBackgroundWorkerCompletesWithoutFetchingOrChangingRelayData() {
        val context = instrumentation.targetContext
        val services = (context.applicationContext as OnionApplication).services
        val original = runBlocking { services.preferences.data.first() }
        val stored = RelayStore(context.noBackupFilesDir).load()
        try {
            runBlocking { services.preferences.updateData { it.copy(background = false, refreshOnOpen = false) } }
            val request = OneTimeWorkRequestBuilder<MonitorWorker>().build()
            val manager = WorkManager.getInstance(context)
            manager.enqueue(request).result.get(10, TimeUnit.SECONDS)
            val deadline = SystemClock.uptimeMillis() + 10_000
            var state = manager.getWorkInfoById(request.id).get()!!.state
            while (!state.isFinished && SystemClock.uptimeMillis() < deadline) {
                SystemClock.sleep(50); state = manager.getWorkInfoById(request.id).get()!!.state
            }
            assertEquals(WorkInfo.State.SUCCEEDED, state)
            assertEquals(stored, RelayStore(context.noBackupFilesDir).load())
        } finally { runBlocking { services.preferences.updateData { original } } }
    }
}
