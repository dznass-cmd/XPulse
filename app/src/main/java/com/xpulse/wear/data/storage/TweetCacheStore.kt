package com.xpulse.wear.data.storage

import android.content.Context
import com.xpulse.wear.data.model.CachedTimeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

interface TweetCacheStore {
    suspend fun read(): CachedTimeline
    suspend fun write(cache: CachedTimeline)
    suspend fun clear()
}

class FileTweetCacheStore(
    context: Context,
    private val fileName: String = "tweets_cache.json"
) : TweetCacheStore {
    private val cacheFile = File(context.filesDir, fileName)
    private val tempFile = File(context.filesDir, "$fileName.tmp")
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override suspend fun read(): CachedTimeline = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!cacheFile.exists()) return@withContext CachedTimeline()
            runCatching {
                val raw = cacheFile.readText(Charsets.UTF_8)
                json.decodeFromString(CachedTimeline.serializer(), raw)
            }.getOrDefault(CachedTimeline())
        }
    }

    override suspend fun write(cache: CachedTimeline) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val encoded = json.encodeToString(CachedTimeline.serializer(), cache)
            tempFile.writeText(encoded, Charsets.UTF_8)
            if (!tempFile.renameTo(cacheFile)) {
                cacheFile.writeText(encoded, Charsets.UTF_8)
                tempFile.delete()
            }
        }
    }

    override suspend fun clear() = mutex.withLock {
        withContext(Dispatchers.IO) {
            cacheFile.delete()
            tempFile.delete()
            Unit
        }
    }
}
