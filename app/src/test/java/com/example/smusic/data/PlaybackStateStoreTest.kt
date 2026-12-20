package com.example.smusic.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackStateStoreTest {
    @Test
    fun encodeAndDecodeQueueIds_roundTripsValidPositiveIds() {
        val ids = listOf(101L, 202L, 303L, 404L)
        val encoded = PlaybackStateStore.encodeQueueIds(ids)
        assertEquals("101,202,303,404", encoded)
        assertEquals(ids, PlaybackStateStore.decodeQueueIds(encoded))
    }

    @Test
    fun decodeQueueIds_ignoresBlankInvalidAndNonPositiveEntries() {
        assertEquals(emptyList<Long>(), PlaybackStateStore.decodeQueueIds(null))
        assertEquals(emptyList<Long>(), PlaybackStateStore.decodeQueueIds("   "))
        assertEquals(
            listOf(42L, 99L),
            PlaybackStateStore.decodeQueueIds(" 42, bad, -5, 0, 99 "),
        )
    }
}
