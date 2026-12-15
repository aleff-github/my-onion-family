// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.myonionfamily.R
import org.myonionfamily.model.Relay

@Composable
fun HomeScreen(model: HomeViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    var family by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var removing by remember { mutableStateOf<Relay?>(null) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }

    HomeContent(
        state = state, expanded = expanded, showNotice = !adding,
        onAdd = { model.clearSearch(); query = ""; family = false; adding = true },
        onRefresh = model::refresh, onRetry = model::retryStorage,
        onToggleDetails = { expanded = if (expanded == it.fingerprint) null else it.fingerprint },
        onRemove = { removing = it }
    )
    if (adding) {
        AddRelayDialog(
            state = state, query = query, family = family,
            onQueryChange = { query = it; model.clearSearch() }, onFamilyChange = { family = it },
            onSearch = { model.search(query) },
            onSelect = { relay ->
                if (family) model.previewFamily(relay) else { model.add(listOf(relay)); adding = false }
            },
            onConfirmFamily = { model.add(state.candidates); adding = false },
            onDismiss = { if (!state.busy) { adding = false; model.clearSearch() } }
        )
    }
    removing?.let { relay ->
        AlertDialog(
            onDismissRequest = { removing = null },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.remove_node)) },
            text = { Text(stringResource(R.string.remove_confirmation, relay.nickname)) },
            confirmButton = {
                TextButton(onClick = { model.remove(relay); removing = null }, enabled = !state.busy,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text(stringResource(R.string.remove_node))
                }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

/** Presentation only: all actions are delegated to HomeScreen and its existing ViewModel. */
@Composable
internal fun HomeContent(
    state: HomeState,
    expanded: String?,
    showNotice: Boolean,
    onAdd: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onToggleDetails: (Relay) -> Unit,
    onRemove: (Relay) -> Unit
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = {
        Surface(tonalElevation = 2.dp) {
            Box(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.Center) {
                Button(onClick = onAdd, enabled = !state.busy && state.storageReady,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(Spacing.large).heightIn(min = 56.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(Spacing.small))
                    Text(stringResource(R.string.add_node_family), textAlign = TextAlign.Center)
                }
            }
        }
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                contentPadding = PaddingValues(horizontal = Spacing.large, vertical = Spacing.extraLarge),
                verticalArrangement = Arrangement.spacedBy(Spacing.large)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
                        Text(stringResource(R.string.data_source), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        Text(stringResource(R.string.monitored_relays), style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f))
                        TextButton(onClick = onRefresh,
                            enabled = !state.busy && state.storageReady && state.nodes.isNotEmpty()) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(Spacing.tiny))
                            Text(stringResource(R.string.refresh))
                        }
                    }
                }
                if (state.busy) item { LoadingIndicator() }
                if (showNotice && state.notice != Notice.NONE) item { NoticePanel(state.notice) }
                if (!state.storageReady && !state.busy) item {
                    OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
                }
                if (state.nodes.isEmpty() && !state.busy && state.storageReady) item { EmptyRelays() }
                items(state.nodes, key = { it.fingerprint }) { relay ->
                    RelayCard(relay, expanded == relay.fingerprint, state.busy,
                        onToggleDetails = { onToggleDetails(relay) }, onRemove = { onRemove(relay) })
                }
            }
        }
    }
}

@Composable
private fun EmptyRelays() {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.spacious), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(Icons.AutoMirrored.Outlined.List, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(Spacing.large).size(28.dp))
            }
            Text(stringResource(R.string.empty_nodes), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(stringResource(R.string.empty_description), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}
