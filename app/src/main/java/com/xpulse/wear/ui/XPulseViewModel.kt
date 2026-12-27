package com.xpulse.wear.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xpulse.wear.R
import com.xpulse.wear.XPulseApp
import com.xpulse.wear.data.model.FeedSettings
import com.xpulse.wear.data.model.SyncInterval
import com.xpulse.wear.data.model.TweetItem
import com.xpulse.wear.sync.NotificationHelper
import com.xpulse.wear.sync.SyncScheduler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class XPulseUiState(
    val tweets: List<TweetItem> = emptyList(),
    val unreadCount: Int = 0,
    val settings: FeedSettings = FeedSettings(),
    val isRefreshing: Boolean = false,
    val initialLoaded: Boolean = false,
    val syncError: String? = null
)

private fun List<TweetItem>.countUnread(): Int = count { !it.isRead }

class XPulseViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as XPulseApp
    private val repository = app.repository

    private val _uiState = MutableStateFlow(XPulseUiState())
    val uiState: StateFlow<XPulseUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            val cached = repository.loadCachedTweets()
            _uiState.update {
                it.copy(
                    tweets = cached,
                    unreadCount = cached.countUnread(),
                    initialLoaded = true
                )
            }
            refresh(notifyIfNew = false)
        }
    }

    fun refresh(notifyIfNew: Boolean = false) {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, syncError = null) }
            val outcome = repository.sync()
            _uiState.update {
                it.copy(
                    tweets = outcome.tweets,
                    unreadCount = outcome.tweets.countUnread(),
                    isRefreshing = false,
                    initialLoaded = true,
                    syncError = outcome.errorMessage
                )
            }
            if (notifyIfNew && outcome.newlyArrived.isNotEmpty() && _uiState.value.settings.notificationsEnabled) {
                NotificationHelper.notifyNewTweets(app, outcome.newlyArrived)
            }
        }
    }

    fun markRead(tweetId: String, read: Boolean) {
        viewModelScope.launch {
            repository.markRead(tweetId, read)
            _uiState.update { state ->
                val updated = state.tweets.map { item ->
                    if (item.id == tweetId) item.copy(isRead = read) else item
                }
                state.copy(tweets = updated, unreadCount = updated.countUnread())
            }
        }
    }

    fun markAllRead() {
        val ids = _uiState.value.tweets.filterNot { it.isRead }.map { it.id }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.markAllRead(ids)
            _uiState.update { state ->
                state.copy(
                    tweets = state.tweets.map { it.copy(isRead = true) },
                    unreadCount = 0
                )
            }
        }
    }

    fun addFeedUrl(rawUrl: String, onSuccess: (() -> Unit)? = null) {
        viewModelScope.launch {
            val result = repository.addFeed(rawUrl)
            result.onSuccess {
                _events.tryEmit(app.getString(R.string.toast_feed_added))
                onSuccess?.invoke()
                refresh(notifyIfNew = false)
            }.onFailure { err ->
                val message = when (err.message) {
                    "DUPLICATE_URL" -> app.getString(R.string.error_duplicate_url)
                    else -> app.getString(R.string.error_invalid_url)
                }
                _events.tryEmit(message)
            }
        }
    }

    fun removeFeedUrl(url: String) {
        viewModelScope.launch {
            repository.removeFeed(url)
            refresh(notifyIfNew = false)
        }
    }

    fun setDemoMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDemoMode(enabled)
            refresh(notifyIfNew = false)
        }
    }

    fun cycleSyncInterval() {
        val next: SyncInterval = _uiState.value.settings.syncInterval.next()
        viewModelScope.launch {
            repository.setSyncInterval(next)
            SyncScheduler.schedule(app, next)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNotificationsEnabled(enabled)
        }
    }

    fun sendTestNotification() {
        val sent = NotificationHelper.sendTestNotification(app)
        val message = if (sent) {
            app.getString(R.string.toast_test_sent)
        } else {
            app.getString(R.string.toast_notifications_denied)
        }
        _events.tryEmit(message)
    }

    fun clearCache() {
        viewModelScope.launch {
            repository.clearCache()
            val reloaded = repository.loadCachedTweets()
            _uiState.update {
                it.copy(
                    tweets = reloaded,
                    unreadCount = reloaded.countUnread(),
                    syncError = null
                )
            }
            _events.tryEmit(app.getString(R.string.toast_cache_cleared))
        }
    }
}
