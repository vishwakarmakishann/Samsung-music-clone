package com.example.smusic

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Bundle
import android.os.StrictMode
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.smusic.data.ThemeMode
import com.example.smusic.data.model.LibraryTab
import com.example.smusic.playback.PlaybackService
import com.example.smusic.ui.PlayerViewModel
import com.example.smusic.ui.SimplePlayerScreen
import com.example.smusic.ui.theme.SmusicTheme
import com.example.smusic.util.EXTRA_INITIAL_TAB

class MainActivity : ComponentActivity() {
    private var requestedInitialTab by mutableStateOf<LibraryTab?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedInitialTab = parseInitialTab(intent)
    }

    private fun parseInitialTab(intent: Intent?): LibraryTab? {
        val raw = intent?.getStringExtra(EXTRA_INITIAL_TAB) ?: return null
        return LibraryTab.entries.firstOrNull { it.name == raw }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        requestedInitialTab = parseInitialTab(intent)
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build(),
            )
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val playerViewModel: PlayerViewModel = viewModel()
            val uiState by playerViewModel.uiState.collectAsState()
            val useDarkTheme = when (uiState.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(useDarkTheme) {
                val barStyle = if (useDarkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }
            SmusicTheme(darkTheme = useDarkTheme) {

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions(),
                ) {
                    playerViewModel.onPermissionStatusChanged()
                }

                val deleteLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartIntentSenderForResult(),
                ) { result ->
                    playerViewModel.onDeleteTrackResult(result.resultCode == Activity.RESULT_OK)
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> playerViewModel.onPermissionStatusChanged()
                            Lifecycle.Event.ON_STOP -> playerViewModel.savePlaybackSnapshot()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                SimplePlayerScreen(
                    uiState = uiState,
                    playbackPositionMs = playerViewModel.playbackPositionMs,
                    albumArtLoader = playerViewModel.albumArtLoader,
                    onRequestPermission = {
                        permissionLauncher.launch(PlayerViewModel.requiredRuntimePermissions())
                    },
                    onOpenSettings = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", packageName, null),
                        )
                        startActivity(intent)
                    },
                    onRefreshTracks = playerViewModel::refreshTracks,
                    onTrackSortChange = playerViewModel::setTrackSortOrder,
                    onAlbumSortChange = playerViewModel::setAlbumSortOrder,
                    onPlayTrackFromList = { list, idx ->
                        playerViewModel.playTrackList(list, idx, shuffleEnabled = false)
                    },
                    onShufflePlayList = playerViewModel::shuffleAllTracks,
                    onPlayAllList = playerViewModel::playAllTracks,
                    onTogglePlayPause = playerViewModel::togglePlayPause,
                    onSeekTo = playerViewModel::seekTo,
                    onSkipPrevious = playerViewModel::skipPrevious,
                    onSkipNext = playerViewModel::skipNext,
                    onToggleShuffle = playerViewModel::toggleShuffle,
                    onCycleRepeat = playerViewModel::cycleRepeatMode,
                    onToggleCurrentFavorite = playerViewModel::toggleCurrentFavorite,
                    onToggleTrackFavorite = playerViewModel::toggleTrackFavorite,
                    onToggleAlbumFavorite = playerViewModel::toggleAlbumFavorite,
                    onToggleArtistFavorite = playerViewModel::toggleArtistFavorite,
                    onToggleFolderFavorite = playerViewModel::toggleFolderFavorite,
                    onSelectQueueIndexFromPager = playerViewModel::selectQueueItem,
                    onPlayQueueItem = playerViewModel::playQueueItem,
                    onRemoveQueueItem = playerViewModel::removeQueueItem,
                    onRemoveQueueItems = playerViewModel::removeQueueItems,
                    onMoveQueueItem = playerViewModel::moveQueueItem,
                    onSelectQueueSort = playerViewModel::setQueueSortOrder,
                    onPlayNext = playerViewModel::playNext,
                    onAddToQueue = playerViewModel::addToQueue,
                    onAddTracksToQueue = playerViewModel::addTracksToQueue,
                    onCreatePlaylist = playerViewModel::createPlaylist,
                    onRenamePlaylist = playerViewModel::renamePlaylist,
                    onDeletePlaylist = playerViewModel::deletePlaylist,
                    onDeletePlaylists = playerViewModel::deletePlaylists,
                    onRemoveMultipleFavorites = playerViewModel::removeMultipleFavorites,
                    onAddTrackToPlaylist = playerViewModel::addTrackToPlaylist,
                    onAddTracksToPlaylist = playerViewModel::addTracksToPlaylist,
                    onRemoveTrackFromPlaylist = playerViewModel::removeTrackFromPlaylist,
                    onDeleteTrack = { track ->
                        val sender = playerViewModel.requestDeleteTrack(track)
                        if (sender != null) {
                            deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                        }
                    },
                    onDeleteTracks = { tracks ->
                        val sender = playerViewModel.requestDeleteTracks(tracks)
                        if (sender != null) {
                            deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                        }
                    },
                    onPlaybackSpeedChange = playerViewModel::setPlaybackSpeed,
                    onCrossfadeSecondsChange = playerViewModel::setCrossfadeSeconds,
                    onSkipSilenceChange = playerViewModel::setSkipSilence,
                    onGaplessChange = playerViewModel::setGaplessPlayback,
                    onControlFromLockScreenChange = playerViewModel::setControlFromLockScreen,
                    onMusicWithScreenOffChange = playerViewModel::setMusicWithScreenOff,
                    onQueuePlaybackModeChange = playerViewModel::setQueuePlaybackMode,
                    onQueueAddOrderChange = playerViewModel::setQueueAddOrder,
                    onDontAllowDuplicatesChange = playerViewModel::setDontAllowDuplicates,
                    onAllowExternalDevicesChange = playerViewModel::setAllowExternalDevices,
                    onShowToast = playerViewModel::showExternalToast,
                    onSetSleepTimerMinutes = playerViewModel::setSleepTimerMinutes,
                    onThemeModeChange = playerViewModel::setThemeMode,
                    onToggleTab = playerViewModel::toggleTab,
                    onMoveTab = playerViewModel::moveTab,
                    onSetViewByAlbumArtist = playerViewModel::setViewByAlbumArtist,
                    onSetFoldersAsTree = playerViewModel::setFoldersAsTree,
                    onSetHiddenFolderPaths = playerViewModel::setHiddenFolderPaths,
                    requestedInitialTab = requestedInitialTab,
                    onConsumeRequestedInitialTab = { requestedInitialTab = null },
                    onAddRecentSearch = playerViewModel::addRecentSearch,
                    onRemoveRecentSearch = playerViewModel::removeRecentSearch,
                    onClearRecentSearches = playerViewModel::clearRecentSearches,
                    onSmartViewClick = {
                        val castIntent = Intent(Settings.ACTION_CAST_SETTINGS)
                        try {
                            startActivity(castIntent)
                        } catch (_: ActivityNotFoundException) {
                            try {
                                startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(
                                    this@MainActivity,
                                    "Smart View / Cast settings not available on this device",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    },
                    onVolumeButtonClick = playerViewModel::showSystemVolumePanel,
                    onOpenSoundEffects = {
                        val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, PlaybackService.currentAudioSessionId)
                            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
                            putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                        }
                        try {
                            startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(
                                this@MainActivity,
                                "Sound quality and effects panel is not available on this device",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                    onShowDetails = playerViewModel::openTrackDetails,
                    onDismissDetails = playerViewModel::dismissTrackDetails,
                    onClearToast = playerViewModel::clearToast,
                    onDismissError = playerViewModel::clearError,
                )
            }
        }
    }
}
