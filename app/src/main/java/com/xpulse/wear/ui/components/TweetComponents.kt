package com.xpulse.wear.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.xpulse.wear.R
import com.xpulse.wear.data.model.TweetItem
import com.xpulse.wear.data.parser.DateParser
import com.xpulse.wear.ui.theme.XPulsePalette

private val CardShape = RoundedCornerShape(16.dp)
private val PillShape = RoundedCornerShape(50)
private val UnreadBorder = BorderStroke(1.dp, XPulsePalette.PrimaryBlue.copy(alpha = 0.45f))
private val ReadBorder = BorderStroke(1.dp, XPulsePalette.Border)
private val ReadBodyColor = XPulsePalette.TextPrimary.copy(alpha = 0.85f)

@Composable
fun AuthorAvatar(
    authorName: String,
    handle: String,
    size: Dp = 24.dp
) {
    val bgColor = remember(handle) { XPulsePalette.avatarColorFor(handle) }
    val initial = remember(authorName, handle) {
        (authorName.ifBlank { handle }).trim().firstOrNull()?.uppercaseChar()?.toString() ?: "X"
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            color = Color.White,
            fontSize = (size.value * 0.48f).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    accentColor: Color,
    iconRes: Int? = null
) {
    val pillBg = remember(accentColor) { accentColor.copy(alpha = 0.16f) }
    Row(
        modifier = Modifier
            .clip(PillShape)
            .background(pillBg)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(10.dp)
            )
        }
        Text(
            text = text,
            color = accentColor,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun TweetCard(
    tweet: TweetItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderStroke = if (!tweet.isRead) UnreadBorder else ReadBorder
    val relativeTime = remember(tweet.publishedAtMillis) {
        DateParser.formatRelativeLocalized(tweet.publishedAtMillis)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(XPulsePalette.Surface)
            .border(borderStroke, CardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AuthorAvatar(
                authorName = tweet.authorName,
                handle = tweet.handle,
                size = 22.dp
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tweet.authorName,
                    style = MaterialTheme.typography.title3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@${tweet.handle}",
                    style = MaterialTheme.typography.caption2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = relativeTime,
                    style = MaterialTheme.typography.caption2,
                    maxLines = 1
                )
                if (!tweet.isRead) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(XPulsePalette.PrimaryBlue)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = tweet.text,
            style = MaterialTheme.typography.body1,
            color = if (tweet.isRead) ReadBodyColor else XPulsePalette.TextPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )

        if (tweet.isRetweet || tweet.isReply || tweet.hasMedia) {
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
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
}
