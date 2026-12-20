package com.example.smusic.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.smusic.data.AlbumArtLoader
import com.example.smusic.data.LibraryGrouper
import com.example.smusic.data.model.PlaylistItem
import com.example.smusic.data.model.Track
import com.example.smusic.ui.theme.LocalSamsungPalette
import kotlinx.coroutines.launch

/**
 * Samsung Music 16.2.46.0 bottom-anchored One UI dialog to create/rename a playlist:
 * - Rounded 26dp card sitting cleanly above the keyboard
 * - Underlined input pre-filled & highlighted with auto-numbered default ("Playlist 001", ...)
 * - Split Cancel | Create footer with thin vertical divider
 */
@Composable
fun CreatePlaylistDialog(
    title: String = "Create playlist",
    initialName: String = "",
    confirmLabel: String = "Create",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    var textValue by remember(initialName) {
        mutableStateOf(
            TextFieldValue(
                text = initialName,
                selection = TextRange(0, initialName.length),
            ),
        )
    }
    val focusRequester = remember { FocusRequester() }
    val canConfirm = textValue.text.trim().isNotEmpty()
    val underlineColor = if (palette.isDark) palette.accentBlue else Color(0xFF4885FF)

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClick = onDismiss,
                )
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = palette.cardBackground,
                tonalElevation = 0.dp,
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = null, indication = null, onClick = {}),
            ) {
                Column(modifier = Modifier.padding(top = 24.dp, bottom = 14.dp)) {
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    BasicTextField(
                        value = textValue,
                        onValueChange = { textValue = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 17.sp,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Normal,
                        ),
                        cursorBrush = SolidColor(underlineColor),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (canConfirm) onConfirm(textValue.text.trim())
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .focusRequester(focusRequester),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .height(1.6.dp)
                            .background(underlineColor),
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(22.dp))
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
                                .width(1.dp)
                                .height(16.dp)
                                .background(palette.divider),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable(enabled = canConfirm) {
                                    onConfirm(textValue.text.trim())
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = confirmLabel,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary.copy(alpha = if (canConfirm) 1f else 0.35f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Samsung Music 16.2.46.0 full-screen "Add to" picker opened from a track's 3-dot -> "Add" menu.
 */
@Composable
fun AddToScreen(
    track: Track,
    userPlaylists: List<PlaylistItem>,
    albumArtLoader: AlbumArtLoader,
    onDismiss: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToFavorites: () -> Unit,
    onSelectPlaylist: (PlaylistItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)
    val palette = LocalSamsungPalette.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val letterIndex = remember(userPlaylists) {
        LibraryGrouper.buildAlphabetIndex(
            listOf("Create playlist", "Queue", "Favorite tracks") + userPlaylists.map { it.name },
        )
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
        ) {
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = SamsungIcons.Back,
                    contentDescription = "Back",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(25.dp),
                )
            }
            Text(
                text = "Add to",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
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
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                ) {
                    item(key = "add_to_create") {
                        AddToActionRow(
                            icon = SamsungIcons.Plus,
                            label = "Create playlist",
                            showDivider = true,
                            onClick = onCreatePlaylist,
                        )
                    }
                    item(key = "add_to_queue") {
                        AddToActionRow(
                            icon = SamsungIcons.Queue,
                            label = "Queue",
                            showDivider = true,
                            onClick = onAddToQueue,
                        )
                    }
                    item(key = "add_to_fav") {
                        AddToActionRow(
                            icon = SamsungIcons.HeartOutline,
                            label = "Favorite tracks",
                            showDivider = userPlaylists.isNotEmpty(),
                            onClick = onAddToFavorites,
                        )
                    }
                    items(userPlaylists, key = { it.key }) { pl ->
                        val art = rememberTrackArtwork(
                            track = pl.representativeTrack,
                            sizePx = 128,
                            albumArtLoader = albumArtLoader,
                        )
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectPlaylist(pl) }
                                    .padding(start = 18.dp, end = 34.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TrackArtwork(
                                    artwork = art,
                                    shape = RoundedCornerShape(12.dp),
                                    showBorder = true,
                                    iconSize = 22.dp,
                                    modifier = Modifier.size(48.dp),
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = pl.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            HorizontalDivider(
                                color = palette.divider,
                                thickness = 0.6.dp,
                                modifier = Modifier.padding(start = 82.dp, end = 34.dp),
                            )
                        }
                    }
                }

                AlphabetIndexRail(
                    letterToIndex = letterIndex,
                    onSelectIndex = { idx ->
                        coroutineScope.launch { listState.scrollToItem(idx) }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun AddToActionRow(
    icon: ImageVector,
    label: String,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 18.dp, end = 34.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .border(
                        width = 1.dp,
                        color = if (palette.isDark) Color(0xFF45454B) else Color(0xFFCFCFD4),
                        shape = RoundedCornerShape(12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showDivider) {
            HorizontalDivider(
                color = palette.divider,
                thickness = 0.6.dp,
                modifier = Modifier.padding(start = 82.dp, end = 34.dp),
            )
        }
    }
}

/**
 * Multi-select track picker dialog used by the Queue '+' Add tracks button.
 */
@Composable
fun AddTracksToQueueDialog(
    tracks: List<Track>,
    albumArtLoader: AlbumArtLoader,
    onDismiss: () -> Unit,
    onAddSelected: (List<Track>) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val selectedIds = remember { mutableStateListOf<Long>() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.cardBackground,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(vertical = 18.dp)) {
                Text(
                    text = if (selectedIds.isEmpty()) "Add tracks" else "${selectedIds.size} selected",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                ) {
                    items(tracks, key = { it.id }) { track ->
                        val checked = track.id in selectedIds
                        val art = rememberTrackArtwork(
                            track = track,
                            sizePx = 128,
                            albumArtLoader = albumArtLoader,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedIds.remove(track.id) else selectedIds.add(track.id)
                                }
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OneUiCheckCircle(
                                checked = checked,
                                accentColor = palette.accentBlue,
                                uncheckedBorderColor = palette.textSecondary.copy(alpha = 0.6f),
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            TrackArtwork(
                                artwork = art,
                                shape = RoundedCornerShape(8.dp),
                                showBorder = true,
                                iconSize = 18.dp,
                                modifier = Modifier.size(40.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = selectedIds.isNotEmpty(),
                        onClick = {
                            val selectedSet = selectedIds.toSet()
                            onAddSelected(tracks.filter { it.id in selectedSet })
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentBlue),
                    ) {
                        Text("Add", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun OneUiCheckCircle(
    checked: Boolean,
    accentColor: Color,
    uncheckedBorderColor: Color,
    modifier: Modifier = Modifier,
) {
    val bgColor by animateColorAsState(
        targetValue = if (checked) accentColor else Color.Transparent,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "check_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) accentColor else uncheckedBorderColor,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "check_border",
    )
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.5.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = checked,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.6f, animationSpec = tween(160, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(100)) + scaleOut(targetScale = 0.6f, animationSpec = tween(120)),
        ) {
            Icon(
                imageVector = SamsungIcons.Check,
                contentDescription = "Selected",
                tint = Color.White,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/**
 * Exact Samsung Music 16.2.46.0 bottom-anchored One UI confirmation sheet ("Delete 1 track?").
 * Rendered as a smooth in-window overlay so the bottom Edit action bar crossfades softly under
 * the scrim (~18% black) instead of abruptly snapping away behind a platform Dialog window.
 */
@Composable
fun ConfirmActionDialog(
    title: String,
    message: String? = null,
    confirmLabel: String,
    isDestructive: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val palette = LocalSamsungPalette.current
    val confirmColor = if (isDestructive) {
        if (palette.isDark) Color(0xFFFF5959) else Color(0xFFD93025)
    } else {
        palette.accentBlue
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(durationMillis = 260, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.18f))
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(durationMillis = 180, easing = FastOutSlowInEasing)),
            exit = slideOutVertically(
                targetOffsetY = { it / 2 },
                animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(durationMillis = 140, easing = FastOutSlowInEasing)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = palette.cardBackground,
                tonalElevation = 0.dp,
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = null, indication = null, onClick = {}),
            ) {
                Column(modifier = Modifier.padding(top = 24.dp, bottom = 14.dp)) {
                    Text(
                        text = title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Normal,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    if (!message.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = message,
                            fontSize = 14.sp,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(22.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(22.dp))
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
                                .width(0.8.dp)
                                .height(16.dp)
                                .background(palette.divider),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable(onClick = onConfirm),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = confirmLabel,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = confirmColor,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exact Samsung Music 16.2.46.0 bottom-anchored One UI "Processing..." sheet shown during
 * file deletion with the 4-dot orbiting blue/green One UI progress spinner.
 */
@Composable
fun ProcessingSheet(
    visible: Boolean,
    label: String = "Processing...",
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(durationMillis = 160, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = 140, easing = FastOutSlowInEasing)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.14f))
                    .clickable(interactionSource = null, indication = null, onClick = {}),
            )
        }
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(durationMillis = 160, easing = FastOutSlowInEasing)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(durationMillis = 140, easing = FastOutSlowInEasing)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = palette.cardBackground,
                tonalElevation = 0.dp,
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OneUiFourDotSpinner(modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.width(18.dp))
                    Text(
                        text = label,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        color = palette.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun OneUiFourDotSpinner(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "oneui_4dot")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "oneui_4dot_angle",
    )
    val dotColors = remember {
        listOf(
            Color(0xFF3E8AFF),
            Color(0xFF28C384),
            Color(0xFF2585F7),
            Color(0xFF3DC99B),
        )
    }
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val orbitRadius = size.minDimension * 0.28f
        val dotRadius = size.minDimension * 0.145f
        for (i in 0 until 4) {
            val rad = (angle + i * 90f) * (PI / 180.0)
            val dx = (cos(rad) * orbitRadius).toFloat()
            val dy = (sin(rad) * orbitRadius).toFloat()
            drawCircle(
                color = dotColors[i],
                radius = dotRadius,
                center = Offset(center.x + dx, center.y + dy),
            )
        }
    }
}

/**
 * Bottom-anchored One UI action sheet to set a track as phone ringtone, alarm, or notification
 * using Android's real RingtoneManager API (upgraded to full-screen SetAs screen in Block B).
 */
@Composable
fun SetAsQuickDialog(
    trackTitle: String,
    onDismiss: () -> Unit,
    onSelectTarget: (com.example.smusic.util.SetAsTarget) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClick = onDismiss,
                )
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = palette.cardBackground,
                tonalElevation = 0.dp,
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = null, indication = null, onClick = {}),
            ) {
                Column(modifier = Modifier.padding(top = 22.dp, bottom = 12.dp)) {
                    Text(
                        text = "Set as",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = trackTitle,
                        fontSize = 13.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    com.example.smusic.util.SetAsTarget.entries.forEachIndexed { idx, target ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectTarget(target) }
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = target.label,
                                fontSize = 16.sp,
                                color = palette.textPrimary,
                            )
                        }
                        if (idx != com.example.smusic.util.SetAsTarget.entries.lastIndex) {
                            HorizontalDivider(
                                color = palette.divider,
                                thickness = 0.6.dp,
                                modifier = Modifier.padding(horizontal = 24.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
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
                }
            }
        }
    }
}
