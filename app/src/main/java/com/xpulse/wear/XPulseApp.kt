package com.xpulse.wear

import android.app.Application
import com.xpulse.wear.data.network.OkHttpFeedFetcher
import com.xpulse.wear.data.repository.TweetRepository
import com.xpulse.wear.data.storage.DataStoreFeedPreferences
import com.xpulse.wear.data.storage.FileTweetCacheStore
import com.xpulse.wear.sync.NotificationHelper
import com.xpulse.wear.sync.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class XPulseApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var repository: TweetRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = TweetRepository(
            fetcher = OkHttpFeedFetcher(OkHttpFeedFetcher.defaultClient(cacheDir)),
            cacheStore = FileTweetCacheStore(this),
            preferences = DataStoreFeedPreferences(this)
        )
        NotificationHelper.ensureChannel(this)

        appScope.launch {
            val settings = repository.settingsFlow.first()
            SyncScheduler.schedule(this@XPulseApp, settings.syncInterval)
        }
    }
}
