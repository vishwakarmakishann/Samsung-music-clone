package com.example.smusic.data

import android.content.Context
import android.content.SharedPreferences
import androidx.media3.common.Player

/**
 * Snapshot of playback state saved locally so cold restarts resume where the user left off.
 */
data class SavedPlaybackState(
    val trackId: Long,
    val positionMs: Long,
    val queueTrackIds: List<Long>,
    val shuffleEnabled: Boolean,
    val repeatMode: Int,
)

/**
 * Persists the last played track, queue order, position, shuffle, and repeat mode.
 */
class PlaybackStateStore(
    private val preferences: SharedPreferences,
) {
    constructor(context: Context) : this(
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    fun save(state: SavedPlaybackState) {
        if (state.trackId <= 0L || state.queueTrackIds.isEmpty()) return
        preferences.edit()
            .putLong(KEY_TRACK_ID, state.trackId)
            .putLong(KEY_POSITION_MS, state.positionMs.coerceAtLeast(0L))
            .putString(KEY_QUEUE_IDS, encodeQueueIds(state.queueTrackIds))
            .putBoolean(KEY_SHUFFLE_ENABLED, state.shuffleEnabled)
            .putInt(KEY_REPEAT_MODE, state.repeatMode)
            .apply()
    }

    /**
     * Lightweight O(1) position update used during periodic playback polling so we never
     * re-serialize the entire queue ID list every 1.5s.
     */
    fun savePositionOnly(
        trackId: Long,
        positionMs: Long,
        shuffleEnabled: Boolean,
        repeatMode: Int,
    ) {
        if (trackId <= 0L) return
        preferences.edit()
            .putLong(KEY_TRACK_ID, trackId)
            .putLong(KEY_POSITION_MS, positionMs.coerceAtLeast(0L))
            .putBoolean(KEY_SHUFFLE_ENABLED, shuffleEnabled)
            .putInt(KEY_REPEAT_MODE, repeatMode)
            .apply()
    }

    fun load(): SavedPlaybackState? {
        val trackId = preferences.getLong(KEY_TRACK_ID, -1L)
        if (trackId <= 0L) return null
        val queueIds = decodeQueueIds(preferences.getString(KEY_QUEUE_IDS, null))
        return SavedPlaybackState(
            trackId = trackId,
            positionMs = preferences.getLong(KEY_POSITION_MS, 0L).coerceAtLeast(0L),
            queueTrackIds = queueIds,
            shuffleEnabled = preferences.getBoolean(KEY_SHUFFLE_ENABLED, false),
            repeatMode = preferences.getInt(KEY_REPEAT_MODE, Player.REPEAT_MODE_OFF),
        )
    }

    companion object {
        private const val PREFS_NAME = "smusic_playback_state"
        private const val KEY_TRACK_ID = "last_track_id"
        private const val KEY_POSITION_MS = "last_position_ms"
        private const val KEY_QUEUE_IDS = "last_queue_track_ids"
        private const val KEY_SHUFFLE_ENABLED = "last_shuffle_enabled"
        private const val KEY_REPEAT_MODE = "last_repeat_mode"

        internal fun encodeQueueIds(ids: List<Long>): String =
            ids.joinToString(",")

        internal fun decodeQueueIds(raw: String?): List<Long> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.split(',')
                .mapNotNull { it.trim().toLongOrNull() }
                .filter { it > 0L }
        }
    }
}
