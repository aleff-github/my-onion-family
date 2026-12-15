// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data.local

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.myonionfamily.model.*

interface HistoryStorage {
    fun load(fingerprint: String, endpoint: HistoryEndpoint): HistorySnapshot?
    fun save(snapshot: HistorySnapshot)
}

class HistoryStore(directory: File) : HistoryStorage {
    private val directory = File(directory, "history")
    private val json = Json { ignoreUnknownKeys = true }
    private fun file(fp: String, endpoint: HistoryEndpoint): AtomicFile {
        val identity = requireNotNull(RelayIdentity.fingerprint(fp))
        return AtomicFile(File(directory, "$identity-${endpoint.path}.json"))
    }
    override fun load(fingerprint: String, endpoint: HistoryEndpoint): HistorySnapshot? {
        val file = file(fingerprint, endpoint)
        if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) return null
        val bytes = file.openRead().use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (output.size() + count > 4_194_304) throw IOException("History cache too large")
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        return json.decodeFromString<HistorySnapshot>(bytes.decodeToString()).also {
            it.validate()
            require(it.fingerprint == RelayIdentity.fingerprint(fingerprint) && it.endpoint == endpoint)
        }
    }
    override fun save(snapshot: HistorySnapshot) {
        snapshot.validate()
        val bytes = json.encodeToString(snapshot).encodeToByteArray()
        require(bytes.size <= 4_194_304)
        val file = file(snapshot.fingerprint, snapshot.endpoint)
        val stream = file.startWrite()
        try { stream.write(bytes); file.finishWrite(stream) }
        catch (e: Exception) { file.failWrite(stream); throw e }
        // Bounded, disposable historical cache; the monitored relay list is stored separately.
        val files = directory.listFiles()?.filter { it.extension == "json" }?.sortedBy { it.lastModified() }.orEmpty()
        var size = files.sumOf { it.length() }
        for (old in files) {
            if (size <= 32L * 1024 * 1024) break
            if (old != file.baseFile) { val length = old.length(); if (old.delete()) size -= length }
        }
    }
}
