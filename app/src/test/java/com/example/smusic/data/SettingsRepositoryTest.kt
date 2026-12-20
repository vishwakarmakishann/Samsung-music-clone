package com.example.smusic.data

import com.example.smusic.data.model.LibraryTab
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsRepositoryTest {
    @Test
    fun clampSpeed_boundsAndSteps() {
        assertEquals(0.5f, SettingsRepository.clampSpeed(0.1f), 0.001f)
        assertEquals(1.0f, SettingsRepository.clampSpeed(1.0f), 0.001f)
        assertEquals(1.5f, SettingsRepository.clampSpeed(1.56f), 0.001f)
        assertEquals(2.0f, SettingsRepository.clampSpeed(3.2f), 0.001f)
    }

    @Test
    fun addSearchQuery_dedupsCaseInsensitivelyAndCaps() {
        val existing = listOf("Taylor", "Drake", "Adele")
        val updated = SettingsRepository.addSearchQuery(existing, "  taylor  ")
        assertEquals(listOf("taylor", "Drake", "Adele"), updated)

        val many = (1..20).map { "Query $it" }
        val capped = many.fold(emptyList<String>()) { acc, q -> SettingsRepository.addSearchQuery(acc, q) }
        assertEquals(SettingsRepository.MAX_RECENT_SEARCHES, capped.size)
        assertEquals("Query 20", capped.first())
    }

    @Test
    fun defaultTabs_containsAllSixInOneUiOrder() {
        val defaults = UserSettings().enabledTabs
        assertEquals(
            listOf(
                LibraryTab.FAVORITES,
                LibraryTab.PLAYLISTS,
                LibraryTab.TRACKS,
                LibraryTab.ALBUMS,
                LibraryTab.ARTISTS,
                LibraryTab.FOLDERS,
            ),
            defaults,
        )
    }
}

