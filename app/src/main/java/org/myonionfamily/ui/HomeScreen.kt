// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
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
import org.myonionfamily.model.*

@Composable
fun HomeScreen(model: HomeViewModel, initialRelay: String? = null) {
    val rawState by model.state.collectAsStateWithLifecycle()
    val preferences by model.preferences.collectAsStateWithLifecycle()
    val sorted = remember(rawState.nodes, preferences.value.order, preferences.value.aliases) {
        preferences.value.sort(rawState.nodes)
    }
    val state = rawState.copy(nodes = sorted)
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = settingsOpen) { settingsOpen = false }
    var adding by rememberSaveable { mutableStateOf(false) }
    var family by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var removing by remember { mutableStateOf<Relay?>(null) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }

    var selected by rememberSaveable { mutableStateOf(initialRelay) }
    val history by model.history.collectAsStateWithLifecycle()
    val selectedIndex = state.nodes.indexOfFirst { it.fingerprint == selected }
    LaunchedEffect(selected, selectedIndex >= 0) {
        if (selected == null) model.closeHistory()
        else if (selectedIndex >= 0) model.loadHistory(requireNotNull(selected))
    }
    BackHandler(enabled = selectedIndex >= 0) { selected = null }
    if (settingsOpen) { SettingsScreen(model, onBack = { settingsOpen = false }); return }
    if (selectedIndex >= 0) {
        RelayScreen(state.nodes, selectedIndex,
            if (history.fingerprint == selected) history else HistoryState(loading = true), initialTab = 1,
            onBack = { selected = null }, onSelect = { selected = it.fingerprint },
            onRefresh = { model.refresh(); selected?.let { model.loadHistory(it, force = true) } },
            detailsBusy = state.busy, notice = state.notice, aliases = preferences.value.aliases)
        return
    }
    HomeContent(
        state = state, expanded = expanded, showNotice = !adding,
        onAdd = { model.clearSearch(); query = ""; family = false; adding = true },
        onRefresh = model::refresh, onRetry = model::retryStorage,
        onToggleDetails = { expanded = if (expanded == it.fingerprint) null else it.fingerprint },
        onRemove = { removing = it }, onStatistics = { selected = it.fingerprint },
        onSettings = { settingsOpen = true }, aliases = preferences.value.aliases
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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeContent(
    state: HomeState,
    expanded: String?,
    showNotice: Boolean,
    onAdd: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onToggleDetails: (Relay) -> Unit,
    onRemove: (Relay) -> Unit,
    onStatistics: (Relay) -> Unit = {},
    onSettings: () -> Unit = {}, aliases: Map<String, String> = emptyMap()
) {
    val haptic = rememberAppHaptic()
    val refresh = {
        if (!state.busy && state.storageReady && state.nodes.isNotEmpty()) {
            haptic()
            onRefresh()
        }
    }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = {
        TopAppBar(title = { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge) },
            actions = { IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, stringResource(R.string.settings)) } })
    }, bottomBar = {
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
        PullToRefreshBox(isRefreshing = state.busy, onRefresh = refresh,
            modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                contentPadding = PaddingValues(horizontal = Spacing.large, vertical = Spacing.extraLarge),
                verticalArrangement = Arrangement.spacedBy(Spacing.large)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        Text(stringResource(R.string.data_source), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (state.nodes.isNotEmpty()) item { RelaySummary(state.nodes) }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        Text(stringResource(R.string.monitored_relays), style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f))
                        TextButton(onClick = refresh,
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
                    RelaySwipeActions(enabled = !state.busy, onStatistics = { onStatistics(relay) },
                        onRemove = { onRemove(relay) }, modifier = Modifier.animateItem()) {
                        RelayCard(relay, expanded == relay.fingerprint, state.busy,
                            onToggleDetails = { onToggleDetails(relay) }, onRemove = { onRemove(relay) },
                            identity = identityPrefix(relay, state.nodes), displayName = aliases[relay.fingerprint] ?: relay.nickname, onStatistics = { onStatistics(relay) })
                    }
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

@Composable
private fun RelaySummary(nodes: List<Relay>) {
    val totals = remember(nodes) { relayTotals(nodes) }
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            Text(stringResource(R.string.summary_status, totals.running, totals.stopped, totals.unknown),
                style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.large)) {
                Box(Modifier.weight(1f)) { SummaryValue(stringResource(R.string.weight_total), numberText(totals.weight)) }
                Box(Modifier.weight(1f)) { SummaryValue(stringResource(R.string.bandwidth_total), rateText(totals.bandwidth)) }
            }
            Text(stringResource(R.string.partial_totals), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RelaySwipeActions(enabled: Boolean, onStatistics: () -> Unit, onRemove: () -> Unit,
    modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    val haptic = rememberAppHaptic()
    val statistics by rememberUpdatedState(onStatistics)
    val remove by rememberUpdatedState(onRemove)
    var drag by remember { mutableFloatStateOf(0f) }
    val offset by animateFloatAsState(drag)
    Box(modifier.offset { IntOffset(offset.roundToInt(), 0) }.pointerInput(enabled, threshold) {
        if (enabled) detectHorizontalDragGestures(onDragStart = { drag = 0f }, onDragCancel = { drag = 0f },
            onDragEnd = {
                if (drag >= threshold || drag <= -threshold) {
                    haptic()
                    if (drag > 0) statistics() else remove()
                }
                drag = 0f
            }, onHorizontalDrag = { change, amount -> change.consume(); drag = (drag + amount).coerceIn(-threshold * 2, threshold * 2) })
    }) { content() }
}
