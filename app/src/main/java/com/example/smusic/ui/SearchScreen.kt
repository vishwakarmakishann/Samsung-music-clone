package com.example.smusic.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smusic.data.AlbumArtLoader
import com.example.smusic.data.model.LibraryDetail
import com.example.smusic.data.model.Track
import com.example.smusic.ui.components.FolderArtworkThumbnail
import com.example.smusic.ui.components.SamsungIcons
import com.example.smusic.ui.components.TrackArtwork
import com.example.smusic.ui.components.rememberTrackArtwork
import com.example.smusic.ui.theme.LocalSamsungPalette

/**
 * Samsung Music 16.2.46.0 full-screen live Search across Tracks, Artists, Albums, Folders, and Playlists.
 * - Matches One UI dark/light rounded grouped cards with blue substring match highlighting
 * - Shows first 4 hits per group with inline "View all" expander
 * - Persists recent searches with tap-to-search, remove, and clear all
 */
@Composable
fun SearchScreen(
    uiState: PlayerUiState,
    albumArtLoader: AlbumArtLoader,
    onBack: () -> Unit,
    onPlayTrackFromList: (List<Track>, Int) -> Unit,
    onToggleTrackFavorite: (Long) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onDeleteTrack: (Track) -> Unit,
    onShareTrack: (Track) -> Unit,
    onSetAs: (Track) -> Unit,
    onShowDetails: (Track) -> Unit,
    onOpenDetail: (LibraryDetail) -> Unit,
    onCommitRecentSearch: (String) -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val palette = LocalSamsungPalette.current
    var query by remember { mutableStateOf("") }
    var expandTracks by remember { mutableStateOf(false) }
    var expandArtists by remember { mutableStateOf(false) }
    var expandAlbums by remember { mutableStateOf(false) }
    var expandFolders by remember { mutableStateOf(false) }
    var expandPlaylists by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    LaunchedEffect(query) {
        expandTracks = false
        expandArtists = false
        expandAlbums = false
        expandFolders = false
        expandPlaylists = false
    }

    val trimmed = query.trim()
    val matchingTracks = remember(trimmed, uiState.sortedTracks) {
        if (trimmed.isEmpty()) emptyList() else uiState.sortedTracks.filter {
            it.title.contains(trimmed, ignoreCase = true) ||
                it.artist.contains(trimmed, ignoreCase = true) ||
                it.album.contains(trimmed, ignoreCase = true)
        }
    }
    val matchingArtists = remember(trimmed, uiState.artists) {
        if (trimmed.isEmpty()) emptyList() else uiState.artists.filter {
            it.name.contains(trimmed, ignoreCase = true)
        }
    }
    val matchingAlbums = remember(trimmed, uiState.albums) {
        if (trimmed.isEmpty()) emptyList() else uiState.albums.filter {
            it.name.contains(trimmed, ignoreCase = true) ||
                it.artist.contains(trimmed, ignoreCase = true)
        }
    }
    val matchingFolders = remember(trimmed, uiState.folders) {
        if (trimmed.isEmpty()) emptyList() else uiState.folders.filter {
            it.name.contains(trimmed, ignoreCase = true) ||
                it.displayPath.contains(trimmed, ignoreCase = true)
        }
    }
    val matchingPlaylists = remember(trimmed, uiState.smartPlaylists, uiState.userPlaylists) {
        if (trimmed.isEmpty()) emptyList() else (uiState.smartPlaylists + uiState.userPlaylists).filter {
            it.name.contains(trimmed, ignoreCase = true)
        }
    }
    val hasAnyResults = matchingTracks.isNotEmpty() || matchingArtists.isNotEmpty() ||
        matchingAlbums.isNotEmpty() || matchingFolders.isNotEmpty() || matchingPlaylists.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.outerBackground)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Inline Search Toolbar matching Samsung Music 16.2.46.0
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(68.dp)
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
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search",
                        fontSize = 19.sp,
                        color = palette.textSecondary,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.textPrimary,
                    ),
                    cursorBrush = SolidColor(palette.accentBlue),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (trimmed.isNotEmpty()) onCommitRecentSearch(trimmed)
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }) {
                    Icon(
                        imageVector = SamsungIcons.Close,
                        contentDescription = "Clear search",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        when {
            trimmed.isEmpty() -> {
                if (uiState.settings.recentSearches.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 80.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No recent searches",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 6.dp),
                    ) {
                        item(key = "recent_hdr") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 24.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Recent searches",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textSecondary,
                                )
                                Text(
                                    text = "Clear all",
                                    fontSize = 13.sp,
                                    color = palette.accentBlue,
                                    modifier = Modifier
                                        .clickable(onClick = onClearRecentSearches)
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                        item(key = "recent_card") {
                            Surface(
                                color = palette.cardBackground,
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 0.dp),
                            ) {
                                Column {
                                    uiState.settings.recentSearches.forEachIndexed { idx, recent ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { query = recent }
                                                .padding(start = 24.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = SamsungIcons.Search,
                                                contentDescription = null,
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.width(14.dp))
                                            Text(
                                                text = recent,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            IconButton(
                                                onClick = { onRemoveRecentSearch(recent) },
                                                modifier = Modifier.size(36.dp),
                                            ) {
                                                Icon(
                                                    imageVector = SamsungIcons.Close,
                                                    contentDescription = "Remove",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                        if (idx != uiState.settings.recentSearches.lastIndex) {
                                            HorizontalDivider(
                                                color = palette.divider,
                                                thickness = 0.6.dp,
                                                modifier = Modifier.padding(horizontal = 24.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            !hasAnyResults -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 80.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No results found",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary,
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (matchingTracks.isNotEmpty()) {
                        item(key = "sec_tracks") {
                            SearchGroupCard(
                                title = "Tracks (${matchingTracks.size})",
                                canExpand = matchingTracks.size > 4 && !expandTracks,
                                onExpand = { expandTracks = true },
                            ) {
                                val shown = if (expandTracks) matchingTracks else matchingTracks.take(4)
                                shown.forEachIndexed { idx, track ->
                                    SearchTrackRow(
                                        track = track,
                                        query = trimmed,
                                        isSelected = track.id == uiState.currentTrackId,
                                        isFavorite = track.id in uiState.favoriteTrackIds,
                                        albumArtLoader = albumArtLoader,
                                        showDivider = idx != shown.lastIndex || (matchingTracks.size > 4 && !expandTracks),
                                        onClick = {
                                            onCommitRecentSearch(trimmed)
                                            val globalIdx = uiState.sortedTracks.indexOfFirst { it.id == track.id }
                                            if (globalIdx >= 0) {
                                                onPlayTrackFromList(uiState.sortedTracks, globalIdx)
                                            } else {
                                                onPlayTrackFromList(matchingTracks, idx)
                                            }
                                        },
                                        onToggleFavorite = { onToggleTrackFavorite(track.id) },
                                        onPlayNext = { onPlayNext(track) },
                                        onAddToQueue = { onAddToQueue(track) },
                                        onAddToPlaylist = { onAddToPlaylist(track) },
                                        onDeleteTrack = { onDeleteTrack(track) },
                                        onShareTrack = { onShareTrack(track) },
                                        onOpenAlbum = { onOpenDetail(LibraryDetail.Album(track.albumId)) },
                                        onOpenArtist = { onOpenDetail(LibraryDetail.Artist(track.artist)) },
                                        onSetAs = { onSetAs(track) },
                                        onShowDetails = { onShowDetails(track) },
                                    )
                                }
                            }
                        }
                    }

                    if (matchingArtists.isNotEmpty()) {
                        item(key = "sec_artists") {
                            SearchGroupCard(
                                title = "Artists (${matchingArtists.size})",
                                canExpand = matchingArtists.size > 4 && !expandArtists,
                                onExpand = { expandArtists = true },
                            ) {
                                val shown = if (expandArtists) matchingArtists else matchingArtists.take(4)
                                shown.forEachIndexed { idx, artist ->
                                    val sub = buildString {
                                        append(if (artist.albumCount == 1) "1 album" else "${artist.albumCount} albums")
                                        append("  ")
                                        append(if (artist.trackCount == 1) "1 track" else "${artist.trackCount} tracks")
                                    }
                                    SearchSimpleRow(
                                        title = artist.name,
                                        subtitle = sub,
                                        query = trimmed,
                                        track = artist.representativeTrack,
                                        albumArtLoader = albumArtLoader,
                                        showDivider = idx != shown.lastIndex || (matchingArtists.size > 4 && !expandArtists),
                                        onClick = {
                                            onCommitRecentSearch(trimmed)
                                            onOpenDetail(LibraryDetail.Artist(artist.name))
                                        },
                                    )
                                }
                            }
                        }
                    }

                    if (matchingAlbums.isNotEmpty()) {
                        item(key = "sec_albums") {
                            SearchGroupCard(
                                title = "Albums (${matchingAlbums.size})",
                                canExpand = matchingAlbums.size > 4 && !expandAlbums,
                                onExpand = { expandAlbums = true },
                            ) {
                                val shown = if (expandAlbums) matchingAlbums else matchingAlbums.take(4)
                                shown.forEachIndexed { idx, album ->
                                    SearchSimpleRow(
                                        title = album.name,
                                        subtitle = album.artist,
                                        query = trimmed,
                                        track = album.representativeTrack,
                                        albumArtLoader = albumArtLoader,
                                        showDivider = idx != shown.lastIndex || (matchingAlbums.size > 4 && !expandAlbums),
                                        onClick = {
                                            onCommitRecentSearch(trimmed)
                                            onOpenDetail(LibraryDetail.Album(album.albumId))
                                        },
                                    )
                                }
                            }
                        }
                    }

                    if (matchingFolders.isNotEmpty()) {
                        item(key = "sec_folders") {
                            SearchGroupCard(
                                title = "Folders (${matchingFolders.size})",
                                canExpand = matchingFolders.size > 4 && !expandFolders,
                                onExpand = { expandFolders = true },
                            ) {
                                val shown = if (expandFolders) matchingFolders else matchingFolders.take(4)
                                shown.forEachIndexed { idx, folder ->
                                    val sub = if (folder.trackCount == 1) "1 track" else "${folder.trackCount} tracks"
                                    SearchFolderRow(
                                        title = folder.name,
                                        subtitle = sub,
                                        query = trimmed,
                                        track = folder.representativeTrack,
                                        albumArtLoader = albumArtLoader,
                                        showDivider = idx != shown.lastIndex || (matchingFolders.size > 4 && !expandFolders),
                                        onClick = {
                                            onCommitRecentSearch(trimmed)
                                            onOpenDetail(LibraryDetail.Folder(folder.path))
                                        },
                                    )
                                }
                            }
                        }
                    }

                    if (matchingPlaylists.isNotEmpty()) {
                        item(key = "sec_playlists") {
                            SearchGroupCard(
                                title = "Playlists (${matchingPlaylists.size})",
                                canExpand = matchingPlaylists.size > 4 && !expandPlaylists,
                                onExpand = { expandPlaylists = true },
                            ) {
                                val shown = if (expandPlaylists) matchingPlaylists else matchingPlaylists.take(4)
                                shown.forEachIndexed { idx, pl ->
                                    val sub = if (pl.trackCount == 1) "1 track" else "${pl.trackCount} tracks"
                                    SearchSimpleRow(
                                        title = pl.name,
                                        subtitle = sub,
                                        query = trimmed,
                                        track = pl.representativeTrack,
                                        albumArtLoader = albumArtLoader,
                                        showDivider = idx != shown.lastIndex || (matchingPlaylists.size > 4 && !expandPlaylists),
                                        onClick = {
                                            onCommitRecentSearch(trimmed)
                                            onOpenDetail(LibraryDetail.Playlist(pl.key))
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchGroupCard(
    title: String,
    canExpand: Boolean,
    onExpand: () -> Unit,
    content: @Composable () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textSecondary,
            modifier = Modifier.padding(start = 22.dp, top = 12.dp, bottom = 6.dp),
        )
        Surface(
            color = palette.cardBackground,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
                if (canExpand) {
                    Text(
                        text = "View all",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onExpand)
                            .padding(vertical = 15.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchTrackRow(
    track: Track,
    query: String,
    isSelected: Boolean,
    isFavorite: Boolean,
    albumArtLoader: AlbumArtLoader,
    showDivider: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDeleteTrack: () -> Unit,
    onShareTrack: () -> Unit,
    onOpenAlbum: () -> Unit,
    onOpenArtist: () -> Unit,
    onSetAs: () -> Unit,
    onShowDetails: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val art = rememberTrackArtwork(track = track, sizePx = 128, albumArtLoader = albumArtLoader)
    var menuExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackArtwork(
                artwork = art,
                shape = RoundedCornerShape(10.dp),
                showBorder = true,
                iconSize = 20.dp,
                modifier = Modifier.size(48.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = highlightMatch(track.title, query, palette.accentBlue),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isSelected) palette.accentBlue else palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = highlightMatch("${track.artist} - ${track.album}", query, palette.accentBlue),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = SamsungIcons.MoreVert,
                        contentDescription = "Track options",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (menuExpanded) {
                    DropdownMenu(
                        expanded = true,
                        onDismissRequest = { menuExpanded = false },
                        shape = RoundedCornerShape(26.dp),
                        containerColor = palette.popupBackground,
                        tonalElevation = 0.dp,
                        shadowElevation = 12.dp,
                        modifier = Modifier.widthIn(min = 168.dp),
                    ) {
                        // Exact Samsung Music 16.2.46.0 Track 3-dot order (09_track_menu.png)
                        DropdownMenuItem(
                            text = { Text("Add", fontSize = 15.5.sp, color = palette.textPrimary) },
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            modifier = Modifier.height(44.dp),
                            onClick = { menuExpanded = false; onAddToPlaylist() },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", fontSize = 15.5.sp, color = palette.textPrimary) },
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            modifier = Modifier.height(44.dp),
                            onClick = { menuExpanded = false; onDeleteTrack() },
                        )
                        DropdownMenuItem(
                            text = { Text("Share", fontSize = 15.5.sp, color = palette.textPrimary) },
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            modifier = Modifier.height(44.dp),
                            onClick = { menuExpanded = false; onShareTrack() },
                        )
                        DropdownMenuItem(
                            text = { Text("Track details", fontSize = 15.5.sp, color = palette.textPrimary) },
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            modifier = Modifier.height(44.dp),
                            onClick = { menuExpanded = false; onShowDetails() },
                        )
                        DropdownMenuItem(
                            text = { Text("Album", fontSize = 15.5.sp, color = palette.textPrimary) },
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            modifier = Modifier.height(44.dp),
                            onClick = { menuExpanded = false; onOpenAlbum() },
                        )
                        DropdownMenuItem(
                            text = { Text("Artist", fontSize = 15.5.sp, color = palette.textPrimary) },
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            modifier = Modifier.height(44.dp),
                            onClick = { menuExpanded = false; onOpenArtist() },
                        )
                        DropdownMenuItem(
                            text = { Text("Set as", fontSize = 15.5.sp, color = palette.textPrimary) },
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            modifier = Modifier.height(44.dp),
                            onClick = { menuExpanded = false; onSetAs() },
                        )
                    }
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = palette.divider,
                thickness = 0.6.dp,
                modifier = Modifier.padding(start = 80.dp, end = 18.dp),
            )
        }
    }
}

@Composable
private fun SearchSimpleRow(
    title: String,
    subtitle: String,
    query: String,
    track: Track?,
    albumArtLoader: AlbumArtLoader,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val art = rememberTrackArtwork(track = track, sizePx = 128, albumArtLoader = albumArtLoader)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackArtwork(
                artwork = art,
                shape = RoundedCornerShape(10.dp),
                showBorder = true,
                iconSize = 20.dp,
                modifier = Modifier.size(48.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = highlightMatch(title, query, palette.accentBlue),
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = highlightMatch(subtitle, query, palette.accentBlue),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = palette.divider,
                thickness = 0.6.dp,
                modifier = Modifier.padding(start = 80.dp, end = 18.dp),
            )
        }
    }
}

@Composable
private fun SearchFolderRow(
    title: String,
    subtitle: String,
    query: String,
    track: Track,
    albumArtLoader: AlbumArtLoader,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FolderArtworkThumbnail(
                track = track,
                albumArtLoader = albumArtLoader,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = highlightMatch(title, query, palette.accentBlue),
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
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = palette.divider,
                thickness = 0.6.dp,
                modifier = Modifier.padding(start = 80.dp, end = 18.dp),
            )
        }
    }
}

private fun highlightMatch(text: String, query: String, highlightColor: Color): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        var start = 0
        while (start < text.length) {
            val idx = text.indexOf(query, startIndex = start, ignoreCase = true)
            if (idx < 0) break
            addStyle(
                style = SpanStyle(color = highlightColor),
                start = idx,
                end = idx + query.length,
            )
            start = idx + query.length
        }
    }
}
