// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import org.myonionfamily.R
import org.myonionfamily.model.*
import kotlin.math.roundToInt

@Composable
internal fun HistoryChart(graph: GraphHistory, metric: HistoryMetric) {
    val points = remember(graph) { graph.points() }
    var selected by remember(graph) { mutableIntStateOf(points.lastIndex) }
    val summary = remember(graph, metric) { summarize(graph, metric.bandwidth) }
    val top = (summary.peak ?: 0.0).coerceAtLeast(1e-12)
    val ink = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val description = stringResource(R.string.chart_description, stringResource(metricLabel(metric)),
        timeText(points.first().time), timeText(points.last().time), summary.observed, summary.total)
    val sample = stringResource(R.string.chart_sample, timeText(points[selected].time), metricText(points[selected].value, metric))
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Text(stringResource(when {
            metric.bandwidth -> R.string.chart_units_bandwidth
            metric.fraction -> R.string.chart_units_fraction
            else -> R.string.chart_units_weight
        }), style = MaterialTheme.typography.labelMedium)
        Text(metricText(summary.peak, metric), style = MaterialTheme.typography.labelMedium)
        Canvas(Modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = description }
            .pointerInput(graph) {
                detectTapGestures { selected = (it.x / size.width * points.lastIndex).roundToInt().coerceIn(0, points.lastIndex) }
            }.pointerInput(graph) {
                detectHorizontalDragGestures(onDragStart = {
                    selected = (it.x / size.width * points.lastIndex).roundToInt().coerceIn(0, points.lastIndex)
                }) { change, _ ->
                    change.consume()
                    selected = (change.position.x / size.width * points.lastIndex).roundToInt().coerceIn(0, points.lastIndex)
                }
            }) {
            fun x(index: Int) = if (points.size == 1) size.width / 2 else size.width * index / points.lastIndex
            fun y(value: Double) = size.height - (value / top * size.height).toFloat().coerceIn(0f, size.height)
            repeat(3) { row ->
                val line = size.height * row / 2
                drawLine(grid, Offset(0f, line), Offset(size.width, line), 1.dp.toPx())
            }
            points.forEachIndexed { index, point ->
                point.value?.let { value ->
                    val position = Offset(x(index), y(value))
                    // Never bridge a missing sample or replace it with a zero.
                    if (index > 0) points[index - 1].value?.let { previous ->
                        drawLine(ink, Offset(x(index - 1), y(previous)), position, 2.dp.toPx())
                    }
                    drawCircle(ink, if (index == selected) 4.dp.toPx() else 1.5.dp.toPx(), position)
                }
            }
            drawLine(ink.copy(alpha = 0.5f), Offset(x(selected), 0f), Offset(x(selected), size.height), 1.dp.toPx())
        }
        Text(metricText(0.0, metric), style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.large)) {
            Text(timeText(points.first().time), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
            Text(timeText(points.last().time), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
        Text(sample, style = MaterialTheme.typography.bodyMedium)
        if (points.size > 1) Slider(value = selected.toFloat(), onValueChange = { selected = it.roundToInt() },
            valueRange = 0f..points.lastIndex.toFloat(), modifier = Modifier.semantics {
                contentDescription = description; stateDescription = sample
            })
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            TextButton(onClick = { selected-- }, enabled = selected > 0, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.previous_sample))
            }
            TextButton(onClick = { selected++ }, enabled = selected < points.lastIndex, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.next_sample))
            }
        }
        Text(pluralStringResource(R.plurals.sample_interval, if (graph.interval == 3600L) 1 else 2, numberText(graph.interval / 3600.0)),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SummaryValue(stringResource(R.string.stat_mean), metricText(summary.mean, metric))
        SummaryValue(stringResource(R.string.stat_peak), metricText(summary.peak, metric))
        SummaryValue(stringResource(R.string.stat_change), percentText(summary.changePercent?.div(100)))
        SummaryValue(stringResource(R.string.stat_coverage), percentText(summary.coverage))
        if (metric.bandwidth) SummaryValue(stringResource(R.string.stat_traffic), bytesText(summary.trafficBytes))
    }
}

@Composable
internal fun SummaryValue(label: String, value: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
