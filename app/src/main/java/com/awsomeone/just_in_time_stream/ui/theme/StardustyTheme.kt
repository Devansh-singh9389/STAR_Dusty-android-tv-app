package com.awsomeone.just_in_time_stream.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import com.awsomeone.just_in_time_stream.core.model.DeviceTier

object StardustyColors {
    val BgCanvas = Color(0xFF080306)
    val BgSurface = Color(0xFF100409)
    val BgCard = Color(0xFF16060B)
    val BgCardHover = Color(0xFF260914)
    val BgElevated = Color(0xFF380E1D)

    val AccentRuby = Color(0xFFC42852)
    val AccentCrimson = Color(0xFF861E3B)
    val AccentRose = Color(0xFFE297AD)

    val TextPrimary = Color(0xFFF8F4F5)
    val TextSecondary = Color(0xFFEFE4E8)
    val TextMuted = Color(0xFFB89FA8)

    val BadgeGold = Color(0xFFF5B53F)
    val StatusLive = Color(0xFF46D369)
    val DangerRed = Color(0xFFE5484D)
}

object StardustyDimens {
    val OverscanHorizontal = 48.dp
    val OverscanVertical = 28.dp
    val RailCollapsedWidth = 64.dp
    val RailExpandedWidth = 220.dp
    val CardLandscapeWidth = 196.dp
    val CardLandscapeHeight = 110.dp
    val CardTopTenWidth = 140.dp
    val CardTopTenHeight = 210.dp
    val CardEpisodeThumbWidth = 160.dp
    val CardEpisodeThumbHeight = 90.dp
    val FocusBorderWidth = 2.5.dp
    val UnfocusedBorderWidth = 1.dp
}

object StardustyType {
    private val displayFamily = FontFamily.SansSerif

    val HeroDisplay = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp,
        color = StardustyColors.TextPrimary
    )

    val ScreenTitle = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        color = StardustyColors.TextPrimary
    )

    val ShelfHeader = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = StardustyColors.TextPrimary
    )

    val CardTitle = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        color = StardustyColors.TextPrimary
    )

    val Body = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = StardustyColors.TextSecondary
    )

    val Caption = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = StardustyColors.TextMuted
    )

    val MicroBadge = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp
    )
}

val LocalDeviceTier = staticCompositionLocalOf { DeviceTier.STANDARD }

@OptIn(ExperimentalTvMaterial3Api::class)
private val StardustyDarkScheme = darkColorScheme(
    primary = StardustyColors.AccentRuby,
    onPrimary = StardustyColors.TextPrimary,
    secondary = StardustyColors.BgElevated,
    onSecondary = StardustyColors.TextPrimary,
    tertiary = StardustyColors.AccentRose,
    background = StardustyColors.BgCanvas,
    onBackground = StardustyColors.TextPrimary,
    surface = StardustyColors.BgSurface,
    onSurface = StardustyColors.TextPrimary,
    surfaceVariant = StardustyColors.BgCard,
    onSurfaceVariant = StardustyColors.TextSecondary,
    border = StardustyColors.AccentRose
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun StardustyTvTheme(
    deviceTier: DeviceTier = DeviceTier.STANDARD,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalDeviceTier provides deviceTier) {
        MaterialTheme(
            colorScheme = StardustyDarkScheme,
            content = content
        )
    }
}
