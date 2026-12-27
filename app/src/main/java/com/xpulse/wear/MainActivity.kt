package com.xpulse.wear

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.xpulse.wear.sync.NotificationHelper
import com.xpulse.wear.ui.XPulseViewModel
import com.xpulse.wear.ui.screens.AddFeedScreen
import com.xpulse.wear.ui.screens.SettingsScreen
import com.xpulse.wear.ui.screens.TimelineScreen
import com.xpulse.wear.ui.screens.TweetDetailScreen
import com.xpulse.wear.ui.theme.XPulseTheme

private object Routes {
    const val TIMELINE = "timeline"
    const val DETAIL = "detail/{tweetId}"
    const val SETTINGS = "settings"
    const val ADD_FEED = "add_feed"

    fun detail(tweetId: String): String = "detail/${Uri.encode(tweetId)}"
}

class MainActivity : ComponentActivity() {
    private val viewModel: XPulseViewModel by viewModels()
    private val pendingTweetId = mutableStateOf<String?>(null)
    private var pendingTestNotification = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val sendTestAfterGrant = pendingTestNotification
        pendingTestNotification = false
        viewModel.setNotificationsEnabled(granted)
        if (granted && sendTestAfterGrant) {
            viewModel.sendTestNotification()
        } else if (!granted) {
            Toast.makeText(this, getString(R.string.toast_notifications_denied), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        handleIncomingIntent(intent)

        setContent {
            XPulseTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val navController = rememberSwipeDismissableNavController()
                val tweetToOpen by pendingTweetId

                LaunchedEffect(Unit) {
                    viewModel.events.collect { msg ->
                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    }
                }

                // Open tweet directly if launched or resumed from a notification tap
                LaunchedEffect(uiState.initialLoaded, tweetToOpen) {
                    if (!uiState.initialLoaded) return@LaunchedEffect
                    val openId = tweetToOpen
                    if (!openId.isNullOrBlank()) {
                        pendingTweetId.value = null
                        navController.navigate(Routes.detail(openId))
                    }
                }

                SwipeDismissableNavHost(
                    navController = navController,
                    startDestination = Routes.TIMELINE
                ) {
                    composable(Routes.TIMELINE) {
                        TimelineScreen(
                            uiState = uiState,
                            onRefresh = { viewModel.refresh(notifyIfNew = true) },
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            onTweetClick = { tweetId ->
                                navController.navigate(Routes.detail(tweetId))
                            },
                            onMarkAllRead = { viewModel.markAllRead() }
                        )
                    }

                    composable(
                        route = Routes.DETAIL,
                        arguments = listOf(navArgument("tweetId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val encodedId = backStackEntry.arguments?.getString("tweetId").orEmpty()
                        val tweetId = Uri.decode(encodedId)
                        TweetDetailScreen(
                            tweet = uiState.tweets.firstOrNull { it.id == tweetId },
                            onToggleRead = { id, read -> viewModel.markRead(id, read) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            uiState = uiState,
                            onAddFeedClick = { navController.navigate(Routes.ADD_FEED) },
                            onRemoveFeed = { url -> viewModel.removeFeedUrl(url) },
                            onToggleDemoMode = { enabled -> viewModel.setDemoMode(enabled) },
                            onCycleSyncInterval = { viewModel.cycleSyncInterval() },
                            onToggleNotifications = { enabled ->
                                if (enabled && !NotificationHelper.hasNotificationPermission(this@MainActivity) &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                ) {
                                    pendingTestNotification = false
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.setNotificationsEnabled(enabled)
                                }
                            },
                            onTestNotification = {
                                if (!NotificationHelper.hasNotificationPermission(this@MainActivity) &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                ) {
                                    pendingTestNotification = true
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.sendTestNotification()
                                }
                            },
                            onClearCache = { viewModel.clearCache() }
                        )
                    }

                    composable(Routes.ADD_FEED) {
                        AddFeedScreen(
                            onSubmit = { url ->
                                viewModel.addFeedUrl(url) {
                                    navController.popBackStack()
                                }
                            },
                            onCancel = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        val openTweetId = intent.getStringExtra(NotificationHelper.EXTRA_TWEET_ID)
        if (!openTweetId.isNullOrBlank()) {
            intent.removeExtra(NotificationHelper.EXTRA_TWEET_ID)
            pendingTweetId.value = openTweetId
        }

        val data = intent.data ?: return
        if (intent.action == Intent.ACTION_VIEW &&
            data.scheme.equals("xpulse", ignoreCase = true) &&
            data.host.equals("add-feed", ignoreCase = true)
        ) {
            val feedUrl = data.getQueryParameter("url")
            if (!feedUrl.isNullOrBlank()) {
                viewModel.addFeedUrl(feedUrl)
            }
        }
    }
}
