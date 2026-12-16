// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

const val MAX_JSON_BYTES = 4_194_304
class InvalidJsonException(message: String) : IOException(message)

/** Limit decoded bytes before parsing, including gzip-expanded HTTP bodies and private files. */
fun InputStream.readBoundedJson(): String {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer, 0, minOf(buffer.size, MAX_JSON_BYTES + 1 - output.size()))
        if (count < 0) break
        output.write(buffer, 0, count)
        if (output.size() > MAX_JSON_BYTES) throw InvalidJsonException("JSON exceeds size limit")
    }
    val text = try {
        Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(output.toByteArray())).toString()
    } catch (_: java.nio.charset.CharacterCodingException) { throw InvalidJsonException("Invalid JSON encoding") }
    // Not a JSON parser: constrain recursion/token memory before the serializer handles full syntax.
    var depth = 0
    var quoted = false
    var escaped = false
    var tokenLength = 0
    for (char in text) {
        if (quoted) {
            if (++tokenLength > 65_536) throw InvalidJsonException("JSON string exceeds limit")
            if (escaped) escaped = false
            else if (char == '\\') escaped = true
            else if (char == '"') quoted = false
        } else when (char) {
            '"' -> { quoted = true; tokenLength = 0 }
            '{', '[' -> if (++depth > 32) throw InvalidJsonException("JSON nesting exceeds limit")
            '}', ']' -> if (--depth < 0) throw InvalidJsonException("Invalid JSON nesting")
        }
    }
    if (depth != 0 || quoted) throw InvalidJsonException("Incomplete JSON")
    return text
}
