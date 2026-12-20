package com.example.smusic.ui

import android.Manifest
import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.IntentSender
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.smusic.data.AlbumArtLoader
import com.example.smusic.data.CachedArtwork
import com.example.smusic.data.FavoritesRepository
import com.example.smusic.data.FavoritesSnapshot
import com.example.smusic.data.LibraryCacheStore
import com.example.smusic.data.LibraryGrouper
import com.example.smusic.data.MediaStoreAudioScanner
import com.example.smusic.data.PlaybackStateStore
import com.example.smusic.data.PlaylistsRepository
import com.example.smusic.data.PlaylistsSnapshot
import com.example.smusic.data.SavedPlaybackState
import com.example.smusic.data.QueueAddOrder
import com.example.smusic.data.QueuePlaybackMode
import com.example.smusic.data.SettingsRepository
import com.example.smusic.data.ThemeMode
import com.example.smusic.data.TrackDetails
import com.example.smusic.data.TrackDetailsLoader
import com.example.smusic.data.UserSettings
import com.example.smusic.data.model.AlbumItem
import com.example.smusic.data.model.AlbumSortOrder
import com.example.smusic.data.model.ArtistItem
import com.example.smusic.data.model.ComposerItem
import com.example.smusic.data.model.FolderItem
import com.example.smusic.data.model.GenreItem
import com.example.smusic.data.model.LibraryTab
import com.example.smusic.data.model.PlaylistItem
import com.example.smusic.data.model.QueueSortOrder
import com.example.smusic.data.model.Track
import com.example.smusic.data.model.TrackSortOrder
import com.example.smusic.playback.PlaybackService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Repeat modes matching Samsung Music's Off -> All -> One cycle.
 */
enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

/**
 * Represents a single entry in the active playback order.
 */
@Immutable
data class QueueEntry(
    val queueIndex: Int,
    val trackId: Long?,
    val title: String,
    val artist: String,
    val albumArtUri: Uri?,
    val track: Track?,
)

/**
 * Immutable UI snapshot excluding high-frequency playback position ticks so screens don't recompose 4x/sec.
 */
@Immutable
data class PlayerUiState(
    val hasAudioPermission: Boolean = false,
    val hasInitializedLibrary: Boolean = false,
    val isLoadingTracks: Boolean = false,
    val tracks: List<Track> = emptyList(),
    val sortedTracks: List<Track> = emptyList(),
    val albums: List<AlbumItem> = emptyList(),
    val artists: List<ArtistItem> = emptyList(),
    val folders: List<FolderItem> = emptyList(),
    val allFolders: List<FolderItem> = emptyList(),
    val genres: List<GenreItem> = emptyList(),
    val composers: List<ComposerItem> = emptyList(),
    val smartPlaylists: List<PlaylistItem> = emptyList(),
    val userPlaylists: List<PlaylistItem> = emptyList(),
    val trackSortOrder: TrackSortOrder = TrackSortOrder.NAME,
    val albumSortOrder: AlbumSortOrder = AlbumSortOrder.RELEASE,
    val currentTrackId: Long? = null,
    val currentTrack: Track? = null,
    val currentTrackTitle: String? = null,
    val currentTrackArtist: String? = null,
    val isPlaying: Boolean = false,
    val canSkipNext: Boolean = false,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val durationMs: Long = 0L,
    val favorites: FavoritesSnapshot = FavoritesSnapshot(),
    val queue: List<QueueEntry> = emptyList(),
    val queueSortOrder: QueueSortOrder = QueueSortOrder.CUSTOM,
    val currentQueuePosition: Int = -1,
    val currentVolume: Int = 0,
    val maxVolume: Int = 15,
    val volumePercent: Int = 0,
    val selectedTrackDetails: TrackDetails? = null,
    val settings: UserSettings = UserSettings(),
    val sleepTimerEndMs: Long = 0L,
    val isProcessingDelete: Boolean = false,
    val deleteCompletedToken: Int = 0,
    val toastMessage: String? = null,
    val errorMessage: String? = null,
) {
    val favoriteTrackIds: Set<Long> get() = favorites.trackIds
    val isCurrentFavorite: Boolean
        get() = currentTrackId != null && currentTrackId in favorites.trackIds
    val allPlaylists: List<PlaylistItem> get() = smartPlaylists + userPlaylists
}

/**
 * Bridges MediaStore library scanning, favorites, volume, and Media3 playback to Compose UI.
 */
class PlayerViewModel(application: Application) : AndroidViewModel(application) {
    private val scanner = MediaStoreAudioScanner(application.contentResolver)
    private val libraryCacheStore = LibraryCacheStore(application)
    val albumArtLoader = AlbumArtLoader(application)
    private val trackDetailsLoader = TrackDetailsLoader(application.contentResolver)
    private val favoritesRepository = FavoritesRepository(application)
    private val playlistsRepository = PlaylistsRepository(application)
    private val settingsRepository = SettingsRepository(application)
    private val playbackStateStore = PlaybackStateStore(application)
    private val audioManager = application.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var lastRecordedPlayedTrackId: Long? = null
    private var pendingDeleteTrackIds: List<Long> = emptyList()
    private var cachedTracksById: Map<Long, Track> = emptyMap()
    private var cachedOrderedIndices: List<Int> = emptyList()
    private var cachedQueue: List<QueueEntry> = emptyList()
    private var cachedQueueTrackIds: List<Long> = emptyList()
    private var cachedQueueIndexToPos: Map<Int, Int> = emptyMap()
    private var queueNeedsRebuild: Boolean = true
    private var lastPersistedQueueVersion: Int = -1
    private var queueVersion: Int = 0

    private val _uiState = MutableStateFlow(
        createInitialState(application, audioManager, favoritesRepository.favorites.value, settingsRepository.settings.value),
    )
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    // Isolated high-frequency position flow so only the SeekBar leaf composable recomposes on ticks.
    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    private var sleepTimerJob: Job? = null

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressPollingJob: Job? = null
    private var pendingPlayRequest: Triple<List<Track>, Int, Boolean>? = null
    private var hasAttemptedRestore = false
    private var lastPersistedPositionMs = -1L
    private var volumeReceiverRegistered = false

    private val volumeChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            syncVolumeState()
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(
                    Player.EVENT_TIMELINE_CHANGED,
                    Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                )
            ) {
                queueNeedsRebuild = true
            }
            val relevant = events.containsAny(
                Player.EVENT_TIMELINE_CHANGED,
                Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_MEDIA_METADATA_CHANGED,
                Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_PLAY_WHEN_READY_CHANGED,
                Player.EVENT_PLAYBACK_SUPPRESSION_REASON_CHANGED,
                Player.EVENT_IS_PLAYING_CHANGED,
                Player.EVENT_REPEAT_MODE_CHANGED,
                Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                Player.EVENT_AVAILABLE_COMMANDS_CHANGED,
            )
            if (relevant) {
                syncPlaybackState(player, forceQueueRebuild = queueNeedsRebuild)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                startProgressPolling()
            } else {
                stopProgressPolling()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    errorMessage = error.localizedMessage ?: "Playback failed (${error.errorCodeName})",
                )
            }
        }
    }

    init {
        observeFavorites()
        observePlaylists()
        observeSettings()
        registerVolumeReceiver()
        connectController()
        if (_uiState.value.hasAudioPermission) {
            loadCachedThenRefresh()
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepository.settings.collect { next ->
                _uiState.update { it.copy(settings = next) }
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = SettingsRepository.clampSpeed(speed)
        settingsRepository.setPlaybackSpeed(clamped)
        mediaController?.setPlaybackSpeed(clamped)
    }

    fun setSkipSilence(enabled: Boolean) {
        settingsRepository.setSkipSilence(enabled)
        sendSkipSilenceCommand(mediaController, enabled)
    }

    private fun sendSkipSilenceCommand(controller: MediaController?, enabled: Boolean) {
        controller ?: return
        val args = Bundle().apply { putBoolean(PlaybackService.ARG_ENABLED, enabled) }
        controller.sendCustomCommand(PlaybackService.COMMAND_SET_SKIP_SILENCE, args)
    }

    fun setGaplessPlayback(enabled: Boolean) {
        settingsRepository.setGaplessPlayback(enabled)
    }

    fun setCrossfadeSeconds(seconds: Int) {
        settingsRepository.setCrossfadeSeconds(seconds)
        val controller = mediaController ?: return
        val args = Bundle().apply { putInt(PlaybackService.ARG_SECONDS, seconds.coerceIn(0, 5)) }
        controller.sendCustomCommand(PlaybackService.COMMAND_SET_CROSSFADE, args)
    }

    fun setControlFromLockScreen(enabled: Boolean) {
        settingsRepository.setControlFromLockScreen(enabled)
        val controller = mediaController ?: return
        val args = Bundle().apply { putBoolean(PlaybackService.ARG_ENABLED, enabled) }
        controller.sendCustomCommand(PlaybackService.COMMAND_SET_LOCK_SCREEN, args)
    }

    fun setMusicWithScreenOff(enabled: Boolean) {
        settingsRepository.setMusicWithScreenOff(enabled)
    }

    fun setQueuePlaybackMode(mode: QueuePlaybackMode) {
        settingsRepository.setQueuePlaybackMode(mode)
    }

    fun setQueueAddOrder(order: QueueAddOrder) {
        settingsRepository.setQueueAddOrder(order)
    }

    fun setDontAllowDuplicates(enabled: Boolean) {
        settingsRepository.setDontAllowDuplicates(enabled)
    }

    fun setAllowExternalDevices(enabled: Boolean) {
        settingsRepository.setAllowExternalDevices(enabled)
        val controller = mediaController ?: return
        val args = Bundle().apply { putBoolean(PlaybackService.ARG_ENABLED, enabled) }
        controller.sendCustomCommand(PlaybackService.COMMAND_SET_EXTERNAL_DEVICES, args)
    }

    fun showExternalToast(message: String) {
        showToast(message)
    }

    fun setThemeMode(mode: ThemeMode) {
        settingsRepository.setThemeMode(mode)
    }

    fun toggleTab(tab: LibraryTab) {
        settingsRepository.toggleTab(tab)
    }

    fun moveTab(fromIndex: Int, toIndex: Int) {
        settingsRepository.moveTab(fromIndex, toIndex)
    }

    fun setViewByAlbumArtist(enabled: Boolean) {
        settingsRepository.setViewByAlbumArtist(enabled)
        regroupCurrentTracksAsync()
    }

    fun setFoldersAsTree(enabled: Boolean) {
        settingsRepository.setFoldersAsTree(enabled)
    }

    fun setHiddenFolderPaths(paths: Set<String>) {
        settingsRepository.setHiddenFolderPaths(paths)
        regroupCurrentTracksAsync()
    }

    private fun regroupCurrentTracksAsync() {
        val rawTracks = _uiState.value.tracks
        if (rawTracks.isEmpty()) return
        val trackOrder = _uiState.value.trackSortOrder
        val albumOrder = _uiState.value.albumSortOrder
        val settings = settingsRepository.settings.value
        val plSnap = playlistsRepository.state.value
        viewModelScope.launch {
            val grouped = withContext(Dispatchers.Default) {
                computeGroupedLibrary(rawTracks, trackOrder, albumOrder, settings, plSnap)
            }
            _uiState.update { state ->
                state.copy(
                    sortedTracks = grouped.sortedTracks,
                    albums = grouped.albums,
                    artists = grouped.artists,
                    folders = grouped.folders,
                    allFolders = grouped.allFolders,
                    genres = grouped.genres,
                    composers = grouped.composers,
                    smartPlaylists = grouped.smartPlaylists,
                    userPlaylists = grouped.userPlaylists,
                )
            }
        }
    }

    private fun computeGroupedLibrary(
        rawTracks: List<Track>,
        trackOrder: TrackSortOrder,
        albumOrder: AlbumSortOrder,
        settings: UserSettings,
        plSnap: com.example.smusic.data.PlaylistsSnapshot,
    ): GroupedLibrary {
        val visible = if (settings.hiddenFolderPaths.isEmpty()) {
            rawTracks
        } else {
            rawTracks.filterNot { it.folderPath in settings.hiddenFolderPaths }
        }
        return GroupedLibrary(
            sortedTracks = LibraryGrouper.sortTracks(visible, trackOrder),
            albums = LibraryGrouper.groupAlbums(visible, albumOrder),
            artists = LibraryGrouper.groupArtists(visible, byAlbumArtist = settings.viewByAlbumArtist),
            folders = LibraryGrouper.groupFolders(visible),
            allFolders = LibraryGrouper.groupFolders(rawTracks),
            genres = LibraryGrouper.groupGenres(visible),
            composers = LibraryGrouper.groupComposers(visible),
            smartPlaylists = PlaylistsRepository.buildSmartPlaylists(visible, plSnap),
            userPlaylists = PlaylistsRepository.buildUserPlaylistItems(visible, plSnap),
        )
    }

    fun addRecentSearch(query: String) {
        settingsRepository.addRecentSearch(query)
    }

    fun removeRecentSearch(query: String) {
        settingsRepository.removeRecentSearch(query)
    }

    fun clearRecentSearches() {
        settingsRepository.clearRecentSearches()
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes <= 0) {
            _uiState.update { it.copy(sleepTimerEndMs = 0L) }
            showToast("Sleep timer off")
            return
        }
        val durationMs = minutes * 60_000L
        val endMs = System.currentTimeMillis() + durationMs
        _uiState.update { it.copy(sleepTimerEndMs = endMs) }
        showToast(
            when {
                minutes >= 60 && minutes % 60 == 0 -> {
                    val h = minutes / 60
                    "Sleep timer set for $h ${if (h == 1) "hour" else "hours"}"
                }
                else -> "Sleep timer set for $minutes minutes"
            },
        )
        sleepTimerJob = viewModelScope.launch {
            delay(durationMs)
            mediaController?.pause()
            _uiState.update { it.copy(sleepTimerEndMs = 0L) }
            showToast("Sleep timer ended")
        }
    }

    fun getCachedAlbumArt(track: Track?, sizePx: Int): CachedArtwork? =
        albumArtLoader.getCached(track, sizePx)

    suspend fun loadAlbumArt(track: Track, sizePx: Int): CachedArtwork? =
        albumArtLoader.loadAlbumArt(track, sizePx)

    fun onPermissionStatusChanged() {
        val granted = hasRequiredAudioPermission(getApplication())
        val wasGranted = _uiState.value.hasAudioPermission
        _uiState.update { it.copy(hasAudioPermission = granted) }
        if (granted && (!wasGranted || _uiState.value.tracks.isEmpty())) {
            loadCachedThenRefresh()
        }
    }

    /**
     * Loads the cached library immediately for instant startup, then silently syncs MediaStore in background.
     */
    private fun loadCachedThenRefresh() {
        viewModelScope.launch {
            val cached = libraryCacheStore.loadTracks()
            if (cached.isNotEmpty()) {
                val trackOrder = _uiState.value.trackSortOrder
                val sortedTracks = withContext(Dispatchers.Default) {
                    LibraryGrouper.sortTracks(cached, trackOrder)
                }
                val saved = playbackStateStore.load()
                val savedTrack = saved?.let { s -> cached.firstOrNull { it.id == s.trackId } }
                if (saved != null && savedTrack != null && _uiState.value.currentTrackId == null) {
                    _playbackPositionMs.value = saved.positionMs.coerceIn(0L, savedTrack.durationMs.coerceAtLeast(0L))
                }
                cachedTracksById = cached.associateBy { it.id }
                queueNeedsRebuild = true
                // Pre-warm top visible thumbnails asynchronously so frame 1 & first fling are instant
                albumArtLoader.prewarm(sortedTracks, sizePx = 128, limit = 16)
                // Emit cached Tracks + last-played pill immediately (no scanning spinner!)
                _uiState.update { state ->
                    val prefill = state.currentTrackId == null && savedTrack != null
                    state.copy(
                        hasInitializedLibrary = true,
                        isLoadingTracks = false,
                        tracks = cached,
                        sortedTracks = sortedTracks,
                        currentTrackId = if (prefill) savedTrack!!.id else state.currentTrackId,
                        currentTrack = if (prefill) savedTrack else state.currentTrack,
                        currentTrackTitle = if (prefill) savedTrack!!.title else state.currentTrackTitle,
                        currentTrackArtist = if (prefill) savedTrack!!.artist else state.currentTrackArtist,
                        durationMs = if (prefill) savedTrack!!.durationMs else state.durationMs,
                        isShuffleEnabled = if (prefill) saved!!.shuffleEnabled else state.isShuffleEnabled,
                        repeatMode = if (prefill) fromPlayerRepeatMode(saved!!.repeatMode) else state.repeatMode,
                    )
                }
                tryRestoreLastPlayback()

                // Compute Albums/Artists/Folders right after Tracks tab is ready
                val albumOrder = _uiState.value.albumSortOrder
                val settingsNow = settingsRepository.settings.value
                val (albums, artists, folders, allFolders, genres, composers, smartPls, userPls) = withContext(Dispatchers.Default) {
                    val plSnap = playlistsRepository.state.value
                    val visible = if (settingsNow.hiddenFolderPaths.isEmpty()) {
                        cached
                    } else {
                        cached.filterNot { it.folderPath in settingsNow.hiddenFolderPaths }
                    }
                    GroupedDetails(
                        albums = LibraryGrouper.groupAlbums(visible, albumOrder),
                        artists = LibraryGrouper.groupArtists(visible, byAlbumArtist = settingsNow.viewByAlbumArtist),
                        folders = LibraryGrouper.groupFolders(visible),
                        allFolders = LibraryGrouper.groupFolders(cached),
                        genres = LibraryGrouper.groupGenres(visible),
                        composers = LibraryGrouper.groupComposers(visible),
                        smartPlaylists = PlaylistsRepository.buildSmartPlaylists(visible, plSnap),
                        userPlaylists = PlaylistsRepository.buildUserPlaylistItems(visible, plSnap),
                    )
                }
                _uiState.update {
                    it.copy(
                        albums = albums,
                        artists = artists,
                        folders = folders,
                        allFolders = allFolders,
                        genres = genres,
                        composers = composers,
                        smartPlaylists = smartPls,
                        userPlaylists = userPls,
                    )
                }
                albumArtLoader.prewarm(albums.map { it.representativeTrack }, sizePx = 320, limit = 8)

                // Silently sync MediaStore in the background without blocking or flashing spinner
                syncMediaStoreInBackground(cached)
            } else {
                refreshTracks()
            }
        }
    }

    private suspend fun syncMediaStoreInBackground(previousTracks: List<Track>) {
        try {
            val scanned = scanner.loadTracks()
            if (scanned != previousTracks) {
                libraryCacheStore.saveTracks(scanned)
                val trackOrder = _uiState.value.trackSortOrder
                val albumOrder = _uiState.value.albumSortOrder
                val settingsNow = settingsRepository.settings.value
                val grouped = withContext(Dispatchers.Default) {
                    computeGroupedLibrary(scanned, trackOrder, albumOrder, settingsNow, playlistsRepository.state.value)
                }
                _uiState.update { state ->
                    state.copy(
                        tracks = scanned,
                        sortedTracks = grouped.sortedTracks,
                        albums = grouped.albums,
                        artists = grouped.artists,
                        folders = grouped.folders,
                        allFolders = grouped.allFolders,
                        smartPlaylists = grouped.smartPlaylists,
                        userPlaylists = grouped.userPlaylists,
                    )
                }
                tryRestoreLastPlayback()
                mediaController?.let(::syncPlaybackState)
            }
        } catch (sec: SecurityException) {
            _uiState.update {
                it.copy(
                    hasAudioPermission = false,
                    errorMessage = sec.localizedMessage ?: "Audio permission required",
                )
            }
        } catch (_: Exception) {
            // Keep showing cached library silently on transient background scan error.
        }
    }

    fun refreshTracks() {
        val app = getApplication<Application>()
        if (!hasRequiredAudioPermission(app)) {
            _uiState.update { it.copy(hasAudioPermission = false, tracks = emptyList(), isLoadingTracks = false) }
            return
        }

        viewModelScope.launch {
            val showSpinner = _uiState.value.tracks.isEmpty()
            if (showSpinner) {
                _uiState.update { it.copy(isLoadingTracks = true, errorMessage = null) }
            }
            try {
                val scanned = scanner.loadTracks()
                libraryCacheStore.saveTracks(scanned)
                val trackOrder = _uiState.value.trackSortOrder
                val albumOrder = _uiState.value.albumSortOrder
                val settingsNow = settingsRepository.settings.value
                val grouped = withContext(Dispatchers.Default) {
                    computeGroupedLibrary(scanned, trackOrder, albumOrder, settingsNow, playlistsRepository.state.value)
                }
                _uiState.update { state ->
                    state.copy(
                        hasInitializedLibrary = true,
                        isLoadingTracks = false,
                        tracks = scanned,
                        sortedTracks = grouped.sortedTracks,
                        albums = grouped.albums,
                        artists = grouped.artists,
                        folders = grouped.folders,
                        allFolders = grouped.allFolders,
                        smartPlaylists = grouped.smartPlaylists,
                        userPlaylists = grouped.userPlaylists,
                    )
                }
                tryRestoreLastPlayback()
                mediaController?.let(::syncPlaybackState)
            } catch (sec: SecurityException) {
                _uiState.update {
                    it.copy(
                        hasAudioPermission = false,
                        isLoadingTracks = false,
                        errorMessage = sec.localizedMessage ?: "Audio permission required",
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingTracks = false,
                        errorMessage = e.localizedMessage ?: "Failed to scan audio files",
                    )
                }
            }
        }
    }

    fun setTrackSortOrder(sortOrder: TrackSortOrder) {
        if (_uiState.value.trackSortOrder == sortOrder) return
        val baseTracks = _uiState.value.tracks
        viewModelScope.launch {
            val sorted = withContext(Dispatchers.Default) {
                LibraryGrouper.sortTracks(baseTracks, sortOrder)
            }
            _uiState.update { it.copy(trackSortOrder = sortOrder, sortedTracks = sorted) }
        }
    }

    fun setAlbumSortOrder(sortOrder: AlbumSortOrder) {
        if (_uiState.value.albumSortOrder == sortOrder) return
        val baseTracks = _uiState.value.tracks
        viewModelScope.launch {
            val albums = withContext(Dispatchers.Default) {
                LibraryGrouper.groupAlbums(baseTracks, sortOrder)
            }
            _uiState.update { it.copy(albumSortOrder = sortOrder, albums = albums) }
        }
    }

    fun playTrackList(
        trackList: List<Track>,
        startIndex: Int,
        shuffleEnabled: Boolean = false,
    ) {
        if (trackList.isEmpty()) return
        val safeIndex = if (shuffleEnabled && startIndex < 0) {
            Random.nextInt(trackList.size)
        } else {
            startIndex.coerceIn(0, trackList.lastIndex)
        }

        val controller = mediaController
        if (controller == null) {
            pendingPlayRequest = Triple(trackList, safeIndex, shuffleEnabled)
            return
        }

        _uiState.update { it.copy(errorMessage = null) }
        val settingsNow = settingsRepository.settings.value
        if (!shuffleEnabled && settingsNow.queuePlaybackMode == QueuePlaybackMode.PLAY_SELECTED && controller.mediaItemCount > 0) {
            val selected = trackList[safeIndex]
            val existingIdx = findQueueIndexByTrackId(controller, selected.id)
            if (settingsNow.dontAllowDuplicates && existingIdx >= 0) {
                controller.seekToDefaultPosition(existingIdx)
                controller.play()
                syncPlaybackState(controller, forceQueueRebuild = true)
                return
            }
            val insertIdx = when (settingsNow.queueAddOrder) {
                QueueAddOrder.TOP -> 0
                QueueAddOrder.BOTTOM -> controller.mediaItemCount
                QueueAddOrder.AFTER_CURRENT -> (controller.currentMediaItemIndex + 1).coerceIn(0, controller.mediaItemCount)
            }
            queueNeedsRebuild = true
            controller.addMediaItem(insertIdx, selected.toMediaItem())
            controller.seekToDefaultPosition(insertIdx)
            controller.play()
            syncPlaybackState(controller, forceQueueRebuild = true)
            return
        }
        controller.shuffleModeEnabled = shuffleEnabled
        playTrackWithController(controller, trackList, safeIndex)
    }

    fun shuffleAllTracks(trackList: List<Track>) {
        if (trackList.isEmpty()) return
        playTrackList(trackList = trackList, startIndex = -1, shuffleEnabled = true)
    }

    fun playAllTracks(trackList: List<Track>) {
        if (trackList.isEmpty()) return
        playTrackList(trackList = trackList, startIndex = 0, shuffleEnabled = false)
    }

    fun playTrackAt(index: Int) {
        playTrackList(_uiState.value.sortedTracks, index, shuffleEnabled = false)
    }

    /**
     * Selects [queueIndex] from artwork pager swipes while preserving play/pause state.
     */
    fun selectQueueItem(queueIndex: Int) {
        val controller = mediaController ?: return
        if (queueIndex !in 0 until controller.mediaItemCount) return
        if (controller.currentMediaItemIndex == queueIndex) return
        _uiState.update { it.copy(errorMessage = null) }
        if (controller.playbackState == Player.STATE_ENDED) {
            controller.playWhenReady = false
        }
        controller.seekToDefaultPosition(queueIndex)
        if (controller.playbackState == Player.STATE_IDLE) {
            controller.prepare()
        }
    }

    /**
     * Jumps to [queueIndex] from the Queue list and starts/resumes playback.
     */
    fun playQueueItem(queueIndex: Int) {
        val controller = mediaController ?: return
        if (queueIndex !in 0 until controller.mediaItemCount) return
        if (controller.currentMediaItemIndex == queueIndex && controller.playbackState != Player.STATE_IDLE) {
            if (!controller.isPlaying) {
                controller.play()
            }
            return
        }
        _uiState.update { it.copy(errorMessage = null) }
        controller.seekToDefaultPosition(queueIndex)
        controller.prepare()
        controller.play()
    }

    fun removeQueueItem(queueIndex: Int) {
        val controller = mediaController ?: return
        if (queueIndex !in 0 until controller.mediaItemCount) return
        queueNeedsRebuild = true
        controller.removeMediaItem(queueIndex)
        syncPlaybackState(controller, forceQueueRebuild = true)
    }

    fun removeQueueItems(queueIndices: Set<Int>) {
        val controller = mediaController ?: return
        if (queueIndices.isEmpty()) return
        queueNeedsRebuild = true
        queueIndices.filter { it in 0 until controller.mediaItemCount }
            .sortedDescending()
            .forEach { controller.removeMediaItem(it) }
        syncPlaybackState(controller, forceQueueRebuild = true)
        showToast("Removed from queue")
    }

    fun moveQueueItem(fromQueueIndex: Int, toQueueIndex: Int) {
        val controller = mediaController ?: return
        val count = controller.mediaItemCount
        if (fromQueueIndex !in 0 until count || toQueueIndex !in 0 until count || fromQueueIndex == toQueueIndex) return
        queueNeedsRebuild = true
        controller.moveMediaItem(fromQueueIndex, toQueueIndex)
        syncPlaybackState(controller, forceQueueRebuild = true)
    }

    fun playNext(track: Track) {
        val controller = mediaController
        if (controller == null) {
            pendingPlayRequest = Triple(listOf(track), 0, false)
            return
        }
        if (controller.mediaItemCount == 0) {
            playTrackList(listOf(track), 0, shuffleEnabled = false)
            return
        }
        val insertIndex = (controller.currentMediaItemIndex + 1).coerceIn(0, controller.mediaItemCount)
        queueNeedsRebuild = true
        controller.addMediaItem(insertIndex, track.toMediaItem())
        syncPlaybackState(controller, forceQueueRebuild = true)
        showToast("Will play next")
    }

    fun addToQueue(track: Track) {
        addTracksToQueue(listOf(track))
    }

    fun addTracksToQueue(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val controller = mediaController ?: return
        val settingsNow = settingsRepository.settings.value
        val toAdd = if (settingsNow.dontAllowDuplicates) {
            val existingIds = HashSet<Long>()
            for (i in 0 until controller.mediaItemCount) {
                controller.getMediaItemAt(i).mediaId.toLongOrNull()?.let(existingIds::add)
            }
            tracks.distinctBy { it.id }.filterNot { it.id in existingIds }
        } else {
            tracks
        }
        if (toAdd.isEmpty()) {
            showToast("Already in queue")
            return
        }
        queueNeedsRebuild = true
        if (controller.mediaItemCount == 0) {
            controller.setMediaItems(toAdd.map { it.toMediaItem() }, 0, 0L)
            controller.playWhenReady = false
            controller.prepare()
        } else {
            val insertIdx = when (settingsNow.queueAddOrder) {
                QueueAddOrder.TOP -> 0
                QueueAddOrder.BOTTOM -> controller.mediaItemCount
                QueueAddOrder.AFTER_CURRENT -> (controller.currentMediaItemIndex + 1).coerceIn(0, controller.mediaItemCount)
            }
            if (insertIdx >= controller.mediaItemCount) {
                controller.addMediaItems(toAdd.map { it.toMediaItem() })
            } else {
                controller.addMediaItems(insertIdx, toAdd.map { it.toMediaItem() })
            }
        }
        syncPlaybackState(controller, forceQueueRebuild = true)
        showToast(if (toAdd.size == 1) "Added to queue" else "Added ${toAdd.size} tracks to queue")
    }

    private fun findQueueIndexByTrackId(controller: MediaController, trackId: Long): Int {
        for (i in 0 until controller.mediaItemCount) {
            if (controller.getMediaItemAt(i).mediaId.toLongOrNull() == trackId) return i
        }
        return -1
    }

    fun createPlaylist(name: String, initialTrackIds: List<Long> = emptyList()): String? {
        val created = playlistsRepository.createPlaylist(name, initialTrackIds) ?: return null
        showToast(
            if (initialTrackIds.isEmpty()) "Playlist created" else "Added to ${created.name}",
        )
        return created.id
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        if (playlistsRepository.renamePlaylist(playlistId, newName)) {
            showToast("Playlist renamed")
        }
    }

    fun deletePlaylist(playlistId: String) {
        playlistsRepository.deletePlaylist(playlistId)
        showToast("Playlist deleted")
    }

    fun deletePlaylists(playlistIds: List<String>) {
        if (playlistIds.isEmpty()) return
        playlistsRepository.deletePlaylists(playlistIds)
        showToast(if (playlistIds.size == 1) "Playlist deleted" else "${playlistIds.size} playlists deleted")
    }

    fun removeMultipleFavorites(
        trackIds: Set<Long> = emptySet(),
        albumIds: Set<Long> = emptySet(),
        artistNames: Set<String> = emptySet(),
        folderPaths: Set<String> = emptySet(),
    ) {
        favoritesRepository.removeMultiple(trackIds, albumIds, artistNames, folderPaths)
        if (_uiState.value.currentTrackId in trackIds) {
            mediaController?.sendCustomCommand(PlaybackService.COMMAND_SYNC_FAVORITE_ICON, Bundle.EMPTY)
        }
        showToast("Removed from Favorites")
    }

    fun setQueueSortOrder(order: QueueSortOrder) {
        if (_uiState.value.queueSortOrder == order) return
        val sorted = sortQueueEntries(cachedQueue, order)
        val activeMediaIndex = mediaController?.takeIf { it.mediaItemCount > 0 }?.currentMediaItemIndex ?: -1
        val pos = if (activeMediaIndex >= 0) sorted.indexOfFirst { it.queueIndex == activeMediaIndex } else -1
        _uiState.update {
            it.copy(
                queueSortOrder = order,
                queue = sorted,
                currentQueuePosition = pos,
            )
        }
    }

    fun addTrackToPlaylist(playlistId: String, playlistName: String, trackId: Long) {
        val added = playlistsRepository.addTracksToPlaylist(playlistId, listOf(trackId))
        showToast(if (added > 0) "Added to $playlistName" else "Already in $playlistName")
    }

    fun addTracksToPlaylist(playlistId: String, playlistName: String, trackIds: List<Long>) {
        if (trackIds.isEmpty()) return
        val added = playlistsRepository.addTracksToPlaylist(playlistId, trackIds)
        showToast(
            when {
                added <= 0 -> "Already in $playlistName"
                added == 1 -> "Added to $playlistName"
                else -> "Added $added tracks to $playlistName"
            },
        )
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: Long) {
        playlistsRepository.removeTrackFromPlaylist(playlistId, trackId)
        showToast("Removed from playlist")
    }

    /**
     * Deletes [track] from MediaStore. On Android 11+ returns an [IntentSender] when system
     * user confirmation is required; otherwise deletes directly and refreshes the library.
     */
    fun requestDeleteTrack(track: Track): IntentSender? = requestDeleteTracks(listOf(track))

    /**
     * Deletes one or more [tracks] from MediaStore. On Android 11+ returns an [IntentSender]
     * for system confirmation; otherwise deletes directly and refreshes the library.
     */
    fun requestDeleteTracks(tracks: List<Track>): IntentSender? {
        if (tracks.isEmpty()) return null
        val resolver = getApplication<Application>().contentResolver
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pendingDeleteTrackIds = tracks.map { it.id }
                _uiState.update { it.copy(isProcessingDelete = true) }
                MediaStore.createDeleteRequest(resolver, tracks.map { it.contentUri }).intentSender
            } else {
                _uiState.update { it.copy(isProcessingDelete = true) }
                val deletedIds = mutableListOf<Long>()
                for (t in tracks) {
                    if (resolver.delete(t.contentUri, null, null) > 0) {
                        deletedIds += t.id
                    }
                }
                if (deletedIds.isNotEmpty()) {
                    onTracksDeletedConfirmed(deletedIds)
                } else {
                    _uiState.update { it.copy(isProcessingDelete = false) }
                    showToast("Could not delete tracks")
                }
                null
            }
        } catch (e: Exception) {
            pendingDeleteTrackIds = emptyList()
            _uiState.update { it.copy(isProcessingDelete = false, errorMessage = e.localizedMessage ?: "Delete failed") }
            null
        }
    }

    fun onDeleteTrackResult(granted: Boolean) {
        val ids = pendingDeleteTrackIds
        pendingDeleteTrackIds = emptyList()
        if (granted && ids.isNotEmpty()) {
            onTracksDeletedConfirmed(ids)
        } else {
            _uiState.update { it.copy(isProcessingDelete = false) }
        }
    }

    private fun onTracksDeletedConfirmed(trackIds: List<Long>) {
        val idSet = trackIds.toSet()
        trackIds.forEach { playlistsRepository.removeDeletedTrackEverywhere(it) }
        favoritesRepository.removeMultiple(trackIds = idSet)
        mediaController?.let { controller ->
            for (i in controller.mediaItemCount - 1 downTo 0) {
                val id = controller.getMediaItemAt(i).mediaId.toLongOrNull()
                if (id != null && id in idSet) {
                    controller.removeMediaItem(i)
                }
            }
            syncPlaybackState(controller)
        }
        val remaining = _uiState.value.tracks.filterNot { it.id in idSet }
        viewModelScope.launch {
            libraryCacheStore.saveTracks(remaining)
            val trackOrder = _uiState.value.trackSortOrder
            val albumOrder = _uiState.value.albumSortOrder
            val settingsNow = settingsRepository.settings.value
            val grouped = withContext(Dispatchers.Default) {
                computeGroupedLibrary(remaining, trackOrder, albumOrder, settingsNow, playlistsRepository.state.value)
            }
            // Brief Samsung One UI "Processing..." settle before row collapse + edit-mode exit
            delay(160L)
            _uiState.update {
                it.copy(
                    tracks = remaining,
                    sortedTracks = grouped.sortedTracks,
                    albums = grouped.albums,
                    artists = grouped.artists,
                    folders = grouped.folders,
                    allFolders = grouped.allFolders,
                    genres = grouped.genres,
                    composers = grouped.composers,
                    smartPlaylists = grouped.smartPlaylists,
                    userPlaylists = grouped.userPlaylists,
                    isProcessingDelete = false,
                    deleteCompletedToken = it.deleteCompletedToken + 1,
                )
            }
            showToast(if (trackIds.size == 1) "Deleted" else "${trackIds.size} deleted")
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) {
            if (_uiState.value.sortedTracks.isNotEmpty()) {
                playTrackAt(0)
            }
            return
        }
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_IDLE) {
                controller.prepare()
            }
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val clamped = positionMs.coerceIn(0L, _uiState.value.durationMs.coerceAtLeast(0L))
        _playbackPositionMs.value = clamped
        controller.seekTo(clamped)
        persistPlaybackState(controller, force = true)
    }

    /**
     * Persists the latest playback track, queue, position, shuffle, and repeat state immediately.
     */
    fun savePlaybackSnapshot() {
        mediaController?.let { persistPlaybackState(it, force = true) }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        controller.seekToPrevious()
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
        syncPlaybackState(controller)
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val next = nextRepeatMode(fromPlayerRepeatMode(controller.repeatMode))
        controller.repeatMode = toPlayerRepeatMode(next)
        syncPlaybackState(controller)
    }

    fun toggleCurrentFavorite() {
        val trackId = _uiState.value.currentTrackId ?: return
        favoritesRepository.toggleTrack(trackId)
        mediaController?.sendCustomCommand(PlaybackService.COMMAND_SYNC_FAVORITE_ICON, Bundle.EMPTY)
    }

    fun toggleTrackFavorite(trackId: Long) {
        favoritesRepository.toggleTrack(trackId)
        if (trackId == _uiState.value.currentTrackId) {
            mediaController?.sendCustomCommand(PlaybackService.COMMAND_SYNC_FAVORITE_ICON, Bundle.EMPTY)
        }
    }

    fun toggleAlbumFavorite(albumId: Long) {
        favoritesRepository.toggleAlbum(albumId)
    }

    fun toggleArtistFavorite(artistName: String) {
        favoritesRepository.toggleArtist(artistName)
    }

    fun toggleFolderFavorite(folderPath: String) {
        favoritesRepository.toggleFolder(folderPath)
    }

    /**
     * Triggers the Android system media volume panel without altering the current volume level.
     */
    fun showSystemVolumePanel() {
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_SAME,
            AudioManager.FLAG_SHOW_UI,
        )
        syncVolumeState()
    }

    fun openTrackDetails(track: Track) {
        viewModelScope.launch {
            val details = trackDetailsLoader.loadDetails(track)
            _uiState.update { it.copy(selectedTrackDetails = details) }
        }
    }

    fun dismissTrackDetails() {
        _uiState.update { it.copy(selectedTrackDetails = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun observeFavorites() {
        viewModelScope.launch {
            favoritesRepository.favorites.collect { snapshot ->
                _uiState.update { it.copy(favorites = snapshot) }
            }
        }
    }

    private fun observePlaylists() {
        viewModelScope.launch {
            playlistsRepository.state.collect { snapshot ->
                val tracks = _uiState.value.tracks
                if (tracks.isEmpty() && snapshot.userPlaylists.isEmpty()) return@collect
                val (smartPls, userPls) = withContext(Dispatchers.Default) {
                    PlaylistsRepository.buildSmartPlaylists(tracks, snapshot) to
                        PlaylistsRepository.buildUserPlaylistItems(tracks, snapshot)
                }
                _uiState.update { it.copy(smartPlaylists = smartPls, userPlaylists = userPls) }
            }
        }
    }

    private fun registerVolumeReceiver() {
        val app = getApplication<Application>()
        val filter = IntentFilter(VOLUME_CHANGED_ACTION)
        ContextCompat.registerReceiver(
            app,
            volumeChangeReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        volumeReceiverRegistered = true
    }

    private fun syncVolumeState() {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
        val percent = ((currentVol * 100f) / maxVol).toInt().coerceIn(0, 100)
        _uiState.update {
            it.copy(
                currentVolume = currentVol,
                maxVolume = maxVol,
                volumePercent = percent,
            )
        }
    }

    private fun connectController() {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future

        future.addListener(
            {
                val controller = try {
                    future.get()
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(errorMessage = e.localizedMessage ?: "Could not connect playback service")
                    }
                    return@addListener
                }

                mediaController = controller
                controller.addListener(playerListener)
                val currentSettings = settingsRepository.settings.value
                controller.setPlaybackSpeed(currentSettings.playbackSpeed)
                sendSkipSilenceCommand(controller, currentSettings.skipSilenceEnabled)
                tryRestoreLastPlayback()
                syncPlaybackState(controller)
                if (controller.isPlaying) {
                    startProgressPolling()
                }

                pendingPlayRequest?.let { (list, index, shuffle) ->
                    pendingPlayRequest = null
                    playTrackList(list, index, shuffle)
                }
            },
            ContextCompat.getMainExecutor(app),
        )
    }

    private fun playTrackWithController(
        controller: MediaController,
        tracks: List<Track>,
        index: Int,
    ) {
        if (hasMatchingQueue(controller, tracks)) {
            if (controller.currentMediaItemIndex == index && controller.playbackState != Player.STATE_IDLE) {
                if (!controller.isPlaying) {
                    controller.play()
                }
            } else {
                controller.seekToDefaultPosition(index)
                controller.prepare()
                controller.play()
            }
        } else {
            controller.setMediaItems(tracks.map { it.toMediaItem() }, index, 0L)
            controller.prepare()
            controller.play()
        }
    }

    private fun hasMatchingQueue(controller: MediaController, tracks: List<Track>): Boolean {
        if (controller.mediaItemCount != tracks.size) return false
        for (i in tracks.indices) {
            if (controller.getMediaItemAt(i).mediaId != tracks[i].id.toString()) {
                return false
            }
        }
        return true
    }

    private fun syncPlaybackState(player: Player, forceQueueRebuild: Boolean = false) {
        val loadedTracks = _uiState.value.tracks
        val tracksById = if (cachedTracksById.size == loadedTracks.size) {
            cachedTracksById
        } else {
            loadedTracks.associateBy { it.id }.also { cachedTracksById = it }
        }

        val mediaItem = player.currentMediaItem
        val trackId = mediaItem?.mediaId?.toLongOrNull()
        val matchedTrack = trackId?.let { tracksById[it] }

        val title = matchedTrack?.title ?: mediaItem?.mediaMetadata?.title?.toString()
        val artist = matchedTrack?.artist ?: mediaItem?.mediaMetadata?.artist?.toString()
        val playerDuration = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
        val durationMs = playerDuration ?: matchedTrack?.durationMs ?: 0L
        val positionMs = player.currentPosition.coerceAtLeast(0L).coerceAtMost(
            if (durationMs > 0L) durationMs else Long.MAX_VALUE,
        )
        _playbackPositionMs.value = positionMs

        val itemCount = player.mediaItemCount
        val shouldRebuildQueue = forceQueueRebuild || queueNeedsRebuild || itemCount != cachedQueue.size
        if (shouldRebuildQueue) {
            val orderedIndices = computePlaybackOrderIndices(
                timeline = player.currentTimeline,
                itemCount = itemCount,
                shuffleEnabled = player.shuffleModeEnabled,
            )
            val newQueue = ArrayList<QueueEntry>(orderedIndices.size)
            val newPosMap = HashMap<Int, Int>(orderedIndices.size)
            val rawIds = LongArray(itemCount)
            for (pos in orderedIndices.indices) {
                val qIdx = orderedIndices[pos]
                val item = player.getMediaItemAt(qIdx)
                val qId = item.mediaId.toLongOrNull()
                if (qId != null) rawIds[qIdx] = qId
                val qTrack = qId?.let { tracksById[it] }
                newQueue += QueueEntry(
                    queueIndex = qIdx,
                    trackId = qId,
                    title = qTrack?.title ?: item.mediaMetadata.title?.toString().orEmpty(),
                    artist = qTrack?.artist ?: item.mediaMetadata.artist?.toString().orEmpty(),
                    albumArtUri = qTrack?.albumArtUri ?: item.mediaMetadata.artworkUri,
                    track = qTrack,
                )
                newPosMap[qIdx] = pos
            }
            cachedOrderedIndices = orderedIndices
            cachedQueue = newQueue
            cachedQueueIndexToPos = newPosMap
            cachedQueueTrackIds = rawIds.filter { it > 0L }
            queueNeedsRebuild = false
            queueVersion++
        }

        val activeIndexInMedia = if (itemCount > 0) player.currentMediaItemIndex else -1
        val activeOrder = _uiState.value.queueSortOrder
        val displayedQueue = sortQueueEntries(cachedQueue, activeOrder)
        val currentQueuePosition = if (activeIndexInMedia >= 0) {
            if (activeOrder == QueueSortOrder.CUSTOM) {
                cachedQueueIndexToPos[activeIndexInMedia] ?: -1
            } else {
                displayedQueue.indexOfFirst { it.queueIndex == activeIndexInMedia }
            }
        } else {
            -1
        }

        val effectivePlaying = isEffectivelyPlaying(
            playWhenReady = player.playWhenReady,
            playbackState = player.playbackState,
            suppressionReason = player.playbackSuppressionReason,
        )

        if (effectivePlaying && trackId != null && trackId != lastRecordedPlayedTrackId) {
            lastRecordedPlayedTrackId = trackId
            playlistsRepository.recordTrackPlayed(trackId)
        } else if (!effectivePlaying && player.playbackState == Player.STATE_ENDED) {
            lastRecordedPlayedTrackId = null
        }

        _uiState.update { state ->
            state.copy(
                currentTrackId = trackId,
                currentTrack = matchedTrack,
                currentTrackTitle = title,
                currentTrackArtist = artist,
                isPlaying = effectivePlaying,
                canSkipNext = player.hasNextMediaItem(),
                isShuffleEnabled = player.shuffleModeEnabled,
                repeatMode = fromPlayerRepeatMode(player.repeatMode),
                durationMs = durationMs,
                queue = displayedQueue,
                currentQueuePosition = currentQueuePosition,
            )
        }
        persistPlaybackState(player, force = shouldRebuildQueue)
    }

    private fun tryRestoreLastPlayback() {
        if (hasAttemptedRestore) return
        val controller = mediaController ?: return
        val availableTracks = _uiState.value.tracks
        if (availableTracks.isEmpty()) return

        hasAttemptedRestore = true
        if (controller.mediaItemCount > 0) {
            // Live service already holds an active queue; never overwrite it.
            return
        }

        val saved = playbackStateStore.load() ?: return
        val tracksById = availableTracks.associateBy { it.id }
        val savedTrack = tracksById[saved.trackId] ?: return

        val restoredQueue = saved.queueTrackIds.mapNotNull { tracksById[it] }
            .takeIf { list -> list.any { it.id == saved.trackId } }
            ?: _uiState.value.sortedTracks

        val startIndex = restoredQueue.indexOfFirst { it.id == saved.trackId }
        if (startIndex < 0) return

        val clampedPosition = saved.positionMs.coerceIn(0L, savedTrack.durationMs.coerceAtLeast(0L))
        controller.shuffleModeEnabled = saved.shuffleEnabled
        controller.repeatMode = saved.repeatMode
        controller.setMediaItems(restoredQueue.map { it.toMediaItem() }, startIndex, clampedPosition)
        controller.playWhenReady = false
        controller.prepare()
        _playbackPositionMs.value = clampedPosition
        lastPersistedPositionMs = clampedPosition
    }

    private fun persistPlaybackState(player: Player, force: Boolean) {
        if (player.mediaItemCount <= 0) return
        val trackId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        val queueChanged = queueVersion != lastPersistedQueueVersion
        if (!force && !queueChanged && kotlin.math.abs(positionMs - lastPersistedPositionMs) < POSITION_SAVE_THRESHOLD_MS) {
            return
        }
        val shuffleEnabled = player.shuffleModeEnabled
        val repeatMode = player.repeatMode
        lastPersistedPositionMs = positionMs

        if (queueChanged && cachedQueueTrackIds.isNotEmpty()) {
            val idsSnapshot = cachedQueueTrackIds
            lastPersistedQueueVersion = queueVersion
            viewModelScope.launch(Dispatchers.IO) {
                playbackStateStore.save(
                    SavedPlaybackState(
                        trackId = trackId,
                        positionMs = positionMs,
                        queueTrackIds = idsSnapshot,
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                    ),
                )
            }
        } else {
            playbackStateStore.savePositionOnly(
                trackId = trackId,
                positionMs = positionMs,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
            )
        }
    }

    private fun startProgressPolling() {
        if (progressPollingJob?.isActive == true) return
        progressPollingJob = viewModelScope.launch {
            while (isActive) {
                val controller = mediaController ?: break
                val duration = controller.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                    ?: _uiState.value.durationMs
                val pos = controller.currentPosition.coerceAtLeast(0L).let {
                    if (duration > 0L) it.coerceAtMost(duration) else it
                }
                _playbackPositionMs.value = pos
                if (duration > 0L && duration != _uiState.value.durationMs) {
                    _uiState.update { it.copy(durationMs = duration) }
                }
                persistPlaybackState(controller, force = false)
                delay(PROGRESS_POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopProgressPolling() {
        progressPollingJob?.cancel()
        progressPollingJob = null
    }

    override fun onCleared() {
        savePlaybackSnapshot()
        stopProgressPolling()
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (volumeReceiverRegistered) {
            runCatching { getApplication<Application>().unregisterReceiver(volumeChangeReceiver) }
            volumeReceiverRegistered = false
        }
        mediaController?.removeListener(playerListener)
        mediaController = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onCleared()
    }

    companion object {
        private const val PROGRESS_POLL_INTERVAL_MS = 200L
        private const val POSITION_SAVE_THRESHOLD_MS = 1500L
        private const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"

        private fun createInitialState(
            context: Context,
            audioManager: AudioManager,
            favorites: FavoritesSnapshot,
            settings: UserSettings,
        ): PlayerUiState {
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
            val percent = ((currentVol * 100f) / maxVol).toInt().coerceIn(0, 100)
            return PlayerUiState(
                hasAudioPermission = hasRequiredAudioPermission(context),
                favorites = favorites,
                settings = settings,
                currentVolume = currentVol,
                maxVolume = maxVol,
                volumePercent = percent,
            )
        }

        internal fun computePlaybackOrderIndices(
            timeline: Timeline,
            itemCount: Int,
            shuffleEnabled: Boolean,
        ): List<Int> {
            if (itemCount <= 0) return emptyList()
            if (!shuffleEnabled || timeline.isEmpty) {
                return (0 until itemCount).toList()
            }
            val result = ArrayList<Int>(itemCount)
            val visited = BooleanArray(itemCount)
            var current = timeline.getFirstWindowIndex(true)
            while (current != C.INDEX_UNSET && current in 0 until itemCount && !visited[current]) {
                visited[current] = true
                result += current
                current = timeline.getNextWindowIndex(current, Player.REPEAT_MODE_OFF, true)
            }
            // Fallback append any remaining indices if timeline reported incomplete chain
            if (result.size < itemCount) {
                for (i in 0 until itemCount) {
                    if (!visited[i]) result += i
                }
            }
            return result
        }

        internal fun isEffectivelyPlaying(
            playWhenReady: Boolean,
            playbackState: Int,
            suppressionReason: Int = Player.PLAYBACK_SUPPRESSION_REASON_NONE,
        ): Boolean =
            playWhenReady &&
                playbackState != Player.STATE_IDLE &&
                playbackState != Player.STATE_ENDED &&
                suppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE

        internal fun nextRepeatMode(current: RepeatMode): RepeatMode =
            when (current) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }

        internal fun fromPlayerRepeatMode(playerRepeatMode: Int): RepeatMode =
            when (playerRepeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                else -> RepeatMode.OFF
            }

        internal fun toPlayerRepeatMode(repeatMode: RepeatMode): Int =
            when (repeatMode) {
                RepeatMode.OFF -> Player.REPEAT_MODE_OFF
                RepeatMode.ALL -> Player.REPEAT_MODE_ALL
                RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            }

        fun requiredRuntimePermissions(): Array<String> =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                arrayOf(
                    Manifest.permission.READ_MEDIA_AUDIO,
                    Manifest.permission.POST_NOTIFICATIONS,
                )
            } else {
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            }

        fun audioPermissionName(): String =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }

        fun hasRequiredAudioPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(
                context,
                audioPermissionName(),
            ) == PackageManager.PERMISSION_GRANTED
    }
}

internal data class GroupedDetails(
    val albums: List<AlbumItem>,
    val artists: List<ArtistItem>,
    val folders: List<FolderItem>,
    val allFolders: List<FolderItem>,
    val genres: List<GenreItem>,
    val composers: List<ComposerItem>,
    val smartPlaylists: List<PlaylistItem>,
    val userPlaylists: List<PlaylistItem>,
)

internal data class GroupedLibrary(
    val sortedTracks: List<Track>,
    val albums: List<AlbumItem>,
    val artists: List<ArtistItem>,
    val folders: List<FolderItem>,
    val allFolders: List<FolderItem>,
    val genres: List<GenreItem>,
    val composers: List<ComposerItem>,
    val smartPlaylists: List<PlaylistItem>,
    val userPlaylists: List<PlaylistItem>,
)

internal fun sortQueueEntries(entries: List<QueueEntry>, order: QueueSortOrder): List<QueueEntry> =
    when (order) {
        QueueSortOrder.CUSTOM -> entries
        QueueSortOrder.DATE_ADDED -> entries.sortedByDescending { it.track?.dateAdded ?: 0L }
        QueueSortOrder.NAME -> entries.sortedBy { it.title.lowercase() }
        QueueSortOrder.ARTIST -> entries.sortedWith(
            compareBy<QueueEntry> { it.artist.lowercase() }.thenBy { it.title.lowercase() },
        )
    }

internal fun Track.toMediaItem(): MediaItem {
    val metadataBuilder = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
    if (albumId > 0L) {
        metadataBuilder.setArtworkUri(albumArtUri)
    }
    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(contentUri)
        .setMediaMetadata(metadataBuilder.build())
        .build()
}
