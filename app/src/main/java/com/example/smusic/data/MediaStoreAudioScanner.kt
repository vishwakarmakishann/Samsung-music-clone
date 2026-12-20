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
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DATA,
            "album_artist",
            MediaStore.Audio.Media.COMPOSER,
        )

        val selection =
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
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
            val displayNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val dateAddedColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val yearColumn = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
            val trackColumn = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
            val dataColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val albumArtistColumn = cursor.getColumnIndex("album_artist")
            val composerColumn = cursor.getColumnIndex(MediaStore.Audio.Media.COMPOSER)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val durationMs = cursor.getLong(durationColumn)
                if (durationMs <= 0L) continue

                val rawDisplayName = cursor.getString(displayNameColumn).orEmpty()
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
                val rawPath = if (dataColumn >= 0) cursor.getString(dataColumn) else null
                val (folderPath, folderName) = LibraryGrouper.extractFolderInfo(rawPath)
                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id,
                )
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
                    fileName = rawDisplayName.ifBlank { rawPath?.substringAfterLast('/').orEmpty() },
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

    companion object {
        private const val ALBUM_ART_BASE_URI_STRING = "content://media/external/audio/albumart"
        const val DEFAULT_TITLE = "Unknown Title"
        const val DEFAULT_ARTIST = "Unknown Artist"
        const val DEFAULT_ALBUM = "Unknown Album"
        private const val MEDIASTORE_UNKNOWN = "<unknown>"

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
