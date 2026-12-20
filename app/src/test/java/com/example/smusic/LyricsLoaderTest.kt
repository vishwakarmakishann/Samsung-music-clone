package com.example.smusic

import com.example.smusic.data.LyricsLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsLoaderTest {

    @Test
    fun parseLrc_standardTimestampsAndMetadataSkipped() {
        val raw = """
            [ar:Zella Day]
            [al:Kicker]
            [ti:Hypnotic]
            [length:02:56.78]
            [00:01.34] (Ah, ah)
            [00:06.41] I wanna be on the front line, knotted up suit ties
            [00:10.5] Short fraction works too
            [00:12.345] Millis work too
        """.trimIndent()

        val lines = LyricsLoader.parseLrc(raw)
        assertEquals(4, lines.size)
        assertEquals(1_340L, lines[0].timeMs)
        assertEquals("(Ah, ah)", lines[0].text)
        assertEquals(6_410L, lines[1].timeMs)
        assertEquals(10_500L, lines[2].timeMs)
        assertEquals(12_345L, lines[3].timeMs)
        assertTrue(lines.none { it.isBreak })
    }

    @Test
    fun parseLrc_multiTimestampAndOffsetAndWordTags() {
        val raw = """
            [offset:500]
            [00:15.00][01:02.00] <00:15.00>Repeated <00:16.00>chorus line
            [00:04.00] Intro line
        """.trimIndent()

        val lines = LyricsLoader.parseLrc(raw)
        // Sorted with offset=500ms subtracted:
        // 3_500ms Intro line
        // 8_000ms instrumental break (gap 14_500 - 3_500 = 11_000 >= 11_000)
        // 14_500ms Repeated chorus line
        // 19_000ms instrumental break (gap 61_500 - 14_500 = 47_000 >= 11_000)
        // 61_500ms Repeated chorus line
        assertEquals(5, lines.size)
        assertEquals(3_500L, lines[0].timeMs)
        assertEquals("Intro line", lines[0].text)
        assertTrue(lines[1].isBreak)
        assertEquals(14_500L, lines[2].timeMs)
        assertEquals("Repeated chorus line", lines[2].text)
        assertTrue(lines[3].isBreak)
        assertEquals(61_500L, lines[4].timeMs)
        assertEquals("Repeated chorus line", lines[4].text)
    }

    @Test
    fun parseLrc_insertsIntroBreakForLongIntro() {
        val raw = """
            [00:12.00] First sung line
            [00:16.00] Second line
        """.trimIndent()

        val lines = LyricsLoader.parseLrc(raw)
        assertEquals(3, lines.size)
        assertTrue(lines[0].isBreak)
        assertEquals(0L, lines[0].timeMs)
        assertFalse(lines[1].isBreak)
        assertEquals("First sung line", lines[1].text)
    }

    @Test
    fun findActiveLineIndex_binarySearchBoundaries() {
        val lines = LyricsLoader.parseLrc(
            """
            [00:05.00] One
            [00:10.00] Two
            [00:20.00] Three
            """.trimIndent(),
        )
        assertEquals(-1, LyricsLoader.findActiveLineIndex(lines, 0L))
        assertEquals(-1, LyricsLoader.findActiveLineIndex(lines, 4_999L))
        assertEquals(0, LyricsLoader.findActiveLineIndex(lines, 5_000L))
        assertEquals(0, LyricsLoader.findActiveLineIndex(lines, 9_999L))
        assertEquals(1, LyricsLoader.findActiveLineIndex(lines, 10_000L))
        assertEquals(2, LyricsLoader.findActiveLineIndex(lines, 999_000L))
        assertEquals(-1, LyricsLoader.findActiveLineIndex(emptyList(), 5_000L))
    }

    @Test
    fun parseLrc_enhancedWordTimestampsParsedWithTrailingEnd() {
        val raw = "[00:02.00] <00:02.00>Hello <00:02.45>my <00:02.70>world <00:03.50>"
        val lines = LyricsLoader.parseLrc(raw)
        assertEquals(1, lines.size)
        assertEquals("Hello my world", lines[0].text)
        assertEquals(3, lines[0].words.size)
        assertEquals(2_000L, lines[0].words[0].startMs)
        assertEquals(2_450L, lines[0].words[0].endMs)
        assertEquals("Hello", lines[0].words[0].text)
        assertEquals(2_450L, lines[0].words[1].startMs)
        assertEquals(2_700L, lines[0].words[1].endMs)
        assertEquals("my", lines[0].words[1].text)
        assertEquals(2_700L, lines[0].words[2].startMs)
        assertEquals(3_500L, lines[0].words[2].endMs)
        assertEquals("world", lines[0].words[2].text)
    }
}
