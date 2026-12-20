package com.example.smusic.data

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaStoreAudioScannerTest {
    @Test
    fun normalizeTrackTitle_prefersNonBlankTagTitle() {
        assertEquals(
            "My Song",
            MediaStoreAudioScanner.normalizeTrackTitle("  My Song  ", "01_mysong.mp3"),
        )
    }

    @Test
    fun normalizeTrackTitle_fallsBackToDisplayNameWithoutExtension() {
        assertEquals(
            "track_01",
            MediaStoreAudioScanner.normalizeTrackTitle(null, "track_01.mp3"),
        )
        assertEquals(
            "track_02",
            MediaStoreAudioScanner.normalizeTrackTitle("<unknown>", "track_02.flac"),
        )
    }

    @Test
    fun normalizeTrackTitle_fallsBackToDefaultWhenMissing() {
        assertEquals(
            MediaStoreAudioScanner.DEFAULT_TITLE,
            MediaStoreAudioScanner.normalizeTrackTitle("  ", null),
        )
    }

    @Test
    fun normalizeMetadataLabel_handlesUnknownAndBlankValues() {
        assertEquals(
            MediaStoreAudioScanner.DEFAULT_ARTIST,
            MediaStoreAudioScanner.normalizeMetadataLabel("<unknown>", MediaStoreAudioScanner.DEFAULT_ARTIST),
        )
        assertEquals(
            MediaStoreAudioScanner.DEFAULT_ALBUM,
            MediaStoreAudioScanner.normalizeMetadataLabel("   ", MediaStoreAudioScanner.DEFAULT_ALBUM),
        )
        assertEquals(
            "Artist Name",
            MediaStoreAudioScanner.normalizeMetadataLabel(" Artist Name ", MediaStoreAudioScanner.DEFAULT_ARTIST),
        )
    }
}
