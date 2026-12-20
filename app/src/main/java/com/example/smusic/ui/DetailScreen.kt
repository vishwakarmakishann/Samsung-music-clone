package com.example.smusic.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import com.example.smusic.ui.components.rememberPlaylistArtwork
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smusic.data.AlbumArtLoader
import com.example.smusic.data.LibraryGrouper
import com.example.smusic.data.model.AlbumItem
import com.example.smusic.data.model.ArtistItem
import com.example.smusic.data.model.FolderItem
import com.example.smusic.data.model.LibraryDetail
import com.example.smusic.data.model.PlaylistItem
import com.example.smusic.data.model.Track
import com.example.smusic.ui.components.AlbumGridCard
import com.example.smusic.ui.components.AlphabetIndexRail
import com.example.smusic.ui.components.OneUiEditAction
import com.example.smusic.ui.components.OneUiEditActionBar
import com.example.smusic.ui.components.OneUiSelectionTopBar
import com.example.smusic.ui.components.LibraryTrackRow
import com.example.smusic.ui.components.ListActionHeader
import com.example.smusic.ui.components.SamsungIcons
import com.example.smusic.ui.components.ScrollToTopButton
import com.example.smusic.ui.components.TrackArtwork
import com.example.smusic.ui.components.rememberShowScrollToTop
import com.example.smusic.ui.components.rememberTrackArtwork
import com.example.smusic.ui.theme.LocalSamsungPalette
import com.example.smusic.ui.theme.SamsungFavoriteRed
import com.example.smusic.util.formatDuration
import kotlinx.coroutines.launch

/**
 * Samsung Music One UI Detail views for Album, Artist (with Track/Album pill tabs), and Folder.
 */
@Composable
fun LibraryDetailScreen(
    detail: LibraryDetail,
    uiState: PlayerUiState,
    albumArtLoader: AlbumArtLoader,
    bottomListPaddingDp: Int,
    onBack: () -> Unit,
    onPlayTrackFromList: (List<Track>, Int) -> Unit,
    onShufflePlayList: (List<Track>) -> Unit,
    onPlayAllList: (List<Track>) -> Unit,
    onToggleTrackFavorite: (Long) -> Unit,
    onToggleAlbumFavorite: (Long) -> Unit,
    onToggleArtistFavorite: (String) -> Unit,
    onToggleFolderFavorite: (String) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onAddTracksToPlaylist: (List<Track>) -> Unit = {},
    onRemoveTrackFromPlaylist: (String, Long) -> Unit,
    onRenamePlaylist: (PlaylistItem) -> Unit = {},
    onDeletePlaylist: (PlaylistItem) -> Unit = {},
    onDeleteTrack: (Track) -> Unit,
    onDeleteTracks: (List<Track>) -> Unit = {},
    onShareTrack: (Track) -> Unit,
    onShareTracks: (List<Track>) -> Unit = {},
    onRemoveMultipleFavorites: (Set<Long>, Set<Long>, Set<String>, Set<String>) -> Unit = { _, _, _, _ -> },
    onEditModeChanged: (Boolean) -> Unit = {},
    editExitToken: Int = 0,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (String) -> Unit,
    onSetAs: (Track) -> Unit,
    onShowTrackDetails: (Track) -> Unit,
    onOpenSoundEffects: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenFavoritesPicker: () -> Unit = {},
    onOpenPlaylistPicker: (PlaylistItem) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    val context = LocalContext.current
    val coverScope = rememberCoroutineScope()
    var pendingCoverKey by remember { mutableStateOf<String?>(null) }
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        val key = pendingCoverKey
        pendingCoverKey = null
        if (uri == null || key.isNullOrBlank()) return@rememberLauncherForActivityResult
        coverScope.launch {
            val saved = albumArtLoader.saveCustomCoverFromUri(key, uri)
            Toast.makeText(
                context,
                if (saved) "Cover image updated" else "Could not load selected image",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    var searchOpen by remember(detail) { mutableStateOf(false) }
    var searchQuery by remember(detail) { mutableStateOf("") }
    var isEditMode by remember(detail) { mutableStateOf(false) }
    val selectedTrackIds = remember(detail) { mutableStateListOf<Long>() }
    val editAnim = remember { Animatable(0f) }
    val editProgressProvider = remember { { editAnim.value } }
    val showEditChrome by remember { derivedStateOf { editAnim.value > 0.002f } }

    fun clearSelectionAndExit() {
        isEditMode = false
        selectedTrackIds.clear()
    }

    LaunchedEffect(isEditMode) {
        onEditModeChanged(isEditMode)
        editAnim.animateTo(
            targetValue = if (isEditMode) 1f else 0f,
            animationSpec = tween(265, easing = FastOutSlowInEasing),
        )
    }
    LaunchedEffect(editExitToken) {
        if (editExitToken > 0) clearSelectionAndExit()
    }
    DisposableEffect(Unit) {
        onDispose { onEditModeChanged(false) }
    }

    val detailTracks = remember(detail, uiState.sortedTracks, uiState.albums, uiState.artists, uiState.folders, uiState.allPlaylists, uiState.favorites.trackIds) {
        when (detail) {
            LibraryDetail.Favorites -> uiState.sortedTracks.filter { it.id in uiState.favorites.trackIds }
            is LibraryDetail.Album -> uiState.albums.firstOrNull { it.albumId == detail.albumId }?.tracks.orEmpty()
            is LibraryDetail.Artist -> uiState.artists.firstOrNull { it.name == detail.artistName }?.albums?.flatMap { it.tracks }.orEmpty()
            is LibraryDetail.Folder -> uiState.folders.firstOrNull { it.path == detail.folderPath }?.tracks.orEmpty()
            is LibraryDetail.Playlist -> uiState.allPlaylists.firstOrNull { it.key == detail.playlistKey }?.tracks.orEmpty()
            is LibraryDetail.Genre -> uiState.genres.firstOrNull { it.name == detail.genreName }?.tracks.orEmpty()
            is LibraryDetail.Composer -> uiState.composers.firstOrNull { it.name == detail.composerName }?.tracks.orEmpty()
        }
    }

    val toggleTrackId: (Long) -> Unit = { id ->
        if (id in selectedTrackIds) selectedTrackIds.remove(id) else selectedTrackIds.add(id)
    }
    val longPressTrackId: (Long) -> Unit = { id ->
        isEditMode = true
        if (id !in selectedTrackIds) selectedTrackIds.add(id)
    }
    val allSelected = detailTracks.isNotEmpty() && selectedTrackIds.size == detailTracks.size

    BackHandler {
        when {
            isEditMode -> clearSelectionAndExit()
            searchOpen -> {
                searchOpen = false
                searchQuery = ""
            }
            else -> onBack()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (detail) {
        LibraryDetail.Favorites -> {
            val favTracks = remember(uiState.sortedTracks, uiState.favorites.trackIds) {
                uiState.sortedTracks.filter { it.id in uiState.favorites.trackIds }
            }
            FavoritesDetailContent(
                tracks = favTracks,
                currentTrackId = uiState.currentTrackId,
                isPlaying = uiState.isPlaying,
                albumArtLoader = albumArtLoader,
                bottomListPaddingDp = bottomListPaddingDp,
                isEditMode = isEditMode,
                editProgressProvider = editProgressProvider,
                selectedTrackIds = selectedTrackIds,
                onToggleTrackId = toggleTrackId,
                onLongPressTrackId = longPressTrackId,
                onBack = onBack,
                onPlayTrack = { idx -> onPlayTrackFromList(favTracks, idx) },
                onShufflePlay = { onShufflePlayList(favTracks) },
                onPlayAll = { onPlayAllList(favTracks) },
                onToggleTrackFavorite = onToggleTrackFavorite,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = onAddToPlaylist,
                onDeleteTrack = onDeleteTrack,
                onShareTrack = onShareTrack,
                onOpenAlbum = onOpenAlbum,
                onOpenArtist = onOpenArtist,
                onSetAs = onSetAs,
                onShowTrackDetails = onShowTrackDetails,
                onOpenAddPicker = onOpenFavoritesPicker,
                menuItems = listOf(
                    "Edit" to { isEditMode = true },
                    "Sound quality and effects" to onOpenSoundEffects,
                    "Settings" to onOpenSettings,
                ),
                modifier = Modifier.fillMaxSize(),
            )
        }

        is LibraryDetail.Album -> {
            val album = uiState.albums.firstOrNull { it.albumId == detail.albumId }
            if (album != null) {
                AlbumDetailContent(
                    album = album,
                    currentTrackId = uiState.currentTrackId,
                    isPlaying = uiState.isPlaying,
                    isAlbumFavorite = album.albumId in uiState.favorites.albumIds,
                    favoriteTrackIds = uiState.favoriteTrackIds,
                    albumArtLoader = albumArtLoader,
                    bottomListPaddingDp = bottomListPaddingDp,
                    isEditMode = isEditMode,
                    editProgressProvider = editProgressProvider,
                    selectedTrackIds = selectedTrackIds,
                    onToggleTrackId = toggleTrackId,
                    onLongPressTrackId = longPressTrackId,
                    onBack = onBack,
                    onToggleAlbumFavorite = { onToggleAlbumFavorite(album.albumId) },
                    onPlayTrack = { idx -> onPlayTrackFromList(album.tracks, idx) },
                    onShufflePlay = { onShufflePlayList(album.tracks) },
                    onPlayAll = { onPlayAllList(album.tracks) },
                    onToggleTrackFavorite = onToggleTrackFavorite,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylist = onAddToPlaylist,
                    onDeleteTrack = onDeleteTrack,
                    onShareTrack = onShareTrack,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onSetAs = onSetAs,
                    onShowTrackDetails = onShowTrackDetails,
                    searchOpen = searchOpen,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    onToggleSearch = {
                        searchOpen = !searchOpen
                        if (!searchOpen) searchQuery = ""
                    },
                    menuItems = listOf(
                        "Edit" to { isEditMode = true },
                        "Change cover image" to {
                            pendingCoverKey = AlbumArtLoader.albumCustomCoverKey(album.albumId)
                            coverPicker.launch("image/*")
                        },
                        "Sound quality and effects" to onOpenSoundEffects,
                        "Settings" to onOpenSettings,
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        is LibraryDetail.Artist -> {
            val artist = uiState.artists.firstOrNull { it.name == detail.artistName }
            if (artist != null) {
                ArtistDetailContent(
                    artist = artist,
                    currentTrackId = uiState.currentTrackId,
                    isPlaying = uiState.isPlaying,
                    isArtistFavorite = artist.name in uiState.favorites.artistNames,
                    favoriteTrackIds = uiState.favoriteTrackIds,
                    albumArtLoader = albumArtLoader,
                    bottomListPaddingDp = bottomListPaddingDp,
                    isEditMode = isEditMode,
                    editProgressProvider = editProgressProvider,
                    selectedTrackIds = selectedTrackIds,
                    onToggleTrackId = toggleTrackId,
                    onLongPressTrackId = longPressTrackId,
                    onBack = onBack,
                    onToggleArtistFavorite = { onToggleArtistFavorite(artist.name) },
                    onPlayTrack = { list, idx -> onPlayTrackFromList(list, idx) },
                    onShufflePlay = { onShufflePlayList(artist.tracks) },
                    onPlayAll = { onPlayAllList(artist.tracks) },
                    onOpenAlbum = onOpenAlbum,
                    onToggleTrackFavorite = onToggleTrackFavorite,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylist = onAddToPlaylist,
                    onDeleteTrack = onDeleteTrack,
                    onShareTrack = onShareTrack,
                    onOpenArtist = onOpenArtist,
                    onSetAs = onSetAs,
                    onShowTrackDetails = onShowTrackDetails,
                    searchOpen = searchOpen,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    onToggleSearch = {
                        searchOpen = !searchOpen
                        if (!searchOpen) searchQuery = ""
                    },
                    menuItems = listOf(
                        "Edit" to { isEditMode = true },
                        "Sound quality and effects" to onOpenSoundEffects,
                        "Settings" to onOpenSettings,
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        is LibraryDetail.Folder -> {
            val folder = uiState.folders.firstOrNull { it.path == detail.folderPath }
            if (folder != null) {
                FolderDetailContent(
                    folder = folder,
                    currentTrackId = uiState.currentTrackId,
                    isPlaying = uiState.isPlaying,
                    isFolderFavorite = folder.path in uiState.favorites.folderPaths,
                    favoriteTrackIds = uiState.favoriteTrackIds,
                    albumArtLoader = albumArtLoader,
                    bottomListPaddingDp = bottomListPaddingDp,
                    isEditMode = isEditMode,
                    editProgressProvider = editProgressProvider,
                    selectedTrackIds = selectedTrackIds,
                    onToggleTrackId = toggleTrackId,
                    onLongPressTrackId = longPressTrackId,
                    onBack = onBack,
                    onToggleFolderFavorite = { onToggleFolderFavorite(folder.path) },
                    onPlayTrack = { idx -> onPlayTrackFromList(folder.tracks, idx) },
                    onShufflePlay = { onShufflePlayList(folder.tracks) },
                    onPlayAll = { onPlayAllList(folder.tracks) },
                    onToggleTrackFavorite = onToggleTrackFavorite,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylist = onAddToPlaylist,
                    onDeleteTrack = onDeleteTrack,
                    onShareTrack = onShareTrack,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onSetAs = onSetAs,
                    onShowTrackDetails = onShowTrackDetails,
                    searchOpen = searchOpen,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    onToggleSearch = {
                        searchOpen = !searchOpen
                        if (!searchOpen) searchQuery = ""
                    },
                    menuItems = listOf(
                        "Edit" to { isEditMode = true },
                        "Sound quality and effects" to onOpenSoundEffects,
                        "Settings" to onOpenSettings,
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        is LibraryDetail.Playlist -> {
            val playlist = uiState.allPlaylists.firstOrNull { it.key == detail.playlistKey }
            if (playlist != null) {
                PlaylistDetailContent(
                    playlist = playlist,
                    currentTrackId = uiState.currentTrackId,
                    isPlaying = uiState.isPlaying,
                    favoriteTrackIds = uiState.favoriteTrackIds,
                    albumArtLoader = albumArtLoader,
                    bottomListPaddingDp = bottomListPaddingDp,
                    isEditMode = isEditMode,
                    editProgressProvider = editProgressProvider,
                    selectedTrackIds = selectedTrackIds,
                    onToggleTrackId = toggleTrackId,
                    onLongPressTrackId = longPressTrackId,
                    onBack = onBack,
                    onPlayTrack = { idx -> onPlayTrackFromList(playlist.tracks, idx) },
                    onShufflePlay = { onShufflePlayList(playlist.tracks) },
                    onPlayAll = { onPlayAllList(playlist.tracks) },
                    onToggleTrackFavorite = onToggleTrackFavorite,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylist = onAddToPlaylist,
                    onRemoveFromPlaylist = if (!playlist.isSmart) {
                        { trackId -> onRemoveTrackFromPlaylist(playlist.key, trackId) }
                    } else {
                        null
                    },
                    onRenamePlaylist = if (!playlist.isSmart) {
                        { onRenamePlaylist(playlist) }
                    } else {
                        null
                    },
                    onDeletePlaylist = if (!playlist.isSmart) {
                        { onDeletePlaylist(playlist) }
                    } else {
                        null
                    },
                    onDeleteTrack = onDeleteTrack,
                    onShareTrack = onShareTrack,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onSetAs = onSetAs,
                    onShowTrackDetails = onShowTrackDetails,
                    onOpenAddPicker = if (!playlist.isSmart) ({ onOpenPlaylistPicker(playlist) }) else null,
                    menuItems = buildList {
                        add("Edit" to { isEditMode = true })
                        if (!playlist.isSmart) {
                            add("Rename" to { onRenamePlaylist(playlist) })
                            add(
                                "Change cover image" to {
                                    pendingCoverKey = AlbumArtLoader.playlistCustomCoverKey(playlist.key)
                                    coverPicker.launch("image/*")
                                },
                            )
                        }
                        add("Sound quality and effects" to onOpenSoundEffects)
                        add("Settings" to onOpenSettings)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        is LibraryDetail.Genre -> {
            val genre = uiState.genres.firstOrNull { it.name == detail.genreName }
            if (genre != null) {
                PlaylistDetailContent(
                    playlist = PlaylistItem(
                        key = "genre_${genre.name}",
                        name = genre.name,
                        isSmart = true,
                        tracks = genre.tracks,
                    ),
                    currentTrackId = uiState.currentTrackId,
                    isPlaying = uiState.isPlaying,
                    favoriteTrackIds = uiState.favoriteTrackIds,
                    albumArtLoader = albumArtLoader,
                    bottomListPaddingDp = bottomListPaddingDp,
                    isEditMode = isEditMode,
                    editProgressProvider = editProgressProvider,
                    selectedTrackIds = selectedTrackIds,
                    onToggleTrackId = toggleTrackId,
                    onLongPressTrackId = longPressTrackId,
                    onBack = onBack,
                    onPlayTrack = { idx -> onPlayTrackFromList(genre.tracks, idx) },
                    onShufflePlay = { onShufflePlayList(genre.tracks) },
                    onPlayAll = { onPlayAllList(genre.tracks) },
                    onToggleTrackFavorite = onToggleTrackFavorite,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylist = onAddToPlaylist,
                    onRemoveFromPlaylist = null,
                    onRenamePlaylist = null,
                    onDeletePlaylist = null,
                    onDeleteTrack = onDeleteTrack,
                    onShareTrack = onShareTrack,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onSetAs = onSetAs,
                    onShowTrackDetails = onShowTrackDetails,
                    menuItems = listOf(
                        "Edit" to { isEditMode = true },
                        "Sound quality and effects" to onOpenSoundEffects,
                        "Settings" to onOpenSettings,
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        is LibraryDetail.Composer -> {
            val composer = uiState.composers.firstOrNull { it.name == detail.composerName }
            if (composer != null) {
                PlaylistDetailContent(
                    playlist = PlaylistItem(
                        key = "composer_${composer.name}",
                        name = composer.name,
                        isSmart = true,
                        tracks = composer.tracks,
                    ),
                    currentTrackId = uiState.currentTrackId,
                    isPlaying = uiState.isPlaying,
                    favoriteTrackIds = uiState.favoriteTrackIds,
                    albumArtLoader = albumArtLoader,
                    bottomListPaddingDp = bottomListPaddingDp,
                    isEditMode = isEditMode,
                    editProgressProvider = editProgressProvider,
                    selectedTrackIds = selectedTrackIds,
                    onToggleTrackId = toggleTrackId,
                    onLongPressTrackId = longPressTrackId,
                    onBack = onBack,
                    onPlayTrack = { idx -> onPlayTrackFromList(composer.tracks, idx) },
                    onShufflePlay = { onShufflePlayList(composer.tracks) },
                    onPlayAll = { onPlayAllList(composer.tracks) },
                    onToggleTrackFavorite = onToggleTrackFavorite,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylist = onAddToPlaylist,
                    onRemoveFromPlaylist = null,
                    onRenamePlaylist = null,
                    onDeletePlaylist = null,
                    onDeleteTrack = onDeleteTrack,
                    onShareTrack = onShareTrack,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onSetAs = onSetAs,
                    onShowTrackDetails = onShowTrackDetails,
                    menuItems = listOf(
                        "Edit" to { isEditMode = true },
                        "Sound quality and effects" to onOpenSoundEffects,
                        "Settings" to onOpenSettings,
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        }

        // Smooth Edit mode top bar overlay (covers detail top bar without layout jump!)
        if (showEditChrome) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.outerBackground)
                    .graphicsLayer { alpha = editProgressProvider() },
            ) {
                OneUiSelectionTopBar(
                    emptyTitle = "Select tracks",
                    selectedCount = selectedTrackIds.size,
                    allSelected = allSelected,
                    onToggleSelectAll = {
                        selectedTrackIds.clear()
                        if (!allSelected) selectedTrackIds.addAll(detailTracks.map { it.id })
                    },
                )
            }
        }

        // Smooth Edit mode bottom bar overlay (stays visible behind Delete dialog!)
        if (showEditChrome) {
            val hasAny = selectedTrackIds.isNotEmpty()
            val selectedTracks = detailTracks.filter { it.id in selectedTrackIds }
            val actions = listOf(
                OneUiEditAction(
                    icon = SamsungIcons.Play,
                    label = "Play",
                    enabled = hasAny,
                    onClick = {
                        if (selectedTracks.isNotEmpty()) onPlayAllList(selectedTracks)
                        clearSelectionAndExit()
                    },
                ),
                OneUiEditAction(
                    icon = SamsungIcons.Plus,
                    label = "Add",
                    enabled = hasAny,
                    onClick = {
                        if (selectedTracks.isNotEmpty()) onAddTracksToPlaylist(selectedTracks)
                        clearSelectionAndExit()
                    },
                ),
                OneUiEditAction(
                    icon = SamsungIcons.Share,
                    label = "Share",
                    enabled = hasAny,
                    onClick = {
                        if (selectedTracks.isNotEmpty()) onShareTracks(selectedTracks)
                        clearSelectionAndExit()
                    },
                ),
                if (detail == LibraryDetail.Favorites) {
                    OneUiEditAction(
                        icon = SamsungIcons.RemoveCircle,
                        label = "Remove",
                        enabled = hasAny,
                        onClick = {
                            onRemoveMultipleFavorites(selectedTrackIds.toSet(), emptySet(), emptySet(), emptySet())
                            clearSelectionAndExit()
                        },
                    )
                } else {
                    OneUiEditAction(
                        icon = SamsungIcons.Trash,
                        label = "Delete",
                        enabled = hasAny,
                        onClick = {
                            // Keep Edit mode + all 4 bottom options visible behind Delete dialog!
                            if (selectedTracks.isNotEmpty()) onDeleteTracks(selectedTracks)
                        },
                    )
                },
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .graphicsLayer {
                        val p = editProgressProvider()
                        alpha = p
                        translationY = (1f - p) * size.height * 0.65f
                    },
            ) {
                OneUiEditActionBar(actions = actions)
            }
        }
    }
}

@Composable
private fun DetailTopBar(
    title: String,
    subtitle: String? = null,
    isFavorite: Boolean? = null,
    onBack: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    onAddClick: (() -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
    menuItems: List<Pair<String, () -> Unit>> = emptyList(),
) {
    val palette = LocalSamsungPalette.current
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(72.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = SamsungIcons.Back,
                contentDescription = "Back",
                tint = palette.textPrimary,
                modifier = Modifier.size(25.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                )
            }
        }
        if (isFavorite != null && onToggleFavorite != null) {
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) SamsungIcons.HeartFilled else SamsungIcons.HeartOutline,
                    contentDescription = if (isFavorite) "Remove from Favorites" else "Add to Favorites",
                    tint = if (isFavorite) SamsungFavoriteRed else palette.textPrimary,
                    modifier = Modifier.size(23.dp),
                )
            }
        }
        if (onAddClick != null) {
            IconButton(onClick = onAddClick) {
                Icon(
                    imageVector = SamsungIcons.Plus,
                    contentDescription = "Add tracks",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(23.dp),
                )
            }
        }
        if (onSearchClick != null) {
            IconButton(onClick = onSearchClick) {
                Icon(
                    imageVector = SamsungIcons.Search,
                    contentDescription = "Search",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        if (menuItems.isNotEmpty()) {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = SamsungIcons.MoreVert,
                        contentDescription = "More options",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(23.dp),
                    )
                }
                com.example.smusic.ui.components.OneUiDropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    minWidth = 188.dp,
                ) {
                    menuItems.forEach { (label, action) ->
                        com.example.smusic.ui.components.OneUiDropdownMenuItem(
                            text = label,
                            onClick = {
                                menuExpanded = false
                                action()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailSearchBar(
    visible: Boolean,
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(180)) + fadeIn(tween(160)),
        exit = shrinkVertically(tween(150)) + fadeOut(tween(130)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .height(42.dp)
                .clip(RoundedCornerShape(21.dp))
                .background(palette.cardBackground)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = SamsungIcons.Search,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(placeholder, fontSize = 14.5.sp, color = palette.textSecondary)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 14.5.sp, color = palette.textPrimary),
                    cursorBrush = SolidColor(palette.accentBlue),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            IconButton(
                onClick = { if (query.isNotEmpty()) onQueryChange("") else onClose() },
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = SamsungIcons.Close,
                    contentDescription = if (query.isNotEmpty()) "Clear" else "Close search",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun AlbumDetailContent(
    album: AlbumItem,
    currentTrackId: Long?,
    isPlaying: Boolean,
    isAlbumFavorite: Boolean,
    favoriteTrackIds: Set<Long>,
    albumArtLoader: AlbumArtLoader,
    bottomListPaddingDp: Int,
    isEditMode: Boolean,
    editProgressProvider: () -> Float,
    selectedTrackIds: List<Long>,
    onToggleTrackId: (Long) -> Unit,
    onLongPressTrackId: (Long) -> Unit,
    onBack: () -> Unit,
    onToggleAlbumFavorite: () -> Unit,
    onPlayTrack: (Int) -> Unit,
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
    searchOpen: Boolean = false,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    onToggleSearch: () -> Unit = {},
    menuItems: List<Pair<String, () -> Unit>> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    val coverArtwork = rememberTrackArtwork(
        track = album.representativeTrack,
        sizePx = 512,
        albumArtLoader = albumArtLoader,
    )
    val q = searchQuery.trim()
    val visibleTracks = remember(album.tracks, q) {
        if (q.isEmpty()) album.tracks else album.tracks.filter {
            it.title.contains(q, true) || it.artist.contains(q, true)
        }
    }
    val totalDurationMs = remember(album.tracks) { album.tracks.sumOf { it.durationMs.coerceAtLeast(0L) } }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Centered hero layout matching Samsung Music 16.2.46.0 Album Detail
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.outerBackground)
            .navigationBarsPadding(),
    ) {
        DetailTopBar(
            title = "",
            isFavorite = isAlbumFavorite,
            onBack = onBack,
            onToggleFavorite = onToggleAlbumFavorite,
            onSearchClick = onToggleSearch,
            menuItems = menuItems,
        )
        DetailSearchBar(
            visible = searchOpen,
            query = searchQuery,
            placeholder = "Search in album",
            onQueryChange = onSearchQueryChange,
            onClose = onToggleSearch,
        )

        // Centered Album Artwork + Title + Artist + Year | Duration (131dp art matching Samsung Music)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TrackArtwork(
                artwork = coverArtwork,
                shape = RoundedCornerShape(18.dp),
                showBorder = true,
                iconSize = 48.dp,
                modifier = Modifier.size(131.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = album.artist,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            val metaText = if (album.year > 0) {
                "${album.year} | ${formatDuration(totalDurationMs)}"
            } else {
                formatDuration(totalDurationMs)
            }
            Text(
                text = metaText,
                fontSize = 12.sp,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
        }

        Surface(
            color = palette.cardBackground,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomListPaddingDp.dp),
                ) {
                    item(key = "album_actions") {
                        ListActionHeader<Unit>(
                            sortLabel = null,
                            sortOptions = emptyList(),
                            selectedSort = null,
                            onSelectSort = null,
                            showPlayButtons = true,
                            hasItems = album.tracks.isNotEmpty(),
                            onShufflePlay = onShufflePlay,
                            onPlayAll = onPlayAll,
                        )
                    }

                    itemsIndexed(
                        items = visibleTracks,
                        key = { _, track -> track.id },
                    ) { _, track ->
                        val origIndex = album.tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                        val index = origIndex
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
                                else onPlayTrack(index)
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
                            showDivider = false,
                            showArtwork = false,
                            showDurationInsteadOfArtist = true,
                            trackNumberPrefix = track.trackNumber,
                            trailingReserveWidthDp = 12,
                        )
                    }
                }

                ScrollToTopButton(
                    visible = rememberShowScrollToTop(
                        isScrollInProgress = listState.isScrollInProgress,
                        canScrollBackward = listState.canScrollBackward,
                    ),
                    onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = (bottomListPaddingDp + 6).dp),
                )
            }
        }
    }
}

@Composable
private fun ArtistDetailContent(
    artist: ArtistItem,
    currentTrackId: Long?,
    isPlaying: Boolean,
    isArtistFavorite: Boolean,
    favoriteTrackIds: Set<Long>,
    albumArtLoader: AlbumArtLoader,
    bottomListPaddingDp: Int,
    isEditMode: Boolean,
    editProgressProvider: () -> Float,
    selectedTrackIds: List<Long>,
    onToggleTrackId: (Long) -> Unit,
    onLongPressTrackId: (Long) -> Unit,
    onBack: () -> Unit,
    onToggleArtistFavorite: () -> Unit,
    onPlayTrack: (List<Track>, Int) -> Unit,
    onShufflePlay: () -> Unit,
    onPlayAll: () -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onToggleTrackFavorite: (Long) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onDeleteTrack: (Track) -> Unit,
    onShareTrack: (Track) -> Unit,
    onOpenArtist: (String) -> Unit,
    onSetAs: (Track) -> Unit,
    onShowTrackDetails: (Track) -> Unit,
    searchOpen: Boolean = false,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    onToggleSearch: () -> Unit = {},
    menuItems: List<Pair<String, () -> Unit>> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val q = searchQuery.trim()
    val visibleAlbums = remember(artist.albums, q) {
        if (q.isEmpty()) artist.albums else artist.albums.mapNotNull { alb ->
            val filtered = alb.tracks.filter { it.title.contains(q, true) || alb.name.contains(q, true) }
            if (filtered.isEmpty()) null else alb.copy(tracks = filtered)
        }
    }
    val allArtistTracksOrdered = remember(artist) {
        artist.albums.flatMap { it.tracks }
    }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.outerBackground)
            .navigationBarsPadding(),
    ) {
        DetailTopBar(
            title = artist.name,
            isFavorite = isArtistFavorite,
            onBack = onBack,
            onToggleFavorite = onToggleArtistFavorite,
            onSearchClick = onToggleSearch,
            menuItems = menuItems,
        )
        DetailSearchBar(
            visible = searchOpen,
            query = searchQuery,
            placeholder = "Search in artist",
            onQueryChange = onSearchQueryChange,
            onClose = onToggleSearch,
        )

        // Segmented pill tabs matching Samsung Music Artist Detail (Track (N) | Album (M))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val pillActiveBg = if (palette.isDark) Color(0xFF2B2B31) else Color(0xFFE3E3E7)
            val tabs = listOf(
                "Track (${artist.trackCount})",
                "Album (${artist.albumCount})",
            )
            tabs.forEachIndexed { index, label ->
                val active = selectedSubTab == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (active) pillActiveBg else Color.Transparent)
                        .clickable { selectedSubTab = index },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) palette.textPrimary else palette.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        Surface(
            color = palette.cardBackground,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (selectedSubTab == 0) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = bottomListPaddingDp.dp),
                    ) {
                    item(key = "artist_actions") {
                        ListActionHeader<Unit>(
                            sortLabel = null,
                            sortOptions = emptyList(),
                            selectedSort = null,
                            onSelectSort = null,
                            showPlayButtons = true,
                            hasItems = allArtistTracksOrdered.isNotEmpty(),
                            onShufflePlay = onShufflePlay,
                            onPlayAll = onPlayAll,
                        )
                    }

                    visibleAlbums.forEach { album ->
                        item(key = "artist_album_hdr_${album.albumId}") {
                            ArtistAlbumGroupHeader(
                                album = album,
                                albumArtLoader = albumArtLoader,
                                onClick = { onOpenAlbum(album.albumId) },
                            )
                        }
                        itemsIndexed(
                            items = album.tracks,
                            key = { _, track -> "artist_track_${album.albumId}_${track.id}" },
                        ) { trackIdx, track ->
                            val globalIdx = allArtistTracksOrdered.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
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
                                    else onPlayTrack(allArtistTracksOrdered, globalIdx)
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
                                showDivider = false,
                                showArtwork = false,
                                showDurationInsteadOfArtist = true,
                                trackNumberPrefix = track.trackNumber,
                                trailingReserveWidthDp = 12,
                            )
                        }
                    }
                    }

                    ScrollToTopButton(
                        visible = rememberShowScrollToTop(
                            isScrollInProgress = listState.isScrollInProgress,
                            canScrollBackward = listState.canScrollBackward,
                        ),
                        onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = (bottomListPaddingDp + 6).dp),
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(
                        start = 10.dp,
                        end = 10.dp,
                        top = 14.dp,
                        bottom = bottomListPaddingDp.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(artist.albums, key = { it.albumId }) { album ->
                        AlbumGridCard(
                            album = album,
                            albumArtLoader = albumArtLoader,
                            onClick = { onOpenAlbum(album.albumId) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistAlbumGroupHeader(
    album: AlbumItem,
    albumArtLoader: AlbumArtLoader,
    onClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val artwork = rememberTrackArtwork(
        track = album.representativeTrack,
        sizePx = 160,
        albumArtLoader = albumArtLoader,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(
            artwork = artwork,
            shape = RoundedCornerShape(12.dp),
            showBorder = true,
            iconSize = 26.dp,
            modifier = Modifier.size(64.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.name,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (album.year > 0) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = album.year.toString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun FolderDetailContent(
    folder: FolderItem,
    currentTrackId: Long?,
    isPlaying: Boolean,
    isFolderFavorite: Boolean,
    favoriteTrackIds: Set<Long>,
    albumArtLoader: AlbumArtLoader,
    bottomListPaddingDp: Int,
    isEditMode: Boolean,
    editProgressProvider: () -> Float,
    selectedTrackIds: List<Long>,
    onToggleTrackId: (Long) -> Unit,
    onLongPressTrackId: (Long) -> Unit,
    onBack: () -> Unit,
    onToggleFolderFavorite: () -> Unit,
    onPlayTrack: (Int) -> Unit,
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
    searchOpen: Boolean = false,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    onToggleSearch: () -> Unit = {},
    menuItems: List<Pair<String, () -> Unit>> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val q = searchQuery.trim()
    val visibleTracks = remember(folder.tracks, q) {
        if (q.isEmpty()) folder.tracks else folder.tracks.filter {
            it.title.contains(q, true) || it.fileName.contains(q, true) || it.artist.contains(q, true)
        }
    }
    val showIndexRail = visibleTracks.size >= 10
    val letterIndex = remember(visibleTracks, showIndexRail) {
        if (!showIndexRail) emptyMap() else LibraryGrouper.buildAlphabetIndex(
            visibleTracks.map { it.fileName.ifBlank { it.title } },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.outerBackground)
            .navigationBarsPadding(),
    ) {
        DetailTopBar(
            title = folder.name,
            isFavorite = isFolderFavorite,
            onBack = onBack,
            onToggleFavorite = onToggleFolderFavorite,
            onSearchClick = onToggleSearch,
            menuItems = menuItems,
        )
        DetailSearchBar(
            visible = searchOpen,
            query = searchQuery,
            placeholder = "Search in folder",
            onQueryChange = onSearchQueryChange,
            onClose = onToggleSearch,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            color = palette.cardBackground,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                ListActionHeader<Unit>(
                    sortLabel = "Name",
                    sortOptions = emptyList(),
                    selectedSort = null,
                    onSelectSort = null,
                    showPlayButtons = true,
                    hasItems = folder.tracks.isNotEmpty(),
                    onShufflePlay = onShufflePlay,
                    onPlayAll = onPlayAll,
                    modifier = Modifier.graphicsLayer { alpha = 1f - 0.70f * editProgressProvider() },
                )

                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = bottomListPaddingDp.dp),
                    ) {
                        itemsIndexed(
                            items = visibleTracks,
                            key = { _, track -> track.id },
                        ) { _, track ->
                            val index = folder.tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                            LibraryTrackRow(
                                track = track,
                                titleOverride = track.fileName.ifBlank { "${track.title}.mp3" },
                                isSelected = track.id == currentTrackId,
                                isPlaying = track.id == currentTrackId && isPlaying,
                                isFavorite = track.id in favoriteTrackIds,
                                albumArtLoader = albumArtLoader,
                                isEditMode = isEditMode,
                                editProgressProvider = editProgressProvider,
                                isChecked = track.id in selectedTrackIds,
                                onClick = {
                                    if (isEditMode) onToggleTrackId(track.id)
                                    else onPlayTrack(index)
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
                                showDivider = index != folder.tracks.lastIndex,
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
}

@Composable
private fun FavoritesDetailContent(
    tracks: List<Track>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    albumArtLoader: AlbumArtLoader,
    bottomListPaddingDp: Int,
    isEditMode: Boolean,
    editProgressProvider: () -> Float,
    selectedTrackIds: List<Long>,
    onToggleTrackId: (Long) -> Unit,
    onLongPressTrackId: (Long) -> Unit,
    onBack: () -> Unit,
    onPlayTrack: (Int) -> Unit,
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
    onOpenAddPicker: () -> Unit = {},
    menuItems: List<Pair<String, () -> Unit>> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.outerBackground)
            .navigationBarsPadding(),
    ) {
        DetailTopBar(
            title = "Favorite tracks",
            subtitle = if (tracks.size == 1) "1 track" else "${tracks.size} tracks",
            onBack = onBack,
            onAddClick = onOpenAddPicker,
            menuItems = menuItems,
        )

        Surface(
            color = palette.cardBackground,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (tracks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No favorite tracks", color = palette.textSecondary)
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = bottomListPaddingDp.dp),
                    ) {
                        item(key = "fav_detail_actions") {
                            ListActionHeader<Unit>(
                                sortLabel = "Custom order",
                                sortOptions = emptyList(),
                                selectedSort = null,
                                onSelectSort = null,
                                showPlayButtons = true,
                                hasItems = true,
                                onShufflePlay = onShufflePlay,
                                onPlayAll = onPlayAll,
                            )
                        }
                        itemsIndexed(
                            items = tracks,
                            key = { _, track -> track.id },
                        ) { index, track ->
                            LibraryTrackRow(
                                track = track,
                                isSelected = track.id == currentTrackId,
                                isPlaying = track.id == currentTrackId && isPlaying,
                                isFavorite = true,
                                albumArtLoader = albumArtLoader,
                                isEditMode = isEditMode,
                                editProgressProvider = editProgressProvider,
                                isChecked = track.id in selectedTrackIds,
                                onClick = {
                                    if (isEditMode) onToggleTrackId(track.id)
                                    else onPlayTrack(index)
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
                                trailingReserveWidthDp = 12,
                            )
                        }
                    }

                    ScrollToTopButton(
                        visible = rememberShowScrollToTop(
                            isScrollInProgress = listState.isScrollInProgress,
                            canScrollBackward = listState.canScrollBackward,
                        ),
                        onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = (bottomListPaddingDp + 6).dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetailContent(
    playlist: PlaylistItem,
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
    onBack: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onShufflePlay: () -> Unit,
    onPlayAll: () -> Unit,
    onToggleTrackFavorite: (Long) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onRemoveFromPlaylist: ((Long) -> Unit)?,
    onRenamePlaylist: (() -> Unit)?,
    onDeletePlaylist: (() -> Unit)?,
    onDeleteTrack: (Track) -> Unit,
    onShareTrack: (Track) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (String) -> Unit,
    onSetAs: (Track) -> Unit,
    onShowTrackDetails: (Track) -> Unit,
    onOpenAddPicker: (() -> Unit)? = null,
    menuItems: List<Pair<String, () -> Unit>> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    val coverArtwork = rememberPlaylistArtwork(
        playlistKey = playlist.key,
        representativeTrack = playlist.representativeTrack,
        sizePx = 512,
        albumArtLoader = albumArtLoader,
    )
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.outerBackground)
            .navigationBarsPadding(),
    ) {
        if (playlist.isSmart) {
            // Compact Smart Playlist layout matching detail_smart_playlist_menu.png
            DetailTopBar(
                title = playlist.name,
                subtitle = if (playlist.trackCount == 1) "1 track" else "${playlist.trackCount} tracks",
                onBack = onBack,
                menuItems = menuItems,
            )
            Spacer(modifier = Modifier.height(6.dp))
        } else {
            DetailTopBar(
                title = "",
                onBack = onBack,
                onAddClick = onOpenAddPicker,
                menuItems = menuItems,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp)
                    .padding(top = 4.dp, bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TrackArtwork(
                    artwork = coverArtwork,
                    shape = RoundedCornerShape(18.dp),
                    showBorder = true,
                    iconSize = 48.dp,
                    modifier = Modifier.size(131.dp),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = playlist.name,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Normal,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (playlist.trackCount == 1) "1 track" else "${playlist.trackCount} tracks",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Surface(
            color = palette.cardBackground,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (playlist.tracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No tracks",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary,
                    )
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = bottomListPaddingDp.dp),
                    ) {
                        item(key = "playlist_actions") {
                            ListActionHeader<Unit>(
                                sortLabel = if (playlist.isSmart) "Name" else "Custom order",
                                sortOptions = emptyList(),
                                selectedSort = null,
                                onSelectSort = null,
                                showPlayButtons = true,
                                hasItems = true,
                                onShufflePlay = onShufflePlay,
                                onPlayAll = onPlayAll,
                            )
                        }
                        itemsIndexed(
                            items = playlist.tracks,
                            key = { idx, track -> "${playlist.key}_${track.id}_$idx" },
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
                                    else onPlayTrack(index)
                                },
                                onLongClick = { onLongPressTrackId(track.id) },
                                onToggleFavorite = { onToggleTrackFavorite(track.id) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onRemoveFromPlaylist = onRemoveFromPlaylist?.let { fn -> { fn(track.id) } },
                                onDeleteTrack = { onDeleteTrack(track) },
                                onShareTrack = { onShareTrack(track) },
                                onOpenAlbum = { onOpenAlbum(track.albumId) },
                                onOpenArtist = { onOpenArtist(track.artist) },
                                onSetAs = { onSetAs(track) },
                                onShowDetails = { onShowTrackDetails(track) },
                                showDivider = false,
                                trailingReserveWidthDp = 12,
                            )
                        }
                    }

                    ScrollToTopButton(
                        visible = rememberShowScrollToTop(
                            isScrollInProgress = listState.isScrollInProgress,
                            canScrollBackward = listState.canScrollBackward,
                        ),
                        onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = (bottomListPaddingDp + 6).dp),
                    )
                }
            }
        }
    }
}
