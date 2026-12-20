package com.example.smusic.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import com.example.smusic.data.model.LibraryTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("Match phone setting"),
    LIGHT("Always off"),
    DARK("Always on"),
}

enum class QueuePlaybackMode(val label: String) {
    PLAY_ALL("Play all tracks"),
    PLAY_SELECTED("Play selected track"),
}

enum class QueueAddOrder(val label: String) {
    TOP("Add to top"),
    BOTTOM("Add to bottom"),
    AFTER_CURRENT("Add after current track"),
}

@Immutable
data class UserSettings(
    val enabledTabs: List<LibraryTab> = LibraryTab.DEFAULT_ENABLED,
    val tabOrder: List<LibraryTab> = LibraryTab.entries,
    val playbackSpeed: Float = 1.0f,
    val crossfadeSeconds: Int = 0,
    val skipSilenceEnabled: Boolean = false,
    val gaplessPlaybackEnabled: Boolean = true,
    val controlFromLockScreen: Boolean = true,
    val musicWithScreenOff: Boolean = true,
    val queuePlaybackMode: QueuePlaybackMode = QueuePlaybackMode.PLAY_ALL,
    val queueAddOrder: QueueAddOrder = QueueAddOrder.TOP,
    val dontAllowDuplicates: Boolean = true,
    val allowExternalDevices: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val recentSearches: List<String> = emptyList(),
    val viewByAlbumArtist: Boolean = false,
    val foldersAsTree: Boolean = false,
    val hiddenFolderPaths: Set<String> = emptySet(),
)

/**
 * Persists user settings (tabs order/visibility, playback speed, skip silence, gapless,
 * dark mode, and recent search queries) using a clean, JVM-testable codec.
 */
class SettingsRepository(
    private val preferences: SharedPreferences,
) {
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    constructor(context: Context) : this(
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    fun setPlaybackSpeed(speed: Float) {
        val clamped = clampSpeed(speed)
        preferences.edit().putFloat(KEY_PLAYBACK_SPEED, clamped).apply()
        _settings.value = _settings.value.copy(playbackSpeed = clamped)
    }

    fun setSkipSilence(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_SKIP_SILENCE, enabled).apply()
        _settings.value = _settings.value.copy(skipSilenceEnabled = enabled)
    }

    fun setGaplessPlayback(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_GAPLESS, enabled).apply()
        _settings.value = _settings.value.copy(gaplessPlaybackEnabled = enabled)
    }

    fun setCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 5)
        preferences.edit().putInt(KEY_CROSSFADE_SECONDS, clamped).apply()
        _settings.value = _settings.value.copy(crossfadeSeconds = clamped)
    }

    fun setControlFromLockScreen(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_LOCK_SCREEN, enabled).apply()
        _settings.value = _settings.value.copy(controlFromLockScreen = enabled)
    }

    fun setMusicWithScreenOff(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_MUSIC_SCREEN_OFF, enabled).apply()
        _settings.value = _settings.value.copy(musicWithScreenOff = enabled)
    }

    fun setQueuePlaybackMode(mode: QueuePlaybackMode) {
        preferences.edit().putString(KEY_QUEUE_PLAYBACK_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(queuePlaybackMode = mode)
    }

    fun setQueueAddOrder(order: QueueAddOrder) {
        preferences.edit().putString(KEY_QUEUE_ADD_ORDER, order.name).apply()
        _settings.value = _settings.value.copy(queueAddOrder = order)
    }

    fun setDontAllowDuplicates(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_NO_DUPLICATES, enabled).apply()
        _settings.value = _settings.value.copy(dontAllowDuplicates = enabled)
    }

    fun setAllowExternalDevices(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_EXTERNAL_DEVICES, enabled).apply()
        _settings.value = _settings.value.copy(allowExternalDevices = enabled)
    }

    fun setThemeMode(mode: ThemeMode) {
        preferences.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun toggleTab(tab: LibraryTab) {
        if (tab.isLocked) return // Core tabs (Favorites, Playlists, Tracks) remain locked on
        val current = _settings.value
        val nextEnabledSet = current.enabledTabs.toMutableSet()
        if (tab in nextEnabledSet) {
            if (nextEnabledSet.size <= 1) return // Never allow zero visible tabs
            nextEnabledSet.remove(tab)
        } else {
            nextEnabledSet.add(tab)
        }
        val nextEnabled = current.tabOrder.filter { it in nextEnabledSet || it.isLocked }
        persistTabs(current.tabOrder, nextEnabled)
        _settings.value = current.copy(enabledTabs = nextEnabled)
    }

    fun moveTab(fromIndex: Int, toIndex: Int) {
        val current = _settings.value
        if (fromIndex !in current.tabOrder.indices || toIndex !in current.tabOrder.indices || fromIndex == toIndex) {
            return
        }
        val nextOrder = current.tabOrder.toMutableList().apply {
            val moved = removeAt(fromIndex)
            add(toIndex, moved)
        }
        val enabledSet = current.enabledTabs.toSet()
        val nextEnabled = nextOrder.filter { it in enabledSet }
        persistTabs(nextOrder, nextEnabled)
        _settings.value = current.copy(tabOrder = nextOrder, enabledTabs = nextEnabled)
    }

    fun addRecentSearch(query: String) {
        val updated = addSearchQuery(_settings.value.recentSearches, query)
        if (updated == _settings.value.recentSearches) return
        preferences.edit().putString(KEY_RECENT_SEARCHES, encodeList(updated)).apply()
        _settings.value = _settings.value.copy(recentSearches = updated)
    }

    fun removeRecentSearch(query: String) {
        val updated = _settings.value.recentSearches.filterNot { it.equals(query, ignoreCase = true) }
        preferences.edit().putString(KEY_RECENT_SEARCHES, encodeList(updated)).apply()
        _settings.value = _settings.value.copy(recentSearches = updated)
    }

    fun clearRecentSearches() {
        preferences.edit().remove(KEY_RECENT_SEARCHES).apply()
        _settings.value = _settings.value.copy(recentSearches = emptyList())
    }

    fun setViewByAlbumArtist(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_VIEW_BY_ALBUM_ARTIST, enabled).apply()
        _settings.value = _settings.value.copy(viewByAlbumArtist = enabled)
    }

    fun setFoldersAsTree(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_FOLDERS_AS_TREE, enabled).apply()
        _settings.value = _settings.value.copy(foldersAsTree = enabled)
    }

    fun setHiddenFolderPaths(paths: Set<String>) {
        preferences.edit().putStringSet(KEY_HIDDEN_FOLDERS, paths).apply()
        _settings.value = _settings.value.copy(hiddenFolderPaths = paths)
    }

    private fun persistTabs(order: List<LibraryTab>, enabled: List<LibraryTab>) {
        preferences.edit()
            .putString(KEY_TAB_ORDER, order.joinToString(",") { it.name })
            .putString(KEY_ENABLED_TABS, enabled.joinToString(",") { it.name })
            .apply()
    }

    private fun load(): UserSettings {
        val allTabs = LibraryTab.entries
        val rawOrder = preferences.getString(KEY_TAB_ORDER, null)
            ?.split(",")
            ?.mapNotNull { name -> allTabs.firstOrNull { it.name == name } }
            ?.distinct()
            .orEmpty()
        val tabOrder = (rawOrder + allTabs.filterNot { it in rawOrder }).ifEmpty { allTabs }

        val rawEnabled = preferences.getString(KEY_ENABLED_TABS, null)
            ?.split(",")
            ?.mapNotNull { name -> allTabs.firstOrNull { it.name == name } }
            ?.toSet()
        val enabledTabs = if (rawEnabled.isNullOrEmpty()) {
            tabOrder.filter { it.defaultEnabled }
        } else {
            tabOrder.filter { it in rawEnabled || it.isLocked }.ifEmpty { LibraryTab.DEFAULT_ENABLED }
        }

        val speed = clampSpeed(preferences.getFloat(KEY_PLAYBACK_SPEED, 1.0f))
        val crossfadeSeconds = preferences.getInt(KEY_CROSSFADE_SECONDS, 0).coerceIn(0, 5)
        val skipSilence = preferences.getBoolean(KEY_SKIP_SILENCE, false)
        val gapless = preferences.getBoolean(KEY_GAPLESS, true)
        val lockScreen = preferences.getBoolean(KEY_LOCK_SCREEN, true)
        val screenOff = preferences.getBoolean(KEY_MUSIC_SCREEN_OFF, true)
        val queueMode = preferences.getString(KEY_QUEUE_PLAYBACK_MODE, null)
            ?.let { name -> QueuePlaybackMode.entries.firstOrNull { it.name == name } }
            ?: QueuePlaybackMode.PLAY_ALL
        val queueAddOrder = preferences.getString(KEY_QUEUE_ADD_ORDER, null)
            ?.let { name -> QueueAddOrder.entries.firstOrNull { it.name == name } }
            ?: QueueAddOrder.TOP
        val noDuplicates = preferences.getBoolean(KEY_NO_DUPLICATES, true)
        val externalDevices = preferences.getBoolean(KEY_EXTERNAL_DEVICES, true)
        val themeMode = preferences.getString(KEY_THEME_MODE, null)
            ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
            ?: ThemeMode.SYSTEM
        val recentSearches = decodeList(preferences.getString(KEY_RECENT_SEARCHES, null))
        val viewByAlbumArtist = preferences.getBoolean(KEY_VIEW_BY_ALBUM_ARTIST, false)
        val foldersAsTree = preferences.getBoolean(KEY_FOLDERS_AS_TREE, false)
        val hiddenFolders = preferences.getStringSet(KEY_HIDDEN_FOLDERS, null)?.toSet().orEmpty()

        return UserSettings(
            enabledTabs = enabledTabs,
            tabOrder = tabOrder,
            playbackSpeed = speed,
            crossfadeSeconds = crossfadeSeconds,
            skipSilenceEnabled = skipSilence,
            gaplessPlaybackEnabled = gapless,
            controlFromLockScreen = lockScreen,
            musicWithScreenOff = screenOff,
            queuePlaybackMode = queueMode,
            queueAddOrder = queueAddOrder,
            dontAllowDuplicates = noDuplicates,
            allowExternalDevices = externalDevices,
            themeMode = themeMode,
            recentSearches = recentSearches,
            viewByAlbumArtist = viewByAlbumArtist,
            foldersAsTree = foldersAsTree,
            hiddenFolderPaths = hiddenFolders,
        )
    }

    companion object {
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 2.0f
        const val MAX_RECENT_SEARCHES = 15

        private const val PREFS_NAME = "smusic_settings"
        private const val KEY_TAB_ORDER = "tab_order"
        private const val KEY_ENABLED_TABS = "enabled_tabs"
        private const val KEY_PLAYBACK_SPEED = "playback_speed"
        private const val KEY_SKIP_SILENCE = "skip_silence"
        private const val KEY_GAPLESS = "gapless_playback"
        private const val KEY_CROSSFADE_SECONDS = "crossfade_seconds"
        private const val KEY_LOCK_SCREEN = "control_from_lock_screen"
        private const val KEY_MUSIC_SCREEN_OFF = "music_with_screen_off"
        private const val KEY_QUEUE_PLAYBACK_MODE = "queue_playback_mode"
        private const val KEY_QUEUE_ADD_ORDER = "queue_add_order"
        private const val KEY_NO_DUPLICATES = "dont_allow_duplicates"
        private const val KEY_EXTERNAL_DEVICES = "allow_external_devices"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_RECENT_SEARCHES = "recent_searches"
        private const val KEY_VIEW_BY_ALBUM_ARTIST = "view_by_album_artist"
        private const val KEY_FOLDERS_AS_TREE = "folders_as_tree"
        private const val KEY_HIDDEN_FOLDERS = "hidden_folder_paths"
        private const val SEP = "\u001F"

        fun clampSpeed(speed: Float): Float =
            ((speed.coerceIn(MIN_SPEED, MAX_SPEED) * 10f).toInt() / 10f).coerceIn(MIN_SPEED, MAX_SPEED)

        fun addSearchQuery(existing: List<String>, rawQuery: String): List<String> {
            val trimmed = rawQuery.trim()
            if (trimmed.isEmpty()) return existing
            return buildList(MAX_RECENT_SEARCHES) {
                add(trimmed)
                existing.forEach { q ->
                    if (!q.equals(trimmed, ignoreCase = true) && size < MAX_RECENT_SEARCHES) {
                        add(q)
                    }
                }
            }
        }

        private fun encodeList(items: List<String>): String =
            items.joinToString(SEP) { it.replace(SEP, " ") }

        private fun decodeList(raw: String?): List<String> {
            if (raw.isNullOrEmpty()) return emptyList()
            return raw.split(SEP).map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_RECENT_SEARCHES)
        }
    }
}

