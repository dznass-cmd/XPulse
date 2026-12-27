package com.xpulse.wear.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.xpulse.wear.data.model.SyncInterval
import java.util.concurrent.TimeUnit

object SyncScheduler {
    private const val UNIQUE_WORK_NAME = "xpulse_periodic_sync"

    fun schedule(context: Context, interval: SyncInterval) {
        val workManager = WorkManager.getInstance(context)
        if (interval == SyncInterval.OFF) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        // Flex window lets Wear OS Doze/JobScheduler batch wakeups to conserve Watch 7 battery
        val request = PeriodicWorkRequestBuilder<TweetSyncWorker>(
            interval.minutes,
            TimeUnit.MINUTES,
            interval.flexMinutes(),
            TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
