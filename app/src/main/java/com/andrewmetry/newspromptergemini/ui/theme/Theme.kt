package com.andrewmetry.newspromptergemini.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object StudioColors {
    val PureBlack = Color(0xFF000000)
    val ObsidianBg = Color(0xFF0A0C10)
    val SurfaceDark = Color(0xFF131720)
    val CardDark = Color(0xFF1B212E)
    val BorderSubtle = Color(0xFF2A3244)

    val BroadcastGold = Color(0xFFF5C542)
    val BroadcastGoldMuted = Color(0x33F5C542)
    val LiveCrimson = Color(0xFFE53935)
    val LiveCrimsonDark = Color(0xFFB71C1C)
    val SyncedEmerald = Color(0xFF2ECC71)
    val WarningAmber = Color(0xFFFFB74D)

    val TextPrimary = Color(0xFFF7F9FC)
    val TextSecondary = Color(0xFFA7B1C2)
    val TextMuted = Color(0xFF6E788A)
}

private val StudioDarkScheme = darkColorScheme(
    primary = StudioColors.BroadcastGold,
    onPrimary = Color(0xFF111318),
    primaryContainer = Color(0xFF3A3010),
    onPrimaryContainer = StudioColors.BroadcastGold,
    secondary = Color(0xFF5C8DF6),
    onSecondary = Color.White,
    background = StudioColors.ObsidianBg,
    onBackground = StudioColors.TextPrimary,
    surface = StudioColors.SurfaceDark,
    onSurface = StudioColors.TextPrimary,
    surfaceVariant = StudioColors.CardDark,
    onSurfaceVariant = StudioColors.TextSecondary,
    outline = StudioColors.BorderSubtle,
    error = StudioColors.LiveCrimson,
    onError = Color.White
)

private val StudioTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp
    )
)

@Composable
fun NewsPrompterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioDarkScheme,
        typography = StudioTypography,
        content = content
    )
}
