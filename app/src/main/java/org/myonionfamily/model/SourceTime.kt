// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.model

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

private val sourceFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss", Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)

fun sourceInstant(value: String?): Instant? = value?.takeIf { it.length == 19 }?.let {
    runCatching { LocalDateTime.parse(it, sourceFormat).toInstant(ZoneOffset.UTC) }.getOrNull()
}

fun isStale(value: String?, now: Instant = Instant.now()): Boolean =
    sourceInstant(value)?.isBefore(now.minusSeconds(24 * 60 * 60)) ?: true
