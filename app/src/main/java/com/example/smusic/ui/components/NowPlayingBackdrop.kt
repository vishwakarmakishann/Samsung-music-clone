package com.example.smusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.smusic.ui.theme.AdaptiveArtworkColors
import com.example.smusic.ui.theme.LocalSamsungPalette

/**
 * Samsung Music Now Playing / Queue adaptive backdrop using `drawWithCache` so
 * gradient shaders are reused across frames instead of reallocated on every drag tick.
 */
@Composable
fun NowPlayingBackdrop(
    adaptiveColors: AdaptiveArtworkColors,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val topBase = palette.nowPlayingTop

    val leftColor by animateColorAsState(
        targetValue = adaptiveColors.gradientLeft,
        animationSpec = tween(durationMillis = 420),
        label = "np_grad_left",
    )
    val rightColor by animateColorAsState(
        targetValue = adaptiveColors.gradientRight,
        animationSpec = tween(durationMillis = 420),
        label = "np_grad_right",
    )

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val verticalBrush = Brush.verticalGradient(
                        0.0f to topBase,
                        0.38f to topBase,
                        0.74f to lerp(topBase, leftColor, 0.72f),
                        1.0f to leftColor,
                    )
                    val glowCenter = Offset(size.width * 0.88f, size.height * 0.86f)
                    val glowRadius = size.maxDimension * 0.65f
                    val radialBrush = Brush.radialGradient(
                        colors = listOf(
                            rightColor.copy(alpha = 0.85f),
                            Color.Transparent,
                        ),
                        center = glowCenter,
                        radius = glowRadius,
                    )
                    onDrawBehind {
                        drawRect(brush = verticalBrush)
                        drawCircle(
                            brush = radialBrush,
                            center = glowCenter,
                            radius = glowRadius,
                        )
                    }
                },
        )
        content()
    }
}
