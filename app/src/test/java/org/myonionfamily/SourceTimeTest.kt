// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test
import org.myonionfamily.model.*

class SourceTimeTest {
    @Test fun timestampsAreStrictUtcAndStalenessIsExplicit() {
        val now = Instant.parse("2026-01-02T01:00:00Z")
        assertEquals(Instant.parse("2026-01-01T01:00:00Z"), sourceInstant("2026-01-01 01:00:00"))
        assertNull(sourceInstant("2026-02-30 01:00:00"))
        assertNull(sourceInstant(null))
        assertFalse(isStale("2026-01-01 01:00:00", now))
        assertTrue(isStale("2026-01-01 00:59:59", now))
        assertTrue(isStale(null, now))
    }
}
