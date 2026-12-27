package com.xpulse.wear.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.xpulse.wear.XPulseApp
import kotlinx.coroutines.flow.first

class TweetSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? XPulseApp ?: return Result.failure()
        val settings = app.repository.settingsFlow.first()
        if (settings.demoMode || settings.feedUrls.isEmpty()) {
            return Result.success()
        }

        val outcome = app.repository.sync()
        if (outcome.newlyArrived.isNotEmpty() && settings.notificationsEnabled) {
            NotificationHelper.notifyNewTweets(applicationContext, outcome.newlyArrived)
        }

        return if (outcome.errorMessage != null && outcome.tweets.isEmpty()) {
            Result.retry()
        } else {
            Result.success()
        }
    }
}
