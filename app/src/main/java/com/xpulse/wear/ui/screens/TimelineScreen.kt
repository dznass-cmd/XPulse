package com.xpulse.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.scrollAway
import com.xpulse.wear.R
import com.xpulse.wear.ui.XPulseUiState
import com.xpulse.wear.ui.components.StatusPill
import com.xpulse.wear.ui.components.TweetCard
import com.xpulse.wear.ui.theme.XPulsePalette

private val TimelinePadding = PaddingValues(top = 28.dp, bottom = 34.dp, start = 10.dp, end = 10.dp)
private val TimelineSpacing = Arrangement.spacedBy(6.dp)
private val TimelineAutoCenter = AutoCenteringParams(itemIndex = 0)

@Composable
fun TimelineScreen(
    uiState: XPulseUiState,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onTweetClick: (String) -> Unit,
    onMarkAllRead: () -> Unit
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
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
            contentPadding = TimelinePadding,
            verticalArrangement = TimelineSpacing,
            autoCentering = TimelineAutoCenter
        ) {
            item(key = "header") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.title1
                        )
                        StatusPill(
                            text = stringResource(
                                if (uiState.settings.demoMode) R.string.subtitle_demo else R.string.subtitle_live
                            ),
                            accentColor = if (uiState.settings.demoMode) {
                                XPulsePalette.DemoAmber
                            } else {
                                XPulsePalette.RetweetGreen
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (uiState.unreadCount > 0) {
                            stringResource(R.string.unread_badge, uiState.unreadCount)
                        } else {
                            stringResource(R.string.all_caught_up)
                        },
                        style = MaterialTheme.typography.caption1,
                        color = if (uiState.unreadCount > 0) {
                            XPulsePalette.PrimaryBlue
                        } else {
                            XPulsePalette.TextSecondary
                        }
                    )
                }
            }

            item(key = "actions") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 2.dp)
                ) {
                    Button(
                        onClick = onRefresh,
                        enabled = !uiState.isRefreshing,
                        modifier = Modifier.size(40.dp),
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = XPulsePalette.PrimaryBlueDim,
                            contentColor = XPulsePalette.PrimaryBlue
                        )
                    ) {
                        if (uiState.isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                indicatorColor = XPulsePalette.PrimaryBlue
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.ic_refresh),
                                contentDescription = stringResource(R.string.action_refresh),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(40.dp),
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = XPulsePalette.SurfaceElevated,
                            contentColor = XPulsePalette.TextPrimary
                        )
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.action_settings),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (uiState.syncError != null) {
                item(key = "sync_error") {
                    Text(
                        text = stringResource(R.string.error_sync, uiState.syncError),
                        style = MaterialTheme.typography.caption2,
                        color = XPulsePalette.ErrorRed,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                    )
                }
            }

            if (uiState.tweets.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.empty_title),
                            style = MaterialTheme.typography.title2,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.empty_subtitle),
                            style = MaterialTheme.typography.body2,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        CompactChip(
                            onClick = onOpenSettings,
                            label = { Text(stringResource(R.string.action_settings)) },
                            colors = ChipDefaults.primaryChipColors()
                        )
                    }
                }
            } else {
                items(
                    items = uiState.tweets,
                    key = { it.id }
                ) { tweet ->
                    TweetCard(
                        tweet = tweet,
                        onClick = { onTweetClick(tweet.id) }
                    )
                }

                if (uiState.unreadCount > 0) {
                    item(key = "mark_all_read") {
                        CompactChip(
                            onClick = onMarkAllRead,
                            label = {
                                Text(
                                    text = stringResource(R.string.action_mark_all_read),
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            icon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = ChipDefaults.secondaryChipColors()
                        )
                    }
                }
            }
        }
    }
}
