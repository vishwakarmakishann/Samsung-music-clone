package com.example.smusic.data

import android.content.Context
import android.net.Uri
import com.example.smusic.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Lightweight persistent cache of scanned MediaStore tracks so app launches display
 * the library instantly without blocking on a MediaStore scan spinner.
 */
class LibraryCacheStore(
    private val cacheFile: File,
) {
    constructor(context: Context) : this(File(context.filesDir, CACHE_FILE_NAME))

    suspend fun loadTracks(): List<Track> = withContext(Dispatchers.IO) {
        if (!cacheFile.exists()) return@withContext emptyList()
        runCatching {
            val lines = cacheFile.readLines(Charsets.UTF_8)
            decodeLines(lines)
        }.getOrDefault(emptyList())
    }

    suspend fun saveTracks(tracks: List<Track>) = withContext(Dispatchers.IO) {
        runCatching {
            val temp = File(cacheFile.parentFile, "$CACHE_FILE_NAME.tmp")
            temp.writeText(encodeTracks(tracks), Charsets.UTF_8)
            if (cacheFile.exists()) {
                cacheFile.delete()
            }
            temp.renameTo(cacheFile)
        }
    }

    companion object {
        private const val CACHE_FILE_NAME = "library_tracks_cache_v1.tsv"
        private const val FIELD_SEP = '\t'
        private const val EXPECTED_FIELDS = 12

        private fun sanitize(value: String): String =
            value.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

        internal fun encodeTrackRow(
            id: Long,
            title: String,
            artist: String,
            album: String,
            albumId: Long,
            durationMs: Long,
            contentUri: String,
            albumArtUri: String,
            dateAdded: Long,
            year: Int,
            trackNumber: Int,
            folderPath: String,
            folderName: String,
            fileName: String = "",
            albumArtist: String = "",
            genre: String = "",
            composer: String = "",
        ): String = buildString {
            append(id).append(FIELD_SEP)
            append(sanitize(title)).append(FIELD_SEP)
            append(sanitize(artist)).append(FIELD_SEP)
            append(sanitize(album)).append(FIELD_SEP)
            append(albumId).append(FIELD_SEP)
            append(durationMs).append(FIELD_SEP)
            append(sanitize(contentUri)).append(FIELD_SEP)
            append(sanitize(albumArtUri)).append(FIELD_SEP)
            append(dateAdded).append(FIELD_SEP)
            append(year).append(FIELD_SEP)
            append(trackNumber).append(FIELD_SEP)
            append(sanitize(folderPath)).append(FIELD_SEP)
            append(sanitize(folderName)).append(FIELD_SEP)
            append(sanitize(fileName)).append(FIELD_SEP)
            append(sanitize(albumArtist)).append(FIELD_SEP)
            append(sanitize(genre)).append(FIELD_SEP)
            append(sanitize(composer))
        }

        private fun encodeTracks(tracks: List<Track>): String = buildString(tracks.size * 120) {
            tracks.forEach { t ->
                append(
                    encodeTrackRow(
                        id = t.id,
                        title = t.title,
                        artist = t.artist,
                        album = t.album,
                        albumId = t.albumId,
                        durationMs = t.durationMs,
                        contentUri = t.contentUri.toString(),
                        albumArtUri = t.albumArtUri.toString(),
                        dateAdded = t.dateAdded,
                        year = t.year,
                        trackNumber = t.trackNumber,
                        folderPath = t.folderPath,
                        folderName = t.folderName,
                        fileName = t.fileName,
                        albumArtist = t.albumArtist,
                        genre = t.genre,
                        composer = t.composer,
                    ),
                )
                append('\n')
            }
        }

        internal data class RawTrackRow(
            val id: Long,
            val title: String,
            val artist: String,
            val album: String,
            val albumId: Long,
            val durationMs: Long,
            val contentUri: String,
            val albumArtUri: String,
            val dateAdded: Long,
            val year: Int,
            val trackNumber: Int,
            val folderPath: String,
            val folderName: String,
            val fileName: String = "",
            val albumArtist: String = "",
            val genre: String = "",
            val composer: String = "",
        )

        internal fun parseRawLine(line: String): RawTrackRow? {
            if (line.isBlank()) return null
            val parts = line.split(FIELD_SEP)
            if (parts.size < EXPECTED_FIELDS + 1) return null
            return RawTrackRow(
                id = parts[0].toLongOrNull() ?: return null,
                title = parts[1],
                artist = parts[2],
                album = parts[3],
                albumId = parts[4].toLongOrNull() ?: 0L,
                durationMs = parts[5].toLongOrNull() ?: return null,
                contentUri = parts[6],
                albumArtUri = parts[7],
                dateAdded = parts[8].toLongOrNull() ?: 0L,
                year = parts[9].toIntOrNull() ?: 0,
                trackNumber = parts[10].toIntOrNull() ?: 0,
                folderPath = parts[11],
                folderName = parts[12].ifBlank { "Unknown Folder" },
                fileName = parts.getOrNull(13).orEmpty(),
                albumArtist = parts.getOrNull(14).orEmpty(),
                genre = parts.getOrNull(15).orEmpty(),
                composer = parts.getOrNull(16).orEmpty(),
            )
        }

        private fun decodeLines(lines: List<String>): List<Track> =
            lines.mapNotNull { line ->
                val raw = parseRawLine(line) ?: return@mapNotNull null
                Track(
                    id = raw.id,
                    title = raw.title,
                    artist = raw.artist,
                    album = raw.album,
                    albumId = raw.albumId,
                    durationMs = raw.durationMs,
                    contentUri = Uri.parse(raw.contentUri),
                    albumArtUri = Uri.parse(raw.albumArtUri),
                    dateAdded = raw.dateAdded,
                    year = raw.year,
                    trackNumber = raw.trackNumber,
                    folderPath = raw.folderPath,
                    folderName = raw.folderName,
                    fileName = raw.fileName,
                    albumArtist = raw.albumArtist,
                    genre = raw.genre,
                    composer = raw.composer,
                )
            }
    }
}
