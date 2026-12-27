package com.xpulse.wear.data.repository

import com.xpulse.wear.data.demo.DemoFeedProvider
import com.xpulse.wear.data.model.CachedTimeline
import com.xpulse.wear.data.model.FeedHttpValidators
import com.xpulse.wear.data.model.FeedSettings
import com.xpulse.wear.data.model.FeedUrlValidator
import com.xpulse.wear.data.model.SyncInterval
import com.xpulse.wear.data.model.SyncOutcome
import com.xpulse.wear.data.model.TweetItem
import com.xpulse.wear.data.network.FeedFetcher
import com.xpulse.wear.data.network.FetchResult
import com.xpulse.wear.data.parser.FeedParser
import com.xpulse.wear.data.storage.FeedPreferencesStore
import com.xpulse.wear.data.storage.TweetCacheStore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class TweetRepository(
    private val fetcher: FeedFetcher,
    private val cacheStore: TweetCacheStore,
    private val preferences: FeedPreferencesStore,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    val settingsFlow: Flow<FeedSettings> = preferences.settingsFlow

    suspend fun loadCachedTweets(): List<TweetItem> {
        val settings = preferences.getSettings()
        val cache = cacheStore.read()
        if (settings.demoMode) {
            return DemoFeedProvider.sampleTweets(clock()).map { item ->
                item.copy(isRead = item.id in cache.readIds || item.isRead)
            }
        }
        return cache.tweets
            .sortedByDescending { it.publishedAtMillis }
            .map { it.copy(isRead = it.id in cache.readIds) }
    }

    private sealed interface SourceSyncResult {
        val url: String

        data class Updated(
            override val url: String,
            val items: List<TweetItem>,
            val validators: FeedHttpValidators
        ) : SourceSyncResult

        data class Unchanged(override val url: String) : SourceSyncResult

        data class Failed(override val url: String, val error: String) : SourceSyncResult
    }

    suspend fun sync(): SyncOutcome {
        val settings = preferences.getSettings()
        val now = clock()
        if (settings.demoMode) {
            val cache = cacheStore.read()
            val demoTweets = DemoFeedProvider.sampleTweets(now).map { item ->
                item.copy(isRead = item.id in cache.readIds || item.isRead)
            }
            preferences.updateSyncStatus(lastSyncMillis = now, error = null)
            return SyncOutcome(tweets = demoTweets, newlyArrived = emptyList(), isDemo = true)
        }

        if (settings.feedUrls.isEmpty()) {
            preferences.updateSyncStatus(lastSyncMillis = now, error = null)
            return SyncOutcome(tweets = emptyList(), newlyArrived = emptyList(), isDemo = false)
        }

        val cache = cacheStore.read()
        val activeUrlSet = settings.feedUrls.toSet()

        // Bounded parallel fetching reduces radio-on time while protecting watch RAM/CPU
        val semaphore = Semaphore(MAX_CONCURRENT_FETCHES)
        val sourceResults = coroutineScope {
            settings.feedUrls.map { url ->
                async {
                    semaphore.withPermit {
                        fetchSingleFeed(url, cache.validators[url], now)
                    }
                }
            }.awaitAll()
        }

        val errors = mutableListOf<String>()
        val updatedValidators = cache.validators
            .filterKeys { it in activeUrlSet }
            .toMutableMap()
        val merged = LinkedHashMap<String, TweetItem>()
        var anyModified = false
        var allNotModified = true

        for (result in sourceResults) {
            when (result) {
                is SourceSyncResult.Updated -> {
                    anyModified = true
                    allNotModified = false
                    updatedValidators[result.url] = result.validators
                    for (tweet in result.items) {
                        merged.putIfAbsent(tweet.id, tweet)
                    }
                }
                is SourceSyncResult.Unchanged -> {
                    // Retain cached items for feeds that answered 304 Not Modified
                    for (old in cache.tweets) {
                        if (old.sourceUrl == result.url || old.sourceUrl.isEmpty()) {
                            merged.putIfAbsent(old.id, old)
                        }
                    }
                }
                is SourceSyncResult.Failed -> {
                    allNotModified = false
                    errors.add(result.error)
                    for (old in cache.tweets) {
                        if (old.sourceUrl == result.url || old.sourceUrl.isEmpty()) {
                            merged.putIfAbsent(old.id, old)
                        }
                    }
                }
            }
        }

        // Fast path: every feed returned HTTP 304 and nothing changed — avoid flash write
        if (allNotModified && errors.isEmpty()) {
            val cachedSorted = cache.tweets
                .filter { it.sourceUrl in activeUrlSet || it.sourceUrl.isEmpty() }
                .sortedByDescending { it.publishedAtMillis }
                .map { it.copy(isRead = it.id in cache.readIds) }
            preferences.updateSyncStatus(lastSyncMillis = now, error = null)
            return SyncOutcome(
                tweets = cachedSorted,
                newlyArrived = emptyList(),
                isDemo = false,
                allNotModified = true
            )
        }

        if (!anyModified && merged.isEmpty() && errors.isNotEmpty()) {
            val errorText = errors.joinToString("; ")
            preferences.updateSyncStatus(lastSyncMillis = now, error = errorText)
            val cachedSorted = cache.tweets
                .sortedByDescending { it.publishedAtMillis }
                .map { it.copy(isRead = it.id in cache.readIds) }
            return SyncOutcome(
                tweets = cachedSorted,
                newlyArrived = emptyList(),
                errorMessage = errorText,
                isDemo = false
            )
        }

        val sortedTweets = merged.values
            .sortedByDescending { it.publishedAtMillis }
            .take(MAX_CACHED_TWEETS)
            .map { it.copy(isRead = it.id in cache.readIds) }

        val newlyArrived = if (settings.hasCompletedInitialLiveSync) {
            sortedTweets.filter { it.id !in cache.seenIds && !it.isRead }
        } else {
            emptyList()
        }

        val updatedSeenIds = buildSet {
            addAll(sortedTweets.map { it.id })
            addAll(cache.seenIds)
        }.take(MAX_TRACKED_IDS).toSet()

        val updatedReadIds = cache.readIds
            .filter { id -> id in updatedSeenIds || id.startsWith("demo-") }
            .take(MAX_TRACKED_IDS)
            .toSet()

        val nextCache = CachedTimeline(
            tweets = sortedTweets,
            readIds = updatedReadIds,
            seenIds = updatedSeenIds,
            validators = updatedValidators
        )
        if (nextCache != cache) {
            cacheStore.write(nextCache)
        }

        val partialError = errors.takeIf { it.isNotEmpty() }?.joinToString("; ")
        preferences.updateSyncStatus(
            lastSyncMillis = now,
            error = partialError,
            initialSyncCompleted = true
        )

        return SyncOutcome(
            tweets = sortedTweets,
            newlyArrived = newlyArrived,
            errorMessage = partialError,
            isDemo = false
        )
    }

    private suspend fun fetchSingleFeed(
        url: String,
        validators: FeedHttpValidators?,
        now: Long
    ): SourceSyncResult {
        return try {
            when (val result = fetcher.fetch(url, validators)) {
                is FetchResult.NotModified -> SourceSyncResult.Unchanged(url)
                is FetchResult.Modified -> {
                    val parsed = FeedParser.parse(result.body, url, now)
                    SourceSyncResult.Updated(url, parsed, result.validators)
                }
            }
        } catch (e: Exception) {
            val label = FeedUrlValidator.shortLabel(url)
            SourceSyncResult.Failed(url, "$label (${e.message ?: "error"})")
        }
    }

    suspend fun markRead(tweetId: String, read: Boolean) {
        val cache = cacheStore.read()
        val alreadyMatches = if (read) tweetId in cache.readIds else tweetId !in cache.readIds
        val tweetNeedsChange = cache.tweets.any { it.id == tweetId && it.isRead != read }
        if (alreadyMatches && !tweetNeedsChange) return

        val updatedReadIds = if (read) {
            (cache.readIds + tweetId).toList().takeLast(MAX_TRACKED_IDS).toSet()
        } else {
            cache.readIds - tweetId
        }
        val updatedTweets = cache.tweets.map { item ->
            if (item.id == tweetId) item.copy(isRead = read) else item
        }
        cacheStore.write(cache.copy(tweets = updatedTweets, readIds = updatedReadIds))
    }

    suspend fun markAllRead(tweetIds: Collection<String>) {
        if (tweetIds.isEmpty()) return
        val cache = cacheStore.read()
        val idSet = tweetIds.toSet()
        val hasUnread = idSet.any { it !in cache.readIds } ||
            cache.tweets.any { it.id in idSet && !it.isRead }
        if (!hasUnread) return

        val updatedReadIds = (cache.readIds + idSet).toList().takeLast(MAX_TRACKED_IDS).toSet()
        val updatedTweets = cache.tweets.map { item ->
            if (item.id in idSet) item.copy(isRead = true) else item
        }
        cacheStore.write(cache.copy(tweets = updatedTweets, readIds = updatedReadIds))
    }

    suspend fun addFeed(rawUrl: String): Result<String> {
        val normalized = FeedUrlValidator.normalize(rawUrl)
            ?: return Result.failure(IllegalArgumentException("INVALID_URL"))
        val settings = preferences.getSettings()
        if (settings.feedUrls.contains(normalized)) {
            return Result.failure(IllegalStateException("DUPLICATE_URL"))
        }
        preferences.addFeedUrl(normalized)
        return Result.success(normalized)
    }

    suspend fun removeFeed(url: String) {
        preferences.removeFeedUrl(url)
        val cache = cacheStore.read()
        val nextValidators = cache.validators - url
        val nextTweets = cache.tweets.filterNot { it.sourceUrl == url }
        if (nextValidators.size != cache.validators.size || nextTweets.size != cache.tweets.size) {
            cacheStore.write(cache.copy(tweets = nextTweets, validators = nextValidators))
        }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        preferences.setDemoMode(enabled)
    }

    suspend fun setSyncInterval(interval: SyncInterval) {
        preferences.setSyncInterval(interval)
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        preferences.setNotificationsEnabled(enabled)
    }

    suspend fun clearCache() {
        cacheStore.clear()
        preferences.updateSyncStatus(lastSyncMillis = 0L, error = null, initialSyncCompleted = false)
    }

    companion object {
        private const val MAX_CACHED_TWEETS = 120
        private const val MAX_TRACKED_IDS = 500
        private const val MAX_CONCURRENT_FETCHES = 3
    }
}
