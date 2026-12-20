package com.example.smusic.ui.components

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.smusic.data.AlbumArtLoader
import com.example.smusic.data.TrackDetails
import com.example.smusic.ui.theme.LocalSamsungPalette
import com.example.smusic.util.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLEncoder

/**
 * Full-screen Samsung Music 16.2.46.0 "Details" page (MediaInfoActivity layout):
 * - Top bar: < Details | Edit tags (pencil) | Web search (globe+magnifier)
 * - Centered 131dp artwork with circular white edit-cover badge
 * - Title + Artist
 * - Single rounded card with Album, Genre, Track length, Recording date,
 *   Track number, Format, Size, and Path.
 */
@Composable
fun TrackDetailsScreen(
    details: TrackDetails,
    albumArtLoader: AlbumArtLoader,
    onDismiss: () -> Unit,
    onTagsUpdated: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)
    val palette = LocalSamsungPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentTitle by remember(details) { mutableStateOf(details.title) }
    var currentArtist by remember(details) { mutableStateOf(details.artist) }
    var currentAlbum by remember(details) { mutableStateOf(details.album) }
    var currentYear by remember(details) { mutableStateOf(details.recordingDate) }
    var currentTrackNo by remember(details) { mutableStateOf(details.trackNumber.toString()) }
    var showEditTagsDialog by remember { mutableStateOf(false) }

    val customCoverFile = remember(details.track.id) {
        File(context.filesDir, "custom_covers/track_${details.track.id}.jpg")
    }
    var customCoverBitmap by remember(customCoverFile) {
        mutableStateOf(
            if (customCoverFile.exists()) {
                runCatching { BitmapFactory.decodeFile(customCoverFile.absolutePath)?.asImageBitmap() }.getOrNull()
            } else {
                null
            },
        )
    }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val savedBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    customCoverFile.parentFile?.mkdirs()
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        customCoverFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    BitmapFactory.decodeFile(customCoverFile.absolutePath)?.asImageBitmap()
                }.getOrNull()
            }
            if (savedBitmap != null) {
                customCoverBitmap = savedBitmap
                Toast.makeText(context, "Cover image updated", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Could not load selected image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val artwork = rememberTrackArtwork(
        track = details.track,
        sizePx = 640,
        albumArtLoader = albumArtLoader,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.outerBackground)
            .navigationBarsPadding(),
    ) {
        // Top bar matching SM MediaInfoActivity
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
                text = "Details",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showEditTagsDialog = true }) {
                Icon(
                    imageVector = SamsungIcons.Edit,
                    contentDescription = "Edit track details",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(23.dp),
                )
            }
            IconButton(
                onClick = {
                    val query = URLEncoder.encode("$currentTitle $currentArtist", "UTF-8")
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/search?q=$query"),
                    )
                    try {
                        context.startActivity(intent)
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, "No browser available", Toast.LENGTH_SHORT).show()
                    }
                },
            ) {
                Icon(
                    imageVector = SamsungIcons.WebSearch,
                    contentDescription = "Search online",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Centered 131dp artwork + white circular edit-cover badge
            Box(
                modifier = Modifier
                    .size(131.dp)
                    .clickable { coverPicker.launch("image/*") },
            ) {
                val overrideBmp = customCoverBitmap
                if (overrideBmp != null) {
                    Image(
                        bitmap = overrideBmp,
                        contentDescription = "Album cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(20.dp))
                            .border(0.6.dp, palette.thumbnailStroke, RoundedCornerShape(20.dp)),
                    )
                } else {
                    TrackArtwork(
                        artwork = artwork,
                        shape = RoundedCornerShape(20.dp),
                        showBorder = true,
                        iconSize = 44.dp,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-6).dp, y = (-6).dp)
                        .size(34.dp)
                        .background(Color(0xFFF6F6FA), CircleShape)
                        .border(0.6.dp, Color(0x33000000), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SamsungIcons.Edit,
                        contentDescription = "Change cover image",
                        tint = Color(0xFF1A1A1D),
                        modifier = Modifier.size(17.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = currentTitle,
                fontSize = 18.sp,
                fontWeight = FontWeight.Normal,
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 32.dp),
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = currentArtist,
                fontSize = 14.sp,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 32.dp),
            )

            Spacer(modifier = Modifier.height(22.dp))

            val rows = remember(details, currentAlbum, currentYear, currentTrackNo) {
                buildList {
                    add("Album" to currentAlbum)
                    add("Genre" to details.genre)
                    add("Track length" to formatDuration(details.durationMs))
                    add("Recording date" to currentYear)
                    add("Track number" to currentTrackNo)
                    add("Format" to details.mimeType)
                    add("Size" to if (details.sizeBytes > 0L) Formatter.formatFileSize(context, details.sizeBytes) else "Unknown")
                    add("Path" to details.displayPath)
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = palette.cardBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    rows.forEachIndexed { idx, (label, value) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 13.dp),
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                color = palette.textSecondary,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = value,
                                fontSize = 16.sp,
                                color = palette.textPrimary,
                            )
                        }
                        if (idx != rows.lastIndex) {
                            HorizontalDivider(
                                color = palette.divider,
                                thickness = 0.6.dp,
                                modifier = Modifier.padding(horizontal = 22.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditTagsDialog) {
        EditTrackTagsDialog(
            initialTitle = currentTitle,
            initialArtist = currentArtist,
            initialAlbum = currentAlbum,
            initialYear = if (currentYear == "Unknown") "" else currentYear,
            initialTrackNo = if (currentTrackNo == "0") "" else currentTrackNo,
            onDismiss = { showEditTagsDialog = false },
            onSave = { newTitle, newArtist, newAlbum, newYear, newTrackNo ->
                showEditTagsDialog = false
                scope.launch {
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.TITLE, newTitle)
                        put(MediaStore.Audio.Media.ARTIST, newArtist)
                        put(MediaStore.Audio.Media.ALBUM, newAlbum)
                        newYear.toIntOrNull()?.takeIf { it > 0 }?.let {
                            put(MediaStore.Audio.Media.YEAR, it)
                        }
                        newTrackNo.toIntOrNull()?.takeIf { it >= 0 }?.let {
                            put(MediaStore.Audio.Media.TRACK, it)
                        }
                    }
                    val updated = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.update(details.track.contentUri, values, null, null) > 0
                        }.getOrDefault(false)
                    }
                    if (updated) {
                        currentTitle = newTitle
                        currentArtist = newArtist
                        currentAlbum = newAlbum
                        currentYear = newYear.ifBlank { "Unknown" }
                        currentTrackNo = newTrackNo.ifBlank { "0" }
                        onTagsUpdated()
                        Toast.makeText(context, "Track details saved", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(
                            context,
                            "Android prevented modifying this audio file's tags directly",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
            },
        )
    }
}

@Composable
private fun EditTrackTagsDialog(
    initialTitle: String,
    initialArtist: String,
    initialAlbum: String,
    initialYear: String,
    initialTrackNo: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    var title by remember { mutableStateOf(initialTitle) }
    var artist by remember { mutableStateOf(initialArtist) }
    var album by remember { mutableStateOf(initialAlbum) }
    var year by remember { mutableStateOf(initialYear) }
    var trackNo by remember { mutableStateOf(initialTrackNo) }
    val canSave = title.isNotBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = null, indication = null, onClick = onDismiss)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = palette.cardBackground,
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = null, indication = null, onClick = {}),
            ) {
                Column(modifier = Modifier.padding(top = 22.dp, bottom = 14.dp)) {
                    Text(
                        text = "Edit track details",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    TagEditField("Title", title) { title = it }
                    TagEditField("Artist", artist) { artist = it }
                    TagEditField("Album", album) { album = it }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.weight(1f)) {
                            TagEditField("Year", year) { year = it.filter(Char::isDigit).take(4) }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            TagEditField("Track #", trackNo) { trackNo = it.filter(Char::isDigit).take(3) }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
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
                            Text("Cancel", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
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
                                .clickable(enabled = canSave) {
                                    onSave(title.trim(), artist.trim(), album.trim(), year.trim(), trackNo.trim())
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Save",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (canSave) palette.accentBlue else palette.textSecondary.copy(alpha = 0.5f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TagEditField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp),
    ) {
        Text(text = label, fontSize = 12.sp, color = palette.textSecondary)
        Spacer(modifier = Modifier.height(4.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 15.5.sp, color = palette.textPrimary),
            cursorBrush = SolidColor(palette.accentBlue),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.divider),
        )
    }
}
