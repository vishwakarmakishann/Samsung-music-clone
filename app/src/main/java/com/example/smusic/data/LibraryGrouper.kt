package com.example.smusic.data

import com.example.smusic.data.model.AlbumItem
import com.example.smusic.data.model.AlbumSortOrder
import com.example.smusic.data.model.ArtistItem
import com.example.smusic.data.model.ComposerItem
import com.example.smusic.data.model.FolderItem
import com.example.smusic.data.model.GenreItem
import com.example.smusic.data.model.Track
import com.example.smusic.data.model.TrackSortOrder
import java.util.Locale

/**
 * Pure-Kotlin library grouping, sorting, path formatting, and A–Z index helpers.
 */
object LibraryGrouper {
    val ALPHABET_LETTERS: List<String> = ('A'..'Z').map { it.toString() }

    fun sortTracks(tracks: List<Track>, sortOrder: TrackSortOrder): List<Track> =
        when (sortOrder) {
            TrackSortOrder.NAME -> tracks.sortedBy { it.title.lowercase(Locale.ROOT) }
            TrackSortOrder.DATE_ADDED -> tracks.sortedWith(
                compareByDescending<Track> { it.dateAdded }
                    .thenBy { it.title.lowercase(Locale.ROOT) },
            )
            TrackSortOrder.ARTIST -> tracks.sortedWith(
                compareBy<Track> { it.artist.lowercase(Locale.ROOT) }
                    .thenBy { it.title.lowercase(Locale.ROOT) },
            )
        }

    fun groupAlbums(
        tracks: List<Track>,
        sortOrder: AlbumSortOrder = AlbumSortOrder.RELEASE,
    ): List<AlbumItem> {
        val grouped = tracks.groupBy { it.albumId }
        val albums = grouped.map { (albumId, albumTracks) ->
            val orderedTracks = albumTracks.sortedWith(
                compareBy<Track> { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                    .thenBy { it.title.lowercase(Locale.ROOT) },
            )
            val first = orderedTracks.first()
            val maxYear = orderedTracks.maxOfOrNull { it.year } ?: 0
            AlbumItem(
                albumId = albumId,
                name = first.album,
                artist = first.artist,
                year = maxYear,
                representativeTrack = first,
                tracks = orderedTracks,
            )
        }

        return when (sortOrder) {
            AlbumSortOrder.RELEASE -> albums.sortedWith(
                compareByDescending<AlbumItem> { it.year }
                    .thenBy { it.name.lowercase(Locale.ROOT) },
            )
            AlbumSortOrder.NAME -> albums.sortedBy { it.name.lowercase(Locale.ROOT) }
            AlbumSortOrder.ARTIST -> albums.sortedWith(
                compareBy<AlbumItem> { it.artist.lowercase(Locale.ROOT) }
                    .thenBy { it.name.lowercase(Locale.ROOT) },
            )
        }
    }

    fun groupArtists(tracks: List<Track>, byAlbumArtist: Boolean = false): List<ArtistItem> {
        return tracks
            .groupBy { track ->
                if (byAlbumArtist) track.albumArtist.ifBlank { track.artist } else track.artist
            }
            .map { (artistName, artistTracks) ->
                val sortedTracks = artistTracks.sortedBy { it.title.lowercase(Locale.ROOT) }
                val artistAlbums = groupAlbums(artistTracks, AlbumSortOrder.RELEASE)
                ArtistItem(
                    name = artistName,
                    representativeTrack = artistAlbums.firstOrNull()?.representativeTrack ?: sortedTracks.first(),
                    albums = artistAlbums,
                    tracks = sortedTracks,
                )
            }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    fun groupGenres(tracks: List<Track>): List<GenreItem> {
        return tracks
            .groupBy { it.genre.ifBlank { "Unknown genre" } }
            .map { (name, list) ->
                val sorted = list.sortedBy { it.title.lowercase(Locale.ROOT) }
                GenreItem(name = name, representativeTrack = sorted.first(), tracks = sorted)
            }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    fun groupComposers(tracks: List<Track>): List<ComposerItem> {
        return tracks
            .groupBy { it.composer.ifBlank { "Unknown composer" } }
            .map { (name, list) ->
                val sorted = list.sortedBy { it.title.lowercase(Locale.ROOT) }
                ComposerItem(name = name, representativeTrack = sorted.first(), tracks = sorted)
            }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    fun groupFolders(tracks: List<Track>): List<FolderItem> {
        return tracks
            .groupBy { it.folderPath }
            .map { (path, folderTracks) ->
                val sortedTracks = folderTracks.sortedBy { it.title.lowercase(Locale.ROOT) }
                val first = sortedTracks.first()
                FolderItem(
                    path = path,
                    displayPath = formatDisplayPath(path),
                    name = first.folderName,
                    representativeTrack = first,
                    tracks = sortedTracks,
                )
            }
            .sortedWith(
                compareBy<FolderItem> { it.name.lowercase(Locale.ROOT) }
                    .thenBy { it.displayPath.lowercase(Locale.ROOT) },
            )
    }

    /**
     * Converts `/storage/emulated/0/Music/...` to Samsung Music's `/Internal storage/Music/...`.
     */
    fun formatDisplayPath(rawPath: String): String {
        val trimmed = rawPath.trim().trimEnd('/')
        if (trimmed.isEmpty()) return "/Internal storage"
        return trimmed
            .replaceFirst("/storage/emulated/0", "/Internal storage")
            .replaceFirst("/sdcard", "/Internal storage")
    }

    /**
     * Extracts parent directory path and readable folder name from a MediaStore file path.
     */
    fun extractFolderInfo(filePath: String?): Pair<String, String> {
        if (filePath.isNullOrBlank()) return "" to "Unknown Folder"
        val normalized = filePath.trim().replace('\\', '/')
        val lastSlash = normalized.lastIndexOf('/')
        if (lastSlash <= 0) return "" to "Internal storage"
        val dirPath = normalized.substring(0, lastSlash)
        val folderName = dirPath.substringAfterLast('/').ifBlank { "Internal storage" }
        return dirPath to folderName
    }

    /**
     * Normalizes MediaStore's disc-encoded track number (e.g. `1004` -> `4`, `0` -> `0`).
     */
    fun normalizeTrackNumber(rawTrack: Int): Int {
        if (rawTrack <= 0) return 0
        val track = rawTrack % 1000
        return if (track > 0) track else rawTrack
    }

    /**
     * Builds an A–Z map of uppercase initial letter -> first item index for fast-scroll indexing.
     */
    fun buildAlphabetIndex(labels: List<String>): Map<String, Int> {
        val map = LinkedHashMap<String, Int>()
        labels.forEachIndexed { index, raw ->
            val firstLetter = raw.trim().firstOrNull { it.isLetter() }?.uppercaseChar()?.toString()
                ?: return@forEachIndexed
            if (firstLetter.length == 1 && firstLetter[0] in 'A'..'Z' && firstLetter !in map) {
                map[firstLetter] = index
            }
        }
        return map
    }
}
