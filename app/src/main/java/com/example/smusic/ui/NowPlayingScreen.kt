package com.example.smusic.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.example.smusic.data.AlbumArtLoader
import com.example.smusic.data.LyricsLoader
import com.example.smusic.data.TrackLyrics
import com.example.smusic.data.model.Track
import com.example.smusic.ui.components.AppleMusicLyricsBackdrop
import com.example.smusic.ui.components.AppleMusicLyricsView
import com.example.smusic.ui.components.FavoriteHeartButton
import com.example.smusic.ui.components.NowPlayingBackdrop
import com.example.smusic.ui.components.PlaybackTransportSection
import com.example.smusic.ui.components.SamsungIcons
import com.example.smusic.ui.components.TrackArtwork
import com.example.smusic.ui.components.rememberLyricsBackdropPalette
import com.example.smusic.ui.components.rememberTrackArtwork
import com.example.smusic.ui.theme.AdaptiveArtworkColors
import com.example.smusic.ui.theme.LocalSamsungPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Shared deterministic layout dimensions so the pill-to-full shared-element artwork morph
 * lands on the exact pixel bounds of the Now Playing pager in both playing and paused states.
 */
@Immutable
data class NowPlayingLayoutMetrics(
    val toolbarHeightDp: Dp,
    val playingArtSizeDp: Dp,
    val pausedArtSizeDp: Dp,
    val playingContainerHeightDp: Dp,
    val pausedContainerHeightDp: Dp,
) {
    fun targetArtSizeDp(isPlaying: Boolean): Dp =
        if (isPlaying) playingArtSizeDp else pausedArtSizeDp

    fun targetContainerHeightDp(isPlaying: Boolean): Dp =
        if (isPlaying) playingContainerHeightDp else pausedContainerHeightDp

    companion object {
        val ToolbarHeight = 72.dp
        val ArtworkCornerRadius = 20.dp
        val ArtworkShape = RoundedCornerShape(ArtworkCornerRadius)

        fun compute(
            availableWidthDp: Dp,
            availableHeightDp: Dp,
            statusBarTopDp: Dp,
            navBarBottomDp: Dp,
        ): NowPlayingLayoutMetrics {
            val bottomControlsReserve = 224.dp
            val centerAvailable = (availableHeightDp - statusBarTopDp - navBarBottomDp - ToolbarHeight - bottomControlsReserve)
                .coerceAtLeast(220.dp)
            val playingArt = min(300.dp, min(availableWidthDp - 96.dp, centerAvailable * 0.65f))
                .coerceAtLeast(160.dp)
            val pausedArt = min(193.dp, playingArt * 0.644f).coerceAtLeast(136.dp)
            return NowPlayingLayoutMetrics(
                toolbarHeightDp = ToolbarHeight,
                playingArtSizeDp = playingArt,
                pausedArtSizeDp = pausedArt,
                playingContainerHeightDp = playingArt + 16.dp,
                pausedContainerHeightDp = pausedArt + 52.dp,
            )
        }
    }
}

/**
 * Full-screen Samsung Music Now Playing view featuring:
 * - Smooth HorizontalPager album art swiping (full slide off & slide in)
 * - Dynamic album art sizing (large while playing, shorter when paused)
 * - Coordinated transition alphas for shared-element pill morphing
 */
@Composable
fun NowPlayingScreen(
    uiState: PlayerUiState,
    playbackPositionMs: StateFlow<Long>,
    albumArtLoader: AlbumArtLoader,
    adaptiveColors: AdaptiveArtworkColors,
    layoutMetrics: NowPlayingLayoutMetrics,
    expansionProgressProvider: () -> Float,
    isSheetVisible: Boolean,
    isExpandedForInput: Boolean,
    showPagerArtwork: Boolean,
    onCollapse: () -> Unit,
    onOpenQueue: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onToggleFavorite: () -> Unit,
    onAddCurrentToPlaylist: () -> Unit,
    onDeleteCurrentTrack: (Track) -> Unit,
    onShareCurrentTrack: (Track) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (String) -> Unit,
    onSetAs: (Track) -> Unit,
    onOpenSettings: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSmartViewClick: () -> Unit = {},
    onVolumeButtonClick: () -> Unit,
    onOpenSoundEffects: () -> Unit,
    onShowDetails: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var showMoreMenu by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var showLyricsBottomControls by remember { mutableStateOf(false) }
    var isDraggingLyricsHeader by remember { mutableStateOf(false) }
    var lyricsHideTimerTick by remember { mutableIntStateOf(0) }
    val lyricsDragOffsetY = remember { Animatable(0f) }
    val lyricsDismissThresholdPx = remember(density) { with(density) { 128.dp.toPx() } }
    var lyricsPermissionTick by remember { mutableIntStateOf(0) }
    val rootInteraction = remember { MutableInteractionSource() }

    // Keep bottom controls visible briefly (~1.7s) when entering lyrics or after an aborted pull-down,
    // keep them visible while actively dragging the top handle, then vanish smoothly.
    LaunchedEffect(showLyrics, isDraggingLyricsHeader, lyricsHideTimerTick) {
        if (showLyrics) {
            showLyricsBottomControls = true
            if (!isDraggingLyricsHeader) {
                delay(1_700L)
                showLyricsBottomControls = false
            }
        } else {
            showLyricsBottomControls = false
            isDraggingLyricsHeader = false
            lyricsDragOffsetY.snapTo(0f)
        }
    }

    val topIconTint = palette.textPrimary

    // Keep system status bar & navigation bar icons crisp white over the dark Apple Music lyrics backdrop
    DisposableEffect(showLyrics, isSheetVisible, palette.isDark) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val useLightIcons = showLyrics && isSheetVisible
        if (controller != null && useLightIcons) {
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
        onDispose {
            if (controller != null && useLightIcons) {
                val restoreDarkIcons = !palette.isDark
                controller.isAppearanceLightStatusBars = restoreDarkIcons
                controller.isAppearanceLightNavigationBars = restoreDarkIcons
            }
        }
    }

    // Collapse lyrics when the Now Playing sheet itself collapses
    LaunchedEffect(isSheetVisible) {
        if (!isSheetVisible && showLyrics) {
            showLyrics = false
        }
    }

    // Intercept system back to close lyrics back to the full album art
    BackHandler(enabled = isExpandedForInput && showLyrics) {
        showLyrics = false
    }

    // Re-check All Files Access & reload .lrc files after returning from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                lyricsPermissionTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val queueCount = uiState.queue.size.coerceAtLeast(1)
    val initialPage = uiState.currentQueuePosition.coerceIn(0, queueCount - 1)
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { queueCount },
    )
    var programmaticSync by remember { mutableStateOf(false) }
    var lastDispatchedPage by remember { mutableIntStateOf(-1) }

    // Sync player -> pager smoothly when track changes externally (Next/Prev/Queue/List tap)
    LaunchedEffect(uiState.currentQueuePosition, uiState.queue.size, isSheetVisible) {
        val target = uiState.currentQueuePosition
        if (target == lastDispatchedPage) {
            lastDispatchedPage = -1
            return@LaunchedEffect
        }
        if (target in uiState.queue.indices && target != pagerState.currentPage && !pagerState.isScrollInProgress) {
            programmaticSync = true
            try {
                if (isSheetVisible && abs(target - pagerState.currentPage) <= 2) {
                    pagerState.animateScrollToPage(
                        page = target,
                        animationSpec = spring(
                            dampingRatio = 0.88f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                } else {
                    pagerState.scrollToPage(target)
                }
            } finally {
                programmaticSync = false
            }
        }
    }

    // Sync user pager swipe -> player once swipe settles cleanly (zero per-frame Triple allocation)
    LaunchedEffect(pagerState, uiState.queue) {
        snapshotFlow {
            if (pagerState.isScrollInProgress) -1 else pagerState.settledPage
        }.collect { settled ->
            if (settled >= 0 && settled == pagerState.currentPage && !programmaticSync) {
                val entry = uiState.queue.getOrNull(settled)
                if (entry != null && settled != uiState.currentQueuePosition) {
                    lastDispatchedPage = settled
                    onSelectQueueIndex(entry.queueIndex)
                }
            }
        }
    }

    val displayedEntry = uiState.queue.getOrNull(pagerState.currentPage)
    val displayedTrack = displayedEntry?.track ?: uiState.currentTrack
    val displayedTitle = displayedEntry?.title ?: uiState.currentTrackTitle ?: "Nothing playing"
    val displayedArtist = displayedEntry?.artist ?: uiState.currentTrackArtist ?: ""

    // Always bind full-screen lyrics directly to the live playing track so auto-advance / Next / Prev
    // updates header artwork, title, artist, and synced lyrics immediately without waiting on the pager.
    val lyricsTrack = uiState.currentTrack ?: displayedTrack
    val lyricsTitle = lyricsTrack?.title ?: uiState.currentTrackTitle ?: displayedTitle
    val lyricsArtist = lyricsTrack?.artist ?: uiState.currentTrackArtist ?: displayedArtist
    val hasAllFilesAccess = remember(lyricsPermissionTick) { LyricsLoader.hasAllFilesAccess() }

    val lyricsLoadState by produceState<Pair<Boolean, TrackLyrics?>>(
        initialValue = false to null,
        key1 = showLyrics,
        key2 = lyricsTrack?.id,
        key3 = lyricsPermissionTick,
    ) {
        if (!showLyrics) {
            // Preserve the last displayed lyrics while AnimatedVisibility finishes fading out
            // so the "Allow .lrc lyrics access" card never flashes during close.
            return@produceState
        }
        if (lyricsTrack == null) {
            value = false to null
        } else {
            value = true to null
            value = false to LyricsLoader.loadForTrack(context, lyricsTrack)
        }
    }

    val headerArtwork = if (showLyrics) {
        rememberTrackArtwork(
            track = lyricsTrack,
            sizePx = 200,
            albumArtLoader = albumArtLoader,
        )
    } else {
        null
    }

    val animatedArtSize by animateDpAsState(
        targetValue = layoutMetrics.targetArtSizeDp(uiState.isPlaying),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 340f),
        label = "np_artwork_size",
    )
    val animatedArtElevation by animateDpAsState(
        targetValue = if (uiState.isPlaying) 18.dp else 6.dp,
        animationSpec = tween(durationMillis = 280),
        label = "np_artwork_shadow",
    )
    val artContainerHeight by animateDpAsState(
        targetValue = layoutMetrics.targetContainerHeightDp(uiState.isPlaying),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 340f),
        label = "np_art_container_height",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (isSheetVisible) {
                    Modifier.clickable(
                        interactionSource = rootInteraction,
                        indication = null,
                        onClick = {},
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        NowPlayingBackdrop(
            adaptiveColors = adaptiveColors,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = (expansionProgressProvider().coerceIn(0f, 1f) / 0.55f).coerceIn(0f, 1f)
                },
        ) {}

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Fixed-height toolbar so shared-element artwork coordinates match 0.0px
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(layoutMetrics.toolbarHeightDp)
                        .padding(horizontal = 6.dp)
                        .graphicsLayer {
                            alpha = if (showLyrics) 0f else ((expansionProgressProvider().coerceIn(0f, 1f) - 0.65f) / 0.32f).coerceIn(0f, 1f)
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onCollapse, enabled = isExpandedForInput) {
                        Icon(
                            imageVector = SamsungIcons.ChevronDown,
                            contentDescription = "Collapse",
                            tint = topIconTint,
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onSmartViewClick,
                            enabled = isExpandedForInput,
                        ) {
                            Icon(
                                imageVector = SamsungIcons.SmartView,
                                contentDescription = "Smart View",
                                tint = topIconTint,
                                modifier = Modifier.size(23.dp),
                            )
                        }
                        IconButton(
                            onClick = onVolumeButtonClick,
                            enabled = isExpandedForInput,
                        ) {
                            Icon(
                                imageVector = if (uiState.currentVolume == 0) {
                                    SamsungIcons.VolumeOff
                                } else {
                                    SamsungIcons.VolumeOn
                                },
                                contentDescription = "${uiState.volumePercent}% Volume",
                                tint = topIconTint,
                                modifier = Modifier.size(24.dp),
                            )
                        }

                        IconButton(
                            onClick = onOpenSoundEffects,
                            enabled = isExpandedForInput,
                        ) {
                            Icon(
                                imageVector = SamsungIcons.Equalizer,
                                contentDescription = "Sound quality and effects",
                                tint = topIconTint,
                                modifier = Modifier.size(23.dp),
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showMoreMenu = true },
                                enabled = isExpandedForInput,
                            ) {
                                Icon(
                                    imageVector = SamsungIcons.MoreVert,
                                    contentDescription = "More options",
                                    tint = topIconTint,
                                    modifier = Modifier.size(24.dp),
                                )
                            }

                            com.example.smusic.ui.components.OneUiDropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false },
                                minWidth = 168.dp,
                            ) {
                                // Exact Samsung Music 16.2.46.0 Now Playing 3-dot order (np_menu.png)
                                com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                    text = "Delete",
                                    onClick = {
                                        showMoreMenu = false
                                        uiState.currentTrack?.let(onDeleteCurrentTrack)
                                    },
                                )
                                com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                    text = "Share",
                                    onClick = {
                                        showMoreMenu = false
                                        uiState.currentTrack?.let(onShareCurrentTrack)
                                    },
                                )
                                com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                    text = "Track details",
                                    onClick = {
                                        showMoreMenu = false
                                        uiState.currentTrack?.let(onShowDetails)
                                    },
                                )
                                com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                    text = "Album",
                                    onClick = {
                                        showMoreMenu = false
                                        uiState.currentTrack?.let { onOpenAlbum(it.albumId) }
                                    },
                                )
                                com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                    text = "Artist",
                                    onClick = {
                                        showMoreMenu = false
                                        uiState.currentTrack?.let { onOpenArtist(it.artist) }
                                    },
                                )
                                com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                    text = "Set as",
                                    onClick = {
                                        showMoreMenu = false
                                        uiState.currentTrack?.let(onSetAs)
                                    },
                                )
                                com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                    text = "Settings",
                                    onClick = {
                                        showMoreMenu = false
                                        onOpenSettings()
                                    },
                                )
                            }
                        }
                    }
                }

                // Center section: Pager Artwork + Title/Artist
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        userScrollEnabled = showPagerArtwork && uiState.queue.size > 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(artContainerHeight)
                            .graphicsLayer { alpha = if (showPagerArtwork) 1f else 0f },
                    ) { page ->
                        val entry = uiState.queue.getOrNull(page)
                        val pageArtwork = rememberTrackArtwork(
                            track = entry?.track,
                            sizePx = 640,
                            albumArtLoader = albumArtLoader,
                        )
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            TrackArtwork(
                                artwork = pageArtwork,
                                shape = NowPlayingLayoutMetrics.ArtworkShape,
                                showBorder = true,
                                iconSize = 72.dp,
                                modifier = Modifier
                                    .size(animatedArtSize)
                                    .shadow(
                                        elevation = animatedArtElevation,
                                        shape = NowPlayingLayoutMetrics.ArtworkShape,
                                        clip = false,
                                    )
                                    .clickable(
                                        enabled = isExpandedForInput && showPagerArtwork && displayedTrack != null,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        showLyrics = true
                                    },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    AnimatedContent(
                        targetState = displayedTitle to displayedArtist,
                        transitionSpec = {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                        },
                        modifier = Modifier.graphicsLayer {
                            alpha = ((expansionProgressProvider().coerceIn(0f, 1f) - 0.48f) / 0.38f).coerceIn(0f, 1f)
                        },
                        label = "np_track_meta",
                    ) { (title, artist) ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Normal,
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 32.dp),
                            )

                            Spacer(modifier = Modifier.height(5.dp))

                            Text(
                                text = artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 36.dp),
                            )
                        }
                    }
                }

                // Action row + Seekbar + Transport
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = ((expansionProgressProvider().coerceIn(0f, 1f) - 0.28f) / 0.48f).coerceIn(0f, 1f)
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 25.dp)
                            .padding(top = 22.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onOpenQueue,
                            enabled = isExpandedForInput,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = SamsungIcons.Queue,
                                contentDescription = "Queue",
                                tint = Color.White,
                                modifier = Modifier.size(25.dp),
                            )
                        }

                        FavoriteHeartButton(
                            isFavorite = uiState.isCurrentFavorite,
                            enabled = isExpandedForInput && uiState.currentTrackId != null,
                            onClick = onToggleFavorite,
                            tint = Color.White,
                            modifier = Modifier.size(48.dp),
                        )

                        IconButton(
                            onClick = onAddCurrentToPlaylist,
                            enabled = isExpandedForInput && uiState.currentTrack != null,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = SamsungIcons.Plus,
                                contentDescription = "Add to playlist",
                                tint = Color.White,
                                modifier = Modifier.size(27.dp),
                            )
                        }
                    }

                    PlaybackTransportSection(
                        trackKey = uiState.currentTrackId,
                        isPlaying = uiState.isPlaying,
                        hasActiveTrack = uiState.currentTrackId != null,
                        canSkipNext = uiState.canSkipNext,
                        isShuffleEnabled = uiState.isShuffleEnabled,
                        repeatMode = uiState.repeatMode,
                        positionFlow = playbackPositionMs,
                        durationMs = uiState.durationMs,
                        onSeekTo = onSeekTo,
                        onToggleShuffle = onToggleShuffle,
                        onSkipPrevious = onSkipPrevious,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onCycleRepeat = onCycleRepeat,
                        modifier = Modifier.padding(bottom = 52.dp),
                    )
                }
            }
        }

        // Full-screen Apple Music–style lyrics layer (hides top toolbar; bottom controls hover 1.7s then vanish smoothly)
        val lyricsBackdropPalette = rememberLyricsBackdropPalette(adaptiveColors)
        val lyricsBottomAlpha by animateFloatAsState(
            targetValue = if (showLyrics && showLyricsBottomControls) 1f else 0f,
            animationSpec = tween(durationMillis = if (showLyricsBottomControls) 220 else 480, easing = FastOutSlowInEasing),
            label = "lyrics_bottom_ctrl_alpha",
        )
        AnimatedVisibility(
            visible = showLyrics && isSheetVisible,
            enter = fadeIn(tween(durationMillis = 240, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val dy = lyricsDragOffsetY.value.coerceAtLeast(0f)
                        translationY = dy
                        alpha = (1f - (dy / (lyricsDismissThresholdPx * 2.8f))).coerceIn(0.35f, 1f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                AppleMusicLyricsBackdrop(
                    backdropPalette = lyricsBackdropPalette,
                    modifier = Modifier.fillMaxSize(),
                )
                AppleMusicLyricsView(
                    trackId = lyricsTrack?.id,
                    artwork = headerArtwork,
                    title = lyricsTitle,
                    artist = lyricsArtist,
                    backdropPalette = lyricsBackdropPalette,
                    lyrics = lyricsLoadState.second,
                    isLoading = lyricsLoadState.first,
                    hasAllFilesAccess = hasAllFilesAccess,
                    isPlaying = uiState.isPlaying,
                    positionFlow = playbackPositionMs,
                    onSeekTo = onSeekTo,
                    onUserScrollStarted = { showLyricsBottomControls = false },
                    onHeaderDragStart = {
                        isDraggingLyricsHeader = true
                        showLyricsBottomControls = true
                    },
                    onHeaderDragDelta = { dragAmount ->
                        val next = (lyricsDragOffsetY.value + dragAmount * 0.85f).coerceAtLeast(0f)
                        scope.launch { lyricsDragOffsetY.snapTo(next) }
                    },
                    onHeaderDragEnd = {
                        val dragged = lyricsDragOffsetY.value
                        if (dragged >= lyricsDismissThresholdPx) {
                            isDraggingLyricsHeader = false
                            showLyrics = false
                            scope.launch { lyricsDragOffsetY.snapTo(0f) }
                        } else {
                            lyricsHideTimerTick++
                            isDraggingLyricsHeader = false
                            scope.launch {
                                lyricsDragOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                                )
                            }
                        }
                    },
                    onCollapseLyrics = { showLyrics = false },
                    moreMenuContent = { expanded, onDismiss ->
                        com.example.smusic.ui.components.OneUiDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = onDismiss,
                            minWidth = 168.dp,
                        ) {
                            com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                text = "Delete",
                                onClick = {
                                    onDismiss()
                                    uiState.currentTrack?.let(onDeleteCurrentTrack)
                                },
                            )
                            com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                text = "Share",
                                onClick = {
                                    onDismiss()
                                    uiState.currentTrack?.let(onShareCurrentTrack)
                                },
                            )
                            com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                text = "Track details",
                                onClick = {
                                    onDismiss()
                                    uiState.currentTrack?.let(onShowDetails)
                                },
                            )
                            com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                text = "Album",
                                onClick = {
                                    onDismiss()
                                    showLyrics = false
                                    uiState.currentTrack?.let { onOpenAlbum(it.albumId) }
                                },
                            )
                            com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                text = "Artist",
                                onClick = {
                                    onDismiss()
                                    showLyrics = false
                                    uiState.currentTrack?.let { onOpenArtist(it.artist) }
                                },
                            )
                            com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                text = "Set as",
                                onClick = {
                                    onDismiss()
                                    uiState.currentTrack?.let(onSetAs)
                                },
                            )
                            com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                text = "Settings",
                                onClick = {
                                    onDismiss()
                                    showLyrics = false
                                    onOpenSettings()
                                },
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                // Softly auto-hiding bottom controls overlay (stays 1.7s like Apple Music, then vanishes smoothly)
                if (lyricsBottomAlpha > 0.01f) {
                    val bottomScrimColor = lyricsBackdropPalette.bottomEdge
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .graphicsLayer {
                                alpha = lyricsBottomAlpha
                                translationY = (1f - lyricsBottomAlpha) * 28.dp.toPx()
                            }
                            .drawWithCache {
                                val scrim = Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.22f to bottomScrimColor.copy(alpha = 0.94f),
                                    1.0f to bottomScrimColor,
                                )
                                onDrawBehind { drawRect(scrim) }
                            }
                            .navigationBarsPadding(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 25.dp)
                                    .padding(top = 22.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = onOpenQueue,
                                    enabled = showLyricsBottomControls,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = SamsungIcons.Queue,
                                        contentDescription = "Queue",
                                        tint = Color.White,
                                        modifier = Modifier.size(25.dp),
                                    )
                                }
                                FavoriteHeartButton(
                                    isFavorite = uiState.isCurrentFavorite,
                                    enabled = showLyricsBottomControls && uiState.currentTrackId != null,
                                    onClick = onToggleFavorite,
                                    tint = Color.White,
                                    modifier = Modifier.size(48.dp),
                                )
                                IconButton(
                                    onClick = onAddCurrentToPlaylist,
                                    enabled = showLyricsBottomControls && uiState.currentTrack != null,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = SamsungIcons.Plus,
                                        contentDescription = "Add to playlist",
                                        tint = Color.White,
                                        modifier = Modifier.size(27.dp),
                                    )
                                }
                            }
                            PlaybackTransportSection(
                                trackKey = uiState.currentTrackId,
                                isPlaying = uiState.isPlaying,
                                hasActiveTrack = uiState.currentTrackId != null,
                                canSkipNext = uiState.canSkipNext,
                                isShuffleEnabled = uiState.isShuffleEnabled,
                                repeatMode = uiState.repeatMode,
                                positionFlow = playbackPositionMs,
                                durationMs = uiState.durationMs,
                                onSeekTo = onSeekTo,
                                onToggleShuffle = onToggleShuffle,
                                onSkipPrevious = onSkipPrevious,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipNext = onSkipNext,
                                onCycleRepeat = onCycleRepeat,
                                modifier = Modifier.padding(bottom = 52.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
