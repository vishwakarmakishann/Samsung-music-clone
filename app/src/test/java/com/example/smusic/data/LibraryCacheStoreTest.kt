package com.example.smusic.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryCacheStoreTest {
    @Test
    fun encodeAndParseRawLine_roundTripsAndSanitizesDelimiters() {
        val encoded = LibraryCacheStore.encodeTrackRow(
            id = 42L,
            title = "Song\tTitle\nLine2",
            artist = "Artist",
            album = "Album",
            albumId = 7L,
            durationMs = 215000L,
            contentUri = "content://media/external/audio/media/42",
            albumArtUri = "content://media/external/audio/albumart/7",
            dateAdded = 1700000000L,
            year = 2024,
            trackNumber = 3,
            folderPath = "/storage/emulated/0/Music/Album",
            folderName = "Album",
        )
        val parsed = LibraryCacheStore.parseRawLine(encoded)
        assertNotNull(parsed)
        assertEquals(42L, parsed!!.id)
        assertEquals("Song Title Line2", parsed.title)
        assertEquals("Artist", parsed.artist)
        assertEquals(7L, parsed.albumId)
        assertEquals(215000L, parsed.durationMs)
        assertEquals(2024, parsed.year)
        assertEquals(3, parsed.trackNumber)
        assertEquals("Album", parsed.folderName)
    }

    @Test
    fun parseRawLine_returnsNullForMalformedOrBlankLines() {
        assertNull(LibraryCacheStore.parseRawLine(""))
        assertNull(LibraryCacheStore.parseRawLine("not\tenough\tfields"))
        assertNull(LibraryCacheStore.parseRawLine("bad\ta\tb\tc\t0\t1000\te\tf\t0\t0\t0\tg\th"))
    }
}
