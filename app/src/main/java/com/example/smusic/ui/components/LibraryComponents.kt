package com.example.smusic.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.smusic.data.AlbumArtLoader
import com.example.smusic.data.LibraryGrouper
import com.example.smusic.data.model.AlbumItem
import com.example.smusic.data.model.LibraryTab
import com.example.smusic.data.model.Track
import com.example.smusic.ui.theme.LocalSamsungPalette
import com.example.smusic.ui.theme.SamsungTabFontFamily
import com.example.smusic.util.formatDuration
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import kotlin.math.abs

/**
 * Samsung One UI scrollable, center-snapping tab bar.
 *
 * Exact measured parity with Samsung Music 16.2.46.0:
 * - Every adjacent pair of visible tab labels has an identical visual gap (~41px / 23.4dp),
 *   regardless of word length ("Favorites" vs "Artists").
 * - Each LazyRow slot keeps a constant layout width (fullWidth * inactiveScale + 23.4dp) so
 *   dragging and flinging trigger ZERO relayout passes; exact center expansion is handled by
 *   a continuous cumulative-expansion GPU translationX integral (F[i] - F_center).
 */
@Composable
fun OneUiTabBar(
    tabs: List<LibraryTab>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex + 1)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    var hasCenteredOnce by remember { mutableStateOf(false) }
    var programmaticScroll by remember { mutableStateOf(false) }
    var lastCommittedFromDrag by remember { mutableIntStateOf(-1) }

    val tabFontSize = with(density) { 22.8.dp.toSp() }
    val inactiveScale = 0.59f
    val inactiveAlpha = if (palette.isDark) 0.48f else 0.46f
    val tabGapDp = 23.4.dp
    val tabGapPx = with(density) { tabGapDp.toPx() }
    val stepPx = with(density) { 64.dp.toPx() }

    // Pre-measure every tab's unscaled natural text width once (pure math, zero layout flicker)
    val textWidthsPx = remember(tabs, tabFontSize) {
        val style = TextStyle(
            fontFamily = SamsungTabFontFamily,
            fontSize = tabFontSize,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.35).sp,
        )
        FloatArray(tabs.size) { i ->
            textMeasurer.measure(text = tabs[i].label, style = style, maxLines = 1, softWrap = false).size.width.toFloat()
        }
    }
    val slotWidthsPx = remember(textWidthsPx, tabGapPx) {
        FloatArray(tabs.size) { i -> textWidthsPx[i] * inactiveScale + tabGapPx }
    }

    val snapBehavior = rememberSnapFlingBehavior(
        lazyListState = listState,
        snapPosition = SnapPosition.Center,
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
    ) {
        val halfWidthPx = with(density) { (maxWidth / 2).toPx() }
        val firstHalfPx = slotWidthsPx.firstOrNull()?.div(2f) ?: with(density) { 40.dp.toPx() }
        val lastHalfPx = slotWidthsPx.lastOrNull()?.div(2f) ?: with(density) { 40.dp.toPx() }
        val startSpacerDp = with(density) { (halfWidthPx - firstHalfPx).coerceAtLeast(0f).toDp() }
        val endSpacerDp = with(density) { (halfWidthPx - lastHalfPx).coerceAtLeast(0f).toDp() }
        val selectedSlotWidthPx = slotWidthsPx.getOrNull(selectedIndex)

        fun centerScrollOffsetFor(widthPx: Int): Int =
            ((widthPx / 2f) - halfWidthPx).roundToInt()

        // Sync pager swipe / tap -> tab bar cleanly
        LaunchedEffect(selectedIndex, selectedSlotWidthPx, halfWidthPx, startSpacerDp) {
            if (selectedIndex == lastCommittedFromDrag) {
                lastCommittedFromDrag = -1
                return@LaunchedEffect
            }
            if (selectedIndex in tabs.indices && selectedSlotWidthPx != null && !listState.isScrollInProgress) {
                val targetItemIndex = selectedIndex + 1
                val scrollOffset = centerScrollOffsetFor(selectedSlotWidthPx.roundToInt())
                programmaticScroll = true
                try {
                    if (!hasCenteredOnce) {
                        listState.scrollToItem(
                            index = targetItemIndex,
                            scrollOffset = scrollOffset,
                        )
                        hasCenteredOnce = true
                    } else {
                        listState.animateScrollToItem(
                            index = targetItemIndex,
                            scrollOffset = scrollOffset,
                        )
                    }
                } finally {
                    programmaticScroll = false
                }
            }
        }

        // Whenever user drag/fling settles: always snap the nearest TAB dead-center, then commit page switch.
        LaunchedEffect(listState, tabs.size, halfWidthPx) {
            snapshotFlow {
                hasCenteredOnce && !programmaticScroll && !listState.isScrollInProgress
            }
                .distinctUntilChanged()
                .collect { settled ->
                    if (!settled) return@collect
                    val info = listState.layoutInfo
                    val tabItems = info.visibleItemsInfo.filter { it.index in 1..tabs.size }
                    val nearestItem = tabItems.minByOrNull { item ->
                        abs((item.offset + item.size / 2f) - halfWidthPx)
                    } ?: return@collect
                    val nearestTab = nearestItem.index - 1
                    val deltaPx = (nearestItem.offset + nearestItem.size / 2f) - halfWidthPx
                    if (abs(deltaPx) > 1.5f) {
                        programmaticScroll = true
                        try {
                            listState.animateScrollToItem(
                                index = nearestItem.index,
                                scrollOffset = centerScrollOffsetFor(nearestItem.size),
                            )
                        } finally {
                            programmaticScroll = false
                        }
                    }
                    if (nearestTab in tabs.indices && nearestTab != currentSelectedIndex) {
                        lastCommittedFromDrag = nearestTab
                        onSelectTab(nearestTab)
                    }
                }
        }

        LazyRow(
            state = listState,
            flingBehavior = snapBehavior,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            contentPadding = PaddingValues(0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "tab_start_spacer") {
                Spacer(modifier = Modifier.width(startSpacerDp))
            }
            itemsIndexed(
                items = tabs,
                key = { _, tab -> tab.name },
            ) { index, tab ->
                val listItemIndex = index + 1
                val slotWidthDp = with(density) { slotWidthsPx[index].toDp() }
                Box(
                    modifier = Modifier
                        .width(slotWidthDp)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            onClick = { onSelectTab(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tab.label,
                        fontFamily = SamsungTabFontFamily,
                        color = if (palette.isDark) Color.White else Color.Black,
                        fontSize = tabFontSize,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = (-0.35).sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .wrapContentWidth(unbounded = true)
                            .graphicsLayer {
                                val visible = listState.layoutInfo.visibleItemsInfo
                                // Compute closeness and extra width growth for every visible tab once in draw phase
                                val extras = FloatArray(tabs.size)
                                var leftIdx = -1
                                var leftCenter = Float.NEGATIVE_INFINITY
                                var rightIdx = -1
                                var rightCenter = Float.POSITIVE_INFINITY
                                for (v in visible) {
                                    val tIdx = v.index - 1
                                    if (tIdx in tabs.indices) {
                                        val c = v.offset + v.size / 2f
                                        val close = (1f - (abs(c - halfWidthPx) / stepPx)).coerceIn(0f, 1f)
                                        extras[tIdx] = textWidthsPx[tIdx] * (1f - inactiveScale) * close
                                        if (c <= halfWidthPx && c > leftCenter) {
                                            leftCenter = c
                                            leftIdx = tIdx
                                        }
                                        if (c >= halfWidthPx && c < rightCenter) {
                                            rightCenter = c
                                            rightIdx = tIdx
                                        }
                                    }
                                }
                                // Cumulative expansion F[k] = sum_{m < k} extra[m] + extra[k] / 2
                                val cumF = FloatArray(tabs.size)
                                var running = 0f
                                for (k in tabs.indices) {
                                    cumF[k] = running + extras[k] / 2f
                                    running += extras[k]
                                }
                                val fCenter = when {
                                    leftIdx >= 0 && rightIdx >= 0 && leftIdx != rightIdx -> {
                                        val frac = ((halfWidthPx - leftCenter) / (rightCenter - leftCenter)).coerceIn(0f, 1f)
                                        lerp(cumF[leftIdx], cumF[rightIdx], frac)
                                    }
                                    leftIdx >= 0 -> cumF[leftIdx]
                                    rightIdx >= 0 -> cumF[rightIdx]
                                    else -> cumF.getOrElse(selectedIndex) { 0f }
                                }
                                val item = visible.firstOrNull { it.index == listItemIndex }
                                val closeness = if (item != null) {
                                    val itemCenter = item.offset + item.size / 2f
                                    (1f - (abs(itemCenter - halfWidthPx) / stepPx)).coerceIn(0f, 1f)
                                } else if (index == selectedIndex) {
                                    1f
                                } else {
                                    0f
                                }
                                val s = lerp(inactiveScale, 1f, closeness)
                                scaleX = s
                                scaleY = s
                                alpha = lerp(inactiveAlpha, 1f, closeness)
                                translationX = cumF[index] - fCenter
                                transformOrigin = TransformOrigin.Center
                            },
                    )
                }
            }
            item(key = "tab_end_spacer") {
                Spacer(modifier = Modifier.width(endSpacerDp))
            }
        }
    }
}

/**
 * Samsung Music list header: Sort dropdown on left + circular Shuffle & Play-All buttons on right.
 */
@Composable
fun <T> ListActionHeader(
    sortLabel: String?,
    sortOptions: List<Pair<T, String>>,
    selectedSort: T?,
    onSelectSort: ((T) -> Unit)?,
    showPlayButtons: Boolean,
    hasItems: Boolean,
    onShufflePlay: () -> Unit,
    onPlayAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val pillBg = if (palette.isDark) Color(0xFF28282E) else Color(0xFFEEEEF1)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = 20.dp, end = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (sortLabel != null && sortOptions.isNotEmpty() && onSelectSort != null) {
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { sortMenuExpanded = true }
                        .padding(vertical = 6.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = SamsungIcons.Sort,
                        contentDescription = "Sort",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = sortLabel,
                        fontSize = 13.sp,
                        color = palette.textSecondary,
                    )
                }

                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false },
                    shape = RoundedCornerShape(26.dp),
                    containerColor = palette.popupBackground,
                    tonalElevation = 0.dp,
                    shadowElevation = 12.dp,
                    modifier = Modifier.width(184.dp),
                ) {
                    sortOptions.forEach { (option, label) ->
                        val isCurrent = option == selectedSort
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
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
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 0.dp),
                            modifier = Modifier.height(44.dp),
                            onClick = {
                                sortMenuExpanded = false
                                onSelectSort(option)
                            },
                        )
                    }
                }
            }
        } else if (sortLabel != null) {
            Row(
                modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (sortLabel == "Name" || sortLabel == "Custom order") {
                    Icon(
                        imageVector = SamsungIcons.Sort,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = sortLabel,
                    fontSize = 13.sp,
                    color = palette.textSecondary,
                )
            }
        } else {
            Spacer(modifier = Modifier.width(1.dp))
        }

        if (showPlayButtons) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = pillBg,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(enabled = hasItems, onClick = onShufflePlay),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = SamsungIcons.ShuffleOn,
                            contentDescription = "Shuffle play",
                            tint = palette.textPrimary.copy(alpha = if (hasItems) 1f else 0.35f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = pillBg,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(enabled = hasItems, onClick = onPlayAll),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = SamsungIcons.Play,
                            contentDescription = "Play all",
                            tint = palette.textPrimary.copy(alpha = if (hasItems) 1f else 0.35f),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Samsung Music track row with bordered 48dp artwork, blue active highlight,
 * equalizer bars indicator, inset divider, and working overflow menu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryTrackRow(
    track: Track,
    isSelected: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    albumArtLoader: AlbumArtLoader,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShowDetails: () -> Unit,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onDeleteTrack: (() -> Unit)? = null,
    onShareTrack: (() -> Unit)? = null,
    onOpenAlbum: (() -> Unit)? = null,
    onOpenArtist: (() -> Unit)? = null,
    onSetAs: (() -> Unit)? = null,
    isEditMode: Boolean = false,
    isChecked: Boolean = false,
    editProgressProvider: (() -> Float)? = null,
    onLongClick: (() -> Unit)? = null,
    showDivider: Boolean = true,
    trackNumberPrefix: Int? = null,
    showArtwork: Boolean = true,
    showDurationInsteadOfArtist: Boolean = false,
    titleOverride: String? = null,
    trailingReserveWidthDp: Int = 20,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    val artwork = if (showArtwork) {
        rememberTrackArtwork(track = track, sizePx = 128, albumArtLoader = albumArtLoader)
    } else {
        null
    }
    var menuExpanded by remember { mutableStateOf(false) }

    val titleColor = if (isSelected) palette.accentBlue else palette.textPrimary
    val subtitleColor = if (isSelected) palette.accentBlue else palette.textSecondary
    val density = LocalDensity.current
    val editShiftPx = remember(density) { with(density) { 38.dp.toPx() } }
    val progressFn: () -> Float = editProgressProvider ?: { if (isEditMode) 1f else 0f }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
                .padding(
                    start = 18.dp,
                    end = trailingReserveWidthDp.dp,
                    top = 6.dp,
                    bottom = 6.dp,
                ),
        ) {
            // Pure GPU-faded/scaled checkbox (zero measure/layout cost per frame!)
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

            // Row content slides horizontally via pure GPU translationX (zero relayout!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationX = progressFn() * editShiftPx
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
            if (showArtwork) {
                TrackArtwork(
                    artwork = artwork,
                    shape = RoundedCornerShape(10.dp),
                    showBorder = true,
                    iconSize = 22.dp,
                    modifier = Modifier.size(48.dp),
                )
                Spacer(modifier = Modifier.width(16.dp))
            } else if (trackNumberPrefix != null) {
                Text(
                    text = if (trackNumberPrefix > 0) trackNumberPrefix.toString() else "-",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isSelected) palette.accentBlue else palette.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(28.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titleOverride ?: track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Normal,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!showDurationInsteadOfArtist) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (showDurationInsteadOfArtist && !(isSelected && isPlaying)) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatDuration(track.durationMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isSelected) palette.accentBlue else palette.textSecondary,
                )
            }

            if (isSelected && isPlaying) {
                Spacer(modifier = Modifier.width(8.dp))
                NowPlayingBarsIcon(
                    isPlaying = true,
                    color = if (palette.isDark) palette.accentBlue else Color(0xFF4885FF),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }

            // Trailing 3-dot stays mounted & fades out purely on GPU layer
            Box(
                modifier = Modifier.graphicsLayer {
                    val p = progressFn()
                    alpha = (1f - p * 1.4f).coerceIn(0f, 1f)
                },
            ) {
                Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    enabled = !isEditMode,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = SamsungIcons.MoreVert,
                        contentDescription = "Track options",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(21.dp),
                    )
                }

                OneUiDropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    minWidth = 168.dp,
                ) {
                    // Exact Samsung Music 16.2.46.0 Track 3-dot order (09_track_menu.png)
                    if (onAddToPlaylist != null) {
                        OneUiDropdownMenuItem(
                            text = "Add",
                            onClick = {
                                menuExpanded = false
                                onAddToPlaylist()
                            },
                        )
                    }
                    if (onRemoveFromPlaylist != null) {
                        OneUiDropdownMenuItem(
                            text = "Remove from playlist",
                            onClick = {
                                menuExpanded = false
                                onRemoveFromPlaylist()
                            },
                        )
                    }
                    if (onDeleteTrack != null) {
                        OneUiDropdownMenuItem(
                            text = "Delete",
                            onClick = {
                                menuExpanded = false
                                onDeleteTrack()
                            },
                        )
                    }
                    if (onShareTrack != null) {
                        OneUiDropdownMenuItem(
                            text = "Share",
                            onClick = {
                                menuExpanded = false
                                onShareTrack()
                            },
                        )
                    }
                    OneUiDropdownMenuItem(
                        text = "Track details",
                        onClick = {
                            menuExpanded = false
                            onShowDetails()
                        },
                    )
                    if (onOpenAlbum != null) {
                        OneUiDropdownMenuItem(
                            text = "Album",
                            onClick = {
                                menuExpanded = false
                                onOpenAlbum()
                            },
                        )
                    }
                    if (onOpenArtist != null) {
                        OneUiDropdownMenuItem(
                            text = "Artist",
                            onClick = {
                                menuExpanded = false
                                onOpenArtist()
                            },
                        )
                    }
                    if (onSetAs != null) {
                        OneUiDropdownMenuItem(
                            text = "Set as",
                            onClick = {
                                menuExpanded = false
                                onSetAs()
                            },
                        )
                    }
                }
            }
            }
            }
        }

        // Keep trailing 3-dot width fixed during Edit mode by shifting only via graphicsLayer
        if (showDivider) {
            HorizontalDivider(
                color = palette.divider,
                thickness = 0.6.dp,
                modifier = Modifier.padding(
                    start = if (showArtwork) 82.dp else 58.dp,
                    end = (trailingReserveWidthDp + 8).dp,
                ),
            )
        }
    }
}

/**
 * Album grid card matching Samsung Music 16.2.46.0's 2-column Albums tab.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumGridCard(
    album: AlbumItem,
    albumArtLoader: AlbumArtLoader,
    onClick: () -> Unit,
    isEditMode: Boolean = false,
    isChecked: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    val artwork = rememberTrackArtwork(
        track = album.representativeTrack,
        sizePx = 320,
        albumArtLoader = albumArtLoader,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        ) {
            TrackArtwork(
                artwork = artwork,
                shape = RoundedCornerShape(16.dp),
                showBorder = true,
                iconSize = 44.dp,
                modifier = Modifier.fillMaxSize(),
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = isEditMode,
                enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.7f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.7f, animationSpec = tween(140)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
            ) {
                OneUiCardCheckBadge(checked = isChecked)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Normal,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(modifier = Modifier.height(2.dp))
        val countLabel = if (album.trackCount == 1) "1 track" else "${album.trackCount} tracks"
        Text(
            text = "${album.artist} | $countLabel",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/**
 * 48dp folder thumbnail with a small crisp folder badge in the bottom-right corner.
 */
@Composable
fun FolderArtworkThumbnail(
    track: Track,
    albumArtLoader: AlbumArtLoader,
    modifier: Modifier = Modifier,
) {
    val artwork = rememberTrackArtwork(track = track, sizePx = 128, albumArtLoader = albumArtLoader)
    Box(modifier = modifier.size(48.dp)) {
        TrackArtwork(
            artwork = artwork,
            shape = RoundedCornerShape(10.dp),
            showBorder = true,
            iconSize = 22.dp,
            modifier = Modifier.matchParentSize(),
        )
        // Clean white outlined folder tucked at bottom-right with subtle shadow (no heavy dark box)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 3.dp, bottom = 3.dp)
                .size(15.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = SamsungIcons.FolderOutline,
                contentDescription = null,
                tint = Color.Black.copy(alpha = 0.56f),
                modifier = Modifier
                    .size(15.dp)
                    .graphicsLayer {
                        translationY = 1.4f
                    },
            )
            Icon(
                imageVector = SamsungIcons.FolderOutline,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

/**
 * Interactive A–Z fast-scroll rail with floating letter preview bubble.
 */
@Composable
fun AlphabetIndexRail(
    letterToIndex: Map<String, Int>,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    val letters = LibraryGrouper.ALPHABET_LETTERS
    var railHeightPx by remember { mutableStateOf(1) }
    var activeLetter by remember { mutableStateOf<String?>(null) }

    fun handleTouchY(y: Float) {
        if (railHeightPx <= 0 || letterToIndex.isEmpty()) return
        val fraction = (y / railHeightPx.toFloat()).coerceIn(0f, 0.999f)
        val letterIdx = (fraction * letters.size).toInt().coerceIn(0, letters.lastIndex)
        val letter = letters[letterIdx]
        activeLetter = letter

        val target = letterToIndex[letter]
            ?: letters.subList(letterIdx, letters.size).firstNotNullOfOrNull { letterToIndex[it] }
            ?: letters.subList(0, letterIdx).reversed().firstNotNullOfOrNull { letterToIndex[it] }
        if (target != null) {
            onSelectIndex(target)
        }
    }

    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = activeLetter != null,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 44.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = palette.accentBlue,
                shadowElevation = 6.dp,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = activeLetter.orEmpty(),
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp, top = 4.dp, bottom = 4.dp)
                .width(21.5.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.75.dp))
                .background(
                    if (palette.isDark) Color(0xFF28282D).copy(alpha = 0.88f)
                    else Color(0xFFECECEF).copy(alpha = 0.94f),
                )
                .padding(vertical = 8.dp)
                .onSizeChanged { railHeightPx = it.height }
                .pointerInput(letterToIndex) {
                    detectTapGestures(
                        onPress = { offset ->
                            handleTouchY(offset.y)
                            tryAwaitRelease()
                            activeLetter = null
                        },
                    )
                }
                .pointerInput(letterToIndex) {
                    detectVerticalDragGestures(
                        onDragStart = { offset -> handleTouchY(offset.y) },
                        onDragEnd = { activeLetter = null },
                        onDragCancel = { activeLetter = null },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            handleTouchY(change.position.y)
                        },
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            val letterFontSize = with(LocalDensity.current) { 11.4.dp.toSp() }
            val activeLetterTint = if (palette.isDark) Color(0xFFD0D0D6) else Color(0xFF5A5A60)
            letters.forEach { letter ->
                val hasItems = letter in letterToIndex
                Text(
                    text = letter,
                    fontFamily = SamsungTabFontFamily,
                    fontSize = letterFontSize,
                    lineHeight = letterFontSize,
                    fontWeight = if (activeLetter == letter) FontWeight.Bold else FontWeight.Normal,
                    color = when {
                        activeLetter == letter -> palette.accentBlue
                        hasItems -> activeLetterTint
                        else -> activeLetterTint.copy(alpha = 0.45f)
                    },
                )
            }
        }
    }
}

/**
 * Tracks whether Samsung Music's floating scroll-to-top button should be visible:
 * appears while scrolling past the top, stays briefly after settling, then fades out.
 */
@Composable
fun rememberShowScrollToTop(
    isScrollInProgress: Boolean,
    canScrollBackward: Boolean,
): Boolean {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(isScrollInProgress, canScrollBackward) {
        if (!canScrollBackward) {
            visible = false
        } else if (isScrollInProgress) {
            visible = true
        } else if (visible) {
            delay(1500L)
            visible = false
        }
    }
    return visible
}

/**
 * Samsung Music 16.2.46.0 circular floating scroll-to-top ("go up") button.
 */
@Composable
fun ScrollToTopButton(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.85f, animationSpec = tween(140)),
        exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.85f, animationSpec = tween(220)),
        modifier = modifier,
    ) {
        Surface(
            shape = CircleShape,
            color = if (palette.isDark) Color(0xFF2B2B30) else Color.White,
            shadowElevation = 4.dp,
            modifier = Modifier
                .size(40.dp)
                .border(0.6.dp, palette.divider, CircleShape)
                .clip(CircleShape)
                .clickable(onClick = onClick),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = SamsungIcons.ScrollToTop,
                    contentDescription = "Scroll to top",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * Subtle right-edge draggable scrollbar thumb matching Samsung Music 16.2.46.0 Albums grid.
 * Appears while scrolling or dragging, then auto-fades when idle.
 */
@Composable
fun VerticalGridFastScrollbar(
    gridState: LazyGridState,
    totalItems: Int,
    columns: Int = 2,
    bottomPaddingDp: Int = 78,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val totalRows = ((totalItems + columns - 1) / columns).coerceAtLeast(1)

    var trackHeightPx by remember { mutableIntStateOf(0) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var showThumb by remember { mutableStateOf(false) }

    val canScroll = gridState.canScrollForward || gridState.canScrollBackward
    LaunchedEffect(gridState.isScrollInProgress, isDragging, canScroll) {
        if (!canScroll) {
            showThumb = false
        } else if (gridState.isScrollInProgress || isDragging) {
            showThumb = true
        } else if (showThumb) {
            delay(1200L)
            showThumb = false
        }
    }

    val scrollFraction = if (isDragging) {
        dragFraction
    } else {
        val visibleRows = (gridState.layoutInfo.visibleItemsInfo.size / columns).coerceAtLeast(1)
        val maxFirstRow = (totalRows - visibleRows).coerceAtLeast(1)
        val firstRow = gridState.firstVisibleItemIndex / columns
        val rowProgress = if (gridState.firstVisibleItemScrollOffset > 0) {
            (gridState.firstVisibleItemScrollOffset / with(density) { 210.dp.toPx() }).coerceIn(0f, 1f)
        } else {
            0f
        }
        ((firstRow + rowProgress) / maxFirstRow.toFloat()).coerceIn(0f, 1f)
    }

    val thumbHeightDp = 56.dp
    val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
    val usableHeightPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
    val thumbOffsetY = (scrollFraction * usableHeightPx).roundToInt()

    fun scrubToY(yPx: Float) {
        val f = ((yPx - thumbHeightPx / 2f) / usableHeightPx).coerceIn(0f, 1f)
        dragFraction = f
        val targetRow = (f * (totalRows - 1)).roundToInt()
        val targetIdx = (targetRow * columns).coerceIn(0, (totalItems - 1).coerceAtLeast(0))
        coroutineScope.launch { gridState.scrollToItem(targetIdx) }
    }

    if (!canScroll && !showThumb) return

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(28.dp)
            .padding(top = 8.dp, bottom = bottomPaddingDp.dp)
            .onSizeChanged { trackHeightPx = it.height }
            .pointerInput(totalItems, columns, trackHeightPx) {
                detectTapGestures { offset ->
                    isDragging = true
                    scrubToY(offset.y)
                    isDragging = false
                }
            }
            .pointerInput(totalItems, columns, trackHeightPx) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        scrubToY(offset.y)
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        scrubToY(change.position.y)
                    },
                )
            },
        contentAlignment = Alignment.TopEnd,
    ) {
        AnimatedVisibility(
            visible = showThumb,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(320)),
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, thumbOffsetY) }
                    .padding(end = 4.dp)
                    .width(if (isDragging) 6.dp else 4.dp)
                    .height(thumbHeightDp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (palette.isDark) {
                            Color.White.copy(alpha = if (isDragging) 0.65f else 0.42f)
                        } else {
                            Color(0xFFBDBDC4).copy(alpha = if (isDragging) 0.85f else 0.65f)
                        },
                    ),
            )
        }
    }
}
