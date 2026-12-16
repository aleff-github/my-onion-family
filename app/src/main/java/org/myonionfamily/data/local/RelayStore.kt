// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data.local

import android.util.AtomicFile
import java.io.File
import kotlinx.serialization.json.Json
import org.myonionfamily.data.MAX_JSON_BYTES
import org.myonionfamily.data.readBoundedJson
import org.myonionfamily.model.Relay
import org.myonionfamily.model.mergeRelays

interface RelayStorage {
    fun load(): List<Relay>
    fun save(nodes: List<Relay>)
}

class RelayStore(directory: File) : RelayStorage {
    private val file = AtomicFile(File(directory, "relays.json"))
    private val json = Json { ignoreUnknownKeys = true }
    override fun load(): List<Relay> {
        if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) return emptyList()
        return mergeRelays(emptyList(), json.decodeFromString(file.openRead().use { it.readBoundedJson() }))
    }
    override fun save(nodes: List<Relay>) {
        val bytes = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Relay.serializer()),
            mergeRelays(emptyList(), nodes)).encodeToByteArray()
        require(bytes.size <= MAX_JSON_BYTES)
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
