// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

@Serializable
enum class HistoryEndpoint(val path: String) { BANDWIDTH("bandwidth"), WEIGHTS("weights"), UPTIME("uptime") }
enum class HistoryPeriod(val key: String) { MONTH("1_month"), SIX_MONTHS("6_months"), YEAR("1_year"), FIVE_YEARS("5_years") }
enum class HistoryMetric(val endpoint: HistoryEndpoint, val fraction: Boolean = false) {
    READ(HistoryEndpoint.BANDWIDTH), WRITE(HistoryEndpoint.BANDWIDTH),
    UPTIME(HistoryEndpoint.UPTIME, true), WEIGHT(HistoryEndpoint.WEIGHTS),
    GUARD(HistoryEndpoint.WEIGHTS, true), MIDDLE(HistoryEndpoint.WEIGHTS, true),
    EXIT(HistoryEndpoint.WEIGHTS, true), WEIGHT_FRACTION(HistoryEndpoint.WEIGHTS, true);
    val bandwidth get() = this == READ || this == WRITE
    val estimated get() = this == GUARD || this == MIDDLE || this == EXIT || this == WEIGHT_FRACTION
}

@Serializable
data class GraphHistory(
    val first: String, val last: String, val interval: Long, val factor: Double,
    val values: List<Int?>, val count: Int? = null
) {
    fun validate(fraction: Boolean = false) {
        val start = requireNotNull(sourceInstant(first))
        val end = requireNotNull(sourceInstant(last))
        require(interval in 1..315_576_000L && values.size in 1..10_000)
        require(factor.isFinite() && factor >= 0 && (count == null || count == values.size))
        require(start.plusSeconds(interval * (values.size - 1)) == end)
        values.forEach { raw ->
            if (raw != null) {
                require(raw in 0..999)
                val value = raw * factor
                require(value.isFinite() && (!fraction || value <= 1.000001))
            }
        }
    }
    fun points(): List<HistoryPoint> {
        validate()
        val start = requireNotNull(sourceInstant(first))
        return values.mapIndexed { index, value -> HistoryPoint(start.plusSeconds(index * interval), value?.times(factor)) }
    }
    fun isOld(now: Instant = Instant.now()): Boolean {
        val index = values.indexOfLast { it != null }
        return index < 0 || requireNotNull(sourceInstant(first)).plusSeconds(index * interval + interval / 2)
            .isBefore(now.minusSeconds(86_400))
    }
}

data class HistoryPoint(val time: Instant, val value: Double?)
data class SeriesSummary(val mean: Double?, val peak: Double?, val changePercent: Double?,
    val trafficBytes: Double?, val coverage: Double, val observed: Int, val total: Int)

fun summarize(graph: GraphHistory, bandwidth: Boolean = false): SeriesSummary {
    graph.validate()
    var observed = 0
    var first = 0.0
    var last = 0.0
    var sum = 0.0
    var peak = 0.0
    for (raw in graph.values) {
        if (raw == null) continue
        val value = raw * graph.factor
        if (observed++ == 0) first = value
        last = value
        sum += value
        peak = maxOf(peak, value)
    }
    val change = if (observed >= 2 && first != 0.0)
        ((last - first) / first * 100).takeIf { it.isFinite() } else null
    return SeriesSummary(if (observed > 0) (sum / observed).takeIf { it.isFinite() } else null,
        peak.takeIf { observed > 0 }, change,
        if (bandwidth && observed > 0) (sum * graph.interval).takeIf { it.isFinite() } else null,
        observed.toDouble() / graph.values.size, observed, graph.values.size)
}

@Serializable
data class RelayHistory(
    val fingerprint: String,
    @SerialName("read_history") val read: Map<String, GraphHistory> = emptyMap(),
    @SerialName("write_history") val write: Map<String, GraphHistory> = emptyMap(),
    val uptime: Map<String, GraphHistory> = emptyMap(),
    @SerialName("consensus_weight") val weight: Map<String, GraphHistory> = emptyMap(),
    @SerialName("consensus_weight_fraction") val weightFraction: Map<String, GraphHistory> = emptyMap(),
    @SerialName("guard_probability") val guard: Map<String, GraphHistory> = emptyMap(),
    @SerialName("middle_probability") val middle: Map<String, GraphHistory> = emptyMap(),
    @SerialName("exit_probability") val exit: Map<String, GraphHistory> = emptyMap()
) {
    fun series(metric: HistoryMetric) = when (metric) {
        HistoryMetric.READ -> read; HistoryMetric.WRITE -> write; HistoryMetric.UPTIME -> uptime
        HistoryMetric.WEIGHT -> weight; HistoryMetric.WEIGHT_FRACTION -> weightFraction
        HistoryMetric.GUARD -> guard; HistoryMetric.MIDDLE -> middle; HistoryMetric.EXIT -> exit
    }
    fun validate() {
        require(RelayIdentity.fingerprint(fingerprint) == fingerprint)
        HistoryMetric.entries.forEach { metric -> series(metric).values.forEach { it.validate(metric.fraction) } }
    }
}

@Serializable
data class HistoryResponse(val version: String, @SerialName("relays_published") val published: String,
    val relays: List<RelayHistory>, @SerialName("relays_truncated") val truncated: Int = 0,
    @SerialName("relays_skipped") val skipped: Int = 0)

@Serializable
data class HistorySnapshot(val endpoint: HistoryEndpoint, val fingerprint: String,
    val published: String, val fetchedAt: Long, val relay: RelayHistory?) {
    fun validate() {
        require(RelayIdentity.fingerprint(fingerprint) == fingerprint && sourceInstant(published) != null && fetchedAt >= 0)
        require(relay == null || relay.fingerprint == fingerprint)
        relay?.validate()
    }
    fun graph(metric: HistoryMetric, period: HistoryPeriod) = relay?.series(metric)?.get(period.key)
}

data class RelayTotals(val running: Int, val stopped: Int, val unknown: Int, val weight: Double?, val bandwidth: Double?)
fun relayTotals(nodes: List<Relay>) = RelayTotals(nodes.count { it.running == true }, nodes.count { it.running == false },
    nodes.count { it.running == null }, nodes.mapNotNull { it.consensusWeight?.toDouble() }.takeIf { it.isNotEmpty() }?.sum(),
    nodes.mapNotNull { it.advertisedBandwidth?.toDouble() }.takeIf { it.isNotEmpty() }?.sum())

fun Relay.sessionUptimeSeconds(): Long? {
    if (running != true) return null
    val start = sourceInstant(lastRestarted) ?: return null
    val end = sourceInstant(published) ?: return null
    return (end.epochSecond - start.epochSecond).takeIf { it >= 0 }
}

fun identityPrefix(relay: Relay, nodes: List<Relay>): String {
    val others = nodes.filter { it.fingerprint != relay.fingerprint && it.nickname.equals(relay.nickname, ignoreCase = true) }
    val size = (8..40 step 4).first { length -> others.none { it.fingerprint.take(length) == relay.fingerprint.take(length) } }
    return relay.fingerprint.take(size)
}
