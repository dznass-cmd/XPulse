package com.xpulse.wear.data.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.xpulse.wear.data.model.FeedSettings
import com.xpulse.wear.data.model.SyncInterval
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private val Context.xpulseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "xpulse_settings"
)

interface FeedPreferencesStore {
    val settingsFlow: Flow<FeedSettings>
    suspend fun getSettings(): FeedSettings
    suspend fun addFeedUrl(url: String)
    suspend fun removeFeedUrl(url: String)
    suspend fun setDemoMode(enabled: Boolean)
    suspend fun setSyncInterval(interval: SyncInterval)
    suspend fun setNotificationsEnabled(enabled: Boolean)
    suspend fun updateSyncStatus(lastSyncMillis: Long, error: String?, initialSyncCompleted: Boolean? = null)
}

class DataStoreFeedPreferences(
    context: Context
) : FeedPreferencesStore {
    private val dataStore = context.applicationContext.xpulseDataStore
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val FEED_URLS = stringPreferencesKey("feed_urls_json")
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val SYNC_INTERVAL_MINUTES = longPreferencesKey("sync_interval_minutes")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val LAST_SYNC_MILLIS = longPreferencesKey("last_sync_millis")
        val LAST_ERROR = stringPreferencesKey("last_error")
        val INITIAL_LIVE_SYNC_DONE = booleanPreferencesKey("initial_live_sync_done")
    }

    override val settingsFlow: Flow<FeedSettings> = dataStore.data.map { prefs ->
        val urlsRaw = prefs[Keys.FEED_URLS]
        val urls = if (urlsRaw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching {
                json.decodeFromString(ListSerializer(String.serializer()), urlsRaw)
            }.getOrDefault(emptyList())
        }
        FeedSettings(
            feedUrls = urls,
            demoMode = prefs[Keys.DEMO_MODE] ?: true,
            syncInterval = SyncInterval.fromMinutes(
                prefs[Keys.SYNC_INTERVAL_MINUTES] ?: SyncInterval.MIN_30.minutes
            ),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            lastSyncMillis = prefs[Keys.LAST_SYNC_MILLIS] ?: 0L,
            lastError = prefs[Keys.LAST_ERROR]?.takeIf { it.isNotBlank() },
            hasCompletedInitialLiveSync = prefs[Keys.INITIAL_LIVE_SYNC_DONE] ?: false
        )
    }

    override suspend fun getSettings(): FeedSettings = settingsFlow.first()

    override suspend fun addFeedUrl(url: String) {
        dataStore.edit { prefs ->
            val current = decodeUrls(prefs[Keys.FEED_URLS])
            if (current.none { it.equals(url, ignoreCase = false) }) {
                val updated = current + url
                prefs[Keys.FEED_URLS] = json.encodeToString(ListSerializer(String.serializer()), updated)
                prefs[Keys.DEMO_MODE] = false
                prefs[Keys.LAST_ERROR] = ""
            }
        }
    }

    override suspend fun removeFeedUrl(url: String) {
        dataStore.edit { prefs ->
            val updated = decodeUrls(prefs[Keys.FEED_URLS]).filterNot { it == url }
            prefs[Keys.FEED_URLS] = json.encodeToString(ListSerializer(String.serializer()), updated)
            if (updated.isEmpty()) {
                prefs[Keys.INITIAL_LIVE_SYNC_DONE] = false
            }
        }
    }

    override suspend fun setDemoMode(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DEMO_MODE] = enabled
            prefs[Keys.LAST_ERROR] = ""
        }
    }

    override suspend fun setSyncInterval(interval: SyncInterval) {
        dataStore.edit { prefs ->
            prefs[Keys.SYNC_INTERVAL_MINUTES] = interval.minutes
        }
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
        }
    }

    override suspend fun updateSyncStatus(
        lastSyncMillis: Long,
        error: String?,
        initialSyncCompleted: Boolean?
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_MILLIS] = lastSyncMillis
            prefs[Keys.LAST_ERROR] = error.orEmpty()
            if (initialSyncCompleted != null) {
                prefs[Keys.INITIAL_LIVE_SYNC_DONE] = initialSyncCompleted
            }
        }
    }

    private fun decodeUrls(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(String.serializer()), raw)
        }.getOrDefault(emptyList())
    }
}
