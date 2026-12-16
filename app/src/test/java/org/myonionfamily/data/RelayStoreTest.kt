// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data

import android.util.AtomicFile
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.myonionfamily.data.local.RelayStore
import org.myonionfamily.model.Relay
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35], manifest = Config.NONE)
class RelayStoreTest {
    @get:Rule val directory = TemporaryFolder()
    private val relay = Relay("A".repeat(40), "Test", true)

    @Test fun absentFileAndRoundTripAcrossInstances() {
        val store = RelayStore(directory.root)
        assertTrue(store.load().isEmpty())
        store.save(listOf(relay, relay.copy(fingerprint = relay.fingerprint.lowercase())))
        assertEquals(listOf(relay), RelayStore(directory.root).load())
        store.save(emptyList())
        assertTrue(RelayStore(directory.root).load().isEmpty())
    }

    @Test fun legacyDuplicatesAreNormalizedWhenLoaded() {
        File(directory.root, "relays.json").writeText("""[
            {"fingerprint":"${relay.fingerprint.lowercase()}","nickname":"Old","effective_family":[]},
            {"fingerprint":"${relay.fingerprint}","nickname":"Test","running":true}
        ]""")
        assertEquals(listOf(relay), RelayStore(directory.root).load())
    }

    @Test fun invalidIdentityCannotReplaceExistingData() {
        val store = RelayStore(directory.root)
        store.save(listOf(relay))
        assertThrows(IllegalArgumentException::class.java) { store.save(listOf(relay.copy(fingerprint = "bad"))) }
        assertEquals(listOf(relay), store.load())
    }

    @Test fun corruptFileIsReportedAndPreserved() {
        val file = File(directory.root, "relays.json").apply { writeText("{broken") }
        assertThrows(Exception::class.java) { RelayStore(directory.root).load() }
        assertEquals("{broken", file.readText())
    }

    @Test fun oversizedAndInvalidMetadataCannotReplaceOrLoadSnapshots() {
        val store = RelayStore(directory.root)
        store.save(listOf(relay))
        for (invalid in listOf(relay.copy(consensusWeight = -1), relay.copy(version = "x".repeat(129)),
            relay.copy(flags = listOf("bad\nflag")), relay.copy(published = "invalid"))) {
            assertThrows(IllegalArgumentException::class.java) { store.save(listOf(invalid)) }
            assertEquals(listOf(relay), store.load())
        }
        val file = File(directory.root, "relays.json")
        java.io.RandomAccessFile(file, "rw").use { it.setLength(MAX_JSON_BYTES + 1L) }
        assertThrows(InvalidJsonException::class.java) { store.load() }
        assertEquals(MAX_JSON_BYTES + 1L, file.length())
    }

    @Test fun interruptedAtomicWriteKeepsThePreviousSnapshot() {
        val store = RelayStore(directory.root)
        store.save(listOf(relay))
        val atomic = AtomicFile(File(directory.root, "relays.json"))
        atomic.startWrite().use { it.write("[broken".toByteArray()) }
        assertEquals(listOf(relay), RelayStore(directory.root).load())
    }

    @Test fun legacyBackupIsRecovered() {
        val store = RelayStore(directory.root)
        store.save(listOf(relay))
        val file = File(directory.root, "relays.json")
        assertTrue(file.renameTo(File(directory.root, "relays.json.bak")))
        file.writeText("{broken")
        assertEquals(listOf(relay), store.load())
    }
}
