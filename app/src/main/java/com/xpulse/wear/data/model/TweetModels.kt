package com.xpulse.wear.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.net.URI

@Immutable
@Serializable
data class TweetItem(
    val id: String,
    val authorName: String,
    val handle: String,
    val text: String,
    val publishedAtMillis: Long,
    val url: String = "",
    val feedLabel: String = "",
    val sourceUrl: String = "",
    val isRetweet: Boolean = false,
    val isReply: Boolean = false,
    val hasMedia: Boolean = false,
    val isRead: Boolean = false
)

@Immutable
@Serializable
data class FeedHttpValidators(
    val etag: String? = null,
    val lastModified: String? = null
)

enum class SyncInterval(val minutes: Long) {
    OFF(0L),
    MIN_15(15L),
    MIN_30(30L),
    HOUR_1(60L),
    HOUR_3(180L);

    fun next(): SyncInterval {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }

    fun flexMinutes(): Long = (minutes / 4L).coerceAtLeast(5L)

    companion object {
        fun fromMinutes(minutes: Long): SyncInterval =
            entries.firstOrNull { it.minutes == minutes } ?: MIN_30
    }
}

@Immutable
data class FeedSettings(
    val feedUrls: List<String> = emptyList(),
    val demoMode: Boolean = true,
    val syncInterval: SyncInterval = SyncInterval.MIN_30,
    val notificationsEnabled: Boolean = true,
    val lastSyncMillis: Long = 0L,
    val lastError: String? = null,
    val hasCompletedInitialLiveSync: Boolean = false
)

data class SyncOutcome(
    val tweets: List<TweetItem>,
    val newlyArrived: List<TweetItem>,
    val errorMessage: String? = null,
    val isDemo: Boolean = false,
    val allNotModified: Boolean = false
)

@Serializable
data class CachedTimeline(
    val tweets: List<TweetItem> = emptyList(),
    val readIds: Set<String> = emptySet(),
    val seenIds: Set<String> = emptySet(),
    val validators: Map<String, FeedHttpValidators> = emptyMap()
)

object FeedUrlValidator {
    fun normalize(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host ?: return null
        if (host.isBlank()) return null
        return trimmed
    }

    fun shortLabel(url: String): String {
        val uri = runCatching { URI(url) }.getOrNull() ?: return url.take(24)
        val host = uri.host?.removePrefix("www.") ?: return url.take(24)
        val path = uri.path?.trimEnd('/').orEmpty()
        return if (path.isNotEmpty()) {
            val combined = "$host$path"
            if (combined.length > 28) combined.take(27) + "…" else combined
        } else {
            host
        }
    }
}
