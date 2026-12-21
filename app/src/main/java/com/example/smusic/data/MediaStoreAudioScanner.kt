package com.example.smusic.data

import android.content.ContentResolver
import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import com.example.smusic.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Scans device local audio files using Android's MediaStore.
 */
class MediaStoreAudioScanner(
    private val contentResolver: ContentResolver,
) {
    /**
     * Queries local music tracks sorted alphabetically by title.
     */
    suspend fun loadTracks(): List<Track> = withContext(Dispatchers.IO) {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DATA,
            "album_artist",
            MediaStore.Audio.Media.COMPOSER,
        )

        // Include IS_MUSIC rows even when MediaStore reports duration=0 (e.g. ALAC .m4a on Android 11)
        // as long as file SIZE > 0; corrupt stubs are filtered out below.
        val selection =
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND (${MediaStore.Audio.Media.DURATION} > 0 OR ${MediaStore.Audio.Media.SIZE} > 0)"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val genreByTrackId = loadTrackGenreMap()
        val tracks = mutableListOf<Track>()
        contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            sortOrder,
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val sizeColumn = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val displayNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val dateAddedColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val yearColumn = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
            val trackColumn = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
            val dataColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val albumArtistColumn = cursor.getColumnIndex("album_artist")
            val composerColumn = cursor.getColumnIndex(MediaStore.Audio.Media.COMPOSER)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val rawDisplayName = cursor.getString(displayNameColumn).orEmpty()
                val rawPath = if (dataColumn >= 0) cursor.getString(dataColumn) else null
                val fileName = rawDisplayName.ifBlank { rawPath?.substringAfterLast('/').orEmpty() }
                val fileSize = if (sizeColumn >= 0) cursor.getLong(sizeColumn) else 0L
                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id,
                )
                var durationMs = cursor.getLong(durationColumn)
                if (durationMs <= 0L) {
                    val ext = fileName.substringAfterLast('.', "").lowercase()
                    if (fileSize <= 0L || ext !in FALLBACK_AUDIO_EXTENSIONS) continue
                    if (ext in MP4_DURATION_EXTENSIONS) {
                        durationMs = readMp4DurationMs(contentUri)
                    }
                    // Keep valid non-zero audio files even if duration is resolved later by ExoPlayer
                }

                val title = normalizeTrackTitle(
                    rawTitle = cursor.getString(titleColumn),
                    displayName = rawDisplayName,
                )
                val artist = normalizeMetadataLabel(
                    rawValue = cursor.getString(artistColumn),
                    fallback = DEFAULT_ARTIST,
                )
                val album = normalizeMetadataLabel(
                    rawValue = cursor.getString(albumColumn),
                    fallback = DEFAULT_ALBUM,
                )
                val albumId = cursor.getLong(albumIdColumn)
                val dateAdded = if (dateAddedColumn >= 0) cursor.getLong(dateAddedColumn) else 0L
                val year = if (yearColumn >= 0) cursor.getInt(yearColumn) else 0
                val trackNumber = if (trackColumn >= 0) {
                    LibraryGrouper.normalizeTrackNumber(cursor.getInt(trackColumn))
                } else {
                    0
                }
                val (folderPath, folderName) = LibraryGrouper.extractFolderInfo(rawPath)
                val albumArtUri = ContentUris.withAppendedId(
                    Uri.parse(ALBUM_ART_BASE_URI_STRING),
                    albumId,
                )

                val rawAlbumArtist = if (albumArtistColumn >= 0) cursor.getString(albumArtistColumn) else null
                val albumArtist = rawAlbumArtist?.trim()?.takeIf { it.isNotEmpty() && !it.equals("<unknown>", true) }.orEmpty()
                val rawComposer = if (composerColumn >= 0) cursor.getString(composerColumn) else null
                val composer = rawComposer?.trim()?.takeIf { it.isNotEmpty() && !it.equals("<unknown>", true) }.orEmpty()
                val genre = genreByTrackId[id].orEmpty()
                tracks += Track(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    albumId = albumId,
                    durationMs = durationMs,
                    contentUri = contentUri,
                    albumArtUri = albumArtUri,
                    dateAdded = dateAdded,
                    year = year,
                    trackNumber = trackNumber,
                    folderPath = folderPath,
                    folderName = folderName,
                    fileName = fileName,
                    albumArtist = albumArtist,
                    genre = genre,
                    composer = composer,
                )
            }
        }

        tracks
    }

    private fun loadTrackGenreMap(): Map<Long, String> {
        val map = HashMap<Long, String>()
        runCatching {
            val genreProj = arrayOf(
                MediaStore.Audio.Genres._ID,
                MediaStore.Audio.Genres.NAME,
            )
            contentResolver.query(
                MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
                genreProj,
                null,
                null,
                null,
            )?.use { gCursor ->
                val idCol = gCursor.getColumnIndexOrThrow(MediaStore.Audio.Genres._ID)
                val nameCol = gCursor.getColumnIndexOrThrow(MediaStore.Audio.Genres.NAME)
                val memberProj = arrayOf(MediaStore.Audio.Media._ID)
                while (gCursor.moveToNext()) {
                    val gId = gCursor.getLong(idCol)
                    val gName = gCursor.getString(nameCol)?.trim().orEmpty()
                    if (gName.isEmpty() || gName.equals(MEDIASTORE_UNKNOWN, ignoreCase = true)) continue
                    val membersUri = MediaStore.Audio.Genres.Members.getContentUri("external", gId)
                    runCatching {
                        contentResolver.query(membersUri, memberProj, null, null, null)?.use { mCursor ->
                            val trackIdCol = mCursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                            while (mCursor.moveToNext()) {
                                val tId = mCursor.getLong(trackIdCol)
                                if (tId !in map) map[tId] = gName
                            }
                        }
                    }
                }
            }
        }
        return map
    }

    /**
     * Reads exact duration from an MP4/M4A container's `moov -> mvhd` atom without requiring
     * MANAGE_EXTERNAL_STORAGE or platform ALAC extractor support (e.g. Android 11 ALAC `.m4a`).
     */
    private fun readMp4DurationMs(uri: Uri): Long = runCatching {
        contentResolver.openInputStream(uri)?.use { stream ->
            readMp4DurationFromStream(stream)
        } ?: 0L
    }.getOrDefault(0L)

    private fun readMp4DurationFromStream(stream: java.io.InputStream): Long {
        stream.use { input ->
            val header = ByteArray(16)
            var offset = 0L
            while (true) {
                if (!readFully(input, header, 8)) return 0L
                var boxSize = readUInt32BE(header, 0)
                val boxType = String(header, 4, 4, Charsets.ISO_8859_1)
                var headerLen = 8L
                if (boxSize == 1L) {
                    if (!readFully(input, header, 8, destOffset = 8)) return 0L
                    boxSize = readInt64BE(header, 8)
                    headerLen = 16L
                } else if (boxSize == 0L) {
                    return 0L
                }
                if (boxSize < headerLen) return 0L
                val payloadSize = boxSize - headerLen
                if (boxType == "moov") {
                    val safeSize = payloadSize.coerceAtMost(8L * 1024L * 1024L).toInt()
                    val moov = ByteArray(safeSize)
                    if (!readFully(input, moov, safeSize)) return 0L
                    return parseMvhdDurationMs(moov)
                }
                if (!skipFully(input, payloadSize)) return 0L
                offset += boxSize
                if (offset > 2L * 1024L * 1024L * 1024L) return 0L
            }
        }
    }

    companion object {
        private const val ALBUM_ART_BASE_URI_STRING = "content://media/external/audio/albumart"
        const val DEFAULT_TITLE = "Unknown Title"
        const val DEFAULT_ARTIST = "Unknown Artist"
        const val DEFAULT_ALBUM = "Unknown Album"
        private const val MEDIASTORE_UNKNOWN = "<unknown>"
        private val MP4_DURATION_EXTENSIONS = setOf("m4a", "mp4", "alac", "m4b", "3gp")
        private val FALLBACK_AUDIO_EXTENSIONS = setOf(
            "m4a", "mp4", "alac", "m4b", "flac", "wav", "ogg", "opus", "aac", "wma", "ape", "aif", "aiff", "mp3",
        )

        private fun readFully(
            input: java.io.InputStream,
            buffer: ByteArray,
            length: Int,
            destOffset: Int = 0,
        ): Boolean {
            var total = 0
            while (total < length) {
                val n = input.read(buffer, destOffset + total, length - total)
                if (n <= 0) return false
                total += n
            }
            return true
        }

        private fun skipFully(input: java.io.InputStream, count: Long): Boolean {
            var remaining = count
            while (remaining > 0L) {
                val skipped = input.skip(remaining)
                if (skipped > 0L) {
                    remaining -= skipped
                } else {
                    if (input.read() < 0) return false
                    remaining -= 1L
                }
            }
            return true
        }

        private fun readUInt32BE(data: ByteArray, pos: Int): Long =
            ((data[pos].toLong() and 0xFFL) shl 24) or
                ((data[pos + 1].toLong() and 0xFFL) shl 16) or
                ((data[pos + 2].toLong() and 0xFFL) shl 8) or
                (data[pos + 3].toLong() and 0xFFL)

        private fun readInt64BE(data: ByteArray, pos: Int): Long {
            var v = 0L
            for (i in 0 until 8) {
                v = (v shl 8) or (data[pos + i].toLong() and 0xFFL)
            }
            return v
        }

        internal fun parseMvhdDurationMs(moovBytes: ByteArray): Long {
            var pos = 0
            while (pos + 8 <= moovBytes.size) {
                var boxSize = readUInt32BE(moovBytes, pos)
                val boxType = String(moovBytes, pos + 4, 4, Charsets.ISO_8859_1)
                var headerLen = 8
                if (boxSize == 1L && pos + 16 <= moovBytes.size) {
                    boxSize = readInt64BE(moovBytes, pos + 8)
                    headerLen = 16
                }
                if (boxSize < headerLen || pos + boxSize > moovBytes.size) break
                if (boxType == "mvhd") {
                    val body = pos + headerLen
                    if (body + 20 > moovBytes.size) return 0L
                    val version = moovBytes[body].toInt() and 0xFF
                    return if (version == 1) {
                        if (body + 32 > moovBytes.size) return 0L
                        val timescale = readUInt32BE(moovBytes, body + 20)
                        val duration = readInt64BE(moovBytes, body + 24)
                        if (timescale > 0L && duration > 0L) (duration * 1000L) / timescale else 0L
                    } else {
                        val timescale = readUInt32BE(moovBytes, body + 12)
                        val duration = readUInt32BE(moovBytes, body + 16)
                        if (timescale > 0L && duration > 0L) (duration * 1000L) / timescale else 0L
                    }
                }
                pos += boxSize.toInt()
            }
            return 0L
        }

        internal fun normalizeTrackTitle(rawTitle: String?, displayName: String?): String {
            val trimmedTitle = rawTitle?.trim().orEmpty()
            if (trimmedTitle.isNotEmpty() && !trimmedTitle.equals(MEDIASTORE_UNKNOWN, ignoreCase = true)) {
                return trimmedTitle
            }
            val trimmedDisplayName = displayName?.trim().orEmpty()
            if (trimmedDisplayName.isNotEmpty()) {
                return trimmedDisplayName.substringBeforeLast('.').ifBlank { trimmedDisplayName }
            }
            return DEFAULT_TITLE
        }

        internal fun normalizeMetadataLabel(rawValue: String?, fallback: String): String {
            val trimmed = rawValue?.trim().orEmpty()
            if (trimmed.isEmpty() || trimmed.equals(MEDIASTORE_UNKNOWN, ignoreCase = true)) {
                return fallback
            }
            return trimmed
        }
    }
}
