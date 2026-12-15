// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data.local

import android.util.AtomicFile
import java.io.File
import kotlinx.serialization.json.Json
import org.myonionfamily.model.Relay

class RelayStore(directory: File) {
    private val file = AtomicFile(File(directory, "relays.json"))
    private val json = Json { ignoreUnknownKeys = true }
    fun load(): List<Relay> {
        if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) return emptyList()
        return json.decodeFromString(file.readFully().decodeToString())
    }
    fun save(nodes: List<Relay>) {
        val bytes = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Relay.serializer()), nodes).encodeToByteArray()
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }
}
