package com.example.smusic.data.model

import androidx.compose.runtime.Immutable

/**
 * Tabs in the main Samsung Music library screen (local offline features, exact One UI order).
 */
enum class LibraryTab(
    val label: String,
    val defaultEnabled: Boolean = true,
    val isLocked: Boolean = false,
) {
    FAVORITES("Favorites", defaultEnabled = true, isLocked = true),
    PLAYLISTS("Playlists", defaultEnabled = true, isLocked = true),
    TRACKS("Tracks", defaultEnabled = true, isLocked = true),
    ALBUMS("Albums", defaultEnabled = true, isLocked = false),
    ARTISTS("Artists", defaultEnabled = true, isLocked = false),
    GENRES("Genres", defaultEnabled = false, isLocked = false),
    FOLDERS("Folders", defaultEnabled = true, isLocked = false),
    COMPOSERS("Composers", defaultEnabled = false, isLocked = false),
    ;

    companion object {
        val DEFAULT_ENABLED: List<LibraryTab> = entries.filter { it.defaultEnabled }
    }
}

enum class TrackSortOrder(val label: String) {
    NAME("Name"),
    DATE_ADDED("Date added"),
    ARTIST("Artist"),
}

enum class AlbumSortOrder(val label: String) {
    RELEASE("Release"),
    NAME("Name"),
    ARTIST("Artist"),
}

enum class QueueSortOrder(val label: String) {
    CUSTOM("Custom order"),
    DATE_ADDED("Date added"),
    NAME("Name"),
    ARTIST("Artist"),
}

@Immutable
data class AlbumItem(
    val albumId: Long,
    val name: String,
    val artist: String,
    val year: Int,
    val representativeTrack: Track,
    val tracks: List<Track>,
) {
    val trackCount: Int get() = tracks.size
}

@Immutable
data class ArtistItem(
    val name: String,
    val representativeTrack: Track,
    val albums: List<AlbumItem>,
    val tracks: List<Track>,
) {
    val albumCount: Int get() = albums.size
    val trackCount: Int get() = tracks.size
}

@Immutable
data class FolderItem(
    val path: String,
    val displayPath: String,
    val name: String,
    val representativeTrack: Track,
    val tracks: List<Track>,
) {
    val trackCount: Int get() = tracks.size
}

@Immutable
data class PlaylistItem(
    val key: String,
    val name: String,
    val isSmart: Boolean,
    val tracks: List<Track>,
) {
    val trackCount: Int get() = tracks.size
    val representativeTrack: Track? get() = tracks.firstOrNull()
}

@Immutable
data class GenreItem(
    val name: String,
    val representativeTrack: Track,
    val tracks: List<Track>,
) {
    val trackCount: Int get() = tracks.size
}

@Immutable
data class ComposerItem(
    val name: String,
    val representativeTrack: Track,
    val tracks: List<Track>,
) {
    val trackCount: Int get() = tracks.size
}

sealed interface LibraryDetail {
    data object Favorites : LibraryDetail
    data class Album(val albumId: Long) : LibraryDetail
    data class Artist(val artistName: String) : LibraryDetail
    data class Folder(val folderPath: String) : LibraryDetail
    data class Playlist(val playlistKey: String) : LibraryDetail
    data class Genre(val genreName: String) : LibraryDetail
    data class Composer(val composerName: String) : LibraryDetail
}
