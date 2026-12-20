package com.example.smusic.ui

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smusic.data.model.Track
import com.example.smusic.ui.theme.LocalSamsungPalette
import com.example.smusic.util.SetAsResult
import com.example.smusic.util.SetAsTarget
import com.example.smusic.util.applySetAsRingtone
import com.example.smusic.util.formatDuration

private enum class SetAsPlaybackMode(val label: String) {
    FROM_BEGINNING("From the beginning"),
    HIGHLIGHTS_ONLY("Play selected highlights only"),
    SELECTED_PART("Play selected part"),
}

/**
 * Full-screen Samsung Music 16.2.46.0 "Set as" page (SetAsActivity layout):
 * - Card 1: playback range selector with real live MediaPlayer preview
 * - Card 2: ringtone target (Phone ringtone / Alarm tone / Notification sound)
 * - Bottom split Cancel | Done bar (Done dimmed until target selected)
 */
@Composable
fun SetAsScreen(
    track: Track,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)
    val palette = LocalSamsungPalette.current
    val context = LocalContext.current

    var playbackMode by remember { mutableStateOf<SetAsPlaybackMode?>(null) }
    var selectedTarget by remember { mutableStateOf<SetAsTarget?>(null) }
    val safeDuration = track.durationMs.coerceAtLeast(1_000L)
    var partStartMs by remember(track.id) { mutableLongStateOf((safeDuration * 0.25f).toLong()) }

    val previewPlayer = remember(track.id) {
        MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            runCatching {
                setDataSource(context, track.contentUri)
                prepare()
            }
        }
    }

    DisposableEffect(previewPlayer) {
        onDispose {
            runCatching {
                if (previewPlayer.isPlaying) previewPlayer.stop()
                previewPlayer.release()
            }
        }
    }

    // Play live preview when user picks a mode or scrubs the start position
    LaunchedEffect(playbackMode, partStartMs) {
        val mode = playbackMode ?: return@LaunchedEffect
        val seekMs = when (mode) {
            SetAsPlaybackMode.FROM_BEGINNING -> 0
            SetAsPlaybackMode.HIGHLIGHTS_ONLY -> (safeDuration * 0.35f).toInt()
            SetAsPlaybackMode.SELECTED_PART -> partStartMs.coerceIn(0L, safeDuration - 500L).toInt()
        }
        runCatching {
            previewPlayer.seekTo(seekMs)
            previewPlayer.start()
        }
    }

    val doneEnabled = selectedTarget != null

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.outerBackground)
            .navigationBarsPadding(),
    ) {
        // Top title matching SM SetAsActivity (no back arrow)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(72.dp)
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Set as",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 10.dp),
        ) {
            // Card 1: Preview / range options
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = palette.cardBackground,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SetAsPlaybackMode.entries.forEachIndexed { idx, mode ->
                        val isSelected = playbackMode == mode
                        SetAsRadioRow(
                            label = mode.label,
                            selected = isSelected,
                            onClick = { playbackMode = mode },
                        )
                        if (mode == SetAsPlaybackMode.SELECTED_PART) {
                            AnimatedVisibility(visible = isSelected) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 62.dp, end = 24.dp, bottom = 14.dp),
                                ) {
                                    Text(
                                        text = "Start at ${formatDuration(partStartMs)}",
                                        fontSize = 13.sp,
                                        color = palette.accentBlue,
                                    )
                                    Slider(
                                        value = partStartMs.toFloat(),
                                        onValueChange = { partStartMs = it.toLong() },
                                        valueRange = 0f..safeDuration.toFloat(),
                                        colors = SliderDefaults.colors(
                                            thumbColor = palette.accentBlue,
                                            activeTrackColor = palette.accentBlue,
                                            inactiveTrackColor = palette.divider,
                                        ),
                                    )
                                }
                            }
                        }
                        if (idx != SetAsPlaybackMode.entries.lastIndex) {
                            HorizontalDivider(
                                color = palette.divider,
                                thickness = 0.6.dp,
                                modifier = Modifier.padding(start = 62.dp, end = 24.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Set as",
                fontSize = 13.sp,
                color = palette.textSecondary,
                modifier = Modifier.padding(start = 24.dp, bottom = 8.dp),
            )

            // Card 2: Ringtone target options
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = palette.cardBackground,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SetAsTarget.entries.forEachIndexed { idx, target ->
                        SetAsRadioRow(
                            label = target.label,
                            selected = selectedTarget == target,
                            onClick = { selectedTarget = target },
                        )
                        if (idx != SetAsTarget.entries.lastIndex) {
                            HorizontalDivider(
                                color = palette.divider,
                                thickness = 0.6.dp,
                                modifier = Modifier.padding(start = 62.dp, end = 24.dp),
                            )
                        }
                    }
                }
            }
        }

        // Bottom Cancel | Done bar matching SM SetAsActivity
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Cancel",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(enabled = doneEnabled) {
                        val target = selectedTarget ?: return@clickable
                        when (val result = applySetAsRingtone(context, track, target)) {
                            SetAsResult.Applied -> {
                                Toast.makeText(
                                    context,
                                    "Set as ${target.label.lowercase()}",
                                    Toast.LENGTH_SHORT,
                                ).show()
                                onDismiss()
                            }
                            SetAsResult.NeedsWriteSettingsPermission -> {
                                Toast.makeText(
                                    context,
                                    "Allow 'Modify system settings' then tap Done again",
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                            is SetAsResult.Failed -> {
                                Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Done",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (doneEnabled) palette.textPrimary else palette.textPrimary.copy(alpha = 0.38f),
                )
            }
        }
    }
}

@Composable
private fun SetAsRadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val ringColor = if (selected) palette.accentBlue else palette.textSecondary.copy(alpha = 0.6f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .border(width = if (selected) 2.dp else 1.5.dp, color = ringColor, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .background(palette.accentBlue, CircleShape),
                )
            }
        }
        Spacer(modifier = Modifier.width(20.dp))
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            color = palette.textPrimary,
        )
    }
}
