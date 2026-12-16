// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data

import androidx.datastore.core.CorruptionException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.myonionfamily.data.local.preferencesStore
import org.myonionfamily.model.*
import java.io.File

class SettingsStoreTest {
    @get:Rule val folder = TemporaryFolder()
    @Test fun preferencesSurviveRestartAndConcurrentChangesDoNotOverwriteEachOther() = runBlocking {
        val job = SupervisorJob(); val scope = CoroutineScope(job + Dispatchers.IO)
        val store = preferencesStore(folder.root, scope)
        assertEquals(AppPreferences(), store.data.first())
        coroutineScope {
            awaitAll(async { store.updateData { it.copy(theme = AppTheme.DARK) } },
                async { store.updateData { it.copy(language = AppLanguage.ITALIAN) } },
                async { store.updateData { it.withAlias("A".repeat(40), "Local") } })
        }
        val expected = store.data.first()
        assertEquals(AppTheme.DARK, expected.theme); assertEquals(AppLanguage.ITALIAN, expected.language)
        job.cancelAndJoin()
        val nextJob = SupervisorJob()
        try { assertEquals(expected, preferencesStore(folder.root, CoroutineScope(nextJob + Dispatchers.IO)).data.first()) }
        finally { nextJob.cancelAndJoin() }
    }
    @Test fun corruptPreferencesAreReportedAndPreserved() = runBlocking {
        val file = File(folder.root, "preferences.json").apply { writeText("{broken") }
        val job = SupervisorJob()
        try {
            val store = preferencesStore(folder.root, CoroutineScope(job + Dispatchers.IO))
            try { store.data.first(); fail() } catch (_: CorruptionException) { }
            assertEquals("{broken", file.readText())
        } finally { job.cancelAndJoin() }
    }
    @Test fun invalidSettingsCannotReplaceTheLastValidDocument() = runBlocking {
        val job = SupervisorJob()
        try {
            val store = preferencesStore(folder.root, CoroutineScope(job + Dispatchers.IO))
            store.updateData { it.copy(frequencyHours = 12) }
            try { store.updateData { it.copy(frequencyHours = 0) }; fail() } catch (_: IllegalArgumentException) { }
            assertEquals(12, store.data.first().frequencyHours)
        } finally { job.cancelAndJoin() }
    }
}
