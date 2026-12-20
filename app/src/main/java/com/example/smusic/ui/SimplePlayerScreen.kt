package com.example.smusic.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.smusic.data.AlbumArtLoader
import com.example.smusic.data.QueueAddOrder
import com.example.smusic.data.QueuePlaybackMode
import com.example.smusic.data.ThemeMode
import com.example.smusic.data.model.AlbumSortOrder
import com.example.smusic.data.model.LibraryDetail
import com.example.smusic.data.model.LibraryTab
import com.example.smusic.data.model.PlaylistItem
import com.example.smusic.data.model.QueueSortOrder
import com.example.smusic.data.model.Track
import com.example.smusic.data.model.TrackSortOrder
import com.example.smusic.ui.components.AddToScreen
import com.example.smusic.ui.components.ConfirmActionDialog
import com.example.smusic.ui.components.ProcessingSheet
import com.example.smusic.ui.components.CreatePlaylistDialog
import com.example.smusic.ui.components.FloatingMiniPlayer
import com.example.smusic.ui.components.TrackArtwork
import com.example.smusic.ui.components.TrackDetailsScreen
import com.example.smusic.ui.components.rememberTrackArtwork
import com.example.smusic.util.shareTracks
import com.example.smusic.ui.theme.AdaptiveArtworkColors
import com.example.smusic.ui.theme.AlbumColorExtractor
import com.example.smusic.ui.theme.LocalSamsungPalette
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Root player shell hosting:
 * - Samsung Music One UI Library tabs (Favorites, Tracks, Albums, Artists, Folders)
 * - Sliding Detail backstack (Album / Artist / Folder)
 * - Shared-element draggable Pill <-> Full Now Playing sheet
 * - Queue overlay & Track Details dialog
 */
@Composable
fun SimplePlayerScreen(
    uiState: PlayerUiState,
    playbackPositionMs: StateFlow<Long>,
    albumArtLoader: AlbumArtLoader,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshTracks: () -> Unit,
    onTrackSortChange: (TrackSortOrder) -> Unit,
    onAlbumSortChange: (AlbumSortOrder) -> Unit,
    onPlayTrackFromList: (List<Track>, Int) -> Unit,
    onShufflePlayList: (List<Track>) -> Unit,
    onPlayAllList: (List<Track>) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleCurrentFavorite: () -> Unit,
    onToggleTrackFavorite: (Long) -> Unit,
    onToggleAlbumFavorite: (Long) -> Unit,
    onToggleArtistFavorite: (String) -> Unit,
    onToggleFolderFavorite: (String) -> Unit,
    onSelectQueueIndexFromPager: (Int) -> Unit,
    onPlayQueueItem: (Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onRemoveQueueItems: (Set<Int>) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onSelectQueueSort: (QueueSortOrder) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddTracksToQueue: (List<Track>) -> Unit,
    onCreatePlaylist: (String, List<Long>) -> String?,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onDeletePlaylists: (List<String>) -> Unit,
    onRemoveMultipleFavorites: (Set<Long>, Set<Long>, Set<String>, Set<String>) -> Unit,
    onAddTrackToPlaylist: (String, String, Long) -> Unit,
    onAddTracksToPlaylist: (String, String, List<Long>) -> Unit,
    onRemoveTrackFromPlaylist: (String, Long) -> Unit,
    onDeleteTrack: (Track) -> Unit,
    onDeleteTracks: (List<Track>) -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onCrossfadeSecondsChange: (Int) -> Unit = {},
    onSkipSilenceChange: (Boolean) -> Unit,
    onGaplessChange: (Boolean) -> Unit,
    onControlFromLockScreenChange: (Boolean) -> Unit = {},
    onMusicWithScreenOffChange: (Boolean) -> Unit = {},
    onQueuePlaybackModeChange: (QueuePlaybackMode) -> Unit = {},
    onQueueAddOrderChange: (QueueAddOrder) -> Unit = {},
    onDontAllowDuplicatesChange: (Boolean) -> Unit = {},
    onAllowExternalDevicesChange: (Boolean) -> Unit = {},
    onShowToast: (String) -> Unit = {},
    onSetSleepTimerMinutes: (Int) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onToggleTab: (LibraryTab) -> Unit,
    onMoveTab: (Int, Int) -> Unit,
    onSetViewByAlbumArtist: (Boolean) -> Unit = {},
    onSetFoldersAsTree: (Boolean) -> Unit = {},
    onSetHiddenFolderPaths: (Set<String>) -> Unit = {},
    requestedInitialTab: LibraryTab? = null,
    onConsumeRequestedInitialTab: () -> Unit = {},
    onAddRecentSearch: (String) -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onSmartViewClick: () -> Unit = {},
    onVolumeButtonClick: () -> Unit,
    onOpenSoundEffects: () -> Unit,
    onShowDetails: (Track) -> Unit,
    onDismissDetails: () -> Unit,
    onClearToast: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val expandProgress = remember { Animatable(0f) }
    var showQueue by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showHideFolders by remember { mutableStateOf(false) }
    val detailBackStack = remember { mutableStateListOf<LibraryDetail>() }
    val activeDetail = detailBackStack.lastOrNull()

    // Dialog states for Playlists, Track deletion, and Set as
    var addToPlaylistTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var pendingNewPlaylistTrackIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    var renameTargetPlaylist by remember { mutableStateOf<PlaylistItem?>(null) }
    var deleteTargetPlaylist by remember { mutableStateOf<PlaylistItem?>(null) }
    var deleteTargetPlaylists by remember { mutableStateOf<List<PlaylistItem>>(emptyList()) }
    var deleteTargetTrack by remember { mutableStateOf<Track?>(null) }
    var deleteTargetTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var setAsTargetTrack by remember { mutableStateOf<Track?>(null) }
    var detailPickerTarget by remember { mutableStateOf<PlaylistItem?>(null) } // null when closed; key="" for Favorites
    var showFavoritesPicker by remember { mutableStateOf(false) }
    var lastDetail by remember { mutableStateOf<LibraryDetail?>(null) }
    if (activeDetail != null) lastDetail = activeDetail
    var lastTrackDetails by remember { mutableStateOf(uiState.selectedTrackDetails) }
    if (uiState.selectedTrackDetails != null) lastTrackDetails = uiState.selectedTrackDetails
    var lastSetAsTrack by remember { mutableStateOf<Track?>(null) }
    if (setAsTargetTrack != null) lastSetAsTrack = setAsTargetTrack
    var lastAddToTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    if (addToPlaylistTracks.isNotEmpty()) lastAddToTracks = addToPlaylistTracks
    var isLibraryEditMode by remember { mutableStateOf(false) }
    var editExitToken by remember { mutableStateOf(0) }
    val editBarAnim = remember { Animatable(0f) }
    LaunchedEffect(isLibraryEditMode) {
        if (!isLibraryEditMode) {
            // Match Samsung Music p3_7: exit checkboxes/header first, then glide mini-player up
            delay(130L)
        }
        editBarAnim.animateTo(
            targetValue = if (isLibraryEditMode) 1f else 0f,
            animationSpec = tween(265, easing = FastOutSlowInEasing),
        )
    }
    // Exit multi-select Edit mode only AFTER system delete confirms Allow & rows collapse
    LaunchedEffect(uiState.deleteCompletedToken) {
        if (uiState.deleteCompletedToken > 0 && isLibraryEditMode) {
            delay(260L)
            editExitToken++
        }
    }

    // Auto-dismiss transient Samsung-style capsule toast
    LaunchedEffect(uiState.toastMessage) {
        if (uiState.toastMessage != null) {
            delay(1600L)
            onClearToast()
        }
    }

    // Extract adaptive colors from the small 128px cached thumbnail (25x fewer pixels than 640px!)
    val currentThumbArtwork = rememberTrackArtwork(
        track = uiState.currentTrack,
        sizePx = 128,
        albumArtLoader = albumArtLoader,
    )
    val currentArtwork = rememberTrackArtwork(
        track = uiState.currentTrack,
        sizePx = 640,
        albumArtLoader = albumArtLoader,
    )
    val defaultColors = if (palette.isDark) AdaptiveArtworkColors.DefaultDark else AdaptiveArtworkColors.DefaultLight
    val colorSourceBitmap = currentThumbArtwork?.bitmap ?: currentArtwork?.bitmap
    val adaptiveColors by produceState(
        initialValue = defaultColors,
        key1 = uiState.currentTrack?.id,
        key2 = colorSourceBitmap,
        key3 = palette.isDark,
    ) {
        val track = uiState.currentTrack
        val cacheKey = track?.let {
            if (it.albumId > 0L) "album_${it.albumId}" else "track_${it.id}"
        }
        value = AlbumColorExtractor.extractAsync(
            cacheKey = cacheKey,
            bitmap = colorSourceBitmap,
            isDarkTheme = palette.isDark,
        )
    }

    val animatedPillBg by animateColorAsState(
        targetValue = adaptiveColors.miniPlayerBg,
        animationSpec = tween(durationMillis = 360),
        label = "sheet_pill_bg",
    )

    fun animateSheetTo(expand: Boolean, velocityPxPerSec: Float = 0f, dragRangePx: Float = 1000f) {
        coroutineScope.launch {
            val normalizedVelocity = (-velocityPxPerSec / dragRangePx.coerceAtLeast(1f)).coerceIn(-6f, 6f)
            expandProgress.animateTo(
                targetValue = if (expand) 1f else 0f,
                initialVelocity = normalizedVelocity,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    // Boolean milestones via derivedStateOf so dragging NEVER recomposes the whole tree per frame!
    val isBackEnabled by remember { derivedStateOf { !showQueue && expandProgress.value > 0.05f } }
    val isSheetOpen by remember { derivedStateOf { expandProgress.value > 0.002f } }
    val isSheetExpandedForInput by remember { derivedStateOf { expandProgress.value > 0.7f } }
    val isSheetCollapsedVisible by remember { derivedStateOf { expandProgress.value < 0.998f } }
    val showPagerArtwork by remember { derivedStateOf { expandProgress.value >= 0.998f } }
    val isToastHigh by remember { derivedStateOf { expandProgress.value > 0.5f } }
    val progressProvider = remember { { expandProgress.value.coerceIn(0f, 1f) } }
    val pillArtworkVisibleProvider = remember { { expandProgress.value <= 0.002f } }

    BackHandler(enabled = isBackEnabled) {
        animateSheetTo(expand = false)
    }

    val showMiniPlayer = uiState.hasAudioPermission &&
        (uiState.currentTrackId != null || uiState.sortedTracks.isNotEmpty())
    val hasActiveTrack = uiState.currentTrackId != null
    val bottomListPaddingDp = if (showMiniPlayer) 78 else 18

    // Warm-compose NowPlayingScreen shortly after startup settles so the very first Pill tap/drag
    // hits ZERO composition/measure/layout cost without adding any latency to cold start.
    var prewarmNowPlaying by remember { mutableStateOf(false) }
    LaunchedEffect(showMiniPlayer, hasActiveTrack) {
        if (showMiniPlayer && hasActiveTrack && !prewarmNowPlaying) {
            delay(250L)
            prewarmNowPlaying = true
        }
    }
    val mountNowPlaying = isSheetOpen || prewarmNowPlaying

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val fullWidthPx = constraints.maxWidth.toFloat()
        val fullHeightPx = constraints.maxHeight.toFloat()
        val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
        val navBarBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()

        val layoutMetrics = remember(maxWidth, maxHeight, statusBarTopPx, navBarBottomPx) {
            with(density) {
                NowPlayingLayoutMetrics.compute(
                    availableWidthDp = maxWidth,
                    availableHeightDp = maxHeight,
                    statusBarTopDp = statusBarTopPx.toDp(),
                    navBarBottomDp = navBarBottomPx.toDp(),
                )
            }
        }

        val pillHeightPx = with(density) { 60.dp.toPx() }
        val pillBottomGapPx = 0f
        val pillHorizMarginPx = 0f
        val pillRadiusPx = with(density) { 30.dp.toPx() }
        val collapsedTopPx = (fullHeightPx - navBarBottomPx - pillBottomGapPx - pillHeightPx)
            .coerceAtLeast(0f)
        val dragRangePx = collapsedTopPx.coerceAtLeast(1f)

        val pillArtSizePx = with(density) { 38.dp.toPx() }
        val pillArtLeftPx = pillHorizMarginPx + with(density) { 11.dp.toPx() }
        val pillArtTopPx = collapsedTopPx + (pillHeightPx - pillArtSizePx) / 2f

        val npArtSizePx = with(density) { layoutMetrics.targetArtSizeDp(uiState.isPlaying).toPx() }
        val npContainerHeightPx = with(density) { layoutMetrics.targetContainerHeightDp(uiState.isPlaying).toPx() }
        val toolbarHeightPx = with(density) { layoutMetrics.toolbarHeightDp.toPx() }
        val npArtLeftPx = (fullWidthPx - npArtSizePx) / 2f
        val npArtTopPx = statusBarTopPx + toolbarHeightPx + (npContainerHeightPx - npArtSizePx) / 2f
        val npArtRadiusPx = with(density) { NowPlayingLayoutMetrics.ArtworkCornerRadius.toPx() }
        val npArtElevationPx = with(density) { if (uiState.isPlaying) 18.dp.toPx() else 6.dp.toPx() }

        val sheetDragState = rememberDraggableState { deltaY ->
            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                val next = (expandProgress.value - (deltaY / dragRangePx)).coerceIn(0f, 1f)
                expandProgress.snapTo(next)
            }
        }

        fun settleDrag(velocityY: Float) {
            val targetExpand = when {
                velocityY < -420f -> true
                velocityY > 420f -> false
                else -> expandProgress.value >= 0.35f
            }
            animateSheetTo(targetExpand, velocityY, dragRangePx)
        }

        // Layer 1: Main Library Shell
        LibraryScreen(
            uiState = uiState,
            albumArtLoader = albumArtLoader,
            bottomListPaddingDp = bottomListPaddingDp,
            onRequestPermission = onRequestPermission,
            onOpenSettings = { showSettings = true },
            onOpenSoundEffects = onOpenSoundEffects,
            onOpenAppSettings = onOpenSettings,
            onOpenSearch = { showSearch = true },
            onRefreshTracks = onRefreshTracks,
            onTrackSortChange = onTrackSortChange,
            onAlbumSortChange = onAlbumSortChange,
            onPlayTrackFromList = onPlayTrackFromList,
            onShufflePlayList = onShufflePlayList,
            onPlayAllList = onPlayAllList,
            onToggleTrackFavorite = onToggleTrackFavorite,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = { track -> addToPlaylistTracks = listOf(track) },
            onAddTracksToPlaylist = { tracks -> addToPlaylistTracks = tracks },
            onDeleteTrack = { track -> deleteTargetTrack = track },
            onDeleteTracks = { tracks -> deleteTargetTracks = tracks },
            onShareTrack = { track -> shareTracks(context, listOf(track)) },
            onShareTracks = { tracks -> shareTracks(context, tracks) },
            onSetAs = { track -> setAsTargetTrack = track },
            onCreatePlaylistClick = {
                pendingNewPlaylistTrackIds = emptyList()
                showCreatePlaylistDialog = true
            },
            onRenamePlaylistClick = { pl -> renameTargetPlaylist = pl },
            onDeletePlaylistClick = { pl -> deleteTargetPlaylist = pl },
            onDeletePlaylistsRequest = { pls -> deleteTargetPlaylists = pls },
            onRemoveMultipleFavorites = onRemoveMultipleFavorites,
            onEditModeChanged = { editing -> isLibraryEditMode = editing },
            editExitToken = editExitToken,
            onSetViewByAlbumArtist = onSetViewByAlbumArtist,
            onSetFoldersAsTree = onSetFoldersAsTree,
            onOpenHideFolders = { showHideFolders = true },
            requestedInitialTab = requestedInitialTab,
            onConsumeRequestedInitialTab = onConsumeRequestedInitialTab,
            onShowTrackDetails = onShowDetails,
            onOpenDetail = { detail -> detailBackStack.add(detail) },
            onDismissError = onDismissError,
        )

        // Layer 1b: Album / Artist / Folder Detail Screen (smooth One UI glide in/out)
        AnimatedVisibility(
            visible = activeDetail != null,
            enter = slideInHorizontally(
                initialOffsetX = { it / 2 },
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)),
            exit = slideOutHorizontally(
                targetOffsetX = { it / 2 },
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)),
        ) {
            lastDetail?.let { detail ->
                LibraryDetailScreen(
                    detail = detail,
                    uiState = uiState,
                    albumArtLoader = albumArtLoader,
                    bottomListPaddingDp = bottomListPaddingDp,
                    onBack = {
                        if (detailBackStack.isNotEmpty()) {
                            detailBackStack.removeAt(detailBackStack.lastIndex)
                        }
                    },
                    onPlayTrackFromList = onPlayTrackFromList,
                    onShufflePlayList = onShufflePlayList,
                    onPlayAllList = onPlayAllList,
                    onToggleTrackFavorite = onToggleTrackFavorite,
                    onToggleAlbumFavorite = onToggleAlbumFavorite,
                    onToggleArtistFavorite = onToggleArtistFavorite,
                    onToggleFolderFavorite = onToggleFolderFavorite,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylist = { track -> addToPlaylistTracks = listOf(track) },
                    onAddTracksToPlaylist = { tracks -> addToPlaylistTracks = tracks },
                    onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist,
                    onRenamePlaylist = { pl -> renameTargetPlaylist = pl },
                    onDeletePlaylist = { pl -> deleteTargetPlaylist = pl },
                    onDeleteTrack = { track -> deleteTargetTrack = track },
                    onDeleteTracks = { tracks -> deleteTargetTracks = tracks },
                    onShareTrack = { track -> shareTracks(context, listOf(track)) },
                    onShareTracks = { tracks -> shareTracks(context, tracks) },
                    onRemoveMultipleFavorites = onRemoveMultipleFavorites,
                    onEditModeChanged = { editing -> isLibraryEditMode = editing },
                    editExitToken = editExitToken,
                    onOpenAlbum = { albumId -> detailBackStack.add(LibraryDetail.Album(albumId)) },
                    onOpenArtist = { artist -> detailBackStack.add(LibraryDetail.Artist(artist)) },
                    onSetAs = { track -> setAsTargetTrack = track },
                    onShowTrackDetails = onShowDetails,
                    onOpenSoundEffects = onOpenSoundEffects,
                    onOpenSettings = { showSettings = true },
                    onOpenFavoritesPicker = { showFavoritesPicker = true },
                    onOpenPlaylistPicker = { pl -> detailPickerTarget = pl },
                )
            }
        }

        // Dimming scrim behind morphing Now Playing sheet (draw-phase alpha only)
        if (isSheetOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = progressProvider() * 0.35f }
                    .background(Color.Black),
            )
        }

        // Layer 2: Continuous GPU-driven Shared-Element Morphing Pill <-> Full Now Playing Container
        if (showMiniPlayer) {
            val hasActive = hasActiveTrack
            val offscreenY = fullHeightPx * 2f
            val morphClipShape = remember(
                pillHorizMarginPx,
                collapsedTopPx,
                pillHeightPx,
                pillRadiusPx,
            ) {
                object : Shape {
                    override fun createOutline(
                        size: Size,
                        layoutDirection: LayoutDirection,
                        density: Density,
                    ): Outline {
                        val progress = expandProgress.value.coerceIn(0f, 1f)
                        val left = lerp(pillHorizMarginPx, 0f, progress)
                        val top = lerp(collapsedTopPx, 0f, progress)
                        val right = (size.width - left).coerceAtLeast(left)
                        val bottom = lerp(collapsedTopPx + pillHeightPx, size.height, progress)
                        val radius = lerp(pillRadiusPx, 0f, progress)
                        return Outline.Rounded(
                            RoundRect(
                                left = left,
                                top = top,
                                right = right,
                                bottom = bottom,
                                cornerRadius = CornerRadius(radius, radius),
                            ),
                        )
                    }
                }
            }

            // Sheet surface ONLY (kept separate from FloatingMiniPlayer and floating morph artwork
            // so HWUI doesn't clip unrelated layers every frame, and kept warm offscreen when collapsed).
            if (mountNowPlaying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = progressProvider()
                            val open = p > 0.002f
                            translationY = if (open) 0f else offscreenY
                            alpha = if (open) 1f else 0f
                            val needsClip = open && p < 0.998f
                            clip = needsClip
                            if (needsClip) {
                                shape = morphClipShape
                            }
                        }
                        .drawBehind {
                            // Only draw the solid pill base while NowPlayingBackdrop is still fading in (<=0.55)
                            if (progressProvider() < 0.56f) {
                                drawRect(color = animatedPillBg)
                            }
                        }
                        .then(
                            if (isSheetOpen) {
                                Modifier.draggable(
                                    state = sheetDragState,
                                    orientation = Orientation.Vertical,
                                    onDragStopped = { velocityY -> settleDrag(velocityY) },
                                )
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    NowPlayingScreen(
                        uiState = uiState,
                        playbackPositionMs = playbackPositionMs,
                        albumArtLoader = albumArtLoader,
                        adaptiveColors = adaptiveColors,
                        layoutMetrics = layoutMetrics,
                        expansionProgressProvider = progressProvider,
                        isSheetVisible = isSheetOpen,
                        isExpandedForInput = isSheetExpandedForInput,
                        showPagerArtwork = showPagerArtwork,
                        onCollapse = { animateSheetTo(expand = false) },
                        onOpenQueue = { showQueue = true },
                        onSelectQueueIndex = onSelectQueueIndexFromPager,
                        onToggleFavorite = onToggleCurrentFavorite,
                        onAddCurrentToPlaylist = { uiState.currentTrack?.let { addToPlaylistTracks = listOf(it) } },
                        onDeleteCurrentTrack = { track -> deleteTargetTrack = track },
                        onShareCurrentTrack = { track -> shareTracks(context, listOf(track)) },
                        onOpenAlbum = { albumId ->
                            animateSheetTo(expand = false)
                            detailBackStack.add(LibraryDetail.Album(albumId))
                        },
                        onOpenArtist = { artist ->
                            animateSheetTo(expand = false)
                            detailBackStack.add(LibraryDetail.Artist(artist))
                        },
                        onSetAs = { track -> setAsTargetTrack = track },
                        onOpenSettings = {
                            animateSheetTo(expand = false)
                            showSettings = true
                        },
                        onSeekTo = onSeekTo,
                        onToggleShuffle = onToggleShuffle,
                        onSkipPrevious = onSkipPrevious,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onCycleRepeat = onCycleRepeat,
                        onSmartViewClick = onSmartViewClick,
                        onVolumeButtonClick = onVolumeButtonClick,
                        onOpenSoundEffects = onOpenSoundEffects,
                        onShowDetails = onShowDetails,
                    )
                }
            }

            // Solid One UI bottom backing below the pill's horizontal midline (kept mounted, layer-only fade)
            val backingTopPx = collapsedTopPx + (pillHeightPx / 2f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, backingTopPx.roundToInt()) }
                    .graphicsLayer {
                        val p = progressProvider()
                        val ep = editBarAnim.value
                        val visible = p < 0.998f && ep < 0.998f
                        translationY = if (visible) 0f else offscreenY
                        alpha = if (visible) ((1f - p * 4f).coerceIn(0f, 1f) * (1f - ep)) else 0f
                    }
                    .background(palette.outerBackground),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(0, collapsedTopPx.roundToInt()) }
                    .graphicsLayer {
                        val p = progressProvider()
                        val ep = editBarAnim.value
                        val visible = p < 0.998f && ep < 0.998f
                        translationY = if (visible) (ep * pillHeightPx) else offscreenY
                        alpha = if (visible) ((1f - p * 3.2f).coerceIn(0f, 1f) * (1f - ep)) else 0f
                    }
                    .then(
                        if (isSheetCollapsedVisible && !isLibraryEditMode) {
                            Modifier.draggable(
                                state = sheetDragState,
                                orientation = Orientation.Vertical,
                                enabled = hasActive,
                                onDragStopped = { velocityY -> settleDrag(velocityY) },
                            )
                        } else {
                            Modifier
                        },
                    ),
            ) {
                FloatingMiniPlayer(
                    title = uiState.currentTrackTitle ?: "Tap a track to play",
                    artist = uiState.currentTrackArtist ?: "${uiState.sortedTracks.size} tracks available",
                    artwork = currentThumbArtwork ?: currentArtwork,
                    adaptiveColors = adaptiveColors,
                    hasActiveTrack = hasActive,
                    isPlaying = uiState.isPlaying,
                    canSkipNext = uiState.canSkipNext,
                    artworkVisibleProvider = pillArtworkVisibleProvider,
                    onOpenNowPlaying = {
                        if (hasActive) {
                            animateSheetTo(expand = true)
                        } else {
                            onPlayTrackFromList(uiState.sortedTracks, 0)
                        }
                    },
                    onSkipPrevious = onSkipPrevious,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onOpenQueue = { showQueue = true },
                )
            }

            // Pure GPU-transformed floating artwork kept warm alongside NowPlayingScreen:
            // fixed layout size, zero mount/unmount or relayout per frame!
            if (mountNowPlaying) {
                val npArtSizeDp = layoutMetrics.targetArtSizeDp(uiState.isPlaying)
                val safeNpArtPx = npArtSizePx.coerceAtLeast(1f)
                val startScale = pillArtSizePx / safeNpArtPx
                val morphArtShape = remember(safeNpArtPx, pillArtSizePx, npArtRadiusPx) {
                    object : Shape {
                        override fun createOutline(
                            size: Size,
                            layoutDirection: LayoutDirection,
                            density: Density,
                        ): Outline {
                            val progress = expandProgress.value.coerceIn(0f, 1f)
                            val scale = lerp(startScale, 1f, progress).coerceAtLeast(0.01f)
                            val visualRadius = lerp(pillArtSizePx / 2f, npArtRadiusPx, progress)
                            val localRadius = visualRadius / scale
                            return Outline.Rounded(
                                RoundRect(
                                    left = 0f,
                                    top = 0f,
                                    right = size.width,
                                    bottom = size.height,
                                    cornerRadius = CornerRadius(localRadius, localRadius),
                                ),
                            )
                        }
                    }
                }

                TrackArtwork(
                    artwork = currentArtwork,
                    shape = RoundedCornerShape(0.dp),
                    showBorder = false,
                    iconSize = (npArtSizeDp * 0.35f).coerceAtLeast(24.dp),
                    placeholderBg = Color.White.copy(alpha = 0.14f),
                    placeholderIconTint = Color.White,
                    modifier = Modifier
                        .size(npArtSizeDp)
                        .graphicsLayer {
                            val progress = progressProvider()
                            val active = progress > 0.002f && progress < 0.998f
                            if (!active) {
                                alpha = 0f
                                translationY = offscreenY
                            } else {
                                alpha = 1f
                                val scale = lerp(startScale, 1f, progress)
                                val pillCenterX = pillArtLeftPx + pillArtSizePx / 2f
                                val pillCenterY = pillArtTopPx + pillArtSizePx / 2f
                                val npCenterX = npArtLeftPx + npArtSizePx / 2f
                                val npCenterY = npArtTopPx + npArtSizePx / 2f
                                translationX = lerp(pillCenterX, npCenterX, progress) - npArtSizePx / 2f
                                translationY = lerp(pillCenterY, npCenterY, progress) - npArtSizePx / 2f
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin.Center
                                clip = true
                                shape = morphArtShape
                            }
                        },
                )
            }
        }

        // Layer 3: Queue Overlay
        AnimatedVisibility(
            visible = showQueue,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(durationMillis = 220),
            ),
        ) {
            QueueScreen(
                uiState = uiState,
                playbackPositionMs = playbackPositionMs,
                adaptiveColors = adaptiveColors,
                albumArtLoader = albumArtLoader,
                onBack = { showQueue = false },
                onSelectQueueItem = onPlayQueueItem,
                onRemoveQueueItem = onRemoveQueueItem,
                onRemoveQueueItems = onRemoveQueueItems,
                onMoveQueueItem = onMoveQueueItem,
                onSelectQueueSort = onSelectQueueSort,
                onAddTracksToQueue = onAddTracksToQueue,
                onToggleTrackFavorite = onToggleTrackFavorite,
                onAddTracksToPlaylist = { tracks -> addToPlaylistTracks = tracks },
                onShareTrack = { track -> shareTracks(context, listOf(track)) },
                onShareTracks = { tracks -> shareTracks(context, tracks) },
                onOpenAlbum = { albumId ->
                    showQueue = false
                    animateSheetTo(expand = false)
                    detailBackStack.add(LibraryDetail.Album(albumId))
                },
                onOpenArtist = { artist ->
                    showQueue = false
                    animateSheetTo(expand = false)
                    detailBackStack.add(LibraryDetail.Artist(artist))
                },
                onSetAs = { track -> setAsTargetTrack = track },
                onShowDetails = onShowDetails,
                onSeekTo = onSeekTo,
                onToggleShuffle = onToggleShuffle,
                onSkipPrevious = onSkipPrevious,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onCycleRepeat = onCycleRepeat,
            )
        }

        // Full-screen Samsung Music 16.2.46.0 "Details" page (MediaInfoActivity layout)
        AnimatedVisibility(
            visible = uiState.selectedTrackDetails != null,
            enter = slideInHorizontally(
                initialOffsetX = { it / 2 },
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)),
            exit = slideOutHorizontally(
                targetOffsetX = { it / 2 },
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)),
        ) {
            lastTrackDetails?.let { details ->
                TrackDetailsScreen(
                    details = details,
                    albumArtLoader = albumArtLoader,
                    onDismiss = onDismissDetails,
                    onTagsUpdated = onRefreshTracks,
                )
            }
        }

        // Full-screen Search Overlay (Block 5)
        AnimatedVisibility(
            visible = showSearch,
            enter = fadeIn(tween(220, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(180, easing = FastOutSlowInEasing)),
        ) {
            SearchScreen(
                uiState = uiState,
                albumArtLoader = albumArtLoader,
                onBack = { showSearch = false },
                onPlayTrackFromList = { list, idx ->
                    onPlayTrackFromList(list, idx)
                    showSearch = false
                },
                onToggleTrackFavorite = onToggleTrackFavorite,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = { track -> addToPlaylistTracks = listOf(track) },
                onDeleteTrack = { track -> deleteTargetTrack = track },
                onShareTrack = { track -> shareTracks(context, listOf(track)) },
                onSetAs = { track -> setAsTargetTrack = track },
                onShowDetails = onShowDetails,
                onOpenDetail = { detail ->
                    showSearch = false
                    detailBackStack.add(detail)
                },
                onCommitRecentSearch = onAddRecentSearch,
                onRemoveRecentSearch = onRemoveRecentSearch,
                onClearRecentSearches = onClearRecentSearches,
            )
        }

        // Full-screen Settings Overlay (Block 5)
        AnimatedVisibility(
            visible = showSettings,
            enter = slideInHorizontally(
                initialOffsetX = { it / 2 },
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)),
            exit = slideOutHorizontally(
                targetOffsetX = { it / 2 },
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)),
        ) {
            SettingsScreen(
                settings = uiState.settings,
                sleepTimerEndMs = uiState.sleepTimerEndMs,
                libraryTracks = uiState.tracks,
                userPlaylists = uiState.userPlaylists,
                onBack = { showSettings = false },
                onPlaybackSpeedChange = onPlaybackSpeedChange,
                onCrossfadeSecondsChange = onCrossfadeSecondsChange,
                onSkipSilenceChange = onSkipSilenceChange,
                onGaplessChange = onGaplessChange,
                onControlFromLockScreenChange = onControlFromLockScreenChange,
                onMusicWithScreenOffChange = onMusicWithScreenOffChange,
                onQueuePlaybackModeChange = onQueuePlaybackModeChange,
                onQueueAddOrderChange = onQueueAddOrderChange,
                onDontAllowDuplicatesChange = onDontAllowDuplicatesChange,
                onAllowExternalDevicesChange = onAllowExternalDevicesChange,
                onImportPlaylistResult = { name, ids ->
                    onCreatePlaylist(name, ids)
                },
                onShowToast = onShowToast,
                onSetSleepTimerMinutes = onSetSleepTimerMinutes,
                onThemeModeChange = onThemeModeChange,
                onToggleTab = onToggleTab,
                onMoveTab = onMoveTab,
                onOpenPermissions = onOpenSettings,
            )
        }

        // Full-screen Samsung Music "Add to" picker opened from a track's 3-dot -> "Add"
        AnimatedVisibility(
            visible = addToPlaylistTracks.isNotEmpty(),
            enter = slideInVertically(
                initialOffsetY = { it / 3 },
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing)),
            exit = slideOutVertically(
                targetOffsetY = { it / 3 },
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing)),
        ) {
            if (lastAddToTracks.isNotEmpty()) {
                val tracksToAdd = lastAddToTracks
                AddToScreen(
                    track = tracksToAdd.first(),
                    userPlaylists = uiState.userPlaylists,
                    albumArtLoader = albumArtLoader,
                    onDismiss = { addToPlaylistTracks = emptyList() },
                    onCreatePlaylist = {
                        pendingNewPlaylistTrackIds = tracksToAdd.map { it.id }
                        showCreatePlaylistDialog = true
                    },
                    onAddToQueue = {
                        onAddTracksToQueue(tracksToAdd)
                        addToPlaylistTracks = emptyList()
                    },
                    onAddToFavorites = {
                        tracksToAdd.forEach { t ->
                            if (t.id !in uiState.favoriteTrackIds) {
                                onToggleTrackFavorite(t.id)
                            }
                        }
                        addToPlaylistTracks = emptyList()
                    },
                    onSelectPlaylist = { pl ->
                        onAddTracksToPlaylist(pl.key, pl.name, tracksToAdd.map { it.id })
                        addToPlaylistTracks = emptyList()
                    },
                )
            }
        }

        // Full-screen "Select tracks" picker wired to Favorite tracks "+" & User Playlist "+"
        AnimatedVisibility(
            visible = showFavoritesPicker || detailPickerTarget != null,
            enter = slideInVertically(
                initialOffsetY = { it / 3 },
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing)),
            exit = slideOutVertically(
                targetOffsetY = { it / 3 },
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing)),
        ) {
            val targetPl = detailPickerTarget
            TrackPickerScreen(
                tracks = uiState.sortedTracks,
                albums = uiState.albums,
                artists = uiState.artists,
                folders = uiState.folders,
                albumArtLoader = albumArtLoader,
                onDismiss = {
                    showFavoritesPicker = false
                    detailPickerTarget = null
                },
                onConfirm = { picked ->
                    if (targetPl != null) {
                        onAddTracksToPlaylist(targetPl.key, targetPl.name, picked.map { it.id })
                    } else {
                        picked.forEach { t ->
                            if (t.id !in uiState.favoriteTrackIds) {
                                onToggleTrackFavorite(t.id)
                            }
                        }
                    }
                    showFavoritesPicker = false
                    detailPickerTarget = null
                },
            )
        }

        if (showCreatePlaylistDialog) {
            val defaultName = remember(uiState.userPlaylists) {
                val existing = uiState.userPlaylists.map { it.name.lowercase() }.toSet()
                var n = 1
                while ("playlist %03d".format(n) in existing) n++
                "Playlist %03d".format(n)
            }
            CreatePlaylistDialog(
                initialName = defaultName,
                onDismiss = {
                    showCreatePlaylistDialog = false
                    pendingNewPlaylistTrackIds = emptyList()
                },
                onConfirm = { name ->
                    val initial = pendingNewPlaylistTrackIds
                    val createdId = onCreatePlaylist(name, initial)
                    val cameFromAddTo = addToPlaylistTracks.isNotEmpty()
                    showCreatePlaylistDialog = false
                    pendingNewPlaylistTrackIds = emptyList()
                    if (cameFromAddTo) {
                        addToPlaylistTracks = emptyList()
                    }
                    // Match Samsung Music 16.2.46.0: immediately open the newly created playlist detail
                    if (createdId != null) {
                        detailBackStack.add(LibraryDetail.Playlist(createdId))
                    }
                },
            )
        }

        renameTargetPlaylist?.let { pl ->
            CreatePlaylistDialog(
                title = "Rename playlist",
                initialName = pl.name,
                confirmLabel = "Save",
                onDismiss = { renameTargetPlaylist = null },
                onConfirm = { newName ->
                    onRenamePlaylist(pl.key, newName)
                    renameTargetPlaylist = null
                    editExitToken++
                },
            )
        }

        deleteTargetPlaylist?.let { pl ->
            ConfirmActionDialog(
                title = "Delete playlist?",
                message = "\"${pl.name}\" will be removed. Your music files will not be deleted.",
                confirmLabel = "Delete",
                isDestructive = true,
                onDismiss = { deleteTargetPlaylist = null },
                onConfirm = {
                    onDeletePlaylist(pl.key)
                    if ((activeDetail as? LibraryDetail.Playlist)?.playlistKey == pl.key) {
                        detailBackStack.removeAt(detailBackStack.lastIndex)
                    }
                    deleteTargetPlaylist = null
                },
            )
        }

        deleteTargetTrack?.let { track ->
            ConfirmActionDialog(
                title = "Delete 1 track?",
                confirmLabel = "Delete",
                isDestructive = true,
                onDismiss = { deleteTargetTrack = null },
                onConfirm = {
                    onDeleteTrack(track)
                    deleteTargetTrack = null
                },
            )
        }

        if (deleteTargetTracks.isNotEmpty()) {
            val count = deleteTargetTracks.size
            val targets = deleteTargetTracks
            ConfirmActionDialog(
                title = if (count == 1) "Delete 1 track?" else "Delete $count tracks?",
                confirmLabel = "Delete",
                isDestructive = true,
                onDismiss = { deleteTargetTracks = emptyList() },
                onConfirm = {
                    onDeleteTracks(targets)
                    deleteTargetTracks = emptyList()
                },
            )
        }

        if (deleteTargetPlaylists.isNotEmpty()) {
            val count = deleteTargetPlaylists.size
            val targets = deleteTargetPlaylists
            ConfirmActionDialog(
                title = if (count == 1) "Delete 1 playlist?" else "Delete $count playlists?",
                message = "Your music files will not be deleted.",
                confirmLabel = "Delete",
                isDestructive = true,
                onDismiss = { deleteTargetPlaylists = emptyList() },
                onConfirm = {
                    onDeletePlaylists(targets.map { it.key })
                    deleteTargetPlaylists = emptyList()
                    editExitToken++
                },
            )
        }

        // Full-screen Samsung Music 16.2.46.0 "Set as" page (SetAsActivity layout)
        AnimatedVisibility(
            visible = setAsTargetTrack != null,
            enter = slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing)),
            exit = slideOutVertically(
                targetOffsetY = { it / 2 },
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing)),
        ) {
            lastSetAsTrack?.let { track ->
                SetAsScreen(
                    track = track,
                    onDismiss = { setAsTargetTrack = null },
                )
            }
        }

        // Full-screen "Hide folders" picker (Select folders)
        AnimatedVisibility(
            visible = showHideFolders,
            enter = slideInHorizontally(
                initialOffsetX = { it / 2 },
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)),
            exit = slideOutHorizontally(
                targetOffsetX = { it / 2 },
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)),
        ) {
            HideFoldersScreen(
                allFolders = uiState.allFolders.ifEmpty { uiState.folders },
                currentlyHiddenPaths = uiState.settings.hiddenFolderPaths,
                albumArtLoader = albumArtLoader,
                onDismiss = { showHideFolders = false },
                onApply = { hidden ->
                    onSetHiddenFolderPaths(hidden)
                    showHideFolders = false
                },
            )
        }

        // Exact Samsung Music 16.2.46.0 bottom-anchored "Processing..." sheet (4-dot One UI spinner)
        ProcessingSheet(visible = uiState.isProcessingDelete)

        // Transient Samsung-style pill toast above mini-player / bottom controls
        AnimatedVisibility(
            visible = uiState.toastMessage != null,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (isToastHigh) 150.dp else 120.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xE84E4E53),
                shadowElevation = 6.dp,
            ) {
                Text(
                    text = uiState.toastMessage.orEmpty(),
                    color = Color.White,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                )
            }
        }
    }
}
