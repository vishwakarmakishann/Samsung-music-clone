package com.example.smusic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.smusic.ui.theme.LocalSamsungPalette
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Measured Samsung One UI popup easing curve from Samsung Music 16.2.46.0 (280ms open bloom
 * from top-right anchor corner with fast initial lift and ultra-smooth deceleration).
 */
private val OneUiPopupEnterEasing = CubicBezierEasing(0.22f, 0.25f, 0.0f, 1.0f)
private val OneUiPopupExitEasing = CubicBezierEasing(0.32f, 0.0f, 0.67f, 0.0f)

@Composable
fun OneUiDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    minWidth: Dp = 168.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalSamsungPalette.current
    var keepMounted by remember { mutableStateOf(expanded) }
    val scaleAnim = remember { Animatable(0.62f) }
    val alphaAnim = remember { Animatable(0f) }

    LaunchedEffect(expanded) {
        if (expanded) {
            scaleAnim.snapTo(0.62f)
            alphaAnim.snapTo(0f)
            keepMounted = true
            // Wait for Popup's new WindowManager/EGL surface to complete its first frame
            // so all ~16 frames of the 280ms bloom render smoothly instead of skipping 150ms.
            withFrameNanos { }
            withFrameNanos { }
            coroutineScope {
                launch {
                    scaleAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 280, easing = OneUiPopupEnterEasing),
                    )
                }
                launch {
                    alphaAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 190, easing = OneUiPopupEnterEasing),
                    )
                }
            }
        } else if (keepMounted) {
            coroutineScope {
                launch {
                    scaleAnim.animateTo(
                        targetValue = 0.72f,
                        animationSpec = tween(durationMillis = 165, easing = OneUiPopupExitEasing),
                    )
                }
                launch {
                    alphaAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 145, easing = OneUiPopupExitEasing),
                    )
                }
            }
            keepMounted = false
        }
    }

    if (!keepMounted) return

    val positionProvider = remember {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val margin = 20
                val x = (anchorBounds.right - popupContentSize.width + 6)
                    .coerceIn(margin, (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin))
                val spaceBelow = windowSize.height - anchorBounds.top
                val y = if (spaceBelow >= popupContentSize.height + margin) {
                    anchorBounds.top.coerceAtLeast(margin)
                } else {
                    (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin)
                }
                return IntOffset(x, y)
            }
        }
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(
            focusable = true,
            clippingEnabled = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .padding(18.dp) // Room for soft multi-layer One UI ambient shadow
                .graphicsLayer {
                    val s = scaleAnim.value
                    scaleX = s
                    scaleY = s
                    alpha = alphaAnim.value
                    transformOrigin = TransformOrigin(1f, 0f)
                },
        ) {
            Box(
                modifier = Modifier.drawBehind {
                    // Multi-layer soft rounded shadow inside graphicsLayer so it scales/fades in lockstep
                    val baseAlpha = if (palette.isDark) 0.14f else 0.032f
                    val layers = listOf(14f to 1f, 10f to 1.25f, 6f to 1.5f, 3f to 1.7f)
                    for ((spreadDp, mult) in layers) {
                        val sp = spreadDp.dp.toPx()
                        val dy = sp * 0.35f
                        val r = 26.dp.toPx() + sp * 0.65f
                        drawRoundRect(
                            color = Color.Black.copy(alpha = baseAlpha * mult),
                            topLeft = Offset(-sp * 0.7f, -sp * 0.35f + dy),
                            size = Size(size.width + sp * 1.4f, size.height + sp * 1.0f),
                            cornerRadius = CornerRadius(r, r),
                        )
                    }
                },
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = palette.popupBackground,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .widthIn(min = minWidth)
                        .width(IntrinsicSize.Max),
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        content = content,
                    )
                }
            }
        }
    }
}

@Composable
fun OneUiDropdownMenuItem(
    text: String,
    textColor: Color? = null,
    onClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            fontSize = 15.5.sp,
            color = textColor ?: palette.textPrimary,
            maxLines = 1,
        )
    }
}
