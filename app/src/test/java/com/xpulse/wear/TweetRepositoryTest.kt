package com.xpulse.wear

import com.xpulse.wear.data.model.CachedTimeline
import com.xpulse.wear.data.model.FeedHttpValidators
import com.xpulse.wear.data.model.FeedSettings
import com.xpulse.wear.data.model.SyncInterval
import com.xpulse.wear.data.network.FeedFetcher
import com.xpulse.wear.data.network.FetchResult
import com.xpulse.wear.data.repository.TweetRepository
import com.xpulse.wear.data.storage.FeedPreferencesStore
import com.xpulse.wear.data.storage.TweetCacheStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeFetcher(
    private val responses: MutableMap<String, FetchResult>
) : FeedFetcher {
    val receivedValidators = mutableMapOf<String, FeedHttpValidators?>()

    override suspend fun fetch(url: String, validators: FeedHttpValidators?): FetchResult {
        receivedValidators[url] = validators
        return responses[url] ?: error("404")
    }
}

private class InMemoryCacheStore : TweetCacheStore {
    var cache = CachedTimeline()
    var writeCount = 0

    override suspend fun read(): CachedTimeline = cache
    override suspend fun write(cache: CachedTimeline) {
        this.cache = cache
        writeCount++
    }
    override suspend fun clear() {
        cache = CachedTimeline()
    }
}

private class InMemoryPrefsStore(initial: FeedSettings = FeedSettings()) : FeedPreferencesStore {
    private val state = MutableStateFlow(initial)
    override val settingsFlow: Flow<FeedSettings> = state
    override suspend fun getSettings(): FeedSettings = state.value
    override suspend fun addFeedUrl(url: String) {
        state.value = state.value.copy(
            feedUrls = state.value.feedUrls + url,
            demoMode = false
        )
    }
    override suspend fun removeFeedUrl(url: String) {
        state.value = state.value.copy(feedUrls = state.value.feedUrls - url)
    }
    override suspend fun setDemoMode(enabled: Boolean) {
        state.value = state.value.copy(demoMode = enabled)
    }
    override suspend fun setSyncInterval(interval: SyncInterval) {
        state.value = state.value.copy(syncInterval = interval)
    }
    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        state.value = state.value.copy(notificationsEnabled = enabled)
    }
    override suspend fun updateSyncStatus(
        lastSyncMillis: Long,
        error: String?,
        initialSyncCompleted: Boolean?
    ) {
        state.value = state.value.copy(
            lastSyncMillis = lastSyncMillis,
            lastError = error,
            hasCompletedInitialLiveSync = initialSyncCompleted ?: state.value.hasCompletedInitialLiveSync
        )
    }
}

class TweetRepositoryTest {
    private val feedUrl = "https://example.com/feed.json"
    private val secondUrl = "https://example.com/feed2.json"

    @Test
    fun firstLiveSyncDoesNotFloodNotificationsAndSecondSyncDetectsNewPost() = runTest {
        val responses = mutableMapOf<String, FetchResult>(
            feedUrl to FetchResult.Modified(
                body = """[{"id":"1","handle":"dev","author":"Dev","text":"Post 1","created_at":"2026-12-27T18:00:00Z"}]""",
                validators = FeedHttpValidators(etag = "\"v1\"")
            )
        )
        val cache = InMemoryCacheStore()
        val repo = TweetRepository(
            fetcher = FakeFetcher(responses),
            cacheStore = cache,
            preferences = InMemoryPrefsStore(FeedSettings(feedUrls = listOf(feedUrl), demoMode = false)),
            clock = { 1_798_398_000_000L }
        )

        val first = repo.sync()
        assertEquals(1, first.tweets.size)
        assertTrue(first.newlyArrived.isEmpty())

        responses[feedUrl] = FetchResult.Modified(
            body = """
                [
                  {"id":"2","handle":"dev","author":"Dev","text":"Post 2 novo!","created_at":"2026-12-27T18:10:00Z"},
                  {"id":"1","handle":"dev","author":"Dev","text":"Post 1","created_at":"2026-12-27T18:00:00Z"}
                ]
            """.trimIndent(),
            validators = FeedHttpValidators(etag = "\"v2\"")
        )

        val second = repo.sync()
        assertEquals(2, second.tweets.size)
        assertEquals(1, second.newlyArrived.size)
        assertEquals("Post 2 novo!", second.newlyArrived.first().text)
    }

    @Test
    fun http304SkipsFlashCacheWriteAndPreservesCachedPosts() = runTest {
        val responses = mutableMapOf<String, FetchResult>(
            feedUrl to FetchResult.Modified(
                body = """[{"id":"1","handle":"dev","author":"Dev","text":"Post cached","created_at":"2026-12-27T18:00:00Z"}]""",
                validators = FeedHttpValidators(etag = "\"abc123\"", lastModified = "Sun, 27 Dec 2026 18:00:00 GMT")
            )
        )
        val fetcher = FakeFetcher(responses)
        val cache = InMemoryCacheStore()
        val repo = TweetRepository(
            fetcher = fetcher,
            cacheStore = cache,
            preferences = InMemoryPrefsStore(FeedSettings(feedUrls = listOf(feedUrl), demoMode = false)),
            clock = { 1_798_398_000_000L }
        )

        repo.sync()
        assertEquals(1, cache.writeCount)

        // Second sync answers 304 Not Modified
        responses[feedUrl] = FetchResult.NotModified

        val unchanged = repo.sync()
        assertTrue(unchanged.allNotModified)
        assertEquals(1, unchanged.tweets.size)
        assertEquals("Post cached", unchanged.tweets.first().text)
        assertEquals("\"abc123\"", fetcher.receivedValidators[feedUrl]?.etag)
        assertEquals(1, cache.writeCount)
    }

    @Test
    fun parallelMultiFeedSyncMergesAllSources() = runTest {
        val fetcher = FakeFetcher(
            mutableMapOf(
                feedUrl to FetchResult.Modified(
                    body = """[{"id":"1","handle":"a","author":"A","text":"From 1","created_at":"2026-12-27T18:00:00Z"}]""",
                    validators = FeedHttpValidators(etag = "\"1\"")
                ),
                secondUrl to FetchResult.Modified(
                    body = """[{"id":"2","handle":"b","author":"B","text":"From 2","created_at":"2026-12-27T19:00:00Z"}]""",
                    validators = FeedHttpValidators(etag = "\"2\"")
                )
            )
        )
        val repo = TweetRepository(
            fetcher = fetcher,
            cacheStore = InMemoryCacheStore(),
            preferences = InMemoryPrefsStore(FeedSettings(feedUrls = listOf(feedUrl, secondUrl), demoMode = false)),
            clock = { 1_798_398_000_000L }
        )

        val outcome = repo.sync()
        assertEquals(2, outcome.tweets.size)
        assertEquals("From 2", outcome.tweets.first().text)
    }

    @Test
    fun rejectsInvalidAndDuplicateFeedUrls() = runTest {
        val repo = TweetRepository(
            fetcher = FakeFetcher(mutableMapOf()),
            cacheStore = InMemoryCacheStore(),
            preferences = InMemoryPrefsStore()
        )

        assertTrue(repo.addFeed("javascript:alert(1)").isFailure)
        assertTrue(repo.addFeed("not-a-url").isFailure)
        assertTrue(repo.addFeed("https://example.com/x.rss").isSuccess)
        assertTrue(repo.addFeed("https://example.com/x.rss").isFailure)
    }
}
