// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.CorruptionException
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.myonionfamily.model.AppPreferences
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/** Typed JSON DataStore reuses the existing serializer and avoids a second preferences format. */
class JsonStoreSerializer<T>(override val defaultValue: T, private val serializer: KSerializer<T>,
    private val validate: (T) -> Unit = {}) : Serializer<T> {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    override suspend fun readFrom(input: InputStream): T = try {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (output.size() + count > 4_194_304) throw CorruptionException("Local settings too large")
            output.write(buffer, 0, count)
        }
        json.decodeFromString(serializer, output.toString(Charsets.UTF_8.name())).also(validate)
    } catch (e: SerializationException) { throw CorruptionException("Malformed local settings", e) }
      catch (e: IllegalArgumentException) { throw CorruptionException("Invalid local settings", e) }
    override suspend fun writeTo(t: T, output: OutputStream) {
        validate(t)
        val bytes = json.encodeToString(serializer, t).encodeToByteArray()
        require(bytes.size <= 4_194_304)
        output.write(bytes)
    }
}
fun preferencesStore(directory: File, scope: CoroutineScope): DataStore<AppPreferences> = DataStoreFactory.create(
    serializer = JsonStoreSerializer(AppPreferences(), AppPreferences.serializer(), AppPreferences::validate),
    scope = scope, produceFile = { File(directory, "preferences.json") })
