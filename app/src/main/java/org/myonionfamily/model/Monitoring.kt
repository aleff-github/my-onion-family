// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.model

import kotlinx.serialization.Serializable
import java.time.Instant

@Serializable enum class MonitorOutcome { NEVER, SUCCESS, NETWORK_ERROR, STORAGE_ERROR }
@Serializable data class MonitorLedger(
    val attemptedAt: Long = 0,
    val succeededAt: Long = 0,
    val outcome: MonitorOutcome = MonitorOutcome.NEVER,
    val baseline: Map<String, Relay> = emptyMap()
) {
    fun validate() {
        require(attemptedAt >= 0 && succeededAt >= 0)
        require(baseline.all { (fp, relay) -> RelayIdentity.fingerprint(fp) == fp && relay.fingerprint == fp })
        baseline.values.forEach(Relay::validate)
    }
}
data class RelayAlert(val relay: Relay, val kinds: Set<AlertKind>)

/** Only newer, fresh, explicit observations may generate a change notification. */
fun relayAlerts(previous: Relay?, current: Relay, preferences: AppPreferences, now: Instant): Set<AlertKind> {
    val fresh = sourceInstant(current.published) ?: return emptySet()
    if (fresh.isBefore(now.minusSeconds(86_400)) || fresh.isAfter(now.plusSeconds(600))) return emptySet()
    if (previous == null || previous.fingerprint != current.fingerprint) return emptySet()
    val before = sourceInstant(previous.published) ?: return emptySet()
    if (!fresh.isAfter(before) || before.isBefore(now.minusSeconds(86_400))) return emptySet()
    val changes = mutableSetOf<AlertKind>()
    if (previous.running == true && current.running == false) changes += AlertKind.OFFLINE
    if (previous.running == false && current.running == true) changes += AlertKind.ONLINE
    if (previous.recommendedVersion == true && current.recommendedVersion == false) changes += AlertKind.VERSION
    if (previous.flags != null && current.flags != null && previous.flags.toSet() != current.flags.toSet()) changes += AlertKind.FLAGS
    val oldWeight = previous.consensusWeight
    val newWeight = current.consensusWeight
    if (oldWeight != null && oldWeight > 0 && newWeight != null && newWeight >= 0 &&
        (oldWeight - newWeight).toDouble() / oldWeight * 100 >= preferences.weightDropPercent) changes += AlertKind.WEIGHT
    return changes.intersect(preferences.alerts)
}
fun automaticRefreshDue(lastAttempt: Long, now: Long) = lastAttempt == 0L || now < lastAttempt || now - lastAttempt >= 3_600_000L
