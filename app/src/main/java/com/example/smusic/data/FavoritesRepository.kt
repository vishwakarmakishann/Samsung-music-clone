package com.example.smusic.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Snapshot of all favorited library entities (tracks, albums, artists, folders).
 */
@Immutable
data class FavoritesSnapshot(
    val trackIds: Set<Long> = emptySet(),
    val albumIds: Set<Long> = emptySet(),
    val artistNames: Set<String> = emptySet(),
    val folderPaths: Set<String> = emptySet(),
)

/**
 * Persists user-favorited tracks, albums, artists, and folders locally with reactive updates.
 */
class FavoritesRepository(
    private val preferences: SharedPreferences,
) {
    private val _favorites = MutableStateFlow(loadSnapshot())
    val favorites: StateFlow<FavoritesSnapshot> = _favorites.asStateFlow()

    // Keeps UI and PlaybackService notification favorite states synchronized across instances.
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _favorites.value = loadSnapshot()
    }

    init {
        preferences.registerOnSharedPreferenceChangeListener(prefsListener)
    }

    constructor(context: Context) : this(
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    fun toggleTrack(trackId: Long) {
        val current = _favorites.value
        val updated = if (trackId in current.trackIds) current.trackIds - trackId else current.trackIds + trackId
        _favorites.value = current.copy(trackIds = updated)
        preferences.edit().putStringSet(KEY_FAVORITE_TRACK_IDS, updated.map { it.toString() }.toSet()).apply()
    }

    fun toggleAlbum(albumId: Long) {
        val current = _favorites.value
        val updated = if (albumId in current.albumIds) current.albumIds - albumId else current.albumIds + albumId
        _favorites.value = current.copy(albumIds = updated)
        preferences.edit().putStringSet(KEY_FAVORITE_ALBUM_IDS, updated.map { it.toString() }.toSet()).apply()
    }

    fun toggleArtist(artistName: String) {
        val current = _favorites.value
        val updated = if (artistName in current.artistNames) {
            current.artistNames - artistName
        } else {
            current.artistNames + artistName
        }
        _favorites.value = current.copy(artistNames = updated)
        preferences.edit().putStringSet(KEY_FAVORITE_ARTISTS, updated.toSet()).apply()
    }

    fun toggleFolder(folderPath: String) {
        val current = _favorites.value
        val updated = if (folderPath in current.folderPaths) {
            current.folderPaths - folderPath
        } else {
            current.folderPaths + folderPath
        }
        _favorites.value = current.copy(folderPaths = updated)
        preferences.edit().putStringSet(KEY_FAVORITE_FOLDERS, updated.toSet()).apply()
    }

    fun removeMultiple(
        trackIds: Set<Long> = emptySet(),
        albumIds: Set<Long> = emptySet(),
        artistNames: Set<String> = emptySet(),
        folderPaths: Set<String> = emptySet(),
    ) {
        val current = _favorites.value
        val next = current.copy(
            trackIds = current.trackIds - trackIds,
            albumIds = current.albumIds - albumIds,
            artistNames = current.artistNames - artistNames,
            folderPaths = current.folderPaths - folderPaths,
        )
        _favorites.value = next
        preferences.edit()
            .putStringSet(KEY_FAVORITE_TRACK_IDS, next.trackIds.map { it.toString() }.toSet())
            .putStringSet(KEY_FAVORITE_ALBUM_IDS, next.albumIds.map { it.toString() }.toSet())
            .putStringSet(KEY_FAVORITE_ARTISTS, next.artistNames)
            .putStringSet(KEY_FAVORITE_FOLDERS, next.folderPaths)
            .apply()
    }

    private fun loadSnapshot(): FavoritesSnapshot =
        FavoritesSnapshot(
            trackIds = preferences.getStringSet(KEY_FAVORITE_TRACK_IDS, emptySet())
                .orEmpty().mapNotNull { it.toLongOrNull() }.toSet(),
            albumIds = preferences.getStringSet(KEY_FAVORITE_ALBUM_IDS, emptySet())
                .orEmpty().mapNotNull { it.toLongOrNull() }.toSet(),
            artistNames = preferences.getStringSet(KEY_FAVORITE_ARTISTS, emptySet())
                .orEmpty().toSet(),
            folderPaths = preferences.getStringSet(KEY_FAVORITE_FOLDERS, emptySet())
                .orEmpty().toSet(),
        )

    companion object {
        private const val PREFS_NAME = "smusic_favorites"
        private const val KEY_FAVORITE_TRACK_IDS = "favorite_track_ids"
        private const val KEY_FAVORITE_ALBUM_IDS = "favorite_album_ids"
        private const val KEY_FAVORITE_ARTISTS = "favorite_artists"
        private const val KEY_FAVORITE_FOLDERS = "favorite_folders"
    }
}
