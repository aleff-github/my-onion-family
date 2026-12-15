// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.myonionfamily.R
import org.myonionfamily.model.Relay
import org.myonionfamily.model.isStale
import org.myonionfamily.model.sourceInstant
import java.text.NumberFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun HomeScreen(model: HomeViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    var adding by rememberSaveable { mutableStateOf(false) }
    var family by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var removing by remember { mutableStateOf<Relay?>(null) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.data_source), style = MaterialTheme.typography.bodySmall)
            Button(onClick = { model.clearSearch(); query = ""; family = false; adding = true },
                enabled = !state.busy && state.storageReady, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.add_node_family))
            }
            OutlinedButton(onClick = model::refresh,
                enabled = !state.busy && state.storageReady && state.nodes.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.refresh)) }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (!adding) NoticeText(state.notice)
            if (!state.storageReady && !state.busy) TextButton(onClick = model::retryStorage) {
                Text(stringResource(R.string.retry))
            }
            if (state.nodes.isEmpty() && !state.busy && state.storageReady) Text(stringResource(R.string.empty_nodes))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(state.nodes, key = { it.fingerprint }) { relay ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(relay.nickname, style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(status(relay)))
                            Text(stringResource(R.string.weight, relay.consensusWeight?.let {
                                NumberFormat.getIntegerInstance(locale).format(it)
                            } ?: stringResource(R.string.unknown)))
                            Text(stringResource(R.string.updated, timestamp(relay.published)), style = MaterialTheme.typography.bodySmall)
                            if (isStale(relay.published)) Text(stringResource(R.string.stale_data),
                                style = MaterialTheme.typography.bodySmall)
                            if (expanded == relay.fingerprint) {
                                Text(relay.fingerprint)
                                Text(stringResource(R.string.flags, relay.flags.joinToString().ifEmpty { stringResource(R.string.unknown) }))
                                Text(stringResource(R.string.tor_version, relay.version ?: stringResource(R.string.unknown)))
                                Text(stringResource(when (relay.recommendedVersion) { true -> R.string.recommended; false -> R.string.not_recommended; null -> R.string.unknown }))
                                Text(relay.addresses.joinToString())
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { expanded = if (expanded == relay.fingerprint) null else relay.fingerprint }) {
                                    Text(stringResource(if (expanded == relay.fingerprint) R.string.hide_details else R.string.details))
                                }
                                TextButton(onClick = { removing = relay }, enabled = !state.busy) {
                                    Text(stringResource(R.string.remove_node))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (adding) {
        AlertDialog(onDismissRequest = { if (!state.busy) { adding = false; model.clearSearch() } },
            title = { Text(stringResource(R.string.add_node_family)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!state.familyPreview) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !family, onClick = { family = false }, enabled = !state.busy,
                                label = { Text(stringResource(R.string.node)) })
                            FilterChip(selected = family, onClick = { family = true }, enabled = !state.busy,
                                label = { Text(stringResource(R.string.family)) })
                        }
                        OutlinedTextField(value = query, onValueChange = { query = it; model.clearSearch() },
                            label = { Text(stringResource(R.string.nickname_fingerprint)) }, singleLine = true,
                            enabled = !state.busy)
                        Button(onClick = { model.search(query) }, enabled = !state.busy) { Text(stringResource(R.string.search)) }
                    } else Text(stringResource(R.string.family_preview))
                    if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    NoticeText(state.notice)
                    LazyColumn(Modifier.heightIn(max = 240.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(state.candidates, key = { it.fingerprint }) { relay ->
                            Column {
                                Text(relay.nickname)
                                Text(relay.fingerprint, style = MaterialTheme.typography.bodySmall)
                                if (!state.familyPreview) TextButton(enabled = !state.busy, onClick = {
                                    if (family) model.previewFamily(relay) else { model.add(listOf(relay)); adding = false }
                                }) { Text(stringResource(if (family) R.string.preview_family else R.string.add_node)) }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (state.familyPreview) Button(enabled = !state.busy, onClick = {
                    model.add(state.candidates); adding = false
                }) { Text(stringResource(R.string.add_family)) }
            },
            dismissButton = { TextButton(enabled = !state.busy, onClick = { adding = false; model.clearSearch() }) {
                Text(stringResource(R.string.cancel))
            } })
    }
    removing?.let { relay ->
        AlertDialog(onDismissRequest = { removing = null }, title = { Text(stringResource(R.string.remove_node)) },
            text = { Text(stringResource(R.string.remove_confirmation, relay.nickname)) },
            confirmButton = { TextButton(onClick = { model.remove(relay); removing = null }) { Text(stringResource(R.string.remove_node)) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(stringResource(R.string.cancel)) } })
    }
}

private fun status(relay: Relay) = when (relay.running) {
    true -> R.string.running
    false -> R.string.not_running
    null -> R.string.unknown
}

@Composable
private fun timestamp(value: String?): String {
    val locale = LocalConfiguration.current.locales[0]
    val formatted = sourceInstant(value)?.atZone(ZoneId.systemDefault())
        ?.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(locale))
    return formatted ?: stringResource(R.string.unknown)
}

@Composable
private fun NoticeText(notice: Notice) {
    val id = when (notice) {
        Notice.NONE -> return
        Notice.INVALID -> R.string.invalid
        Notice.FAILED -> R.string.failed
        Notice.EMPTY -> R.string.no_results
        Notice.TRUNCATED -> R.string.truncated
        Notice.STORAGE -> R.string.storage_error
        Notice.SAVE_FAILED -> R.string.save_error
    }
    Text(stringResource(id), color = MaterialTheme.colorScheme.error)
}
