// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.ui

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import android.content.ClipData
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.myonionfamily.R
import org.myonionfamily.model.*

/** Header swipes change relay; the pager changes section. Charts own their scrubbing gesture. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RelayScreen(nodes: List<Relay>, index: Int, history: HistoryState, initialTab: Int,
    onBack: () -> Unit, onSelect: (Relay) -> Unit, onRefresh: () -> Unit,
    detailsBusy: Boolean = false, notice: Notice = Notice.NONE, aliases: Map<String, String> = emptyMap()) {
    val relay = nodes[index]
    val pager = rememberPagerState(initialPage = initialTab) { 3 }
    val scope = rememberCoroutineScope()
    val haptic = rememberAppHaptic()
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    val select: (Int) -> Unit = { target ->
        if (target in nodes.indices) {
            haptic()
            onSelect(nodes[target])
        }
    }
    val currentSelect by rememberUpdatedState(select)
    Scaffold(topBar = {
        TopAppBar(title = { Text(aliases[relay.fingerprint] ?: relay.nickname, style = MaterialTheme.typography.titleLarge) },
            navigationIcon = { IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
            } }, actions = { IconButton(onClick = onRefresh, enabled = !history.loading && !detailsBusy) {
                Icon(Icons.Default.Refresh, stringResource(R.string.refresh))
            } })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.fillMaxWidth().pointerInput(index, nodes.size, threshold) {
                var distance = 0f
                detectHorizontalDragGestures(onDragStart = { distance = 0f }, onDragEnd = {
                    if (distance > threshold) currentSelect(index - 1)
                    else if (distance < -threshold) currentSelect(index + 1)
                }, onHorizontalDrag = { change, amount -> change.consume(); distance += amount })
            }.padding(horizontal = Spacing.large)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { select(index - 1) }, enabled = index > 0) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_relay))
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.identity_hint, identityPrefix(relay, nodes)),
                            fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelMedium)
                        Text(stringResource(R.string.relay_position, index + 1, nodes.size),
                            style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { select(index + 1) }, enabled = index < nodes.lastIndex) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_relay))
                    }
                }
                if (nodes.size > 1) Text(stringResource(R.string.relay_swipe_hint),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val tabs = listOf(R.string.overview, R.string.statistics, R.string.information)
            PrimaryScrollableTabRow(selectedTabIndex = pager.currentPage, edgePadding = 0.dp) {
                tabs.forEachIndexed { tab, label -> Tab(selected = pager.currentPage == tab,
                    onClick = { scope.launch { pager.animateScrollToPage(tab) } },
                    text = { Text(stringResource(label), maxLines = 1, softWrap = false) }) }
            }
            if (notice != Notice.NONE) NoticePanel(notice)
            HorizontalPager(state = pager, modifier = Modifier.weight(1f), verticalAlignment = Alignment.Top) { page ->
                // Key resets scroll and selections when the relay changes, without resetting the section.
                key(relay.fingerprint) {
                    when (page) {
                        0 -> RelayOverview(relay, history)
                        1 -> RelayStatistics(history)
                        else -> RelayInformation(relay)
                    }
                }
            }
        }
    }
}

@Composable
private fun RelayOverview(relay: Relay, history: HistoryState) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(Spacing.large),
        verticalArrangement = Arrangement.spacedBy(Spacing.large)) {
        item { StatusBadge(relay.running) }
        item { SummaryValue(stringResource(R.string.updated_label), timeText(sourceInstant(relay.published))) }
        if (isStale(relay.published)) item { Text(stringResource(R.string.stale_data)) }
        item { SummaryValue(stringResource(R.string.weight_label), numberText(relay.consensusWeight?.toDouble())) }
        item { SummaryValue(stringResource(R.string.uptime_session), durationText(relay.sessionUptimeSeconds())) }
        item {
            val graph = history.result.snapshots[HistoryEndpoint.UPTIME]?.graph(HistoryMetric.UPTIME, HistoryPeriod.MONTH)
            val summary = remember(graph) { graph?.let { summarize(it) } }
            SummaryValue(stringResource(R.string.uptime_month), percentText(summary?.mean))
            if (graph != null) {
                Text(stringResource(R.string.coverage_value, percentText(summary?.coverage)),
                    style = MaterialTheme.typography.bodySmall)
                if (graph.isOld() || isStale(history.result.snapshots[HistoryEndpoint.UPTIME]?.published))
                    Text(stringResource(R.string.history_old), style = MaterialTheme.typography.bodySmall)
            }
        }
        item { SummaryValue(stringResource(R.string.advertised_capacity),
            rateText(relay.advertisedBandwidth?.toDouble())) }
        item { SummaryValue(stringResource(R.string.observed_capacity),
            rateText(relay.observedBandwidth?.toDouble())) }
        item { SummaryValue(stringResource(R.string.version_label), relay.version ?: stringResource(R.string.unknown)) }
        if (history.loading) item { LoadingIndicator() }
        if (history.result.failed.isNotEmpty()) item { Text(stringResource(R.string.history_failed)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RelayStatistics(history: HistoryState) {
    var metricIndex by rememberSaveable { mutableIntStateOf(0) }
    var periodIndex by rememberSaveable { mutableIntStateOf(0) }
    var choosing by remember { mutableStateOf(false) }
    val metric = HistoryMetric.entries[metricIndex]
    val period = HistoryPeriod.entries[periodIndex]
    val snapshot = history.result.snapshots[metric.endpoint]
    val graph = snapshot?.graph(metric, period)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(Spacing.large),
        verticalArrangement = Arrangement.spacedBy(Spacing.large)) {
        item {
            Box {
                OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(metricLabel(metric)))
                }
                DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                    HistoryMetric.entries.forEach { option -> DropdownMenuItem(
                        text = { Text(stringResource(metricLabel(option))) },
                        onClick = { metricIndex = option.ordinal; choosing = false }) }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                HistoryPeriod.entries.forEach { option -> FilterChip(selected = period == option,
                    onClick = { periodIndex = option.ordinal }, label = { Text(stringResource(periodLabel(option))) }) }
            }
        }
        if (history.loading) item { LoadingIndicator() }
        if (metric.endpoint in history.result.failed) item { Text(stringResource(R.string.history_failed),
            color = MaterialTheme.colorScheme.error) }
        if (history.result.storageFailure) item { Text(stringResource(R.string.history_save_failed)) }
        item {
            InfoBadge(stringResource(when {
                metric.estimated -> R.string.history_estimated
                metric.bandwidth -> R.string.history_reported
                else -> R.string.history_consensus
            }))
        }
        if (snapshot != null) item {
            Text(stringResource(R.string.history_source, timeText(sourceInstant(snapshot.published))),
                style = MaterialTheme.typography.bodySmall)
        }
        if (graph == null) {
            if (!history.loading) item { Text(stringResource(R.string.history_missing)) }
        } else {
            if (isStale(snapshot.published) || graph.isOld()) item { Text(stringResource(R.string.history_old),
                color = MaterialTheme.colorScheme.error) }
            item { HistoryChart(graph, metric) }
            item { Text(stringResource(R.string.history_gaps), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun RelayInformation(relay: Relay) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val clipboardLabel = stringResource(R.string.fingerprint_label)
    var copied by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(Spacing.large),
        verticalArrangement = Arrangement.spacedBy(Spacing.large)) {
        item { OutlinedButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(clipboardLabel, relay.fingerprint))); copied = true } }) {
            Text(stringResource(if (copied) R.string.fingerprint_copied else R.string.copy_fingerprint))
        } }
        item { SummaryValue(stringResource(R.string.nickname_label), relay.nickname) }
        item { RelayDetails(relay) }
        item { InfoBadge(stringResource(when (relay.measured) {
            true -> R.string.weight_measured; false -> R.string.weight_unmeasured; null -> R.string.unknown
        })) }
        item { Text(stringResource(R.string.effective_family), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.family_information_hint), style = MaterialTheme.typography.bodySmall) }
        if (relay.effectiveFamily == null) item { Text(stringResource(R.string.unknown)) }
        else if (relay.effectiveFamily.isEmpty()) item { Text(stringResource(R.string.no_family_members)) }
        else relay.effectiveFamily.forEach { fingerprint -> item {
            SelectionContainer { Text(fingerprint, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
        } }
    }
}
