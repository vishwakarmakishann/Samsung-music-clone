package com.example.smusic.ui

import androidx.media3.common.Player
import com.example.smusic.data.AlbumArtLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerLogicTest {
    @Test
    fun isEffectivelyPlaying_staysTrueAcrossBufferingAndFalseWhenPausedOrEnded() {
        assertTrue(PlayerViewModel.isEffectivelyPlaying(playWhenReady = true, playbackState = Player.STATE_READY))
        assertTrue(PlayerViewModel.isEffectivelyPlaying(playWhenReady = true, playbackState = Player.STATE_BUFFERING))
        assertFalse(PlayerViewModel.isEffectivelyPlaying(playWhenReady = false, playbackState = Player.STATE_READY))
        assertFalse(PlayerViewModel.isEffectivelyPlaying(playWhenReady = true, playbackState = Player.STATE_ENDED))
        assertFalse(PlayerViewModel.isEffectivelyPlaying(playWhenReady = true, playbackState = Player.STATE_IDLE))
    }

    @Test
    fun nextRepeatMode_cyclesOffAllOne() {
        assertEquals(RepeatMode.ALL, PlayerViewModel.nextRepeatMode(RepeatMode.OFF))
        assertEquals(RepeatMode.ONE, PlayerViewModel.nextRepeatMode(RepeatMode.ALL))
        assertEquals(RepeatMode.OFF, PlayerViewModel.nextRepeatMode(RepeatMode.ONE))
    }

    @Test
    fun playerRepeatModeMapping_roundTripsAllStates() {
        assertEquals(
            RepeatMode.OFF,
            PlayerViewModel.fromPlayerRepeatMode(PlayerViewModel.toPlayerRepeatMode(RepeatMode.OFF)),
        )
        assertEquals(
            RepeatMode.ALL,
            PlayerViewModel.fromPlayerRepeatMode(PlayerViewModel.toPlayerRepeatMode(RepeatMode.ALL)),
        )
        assertEquals(
            RepeatMode.ONE,
            PlayerViewModel.fromPlayerRepeatMode(PlayerViewModel.toPlayerRepeatMode(RepeatMode.ONE)),
        )
        assertEquals(Player.REPEAT_MODE_ALL, PlayerViewModel.toPlayerRepeatMode(RepeatMode.ALL))
    }

    @Test
    fun calculateInSampleSize_scalesPowerOfTwoForOversizedBitmaps() {
        assertEquals(1, AlbumArtLoader.calculateInSampleSize(128, 128, 128))
        assertEquals(2, AlbumArtLoader.calculateInSampleSize(300, 300, 128))
        assertEquals(4, AlbumArtLoader.calculateInSampleSize(512, 512, 128))
        assertEquals(8, AlbumArtLoader.calculateInSampleSize(1024, 1024, 128))
    }
}
