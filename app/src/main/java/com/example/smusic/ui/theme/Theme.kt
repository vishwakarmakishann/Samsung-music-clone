package com.example.smusic.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class SamsungPalette(
    val isDark: Boolean,
    val outerBackground: Color,
    val cardBackground: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val divider: Color,
    val accentBlue: Color,
    val thumbnailStroke: Color,
    val nowPlayingTop: Color,
    val popupBackground: Color,
)

private val LightSamsungPalette = SamsungPalette(
    isDark = false,
    outerBackground = SamsungLightOuterBg,
    cardBackground = SamsungLightCardBg,
    textPrimary = SamsungLightTextPrimary,
    textSecondary = SamsungLightTextSecondary,
    divider = SamsungLightDivider,
    accentBlue = SamsungLightAccentBlue,
    thumbnailStroke = SamsungLightThumbnailStroke,
    nowPlayingTop = SamsungLightNowPlayingTop,
    popupBackground = SamsungLightPopupBg,
)

private val DarkSamsungPalette = SamsungPalette(
    isDark = true,
    outerBackground = SamsungDarkOuterBg,
    cardBackground = SamsungDarkCardBg,
    textPrimary = SamsungDarkTextPrimary,
    textSecondary = SamsungDarkTextSecondary,
    divider = SamsungDarkDivider,
    accentBlue = SamsungDarkAccentBlue,
    thumbnailStroke = SamsungDarkThumbnailStroke,
    nowPlayingTop = SamsungDarkNowPlayingTop,
    popupBackground = SamsungDarkPopupBg,
)

val LocalSamsungPalette = staticCompositionLocalOf { LightSamsungPalette }

private val DarkColorScheme = darkColorScheme(
    primary = SamsungDarkAccentBlue,
    onPrimary = Color.White,
    background = SamsungDarkOuterBg,
    onBackground = SamsungDarkTextPrimary,
    surface = SamsungDarkCardBg,
    onSurface = SamsungDarkTextPrimary,
    onSurfaceVariant = SamsungDarkTextSecondary,
    surfaceVariant = Color(0xFF25252A),
    outlineVariant = SamsungDarkDivider,
)

private val LightColorScheme = lightColorScheme(
    primary = SamsungLightAccentBlue,
    onPrimary = Color.White,
    background = SamsungLightOuterBg,
    onBackground = SamsungLightTextPrimary,
    surface = SamsungLightCardBg,
    onSurface = SamsungLightTextPrimary,
    onSurfaceVariant = SamsungLightTextSecondary,
    surfaceVariant = Color(0xFFE7E7EC),
    outlineVariant = SamsungLightDivider,
)

@Composable
fun SmusicTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val samsungPalette = if (darkTheme) DarkSamsungPalette else LightSamsungPalette

    CompositionLocalProvider(LocalSamsungPalette provides samsungPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
