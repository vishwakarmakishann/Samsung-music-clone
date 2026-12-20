package com.example.smusic.data

import android.content.Context
import android.content.SharedPreferences
import com.example.smusic.data.model.PlaylistItem
import com.example.smusic.data.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class UserPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<Long>,
    val createdAtMs: Long,
)

data class PlaylistsSnapshot(
    val userPlaylists: List<UserPlaylist> = emptyList(),
    val playCounts: Map<Long, Int> = emptyMap(),
    val recentlyPlayedIds: List<Long> = emptyList(),
)

/**
 * Persists user-created playlists, play counts (Most played), and play history (Recently played)
 * using a dependency-free line-based codec that is fast and JVM unit-testable.
 */
class PlaylistsRepository(
    private val preferences: SharedPreferences,
) {
    private val _state = MutableStateFlow(loadSnapshot())
    val state: StateFlow<PlaylistsSnapshot> = _state.asStateFlow()

    constructor(context: Context) : this(
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    fun nextDefaultPlaylistName(): String {
        val existing = _state.value.userPlaylists.map { it.name.lowercase() }.toSet()
        var n = 1
        while (true) {
            val candidate = "Playlist %03d".format(n)
            if (candidate.lowercase() !in existing) return candidate
            n++
        }
    }

    fun createPlaylist(name: String, initialTrackIds: List<Long> = emptyList()): UserPlaylist? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val playlist = UserPlaylist(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            trackIds = initialTrackIds.distinct(),
            createdAtMs = System.currentTimeMillis(),
        )
        val current = _state.value
        val updated = current.copy(userPlaylists = current.userPlaylists + playlist)
        persistPlaylists(updated.userPlaylists)
        _state.value = updated
        return playlist
    }

    fun renamePlaylist(playlistId: String, newName: String): Boolean {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return false
        val current = _state.value
        val idx = current.userPlaylists.indexOfFirst { it.id == playlistId }
        if (idx < 0) return false
        val mutable = current.userPlaylists.toMutableList()
        mutable[idx] = mutable[idx].copy(name = trimmed)
        persistPlaylists(mutable)
        _state.value = current.copy(userPlaylists = mutable)
        return true
    }

    fun deletePlaylist(playlistId: String) {
        deletePlaylists(listOf(playlistId))
    }

    fun deletePlaylists(playlistIds: List<String>) {
        if (playlistIds.isEmpty()) return
        val idSet = playlistIds.toSet()
        val current = _state.value
        val filtered = current.userPlaylists.filterNot { it.id in idSet }
        if (filtered.size == current.userPlaylists.size) return
        persistPlaylists(filtered)
        _state.value = current.copy(userPlaylists = filtered)
    }

    fun addTracksToPlaylist(playlistId: String, trackIds: List<Long>): Int {
        if (trackIds.isEmpty()) return 0
        val current = _state.value
        val idx = current.userPlaylists.indexOfFirst { it.id == playlistId }
        if (idx < 0) return 0
        val existing = current.userPlaylists[idx]
        val existingSet = existing.trackIds.toSet()
        val toAdd = trackIds.distinct().filterNot { it in existingSet }
        if (toAdd.isEmpty()) return 0
        val mutable = current.userPlaylists.toMutableList()
        mutable[idx] = existing.copy(trackIds = existing.trackIds + toAdd)
        persistPlaylists(mutable)
        _state.value = current.copy(userPlaylists = mutable)
        return toAdd.size
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: Long) {
        val current = _state.value
        val idx = current.userPlaylists.indexOfFirst { it.id == playlistId }
        if (idx < 0) return
        val existing = current.userPlaylists[idx]
        val updatedIds = existing.trackIds.filterNot { it == trackId }
        if (updatedIds.size == existing.trackIds.size) return
        val mutable = current.userPlaylists.toMutableList()
        mutable[idx] = existing.copy(trackIds = updatedIds)
        persistPlaylists(mutable)
        _state.value = current.copy(userPlaylists = mutable)
    }

    fun removeDeletedTrackEverywhere(trackId: Long) {
        val current = _state.value
        val updatedPlaylists = current.userPlaylists.map { pl ->
            if (trackId in pl.trackIds) pl.copy(trackIds = pl.trackIds.filterNot { it == trackId }) else pl
        }
        val updatedCounts = current.playCounts - trackId
        val updatedRecent = current.recentlyPlayedIds.filterNot { it == trackId }
        persistPlaylists(updatedPlaylists)
        persistPlayCounts(updatedCounts)
        persistRecentlyPlayed(updatedRecent)
        _state.value = PlaylistsSnapshot(updatedPlaylists, updatedCounts, updatedRecent)
    }

    fun recordTrackPlayed(trackId: Long) {
        val current = _state.value
        val nextCounts = current.playCounts.toMutableMap().apply {
            this[trackId] = (this[trackId] ?: 0) + 1
        }
        val nextRecent = buildList(MAX_RECENT_TRACKS) {
            add(trackId)
            current.recentlyPlayedIds.forEach { id ->
                if (id != trackId && size < MAX_RECENT_TRACKS) add(id)
            }
        }
        persistPlayCounts(nextCounts)
        persistRecentlyPlayed(nextRecent)
        _state.value = current.copy(playCounts = nextCounts, recentlyPlayedIds = nextRecent)
    }

    private fun loadSnapshot(): PlaylistsSnapshot {
        val playlists = decodePlaylists(preferences.getString(KEY_USER_PLAYLISTS, null).orEmpty())
        val playCounts = decodePlayCounts(preferences.getString(KEY_PLAY_COUNTS, null).orEmpty())
        val recent = decodeIdList(preferences.getString(KEY_RECENTLY_PLAYED, null).orEmpty())
        return PlaylistsSnapshot(playlists, playCounts, recent)
    }

    private fun persistPlaylists(playlists: List<UserPlaylist>) {
        preferences.edit().putString(KEY_USER_PLAYLISTS, encodePlaylists(playlists)).apply()
    }

    private fun persistPlayCounts(counts: Map<Long, Int>) {
        preferences.edit().putString(KEY_PLAY_COUNTS, encodePlayCounts(counts)).apply()
    }

    private fun persistRecentlyPlayed(ids: List<Long>) {
        preferences.edit().putString(KEY_RECENTLY_PLAYED, encodeIdList(ids)).apply()
    }

    companion object {
        const val SMART_RECENTLY_ADDED = "smart_recently_added"
        const val SMART_MOST_PLAYED = "smart_most_played"
        const val SMART_RECENTLY_PLAYED = "smart_recently_played"

        private const val PREFS_NAME = "smusic_playlists"
        private const val KEY_USER_PLAYLISTS = "user_playlists_v1"
        private const val KEY_PLAY_COUNTS = "play_counts_v1"
        private const val KEY_RECENTLY_PLAYED = "recently_played_v1"
        private const val MAX_RECENT_TRACKS = 50

        /**
         * Pure-Kotlin ID ordering logic for smart playlists (JVM unit-testable without Android Uri).
         */
        internal fun computeSmartPlaylistIds(
            trackMeta: List<Triple<Long, String, Long>>, // (id, title, dateAdded)
            snapshot: PlaylistsSnapshot,
        ): Triple<List<Long>, List<Long>, List<Long>> {
            val validIds = trackMeta.map { it.first }.toSet()
            val recentlyAdded = trackMeta
                .sortedWith(compareByDescending<Triple<Long, String, Long>> { it.third }.thenBy { it.second.lowercase() })
                .map { it.first }
            val mostPlayed = snapshot.playCounts.entries
                .filter { it.value > 0 && it.key in validIds }
                .sortedByDescending { it.value }
                .map { it.key }
            val recentlyPlayed = snapshot.recentlyPlayedIds
                .filter { it in validIds }
            return Triple(recentlyAdded, mostPlayed, recentlyPlayed)
        }

        /**
         * Builds the 3 Samsung Music smart playlists in exact One UI carousel order.
         */
        fun buildSmartPlaylists(
            allTracks: List<Track>,
            snapshot: PlaylistsSnapshot,
        ): List<PlaylistItem> {
            val byId = allTracks.associateBy { it.id }
            val (recentAddIds, mostPlayedIds, recentPlayIds) = computeSmartPlaylistIds(
                trackMeta = allTracks.map { Triple(it.id, it.title, it.dateAdded) },
                snapshot = snapshot,
            )
            return listOf(
                PlaylistItem(SMART_RECENTLY_ADDED, "Recently added", true, recentAddIds.mapNotNull { byId[it] }),
                PlaylistItem(SMART_MOST_PLAYED, "Most played", true, mostPlayedIds.mapNotNull { byId[it] }),
                PlaylistItem(SMART_RECENTLY_PLAYED, "Recently played", true, recentPlayIds.mapNotNull { byId[it] }),
            )
        }

        fun buildUserPlaylistItems(
            allTracks: List<Track>,
            snapshot: PlaylistsSnapshot,
        ): List<PlaylistItem> {
            val byId = allTracks.associateBy { it.id }
            return snapshot.userPlaylists.map { pl ->
                PlaylistItem(
                    key = pl.id,
                    name = pl.name,
                    isSmart = false,
                    tracks = pl.trackIds.mapNotNull { byId[it] },
                )
            }
        }

        internal fun encodePlaylists(playlists: List<UserPlaylist>): String =
            playlists.joinToString("\n") { pl ->
                listOf(
                    pl.id,
                    escape(pl.name),
                    pl.createdAtMs.toString(),
                    encodeIdList(pl.trackIds),
                ).joinToString("\t")
            }

        internal fun decodePlaylists(raw: String): List<UserPlaylist> {
            if (raw.isBlank()) return emptyList()
            return raw.lineSequence().mapNotNull { line ->
                if (line.isBlank()) return@mapNotNull null
                val parts = line.split('\t')
                if (parts.size < 4) return@mapNotNull null
                val id = parts[0]
                val name = unescape(parts[1])
                val created = parts[2].toLongOrNull() ?: 0L
                val ids = decodeIdList(parts[3])
                if (id.isBlank() || name.isBlank()) null else UserPlaylist(id, name, ids, created)
            }.toList()
        }

        internal fun encodePlayCounts(counts: Map<Long, Int>): String =
            counts.entries.joinToString(",") { "${it.key}:${it.value}" }

        internal fun decodePlayCounts(raw: String): Map<Long, Int> {
            if (raw.isBlank()) return emptyMap()
            val out = LinkedHashMap<Long, Int>()
            raw.split(',').forEach { token ->
                val pair = token.split(':')
                if (pair.size == 2) {
                    val id = pair[0].toLongOrNull()
                    val cnt = pair[1].toIntOrNull()
                    if (id != null && cnt != null && cnt > 0) out[id] = cnt
                }
            }
            return out
        }

        internal fun encodeIdList(ids: List<Long>): String = ids.joinToString(",")

        internal fun decodeIdList(raw: String): List<Long> =
            if (raw.isBlank()) emptyList() else raw.split(',').mapNotNull { it.trim().toLongOrNull() }

        private fun escape(value: String): String =
            value.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n")

        private fun unescape(value: String): String {
            val sb = StringBuilder(value.length)
            var i = 0
            while (i < value.length) {
                val ch = value[i]
                if (ch == '\\' && i + 1 < value.length) {
                    when (value[i + 1]) {
                        't' -> sb.append('\t')
                        'n' -> sb.append('\n')
                        '\\' -> sb.append('\\')
                        else -> sb.append(value[i + 1])
                    }
                    i += 2
                } else {
                    sb.append(ch)
                    i++
                }
            }
            return sb.toString()
        }
    }
}
