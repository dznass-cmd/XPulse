package com.xpulse.wear.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Typography

object XPulsePalette {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF16181C)
    val SurfaceElevated = Color(0xFF202327)
    val Border = Color(0xFF2F3336)
    val PrimaryBlue = Color(0xFF1D9BF0)
    val PrimaryBlueDim = Color(0xFF12344D)
    val TextPrimary = Color(0xFFF7F9F9)
    val TextSecondary = Color(0xFF8B98A5)
    val RetweetGreen = Color(0xFF00BA7C)
    val DemoAmber = Color(0xFFFFB020)
    val ErrorRed = Color(0xFFF4212E)

    val AvatarPalette = listOf(
        Color(0xFF1D9BF0),
        Color(0xFF00BA7C),
        Color(0xFF7856FF),
        Color(0xFFF91880),
        Color(0xFFFF7A00),
        Color(0xFF00A8E8)
    )

    fun avatarColorFor(handle: String): Color {
        val hash = handle.lowercase().fold(0) { acc, c -> (acc * 31 + c.code) and 0x7FFFFFFF }
        return AvatarPalette[hash % AvatarPalette.size]
    }
}

private val WearColorPalette = Colors(
    primary = XPulsePalette.PrimaryBlue,
    primaryVariant = Color(0xFF1A8CD8),
    secondary = XPulsePalette.RetweetGreen,
    secondaryVariant = Color(0xFF009966),
    background = XPulsePalette.Background,
    surface = XPulsePalette.Surface,
    error = XPulsePalette.ErrorRed,
    onPrimary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFF000000),
    onBackground = XPulsePalette.TextPrimary,
    onSurface = XPulsePalette.TextPrimary,
    onSurfaceVariant = XPulsePalette.TextSecondary,
    onError = Color(0xFFFFFFFF)
)

private val WearTypography = Typography(
    title1 = TextStyle(
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = XPulsePalette.TextPrimary
    ),
    title2 = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = XPulsePalette.TextPrimary
    ),
    title3 = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = XPulsePalette.TextPrimary
    ),
    body1 = TextStyle(
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
        color = XPulsePalette.TextPrimary
    ),
    body2 = TextStyle(
        fontSize = 12.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Normal,
        color = XPulsePalette.TextSecondary
    ),
    caption1 = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        color = XPulsePalette.TextSecondary
    ),
    caption2 = TextStyle(
        fontSize = 10.sp,
        lineHeight = 12.sp,
        fontWeight = FontWeight.Medium,
        color = XPulsePalette.TextSecondary
    )
)

@Composable
fun XPulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = WearColorPalette,
        typography = WearTypography,
        content = content
    )
}
