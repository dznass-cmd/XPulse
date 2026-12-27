package com.xpulse.wear.data.parser

import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object DateParser {
    private val rfcFormatters = listOf(
        DateTimeFormatter.RFC_1123_DATE_TIME,
        DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm:ss Z", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH)
    )

    private val shortTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val shortDateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM HH:mm")

    fun parseToMillis(raw: String?, fallbackMillis: Long = System.currentTimeMillis()): Long {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return fallbackMillis

        // Numeric unix epoch (seconds or milliseconds)
        text.toLongOrNull()?.let { numeric ->
            return if (abs(numeric) < 10_000_000_000L) numeric * 1000L else numeric
        }

        // ISO 8601 instant / offset
        runCatching { return Instant.parse(text).toEpochMilli() }
        runCatching { return OffsetDateTime.parse(text, DateTimeFormatter.ISO_OFFSET_DATE_TIME).toInstant().toEpochMilli() }
        runCatching { return ZonedDateTime.parse(text, DateTimeFormatter.ISO_ZONED_DATE_TIME).toInstant().toEpochMilli() }

        // RFC 1123 / RSS pubDate variants
        for (formatter in rfcFormatters) {
            runCatching {
                return ZonedDateTime.parse(text, formatter).toInstant().toEpochMilli()
            }
            runCatching {
                return LocalDateTime.parse(text, formatter)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }
        }

        return fallbackMillis
    }

    fun formatRelative(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diffSeconds = ((nowMillis - timestampMillis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSeconds < 60L -> "agora"
            diffSeconds < 3600L -> "${diffSeconds / 60L}m"
            diffSeconds < 86_400L -> "${diffSeconds / 3600L}h"
            diffSeconds < 604_800L -> "${diffSeconds / 86_400L}d"
            else -> {
                val date = Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault())
                shortDateTimeFormatter.format(date)
            }
        }
    }

    fun formatRelativeLocalized(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        locale: Locale = Locale.getDefault()
    ): String {
        val diffSeconds = ((nowMillis - timestampMillis) / 1000L).coerceAtLeast(0L)
        val nowLabel = if (locale.language.startsWith("pt", ignoreCase = true)) "agora" else "now"
        return when {
            diffSeconds < 60L -> nowLabel
            diffSeconds < 3600L -> "${diffSeconds / 60L}m"
            diffSeconds < 86_400L -> "${diffSeconds / 3600L}h"
            diffSeconds < 604_800L -> "${diffSeconds / 86_400L}d"
            else -> {
                val date = Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault())
                shortDateTimeFormatter.format(date)
            }
        }
    }

    fun formatDetailDate(timestampMillis: Long): String {
        val date = Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault())
        return shortDateTimeFormatter.format(date)
    }

    fun formatSyncTime(timestampMillis: Long): String {
        val date = Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault())
        return shortTimeFormatter.format(date)
    }
}
