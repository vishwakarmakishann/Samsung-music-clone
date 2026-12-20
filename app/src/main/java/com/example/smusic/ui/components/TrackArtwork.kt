package com.example.smusic.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.smusic.data.AlbumArtLoader
import com.example.smusic.data.CachedArtwork
import com.example.smusic.data.model.Track
import com.example.smusic.ui.theme.LocalSamsungPalette
import kotlin.math.PI
import kotlin.math.sin

/**
 * Loads album artwork with zero-coroutine synchronous fast path on memory cache hits.
 */
@Composable
fun rememberTrackArtwork(
    track: Track?,
    sizePx: Int,
    albumArtLoader: AlbumArtLoader,
): CachedArtwork? {
    val coverVersion = albumArtLoader.coverVersion
    val cached = remember(track?.id, track?.albumId, sizePx, coverVersion) {
        albumArtLoader.getCached(track, sizePx)
    }
    if (cached != null || track == null) {
        return cached
    }
    var loaded by remember(track.id, track.albumId, sizePx, coverVersion) { mutableStateOf<CachedArtwork?>(null) }
    LaunchedEffect(track.id, track.albumId, sizePx, coverVersion) {
        loaded = albumArtLoader.getCached(track, sizePx) ?: albumArtLoader.loadAlbumArt(track, sizePx)
    }
    return loaded
}

/**
 * Loads a playlist's custom cover override if set, otherwise falls back to [representativeTrack].
 */
@Composable
fun rememberPlaylistArtwork(
    playlistKey: String,
    representativeTrack: Track?,
    sizePx: Int,
    albumArtLoader: AlbumArtLoader,
): CachedArtwork? {
    val coverVersion = albumArtLoader.coverVersion
    val customKey = remember(playlistKey) { AlbumArtLoader.playlistCustomCoverKey(playlistKey) }
    var customArt by remember(customKey, sizePx, coverVersion) { mutableStateOf<CachedArtwork?>(null) }
    LaunchedEffect(customKey, sizePx, coverVersion) {
        customArt = albumArtLoader.loadCustomCover(customKey, sizePx)
    }
    val fallback = rememberTrackArtwork(
        track = representativeTrack,
        sizePx = sizePx,
        albumArtLoader = albumArtLoader,
    )
    return customArt ?: fallback
}

private val DefaultArtworkShape = RoundedCornerShape(10.dp)

/**
 * Displays album art inside [shape] with an optional Samsung-style thin stroke and music-note fallback.
 * Uses a single draw-phase stroke outline instead of a separate border modifier layer.
 */
@Composable
fun TrackArtwork(
    artwork: CachedArtwork?,
    modifier: Modifier = Modifier,
    shape: Shape = DefaultArtworkShape,
    showBorder: Boolean = true,
    iconSize: Dp = 22.dp,
    placeholderBg: Color = MaterialTheme.colorScheme.surfaceVariant,
    placeholderIconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val palette = LocalSamsungPalette.current
    val strokeColor = palette.thumbnailStroke
    val baseModifier = modifier
        .clip(shape)
        .background(placeholderBg)
        .let {
            if (showBorder) {
                it.drawWithContent {
                    drawContent()
                    val strokePx = 0.6.dp.toPx()
                    val outline = shape.createOutline(size, layoutDirection, this)
                    drawOutline(
                        outline = outline,
                        color = strokeColor,
                        style = Stroke(width = strokePx),
                    )
                }
            } else {
                it
            }
        }

    if (artwork != null) {
        Image(
            bitmap = artwork.imageBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = baseModifier,
        )
    } else {
        Box(
            modifier = baseModifier,
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = SamsungIcons.MusicNote,
                contentDescription = null,
                tint = placeholderIconTint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * Samsung Music 16.2.46.0 live equalizer indicator:
 * - 3 columns × up to 5 rounded dots (2.3dp dots, 1.7dp gaps → 10.3dp × 18.3dp)
 * - Continuous float wave heights with smooth per-dot alpha fade
 * - Renders nothing when [isPlaying] is false (matches Samsung Music)
 */
@Composable
fun NowPlayingBarsIcon(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    if (!isPlaying) return

    val transition = rememberInfiniteTransition(label = "eq_dots_transition")
    val phaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "eq_dots_phase",
    )

    Canvas(
        modifier = modifier
            .width(10.3.dp)
            .height(18.3.dp),
    ) {
        val cols = 3
        val maxDots = 5
        val dotW = 2.3.dp.toPx()
        val colGap = (size.width - dotW * cols) / (cols - 1).coerceAtLeast(1)
        val rowGap = (size.height - dotW * maxDots) / (maxDots - 1).coerceAtLeast(1)
        val radius = CornerRadius(dotW * 0.25f, dotW * 0.25f)

        val phase = phaseState.value
        for (c in 0 until cols) {
            val freq = when (c) {
                0 -> 2.0f
                1 -> 1.0f
                else -> 2.0f
            }
            val offset = when (c) {
                0 -> 0.4f
                1 -> 2.1f
                else -> 4.3f
            }
            val wave = (sin(phase * freq + offset) + 1f) * 0.5f
            val level = 1.15f + wave * 3.7f // smooth continuous height in [1.15, 4.85]
            val left = c * (dotW + colGap)
            for (r in 0 until maxDots) {
                val dotAlpha = (level - r).coerceIn(0f, 1f)
                if (dotAlpha <= 0.02f) continue
                val top = size.height - dotW - r * (dotW + rowGap)
                drawRoundRect(
                    color = color.copy(alpha = dotAlpha),
                    topLeft = Offset(left, top),
                    size = Size(dotW, dotW),
                    cornerRadius = radius,
                )
            }
        }
    }
}
