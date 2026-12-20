package com.example.smusic.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.smusic.data.AlbumArtLoader
import com.example.smusic.data.model.QueueSortOrder
import com.example.smusic.data.model.Track
import com.example.smusic.ui.components.NowPlayingBackdrop
import com.example.smusic.ui.components.NowPlayingBarsIcon
import com.example.smusic.ui.components.OneUiCheckCircle
import com.example.smusic.ui.components.PlaybackTransportSection
import com.example.smusic.ui.components.SamsungIcons
import com.example.smusic.ui.components.TrackArtwork
import com.example.smusic.ui.components.rememberTrackArtwork
import com.example.smusic.ui.theme.AdaptiveArtworkColors
import com.example.smusic.ui.theme.LocalSamsungPalette
import kotlinx.coroutines.flow.StateFlow

/**
 * Samsung Music Queue screen featuring:
 * - Playback order & 1/N counter
 * - '+' Add tracks picker dialog
 * - Edit mode (multi-select remove + drag-handle reorder on live ExoPlayer queue)
 * - Persistent bottom transport controls
 */
@Composable
fun QueueScreen(
    uiState: PlayerUiState,
    playbackPositionMs: StateFlow<Long>,
    adaptiveColors: AdaptiveArtworkColors,
    albumArtLoader: AlbumArtLoader,
    onBack: () -> Unit,
    onSelectQueueItem: (Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onRemoveQueueItems: (Set<Int>) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onSelectQueueSort: (QueueSortOrder) -> Unit,
    onAddTracksToQueue: (List<Track>) -> Unit,
    onToggleTrackFavorite: (Long) -> Unit,
    onAddTracksToPlaylist: (List<Track>) -> Unit,
    onShareTrack: (Track) -> Unit,
    onShareTracks: (List<Track>) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (String) -> Unit,
    onSetAs: (Track) -> Unit,
    onShowDetails: (Track) -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isEditMode by remember { mutableStateOf(false) }
    var showAddTracksDialog by remember { mutableStateOf(false) }
    var showEditMoreMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    val selectedQueueIndices = remember { mutableStateListOf<Int>() }
    val allSelected = isEditMode && uiState.queue.isNotEmpty() && selectedQueueIndices.size == uiState.queue.size

    BackHandler(onBack = {
        if (isEditMode) {
            isEditMode = false
            selectedQueueIndices.clear()
        } else {
            onBack()
        }
    })

    val palette = LocalSamsungPalette.current
    val listState = rememberLazyListState()
    val rootInteraction = remember { MutableInteractionSource() }
    val rowStepPx = with(LocalDensity.current) { 60.dp.toPx() }

    // Drag-reorder state
    var draggedPos by remember { mutableIntStateOf(-1) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(uiState.currentQueuePosition) {
        if (!isEditMode && uiState.currentQueuePosition in uiState.queue.indices) {
            listState.animateScrollToItem(uiState.currentQueuePosition)
        }
    }

    NowPlayingBackdrop(
        adaptiveColors = adaptiveColors,
        modifier = modifier.clickable(
            interactionSource = rootInteraction,
            indication = null,
            onClick = {},
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Top bar matching Samsung Music Queue toolbar exactly:
            // Normal: ∨ collapse | + Add & ✎ Edit
            // Edit:   (○ All) "Select tracks" / "N selected" | ⊖ Remove & ⋮ (NO "Done" button)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (isEditMode) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable {
                                    if (allSelected) {
                                        selectedQueueIndices.clear()
                                    } else {
                                        selectedQueueIndices.clear()
                                        selectedQueueIndices.addAll(uiState.queue.map { it.queueIndex })
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            OneUiCheckCircle(
                                checked = allSelected,
                                accentColor = palette.accentBlue,
                                uncheckedBorderColor = palette.textSecondary.copy(alpha = 0.7f),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "All",
                                fontSize = 11.sp,
                                lineHeight = 12.sp,
                                color = palette.textPrimary,
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (selectedQueueIndices.isEmpty()) {
                                "Select tracks"
                            } else {
                                "${selectedQueueIndices.size} selected"
                            },
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selectedQueueIndices.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    onRemoveQueueItems(selectedQueueIndices.toSet())
                                    selectedQueueIndices.clear()
                                    isEditMode = false
                                },
                            ) {
                                Icon(
                                    imageVector = SamsungIcons.RemoveCircle,
                                    contentDescription = "Remove",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                            Box {
                                IconButton(onClick = { showEditMoreMenu = true }) {
                                    Icon(
                                        imageVector = SamsungIcons.MoreVert,
                                        contentDescription = "More options",
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(23.dp),
                                    )
                                }
                                if (showEditMoreMenu) {
                                    // Exact Samsung Music 16.2.46.0 Queue Edit 3-dot (queue_edit_selected_3dot.png)
                                    DropdownMenu(
                                        expanded = true,
                                        onDismissRequest = { showEditMoreMenu = false },
                                        shape = RoundedCornerShape(26.dp),
                                        containerColor = palette.popupBackground,
                                        tonalElevation = 0.dp,
                                        shadowElevation = 12.dp,
                                        modifier = Modifier.widthIn(min = 168.dp),
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Add", fontSize = 15.5.sp, color = palette.textPrimary) },
                                            contentPadding = PaddingValues(horizontal = 24.dp),
                                            modifier = Modifier.height(44.dp),
                                            onClick = {
                                                showEditMoreMenu = false
                                                val chosen = selectedQueueIndices.toSet()
                                                val tracks = uiState.queue
                                                    .filter { it.queueIndex in chosen }
                                                    .mapNotNull { it.track }
                                                if (tracks.isNotEmpty()) {
                                                    onAddTracksToPlaylist(tracks)
                                                }
                                                selectedQueueIndices.clear()
                                                isEditMode = false
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Share", fontSize = 15.5.sp, color = palette.textPrimary) },
                                            contentPadding = PaddingValues(horizontal = 24.dp),
                                            modifier = Modifier.height(44.dp),
                                            onClick = {
                                                showEditMoreMenu = false
                                                val chosen = selectedQueueIndices.toSet()
                                                val tracks = uiState.queue
                                                    .filter { it.queueIndex in chosen }
                                                    .mapNotNull { it.track }
                                                if (tracks.isNotEmpty()) {
                                                    onShareTracks(tracks)
                                                }
                                                selectedQueueIndices.clear()
                                                isEditMode = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = SamsungIcons.ChevronDown,
                            contentDescription = "Close queue",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showAddTracksDialog = true },
                            enabled = uiState.sortedTracks.isNotEmpty(),
                        ) {
                            Icon(
                                imageVector = SamsungIcons.Plus,
                                contentDescription = "Add tracks",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                selectedQueueIndices.clear()
                                isEditMode = true
                            },
                            enabled = uiState.queue.isNotEmpty(),
                        ) {
                            Icon(
                                imageVector = SamsungIcons.Edit,
                                contentDescription = "Edit queue",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            // Sub-header: order mode (dimmed in edit mode matching Samsung Music) + 1/N counter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .graphicsLayer { alpha = if (isEditMode) 0.4f else 1f }
                            .clickable(enabled = !isEditMode) { showSortMenu = true }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    ) {
                        Icon(
                            imageVector = SamsungIcons.Sort,
                            contentDescription = "Sort queue",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uiState.queueSortOrder.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Normal,
                            color = palette.textSecondary,
                        )
                    }
                    // Exact Samsung Music 16.2.46.0 Queue sort dropdown (queue_sort.png)
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        shape = RoundedCornerShape(26.dp),
                        containerColor = palette.popupBackground,
                        tonalElevation = 0.dp,
                        shadowElevation = 12.dp,
                        modifier = Modifier.width(304.dp),
                    ) {
                        QueueSortOrder.entries.forEach { order ->
                            val isCurrent = order == uiState.queueSortOrder
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = order.label,
                                        fontSize = 15.5.sp,
                                        color = if (isCurrent) palette.accentBlue else palette.textPrimary,
                                        fontWeight = if (isCurrent) FontWeight.Medium else FontWeight.Normal,
                                    )
                                },
                                trailingIcon = if (isCurrent) {
                                    {
                                        Icon(
                                            imageVector = SamsungIcons.Check,
                                            contentDescription = "Selected",
                                            tint = palette.accentBlue,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                                contentPadding = PaddingValues(horizontal = 24.dp),
                                modifier = Modifier.height(44.dp),
                                onClick = {
                                    showSortMenu = false
                                    onSelectQueueSort(order)
                                },
                            )
                        }
                    }
                }

                val positionLabel = if (uiState.queue.isNotEmpty() && uiState.currentQueuePosition >= 0) {
                    "${uiState.currentQueuePosition + 1}/${uiState.queue.size}"
                } else {
                    "0/${uiState.queue.size}"
                }
                Text(
                    text = positionLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }

            // Queue list
            if (uiState.queue.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Queue is empty",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    itemsIndexed(
                        items = uiState.queue,
                        key = { _, entry -> "${entry.trackId ?: "id"}_${entry.queueIndex}" },
                    ) { position, entry ->
                        val isActive = position == uiState.currentQueuePosition
                        val isChecked = entry.queueIndex in selectedQueueIndices
                        val isBeingDragged = position == draggedPos
                        val canReorder = isEditMode && uiState.queueSortOrder == QueueSortOrder.CUSTOM && !uiState.isShuffleEnabled

                        QueueRow(
                            entry = entry,
                            isActive = isActive,
                            isPlaying = isActive && uiState.isPlaying,
                            isFavorite = entry.trackId != null && entry.trackId in uiState.favoriteTrackIds,
                            isEditMode = isEditMode,
                            isChecked = isChecked,
                            canReorder = canReorder,
                            dragTranslationY = if (isBeingDragged) dragAccumY else 0f,
                            albumArtLoader = albumArtLoader,
                            onClick = {
                                if (isEditMode) {
                                    if (isChecked) selectedQueueIndices.remove(entry.queueIndex)
                                    else selectedQueueIndices.add(entry.queueIndex)
                                } else {
                                    onSelectQueueItem(entry.queueIndex)
                                }
                            },
                            onShare = { entry.track?.let(onShareTrack) },
                            onShowDetails = { entry.track?.let(onShowDetails) },
                            onOpenAlbum = { entry.track?.let { onOpenAlbum(it.albumId) } },
                            onOpenArtist = { entry.track?.let { onOpenArtist(it.artist) } },
                            onSetAs = { entry.track?.let(onSetAs) },
                            onToggleCheck = {
                                if (isChecked) selectedQueueIndices.remove(entry.queueIndex)
                                else selectedQueueIndices.add(entry.queueIndex)
                            },
                            onDragStart = {
                                draggedPos = position
                                dragAccumY = 0f
                            },
                            onDragDelta = { deltaY ->
                                dragAccumY += deltaY
                                val currentPos = draggedPos
                                if (currentPos in uiState.queue.indices) {
                                    if (dragAccumY > rowStepPx && currentPos < uiState.queue.lastIndex) {
                                        val fromIdx = uiState.queue[currentPos].queueIndex
                                        val toIdx = uiState.queue[currentPos + 1].queueIndex
                                        onMoveQueueItem(fromIdx, toIdx)
                                        draggedPos = currentPos + 1
                                        dragAccumY -= rowStepPx
                                    } else if (dragAccumY < -rowStepPx && currentPos > 0) {
                                        val fromIdx = uiState.queue[currentPos].queueIndex
                                        val toIdx = uiState.queue[currentPos - 1].queueIndex
                                        onMoveQueueItem(fromIdx, toIdx)
                                        draggedPos = currentPos - 1
                                        dragAccumY += rowStepPx
                                    }
                                }
                            },
                            onDragEnd = {
                                draggedPos = -1
                                dragAccumY = 0f
                            },
                            modifier = Modifier.zIndex(if (isBeingDragged) 2f else 0f),
                        )
                    }
                }
            }

            // Persistent transport controls at bottom (matches Samsung Music — NO bottom remove bar)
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
                modifier = Modifier.padding(top = 6.dp, bottom = 36.dp),
            )
        }
    }

    if (showAddTracksDialog) {
        TrackPickerScreen(
            tracks = uiState.sortedTracks,
            albums = uiState.albums,
            artists = uiState.artists,
            folders = uiState.folders,
            albumArtLoader = albumArtLoader,
            onDismiss = { showAddTracksDialog = false },
            onConfirm = { selected ->
                showAddTracksDialog = false
                onAddTracksToQueue(selected)
            },
        )
    }
}

@Composable
private fun QueueRow(
    entry: QueueEntry,
    isActive: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    isEditMode: Boolean,
    isChecked: Boolean,
    canReorder: Boolean,
    dragTranslationY: Float,
    albumArtLoader: AlbumArtLoader,
    onClick: () -> Unit,
    onShare: () -> Unit,
    onShowDetails: () -> Unit,
    onOpenAlbum: () -> Unit,
    onOpenArtist: () -> Unit,
    onSetAs: () -> Unit,
    onToggleCheck: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    var menuExpanded by remember { mutableStateOf(false) }
    val artwork = rememberTrackArtwork(
        track = entry.track,
        sizePx = 128,
        albumArtLoader = albumArtLoader,
    )
    val titleColor = if (isActive) palette.accentBlue else palette.textPrimary
    val subtitleColor = if (isActive) palette.accentBlue else palette.textSecondary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = dragTranslationY }
            .clickable(onClick = onClick)
            .padding(start = if (isEditMode) 8.dp else 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isEditMode) {
            Box(
                modifier = Modifier
                    .clickable(onClick = onToggleCheck)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                OneUiCheckCircle(
                    checked = isChecked,
                    accentColor = palette.accentBlue,
                    uncheckedBorderColor = palette.textSecondary.copy(alpha = 0.65f),
                )
            }
        }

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
                text = entry.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = entry.artist,
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!isEditMode && isActive && isPlaying) {
            Spacer(modifier = Modifier.width(8.dp))
            NowPlayingBarsIcon(
                isPlaying = true,
                color = if (palette.isDark) palette.accentBlue else Color(0xFF4885FF),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }

        if (canReorder) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .pointerInput(entry.queueIndex) {
                        detectVerticalDragGestures(
                            onDragStart = { onDragStart() },
                            onDragEnd = { onDragEnd() },
                            onDragCancel = { onDragEnd() },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                onDragDelta(dragAmount)
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SamsungIcons.ReorderChevrons,
                    contentDescription = "Drag to reorder",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else if (!isEditMode) {
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = SamsungIcons.MoreVert,
                        contentDescription = "Track options",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(21.dp),
                    )
                }
                if (menuExpanded && entry.track != null) {
                    // Exact Samsung Music 16.2.46.0 Queue row 3-dot order (queue_item_3dot.png)
                    DropdownMenu(
                        expanded = true,
                        onDismissRequest = { menuExpanded = false },
                        shape = RoundedCornerShape(26.dp),
                        containerColor = palette.popupBackground,
                        tonalElevation = 0.dp,
                        shadowElevation = 12.dp,
                        modifier = Modifier.widthIn(min = 168.dp),
                    ) {
                        DropdownMenuItem(
                            text = { Text("Share", fontSize = 15.5.sp, color = palette.textPrimary) },
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            modifier = Modifier.height(44.dp),
                            onClick = { menuExpanded = false; onShare() },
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
    }
}
