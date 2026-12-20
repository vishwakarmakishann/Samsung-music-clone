package com.example.smusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.smusic.data.CachedArtwork
import com.example.smusic.ui.theme.AdaptiveArtworkColors

/**
 * Samsung Music-style floating pill mini-player with adaptive album color.
 */
@Composable
fun FloatingMiniPlayer(
    title: String,
    artist: String,
    artwork: CachedArtwork?,
    adaptiveColors: AdaptiveArtworkColors,
    hasActiveTrack: Boolean,
    isPlaying: Boolean,
    canSkipNext: Boolean,
    artworkVisibleProvider: () -> Boolean = { true },
    onOpenNowPlaying: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillColor by animateColorAsState(
        targetValue = adaptiveColors.miniPlayerBg,
        animationSpec = tween(durationMillis = 360),
        label = "mini_player_pill_color",
    )

    Surface(
        color = pillColor,
        shape = RoundedCornerShape(30.dp),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenNowPlaying)
                .padding(start = 11.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackArtwork(
                artwork = artwork,
                shape = CircleShape,
                showBorder = false,
                iconSize = 18.dp,
                placeholderBg = Color.White.copy(alpha = 0.22f),
                placeholderIconTint = Color.White,
                modifier = Modifier
                    .size(38.dp)
                    .graphicsLayer { alpha = if (artworkVisibleProvider()) 1f else 0f },
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Normal,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = onSkipPrevious,
                enabled = hasActiveTrack,
                modifier = Modifier.size(42.dp),
            ) {
                Icon(
                    imageVector = SamsungIcons.Previous,
                    contentDescription = "Previous",
                    tint = Color.White.copy(alpha = if (hasActiveTrack) 1f else 0.45f),
                    modifier = Modifier.size(22.dp),
                )
            }

            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.size(42.dp),
            ) {
                Icon(
                    imageVector = if (isPlaying) SamsungIcons.Pause else SamsungIcons.Play,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }

            IconButton(
                onClick = onSkipNext,
                enabled = canSkipNext,
                modifier = Modifier.size(42.dp),
            ) {
                Icon(
                    imageVector = SamsungIcons.Next,
                    contentDescription = "Next",
                    tint = Color.White.copy(alpha = if (canSkipNext) 1f else 0.45f),
                    modifier = Modifier.size(22.dp),
                )
            }

            IconButton(
                onClick = onOpenQueue,
                modifier = Modifier.size(42.dp),
            ) {
                Icon(
                    imageVector = SamsungIcons.Queue,
                    contentDescription = "Queue",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
