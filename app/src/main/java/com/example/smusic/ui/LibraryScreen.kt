package com.example.smusic.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smusic.data.AlbumArtLoader
import com.example.smusic.data.LibraryGrouper
import com.example.smusic.data.model.AlbumItem
import com.example.smusic.data.model.AlbumSortOrder
import com.example.smusic.data.model.ArtistItem
import com.example.smusic.data.model.FolderItem
import com.example.smusic.data.model.LibraryDetail
import com.example.smusic.data.model.LibraryTab
import com.example.smusic.data.model.PlaylistItem
import com.example.smusic.data.model.Track
import com.example.smusic.data.model.TrackSortOrder
import com.example.smusic.ui.components.AlbumGridCard
import com.example.smusic.ui.components.AlphabetIndexRail
import com.example.smusic.ui.components.FolderArtworkThumbnail
import com.example.smusic.ui.components.LibraryTrackRow
import com.example.smusic.ui.components.ListActionHeader
import com.example.smusic.ui.components.OneUiCardCheckBadge
import com.example.smusic.ui.components.OneUiCheckCircle
import com.example.smusic.ui.components.OneUiEditAction
import com.example.smusic.ui.components.OneUiEditActionBar
import com.example.smusic.ui.components.OneUiSelectionTopBar
import com.example.smusic.ui.components.OneUiTabBar
import com.example.smusic.ui.components.SamsungIcons
import com.example.smusic.ui.components.ScrollToTopButton
import com.example.smusic.ui.components.TrackArtwork
import com.example.smusic.ui.components.VerticalGridFastScrollbar
import androidx.compose.ui.platform.LocalContext
import com.example.smusic.util.pinTabShortcut
import com.example.smusic.ui.components.rememberPlaylistArtwork
import com.example.smusic.ui.components.rememberShowScrollToTop
import com.example.smusic.ui.components.rememberTrackArtwork
import com.example.smusic.ui.theme.LocalSamsungPalette
import com.example.smusic.ui.theme.SamsungLogoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Samsung Music One UI library shell with swipeable Favorites, Tracks, Albums, Artists, and Folders tabs.
 */
@Composable
fun LibraryScreen(
    uiState: PlayerUiState,
    albumArtLoader: AlbumArtLoader,
    bottomListPaddingDp: Int,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSoundEffects: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    onRefreshTracks: () -> Unit,
    onTrackSortChange: (TrackSortOrder) -> Unit,
    onAlbumSortChange: (AlbumSortOrder) -> Unit,
    onPlayTrackFromList: (List<Track>, Int) -> Unit,
    onShufflePlayList: (List<Track>) -> Unit,
    onPlayAllList: (List<Track>) -> Unit,
    onToggleTrackFavorite: (Long) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onAddTracksToPlaylist: (List<Track>) -> Unit,
    onDeleteTrack: (Track) -> Unit,
    onDeleteTracks: (List<Track>) -> Unit,
    onShareTrack: (Track) -> Unit,
    onShareTracks: (List<Track>) -> Unit,
    onSetAs: (Track) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onRenamePlaylistClick: (PlaylistItem) -> Unit,
    onDeletePlaylistClick: (PlaylistItem) -> Unit,
    onDeletePlaylistsRequest: (List<PlaylistItem>) -> Unit,
    onRemoveMultipleFavorites: (Set<Long>, Set<Long>, Set<String>, Set<String>) -> Unit,
    onEditModeChanged: (Boolean) -> Unit,
    editExitToken: Int = 0,
    onSetViewByAlbumArtist: (Boolean) -> Unit = {},
    onSetFoldersAsTree: (Boolean) -> Unit = {},
    onOpenHideFolders: () -> Unit = {},
    requestedInitialTab: LibraryTab? = null,
    onConsumeRequestedInitialTab: () -> Unit = {},
    onShowTrackDetails: (Track) -> Unit,
    onOpenDetail: (LibraryDetail) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    val context = LocalContext.current
    val tabs = uiState.settings.enabledTabs.ifEmpty { listOf(LibraryTab.TRACKS) }
    val defaultTabIndex = remember(tabs) {
        tabs.indexOf(LibraryTab.TRACKS).takeIf { it >= 0 } ?: 0
    }
    val pagerState = rememberPagerState(initialPage = defaultTabIndex, pageCount = { tabs.size })
    LaunchedEffect(requestedInitialTab, tabs) {
        val target = requestedInitialTab ?: return@LaunchedEffect
        val idx = tabs.indexOf(target)
        if (idx >= 0) {
            pagerState.scrollToPage(idx)
        }
        onConsumeRequestedInitialTab()
    }
    LaunchedEffect(tabs) {
        if (pagerState.currentPage >= tabs.size) {
            pagerState.scrollToPage(tabs.lastIndex)
        }
    }
    val coroutineScope = rememberCoroutineScope()
    var showTopMenu by remember { mutableStateOf(false) }
    val isPlaylistsTab by remember(tabs) {
        derivedStateOf { tabs.getOrNull(pagerState.targetPage) == LibraryTab.PLAYLISTS }
    }
    val currentTab = tabs.getOrNull(pagerState.currentPage) ?: LibraryTab.TRACKS

    // Multi-select Edit mode state (exact Samsung Music 16.2.46.0 Edit mode across all 6 tabs)
    var isEditMode by remember { mutableStateOf(false) }
    val selectedTrackIds = remember { mutableStateListOf<Long>() }
    val selectedAlbumIds = remember { mutableStateListOf<Long>() }
    val selectedArtistNames = remember { mutableStateListOf<String>() }
    val selectedFolderPaths = remember { mutableStateListOf<String>() }
    val selectedPlaylistKeys = remember { mutableStateListOf<String>() }
    val selectedFavoriteKeys = remember { mutableStateListOf<String>() }

    fun clearSelectionAndExit() {
        isEditMode = false
        selectedTrackIds.clear()
        selectedAlbumIds.clear()
        selectedArtistNames.clear()
        selectedFolderPaths.clear()
        selectedPlaylistKeys.clear()
        selectedFavoriteKeys.clear()
    }

    LaunchedEffect(isEditMode) {
        onEditModeChanged(isEditMode)
    }
    LaunchedEffect(editExitToken) {
        if (editExitToken > 0) {
            clearSelectionAndExit()
        }
    }
    val editAnim = remember { Animatable(0f) }
    LaunchedEffect(isEditMode) {
        editAnim.animateTo(
            targetValue = if (isEditMode) 1f else 0f,
            animationSpec = tween(265, easing = FastOutSlowInEasing),
        )
    }
    val editProgressProvider = remember { { editAnim.value } }
    val showEditChrome by remember { derivedStateOf { editAnim.value > 0.002f } }
    BackHandler(enabled = isEditMode) {
        clearSelectionAndExit()
    }

    val favTracksAll = remember(uiState.sortedTracks, uiState.favorites.trackIds) {
        uiState.sortedTracks.filter { it.id in uiState.favorites.trackIds }
    }
    val favAlbumsAll = remember(uiState.albums, uiState.favorites.albumIds) {
        uiState.albums.filter { it.albumId in uiState.favorites.albumIds }
    }
    val favArtistsAll = remember(uiState.artists, uiState.favorites.artistNames) {
        uiState.artists.filter { it.name in uiState.favorites.artistNames }
    }
    val favFoldersAll = remember(uiState.folders, uiState.favorites.folderPaths) {
        uiState.folders.filter { it.path in uiState.favorites.folderPaths }
    }
    val allFavKeys = remember(favTracksAll, favAlbumsAll, favArtistsAll, favFoldersAll) {
        buildList {
            if (favTracksAll.isNotEmpty()) add("fav_tracks")
            favAlbumsAll.forEach { add("album_${it.albumId}") }
            favArtistsAll.forEach { add("artist_${it.name}") }
            favFoldersAll.forEach { add("folder_${it.path}") }
        }
    }

    val editEmptyTitle = when (currentTab) {
        LibraryTab.FAVORITES -> "Select favorites"
        LibraryTab.PLAYLISTS -> "Select playlists"
        LibraryTab.TRACKS -> "Select tracks"
        LibraryTab.ALBUMS -> "Select albums"
        LibraryTab.ARTISTS -> "Select artists"
        LibraryTab.GENRES -> "Select genres"
        LibraryTab.FOLDERS -> "Select folders"
        LibraryTab.COMPOSERS -> "Select composers"
    }
    val editSelectedCount = when (currentTab) {
        LibraryTab.FAVORITES -> selectedFavoriteKeys.size
        LibraryTab.PLAYLISTS -> selectedPlaylistKeys.size
        LibraryTab.TRACKS -> selectedTrackIds.size
        LibraryTab.ALBUMS -> selectedAlbumIds.size
        LibraryTab.ARTISTS -> selectedArtistNames.size
        LibraryTab.GENRES -> 0
        LibraryTab.FOLDERS -> selectedFolderPaths.size
        LibraryTab.COMPOSERS -> 0
    }
    val editAllSelected = when (currentTab) {
        LibraryTab.FAVORITES -> allFavKeys.isNotEmpty() && selectedFavoriteKeys.size == allFavKeys.size
        LibraryTab.PLAYLISTS -> uiState.userPlaylists.isNotEmpty() && selectedPlaylistKeys.size == uiState.userPlaylists.size
        LibraryTab.TRACKS -> uiState.sortedTracks.isNotEmpty() && selectedTrackIds.size == uiState.sortedTracks.size
        LibraryTab.ALBUMS -> uiState.albums.isNotEmpty() && selectedAlbumIds.size == uiState.albums.size
        LibraryTab.ARTISTS -> uiState.artists.isNotEmpty() && selectedArtistNames.size == uiState.artists.size
        LibraryTab.GENRES -> false
        LibraryTab.FOLDERS -> uiState.folders.isNotEmpty() && selectedFolderPaths.size == uiState.folders.size
        LibraryTab.COMPOSERS -> false
    }

    fun toggleSelectAllCurrentTab() {
        when (currentTab) {
            LibraryTab.FAVORITES -> {
                selectedFavoriteKeys.clear()
                if (!editAllSelected) selectedFavoriteKeys.addAll(allFavKeys)
            }
            LibraryTab.PLAYLISTS -> {
                selectedPlaylistKeys.clear()
                if (!editAllSelected) selectedPlaylistKeys.addAll(uiState.userPlaylists.map { it.key })
            }
            LibraryTab.TRACKS -> {
                selectedTrackIds.clear()
                if (!editAllSelected) selectedTrackIds.addAll(uiState.sortedTracks.map { it.id })
            }
            LibraryTab.ALBUMS -> {
                selectedAlbumIds.clear()
                if (!editAllSelected) selectedAlbumIds.addAll(uiState.albums.map { it.albumId })
            }
            LibraryTab.ARTISTS -> {
                selectedArtistNames.clear()
                if (!editAllSelected) selectedArtistNames.addAll(uiState.artists.map { it.name })
            }
            LibraryTab.FOLDERS -> {
                selectedFolderPaths.clear()
                if (!editAllSelected) selectedFolderPaths.addAll(uiState.folders.map { it.path })
            }
            LibraryTab.GENRES, LibraryTab.COMPOSERS -> Unit
        }
    }

    fun resolveSelectedTracks(): List<Track> = when (currentTab) {
        LibraryTab.TRACKS -> {
            val s = selectedTrackIds.toSet()
            uiState.sortedTracks.filter { it.id in s }
        }
        LibraryTab.ALBUMS -> {
            val s = selectedAlbumIds.toSet()
            uiState.albums.filter { it.albumId in s }.flatMap { it.tracks }.distinctBy { it.id }
        }
        LibraryTab.ARTISTS -> {
            val s = selectedArtistNames.toSet()
            uiState.artists.filter { it.name in s }.flatMap { it.tracks }.distinctBy { it.id }
        }
        LibraryTab.FOLDERS -> {
            val s = selectedFolderPaths.toSet()
            uiState.folders.filter { it.path in s }.flatMap { it.tracks }.distinctBy { it.id }
        }
        LibraryTab.GENRES, LibraryTab.COMPOSERS -> emptyList()
        LibraryTab.PLAYLISTS -> {
            val s = selectedPlaylistKeys.toSet()
            uiState.userPlaylists.filter { it.key in s }.flatMap { it.tracks }.distinctBy { it.id }
        }
        LibraryTab.FAVORITES -> {
            val s = selectedFavoriteKeys.toSet()
            buildList {
                if ("fav_tracks" in s) addAll(favTracksAll)
                favAlbumsAll.filter { "album_${it.albumId}" in s }.forEach { addAll(it.tracks) }
                favArtistsAll.filter { "artist_${it.name}" in s }.forEach { addAll(it.tracks) }
                favFoldersAll.filter { "folder_${it.path}" in s }.forEach { addAll(it.tracks) }
            }.distinctBy { it.id }
        }
    }

    // Keep all enabled tabs warm after cold start settles so even first-ever multi-tab drags
    // run at locked 60fps with zero cold-composition spikes.
    var warmAdjacentTabs by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.hasAudioPermission) {
        if (uiState.hasAudioPermission && !warmAdjacentTabs) {
            delay(420L)
            warmAdjacentTabs = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.outerBackground)
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Smooth crossfade header (zero hard swap / layout jump on long-press!)
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = (1f - editProgressProvider() * 1.4f).coerceIn(0f, 1f) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .height(72.dp)
                            .padding(start = 24.dp, end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
            val logoFontSize = with(LocalDensity.current) { 20.0.dp.toSp() }
            Text(
                text = "Samsung Music",
                fontFamily = SamsungLogoFontFamily,
                fontSize = logoFontSize,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.15).sp,
                color = if (palette.isDark) Color.White else Color.Black,
                modifier = Modifier.padding(top = 2.dp),
            )

            if (uiState.hasAudioPermission) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPlaylistsTab) {
                        IconButton(onClick = onCreatePlaylistClick) {
                            Icon(
                                imageVector = SamsungIcons.Plus,
                                contentDescription = "Create playlist",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    IconButton(onClick = onOpenSearch) {
                        Icon(
                            imageVector = SamsungIcons.Search,
                            contentDescription = "Search",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                    Box {
                        IconButton(onClick = { showTopMenu = true }) {
                            Icon(
                                imageVector = SamsungIcons.MoreVert,
                                contentDescription = "More options",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        com.example.smusic.ui.components.OneUiDropdownMenu(
                            expanded = showTopMenu,
                            onDismissRequest = { showTopMenu = false },
                            minWidth = 188.dp,
                        ) {
                            val menuItems = buildList<Pair<String, () -> Unit>> {
                                if (currentTab == LibraryTab.ARTISTS) {
                                    val byAlbumArtist = uiState.settings.viewByAlbumArtist
                                    add(
                                        (if (byAlbumArtist) "View by artist" else "View by album artist") to {
                                            onSetViewByAlbumArtist(!byAlbumArtist)
                                        },
                                    )
                                }
                                add("Edit" to { isEditMode = true })
                                if (currentTab == LibraryTab.FAVORITES || currentTab == LibraryTab.PLAYLISTS) {
                                    add(
                                        "Add shortcut on Home screen" to {
                                            pinTabShortcut(context, currentTab)
                                        },
                                    )
                                }
                                if (currentTab == LibraryTab.FOLDERS) {
                                    val tree = uiState.settings.foldersAsTree
                                    add(
                                        (if (tree) "View as list" else "View as tree") to {
                                            onSetFoldersAsTree(!tree)
                                        },
                                    )
                                    add("Hide folders" to onOpenHideFolders)
                                }
                                add("Sound quality and effects" to onOpenSoundEffects)
                                add("Settings" to onOpenSettings)
                            }
                            menuItems.forEach { (label, action) ->
                                com.example.smusic.ui.components.OneUiDropdownMenuItem(
                                    text = label,
                                    onClick = {
                                        showTopMenu = false
                                        action()
                                    },
                                )
                            }
                        }
                    }
                }
            }
                }
                }
                if (showEditChrome) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = editProgressProvider() },
                    ) {
                        OneUiSelectionTopBar(
                            emptyTitle = editEmptyTitle,
                            selectedCount = editSelectedCount,
                            allSelected = editAllSelected,
                            onToggleSelectAll = ::toggleSelectAllCurrentTab,
                        )
                    }
                }
            }

        if (uiState.errorMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = uiState.errorMessage,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismissError) {
                        Text("Dismiss")
                    }
                }
            }
        }

        when {
            !uiState.hasAudioPermission -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Audio permission is required to read and play local music files.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = onRequestPermission) {
                            Text("Grant Permission")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = onOpenAppSettings) {
                            Text("Open App Settings")
                        }
                    }
                }
            }

            uiState.isLoadingTracks && uiState.tracks.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = palette.accentBlue)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Scanning local music...", color = palette.textSecondary)
                    }
                }
            }

            else -> {
                var tabScrollJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = 1f - 0.65f * editProgressProvider()
                        },
                ) {
                    androidx.compose.runtime.key(tabs) {
                        OneUiTabBar(
                            tabs = tabs,
                            selectedIndex = pagerState.targetPage.coerceIn(0, tabs.lastIndex),
                            onSelectTab = { index ->
                                if (isEditMode) return@OneUiTabBar
                                tabScrollJob?.cancel()
                                tabScrollJob = coroutineScope.launch {
                                    val distance = kotlin.math.abs(index - pagerState.currentPage).coerceAtLeast(1)
                                    val durationMs = (240 + distance * 45).coerceAtMost(380)
                                    pagerState.animateScrollToPage(
                                        page = index.coerceIn(0, tabs.lastIndex),
                                        animationSpec = tween(
                                            durationMillis = durationMs,
                                            easing = FastOutSlowInEasing,
                                        ),
                                    )
                                }
                            },
                        )
                    }
                    if (isEditMode) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable(interactionSource = null, indication = null, onClick = {}),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Rounded One UI content surface (24dp corners measured from Samsung Music 16.2.46.0)
                Surface(
                    color = palette.cardBackground,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = !isEditMode,
                        beyondViewportPageCount = if (warmAdjacentTabs) tabs.size else 0,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        val tab = tabs.getOrNull(page) ?: return@HorizontalPager
                        val tabEditActive = isEditMode && tab == currentTab
                        val effectiveBottomPad = bottomListPaddingDp
                        when (tab) {
                            LibraryTab.FAVORITES -> FavoritesTabContent(
                                uiState = uiState,
                                albumArtLoader = albumArtLoader,
                                bottomListPaddingDp = effectiveBottomPad,
                                isEditMode = tabEditActive,
                                selectedKeys = selectedFavoriteKeys,
                                onToggleKey = { key ->
                                    if (key in selectedFavoriteKeys) selectedFavoriteKeys.remove(key)
                                    else selectedFavoriteKeys.add(key)
                                },
                                onLongPressKey = { key ->
                                    isEditMode = true
                                    if (key !in selectedFavoriteKeys) selectedFavoriteKeys.add(key)
                                },
                                onPlayTrack = onPlayTrackFromList,
                                onShufflePlay = onShufflePlayList,
                                onPlayAll = onPlayAllList,
                                onToggleTrackFavorite = onToggleTrackFavorite,
                                onPlayNext = onPlayNext,
                                onAddToQueue = onAddToQueue,
                                onAddToPlaylist = onAddToPlaylist,
                                onDeleteTrack = onDeleteTrack,
                                onShareTrack = onShareTrack,
                                onOpenAlbum = { albumId -> onOpenDetail(LibraryDetail.Album(albumId)) },
                                onOpenArtist = { artist -> onOpenDetail(LibraryDetail.Artist(artist)) },
                                onSetAs = onSetAs,
                                onShowTrackDetails = onShowTrackDetails,
                                onOpenDetail = onOpenDetail,
                            )

                            LibraryTab.PLAYLISTS -> PlaylistsTabContent(
                                smartPlaylists = uiState.smartPlaylists,
                                userPlaylists = uiState.userPlaylists,
                                albumArtLoader = albumArtLoader,
                                bottomListPaddingDp = effectiveBottomPad,
                                isEditMode = tabEditActive,
                                editProgressProvider = if (tab == currentTab) editProgressProvider else { { 0f } },
                                selectedPlaylistKeys = selectedPlaylistKeys,
                                onTogglePlaylistKey = { key ->
                                    if (key in selectedPlaylistKeys) selectedPlaylistKeys.remove(key)
                                    else selectedPlaylistKeys.add(key)
                                },
                                onLongPressPlaylistKey = { key ->
                                    isEditMode = true
                                    if (key !in selectedPlaylistKeys) selectedPlaylistKeys.add(key)
                                },
                                onCreatePlaylist = onCreatePlaylistClick,
                                onOpenPlaylist = { key -> onOpenDetail(LibraryDetail.Playlist(key)) },
                                onPlayPlaylist = { pl -> onPlayAllList(pl.tracks) },
                                onRenamePlaylist = onRenamePlaylistClick,
                                onDeletePlaylist = onDeletePlaylistClick,
                            )

                            LibraryTab.TRACKS -> TracksTabContent(
                                tracks = uiState.sortedTracks,
                                hasInitializedLibrary = uiState.hasInitializedLibrary,
                                isLoadingTracks = uiState.isLoadingTracks,
                                sortOrder = uiState.trackSortOrder,
                                currentTrackId = uiState.currentTrackId,
                                isPlaying = uiState.isPlaying,
                                favoriteTrackIds = uiState.favoriteTrackIds,
                                albumArtLoader = albumArtLoader,
                                bottomListPaddingDp = effectiveBottomPad,
                                isEditMode = tabEditActive,
                                editProgressProvider = if (tab == currentTab) editProgressProvider else { { 0f } },
                                selectedTrackIds = selectedTrackIds,
                                onToggleTrackId = { id ->
                                    if (id in selectedTrackIds) selectedTrackIds.remove(id)
                                    else selectedTrackIds.add(id)
                                },
                                onLongPressTrackId = { id ->
                                    isEditMode = true
                                    if (id !in selectedTrackIds) selectedTrackIds.add(id)
                                },
                                onSortChange = onTrackSortChange,
                                onTrackClick = { idx -> onPlayTrackFromList(uiState.sortedTracks, idx) },
                                onShufflePlay = { onShufflePlayList(uiState.sortedTracks) },
                                onPlayAll = { onPlayAllList(uiState.sortedTracks) },
                                onToggleTrackFavorite = onToggleTrackFavorite,
                                onPlayNext = onPlayNext,
                                onAddToQueue = onAddToQueue,
                                onAddToPlaylist = onAddToPlaylist,
                                onDeleteTrack = onDeleteTrack,
                                onShareTrack = onShareTrack,
                                onOpenAlbum = { albumId -> onOpenDetail(LibraryDetail.Album(albumId)) },
                                onOpenArtist = { artist -> onOpenDetail(LibraryDetail.Artist(artist)) },
                                onSetAs = onSetAs,
                                onShowTrackDetails = onShowTrackDetails,
                                onRefresh = onRefreshTracks,
                            )

                            LibraryTab.ALBUMS -> AlbumsTabContent(
                                albums = uiState.albums,
                                sortOrder = uiState.albumSortOrder,
                                albumArtLoader = albumArtLoader,
                                bottomListPaddingDp = effectiveBottomPad,
                                isEditMode = tabEditActive,
                                editProgressProvider = if (tab == currentTab) editProgressProvider else { { 0f } },
                                selectedAlbumIds = selectedAlbumIds,
                                onToggleAlbumId = { id ->
                                    if (id in selectedAlbumIds) selectedAlbumIds.remove(id)
                                    else selectedAlbumIds.add(id)
                                },
                                onLongPressAlbumId = { id ->
                                    isEditMode = true
                                    if (id !in selectedAlbumIds) selectedAlbumIds.add(id)
                                },
                                onSortChange = onAlbumSortChange,
                                onOpenAlbum = { albumId -> onOpenDetail(LibraryDetail.Album(albumId)) },
                            )

                            LibraryTab.ARTISTS -> ArtistsTabContent(
                                artists = uiState.artists,
                                albumArtLoader = albumArtLoader,
                                bottomListPaddingDp = effectiveBottomPad,
                                isEditMode = tabEditActive,
                                editProgressProvider = if (tab == currentTab) editProgressProvider else { { 0f } },
                                selectedArtistNames = selectedArtistNames,
                                onToggleArtistName = { name ->
                                    if (name in selectedArtistNames) selectedArtistNames.remove(name)
                                    else selectedArtistNames.add(name)
                                },
                                onLongPressArtistName = { name ->
                                    isEditMode = true
                                    if (name !in selectedArtistNames) selectedArtistNames.add(name)
                                },
                                onOpenArtist = { artistName -> onOpenDetail(LibraryDetail.Artist(artistName)) },
                            )

                            LibraryTab.FOLDERS -> FoldersTabContent(
                                folders = uiState.folders,
                                viewAsTree = uiState.settings.foldersAsTree,
                                albumArtLoader = albumArtLoader,
                                bottomListPaddingDp = effectiveBottomPad,
                                isEditMode = tabEditActive,
                                editProgressProvider = if (tab == currentTab) editProgressProvider else { { 0f } },
                                selectedFolderPaths = selectedFolderPaths,
                                onToggleFolderPath = { path ->
                                    if (path in selectedFolderPaths) selectedFolderPaths.remove(path)
                                    else selectedFolderPaths.add(path)
                                },
                                onLongPressFolderPath = { path ->
                                    isEditMode = true
                                    if (path !in selectedFolderPaths) selectedFolderPaths.add(path)
                                },
                                onOpenFolder = { folderPath -> onOpenDetail(LibraryDetail.Folder(folderPath)) },
                            )

                            LibraryTab.GENRES -> GroupListTabContent(
                                entries = uiState.genres.map { Triple(it.name, "${it.trackCount} ${if (it.trackCount == 1) "track" else "tracks"}", it.representativeTrack) },
                                emptyLabel = "No genres found",
                                albumArtLoader = albumArtLoader,
                                bottomListPaddingDp = effectiveBottomPad,
                                onOpenItem = { name -> onOpenDetail(LibraryDetail.Genre(name)) },
                            )

                            LibraryTab.COMPOSERS -> GroupListTabContent(
                                entries = uiState.composers.map { Triple(it.name, "${it.trackCount} ${if (it.trackCount == 1) "track" else "tracks"}", it.representativeTrack) },
                                emptyLabel = "No composers found",
                                albumArtLoader = albumArtLoader,
                                bottomListPaddingDp = effectiveBottomPad,
                                onOpenItem = { name -> onOpenDetail(LibraryDetail.Composer(name)) },
                            )
                        }
                    }
                }

                // Close Column inside outer Box so OneUiEditActionBar glides smoothly OVER the bottom edge
                // without shrinking/jumping the list container!
            }
        }
        }

        // Smooth bottom Edit action bar overlay (stays visible behind Delete / Rename dialogs!)
        if (showEditChrome) {
            val hasAny = editSelectedCount > 0
            val editActions = buildList {
                add(
                    OneUiEditAction(
                        icon = SamsungIcons.Play,
                        label = "Play",
                        enabled = hasAny,
                        onClick = {
                            val tracks = resolveSelectedTracks()
                            if (tracks.isNotEmpty()) onPlayAllList(tracks)
                            clearSelectionAndExit()
                        },
                    ),
                )
                add(
                    OneUiEditAction(
                        icon = SamsungIcons.Plus,
                        label = "Add",
                        enabled = hasAny,
                        onClick = {
                            val tracks = resolveSelectedTracks()
                            if (tracks.isNotEmpty()) onAddTracksToPlaylist(tracks)
                            clearSelectionAndExit()
                        },
                    ),
                )
                add(
                    OneUiEditAction(
                        icon = SamsungIcons.Share,
                        label = "Share",
                        enabled = hasAny,
                        onClick = {
                            val tracks = resolveSelectedTracks()
                            if (tracks.isNotEmpty()) onShareTracks(tracks)
                            clearSelectionAndExit()
                        },
                    ),
                )
                when (currentTab) {
                    LibraryTab.FAVORITES -> add(
                        OneUiEditAction(
                            icon = SamsungIcons.RemoveCircle,
                            label = "Remove",
                            enabled = hasAny,
                            onClick = {
                                val s = selectedFavoriteKeys.toSet()
                                val tIds = if ("fav_tracks" in s) favTracksAll.map { it.id }.toSet() else emptySet()
                                val aIds = favAlbumsAll.filter { "album_${it.albumId}" in s }.map { it.albumId }.toSet()
                                val arNames = favArtistsAll.filter { "artist_${it.name}" in s }.map { it.name }.toSet()
                                val fPaths = favFoldersAll.filter { "folder_${it.path}" in s }.map { it.path }.toSet()
                                onRemoveMultipleFavorites(tIds, aIds, arNames, fPaths)
                                clearSelectionAndExit()
                            },
                        ),
                    )
                    LibraryTab.PLAYLISTS -> {
                        add(
                            OneUiEditAction(
                                icon = SamsungIcons.Trash,
                                label = "Delete",
                                enabled = hasAny,
                                onClick = {
                                    val keySet = selectedPlaylistKeys.toSet()
                                    val pls = uiState.userPlaylists.filter { it.key in keySet }
                                    // Keep Edit mode + bottom bar visible behind confirmation dialog!
                                    if (pls.isNotEmpty()) onDeletePlaylistsRequest(pls)
                                },
                            ),
                        )
                        add(
                            OneUiEditAction(
                                icon = SamsungIcons.Edit,
                                label = "Rename",
                                enabled = selectedPlaylistKeys.size == 1,
                                onClick = {
                                    val target = uiState.userPlaylists.firstOrNull {
                                        it.key == selectedPlaylistKeys.firstOrNull()
                                    }
                                    // Keep Edit mode + bottom bar visible behind Rename dialog!
                                    target?.let(onRenamePlaylistClick)
                                },
                            ),
                        )
                    }
                    else -> add(
                        OneUiEditAction(
                            icon = SamsungIcons.Trash,
                            label = "Delete",
                            enabled = hasAny,
                            onClick = {
                                val tracks = resolveSelectedTracks()
                                // Keep Edit mode + 4 bottom options visible behind Delete dialog!
                                if (tracks.isNotEmpty()) onDeleteTracks(tracks)
                            },
                        ),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = editProgressProvider()
                        alpha = p
                        translationY = (1f - p) * size.height * 0.65f
                    },
            ) {
                OneUiEditActionBar(actions = editActions)
            }
        }
    }
}

@Composable
private fun FavoritesTabContent(
    uiState: PlayerUiState,
    albumArtLoader: AlbumArtLoader,
    bottomListPaddingDp: Int,
    isEditMode: Boolean,
    selectedKeys: List<String>,
    onToggleKey: (String) -> Unit,
    onLongPressKey: (String) -> Unit,
    onPlayTrack: (List<Track>, Int) -> Unit,
    onShufflePlay: (List<Track>) -> Unit,
    onPlayAll: (List<Track>) -> Unit,
    onToggleTrackFavorite: (Long) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onDeleteTrack: (Track) -> Unit,
    onShareTrack: (Track) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (String) -> Unit,
    onSetAs: (Track) -> Unit,
    onShowTrackDetails: (Track) -> Unit,
    onOpenDetail: (LibraryDetail) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val favTracks = remember(uiState.sortedTracks, uiState.favorites.trackIds) {
        uiState.sortedTracks.filter { it.id in uiState.favorites.trackIds }
    }
    val favAlbums = remember(uiState.albums, uiState.favorites.albumIds) {
        uiState.albums.filter { it.albumId in uiState.favorites.albumIds }
    }
    val favArtists = remember(uiState.artists, uiState.favorites.artistNames) {
        uiState.artists.filter { it.name in uiState.favorites.artistNames }
    }
    val favFolders = remember(uiState.folders, uiState.favorites.folderPaths) {
        uiState.folders.filter { it.path in uiState.favorites.folderPaths }
    }

    val isEmpty = favTracks.isEmpty() && favAlbums.isEmpty() && favArtists.isEmpty() && favFolders.isEmpty()
    if (isEmpty) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 40.dp, end = 40.dp, top = 24.dp, bottom = 140.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "No favorites",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Tap the heart icon next to your favorite tracks, albums, artists, and folders, and they'll appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    // Samsung Music 16.2.46.0 Favorites grid: 2-column square art cards with dark scrim,
    // centered white category/title inside each card, and centered track count below.
    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()
    val showScrollTop = rememberShowScrollToTop(
        isScrollInProgress = gridState.isScrollInProgress,
        canScrollBackward = gridState.canScrollBackward,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 10.dp,
                end = 10.dp,
                top = 18.dp,
                bottom = bottomListPaddingDp.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (favTracks.isNotEmpty()) {
                item(key = "fav_tracks_card", contentType = "fav_card") {
                    FavoriteGridCard(
                        categoryLabel = null,
                        title = "Favorite tracks",
                        trackCount = favTracks.size,
                        representativeTrack = favTracks.first(),
                        albumArtLoader = albumArtLoader,
                        isEditMode = isEditMode,
                        isChecked = "fav_tracks" in selectedKeys,
                        onClick = {
                            if (isEditMode) onToggleKey("fav_tracks")
                            else onOpenDetail(LibraryDetail.Favorites)
                        },
                        onLongClick = { onLongPressKey("fav_tracks") },
                    )
                }
            }
            items(
                items = favAlbums,
                key = { "fav_album_${it.albumId}" },
                contentType = { "fav_card" },
            ) { album ->
                val key = "album_${album.albumId}"
                FavoriteGridCard(
                    categoryLabel = "Albums",
                    title = album.name,
                    trackCount = album.trackCount,
                    representativeTrack = album.representativeTrack,
                    albumArtLoader = albumArtLoader,
                    isEditMode = isEditMode,
                    isChecked = key in selectedKeys,
                    onClick = {
                        if (isEditMode) onToggleKey(key)
                        else onOpenDetail(LibraryDetail.Album(album.albumId))
                    },
                    onLongClick = { onLongPressKey(key) },
                )
            }
            items(
                items = favArtists,
                key = { "fav_artist_${it.name}" },
                contentType = { "fav_card" },
            ) { artist ->
                val key = "artist_${artist.name}"
                FavoriteGridCard(
                    categoryLabel = "Artists",
                    title = artist.name,
                    trackCount = artist.trackCount,
                    representativeTrack = artist.representativeTrack,
                    albumArtLoader = albumArtLoader,
                    isEditMode = isEditMode,
                    isChecked = key in selectedKeys,
                    onClick = {
                        if (isEditMode) onToggleKey(key)
                        else onOpenDetail(LibraryDetail.Artist(artist.name))
                    },
                    onLongClick = { onLongPressKey(key) },
                )
            }
            items(
                items = favFolders,
                key = { "fav_folder_${it.path}" },
                contentType = { "fav_card" },
            ) { folder ->
                val key = "folder_${folder.path}"
                FavoriteGridCard(
                    categoryLabel = "Folders",
                    title = folder.name,
                    trackCount = folder.trackCount,
                    representativeTrack = folder.representativeTrack,
                    albumArtLoader = albumArtLoader,
                    isEditMode = isEditMode,
                    isChecked = key in selectedKeys,
                    onClick = {
                        if (isEditMode) onToggleKey(key)
                        else onOpenDetail(LibraryDetail.Folder(folder.path))
                    },
                    onLongClick = { onLongPressKey(key) },
                )
            }
        }

        ScrollToTopButton(
            visible = showScrollTop,
            onClick = { coroutineScope.launch { gridState.animateScrollToItem(0) } },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = (bottomListPaddingDp + 6).dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteGridCard(
    categoryLabel: String?,
    title: String,
    trackCount: Int,
    representativeTrack: Track,
    albumArtLoader: AlbumArtLoader,
    isEditMode: Boolean,
    isChecked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val artwork = rememberTrackArtwork(
        track = representativeTrack,
        sizePx = 320,
        albumArtLoader = albumArtLoader,
    )
    val countText = if (trackCount == 1) "1 track" else "$trackCount tracks"

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            TrackArtwork(
                artwork = artwork,
                shape = RoundedCornerShape(18.dp),
                showBorder = true,
                iconSize = 44.dp,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f)),
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = isEditMode,
                enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.7f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.7f, animationSpec = tween(140)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
            ) {
                OneUiCardCheckBadge(checked = isChecked)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 12.dp),
            ) {
                if (categoryLabel != null) {
                    Text(
                        text = categoryLabel,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                }
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = countText,
            fontSize = 13.sp,
            color = palette.textPrimary,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Samsung Music 16.2.46.0 Playlists tab:
 * - Horizontal smart playlists carousel (Recently added, Most played, Recently played)
 * - User playlists list (with Play/Rename/Delete menu) or exact One UI empty state
 */
@Composable
private fun PlaylistsTabContent(
    smartPlaylists: List<PlaylistItem>,
    userPlaylists: List<PlaylistItem>,
    albumArtLoader: AlbumArtLoader,
    bottomListPaddingDp: Int,
    isEditMode: Boolean,
    editProgressProvider: () -> Float,
    selectedPlaylistKeys: List<String>,
    onTogglePlaylistKey: (String) -> Unit,
    onLongPressPlaylistKey: (String) -> Unit,
    onCreatePlaylist: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onPlayPlaylist: (PlaylistItem) -> Unit,
    onRenamePlaylist: (PlaylistItem) -> Unit,
    onDeletePlaylist: (PlaylistItem) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showScrollTop = rememberShowScrollToTop(
        isScrollInProgress = listState.isScrollInProgress,
        canScrollBackward = listState.canScrollBackward,
    )
    var sortAsc by remember { mutableStateOf(true) }
    val sortedUserPlaylists = remember(userPlaylists, sortAsc) {
        if (sortAsc) userPlaylists.sortedBy { it.name.lowercase() }
        else userPlaylists.sortedByDescending { it.name.lowercase() }
    }
    val showIndexRail = !isEditMode && sortedUserPlaylists.isNotEmpty()
    val letterIndex = remember(sortedUserPlaylists) {
        LibraryGrouper.buildAlphabetIndex(sortedUserPlaylists.map { it.name })
    }
    Column(modifier = Modifier.fillMaxSize()) {
        // Exact Samsung Music 16.2.46.0 "↓≡ Name" sort header on Playlists tab
        ListActionHeader(
            sortLabel = "Name",
            sortOptions = listOf(true to "Name (A–Z)", false to "Name (Z–A)"),
            selectedSort = sortAsc,
            onSelectSort = if (isEditMode) null else { v -> sortAsc = v },
            showPlayButtons = false,
            hasItems = sortedUserPlaylists.isNotEmpty(),
            onShufflePlay = {},
            onPlayAll = {},
            modifier = Modifier.graphicsLayer { alpha = 1f - 0.70f * editProgressProvider() },
        )
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = bottomListPaddingDp.dp),
            ) {
                if (smartPlaylists.isNotEmpty()) {
                    item(key = "smart_playlists_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(smartPlaylists, key = { it.key }) { pl ->
                                SmartPlaylistCard(
                                    playlist = pl,
                                    albumArtLoader = albumArtLoader,
                                    onClick = { onOpenPlaylist(pl.key) },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(22.dp))
                    }
                }

                if (sortedUserPlaylists.isEmpty()) {
                    item(key = "playlists_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 40.dp, vertical = 140.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Create some playlists, and they'll appear here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = sortedUserPlaylists,
                        key = { _, pl -> pl.key },
                    ) { idx, pl ->
                        UserPlaylistRow(
                            playlist = pl,
                            albumArtLoader = albumArtLoader,
                            isEditMode = isEditMode,
                            editProgressProvider = editProgressProvider,
                            isChecked = pl.key in selectedPlaylistKeys,
                            showDivider = idx != sortedUserPlaylists.lastIndex,
                            trailingPaddingDp = if (showIndexRail) 32 else 22,
                            onClick = {
                                if (isEditMode) onTogglePlaylistKey(pl.key)
                                else onOpenPlaylist(pl.key)
                            },
                            onLongClick = { onLongPressPlaylistKey(pl.key) },
                        )
                    }
                }
            }

            if (showIndexRail) {
                val baseOffset = if (smartPlaylists.isNotEmpty()) 1 else 0
                val topClearanceDp = if (smartPlaylists.isNotEmpty()) 198.dp else 4.dp
                AlphabetIndexRail(
                    letterToIndex = letterIndex,
                    onSelectIndex = { target ->
                        coroutineScope.launch { listState.scrollToItem(baseOffset + target) }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            top = topClearanceDp,
                            bottom = (bottomListPaddingDp - 12).coerceAtLeast(12).dp,
                        ),
                )
            }

            ScrollToTopButton(
                visible = showScrollTop,
                onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = (bottomListPaddingDp + 6).dp),
            )
        }
    }
}

@Composable
private fun SmartPlaylistCard(
    playlist: PlaylistItem,
    albumArtLoader: AlbumArtLoader,
    onClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val artwork = rememberTrackArtwork(
        track = playlist.representativeTrack,
        sizePx = 320,
        albumArtLoader = albumArtLoader,
    )
    Column(
        modifier = Modifier
            .width(138.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TrackArtwork(
            artwork = artwork,
            shape = RoundedCornerShape(16.dp),
            showBorder = true,
            iconSize = 42.dp,
            placeholderBg = if (palette.isDark) androidx.compose.ui.graphics.Color(0xFF28282E)
            else androidx.compose.ui.graphics.Color(0xFFE1E1E5),
            placeholderIconTint = androidx.compose.ui.graphics.Color.White,
            modifier = Modifier.size(138.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        val countText = when (playlist.trackCount) {
            0 -> "No tracks"
            1 -> "1 track"
            else -> "${playlist.trackCount} tracks"
        }
        Text(
            text = countText,
            fontSize = 11.sp,
            color = palette.textSecondary,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UserPlaylistRow(
    playlist: PlaylistItem,
    albumArtLoader: AlbumArtLoader,
    isEditMode: Boolean,
    editProgressProvider: () -> Float,
    isChecked: Boolean,
    showDivider: Boolean,
    trailingPaddingDp: Int = 22,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val density = LocalDensity.current
    val editShiftPx = remember(density) { with(density) { 38.dp.toPx() } }
    val artwork = rememberPlaylistArtwork(
        playlistKey = playlist.key,
        representativeTrack = playlist.representativeTrack,
        sizePx = 128,
        albumArtLoader = albumArtLoader,
    )
    val countText = when (playlist.trackCount) {
        0 -> "0 tracks"
        1 -> "1 track"
        else -> "${playlist.trackCount} tracks"
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(start = 18.dp, end = trailingPaddingDp.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .graphicsLayer {
                        val p = editProgressProvider()
                        alpha = p
                        val s = 0.72f + 0.28f * p
                        scaleX = s
                        scaleY = s
                        translationX = (p - 1f) * 14f
                    },
            ) {
                OneUiCheckCircle(
                    checked = isChecked,
                    accentColor = palette.accentBlue,
                    uncheckedBorderColor = palette.textSecondary.copy(alpha = 0.7f),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationX = editProgressProvider() * editShiftPx },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackArtwork(
                    artwork = artwork,
                    shape = RoundedCornerShape(12.dp),
                    showBorder = true,
                    iconSize = 22.dp,
                    modifier = Modifier.size(48.dp),
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = countText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = palette.divider,
                thickness = 0.6.dp,
                modifier = Modifier.padding(start = 82.dp, end = 22.dp),
            )
        }
    }
}

@Composable
private fun TracksTabContent(
    tracks: List<Track>,
    hasInitializedLibrary: Boolean,
    isLoadingTracks: Boolean,
    sortOrder: TrackSortOrder,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteTrackIds: Set<Long>,
    albumArtLoader: AlbumArtLoader,
    bottomListPaddingDp: Int,
    isEditMode: Boolean,
    editProgressProvider: () -> Float,
    selectedTrackIds: List<Long>,
    onToggleTrackId: (Long) -> Unit,
    onLongPressTrackId: (Long) -> Unit,
    onSortChange: (TrackSortOrder) -> Unit,
    onTrackClick: (Int) -> Unit,
    onShufflePlay: () -> Unit,
    onPlayAll: () -> Unit,
    onToggleTrackFavorite: (Long) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onDeleteTrack: (Track) -> Unit,
    onShareTrack: (Track) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (String) -> Unit,
    onSetAs: (Track) -> Unit,
    onShowTrackDetails: (Track) -> Unit,
    onRefresh: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showIndexRail = tracks.size >= 10 && sortOrder != TrackSortOrder.DATE_ADDED

    val letterIndex = remember(tracks, sortOrder, showIndexRail) {
        if (!showIndexRail) {
            emptyMap()
        } else {
            val labels = tracks.map {
                if (sortOrder == TrackSortOrder.ARTIST) it.artist else it.title
            }
            LibraryGrouper.buildAlphabetIndex(labels)
        }
    }

    val sortOptions = remember {
        TrackSortOrder.entries.map { it to it.label }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = 1f - 0.65f * editProgressProvider() },
        ) {
            ListActionHeader(
                sortLabel = sortOrder.label,
                sortOptions = sortOptions,
                selectedSort = sortOrder,
                onSelectSort = if (isEditMode) null else onSortChange,
                showPlayButtons = true,
                hasItems = tracks.isNotEmpty(),
                onShufflePlay = onShufflePlay,
                onPlayAll = onPlayAll,
            )
            if (isEditMode) {
                Box(modifier = Modifier.matchParentSize().clickable(interactionSource = null, indication = null, onClick = {}))
            }
        }

        if (tracks.isEmpty()) {
            if (hasInitializedLibrary && !isLoadingTracks) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No music tracks found on this device.", color = palette.textPrimary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = onRefresh) {
                            Text("Scan Again")
                        }
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomListPaddingDp.dp),
                ) {
                    itemsIndexed(
                        items = tracks,
                        key = { _, track -> track.id },
                        contentType = { _, _ -> "track_row" },
                    ) { index, track ->
                        LibraryTrackRow(
                            track = track,
                            isSelected = track.id == currentTrackId,
                            isPlaying = track.id == currentTrackId && isPlaying,
                            isFavorite = track.id in favoriteTrackIds,
                            albumArtLoader = albumArtLoader,
                            isEditMode = isEditMode,
                            editProgressProvider = editProgressProvider,
                            isChecked = track.id in selectedTrackIds,
                            onClick = {
                                if (isEditMode) onToggleTrackId(track.id)
                                else onTrackClick(index)
                            },
                            onLongClick = { onLongPressTrackId(track.id) },
                            onToggleFavorite = { onToggleTrackFavorite(track.id) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onDeleteTrack = { onDeleteTrack(track) },
                            onShareTrack = { onShareTrack(track) },
                            onOpenAlbum = { onOpenAlbum(track.albumId) },
                            onOpenArtist = { onOpenArtist(track.artist) },
                            onSetAs = { onSetAs(track) },
                            onShowDetails = { onShowTrackDetails(track) },
                            showDivider = index != tracks.lastIndex,
                            trailingReserveWidthDp = if (showIndexRail) 30 else 12,
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(180, easing = FastOutSlowInEasing),
                                fadeOutSpec = tween(160, easing = FastOutSlowInEasing),
                                placementSpec = tween(240, easing = FastOutSlowInEasing),
                            ),
                        )
                    }
                }

                if (showIndexRail) {
                    AlphabetIndexRail(
                        letterToIndex = letterIndex,
                        onSelectIndex = { target ->
                            coroutineScope.launch { listState.scrollToItem(target) }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(bottom = (bottomListPaddingDp - 12).coerceAtLeast(12).dp),
                    )
                }

                ScrollToTopButton(
                    visible = rememberShowScrollToTop(
                        isScrollInProgress = listState.isScrollInProgress,
                        canScrollBackward = listState.canScrollBackward,
                    ),
                    onClick = { coroutineScope.launch { listState.scrollToItem(0) } },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = (bottomListPaddingDp + 6).dp),
                )
            }
        }
    }
}

@Composable
private fun AlbumsTabContent(
    albums: List<AlbumItem>,
    sortOrder: AlbumSortOrder,
    albumArtLoader: AlbumArtLoader,
    bottomListPaddingDp: Int,
    isEditMode: Boolean,
    editProgressProvider: () -> Float,
    selectedAlbumIds: List<Long>,
    onToggleAlbumId: (Long) -> Unit,
    onLongPressAlbumId: (Long) -> Unit,
    onSortChange: (AlbumSortOrder) -> Unit,
    onOpenAlbum: (Long) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val sortOptions = remember { AlbumSortOrder.entries.map { it to it.label } }
    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()
    val showScrollTop = rememberShowScrollToTop(
        isScrollInProgress = gridState.isScrollInProgress,
        canScrollBackward = gridState.canScrollBackward,
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = 1f - 0.65f * editProgressProvider() },
        ) {
            ListActionHeader(
                sortLabel = sortOrder.label,
                sortOptions = sortOptions,
                selectedSort = sortOrder,
                onSelectSort = if (isEditMode) null else onSortChange,
                showPlayButtons = false,
                hasItems = albums.isNotEmpty(),
                onShufflePlay = {},
                onPlayAll = {},
            )
            if (isEditMode) {
                Box(modifier = Modifier.matchParentSize().clickable(interactionSource = null, indication = null, onClick = {}))
            }
        }

        if (albums.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No albums found", color = palette.textSecondary)
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(
                        start = 10.dp,
                        end = 10.dp,
                        top = 4.dp,
                        bottom = bottomListPaddingDp.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(
                        items = albums,
                        key = { it.albumId },
                        contentType = { "album_card" },
                    ) { album ->
                        AlbumGridCard(
                            album = album,
                            albumArtLoader = albumArtLoader,
                            isEditMode = isEditMode,
                            isChecked = album.albumId in selectedAlbumIds,
                            onClick = {
                                if (isEditMode) onToggleAlbumId(album.albumId)
                                else onOpenAlbum(album.albumId)
                            },
                            onLongClick = { onLongPressAlbumId(album.albumId) },
                        )
                    }
                }

                VerticalGridFastScrollbar(
                    gridState = gridState,
                    totalItems = albums.size,
                    columns = 2,
                    bottomPaddingDp = bottomListPaddingDp,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )

                ScrollToTopButton(
                    visible = showScrollTop,
                    onClick = { coroutineScope.launch { gridState.scrollToItem(0) } },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = (bottomListPaddingDp + 6).dp),
                )
            }
        }
    }
}

@Composable
private fun ArtistsTabContent(
    artists: List<ArtistItem>,
    albumArtLoader: AlbumArtLoader,
    bottomListPaddingDp: Int,
    isEditMode: Boolean,
    editProgressProvider: () -> Float,
    selectedArtistNames: List<String>,
    onToggleArtistName: (String) -> Unit,
    onLongPressArtistName: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showIndexRail = artists.size >= 10
    val letterIndex = remember(artists, showIndexRail) {
        if (!showIndexRail) emptyMap() else LibraryGrouper.buildAlphabetIndex(artists.map { it.name })
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = 1f - 0.65f * editProgressProvider() },
        ) {
            ListActionHeader<Unit>(
                sortLabel = "Name",
                sortOptions = emptyList(),
                selectedSort = null,
                onSelectSort = null,
                showPlayButtons = false,
                hasItems = artists.isNotEmpty(),
                onShufflePlay = {},
                onPlayAll = {},
            )
        }

        if (artists.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No artists found", color = palette.textSecondary)
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomListPaddingDp.dp),
                ) {
                    items(
                        items = artists,
                        key = { it.name },
                        contentType = { "artist_row" },
                    ) { artist ->
                        ArtistRow(
                            artist = artist,
                            albumArtLoader = albumArtLoader,
                            trailingPaddingDp = if (showIndexRail) 34 else 18,
                            isEditMode = isEditMode,
                            editProgressProvider = editProgressProvider,
                            isChecked = artist.name in selectedArtistNames,
                            onClick = {
                                if (isEditMode) onToggleArtistName(artist.name)
                                else onOpenArtist(artist.name)
                            },
                            onLongClick = { onLongPressArtistName(artist.name) },
                        )
                    }
                }

                if (showIndexRail) {
                    AlphabetIndexRail(
                        letterToIndex = letterIndex,
                        onSelectIndex = { target ->
                            coroutineScope.launch { listState.scrollToItem(target) }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(bottom = (bottomListPaddingDp - 12).coerceAtLeast(12).dp),
                    )
                }

                ScrollToTopButton(
                    visible = rememberShowScrollToTop(
                        isScrollInProgress = listState.isScrollInProgress,
                        canScrollBackward = listState.canScrollBackward,
                    ),
                    onClick = { coroutineScope.launch { listState.scrollToItem(0) } },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = (bottomListPaddingDp + 6).dp),
                )
            }
        }
    }
}

@Composable
private fun GroupListTabContent(
    entries: List<Triple<String, String, Track>>,
    emptyLabel: String,
    albumArtLoader: AlbumArtLoader,
    bottomListPaddingDp: Int,
    onOpenItem: (String) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val letterIndex = remember(entries) {
        LibraryGrouper.buildAlphabetIndex(entries.map { it.first })
    }
    Column(modifier = Modifier.fillMaxSize()) {
        ListActionHeader<Unit>(
            sortLabel = "Name",
            sortOptions = emptyList(),
            selectedSort = null,
            onSelectSort = null,
            showPlayButtons = false,
            hasItems = entries.isNotEmpty(),
            onShufflePlay = {},
            onPlayAll = {},
        )
        if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(emptyLabel, color = palette.textSecondary)
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomListPaddingDp.dp),
                ) {
                    itemsIndexed(
                        items = entries,
                        key = { _, e -> e.first },
                    ) { idx, (name, subtitle, repTrack) ->
                        val artwork = rememberTrackArtwork(
                            track = repTrack,
                            sizePx = 128,
                            albumArtLoader = albumArtLoader,
                        )
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenItem(name) }
                                    .padding(start = 18.dp, end = 34.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TrackArtwork(
                                    artwork = artwork,
                                    shape = RoundedCornerShape(12.dp),
                                    showBorder = true,
                                    iconSize = 22.dp,
                                    modifier = Modifier.size(48.dp),
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                    )
                                }
                            }
                            if (idx != entries.lastIndex) {
                                HorizontalDivider(
                                    color = palette.divider,
                                    thickness = 0.6.dp,
                                    modifier = Modifier.padding(start = 82.dp, end = 34.dp),
                                )
                            }
                        }
                    }
                }
                AlphabetIndexRail(
                    letterToIndex = letterIndex,
                    onSelectIndex = { target ->
                        coroutineScope.launch { listState.scrollToItem(target) }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(bottom = (bottomListPaddingDp - 12).coerceAtLeast(12).dp),
                )
            }
        }
    }
}

@Composable
private fun FoldersTabContent(
    folders: List<FolderItem>,
    viewAsTree: Boolean,
    albumArtLoader: AlbumArtLoader,
    bottomListPaddingDp: Int,
    isEditMode: Boolean,
    editProgressProvider: () -> Float,
    selectedFolderPaths: List<String>,
    onToggleFolderPath: (String) -> Unit,
    onLongPressFolderPath: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Hierarchical directory state for "View as tree" mode
    val rootDir = remember(folders) {
        if (folders.isEmpty()) "" else {
            val splitPaths = folders.map { it.path.trimEnd('/').split('/').filter(String::isNotEmpty) }
            val minLen = splitPaths.minOf { it.size }
            var common = 0
            while (common < minLen - 1 && splitPaths.all { it[common] == splitPaths[0][common] }) {
                common++
            }
            if (common == 0) "/" else "/" + splitPaths[0].take(common).joinToString("/")
        }
    }
    var currentDir by remember(viewAsTree, rootDir) { mutableStateOf(rootDir) }
    val showIndexRail = !viewAsTree && folders.isNotEmpty()
    val letterIndex = remember(folders, showIndexRail) {
        if (!showIndexRail) emptyMap() else LibraryGrouper.buildAlphabetIndex(folders.map { it.name })
    }

    // Build immediate child entries when viewing as directory tree
    val treeSubDirs = remember(folders, currentDir, viewAsTree) {
        if (!viewAsTree) emptyList() else {
            val prefix = currentDir.trimEnd('/') + "/"
            folders.mapNotNull { folder ->
                if (!folder.path.startsWith(prefix)) return@mapNotNull null
                val rel = folder.path.removePrefix(prefix)
                val slash = rel.indexOf('/')
                if (slash < 0) null else rel.substring(0, slash)
            }.distinct().sortedBy { it.lowercase() }.map { name ->
                val full = currentDir.trimEnd('/') + "/" + name
                val subFolders = folders.filter { it.path == full || it.path.startsWith("$full/") }
                Triple(full, name, subFolders)
            }
        }
    }
    val treeDirectFolders = remember(folders, currentDir, viewAsTree, treeSubDirs) {
        if (!viewAsTree) emptyList() else {
            val subPaths = treeSubDirs.map { it.first }.toSet()
            val prefix = currentDir.trimEnd('/') + "/"
            folders.filter { folder ->
                folder.path !in subPaths &&
                    (folder.path == currentDir || (folder.path.startsWith(prefix) && '/' !in folder.path.removePrefix(prefix)))
            }
        }
    }
    val canGoUp = viewAsTree && currentDir != rootDir && currentDir.length > rootDir.length

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = 1f - 0.65f * editProgressProvider() },
        ) {
            if (viewAsTree) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (canGoUp) {
                        IconButton(
                            onClick = {
                                val parent = currentDir.trimEnd('/').substringBeforeLast('/', "/")
                                currentDir = if (parent.length < rootDir.length) rootDir else parent
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = SamsungIcons.Back,
                                contentDescription = "Up folder",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = currentDir.replace("/storage/emulated/0", "/Internal storage"),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                ListActionHeader<Unit>(
                    sortLabel = "Name",
                    sortOptions = emptyList(),
                    selectedSort = null,
                    onSelectSort = null,
                    showPlayButtons = false,
                    hasItems = folders.isNotEmpty(),
                    onShufflePlay = {},
                    onPlayAll = {},
                )
            }
        }

        if (folders.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No folders found", color = palette.textSecondary)
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomListPaddingDp.dp),
                ) {
                    if (viewAsTree) {
                        items(
                            items = treeSubDirs,
                            key = { "tree_dir_${it.first}" },
                        ) { (dirPath, dirName, subFolders) ->
                            val trackCount = subFolders.sumOf { it.trackCount }
                            val rep = subFolders.first().representativeTrack
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { currentDir = dirPath }
                                    .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FolderArtworkThumbnail(track = rep, albumArtLoader = albumArtLoader)
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dirName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${subFolders.size} folders | $trackCount tracks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                    )
                                }
                            }
                        }
                        items(
                            items = treeDirectFolders,
                            key = { "tree_leaf_${it.path}" },
                            contentType = { "folder_row" },
                        ) { folder ->
                            FolderRow(
                                folder = folder,
                                albumArtLoader = albumArtLoader,
                                trailingPaddingDp = 18,
                                isEditMode = isEditMode,
                                editProgressProvider = editProgressProvider,
                                isChecked = folder.path in selectedFolderPaths,
                                onClick = {
                                    if (isEditMode) onToggleFolderPath(folder.path)
                                    else onOpenFolder(folder.path)
                                },
                                onLongClick = { onLongPressFolderPath(folder.path) },
                            )
                        }
                    } else {
                        items(
                            items = folders,
                            key = { it.path },
                            contentType = { "folder_row" },
                        ) { folder ->
                            FolderRow(
                                folder = folder,
                                albumArtLoader = albumArtLoader,
                                trailingPaddingDp = if (showIndexRail) 34 else 18,
                                isEditMode = isEditMode,
                                editProgressProvider = editProgressProvider,
                                isChecked = folder.path in selectedFolderPaths,
                                onClick = {
                                    if (isEditMode) onToggleFolderPath(folder.path)
                                    else onOpenFolder(folder.path)
                                },
                                onLongClick = { onLongPressFolderPath(folder.path) },
                            )
                        }
                    }
                }

                if (showIndexRail) {
                    AlphabetIndexRail(
                        letterToIndex = letterIndex,
                        onSelectIndex = { target ->
                            coroutineScope.launch { listState.scrollToItem(target) }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(bottom = (bottomListPaddingDp - 12).coerceAtLeast(12).dp),
                    )
                }

                ScrollToTopButton(
                    visible = rememberShowScrollToTop(
                        isScrollInProgress = listState.isScrollInProgress,
                        canScrollBackward = listState.canScrollBackward,
                    ),
                    onClick = { coroutineScope.launch { listState.scrollToItem(0) } },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = (bottomListPaddingDp + 6).dp),
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val palette = LocalSamsungPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = palette.textSecondary,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
    )
}

@Composable
private fun ArtistRow(
    artist: ArtistItem,
    albumArtLoader: AlbumArtLoader,
    trailingPaddingDp: Int,
    isEditMode: Boolean,
    editProgressProvider: () -> Float,
    isChecked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val albumsLabel = if (artist.albumCount == 1) "1 album" else "${artist.albumCount} albums"
    val tracksLabel = if (artist.trackCount == 1) "1 track" else "${artist.trackCount} tracks"
    ArtistOrAlbumRow(
        title = artist.name,
        subtitle = "$albumsLabel | $tracksLabel",
        track = artist.representativeTrack,
        albumArtLoader = albumArtLoader,
        trailingPaddingDp = trailingPaddingDp,
        isEditMode = isEditMode,
        editProgressProvider = editProgressProvider,
        isChecked = isChecked,
        onClick = onClick,
        onLongClick = onLongClick,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArtistOrAlbumRow(
    title: String,
    subtitle: String,
    track: Track,
    albumArtLoader: AlbumArtLoader,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    isEditMode: Boolean = false,
    editProgressProvider: (() -> Float)? = null,
    isChecked: Boolean = false,
    trailingPaddingDp: Int = 18,
    showDivider: Boolean = true,
) {
    val palette = LocalSamsungPalette.current
    val density = LocalDensity.current
    val editShiftPx = remember(density) { with(density) { 38.dp.toPx() } }
    val progressFn: () -> Float = editProgressProvider ?: { if (isEditMode) 1f else 0f }
    val artwork = rememberTrackArtwork(track = track, sizePx = 128, albumArtLoader = albumArtLoader)
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(start = 18.dp, end = trailingPaddingDp.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .graphicsLayer {
                        val p = progressFn()
                        alpha = p
                        val s = 0.72f + 0.28f * p
                        scaleX = s
                        scaleY = s
                        translationX = (p - 1f) * 14f
                    },
            ) {
                OneUiCheckCircle(
                    checked = isChecked,
                    accentColor = palette.accentBlue,
                    uncheckedBorderColor = palette.textSecondary.copy(alpha = 0.7f),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationX = progressFn() * editShiftPx },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackArtwork(
                    artwork = artwork,
                    shape = RoundedCornerShape(10.dp),
                    showBorder = true,
                    iconSize = 22.dp,
                    modifier = Modifier.size(48.dp),
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = palette.divider,
                thickness = 0.6.dp,
                modifier = Modifier.padding(start = 82.dp, end = trailingPaddingDp.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderRow(
    folder: FolderItem,
    albumArtLoader: AlbumArtLoader,
    trailingPaddingDp: Int,
    isEditMode: Boolean,
    editProgressProvider: () -> Float,
    isChecked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val density = LocalDensity.current
    val editShiftPx = remember(density) { with(density) { 38.dp.toPx() } }
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(start = 18.dp, end = trailingPaddingDp.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .graphicsLayer {
                        val p = editProgressProvider()
                        alpha = p
                        val s = 0.72f + 0.28f * p
                        scaleX = s
                        scaleY = s
                        translationX = (p - 1f) * 14f
                    },
            ) {
                OneUiCheckCircle(
                    checked = isChecked,
                    accentColor = palette.accentBlue,
                    uncheckedBorderColor = palette.textSecondary.copy(alpha = 0.7f),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationX = editProgressProvider() * editShiftPx },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FolderArtworkThumbnail(
                    track = folder.representativeTrack,
                    albumArtLoader = albumArtLoader,
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = folder.displayPath,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        HorizontalDivider(
            color = palette.divider,
            thickness = 0.6.dp,
            modifier = Modifier.padding(start = 82.dp, end = trailingPaddingDp.dp),
        )
    }
}
