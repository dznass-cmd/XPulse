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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import androidx.wear.compose.material.scrollAway
import com.xpulse.wear.R
import com.xpulse.wear.data.model.TweetItem
import com.xpulse.wear.data.parser.DateParser
import com.xpulse.wear.ui.components.AuthorAvatar
import com.xpulse.wear.ui.components.StatusPill
import com.xpulse.wear.ui.theme.XPulsePalette

private val DetailPadding = PaddingValues(top = 28.dp, bottom = 36.dp, start = 14.dp, end = 14.dp)
private val DetailSpacing = Arrangement.spacedBy(8.dp)
private val DetailBodyShape = RoundedCornerShape(14.dp)

@Composable
fun TweetDetailScreen(
    tweet: TweetItem?,
    onToggleRead: (String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(tweet?.id) {
        if (tweet != null && !tweet.isRead) {
            onToggleRead(tweet.id, true)
        }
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
            contentPadding = DetailPadding,
            verticalArrangement = DetailSpacing,
            autoCentering = AutoCenteringParams(itemIndex = 0)
        ) {
            if (tweet == null) {
                item(key = "missing") {
                    Chip(
                        onClick = onBack,
                        label = { Text(stringResource(R.string.action_back)) },
                        colors = ChipDefaults.secondaryChipColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                return@ScalingLazyColumn
            }

            item(key = "author") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AuthorAvatar(
                        authorName = tweet.authorName,
                        handle = tweet.handle,
                        size = 30.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tweet.authorName,
                            style = MaterialTheme.typography.title2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "@${tweet.handle}",
                            style = MaterialTheme.typography.caption1,
                            color = XPulsePalette.PrimaryBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (tweet.isRetweet || tweet.isReply || tweet.hasMedia) {
                item(key = "badges") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (tweet.isRetweet) {
                            StatusPill(
                                text = stringResource(R.string.tag_retweet),
                                accentColor = XPulsePalette.RetweetGreen,
                                iconRes = R.drawable.ic_repeat
                            )
                        }
                        if (tweet.isReply) {
                            StatusPill(
                                text = stringResource(R.string.tag_reply),
                                accentColor = XPulsePalette.TextSecondary
                            )
                        }
                        if (tweet.hasMedia) {
                            StatusPill(
                                text = stringResource(R.string.tag_media),
                                accentColor = XPulsePalette.PrimaryBlue,
                                iconRes = R.drawable.ic_media
                            )
                        }
                    }
                }
            }

            item(key = "body") {
                Text(
                    text = tweet.text,
                    style = MaterialTheme.typography.body1.copy(
                        fontSize = 14.sp,
                        lineHeight = 19.sp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(DetailBodyShape)
                        .background(XPulsePalette.Surface)
                        .padding(12.dp)
                )
            }

            item(key = "meta") {
                val formattedDate = remember(tweet.publishedAtMillis) {
                    DateParser.formatDetailDate(tweet.publishedAtMillis)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.caption1
                    )
                    if (tweet.feedLabel.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.detail_source, tweet.feedLabel),
                            style = MaterialTheme.typography.caption2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (tweet.hasMedia) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.detail_has_media),
                            style = MaterialTheme.typography.caption2,
                            color = XPulsePalette.PrimaryBlue
                        )
                    }
                }
            }

            item(key = "toggle_read") {
                Chip(
                    onClick = { onToggleRead(tweet.id, !tweet.isRead) },
                    label = {
                        Text(
                            stringResource(
                                if (tweet.isRead) R.string.action_mark_unread else R.string.action_mark_read
                            )
                        )
                    },
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = ChipDefaults.secondaryChipColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "back") {
                Chip(
                    onClick = onBack,
                    label = { Text(stringResource(R.string.action_back)) },
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = ChipDefaults.primaryChipColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
