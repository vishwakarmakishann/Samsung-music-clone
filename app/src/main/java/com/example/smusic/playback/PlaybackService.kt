package com.example.smusic.playback

import android.content.Intent
import android.media.audiofx.AudioEffect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.smusic.R
import com.example.smusic.data.FavoritesRepository
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Foreground-capable background playback service backed by Media3 ExoPlayer and MediaSession.
 * - Broadcasts real AudioEffect control session intents so Samsung SoundAlive / Dolby Atmos
 *   binds directly to ExoPlayer's live audioSessionId.
 * - Exposes a live Favorite heart button in the Media3 notification.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private var favoritesRepository: FavoritesRepository? = null
    private var openedAudioSessionId: Int = 0
    private var crossfadeSeconds: Int = 0
    private var allowExternalDevices: Boolean = true
    private var controlFromLockScreen: Boolean = true
    private val mainHandler = Handler(Looper.getMainLooper())
    private val crossfadeTick = object : Runnable {
        override fun run() {
            val player = exoPlayer ?: return
            val fadeMs = crossfadeSeconds * 1000L
            if (fadeMs > 0L && player.isPlaying) {
                val pos = player.currentPosition
                val dur = player.duration
                val vol = when {
                    pos < fadeMs -> (pos.toFloat() / fadeMs).coerceIn(0.08f, 1f)
                    dur > fadeMs && dur - pos < fadeMs -> ((dur - pos).toFloat() / fadeMs).coerceIn(0.08f, 1f)
                    else -> 1f
                }
                player.volume = vol
                mainHandler.postDelayed(this, 80L)
            } else {
                player.volume = 1f
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val favRepo = FavoritesRepository(this)
        favoritesRepository = favRepo

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val prefs = getSharedPreferences("smusic_settings", MODE_PRIVATE)
        val initialSkipSilence = prefs.getBoolean("skip_silence", false)
        val initialSpeed = prefs.getFloat("playback_speed", 1.0f).coerceIn(0.5f, 2.0f)
        crossfadeSeconds = prefs.getInt("crossfade_seconds", 0).coerceIn(0, 5)
        allowExternalDevices = prefs.getBoolean("allow_external_devices", true)
        controlFromLockScreen = prefs.getBoolean("control_from_lock_screen", true)

        // Use NextRenderersFactory (FFmpeg extension fallback) so codecs Android 11 lacks
        // natively — such as Apple Lossless (ALAC) inside .m4a — play smoothly via software decoding
        // while keeping hardware decoders for MP3/AAC/etc.
        val renderersFactory = NextRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setSkipSilenceEnabled(initialSkipSilence)
            .build()
        player.setPlaybackSpeed(initialSpeed)
        exoPlayer = player

        openAudioEffectSession(player.audioSessionId)

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                openAudioEffectSession(audioSessionId)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                updateNotificationCustomLayout()
                restartCrossfadeLoopIfNeeded()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                restartCrossfadeLoopIfNeeded()
            }
        })

        val callback = object : MediaSession.Callback {
            override fun onMediaButtonEvent(
                session: MediaSession,
                controllerInfo: MediaSession.ControllerInfo,
                intent: Intent,
            ): Boolean {
                val keyEvent = intent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT)
                if (!allowExternalDevices && keyEvent != null &&
                    (keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY || keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) &&
                    exoPlayer?.isPlaying == false
                ) {
                    // Block external Bluetooth/headset devices from starting playback when disabled
                    return true
                }
                return super.onMediaButtonEvent(session, controllerInfo, intent)
            }

            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): MediaSession.ConnectionResult {
                val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(COMMAND_SET_SKIP_SILENCE)
                    .add(COMMAND_SET_CROSSFADE)
                    .add(COMMAND_SET_EXTERNAL_DEVICES)
                    .add(COMMAND_SET_LOCK_SCREEN)
                    .add(COMMAND_TOGGLE_FAVORITE)
                    .add(COMMAND_SYNC_FAVORITE_ICON)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(commands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle,
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    ACTION_SET_SKIP_SILENCE -> {
                        val enabled = args.getBoolean(ARG_ENABLED, false)
                        exoPlayer?.skipSilenceEnabled = enabled
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }

                    ACTION_SET_CROSSFADE -> {
                        crossfadeSeconds = args.getInt(ARG_SECONDS, 0).coerceIn(0, 5)
                        restartCrossfadeLoopIfNeeded()
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }

                    ACTION_SET_EXTERNAL_DEVICES -> {
                        allowExternalDevices = args.getBoolean(ARG_ENABLED, true)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }

                    ACTION_SET_LOCK_SCREEN -> {
                        controlFromLockScreen = args.getBoolean(ARG_ENABLED, true)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }

                    ACTION_TOGGLE_FAVORITE -> {
                        val trackId = exoPlayer?.currentMediaItem?.mediaId?.toLongOrNull()
                        if (trackId != null) {
                            favoritesRepository?.toggleTrack(trackId)
                            updateNotificationCustomLayout()
                        }
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }

                    ACTION_SYNC_FAVORITE_ICON -> {
                        updateNotificationCustomLayout()
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        mediaSession = MediaSession.Builder(this, player)
            .setCallback(callback)
            .build()
        updateNotificationCustomLayout()
    }

    private fun updateNotificationCustomLayout() {
        val session = mediaSession ?: return
        val currentId = exoPlayer?.currentMediaItem?.mediaId?.toLongOrNull()
        val isFav = currentId != null && (favoritesRepository?.favorites?.value?.trackIds?.contains(currentId) == true)
        val iconRes = if (isFav) R.drawable.ic_notif_heart_filled else R.drawable.ic_notif_heart_outline
        val label = if (isFav) "Remove from Favorites" else "Add to Favorites"
        val button = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setDisplayName(label)
            .setIconResId(iconRes)
            .setSessionCommand(COMMAND_TOGGLE_FAVORITE)
            .build()
        session.setCustomLayout(listOf(button))
    }

    private fun openAudioEffectSession(audioSessionId: Int) {
        if (audioSessionId == openedAudioSessionId) return
        closeAudioEffectSession()
        if (audioSessionId <= 0) return
        openedAudioSessionId = audioSessionId
        currentAudioSessionId = audioSessionId
        val intent = Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        }
        sendBroadcast(intent)
    }

    private fun closeAudioEffectSession() {
        val oldId = openedAudioSessionId
        if (oldId <= 0) return
        openedAudioSessionId = 0
        val intent = Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, oldId)
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
        }
        sendBroadcast(intent)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player ?: return
        if (!player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    private fun restartCrossfadeLoopIfNeeded() {
        mainHandler.removeCallbacks(crossfadeTick)
        val player = exoPlayer ?: return
        if (crossfadeSeconds > 0 && player.isPlaying) {
            mainHandler.post(crossfadeTick)
        } else {
            player.volume = 1f
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(crossfadeTick)
        closeAudioEffectSession()
        currentAudioSessionId = 0
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
            exoPlayer = null
        }
        super.onDestroy()
    }

    companion object {
        @Volatile
        var currentAudioSessionId: Int = 0
            private set

        const val ACTION_SET_SKIP_SILENCE = "com.example.smusic.SET_SKIP_SILENCE"
        const val ACTION_SET_CROSSFADE = "com.example.smusic.SET_CROSSFADE"
        const val ACTION_SET_EXTERNAL_DEVICES = "com.example.smusic.SET_EXTERNAL_DEVICES"
        const val ACTION_SET_LOCK_SCREEN = "com.example.smusic.SET_LOCK_SCREEN"
        const val ACTION_TOGGLE_FAVORITE = "com.example.smusic.TOGGLE_FAVORITE"
        const val ACTION_SYNC_FAVORITE_ICON = "com.example.smusic.SYNC_FAVORITE_ICON"
        const val ARG_ENABLED = "enabled"
        const val ARG_SECONDS = "seconds"

        val COMMAND_SET_SKIP_SILENCE = SessionCommand(ACTION_SET_SKIP_SILENCE, Bundle.EMPTY)
        val COMMAND_SET_CROSSFADE = SessionCommand(ACTION_SET_CROSSFADE, Bundle.EMPTY)
        val COMMAND_SET_EXTERNAL_DEVICES = SessionCommand(ACTION_SET_EXTERNAL_DEVICES, Bundle.EMPTY)
        val COMMAND_SET_LOCK_SCREEN = SessionCommand(ACTION_SET_LOCK_SCREEN, Bundle.EMPTY)
        val COMMAND_TOGGLE_FAVORITE = SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY)
        val COMMAND_SYNC_FAVORITE_ICON = SessionCommand(ACTION_SYNC_FAVORITE_ICON, Bundle.EMPTY)
    }
}
