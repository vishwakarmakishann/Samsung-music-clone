package com.example.smusic.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.io.File

/**
 * Samsung One UI tab font family (matches "sec-roboto-light" -> Roboto-Regular on Galaxy devices).
 */
val SamsungTabFontFamily: FontFamily by lazy {
    val regularFile = File("/system/fonts/Roboto-Regular.ttf")
    if (regularFile.exists() && regularFile.canRead()) {
        runCatching {
            FontFamily(
                Font(regularFile, FontWeight.Normal),
            )
        }.getOrElse { FontFamily.SansSerif }
    } else {
        FontFamily.SansSerif
    }
}

/**
 * Bold sans-serif matched closely to the top-left "Samsung Music" wordmark stroke weight
 * (~5.5px stems vs Samsung Music's 5.33px; Roboto-Black was +43% too heavy).
 * Loading Roboto-Bold.ttf directly avoids Compose's API 30 weight fallback.
 */
val SamsungLogoFontFamily: FontFamily by lazy {
    val boldFile = File("/system/fonts/Roboto-Bold.ttf")
    if (boldFile.exists() && boldFile.canRead()) {
        runCatching {
            FontFamily(
                Font(boldFile, FontWeight.Bold),
            )
        }.getOrElse { FontFamily.SansSerif }
    } else {
        FontFamily.SansSerif
    }
}

/**
 * Heavy display sans-serif for full-screen Apple Music–style synced lyrics.
 * Loads Roboto-Black.ttf directly on API 30 so bold/black weight renders authentically.
 */
val AppleMusicLyricsFontFamily: FontFamily by lazy {
    val blackFile = File("/system/fonts/Roboto-Black.ttf")
    val boldFile = File("/system/fonts/Roboto-Bold.ttf")
    val target = when {
        blackFile.exists() && blackFile.canRead() -> blackFile
        boldFile.exists() && boldFile.canRead() -> boldFile
        else -> null
    }
    if (target != null) {
        runCatching {
            FontFamily(Font(target, FontWeight.Black))
        }.getOrElse { SamsungLogoFontFamily }
    } else {
        SamsungLogoFontFamily
    }
}

/**
 * Samsung One UI-matched typography scale for Samsung Music 16.2.46.0 (tighter tracking, no Material 0.5sp spread).
 */
val Typography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.sp,
    ),
)
