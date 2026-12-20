package com.example.smusic.data.model

import androidx.compose.runtime.Immutable
import android.net.Uri

/**
 * Represents a local audio track discovered on the device.
 */
@Immutable
data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: Uri,
    val albumArtUri: Uri,
    val dateAdded: Long = 0L,
    val year: Int = 0,
    val trackNumber: Int = 0,
    val folderPath: String = "",
    val folderName: String = "Unknown Folder",
    val fileName: String = "",
    val albumArtist: String = "",
    val genre: String = "",
    val composer: String = "",
)
