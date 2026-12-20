package com.example.smusic.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistsRepositoryTest {
    @Test
    fun encodeDecodePlaylists_preservesSpecialCharactersAndOrder() {
        val original = listOf(
            UserPlaylist("p1", "Road\tTrip\nMix\\2026", listOf(10L, 3L, 42L), 123456L),
            UserPlaylist("p2", "Chill", emptyList(), 999L),
        )
        val decoded = PlaylistsRepository.decodePlaylists(PlaylistsRepository.encodePlaylists(original))
        assertEquals(original, decoded)
    }

    @Test
    fun encodeDecodePlayCounts_roundTripsCorrectly() {
        val counts = mapOf(5L to 12, 9L to 3, 22L to 1)
        val decoded = PlaylistsRepository.decodePlayCounts(PlaylistsRepository.encodePlayCounts(counts))
        assertEquals(counts, decoded)
    }

    @Test
    fun computeSmartPlaylistIds_ordersRecentlyAddedMostPlayedAndRecentCorrectly() {
        val meta = listOf(
            Triple(1L, "Old", 100L),
            Triple(2L, "Mid", 200L),
            Triple(3L, "New", 300L),
        )
        val snap = PlaylistsSnapshot(
            userPlaylists = emptyList(),
            playCounts = mapOf(1L to 7, 3L to 2, 888L to 99),
            recentlyPlayedIds = listOf(2L, 1L, 999L),
        )
        val (recentAdded, mostPlayed, recentPlayed) = PlaylistsRepository.computeSmartPlaylistIds(meta, snap)
        assertEquals(listOf(3L, 2L, 1L), recentAdded)
        assertEquals(listOf(1L, 3L), mostPlayed) // ignores deleted 888L
        assertEquals(listOf(2L, 1L), recentPlayed) // ignores deleted 999L
    }
}
