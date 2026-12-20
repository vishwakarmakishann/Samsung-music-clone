package com.example.smusic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

private data class HeartParticle(
    val startDelay: Float, // fraction of total burst duration [0..0.45]
    val lifeFraction: Float,
    val driftXDp: Float,
    val swayXDp: Float,
    val riseDp: Float,
    val sizeDp: Float,
    val peakAlpha: Float,
)

private val BurstParticles = listOf(
    HeartParticle(startDelay = 0.00f, lifeFraction = 0.56f, driftXDp = 6f, swayXDp = 5f, riseDp = 112f, sizeDp = 10.5f, peakAlpha = 0.62f),
    HeartParticle(startDelay = 0.05f, lifeFraction = 0.58f, driftXDp = -8f, swayXDp = -4f, riseDp = 102f, sizeDp = 9.5f, peakAlpha = 0.56f),
    HeartParticle(startDelay = 0.10f, lifeFraction = 0.60f, driftXDp = 15f, swayXDp = 6f, riseDp = 118f, sizeDp = 13.0f, peakAlpha = 0.55f),
    HeartParticle(startDelay = 0.15f, lifeFraction = 0.55f, driftXDp = -17f, swayXDp = -5f, riseDp = 106f, sizeDp = 11.5f, peakAlpha = 0.58f),
    HeartParticle(startDelay = 0.20f, lifeFraction = 0.52f, driftXDp = 3f, swayXDp = 3f, riseDp = 88f, sizeDp = 8.5f, peakAlpha = 0.52f),
    HeartParticle(startDelay = 0.25f, lifeFraction = 0.62f, driftXDp = 24f, swayXDp = 5f, riseDp = 122f, sizeDp = 14.0f, peakAlpha = 0.58f),
    HeartParticle(startDelay = 0.30f, lifeFraction = 0.58f, driftXDp = -11f, swayXDp = 4f, riseDp = 110f, sizeDp = 12.0f, peakAlpha = 0.50f),
    HeartParticle(startDelay = 0.36f, lifeFraction = 0.56f, driftXDp = 11f, swayXDp = -4f, riseDp = 98f, sizeDp = 10.5f, peakAlpha = 0.50f),
)

/**
 * Samsung Music 16.2.46.0 Now Playing heart button:
 * - Solid white filled heart when favorited (white outline when not)
 * - Like (tap OFF -> ON): quick dip -> filled bounce (1.22 -> 0.86 -> 1.0) + fountain of 8 rising translucent white hearts
 * - Unlike (tap ON -> OFF): crisp subtle shrink-bounce (1.0 -> 0.80 -> 1.0) with no particles
 * - Zero burst on external track changes (triggers strictly on user tap)
 */
@Composable
fun FavoriteHeartButton(
    isFavorite: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
) {
    val burstProgress = remember { Animatable(1f) }
    val heartScale = remember { Animatable(1f) }
    var burstSeq by remember { mutableIntStateOf(0) }
    var unlikeSeq by remember { mutableIntStateOf(0) }
    var isBursting by remember { mutableStateOf(false) }
    var burstShowsFilled by remember { mutableStateOf(false) }

    LaunchedEffect(burstSeq) {
        if (burstSeq > 0) {
            isBursting = true
            burstShowsFilled = false
            heartScale.snapTo(1f)
            burstProgress.snapTo(0f)
            heartScale.animateTo(0.25f, tween(durationMillis = 55, easing = FastOutSlowInEasing))
            burstShowsFilled = true
            heartScale.animateTo(1.22f, tween(durationMillis = 125, easing = FastOutSlowInEasing))
            heartScale.animateTo(0.86f, tween(durationMillis = 140, easing = FastOutSlowInEasing))
            heartScale.animateTo(1.0f, tween(durationMillis = 150, easing = FastOutSlowInEasing))
            isBursting = false
        }
    }

    LaunchedEffect(burstSeq) {
        if (burstSeq > 0) {
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 920, easing = LinearEasing),
            )
        }
    }

    LaunchedEffect(unlikeSeq) {
        if (unlikeSeq > 0) {
            isBursting = false
            burstProgress.snapTo(1f)
            heartScale.snapTo(1f)
            heartScale.animateTo(0.80f, tween(durationMillis = 100, easing = FastOutSlowInEasing))
            heartScale.animateTo(1.0f, tween(durationMillis = 140, easing = FastOutSlowInEasing))
        }
    }

    val showFilledVisual = if (isBursting) burstShowsFilled else isFavorite

    // Reusable unit heart path centered at (0, 0), ~2x2 units
    val unitHeartPath = remember {
        Path().apply {
            moveTo(0f, 0.85f)
            cubicTo(-0.2f, 0.65f, -1.0f, 0.12f, -1.0f, -0.35f)
            cubicTo(-1.0f, -0.78f, -0.62f, -1.0f, -0.28f, -1.0f)
            cubicTo(-0.10f, -1.0f, -0.02f, -0.90f, 0f, -0.74f)
            cubicTo(0.02f, -0.90f, 0.10f, -1.0f, 0.28f, -1.0f)
            cubicTo(0.62f, -1.0f, 1.0f, -0.78f, 1.0f, -0.35f)
            cubicTo(1.0f, 0.12f, 0.2f, 0.65f, 0f, 0.85f)
            close()
        }
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        // Unclipped overlay drawing floating white hearts rising above the button
        Canvas(modifier = Modifier.size(48.dp)) {
            val globalP = burstProgress.value
            if (globalP in 0.001f..0.999f) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                for (particle in BurstParticles) {
                    val localT = (globalP - particle.startDelay) / particle.lifeFraction
                    if (localT <= 0f || localT >= 1f) continue

                    val riseEase = 1f - (1f - localT).pow(1.45f)
                    val y = cy - particle.riseDp.dp.toPx() * riseEase
                    val sway = sin(localT * PI * 1.4).toFloat() * particle.swayXDp.dp.toPx()
                    val x = cx + particle.driftXDp.dp.toPx() * localT + sway

                    val scaleFactor = when {
                        localT < 0.22f -> 0.35f + (localT / 0.22f) * 0.72f
                        else -> 1.07f - ((localT - 0.22f) / 0.78f) * 0.22f
                    }
                    val alpha = when {
                        localT < 0.14f -> (localT / 0.14f) * particle.peakAlpha
                        else -> ((1f - localT) / 0.86f).pow(1.25f) * particle.peakAlpha
                    }
                    val radiusPx = (particle.sizeDp.dp.toPx() / 2f) * scaleFactor

                    withTransform({
                        translate(left = x, top = y)
                        scale(scaleX = radiusPx, scaleY = radiusPx, pivot = androidx.compose.ui.geometry.Offset.Zero)
                    }) {
                        drawPath(
                            path = unitHeartPath,
                            color = tint.copy(alpha = alpha.coerceIn(0f, 1f)),
                        )
                    }
                }
            }
        }

        IconButton(
            onClick = {
                if (!isFavorite) {
                    burstSeq++
                } else {
                    unlikeSeq++
                }
                onClick()
            },
            enabled = enabled,
        ) {
            Icon(
                imageVector = if (showFilledVisual) {
                    SamsungIcons.HeartFilled
                } else {
                    SamsungIcons.HeartOutline
                },
                contentDescription = if (isFavorite) {
                    "Remove from Favorites"
                } else {
                    "Add to Favorites"
                },
                tint = tint,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        val s = heartScale.value
                        scaleX = s
                        scaleY = s
                    },
            )
        }
    }
}
