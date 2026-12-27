package com.xpulse.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Switch
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.ToggleChip
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import androidx.wear.compose.material.scrollAway
import com.xpulse.wear.R
import com.xpulse.wear.data.model.FeedUrlValidator
import com.xpulse.wear.data.model.SyncInterval
import com.xpulse.wear.data.parser.DateParser
import com.xpulse.wear.ui.XPulseUiState
import com.xpulse.wear.ui.theme.XPulsePalette

private val SettingsPadding = PaddingValues(top = 28.dp, bottom = 36.dp, start = 10.dp, end = 10.dp)
private val SettingsSpacing = Arrangement.spacedBy(6.dp)

@Composable
fun SettingsScreen(
    uiState: XPulseUiState,
    onAddFeedClick: () -> Unit,
    onRemoveFeed: (String) -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onCycleSyncInterval: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onTestNotification: () -> Unit,
    onClearCache: () -> Unit
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val focusRequester = remember { FocusRequester() }
    val settings = uiState.settings

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val intervalLabel = stringResource(
        when (settings.syncInterval) {
            SyncInterval.OFF -> R.string.interval_off
            SyncInterval.MIN_15 -> R.string.interval_15m
            SyncInterval.MIN_30 -> R.string.interval_30m
            SyncInterval.HOUR_1 -> R.string.interval_60m
            SyncInterval.HOUR_3 -> R.string.interval_180m
        }
    )

    val formattedSyncTime = remember(settings.lastSyncMillis) {
        if (settings.lastSyncMillis > 0L) DateParser.formatSyncTime(settings.lastSyncMillis) else null
    }
    val lastSyncLabel = if (formattedSyncTime != null) {
        stringResource(R.string.settings_last_sync, formattedSyncTime)
    } else {
        stringResource(R.string.settings_never_synced)
    }

    Scaffold(
        timeText = { TimeText(modifier = Modifier.scrollAway(listState)) },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
    ) {
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(XPulsePalette.Background)
                .rotaryScrollable(
                    behavior = RotaryScrollableDefaults.behavior(scrollableState = listState),
                    focusRequester = focusRequester
                )
                .focusRequester(focusRequester)
                .focusable(),
            state = listState,
            contentPadding = SettingsPadding,
            verticalArrangement = SettingsSpacing,
            autoCentering = AutoCenteringParams(itemIndex = 0)
        ) {
            item(key = "title") {
                ListHeader {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.title1
                    )
                }
            }

            item(key = "source_section") {
                Text(
                    text = stringResource(R.string.settings_section_source),
                    style = MaterialTheme.typography.caption1,
                    color = XPulsePalette.PrimaryBlue,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "add_feed") {
                Chip(
                    onClick = onAddFeedClick,
                    label = { Text(stringResource(R.string.action_add_feed)) },
                    secondaryLabel = {
                        Text(
                            text = if (settings.feedUrls.isEmpty()) {
                                stringResource(R.string.settings_no_feeds)
                            } else {
                                stringResource(R.string.settings_feeds_count, settings.feedUrls.size)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    colors = ChipDefaults.primaryChipColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            items(
                items = settings.feedUrls,
                key = { "feed:$it" }
            ) { url ->
                Chip(
                    onClick = { onRemoveFeed(url) },
                    label = {
                        Text(
                            text = FeedUrlValidator.shortLabel(url),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = stringResource(R.string.action_remove),
                            color = XPulsePalette.ErrorRed
                        )
                    },
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = stringResource(R.string.action_remove),
                            tint = XPulsePalette.ErrorRed,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = ChipDefaults.secondaryChipColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "demo_toggle") {
                ToggleChip(
                    checked = settings.demoMode,
                    onCheckedChange = onToggleDemoMode,
                    label = { Text(stringResource(R.string.settings_demo_mode)) },
                    secondaryLabel = {
                        Text(
                            stringResource(
                                if (settings.demoMode) R.string.settings_demo_mode_on
                                else R.string.settings_demo_mode_off
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    toggleControl = {
                        Switch(checked = settings.demoMode)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "sync_section") {
                Text(
                    text = stringResource(R.string.settings_section_sync),
                    style = MaterialTheme.typography.caption1,
                    color = XPulsePalette.PrimaryBlue,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "sync_interval") {
                Chip(
                    onClick = onCycleSyncInterval,
                    label = { Text(stringResource(R.string.settings_sync_interval)) },
                    secondaryLabel = { Text(intervalLabel) },
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = ChipDefaults.secondaryChipColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "notifications_toggle") {
                ToggleChip(
                    checked = settings.notificationsEnabled,
                    onCheckedChange = onToggleNotifications,
                    label = { Text(stringResource(R.string.settings_notifications)) },
                    secondaryLabel = {
                        Text(
                            stringResource(
                                if (settings.notificationsEnabled) R.string.settings_notifications_on
                                else R.string.settings_notifications_off
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    appIcon = {
                        Icon(
                            painter = painterResource(
                                if (settings.notificationsEnabled) R.drawable.ic_bell
                                else R.drawable.ic_bell_off
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    toggleControl = {
                        Switch(checked = settings.notificationsEnabled)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "test_notification") {
                Chip(
                    onClick = onTestNotification,
                    label = { Text(stringResource(R.string.action_test_notification)) },
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_bell),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = ChipDefaults.secondaryChipColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "clear_cache") {
                Chip(
                    onClick = onClearCache,
                    label = { Text(stringResource(R.string.action_clear_cache)) },
                    secondaryLabel = {
                        Text(stringResource(R.string.settings_total_posts, uiState.tweets.size))
                    },
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = ChipDefaults.secondaryChipColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "status_footer") {
                Text(
                    text = lastSyncLabel,
                    style = MaterialTheme.typography.caption2,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
