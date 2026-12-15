// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data

import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.myonionfamily.data.local.HistoryStore
import org.myonionfamily.model.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35], manifest = Config.NONE)
class HistoryStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private val fp = "A".repeat(40)
    private val snapshot = HistorySnapshot(HistoryEndpoint.BANDWIDTH, fp, "2026-01-01 00:00:00", 100,
        RelayHistory(fp, read = mapOf("1_month" to GraphHistory("2026-01-01 00:00:00", "2026-01-01 02:00:00",
            3600, 0.0, listOf(0, null, 999)))))
    @Test fun cacheSurvivesRestartWithNullsAndZerosIntact() {
        val store = HistoryStore(folder.root)
        assertNull(store.load(fp, HistoryEndpoint.BANDWIDTH))
        store.save(snapshot)
        assertEquals(snapshot, HistoryStore(folder.root).load(fp, HistoryEndpoint.BANDWIDTH))
        assertNull(store.load(fp, HistoryEndpoint.WEIGHTS))
    }
    @Test fun cachePruningBoundsDiskUseWithoutTouchingTheWatchlist() {
        val history = File(folder.root, "history").apply { mkdirs() }
        repeat(17) { index -> File(history, "$index.json").apply {
            writeBytes(ByteArray(2 * 1024 * 1024)); setLastModified(index.toLong() + 1)
        } }
        val watchlist = File(folder.root, "relays.json").apply { writeText("[]") }
        HistoryStore(folder.root).save(snapshot)
        assertTrue(history.listFiles()!!.sumOf { it.length() } <= 32L * 1024 * 1024)
        assertEquals("[]", watchlist.readText())
        assertEquals(snapshot, HistoryStore(folder.root).load(fp, HistoryEndpoint.BANDWIDTH))
    }
    @Test fun corruptOversizedAndWrongIdentityCachesFailClosed() {
        val store = HistoryStore(folder.root); store.save(snapshot)
        val file = File(folder.root, "history/$fp-bandwidth.json")
        listOf("{broken", " ".repeat(4_194_305), file.readText().replace(fp, "B".repeat(40))).forEach {
            file.writeText(it)
            assertThrows(Exception::class.java) { store.load(fp, HistoryEndpoint.BANDWIDTH) }
        }
        assertThrows(IllegalArgumentException::class.java) { store.load("../../other", HistoryEndpoint.BANDWIDTH) }
        store.save(snapshot)
        assertEquals(snapshot, store.load(fp, HistoryEndpoint.BANDWIDTH))
    }
}
