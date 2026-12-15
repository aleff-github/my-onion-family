// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import org.junit.Assert.*
import org.junit.Test
import org.myonionfamily.model.*
import java.time.Instant

class HistoryTest {
    private val fp = "A".repeat(40)
    private val graph = GraphHistory("2026-01-01 00:00:00", "2026-01-01 02:00:00", 3600, 2.0, listOf(10, null, 20))

    @Test fun midpointTimestampsScaleAndGapsArePreserved() {
        val points = graph.points()
        assertEquals(Instant.parse("2026-01-01T01:00:00Z"), points[1].time)
        assertNull(points[1].value)
        assertEquals(40.0, points[2].value!!, 0.0)
        val zero = graph.copy(factor = 0.0).points()
        assertEquals(0.0, zero.first().value!!, 0.0)
        assertNull(zero[1].value)
    }
    @Test fun summaryUsesOnlyObservedBinsAndDoesNotExtrapolateTraffic() {
        val summary = summarize(graph, bandwidth = true)
        assertEquals(30.0, summary.mean!!, 0.0)
        assertEquals(40.0, summary.peak!!, 0.0)
        assertEquals(100.0, summary.changePercent!!, 0.0)
        assertEquals(216000.0, summary.trafficBytes!!, 0.0)
        assertEquals(2.0 / 3, summary.coverage, 0.0)
        assertNull(summarize(graph).trafficBytes)
    }
    @Test fun allMissingAndZeroBaselineRemainExplicit() {
        val empty = summarize(graph.copy(values = listOf(null, null, null)), true)
        assertNull(empty.mean); assertNull(empty.peak); assertNull(empty.changePercent); assertNull(empty.trafficBytes)
        assertEquals(0.0, empty.coverage, 0.0)
        val zero = summarize(graph.copy(factor = 0.0), true)
        assertEquals(0.0, zero.mean!!, 0.0); assertEquals(0.0, zero.trafficBytes!!, 0.0)
        assertNull(zero.changePercent)
    }
    @Test fun overflowingAggregatesAreUnavailableInsteadOfInfinite() {
        val summary = summarize(graph.copy(factor = Double.MAX_VALUE, values = listOf(1, null, 1)), true)
        assertNull(summary.mean); assertNull(summary.trafficBytes)
        assertEquals(Double.MAX_VALUE, summary.peak!!, 0.0)
    }
    @Test fun malformedGraphsAreRejected() {
        listOf(graph.copy(first = "2026-02-30 00:00:00"), graph.copy(last = graph.first), graph.copy(interval = 0),
            graph.copy(factor = -1.0), graph.copy(factor = Double.NaN), graph.copy(factor = Double.MAX_VALUE),
            graph.copy(count = 4), graph.copy(values = emptyList()), graph.copy(values = listOf(1000, null, 20)),
            graph.copy(values = listOf(-1, null, 20))).forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) { invalid.validate() }
        }
        assertThrows(IllegalArgumentException::class.java) { graph.validate(fraction = true) }
        graph.copy(factor = 0.0).validate(fraction = true)
    }
    @Test fun freshnessUsesLastObservedBinEndNotTheFinalNullOrMidpoint() {
        val longBins = GraphHistory("2026-01-01 00:00:00", "2026-01-11 00:00:00", 432000, 1.0, listOf(1, null, null))
        assertFalse(longBins.isOld(Instant.parse("2026-01-03T00:00:00Z")))
        assertTrue(longBins.isOld(Instant.parse("2026-01-05T00:00:00Z")))
    }
    @Test fun identityPrefixesDisambiguateEqualNicknamesAndTotalsIgnoreUnknowns() {
        val first = Relay(fp, "Test", true, consensusWeight = 25, advertisedBandwidth = 100,
            published = "2026-01-01 01:00:00", lastRestarted = "2026-01-01 00:00:00")
        val second = Relay("AAAAAAAAAAAA" + "B".repeat(28), "test", null)
        assertEquals(16, identityPrefix(first, listOf(first, second)).length)
        assertEquals(8, identityPrefix(first, listOf(first)).length)
        assertEquals(RelayTotals(1, 0, 1, 25.0, 100.0), relayTotals(listOf(first, second)))
        assertEquals(3600L, first.sessionUptimeSeconds())
        assertNull(first.copy(running = false).sessionUptimeSeconds())
        assertNull(first.copy(lastRestarted = "2026-01-02 00:00:00").sessionUptimeSeconds())
        assertNull(relayTotals(listOf(second)).weight)
    }
}
