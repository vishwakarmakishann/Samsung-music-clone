package com.example.smusic.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smusic.data.CachedArtwork
import com.example.smusic.data.LyricLine
import com.example.smusic.data.LyricsLoader
import com.example.smusic.data.TrackLyrics
import com.example.smusic.ui.theme.AdaptiveArtworkColors
import com.example.smusic.ui.theme.AppleMusicLyricsFontFamily
import com.example.smusic.ui.theme.SamsungLogoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

@Immutable
data class LyricsBackdropPalette(
    val topEdge: Color,
    val bottomEdge: Color,
    val glowLeft: Color,
    val glowRight: Color,
)

@Composable
fun rememberLyricsBackdropPalette(adaptiveColors: AdaptiveArtworkColors): LyricsBackdropPalette {
    val leftTarget = remember(adaptiveColors.gradientLeft) {
        richMoodColor(adaptiveColors.gradientLeft, darkMix = 0.34f)
    }
    val rightTarget = remember(adaptiveColors.gradientRight) {
        richMoodColor(adaptiveColors.gradientRight, darkMix = 0.28f)
    }
    val deepTarget = remember(adaptiveColors.gradientLeft, adaptiveColors.gradientRight) {
        lerp(
            lerp(adaptiveColors.gradientLeft, adaptiveColors.gradientRight, 0.5f),
            Color(0xFF0E0E14),
            0.66f,
        )
    }
    val leftColor by animateColorAsState(leftTarget, tween(650), label = "am_left")
    val rightColor by animateColorAsState(rightTarget, tween(650), label = "am_right")
    val deepColor by animateColorAsState(deepTarget, tween(650), label = "am_deep")

    val topEdge = lerp(leftColor, deepColor, 0.35f)
    val bottomEdge = deepColor
    return LyricsBackdropPalette(
        topEdge = topEdge,
        bottomEdge = bottomEdge,
        glowLeft = leftColor,
        glowRight = rightColor,
    )
}

/**
 * Ultra-fast Apple Music–inspired adaptive backdrop.
 * Draws ONE single cached vertical gradient pass (4× less GPU fill-rate than multi-orb overdraw)
 * with smooth color crossfade on song change, keeping Mali-G71 MP2 / Exynos 7904 at locked 60fps.
 */
@Composable
fun AppleMusicLyricsBackdrop(
    backdropPalette: LyricsBackdropPalette,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val top = lerp(backdropPalette.topEdge, Color.Black, 0.14f)
                val upperMid = lerp(backdropPalette.glowLeft, backdropPalette.bottomEdge, 0.42f)
                val lowerMid = lerp(backdropPalette.glowRight, backdropPalette.bottomEdge, 0.48f)
                val bottom = lerp(backdropPalette.bottomEdge, Color.Black, 0.28f)
                val brush = Brush.verticalGradient(
                    0.0f to top,
                    0.30f to upperMid,
                    0.68f to lowerMid,
                    1.0f to bottom,
                )
                onDrawBehind {
                    drawRect(brush = brush)
                }
            },
    )
}

private fun richMoodColor(raw: Color, darkMix: Float): Color {
    val safeTarget = if (raw.luminance() > 0.48f) {
        lerp(raw, Color(0xFF1A1B26), (darkMix + 0.18f).coerceAtMost(0.82f))
    } else if (raw.luminance() < 0.06f) {
        lerp(raw, Color(0xFF2B2D42), 0.35f)
    } else {
        lerp(raw, Color(0xFF10111A), darkMix)
    }
    return safeTarget.copy(alpha = 1f)
}

/**
 * Full-screen immersive Apple Music–style live synced lyrics overlay:
 * - Zero `Offscreen` compositing layers and zero continuous background shader animations (60fps Mali-G71)
 * - Subtle top grab handle + compact artwork/title/artist header with a single circular `•••` pill
 * - Tap the header row, swipe down on the top handle, or press Back to return to Now Playing
 * - Edge-to-edge heavy display lyrics (`Roboto-Black`) with soft edge fade overlays (no `DstIn` stall)
 * - Smooth `animateScrollBy` auto-scroll that yields only to real finger drags + centered `Sync` pill
 */
@Composable
fun AppleMusicLyricsView(
    trackId: Long?,
    artwork: CachedArtwork?,
    title: String,
    artist: String,
    backdropPalette: LyricsBackdropPalette,
    lyrics: TrackLyrics?,
    isLoading: Boolean,
    hasAllFilesAccess: Boolean,
    isPlaying: Boolean,
    positionFlow: StateFlow<Long>,
    onSeekTo: (Long) -> Unit,
    onUserScrollStarted: () -> Unit = {},
    onHeaderDragStart: () -> Unit = {},
    onHeaderDragDelta: (Float) -> Unit = {},
    onHeaderDragEnd: () -> Unit = {},
    onCollapseLyrics: () -> Unit,
    moreMenuContent: @Composable (expanded: Boolean, onDismiss: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var showMoreMenu by remember { mutableStateOf(false) }

    val lyricFontSize = remember(density) { with(density) { 28.5.dp.toSp() } }
    val lyricLineHeight = remember(density) { with(density) { 33.dp.toSp() } }
    // Keep line 0 snug beneath the header; on line 1+, leave room for ~1 faded previous line above
    // (exact Apple Music upper-zone framing instead of pushing the active lyric down to mid-screen).
    val songStartTopPaddingDp = 24.dp
    val midSongAnchorPx = remember(density) { with(density) { 48.dp.roundToPx() } }
    val startAnchorPx = 0

    // Zero-IPC 60fps interpolated playback clock while lyrics are open & playing
    // (PlayerViewModel polls MediaController every 200ms = 5fps, which causes word/dot stutter).
    val polledPositionState = positionFlow.collectAsState()
    val smoothPositionState = remember { mutableLongStateOf(polledPositionState.value) }
    var anchorPosMs by remember { mutableLongStateOf(polledPositionState.value) }
    var anchorNano by remember { mutableLongStateOf(System.nanoTime()) }

    LaunchedEffect(polledPositionState.value, trackId, isPlaying) {
        val reported = polledPositionState.value
        val nowNano = System.nanoTime()
        val predicted = if (isPlaying) {
            anchorPosMs + ((nowNano - anchorNano).coerceAtLeast(0L) / 1_000_000L)
        } else {
            reported
        }
        // Re-anchor smoothly if paused, seeked, switched track, or drifted > 90ms
        if (!isPlaying || abs(reported - predicted) > 90L) {
            anchorPosMs = reported
            anchorNano = nowNano
            smoothPositionState.longValue = reported
        }
    }

    LaunchedEffect(isPlaying, trackId) {
        if (!isPlaying) {
            smoothPositionState.longValue = polledPositionState.value
            return@LaunchedEffect
        }
        anchorPosMs = polledPositionState.value
        anchorNano = System.nanoTime()
        while (true) {
            withFrameNanos { frameTimeNanos ->
                val elapsedMs = ((frameTimeNanos - anchorNano).coerceAtLeast(0L)) / 1_000_000L
                smoothPositionState.longValue = anchorPosMs + elapsedMs
            }
        }
    }

    val activeIndex by remember(trackId, lyrics) {
        derivedStateOf {
            val data = lyrics
            if (data == null || !data.isSynced) {
                -1
            } else {
                LyricsLoader.findActiveLineIndex(data.lines, smoothPositionState.longValue)
            }
        }
    }
    val activeAnchorPx = if (activeIndex <= 0) startAnchorPx else midSongAnchorPx

    var isAutoScrollPaused by remember { mutableStateOf(false) }
    var isUserDragging by remember { mutableStateOf(false) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }

    // Distinguish real finger drags from programmatic scrolls
    LaunchedEffect(listState.interactionSource) {
        listState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> {
                    isUserDragging = true
                    isAutoScrollPaused = true
                    onUserScrollStarted()
                }
                is DragInteraction.Stop, is DragInteraction.Cancel -> {
                    isUserDragging = false
                }
            }
        }
    }

    // Resume auto-scroll smoothly after 3.2s idle once the user finishes dragging
    LaunchedEffect(isAutoScrollPaused, isUserDragging, listState.isScrollInProgress) {
        if (isAutoScrollPaused && !isUserDragging && !listState.isScrollInProgress && !isProgrammaticScroll) {
            delay(3_200L)
            isAutoScrollPaused = false
        }
    }

    // Scroll cleanly whenever the playing track or its loaded lyrics change
    LaunchedEffect(trackId, lyrics?.source) {
        isAutoScrollPaused = false
        val data = lyrics
        if (data != null && data.lines.isNotEmpty()) {
            val currentIdx = if (data.isSynced) {
                LyricsLoader.findActiveLineIndex(data.lines, polledPositionState.value).coerceAtLeast(0)
            } else {
                0
            }
            isProgrammaticScroll = true
            try {
                listState.scrollToItem(currentIdx.coerceIn(0, data.lines.lastIndex))
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    // Silky Apple Music–style eased scroll toward the upper-zone active line anchor
    LaunchedEffect(activeIndex, isAutoScrollPaused, lyrics?.isSynced) {
        val data = lyrics ?: return@LaunchedEffect
        if (!data.isSynced || isAutoScrollPaused || data.lines.isEmpty()) return@LaunchedEffect
        val target = activeIndex.coerceIn(0, data.lines.lastIndex)
        val anchorPx = if (target <= 0) startAnchorPx else midSongAnchorPx
        val visibleItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
        isProgrammaticScroll = true
        try {
            if (visibleItem != null) {
                val delta = (visibleItem.offset - anchorPx).toFloat()
                if (abs(delta) > 2f) {
                    listState.animateScrollBy(
                        value = delta,
                        animationSpec = tween(
                            durationMillis = 480,
                            easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f),
                        ),
                    )
                }
            } else {
                listState.scrollToItem(index = target, scrollOffset = 0)
            }
        } finally {
            isProgrammaticScroll = false
        }
    }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val headerClick = remember(onCollapseLyrics) { onCollapseLyrics }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        // Subtle Apple Music–style top drag handle + compact header (pull down to dismiss; bottom buttons reappear during drag)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { onHeaderDragStart() },
                        onVerticalDrag = { _, dragAmount -> onHeaderDragDelta(dragAmount) },
                        onDragEnd = { onHeaderDragEnd() },
                        onDragCancel = { onHeaderDragEnd() },
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(4.5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.36f)),
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = headerClick,
                    )
                    .padding(horizontal = 24.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackArtwork(
                    artwork = artwork,
                    shape = RoundedCornerShape(10.dp),
                    showBorder = true,
                    iconSize = 24.dp,
                    modifier = Modifier
                        .size(56.dp)
                        .shadow(10.dp, RoundedCornerShape(10.dp), clip = false),
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontFamily = SamsungLogoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.5.sp,
                        lineHeight = 21.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (artist.isNotBlank()) {
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = artist,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))

                // Single circular frosted More (`•••`) pill reusing Now Playing's OneUiDropdownMenu
                Box {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable { showMoreMenu = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = SamsungIcons.MoreVert,
                            contentDescription = "More options",
                            tint = Color.White,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer { rotationZ = 90f },
                        )
                    }
                    moreMenuContent(showMoreMenu) { showMoreMenu = false }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        InstrumentalDots(
                            isActive = false,
                            dotSize = 11.dp,
                        )
                    }
                }

                lyrics != null && lyrics.lines.isNotEmpty() -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            top = songStartTopPaddingDp,
                            bottom = 260.dp + navBarBottom,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(
                            items = lyrics.lines,
                            key = { index, item -> "${trackId ?: 0}:$index:${item.timeMs}" },
                        ) { index, line ->
                            val isActive = lyrics.isSynced && index == activeIndex
                            val distance = if (!lyrics.isSynced || activeIndex < 0) {
                                0
                            } else {
                                abs(index - activeIndex)
                            }
                            val nextLineTimeMs = lyrics.lines.getOrNull(index + 1)?.timeMs
                            LyricLineRow(
                                line = line,
                                nextLineTimeMs = nextLineTimeMs,
                                isSynced = lyrics.isSynced,
                                isActive = isActive,
                                distanceFromActive = distance,
                                isPlaying = isPlaying,
                                smoothPositionState = if (isActive && (line.words.isNotEmpty() || line.isBreak)) smoothPositionState else null,
                                fontSize = lyricFontSize,
                                lineHeight = lyricLineHeight,
                                onClick = {
                                    if (lyrics.isSynced) {
                                        isAutoScrollPaused = false
                                        onSeekTo(line.timeMs)
                                    }
                                },
                            )
                        }
                    }

                    // Ultra-cheap seamless top & bottom edge dissolve strips matching backdrop stops
                    val topFadeColor = lerp(backdropPalette.topEdge, Color.Black, 0.14f)
                    val bottomFadeColor = lerp(backdropPalette.bottomEdge, Color.Black, 0.28f)
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .align(Alignment.TopCenter)
                            .drawWithCache {
                                val brush = Brush.verticalGradient(
                                    0.0f to topFadeColor.copy(alpha = 0.96f),
                                    0.45f to topFadeColor.copy(alpha = 0.50f),
                                    1.0f to Color.Transparent,
                                )
                                onDrawBehind { drawRect(brush) }
                            },
                    )
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(98.dp + navBarBottom)
                            .align(Alignment.BottomCenter)
                            .drawWithCache {
                                val brush = Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.55f to bottomFadeColor.copy(alpha = 0.56f),
                                    1.0f to bottomFadeColor.copy(alpha = 0.96f),
                                )
                                onDrawBehind { drawRect(brush) }
                            },
                    )

                    // Centered dark-glass "Sync" pill visible only while manually scrolling away
                    androidx.compose.animation.AnimatedVisibility(
                        visible = lyrics.isSynced && isAutoScrollPaused && activeIndex >= 0,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(180)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 22.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x99141418))
                                .border(0.75.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                                .clickable {
                                    isAutoScrollPaused = false
                                    scope.launch {
                                        val target = activeIndex.coerceIn(0, lyrics.lines.lastIndex)
                                        val visibleItem = listState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.index == target }
                                        isProgrammaticScroll = true
                                        try {
                                            if (visibleItem != null) {
                                                listState.animateScrollBy(
                                                    value = (visibleItem.offset - activeAnchorPx).toFloat(),
                                                    animationSpec = tween(420, easing = FastOutSlowInEasing),
                                                )
                                            } else {
                                                listState.scrollToItem(target, 0)
                                            }
                                        } finally {
                                            isProgrammaticScroll = false
                                        }
                                    }
                                }
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "Sync",
                                fontFamily = SamsungLogoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White,
                            )
                        }
                    }
                }

                !hasAllFilesAccess -> {
                    LyricsPermissionCard(
                        onAllowClick = { openAllFilesAccessSettings(context) },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 32.dp)
                            .navigationBarsPadding(),
                    )
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 36.dp)
                            .navigationBarsPadding(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = SamsungIcons.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No synced lyrics found",
                            fontFamily = SamsungLogoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White.copy(alpha = 0.90f),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Place a matching .lrc file in the same folder as this song.",
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = Color.White.copy(alpha = 0.62f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricLineRow(
    line: LyricLine,
    nextLineTimeMs: Long?,
    isSynced: Boolean,
    isActive: Boolean,
    distanceFromActive: Int,
    isPlaying: Boolean,
    smoothPositionState: State<Long>?,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    onClick: () -> Unit,
) {
    val targetAlpha = when {
        !isSynced -> 0.86f
        isActive -> 1.0f
        distanceFromActive == 0 -> 0.42f
        distanceFromActive == 1 -> 0.36f
        distanceFromActive == 2 -> 0.24f
        distanceFromActive == 3 -> 0.16f
        else -> 0.11f
    }

    val animatedAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "lyric_alpha",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = isSynced,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 26.dp, vertical = if (line.isBreak) 12.dp else 6.dp),
    ) {
        if (line.isBreak) {
            val posMs = smoothPositionState?.value ?: 0L
            val progress = if (isActive && nextLineTimeMs != null && nextLineTimeMs > line.timeMs) {
                ((posMs - line.timeMs).toFloat() / (nextLineTimeMs - line.timeMs).toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            InstrumentalDots(
                isActive = isActive,
                progress = progress,
                dotSize = if (isActive) 11.dp else 8.dp,
                modifier = Modifier
                    .padding(vertical = 4.dp)
                    .graphicsLayer { alpha = if (isActive) 1f else animatedAlpha },
            )
        } else if (isActive && smoothPositionState != null && line.words.isNotEmpty()) {
            // ONLY the single active word-synced line reads the 60fps interpolated clock
            val posMs = smoothPositionState.value
            val styledLine = buildAnnotatedString {
                line.words.forEachIndexed { idx, word ->
                    val wordAlpha = when {
                        posMs >= word.endMs -> 1.0f
                        posMs < word.startMs -> 0.40f
                        else -> {
                            val dur = (word.endMs - word.startMs).coerceAtLeast(1L)
                            val p = ((posMs - word.startMs).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                            val eased = 1f - (1f - p) * (1f - p)
                            0.42f + 0.58f * eased
                        }
                    }
                    withStyle(SpanStyle(color = Color.White.copy(alpha = wordAlpha))) {
                        append(word.text)
                    }
                    if (idx < line.words.lastIndex) append(word.separatorAfter)
                }
            }
            Text(
                text = styledLine,
                fontFamily = AppleMusicLyricsFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = fontSize,
                lineHeight = lineHeight,
                letterSpacing = (-0.5).sp,
            )
        } else {
            Text(
                text = line.text,
                fontFamily = AppleMusicLyricsFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = fontSize,
                lineHeight = lineHeight,
                letterSpacing = (-0.5).sp,
                color = Color.White,
                modifier = Modifier.graphicsLayer {
                    // Pure GPU alpha transition (zero scaled-glyph re-rasterizing on Mali-G71)
                    alpha = animatedAlpha
                },
            )
        }
    }
}

/**
 * Apple Music–style sequential 3-dot countdown indicator for intro/instrumental breaks:
 * Dot 1 fills from 0%–33%, Dot 2 from 33%–66%, Dot 3 from 66%–100% right into the next lyric line.
 */
@Composable
private fun InstrumentalDots(
    isActive: Boolean,
    dotSize: androidx.compose.ui.unit.Dp,
    progress: Float = 0f,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        repeat(3) { idx ->
            val segStart = idx / 3f
            val local = if (isActive) {
                ((progress - segStart) * 3f).coerceIn(0f, 1f)
            } else {
                0f
            }
            val eased = 1f - (1f - local) * (1f - local)
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .graphicsLayer {
                        val s = if (isActive) 0.88f + eased * 0.18f else 1f
                        scaleX = s
                        scaleY = s
                        alpha = if (isActive) 0.28f + eased * 0.72f else 0.50f
                    }
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

@Composable
private fun LyricsPermissionCard(
    onAllowClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .border(0.75.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(22.dp))
            .padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = SamsungIcons.MusicNote,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(30.dp),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Allow .lrc lyrics access",
            fontFamily = SamsungLogoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Your synced .lrc files sit next to your songs. Grant file access once so live lyrics load automatically.",
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            color = Color.White.copy(alpha = 0.78f),
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White)
                .clickable(onClick = onAllowClick)
                .padding(horizontal = 22.dp, vertical = 11.dp),
        ) {
            Text(
                text = "Allow .lrc access",
                fontFamily = SamsungLogoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = Color(0xFF141418),
            )
        }
    }
}

private fun openAllFilesAccessSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val intent = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching { context.startActivity(intent) }.isSuccess
        if (!launched) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }
}
