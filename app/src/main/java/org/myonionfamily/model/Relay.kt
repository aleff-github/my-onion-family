// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.util.Locale

@Serializable
data class Relay(
    val fingerprint: String,
    val nickname: String,
    val running: Boolean? = null,
    val flags: List<String>? = null,
    @SerialName("consensus_weight") val consensusWeight: Long? = null,
    val version: String? = null,
    @SerialName("or_addresses") val addresses: List<String> = emptyList(),
    @SerialName("recommended_version") val recommendedVersion: Boolean? = null,
    val published: String? = null,
    @SerialName("last_restarted") val lastRestarted: String? = null,
    @SerialName("advertised_bandwidth") val advertisedBandwidth: Long? = null,
    @SerialName("observed_bandwidth") val observedBandwidth: Long? = null,
    @SerialName("effective_family") val effectiveFamily: List<String>? = null,
    val measured: Boolean? = null
) {
    /** Same validation for network responses, imported snapshots and monitoring checkpoints. */
    fun validate() {
        require(RelayIdentity.fingerprint(fingerprint) != null)
        require(nickname.length <= 19 && RelayIdentity.validNickname(nickname))
        require(consensusWeight == null || consensusWeight >= 0)
        require(advertisedBandwidth == null || advertisedBandwidth >= 0)
        require(observedBandwidth == null || observedBandwidth >= 0)
        require(published == null || sourceInstant(published) != null)
        require(lastRestarted == null || sourceInstant(lastRestarted) != null)
        fun safeText(value: String, limit: Int) = value.length in 1..limit && value.none { it.isISOControl() }
        require(version == null || safeText(version, 128))
        require(flags == null || (flags.size <= 64 && flags.all { safeText(it, 64) }))
        require(addresses.size <= 16 && addresses.all { safeText(it, 128) })
        require(effectiveFamily == null || (effectiveFamily.size <= 10_000 &&
            effectiveFamily.all { RelayIdentity.fingerprint(it) != null }))
    }
}

@Serializable
data class RelayResponse(
    val version: String,
    @SerialName("relays_published") val published: String? = null,
    val relays: List<Relay>,
    @SerialName("relays_truncated") val truncated: Int = 0,
    @SerialName("relays_skipped") val skipped: Int = 0
)

object RelayIdentity {
    private val hex = Regex("[0-9a-fA-F]{40}")
    private val nickname = Regex("[a-zA-Z0-9]{1,19}")
    fun fingerprint(value: String): String? =
        value.trim().removePrefix("$").takeIf(hex::matches)?.uppercase(Locale.ROOT)
    fun validNickname(value: String) = nickname.matches(value.trim())
    // Onionoo hashes the binary 20-byte identity, not its textual representation.
    fun lookupHash(value: String): String {
        val normalized = requireNotNull(fingerprint(value))
        val bytes = normalized.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return MessageDigest.getInstance("SHA-1").digest(bytes)
            .joinToString("") { "%02X".format(Locale.ROOT, it.toInt() and 255) }
    }
}

fun mergeRelays(existing: List<Relay>, incoming: List<Relay>): List<Relay> {
    val merged = linkedMapOf<String, Relay>()
    (existing.asSequence() + incoming.asSequence()).forEach { relay ->
        relay.validate()
        val normalized = relay.copy(fingerprint = requireNotNull(RelayIdentity.fingerprint(relay.fingerprint)))
        val previousTime = sourceInstant(merged[normalized.fingerprint]?.published)
        val incomingTime = sourceInstant(normalized.published)
        if (previousTime == null || (incomingTime != null && !previousTime.isAfter(incomingTime))) {
            merged[normalized.fingerprint] = normalized
        }
    }
    return merged.values.toList()
}
