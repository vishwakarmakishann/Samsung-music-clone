package com.example.smusic.ui.theme

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumColorExtractorTest {
    @Test
    fun extractFromPixels_returnsNullForEmptyArray() {
        assertNull(AlbumColorExtractor.extractFromPixels(IntArray(0), isDarkTheme = false))
    }

    @Test
    fun extractFromPixels_extractsDistinctLightAndDarkGradientTones() {
        val olive = 0xFF8B843A.toInt()
        val teal = 0xFF2B8C7E.toInt()
        val pixels = IntArray(40) { idx -> if (idx < 28) olive else teal }

        val lightPalette = AlbumColorExtractor.extractFromPixels(pixels, isDarkTheme = false)
        val darkPalette = AlbumColorExtractor.extractFromPixels(pixels, isDarkTheme = true)

        assertNotNull(lightPalette)
        assertNotNull(darkPalette)
        assert(lightPalette!!.miniPlayerBgArgb != darkPalette!!.miniPlayerBgArgb)
        assert(lightPalette.gradientLeftArgb != darkPalette.gradientLeftArgb)
    }

    @Test
    fun extractFromPixels_fallsBackGracefullyOnNeutralGrayscalePixels() {
        val gray = 0xFF707070.toInt()
        val pixels = IntArray(16) { gray }

        val palette = AlbumColorExtractor.extractFromPixels(pixels, isDarkTheme = false)
        assertNotNull(palette)
    }
}
