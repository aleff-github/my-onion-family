// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data

import org.junit.Assert.*
import org.junit.Test

class BoundedJsonTest {
    @Test fun limitsApplyBeforeRecursiveParsingWithoutConfusingQuotedDelimiters() {
        val valid = """{"text":"[}\"\\","values":[null,0]}"""
        assertEquals(valid, valid.byteInputStream().readBoundedJson())
        for (text in listOf("[".repeat(33) + "0" + "]".repeat(33), "\"" + "x".repeat(65_537) + "\"",
            " ".repeat(MAX_JSON_BYTES + 1), "{\"incomplete\":")) {
            assertThrows(InvalidJsonException::class.java) { text.byteInputStream().readBoundedJson() }
        }
        val boundary = "[]" + " ".repeat(MAX_JSON_BYTES - 2)
        assertEquals(MAX_JSON_BYTES, boundary.byteInputStream().readBoundedJson().length)
        assertThrows(InvalidJsonException::class.java) { byteArrayOf(0xc3.toByte(), 0x28).inputStream().readBoundedJson() }
    }
}
