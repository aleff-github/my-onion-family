// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import org.junit.Assert.*
import org.junit.Test
import org.myonionfamily.model.*
import java.time.Instant

class MonitoringTest {
    private val now = Instant.parse("2026-01-02T03:00:00Z")
    private val before = Relay("A".repeat(40), "Test", true, flags = listOf("Running", "Guard"), consensusWeight = 100,
        recommendedVersion = true, published = "2026-01-02 01:00:00")
    private val after = before.copy(running = false, flags = listOf("Guard"), consensusWeight = 75,
        recommendedVersion = false, published = "2026-01-02 02:00:00")
    private val preferences = AppPreferences(alerts = AlertKind.entries.toSet())
    @Test fun explicitNewFreshChangesProduceEachRequestedEventOnce() {
        assertEquals(setOf(AlertKind.OFFLINE, AlertKind.VERSION, AlertKind.FLAGS, AlertKind.WEIGHT), relayAlerts(before, after, preferences, now))
        assertTrue(relayAlerts(after, after, preferences, now).isEmpty())
        assertEquals(setOf(AlertKind.ONLINE), relayAlerts(after, after.copy(running = true, published = "2026-01-02 03:00:00"), preferences, now))
    }
    @Test fun firstUnknownStaleFutureAndOlderObservationsCannotAlert() {
        assertTrue(relayAlerts(null, after, preferences, now).isEmpty())
        listOf(after.copy(published = before.published), after.copy(published = "2026-01-01 01:00:00"),
            after.copy(published = "2026-01-03 01:00:00"), after.copy(published = null)).forEach {
            assertTrue(relayAlerts(before, it, preferences, now).isEmpty())
        }
        assertTrue(relayAlerts(before.copy(published = "2025-01-01 00:00:00"), after, preferences, now).isEmpty())
        val missing = after.copy(running = null, flags = null, consensusWeight = null, recommendedVersion = null)
        assertTrue(relayAlerts(before, missing, preferences, now).isEmpty())
        assertTrue(relayAlerts(missing, after.copy(published = "2026-01-02 03:00:00"), preferences, now).isEmpty())
    }
    @Test fun thresholdFlagsOrderAndUserChoicesAreRespected() {
        assertTrue(relayAlerts(before, before.copy(flags = before.flags!!.reversed(), consensusWeight = 76,
            published = after.published), preferences, now).isEmpty())
        assertEquals(setOf(AlertKind.WEIGHT), relayAlerts(before, after, preferences.copy(alerts = setOf(AlertKind.WEIGHT)), now))
        assertFalse(AlertKind.WEIGHT in relayAlerts(before, after, preferences.copy(weightDropPercent = 50), now))
        assertFalse(AlertKind.WEIGHT in relayAlerts(before.copy(consensusWeight = 0), after.copy(consensusWeight = 0), preferences, now))
        assertTrue(relayAlerts(before, after, AppPreferences(), now).isEmpty())
    }
    @Test fun automaticUpdatesAreHourlyAndRecoverFromClockRollback() {
        assertTrue(automaticRefreshDue(0, 100))
        assertFalse(automaticRefreshDue(100, 3_600_099))
        assertTrue(automaticRefreshDue(100, 3_600_100))
        assertTrue(automaticRefreshDue(200, 100))
    }
    @Test fun aliasesAreLocalValidatedAndOrderIsStable() {
        val second = before.copy(fingerprint = "B".repeat(40), nickname = "Alpha", running = null, consensusWeight = null)
        val prefs = preferences.withAlias(before.fingerprint.lowercase(), " Local ")
        assertEquals("Local", prefs.displayName(before)); assertEquals("Test", before.nickname)
        assertEquals(listOf(second, before), prefs.copy(order = RelayOrder.NAME).sort(listOf(before, second)))
        assertEquals(listOf(before, second), prefs.copy(order = RelayOrder.WEIGHT).sort(listOf(second, before)))
        assertEquals(listOf(before, second), prefs.copy(order = RelayOrder.STATUS).sort(listOf(second, before)))
        assertEquals("Test", prefs.withAlias(before.fingerprint, " ").displayName(before))
        assertThrows(IllegalArgumentException::class.java) { prefs.withAlias(before.fingerprint, "a".repeat(41)) }
        assertThrows(IllegalArgumentException::class.java) { prefs.withAlias(before.fingerprint, "a\nb") }
        assertThrows(IllegalArgumentException::class.java) { prefs.copy(frequencyHours = 0).validate() }
    }
}
