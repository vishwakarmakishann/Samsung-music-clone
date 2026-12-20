package com.example.smusic.data

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryGrouperTest {
    @Test
    fun formatDisplayPath_replacesEmulatedStoragePrefix() {
        assertEquals(
            "/Internal storage/Music/Taylor Swift",
            LibraryGrouper.formatDisplayPath("/storage/emulated/0/Music/Taylor Swift/"),
        )
        assertEquals(
            "/Internal storage/Download",
            LibraryGrouper.formatDisplayPath("/sdcard/Download"),
        )
        assertEquals(
            "/Internal storage",
            LibraryGrouper.formatDisplayPath("   "),
        )
    }

    @Test
    fun extractFolderInfo_returnsParentDirectoryAndFolderName() {
        assertEquals(
            "/storage/emulated/0/Music/Album1" to "Album1",
            LibraryGrouper.extractFolderInfo("/storage/emulated/0/Music/Album1/song.mp3"),
        )
        assertEquals(
            "" to "Unknown Folder",
            LibraryGrouper.extractFolderInfo(null),
        )
    }

    @Test
    fun normalizeTrackNumber_stripsDiscOffset() {
        assertEquals(4, LibraryGrouper.normalizeTrackNumber(1004))
        assertEquals(12, LibraryGrouper.normalizeTrackNumber(2012))
        assertEquals(3, LibraryGrouper.normalizeTrackNumber(3))
        assertEquals(0, LibraryGrouper.normalizeTrackNumber(0))
    }

    @Test
    fun buildAlphabetIndex_mapsFirstOccurrenceOfEachLetter() {
        val index = LibraryGrouper.buildAlphabetIndex(
            listOf("#SELFIE", "Alpha", "Apple", "Beta", "delta", "123", "Zebra"),
        )
        assertEquals(
            mapOf("S" to 0, "A" to 1, "B" to 3, "D" to 4, "Z" to 6),
            index,
        )
    }
}
