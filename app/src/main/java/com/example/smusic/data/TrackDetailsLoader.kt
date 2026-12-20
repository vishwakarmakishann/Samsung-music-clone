package com.example.smusic.data

import android.content.ContentResolver
import android.media.MediaMetadataRetriever
import android.provider.MediaStore
import com.example.smusic.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Technical file details displayed in Samsung Music's full-screen Details page.
 */
data class TrackDetails(
    val track: Track,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
    val recordingDate: String,
    val trackNumber: Int,
    val mimeType: String,
    val sizeBytes: Long,
    val bitrateKbps: Int?,
    val sampleRateHz: Int?,
    val filePath: String?,
    val displayPath: String,
)

/**
 * Loads full audio file metadata (genre, year, track #, size, MIME, bitrate, path) for a [Track].
 */
class TrackDetailsLoader(
    private val contentResolver: ContentResolver,
) {
    suspend fun loadDetails(track: Track): TrackDetails = withContext(Dispatchers.IO) {
        var mimeType = "audio/*"
        var sizeBytes = 0L
        var filePath: String? = null
        var year = track.year
        var trackNumber = track.trackNumber

        val projection = arrayOf(
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.TRACK,
        )
        runCatching {
            contentResolver.query(track.contentUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val mimeIdx = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                    val dataIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                    val yearIdx = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                    val trackIdx = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
                    if (mimeIdx >= 0) mimeType = cursor.getString(mimeIdx) ?: mimeType
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                    if (dataIdx >= 0) filePath = cursor.getString(dataIdx)
                    if (yearIdx >= 0) {
                        val y = cursor.getInt(yearIdx)
                        if (y > 0) year = y
                    }
                    if (trackIdx >= 0) {
                        val rawTrack = cursor.getInt(trackIdx)
                        if (rawTrack > 0) trackNumber = rawTrack % 1000
                    }
                }
            }
        }

        var genre: String? = null
        var bitrateKbps: Int? = null
        var sampleRateHz: Int? = null
        var retrieverYear: String? = null
        val retriever = MediaMetadataRetriever()
        try {
            contentResolver.openFileDescriptor(track.contentUri, "r")?.use { pfd ->
                retriever.setDataSource(pfd.fileDescriptor)
                genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                retrieverYear = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() && it != "0" }
                bitrateKbps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toIntOrNull()
                    ?.let { it / 1000 }
                sampleRateHz = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                    ?.toIntOrNull()
            }
        } catch (_: Exception) {
            // Best-effort extraction; MediaStore fields remain populated.
        } finally {
            runCatching { retriever.release() }
        }

        val recordingDate = when {
            !retrieverYear.isNullOrBlank() -> retrieverYear!!
            year > 0 -> year.toString()
            else -> "Unknown"
        }

        val rawFolder = filePath?.substringBeforeLast('/', missingDelimiterValue = "") ?: track.folderPath
        val displayPath = formatDisplayPath(rawFolder)

        TrackDetails(
            track = track,
            title = track.title,
            artist = track.artist,
            album = track.album,
            genre = genre ?: "Unknown",
            durationMs = track.durationMs,
            recordingDate = recordingDate,
            trackNumber = trackNumber,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            bitrateKbps = bitrateKbps,
            sampleRateHz = sampleRateHz,
            filePath = filePath,
            displayPath = displayPath,
        )
    }

    companion object {
        fun formatDisplayPath(path: String): String {
            if (path.isBlank()) return "Unknown"
            return path
                .replace("/storage/emulated/0", "/Internal storage")
                .ifBlank { "/Internal storage" }
        }
    }
}
