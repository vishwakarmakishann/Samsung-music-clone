package com.example.smusic

import com.example.smusic.data.LyricsLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import com.example.smusic.data.LyricAlignment
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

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
        // offset=500ms subtracted. Intro line ends ~2.5s after it starts (6.0s), next line is 8.5s away
        // -> interlude dots at 6.4s. Same again after the 1st chorus line.
        assertEquals(5, lines.size)
        assertEquals(3_500L, lines[0].timeMs)
        assertEquals("Intro line", lines[0].text)
        assertTrue(lines[1].isBreak)
        assertEquals(6_400L, lines[1].timeMs)
        assertEquals(14_500L, lines[1].endMs)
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
        // [One, Two, ••• (Two ends ~12.5s, next at 20s), Three]
        assertEquals(3, LyricsLoader.findActiveLineIndex(lines, 999_000L))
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

    @Test
    fun parseTtml_preservesSyllableSpacingAndWordSpaces() {
        val raw = """
            <tt xmlns="http://www.w3.org/ns/ttml" xmlns:itunes="http://music.apple.com/lyric-ttml-internal" itunes:timing="Word">
              <body>
                <div>
                  <p begin="00:00.480" end="00:05.100"><span begin="00:00.480" end="00:00.840">Tastes</span> <span begin="00:00.900" end="00:01.120">like</span> <span begin="00:01.180" end="00:01.600">straw</span><span begin="00:01.800" end="00:02.080">ber</span><span begin="00:02.080" end="00:02.360">ries</span></p>
                  <p begin="00:06.940" end="00:09.200"><span begin="00:06.940" end="00:07.100">Rock</span> <span begin="00:07.120" end="00:07.250">&amp;</span> <span begin="00:07.300" end="00:07.900">roll&apos;s</span></p>
                </div>
              </body>
            </tt>
        """.trimIndent()

        val lines = LyricsLoader.parseTtml(raw)
        assertEquals(2, lines.size)
        assertEquals("Tastes like strawberries", lines[0].text)
        assertEquals(480L, lines[0].timeMs)
        assertEquals(5, lines[0].words.size)
        assertEquals(" ", lines[0].words[0].separatorAfter) // Tastes_
        assertEquals(" ", lines[0].words[1].separatorAfter) // like_
        assertEquals("", lines[0].words[2].separatorAfter)  // straw+
        assertEquals("", lines[0].words[3].separatorAfter)  // ber+
        assertEquals("", lines[0].words[4].separatorAfter)  // ries
        assertEquals(1_180L, lines[0].words[2].startMs)
        assertEquals(1_600L, lines[0].words[2].endMs)
        assertEquals("Rock & roll's", lines[1].text)
    }

    @Test
    fun parseTtml_handlesLineSyncedAndLongSilentGap() {
        val raw = """
            <tt xmlns="http://www.w3.org/ns/ttml">
              <body>
                <div>
                  <p begin="00:01.000" end="00:04.000">First line</p>
                  <p begin="00:12.000" end="00:15.000">After solo</p>
                </div>
              </body>
            </tt>
        """.trimIndent()

        val lines = LyricsLoader.parseTtml(raw)
        assertEquals(3, lines.size)
        assertEquals("First line", lines[0].text)
        assertTrue(lines[0].words.isEmpty())
        assertTrue(lines[1].isBreak)
        assertEquals(4_400L, lines[1].timeMs)
        assertEquals("After solo", lines[2].text)
        assertEquals(12_000L, lines[2].timeMs)
    }

    // ---------------------------------------------------------------------------------------
    // Apple TTML: background vocals (the "missing / garbled lyric" bug)
    // ---------------------------------------------------------------------------------------

    private val ttmlHead = """<tt xmlns="http://www.w3.org/ns/ttml" xmlns:itunes="http://music.apple.com/lyric-ttml-internal" xmlns:ttm="http://www.w3.org/ns/ttml#metadata" itunes:timing="Word"><head><metadata><ttm:agent type="person" xml:id="v1"/><ttm:agent type="person" xml:id="v2"/></metadata></head><body>"""

    @Test
    fun parseTtml_nestedBackgroundVocalIsItsOwnLine_notLostNorLeaked() {
        val raw = ttmlHead + """<div>
            <p begin="10.000" end="13.000" ttm:agent="v1"><span begin="10.000" end="10.500">Off</span> <span begin="10.500" end="11.000">the</span> <span begin="11.000" end="12.000">road</span> <span ttm:role="x-bg"><span begin="12.100" end="12.500">(Stay,</span> <span begin="12.500" end="12.800">stay)</span></span></p>
            </div></body></tt>"""
        val lines = LyricsLoader.parseTtml(raw).filter { !it.isBreak }
        assertEquals(2, lines.size)
        assertEquals("Off the road", lines[0].text)
        assertFalse(lines[0].isBackground)
        assertEquals(3, lines[0].words.size)
        assertEquals(12_000L, lines[0].endMs) // lead ends with "road", NOT with the bg vocal
        assertEquals("(Stay, stay)", lines[1].text)
        assertTrue(lines[1].isBackground)
        assertEquals(12_100L, lines[1].timeMs)
        assertEquals(12_800L, lines[1].endMs)
    }

    @Test
    fun parseTtml_backgroundFirstIsOrderedAboveLead() {
        val raw = ttmlHead + """<div>
            <p begin="5.000" end="9.000" ttm:agent="v1"><span ttm:role="x-bg"><span begin="5.000" end="5.800">(Ooh)</span></span><span begin="6.000" end="7.000">Hello</span> <span begin="7.000" end="9.000">world</span></p>
            </div></body></tt>"""
        val lines = LyricsLoader.parseTtml(raw).filter { !it.isBreak }
        assertEquals(listOf("(Ooh)", "Hello world"), lines.map { it.text })
        assertTrue(lines[0].isBackground)
    }

    @Test
    fun parseTtml_translationAndRomanSpansAreNeverShownAsLyrics() {
        val raw = ttmlHead + """<div>
            <p begin="1.000" end="3.000"><span begin="1.000" end="2.000">Hola</span> <span begin="2.000" end="3.000">mundo</span><span ttm:role="x-translation">Hello world</span><span ttm:role="x-roman">ola mundo</span></p>
            </div></body></tt>"""
        val lines = LyricsLoader.parseTtml(raw).filter { !it.isBreak }
        assertEquals(1, lines.size)
        assertEquals("Hola mundo", lines[0].text)
    }

    // ---------------------------------------------------------------------------------------
    // Duets
    // ---------------------------------------------------------------------------------------

    @Test
    fun parseTtml_duetAgentsGoToOppositeSides_andOverlappingLinesStayLit() {
        val raw = ttmlHead + """<div>
            <p begin="1.000" end="4.000" ttm:agent="v1"><span begin="1.000" end="2.500">Dancing</span> <span begin="2.500" end="4.000">with</span></p>
            <p begin="3.000" end="6.000" ttm:agent="v2"><span begin="3.000" end="4.500">Dancing</span> <span begin="4.500" end="6.000">too</span></p>
            </div></body></tt>"""
        val lines = LyricsLoader.parseTtml(raw).filter { !it.isBreak }
        assertEquals(LyricAlignment.Start, lines[0].alignment)
        assertEquals(LyricAlignment.End, lines[1].alignment)
        assertEquals("v2", lines[1].agentId)
        // At 3.5s BOTH lines are being sung; the old "last line that started" model dropped line 1's glow.
        assertTrue(lines[0].isActiveAt(3_500L))
        assertTrue(lines[1].isActiveAt(3_500L))
        assertFalse(lines[0].isActiveAt(4_000L))
    }

    @Test
    fun parseTtml_singleSingerSongIsNotADuet() {
        val raw = ttmlHead + """<div><p begin="1.000" end="2.000" ttm:agent="v2"><span begin="1.000" end="2.000">Solo</span></p></div></body></tt>"""
        val lines = LyricsLoader.parseTtml(raw)
        assertTrue(lines.all { it.alignment == LyricAlignment.Start })
    }

    @Test
    fun parseTtml_timeFormatsAndEntities() {
        val raw = """<tt xmlns="http://www.w3.org/ns/ttml"><body><div>
            <p begin="1:02.500" end="1:05s"><span begin="62.5s" end="63500ms">A&amp;B</span><span begin="00:01:03.500" end="1:05.000">&#233;&#x41;</span></p>
            </div></body></tt>"""
        val line = LyricsLoader.parseTtml(raw).first { !it.isBreak }
        assertEquals(62_500L, line.timeMs)
        assertEquals("A&BéA", line.text)
        assertEquals(63_500L, line.words[0].endMs)
        assertEquals(65_000L, line.endMs)
    }

    @Test
    fun parseTtml_prettyPrintedWhitespaceBetweenSpansIsASpace() {
        val raw = ttmlHead + """<div><p begin="1.000" end="3.000">
              <span begin="1.000" end="2.000">Hello</span>
              <span begin="2.000" end="3.000">there</span>
            </p></div></body></tt>"""
        val line = LyricsLoader.parseTtml(raw).first { !it.isBreak }
        assertEquals("Hello there", line.text)
    }

    @Test
    fun findAnchorLineIndex_skipsBackgroundLines() {
        val raw = ttmlHead + """<div>
            <p begin="1.000" end="4.000"><span begin="1.000" end="3.000">Lead</span> <span ttm:role="x-bg"><span begin="3.000" end="4.000">(bg)</span></span></p>
            </div></body></tt>"""
        val lines = LyricsLoader.parseTtml(raw)
        assertEquals(1, lines.indexOfFirst { it.isBackground })
        assertEquals(0, LyricsLoader.findAnchorLineIndex(lines, 3_500L))
    }

    // ---------------------------------------------------------------------------------------
    // LRC
    // ---------------------------------------------------------------------------------------

    @Test
    fun parseLrc_speakerTagsMakeADuet() {
        val raw = """
            [00:01.00]v1: I've been waiting
            [00:03.00]v2: For you to come
            [00:05.00]v1: Back to me
            [00:07.00]D: Together now
        """.trimIndent()
        val lines = LyricsLoader.parseLrc(raw).filter { !it.isBreak }
        assertEquals(listOf("I've been waiting", "For you to come", "Back to me", "Together now"), lines.map { it.text })
        assertEquals(
            listOf(LyricAlignment.Start, LyricAlignment.End, LyricAlignment.Start, LyricAlignment.Start),
            lines.map { it.alignment },
        )
    }

    @Test
    fun parseLrc_emptyTimestampEndsPreviousLineAndShowsInterlude() {
        val raw = """
            [00:01.00]First
            [00:03.00]
            [00:20.00]Second
        """.trimIndent()
        val lines = LyricsLoader.parseLrc(raw)
        assertEquals(3, lines.size)
        assertEquals(3_000L, lines[0].endMs)
        assertTrue(lines[1].isBreak)
        assertEquals(3_400L, lines[1].timeMs)
        assertEquals(20_000L, lines[1].endMs)
        assertEquals("Second", lines[2].text)
    }

    @Test
    fun parseLrc_enhancedSyllablesKeepTheirGlue() {
        val raw = "[00:01.00]<00:01.00>Straw<00:01.40>ber<00:01.80>ries <00:02.20>rock<00:02.80>"
        val line = LyricsLoader.parseLrc(raw).first { !it.isBreak }
        assertEquals("Strawberries rock", line.text)
        assertEquals(listOf("Straw", "ber", "ries", "rock"), line.words.map { it.text })
        assertEquals(listOf("", "", " ", ""), line.words.map { it.separatorAfter })
        assertEquals(2_800L, line.words.last().endMs)
    }

    @Test
    fun parseLrc_linesStayLitUntilTheNextOneStarts() {
        val lines = LyricsLoader.parseLrc("[00:05.00]One\n[00:08.00]Two")
        assertEquals(8_000L, lines[0].endMs)
    }

    // ---------------------------------------------------------------------------------------
    // Real Apple file from ~/Music (skipped when not present)
    // ---------------------------------------------------------------------------------------

    @Test
    fun parseTtml_realAppleFile_noLostOrLeakedText() {
        val f = File(System.getProperty("user.home"), "Music/05 All You Had To Do Was Stay.ttml")
        assumeTrue(f.exists())
        val lines = LyricsLoader.parseTtml(f.readText())
        val main = lines.filter { !it.isBreak && !it.isBackground }
        val bg = lines.filter { it.isBackground }
        assertEquals(60, main.size)
        assertEquals(11, bg.size)
        assertTrue("bg text leaked into a lead line", main.none { '(' in it.text || ')' in it.text })
        assertTrue(bg.all { it.text.startsWith("(") && it.text.endsWith(")") })
        assertTrue(bg.any { it.text == "(Stay, stay, stay, stay)" })
        // sorted by start (binary search precondition)
        assertTrue(lines.zipWithNext().all { (a, b) -> a.timeMs <= b.timeMs })
        // intro dots before the first line (10.6s intro)
        assertTrue(lines.first().isBreak)
    }
}
