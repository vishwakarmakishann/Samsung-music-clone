package com.example.smusic.data

/**
 * LRC parser: plain `[mm:ss.xx]`, multi-timestamp lines, `[offset:]`, Enhanced/A2 word tags
 * (`<mm:ss.xx>`), speaker tags for duets (`v1:` / `v2:` / `<v1>` / `M:` / `F:` / `D:`),
 * and the "empty timestamp = previous line ends here" convention.
 */
internal object LrcLyricsParser {
    private const val TS = """\d{1,3}:\d{2}(?:[.:]\d{1,3})?"""
    private val LINE_TIMESTAMP = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val WORD_TAG = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")
    private val OFFSET = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

    /** `v1:`, `v2:`, `<v1>`, `M:`, `F:`, `D:` at the start of a line (optionally after the first word tag). */
    private val SPEAKER = Regex("""^((?:<$TS>)?)\s*(?:<([vV]\d+|[MFD])>|([vV]\d+|[MFD])\s*[:：])\s*""")

    private class Entry(
        val timeMs: Long,
        val text: String,
        val words: List<LyricWord>,
        val speaker: String?,
    ) {
        val isMarker: Boolean get() = text.isEmpty()
    }

    fun parse(raw: String): List<LyricLine> {
        val offsetMs = OFFSET.find(raw)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val entries = ArrayList<Entry>()
        var lastSpeaker: String? = null

        raw.lineSequence().forEach { lineRaw ->
            val line = lineRaw.trim()
            if (line.isEmpty() || line[0] != '[') return@forEach

            // Leading run of [mm:ss.xx] stamps (chorus lines repeat: [00:15.00][01:02.00]text)
            val stamps = ArrayList<Long>()
            var pos = 0
            while (pos < line.length) {
                val m = LINE_TIMESTAMP.matchAt(line, pos) ?: break
                stamps += toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3]) - offsetMs
                pos = m.range.last + 1
                while (pos < line.length && line[pos] == ' ') pos++
            }
            if (stamps.isEmpty()) return@forEach // [ar:..] [ti:..] metadata etc.

            var body = line.substring(pos)
            var speaker: String? = null
            SPEAKER.find(body)?.let { m ->
                speaker = (m.groups[2]?.value ?: m.groups[3]?.value)?.uppercase()
                body = m.groupValues[1] + body.substring(m.range.last + 1)
            }
            if (speaker != null) lastSpeaker = speaker else if (body.isNotBlank()) speaker = lastSpeaker

            val plain = body.replace(WORD_TAG, "").replace(Regex("""\s+"""), " ").trim()
            stamps.forEach { rawTime ->
                val t = rawTime.coerceAtLeast(0L)
                val words = if (stamps.size == 1 && plain.isNotEmpty()) parseWords(body, t, offsetMs) else emptyList()
                val text = if (words.isNotEmpty()) joinLyricWords(words) else plain
                entries += Entry(t, text, words, if (text.isEmpty()) null else speaker)
            }
        }

        if (entries.none { !it.isMarker }) return emptyList()
        val sorted = entries.sortedBy { it.timeMs } // stable

        // Duet alignment: first real singer = start side, anyone else = end side, "D" (both) = start side.
        val singers = sorted.mapNotNull { it.speaker }.filter { it != "D" }.distinct()
        val alignment = AgentAlignment(singers, sharedAgents = setOf("D"))

        val lines = ArrayList<LyricLine>(sorted.size)
        sorted.forEachIndexed { i, e ->
            if (e.isMarker) return@forEachIndexed
            val nextStamp = sorted.firstOrNull { it.timeMs > e.timeMs }
            val nextText = sorted.firstOrNull { it.timeMs > e.timeMs && !it.isMarker }
            val explicitEnd = nextStamp?.takeIf { it.isMarker }?.timeMs

            val visualEnd = explicitEnd
                ?: e.words.lastOrNull()?.endMs
                ?: (e.timeMs + (e.text.length * 90L).coerceIn(2_500L, 7_000L))
            val cappedVisualEnd = minOf(visualEnd, nextText?.timeMs ?: Long.MAX_VALUE)

            // Plain LRC keeps a line lit until the next one starts, unless a real silence follows.
            val endMs = when {
                explicitEnd != null -> explicitEnd
                nextText == null -> cappedVisualEnd
                nextText.timeMs - cappedVisualEnd < INTERLUDE_MIN_GAP_MS -> nextText.timeMs
                else -> cappedVisualEnd
            }
            lines += LyricLine(
                timeMs = e.timeMs,
                text = e.text,
                words = e.words,
                endMs = endMs.coerceAtLeast(e.timeMs),
                agentId = e.speaker,
                alignment = alignment.of(e.speaker),
            )
        }
        return insertInterludes(lines)
    }

    /**
     * `<t0>Hel<t1>lo <t2>world<t3>` -> Hel(t0..t1) lo(t1..t2) world(t2..t3).
     * Whitespace inside a segment is preserved, so syllables of one word stay glued together.
     */
    private fun parseWords(body: String, lineStartMs: Long, offsetMs: Long): List<LyricWord> {
        val tags = WORD_TAG.findAll(body).toList()
        if (tags.isEmpty()) return emptyList()
        val builder = LyricWordBuilder()

        val prefix = body.substring(0, tags.first().range.first)
        if (prefix.isNotBlank()) {
            builder.addWord(prefix, lineStartMs, timeOf(tags.first(), offsetMs))
        }
        tags.forEachIndexed { idx, tag ->
            val start = timeOf(tag, offsetMs)
            val segEnd = tags.getOrNull(idx + 1)?.range?.first ?: body.length
            val text = body.substring(tag.range.last + 1, segEnd)
            val nextStart = tags.getOrNull(idx + 1)?.let { timeOf(it, offsetMs) }
            val guessed = start + (text.trim().length * 70L).coerceIn(300L, 900L)
            builder.addWord(text, start, nextStart?.coerceAtLeast(start + 40L) ?: guessed)
        }
        return builder.words
    }

    private fun timeOf(tag: MatchResult, offsetMs: Long): Long =
        (toMs(tag.groupValues[1], tag.groupValues[2], tag.groupValues[3]) - offsetMs).coerceAtLeast(0L)

    private fun toMs(min: String, sec: String, frac: String): Long {
        val fracMs = when (frac.length) {
            0 -> 0L
            1 -> frac.toLong() * 100L
            2 -> frac.toLong() * 10L
            else -> frac.take(3).toLong()
        }
        return (min.toLongOrNull() ?: 0L) * 60_000L + (sec.toLongOrNull() ?: 0L) * 1_000L + fracMs
    }
}
