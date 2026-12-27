package com.xpulse.wear.data.network

import com.xpulse.wear.data.model.FeedHttpValidators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface FetchResult {
    data class Modified(
        val body: String,
        val validators: FeedHttpValidators
    ) : FetchResult

    data object NotModified : FetchResult
}

interface FeedFetcher {
    suspend fun fetch(url: String, validators: FeedHttpValidators? = null): FetchResult
}

class OkHttpFeedFetcher(
    private val client: OkHttpClient = defaultClient()
) : FeedFetcher {

    override suspend fun fetch(url: String, validators: FeedHttpValidators?): FetchResult =
        withContext(Dispatchers.IO) {
            val requestBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", "XPulseWear/1.0 (WearOS; RSS/JSON reader)")
                .header(
                    "Accept",
                    "application/rss+xml, application/atom+xml, application/xml, application/feed+json, application/json, text/xml;q=0.9, */*;q=0.5"
                )

            validators?.etag?.takeIf { it.isNotBlank() }?.let {
                requestBuilder.header("If-None-Match", it)
            }
            validators?.lastModified?.takeIf { it.isNotBlank() }?.let {
                requestBuilder.header("If-Modified-Since", it)
            }

            client.newCall(requestBuilder.build()).execute().use { response ->
                if (response.code == HTTP_NOT_MODIFIED) {
                    return@withContext FetchResult.NotModified
                }
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Empty body")
                val declaredLength = body.contentLength()
                if (declaredLength > MAX_RESPONSE_BYTES) {
                    throw IOException("Feed exceeds 2 MB limit")
                }
                val source = body.source()
                source.request(MAX_RESPONSE_BYTES + 1)
                if (source.buffer.size > MAX_RESPONSE_BYTES) {
                    throw IOException("Feed exceeds 2 MB limit")
                }
                FetchResult.Modified(
                    body = body.string(),
                    validators = FeedHttpValidators(
                        etag = response.header("ETag"),
                        lastModified = response.header("Last-Modified")
                    )
                )
            }
        }

    companion object {
        private const val HTTP_NOT_MODIFIED = 304
        private const val MAX_RESPONSE_BYTES = 2L * 1024L * 1024L
        private const val HTTP_CACHE_SIZE_BYTES = 5L * 1024L * 1024L

        fun defaultClient(cacheDir: File? = null): OkHttpClient {
            val builder = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .callTimeout(25, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .connectionPool(ConnectionPool(4, 30, TimeUnit.SECONDS))
                .followRedirects(true)
                .followSslRedirects(true)

            if (cacheDir != null) {
                builder.cache(Cache(File(cacheDir, "xpulse_http_cache"), HTTP_CACHE_SIZE_BYTES))
            }
            return builder.build()
        }
    }
}
