// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import org.myonionfamily.R
import org.myonionfamily.model.Relay
import org.myonionfamily.model.isStale
import org.myonionfamily.model.sourceInstant
import java.text.NumberFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RelayCard(relay: Relay, expanded: Boolean, busy: Boolean, onToggleDetails: () -> Unit, onRemove: () -> Unit,
    identity: String = relay.fingerprint.take(8), displayName: String = relay.nickname, onStatistics: () -> Unit = {}) {
    val locale = LocalConfiguration.current.locales[0]
    val weight = relay.consensusWeight?.let { NumberFormat.getIntegerInstance(locale).format(it) }
        ?: stringResource(R.string.unknown)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                Column(Modifier.padding(end = Spacing.small)) {
                    Text(displayName, style = MaterialTheme.typography.titleMedium)
                    if (displayName != relay.nickname) Text(relay.nickname, style = MaterialTheme.typography.labelMedium)
                    Text(stringResource(R.string.identity_hint, identity), style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusBadge(relay.running)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.large)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                    DetailLabel(stringResource(R.string.weight_label))
                    Text(weight, style = MaterialTheme.typography.titleMedium)
                }
                Column(Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                    DetailLabel(stringResource(R.string.updated_label))
                    Text(timestamp(relay.published), style = MaterialTheme.typography.bodyMedium)
                    if (isStale(relay.published)) {
                        val description = stringResource(R.string.stale_data)
                        InfoBadge(stringResource(R.string.stale_label),
                            modifier = Modifier.clearAndSetSemantics { contentDescription = description })
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onToggleDetails, modifier = Modifier.weight(1f, fill = false)) {
                    Text(stringResource(if (expanded) R.string.hide_details else R.string.details))
                    Spacer(Modifier.width(Spacing.tiny))
                    Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onStatistics) {
                    Icon(painterResource(R.drawable.ic_statistics), contentDescription = stringResource(R.string.statistics))
                }
                IconButton(onClick = onRemove, enabled = !busy) {
                    Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.remove_node),
                        tint = if (busy) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            AnimatedVisibility(visible = expanded) {
                RelayDetails(relay)
            }
        }
    }
}

@Composable
internal fun StatusBadge(running: Boolean?) {
    InfoBadge(
        text = stringResource(when (running) { true -> R.string.running; false -> R.string.not_running; null -> R.string.unknown }),
        containerColor = when (running) {
            true -> MaterialTheme.colorScheme.tertiaryContainer
            false -> MaterialTheme.colorScheme.secondaryContainer
            null -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = when (running) {
            true -> MaterialTheme.colorScheme.onTertiaryContainer
            false -> MaterialTheme.colorScheme.onSecondaryContainer
            null -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RelayDetails(relay: Relay) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.large)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
            DetailLabel(stringResource(R.string.fingerprint_label))
            SelectionContainer { Text(relay.fingerprint, fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            DetailLabel(stringResource(R.string.flags_label))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small),
                verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                if (relay.flags.isNullOrEmpty()) InfoBadge(stringResource(R.string.unknown))
                else relay.flags.forEach { InfoBadge(it) }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            DetailLabel(stringResource(R.string.version_label))
            Text(relay.version ?: stringResource(R.string.unknown), style = MaterialTheme.typography.bodyMedium)
            InfoBadge(stringResource(when (relay.recommendedVersion) {
                true -> R.string.recommended; false -> R.string.not_recommended; null -> R.string.unknown
            }))
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
            DetailLabel(stringResource(R.string.addresses_label))
            if (relay.addresses.isEmpty()) Text(stringResource(R.string.unknown), style = MaterialTheme.typography.bodyMedium)
            else SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                    relay.addresses.forEach { Text(it, fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        if (isStale(relay.published)) Text(stringResource(R.string.stale_data),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DetailLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun timestamp(value: String?): String {
    val locale = LocalConfiguration.current.locales[0]
    return sourceInstant(value)?.atZone(ZoneId.systemDefault())
        ?.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale))
        ?: stringResource(R.string.unknown)
}
