package com.xpulse.wear.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.xpulse.wear.MainActivity
import com.xpulse.wear.R
import com.xpulse.wear.data.model.TweetItem

object NotificationHelper {
    const val CHANNEL_ID = "xpulse_new_tweets"
    const val EXTRA_TWEET_ID = "extra_tweet_id"

    private const val GROUP_KEY = "com.xpulse.wear.GROUP_TWEETS"
    private const val SUMMARY_ID = 1000
    private const val TEST_NOTIFICATION_ID = 1999
    private const val MAX_INDIVIDUAL_NOTIFICATIONS = 3

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_desc)
            enableVibration(true)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun notifyNewTweets(context: Context, tweets: List<TweetItem>) {
        if (tweets.isEmpty()) return
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val nm = NotificationManagerCompat.from(context)
        val previewTweets = tweets.take(MAX_INDIVIDUAL_NOTIFICATIONS)

        previewTweets.forEachIndexed { index, tweet ->
            val pendingIntent = createOpenTweetIntent(context, tweet.id, requestCode = 2000 + index)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("${tweet.authorName} (@${tweet.handle})")
                .setContentText(tweet.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(tweet.text))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setGroup(GROUP_KEY)
                .setContentIntent(pendingIntent)
                .build()

            runCatching {
                nm.notify(tweet.id.hashCode(), notification)
            }
        }

        if (tweets.size > 1) {
            val summaryIntent = createOpenTweetIntent(context, null, requestCode = SUMMARY_ID)
            val summary = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.notif_summary_title, tweets.size))
                .setContentText(context.getString(R.string.notif_summary_text))
                .setGroup(GROUP_KEY)
                .setGroupSummary(true)
                .setAutoCancel(true)
                .setContentIntent(summaryIntent)
                .build()

            runCatching {
                nm.notify(SUMMARY_ID, summary)
            }
        }
    }

    fun sendTestNotification(context: Context): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val intent = createOpenTweetIntent(context, "demo-1", requestCode = TEST_NOTIFICATION_ID)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_test_author))
            .setContentText(context.getString(R.string.notif_test_text))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(context.getString(R.string.notif_test_text))
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(intent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    private fun createOpenTweetIntent(
        context: Context,
        tweetId: String?,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (tweetId != null) {
                putExtra(EXTRA_TWEET_ID, tweetId)
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
