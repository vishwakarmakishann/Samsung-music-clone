package com.example.smusic.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smusic.ui.RepeatMode
import com.example.smusic.util.formatDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

/**
 * Slim Samsung Music-style horizontal slider with circular dot thumb and clean thin track.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SamsungSlimSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    enabled: Boolean = true,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.30f),
    thumbColor: Color = Color.White,
    thumbSize: Dp = 15.dp,
    trackHeight: Dp = 2.5.dp,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        enabled = enabled,
        thumb = {
            Box(
                modifier = Modifier
                    .size(thumbSize)
                    .background(
                        color = if (enabled) thumbColor else thumbColor.copy(alpha = 0.45f),
                        shape = CircleShape,
                    ),
            )
        },
        track = { sliderState ->
            val fraction = sliderState.coercedValueAsFraction.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(RoundedCornerShape(50))
                    .background(if (enabled) inactiveColor else inactiveColor.copy(alpha = 0.5f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .background(if (enabled) activeColor else activeColor.copy(alpha = 0.45f)),
                )
            }
        },
        modifier = modifier,
    )
}

/**
 * Leaf seekbar composable collecting [positionFlow] so position ticks never recompose outer screens.
 */
@Composable
fun SeekProgressSection(
    trackKey: Long?,
    hasActiveTrack: Boolean,
    positionFlow: StateFlow<Long>,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val positionMs by positionFlow.collectAsState()
    var isDragging by remember { mutableStateOf(false) }
    var dragPositionMs by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(trackKey) {
        isDragging = false
    }

    val safeDuration = durationMs.coerceAtLeast(0L)
    val displayPositionMs = if (isDragging) {
        dragPositionMs.toLong()
    } else {
        positionMs.coerceIn(0L, safeDuration.coerceAtLeast(positionMs))
    }

    Column(modifier = modifier.fillMaxWidth()) {
        SamsungSlimSlider(
            value = displayPositionMs.toFloat().coerceIn(0f, safeDuration.coerceAtLeast(1L).toFloat()),
            onValueChange = { newValue ->
                isDragging = true
                dragPositionMs = newValue
            },
            onValueChangeFinished = {
                onSeekTo(dragPositionMs.toLong())
                isDragging = false
            },
            valueRange = 0f..safeDuration.coerceAtLeast(1L).toFloat(),
            enabled = hasActiveTrack && safeDuration > 0L,
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatDuration(displayPositionMs),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.94f),
            )
            Text(
                text = formatDuration(safeDuration),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.94f),
            )
        }
    }
}

/**
 * Shared seekbar and transport row (Shuffle, Prev, Play/Pause, Next, Repeat) for Now Playing and Queue.
 */
@Composable
fun PlaybackTransportSection(
    trackKey: Long?,
    isPlaying: Boolean,
    hasActiveTrack: Boolean,
    canSkipNext: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    positionFlow: StateFlow<Long>,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var statusToast by remember { mutableStateOf<String?>(null) }
    var toastSeq by remember { mutableIntStateOf(0) }

    LaunchedEffect(toastSeq) {
        if (toastSeq > 0) {
            delay(1300L)
            statusToast = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SeekProgressSection(
                trackKey = trackKey,
                hasActiveTrack = hasActiveTrack,
                positionFlow = positionFlow,
                durationMs = durationMs,
                onSeekTo = onSeekTo,
                modifier = Modifier.padding(horizontal = 25.dp),
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Equal 48dp touch targets + 25dp outer padding aligns Shuffle/Play/Repeat to the
            // exact pixel vertical columns of Queue/Heart/+ in Samsung Music 16.2.46.0.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 25.dp)
                    .height(60.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        statusToast = if (!isShuffleEnabled) "Shuffle on" else "Shuffle off"
                        toastSeq++
                        onToggleShuffle()
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (isShuffleEnabled) {
                            SamsungIcons.ShuffleOn
                        } else {
                            SamsungIcons.ShuffleOff
                        },
                        contentDescription = if (isShuffleEnabled) "Shuffle on" else "Shuffle off",
                        tint = Color.White.copy(alpha = if (isShuffleEnabled) 1f else 0.92f),
                        modifier = Modifier.size(25.dp),
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    enabled = hasActiveTrack,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = SamsungIcons.Previous,
                        contentDescription = "Previous",
                        tint = Color.White.copy(alpha = if (hasActiveTrack) 1f else 0.4f),
                        modifier = Modifier.size(28.dp),
                    )
                }

                IconButton(
                    onClick = onTogglePlayPause,
                    enabled = hasActiveTrack,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (isPlaying) SamsungIcons.Pause else SamsungIcons.Play,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White.copy(alpha = if (hasActiveTrack) 1f else 0.45f),
                        modifier = Modifier.size(38.dp),
                    )
                }

                IconButton(
                    onClick = onSkipNext,
                    enabled = canSkipNext,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = SamsungIcons.Next,
                        contentDescription = "Next",
                        tint = Color.White.copy(alpha = if (canSkipNext) 1f else 0.4f),
                        modifier = Modifier.size(28.dp),
                    )
                }

                IconButton(
                    onClick = {
                        statusToast = when (repeatMode) {
                            RepeatMode.OFF -> "Repeat all"
                            RepeatMode.ALL -> "Repeat one"
                            RepeatMode.ONE -> "Repeat off"
                        }
                        toastSeq++
                        onCycleRepeat()
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    val (icon, desc) = when (repeatMode) {
                        RepeatMode.OFF -> SamsungIcons.RepeatOff to "Repeat off"
                        RepeatMode.ALL -> SamsungIcons.RepeatAll to "Repeat all"
                        RepeatMode.ONE -> SamsungIcons.RepeatOne to "Repeat one"
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = desc,
                        tint = Color.White.copy(alpha = if (repeatMode == RepeatMode.OFF) 0.92f else 1f),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }

        // Samsung Music-style brief pill toast above the Play button on Shuffle/Repeat toggle
        AnimatedVisibility(
            visible = statusToast != null,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 72.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xE84E4E53),
                shadowElevation = 4.dp,
            ) {
                Text(
                    text = statusToast.orEmpty(),
                    color = Color.White,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                )
            }
        }
    }
}
