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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smusic.data.AlbumArtLoader
import com.example.smusic.data.LibraryGrouper
import com.example.smusic.data.model.AlbumItem
import com.example.smusic.data.model.ArtistItem
import com.example.smusic.data.model.FolderItem
import com.example.smusic.data.model.Track
import com.example.smusic.ui.components.AlphabetIndexRail
import com.example.smusic.ui.components.OneUiCheckCircle
import com.example.smusic.ui.components.OneUiSelectionTopBar
import com.example.smusic.ui.components.SamsungIcons
import com.example.smusic.ui.components.TrackArtwork
import com.example.smusic.ui.components.rememberTrackArtwork
import com.example.smusic.ui.theme.LocalSamsungPalette
import kotlinx.coroutines.launch

/**
 * Full-screen Samsung Music 16.2.46.0 multi-tab track picker (InternalPickerActivity layout):
 * - Top bar: (○ All) "Select tracks" / "N selected" + inline search
 * - Pill tabs: Tracks | Albums | Artists | Folders
 * - Rounded card list with circular checkboxes and A-Z index rail
 * - Bottom Cancel | Done bar
 */
@Composable
fun TrackPickerScreen(
    tracks: List<Track>,
    albums: List<AlbumItem>,
    artists: List<ArtistItem>,
    folders: List<FolderItem>,
    albumArtLoader: AlbumArtLoader,
    onDismiss: () -> Unit,
    onConfirm: (List<Track>) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)
    val palette = LocalSamsungPalette.current
    val coroutineScope = rememberCoroutineScope()
    val tabs = remember { listOf("Tracks", "Albums", "Artists", "Folders") }
    var activeTab by remember { mutableIntStateOf(0) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val selectedTrackIds = remember { mutableStateListOf<Long>() }
    val listState = rememberLazyListState()

    val trimmed = query.trim()
    val filteredTracks = remember(tracks, trimmed) {
        if (trimmed.isEmpty()) tracks else tracks.filter {
            it.title.contains(trimmed, true) || it.artist.contains(trimmed, true)
        }
    }
    val filteredAlbums = remember(albums, trimmed) {
        if (trimmed.isEmpty()) albums else albums.filter {
            it.name.contains(trimmed, true) || it.artist.contains(trimmed, true)
        }
    }
    val filteredArtists = remember(artists, trimmed) {
        if (trimmed.isEmpty()) artists else artists.filter { it.name.contains(trimmed, true) }
    }
    val filteredFolders = remember(folders, trimmed) {
        if (trimmed.isEmpty()) folders else folders.filter {
            it.name.contains(trimmed, true) || it.displayPath.contains(trimmed, true)
        }
    }

    val allSelected = tracks.isNotEmpty() && selectedTrackIds.size == tracks.size

    fun toggleTracks(targetTracks: List<Track>) {
        val ids = targetTracks.map { it.id }
        val allIn = ids.isNotEmpty() && ids.all { it in selectedTrackIds }
        if (allIn) {
            selectedTrackIds.removeAll(ids.toSet())
        } else {
            val existing = selectedTrackIds.toSet()
            ids.forEach { if (it !in existing) selectedTrackIds.add(it) }
        }
    }

    val activeLabels = remember(activeTab, filteredTracks, filteredAlbums, filteredArtists, filteredFolders) {
        when (activeTab) {
            0 -> filteredTracks.map { it.title }
            1 -> filteredAlbums.map { it.name }
            2 -> filteredArtists.map { it.name }
            else -> filteredFolders.map { it.name }
        }
    }
    val letterIndex = remember(activeLabels) {
        if (activeLabels.size >= 8) LibraryGrouper.buildAlphabetIndex(activeLabels) else emptyMap()
    }
    val showRail = letterIndex.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.outerBackground)
            .navigationBarsPadding(),
    ) {
        if (searchOpen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(72.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { searchOpen = false; query = "" }) {
                    Icon(
                        imageVector = SamsungIcons.Back,
                        contentDescription = "Close search",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(25.dp),
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 18.sp, color = palette.textPrimary),
                    cursorBrush = SolidColor(palette.accentBlue),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text("Search", fontSize = 18.sp, color = palette.textSecondary)
                        }
                        inner()
                    },
                    modifier = Modifier.weight(1f),
                )
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(
                            imageVector = SamsungIcons.Close,
                            contentDescription = "Clear",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        } else {
            OneUiSelectionTopBar(
                emptyTitle = "Select tracks",
                selectedCount = selectedTrackIds.size,
                allSelected = allSelected,
                onToggleSelectAll = {
                    if (allSelected) {
                        selectedTrackIds.clear()
                    } else {
                        selectedTrackIds.clear()
                        selectedTrackIds.addAll(tracks.map { it.id })
                    }
                },
                trailingContent = {
                    IconButton(onClick = { searchOpen = true }) {
                        Icon(
                            imageVector = SamsungIcons.Search,
                            contentDescription = "Search",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                },
            )
        }

        // Pill tab bar: Tracks | Albums | Artists | Folders
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val activePillBg = if (palette.isDark) Color(0xFF28282C) else Color.White
            tabs.forEachIndexed { idx, label ->
                val isSelected = idx == activeTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isSelected) activePillBg else Color.Transparent)
                        .clickable {
                            activeTab = idx
                            coroutineScope.launch { listState.scrollToItem(0) }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.textPrimary else palette.textSecondary,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Rounded card holding list + A-Z index rail
        Surface(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = palette.cardBackground,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when (activeTab) {
                        0 -> itemsIndexed(
                            items = filteredTracks,
                            key = { _, t -> "t_${t.id}" },
                        ) { idx, track ->
                            val checked = track.id in selectedTrackIds
                            PickerRow(
                                title = track.title,
                                subtitle = track.artist,
                                track = track,
                                checked = checked,
                                albumArtLoader = albumArtLoader,
                                showDivider = idx != filteredTracks.lastIndex,
                                trailingReserveDp = if (showRail) 30 else 16,
                                onClick = {
                                    if (checked) selectedTrackIds.remove(track.id)
                                    else selectedTrackIds.add(track.id)
                                },
                            )
                        }

                        1 -> itemsIndexed(
                            items = filteredAlbums,
                            key = { _, a -> "a_${a.albumId}" },
                        ) { idx, album ->
                            val checked = album.tracks.isNotEmpty() && album.tracks.all { it.id in selectedTrackIds }
                            PickerRow(
                                title = album.name,
                                subtitle = "${album.artist} | ${album.trackCount} ${if (album.trackCount == 1) "track" else "tracks"}",
                                track = album.representativeTrack,
                                checked = checked,
                                albumArtLoader = albumArtLoader,
                                showDivider = idx != filteredAlbums.lastIndex,
                                trailingReserveDp = if (showRail) 30 else 16,
                                onClick = { toggleTracks(album.tracks) },
                            )
                        }

                        2 -> itemsIndexed(
                            items = filteredArtists,
                            key = { _, ar -> "ar_${ar.name}" },
                        ) { idx, artist ->
                            val checked = artist.tracks.isNotEmpty() && artist.tracks.all { it.id in selectedTrackIds }
                            PickerRow(
                                title = artist.name,
                                subtitle = "${artist.albumCount} ${if (artist.albumCount == 1) "album" else "albums"} | ${artist.trackCount} ${if (artist.trackCount == 1) "track" else "tracks"}",
                                track = artist.representativeTrack,
                                checked = checked,
                                albumArtLoader = albumArtLoader,
                                showDivider = idx != filteredArtists.lastIndex,
                                trailingReserveDp = if (showRail) 30 else 16,
                                onClick = { toggleTracks(artist.tracks) },
                            )
                        }

                        else -> itemsIndexed(
                            items = filteredFolders,
                            key = { _, f -> "f_${f.path}" },
                        ) { idx, folder ->
                            val checked = folder.tracks.isNotEmpty() && folder.tracks.all { it.id in selectedTrackIds }
                            PickerRow(
                                title = folder.name,
                                subtitle = folder.displayPath,
                                track = folder.representativeTrack,
                                checked = checked,
                                albumArtLoader = albumArtLoader,
                                showDivider = idx != filteredFolders.lastIndex,
                                trailingReserveDp = if (showRail) 30 else 16,
                                onClick = { toggleTracks(folder.tracks) },
                            )
                        }
                    }
                }

                if (showRail) {
                    AlphabetIndexRail(
                        letterToIndex = letterIndex,
                        onSelectIndex = { targetIdx ->
                            coroutineScope.launch { listState.scrollToItem(targetIdx) }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(vertical = 8.dp),
                    )
                }
            }
        }

        // Bottom Cancel | Done bar
        val canDone = selectedTrackIds.isNotEmpty()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.outerBackground)
                .height(60.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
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
                    .clickable(enabled = canDone) {
                        val idSet = selectedTrackIds.toSet()
                        val chosen = tracks.filter { it.id in idSet }
                        if (chosen.isNotEmpty()) {
                            onConfirm(chosen)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Done",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (canDone) palette.textPrimary else palette.textPrimary.copy(alpha = 0.38f),
                )
            }
        }
    }
}

@Composable
private fun PickerRow(
    title: String,
    subtitle: String,
    track: Track,
    checked: Boolean,
    albumArtLoader: AlbumArtLoader,
    showDivider: Boolean,
    trailingReserveDp: Int,
    onClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val artwork = rememberTrackArtwork(track = track, sizePx = 128, albumArtLoader = albumArtLoader)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 18.dp, end = trailingReserveDp.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OneUiCheckCircle(
                checked = checked,
                accentColor = palette.accentBlue,
                uncheckedBorderColor = palette.textSecondary.copy(alpha = 0.7f),
            )
            Spacer(modifier = Modifier.width(16.dp))
            TrackArtwork(
                artwork = artwork,
                shape = RoundedCornerShape(10.dp),
                showBorder = true,
                iconSize = 20.dp,
                modifier = Modifier.size(48.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 15.5.sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.5.sp,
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
                modifier = Modifier.padding(start = 118.dp, end = (trailingReserveDp + 6).dp),
            )
        }
    }
}
