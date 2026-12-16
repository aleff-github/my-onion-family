// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.model

import kotlinx.serialization.Serializable

@Serializable enum class AppTheme { SYSTEM, LIGHT, DARK }
@Serializable enum class AppLanguage(val tag: String) { SYSTEM(""), ENGLISH("en"), ITALIAN("it") }
@Serializable enum class RelayOrder { ADDED, NAME, STATUS, WEIGHT }
@Serializable enum class AlertKind { OFFLINE, ONLINE, VERSION, FLAGS, WEIGHT }
@Serializable data class AppPreferences(
    val theme: AppTheme = AppTheme.SYSTEM,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val refreshOnOpen: Boolean = false,
    val background: Boolean = false,
    val frequencyHours: Int = 6,
    val wifiOnly: Boolean = true,
    val alerts: Set<AlertKind> = emptySet(),
    val weightDropPercent: Int = 25,
    val order: RelayOrder = RelayOrder.ADDED,
    val haptics: Boolean = true,
    val aliases: Map<String, String> = emptyMap()
) {
    fun validate() {
        require(frequencyHours in FREQUENCIES && weightDropPercent in THRESHOLDS)
        require(aliases.all { (fp, alias) -> RelayIdentity.fingerprint(fp) == fp && alias == alias.trim() &&
            alias.length in 1..40 && alias.none { it.isISOControl() } })
    }
    fun withAlias(fingerprint: String, alias: String): AppPreferences {
        val fp = requireNotNull(RelayIdentity.fingerprint(fingerprint))
        val name = alias.trim()
        return copy(aliases = aliases.toMutableMap().apply { if (name.isEmpty()) remove(fp) else put(fp, name) }).also { it.validate() }
    }
    companion object {
        val FREQUENCIES = listOf(1, 3, 6, 12, 24)
        val THRESHOLDS = listOf(10, 25, 50)
    }
}
fun AppPreferences.displayName(relay: Relay) = aliases[relay.fingerprint] ?: relay.nickname
fun AppPreferences.sort(nodes: List<Relay>): List<Relay> = when (order) {
    RelayOrder.ADDED -> nodes
    RelayOrder.NAME -> nodes.sortedWith(compareBy<Relay> { displayName(it).lowercase(java.util.Locale.ROOT) }.thenBy { it.fingerprint })
    RelayOrder.STATUS -> nodes.sortedWith(compareBy<Relay> { when (it.running) { true -> 0; false -> 1; null -> 2 } }.thenBy { displayName(it) }.thenBy { it.fingerprint })
    RelayOrder.WEIGHT -> nodes.sortedWith(compareByDescending<Relay> { it.consensusWeight ?: -1L }.thenBy { it.fingerprint })
}
