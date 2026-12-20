package com.example.smusic.ui.theme

import androidx.compose.runtime.Immutable
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Adaptive surface colors extracted from album artwork to tint the mini-player and Now Playing backdrop.
 */
@Immutable
data class AdaptiveArtworkColors(
    val miniPlayerBg: Color,
    val gradientLeft: Color,
    val gradientRight: Color,
) {
    companion object {
        val DefaultLight = AdaptiveArtworkColors(
            miniPlayerBg = Color(0xFF545A63),
            gradientLeft = Color(0xFFD5DAE2),
            gradientRight = Color(0xFFC5CCD6),
        )

        val DefaultDark = AdaptiveArtworkColors(
            miniPlayerBg = Color(0xFF282A2F),
            gradientLeft = Color(0xFF222730),
            gradientRight = Color(0xFF1A2029),
        )
    }
}

/**
 * Extracts and caches adaptive colors off the main thread.
 */
object AlbumColorExtractor {
    private val cache = LruCache<String, AdaptiveArtworkColors>(64)

    suspend fun extractAsync(
        cacheKey: String?,
        bitmap: Bitmap?,
        isDarkTheme: Boolean,
    ): AdaptiveArtworkColors {
        val fallback = if (isDarkTheme) AdaptiveArtworkColors.DefaultDark else AdaptiveArtworkColors.DefaultLight
        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) return fallback

        val fullKey = cacheKey?.let { "${it}_$isDarkTheme" }
        if (fullKey != null) {
            cache.get(fullKey)?.let { return it }
        }

        val extracted = withContext(Dispatchers.Default) {
            extract(bitmap, isDarkTheme)
        }
        if (fullKey != null) {
            cache.put(fullKey, extracted)
        }
        return extracted
    }

    fun extract(bitmap: Bitmap?, isDarkTheme: Boolean): AdaptiveArtworkColors {
        val fallback = if (isDarkTheme) AdaptiveArtworkColors.DefaultDark else AdaptiveArtworkColors.DefaultLight
        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) return fallback

        val scaled = Bitmap.createScaledBitmap(bitmap, SAMPLE_SIZE, SAMPLE_SIZE, true)
        val pixels = IntArray(SAMPLE_SIZE * SAMPLE_SIZE)
        scaled.getPixels(pixels, 0, SAMPLE_SIZE, 0, 0, SAMPLE_SIZE, SAMPLE_SIZE)
        if (scaled != bitmap) {
            scaled.recycle()
        }

        val argbResult = extractFromPixels(pixels, isDarkTheme) ?: return fallback
        return AdaptiveArtworkColors(
            miniPlayerBg = Color(argbResult.miniPlayerBgArgb),
            gradientLeft = Color(argbResult.gradientLeftArgb),
            gradientRight = Color(argbResult.gradientRightArgb),
        )
    }

    internal data class ArgbPalette(
        val miniPlayerBgArgb: Int,
        val gradientLeftArgb: Int,
        val gradientRightArgb: Int,
    )

    internal fun extractFromPixels(pixels: IntArray, isDarkTheme: Boolean): ArgbPalette? {
        if (pixels.isEmpty()) return null

        val bucketCounts = IntArray(HUE_BUCKETS)
        val bucketRedSum = LongArray(HUE_BUCKETS)
        val bucketGreenSum = LongArray(HUE_BUCKETS)
        val bucketBlueSum = LongArray(HUE_BUCKETS)
        var neutralRedSum = 0L
        var neutralGreenSum = 0L
        var neutralBlueSum = 0L
        var neutralCount = 0

        for (argb in pixels) {
            val alpha = (argb ushr 24) and 0xFF
            if (alpha < 128) continue

            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF

            val hsv = rgbToHsv(r, g, b)
            val saturation = hsv[1]
            val value = hsv[2]

            if (saturation < 0.14f || value < 0.10f || value > 0.96f) {
                neutralRedSum += r
                neutralGreenSum += g
                neutralBlueSum += b
                neutralCount++
                continue
            }

            val bucket = ((hsv[0] / 360f) * HUE_BUCKETS).toInt().coerceIn(0, HUE_BUCKETS - 1)
            bucketCounts[bucket]++
            bucketRedSum[bucket] += r
            bucketGreenSum[bucket] += g
            bucketBlueSum[bucket] += b
        }

        var primaryBucket = -1
        var primaryCount = 0
        for (i in 0 until HUE_BUCKETS) {
            if (bucketCounts[i] > primaryCount) {
                primaryCount = bucketCounts[i]
                primaryBucket = i
            }
        }

        val primaryArgb = if (primaryBucket >= 0 && primaryCount > 0) {
            packRgb(
                (bucketRedSum[primaryBucket] / primaryCount).toInt(),
                (bucketGreenSum[primaryBucket] / primaryCount).toInt(),
                (bucketBlueSum[primaryBucket] / primaryCount).toInt(),
            )
        } else if (neutralCount > 0) {
            packRgb(
                (neutralRedSum / neutralCount).toInt(),
                (neutralGreenSum / neutralCount).toInt(),
                (neutralBlueSum / neutralCount).toInt(),
            )
        } else {
            return null
        }

        var secondaryBucket = -1
        var secondaryCount = 0
        if (primaryBucket >= 0) {
            for (i in 0 until HUE_BUCKETS) {
                val dist = min(abs(i - primaryBucket), HUE_BUCKETS - abs(i - primaryBucket))
                if (dist >= 2 && bucketCounts[i] > secondaryCount) {
                    secondaryCount = bucketCounts[i]
                    secondaryBucket = i
                }
            }
        }

        val secondaryArgb = if (secondaryBucket >= 0 && secondaryCount > 0) {
            packRgb(
                (bucketRedSum[secondaryBucket] / secondaryCount).toInt(),
                (bucketGreenSum[secondaryBucket] / secondaryCount).toInt(),
                (bucketBlueSum[secondaryBucket] / secondaryCount).toInt(),
            )
        } else {
            primaryArgb
        }

        val miniPlayerBg = clampMiniPlayerBackground(primaryArgb, isDarkTheme)
        val gradLeft = shapeGradientTone(primaryArgb, isDarkTheme)
        val gradRight = shapeGradientTone(secondaryArgb, isDarkTheme)

        return ArgbPalette(
            miniPlayerBgArgb = miniPlayerBg,
            gradientLeftArgb = gradLeft,
            gradientRightArgb = gradRight,
        )
    }

    internal fun clampMiniPlayerBackground(argb: Int, isDarkTheme: Boolean): Int {
        val hsv = rgbToHsv(
            (argb ushr 16) and 0xFF,
            (argb ushr 8) and 0xFF,
            argb and 0xFF,
        )
        if (isDarkTheme) {
            // Matches Samsung Music dark mode muted pill (#38371B range).
            hsv[1] = hsv[1].coerceIn(0.22f, 0.56f)
            hsv[2] = hsv[2].coerceIn(0.18f, 0.28f)
        } else {
            hsv[1] = hsv[1].coerceIn(0.18f, 0.65f)
            hsv[2] = hsv[2].coerceIn(0.32f, 0.54f)
        }
        return hsvToArgb(hsv)
    }

    internal fun shapeGradientTone(argb: Int, isDarkTheme: Boolean): Int {
        val hsv = rgbToHsv(
            (argb ushr 16) and 0xFF,
            (argb ushr 8) and 0xFF,
            argb and 0xFF,
        )
        if (isDarkTheme) {
            hsv[1] = hsv[1].coerceIn(0.20f, 0.52f)
            hsv[2] = hsv[2].coerceIn(0.18f, 0.34f)
        } else {
            hsv[1] = hsv[1].coerceIn(0.20f, 0.52f)
            hsv[2] = hsv[2].coerceIn(0.46f, 0.62f)
        }
        return hsvToArgb(hsv)
    }

    private fun packRgb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    private fun rgbToHsv(r: Int, g: Int, b: Int): FloatArray {
        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f
        val maxC = max(rf, max(gf, bf))
        val minC = min(rf, min(gf, bf))
        val delta = maxC - minC

        val hue = when {
            delta == 0f -> 0f
            maxC == rf -> 60f * (((gf - bf) / delta) % 6f)
            maxC == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val sat = if (maxC == 0f) 0f else delta / maxC
        return floatArrayOf(hue, sat, maxC)
    }

    private fun hsvToArgb(hsv: FloatArray): Int {
        val h = ((hsv[0] % 360f) + 360f) % 360f
        val s = hsv[1].coerceIn(0f, 1f)
        val v = hsv[2].coerceIn(0f, 1f)
        val c = v * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = v - c

        val (rf, gf, bf) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return packRgb(
            ((rf + m) * 255f).toInt().coerceIn(0, 255),
            ((gf + m) * 255f).toInt().coerceIn(0, 255),
            ((bf + m) * 255f).toInt().coerceIn(0, 255),
        )
    }

    private const val SAMPLE_SIZE = 24
    private const val HUE_BUCKETS = 12
}
