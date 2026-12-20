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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smusic.data.AlbumArtLoader
import com.example.smusic.data.LibraryGrouper
import com.example.smusic.data.model.FolderItem
import com.example.smusic.ui.components.AlphabetIndexRail
import com.example.smusic.ui.components.FolderArtworkThumbnail
import com.example.smusic.ui.components.OneUiCheckCircle
import com.example.smusic.ui.theme.LocalSamsungPalette
import kotlinx.coroutines.launch

/**
 * Exact Samsung Music 16.2.46.0 "Hide folders" screen (matches folders_hide.png):
 * - Top bar: (○ All)  "Select folders"  "Apply"
 * - Checked folders are HIDDEN from Folders tab & library queries
 * - Rounded card list with folder thumbnail badges and A-Z index rail
 */
@Composable
fun HideFoldersScreen(
    allFolders: List<FolderItem>,
    currentlyHiddenPaths: Set<String>,
    albumArtLoader: AlbumArtLoader,
    onDismiss: () -> Unit,
    onApply: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)
    val palette = LocalSamsungPalette.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val hiddenSelection = remember(allFolders, currentlyHiddenPaths) {
        mutableStateListOf<String>().apply {
            addAll(currentlyHiddenPaths.filter { p -> allFolders.any { it.path == p } })
        }
    }
    val allSelected = allFolders.isNotEmpty() && hiddenSelection.size == allFolders.size
    val letterIndex = remember(allFolders) {
        LibraryGrouper.buildAlphabetIndex(allFolders.map { it.name })
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.outerBackground)
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(72.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable {
                            hiddenSelection.clear()
                            if (!allSelected) hiddenSelection.addAll(allFolders.map { it.path })
                        }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    OneUiCheckCircle(
                        checked = allSelected,
                        accentColor = palette.accentBlue,
                        uncheckedBorderColor = palette.textSecondary.copy(alpha = 0.75f),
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
                    text = if (hiddenSelection.isEmpty()) "Select folders" else "${hiddenSelection.size} selected",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "Apply",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                modifier = Modifier
                    .clickable { onApply(hiddenSelection.toSet()) }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }

        Surface(
            color = palette.cardBackground,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (allFolders.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No folders found", color = palette.textSecondary)
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp),
                    ) {
                        itemsIndexed(
                            items = allFolders,
                            key = { _, f -> f.path },
                        ) { idx, folder ->
                            val isChecked = folder.path in hiddenSelection
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (isChecked) hiddenSelection.remove(folder.path)
                                            else hiddenSelection.add(folder.path)
                                        }
                                        .padding(start = 18.dp, end = 34.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OneUiCheckCircle(
                                        checked = isChecked,
                                        accentColor = palette.accentBlue,
                                        uncheckedBorderColor = palette.textSecondary.copy(alpha = 0.7f),
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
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
                                if (idx != allFolders.lastIndex) {
                                    HorizontalDivider(
                                        color = palette.divider,
                                        thickness = 0.6.dp,
                                        modifier = Modifier.padding(start = 122.dp, end = 34.dp),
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
                            .padding(vertical = 12.dp),
                    )
                }
            }
        }
    }
}
