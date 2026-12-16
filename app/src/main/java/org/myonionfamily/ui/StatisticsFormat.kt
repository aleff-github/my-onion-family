// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.ui

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.myonionfamily.R
import org.myonionfamily.model.*
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal fun metricLabel(metric: HistoryMetric) = when (metric) {
    HistoryMetric.READ -> R.string.metric_read; HistoryMetric.WRITE -> R.string.metric_write
    HistoryMetric.UPTIME -> R.string.metric_uptime; HistoryMetric.WEIGHT -> R.string.metric_weight
    HistoryMetric.GUARD -> R.string.metric_guard; HistoryMetric.MIDDLE -> R.string.metric_middle
    HistoryMetric.EXIT -> R.string.metric_exit; HistoryMetric.WEIGHT_FRACTION -> R.string.metric_fraction
}
internal fun periodLabel(period: HistoryPeriod) = when (period) {
    HistoryPeriod.MONTH -> R.string.period_month; HistoryPeriod.SIX_MONTHS -> R.string.period_six_months
    HistoryPeriod.YEAR -> R.string.period_year; HistoryPeriod.FIVE_YEARS -> R.string.period_five_years
}
@Composable
internal fun numberText(value: Double?): String {
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 } }
    return value?.let(format::format) ?: stringResource(R.string.unknown)
}
@Composable
internal fun percentText(value: Double?): String {
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 4 } }
    return value?.let(format::format) ?: stringResource(R.string.unknown)
}
@Composable
internal fun bytesText(value: Double?): String = value?.let {
    if (it <= Long.MAX_VALUE.toDouble()) Formatter.formatShortFileSize(LocalContext.current, it.toLong())
    else stringResource(R.string.byte_value, numberText(it))
} ?: stringResource(R.string.unknown)
@Composable
internal fun rateText(value: Double?): String = if (value == null) stringResource(R.string.unknown)
    else stringResource(R.string.bytes_per_second, bytesText(value))
@Composable
internal fun metricText(value: Double?, metric: HistoryMetric): String = when {
    value == null -> stringResource(R.string.missing_sample)
    metric.bandwidth -> stringResource(R.string.bytes_per_second, bytesText(value))
    metric.fraction -> percentText(value)
    else -> numberText(value)
}
@Composable
internal fun timeText(time: Instant?): String {
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale) }
    return time?.atZone(ZoneId.systemDefault())?.format(format) ?: stringResource(R.string.unknown)
}
@Composable
internal fun durationText(seconds: Long?): String = seconds?.let {
    stringResource(R.string.duration_value, numberText((it / 86400).toDouble()),
        numberText((it % 86400 / 3600).toDouble()), numberText((it % 3600 / 60).toDouble()))
} ?: stringResource(R.string.unknown)
