package com.example.smusic.data

import androidx.compose.runtime.Immutable

/** Which side of the screen a line is drawn on. Apple Music "duet view" = two sides, like a chat. */
enum class LyricAlignment { Start, End }

@Immutable
data class LyricWord(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    /** `""` between syllables of one word (`straw`+`ber`+`ries`), `" "` between words. */
    val separatorAfter: String = " ",
)

@Immutable
data class LyricLine(
    val timeMs: Long,
    val text: String,
    val isBreak: Boolean = false,
    val words: List<LyricWord> = emptyList(),
    /**
     * When this line stops being "sung". Lines may overlap (duets, background vocals), so this is
     * what decides which lines are lit at a given position — NOT "the last line that started".
     */
    val endMs: Long = timeMs,
    /** `ttm:agent` id (TTML) or speaker tag (LRC) — null when the file has no singer info. */
    val agentId: String? = null,
    val alignment: LyricAlignment = LyricAlignment.Start,
    /** Apple `ttm:role="x-bg"` background vocal (rendered smaller / dimmer, attached to its lead line). */
    val isBackground: Boolean = false,
) {
    fun isActiveAt(positionMs: Long): Boolean = positionMs >= timeMs && positionMs < endMs
}

@Immutable
data class TrackLyrics(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val source: String,
) {
    /** True when at least one line is drawn on the opposite side (duet / multi-singer song). */
    val isDuet: Boolean = lines.any { it.alignment == LyricAlignment.End }

    /** True when any line carries per-syllable timing. */
    val isWordSynced: Boolean = lines.any { it.words.isNotEmpty() }
}

// ---------------------------------------------------------------------------------------------
// Shared parser helpers
// ---------------------------------------------------------------------------------------------

internal const val INTERLUDE_DOTS = "•••"

/** Silent gaps at least this long get the Apple-style three-dot interlude. */
internal const val INTERLUDE_MIN_GAP_MS = 5_000L

/** A song that starts later than this gets intro dots from 0:00 until the first line. */
internal const val INTRO_MIN_GAP_MS = 7_500L

/** Dots appear this long after the last sung syllable. */
internal const val INTERLUDE_LEAD_MS = 400L

/**
 * Collects timed syllables while keeping the inter-syllable whitespace exactly as the source had it,
 * so `line.text` is *by construction* the concatenation of `word.text + word.separatorAfter` —
 * the renderer maps glyph offsets to timings with that invariant.
 */
internal class LyricWordBuilder {
    private val items = ArrayList<LyricWord>()
    private var pendingSpace = false
    private val untimed = StringBuilder()

    val words: List<LyricWord> get() = items
    val untimedText: String get() = untimed.toString().replace(Regex("""\s+"""), " ").trim()

    /** Character data that is not inside a timed span. */
    fun addText(raw: String) {
        if (raw.isEmpty()) return
        if (raw.isBlank()) pendingSpace = true else untimed.append(raw)
    }

    fun addWord(raw: String, startMs: Long, endMs: Long) {
        if (raw.isEmpty()) return
        if (raw.isBlank()) {
            pendingSpace = true
            return
        }
        if (raw.first().isWhitespace()) pendingSpace = true
        flushSpace()
        val start = startMs.coerceAtLeast(0L)
        items += LyricWord(
            startMs = start,
            endMs = endMs.coerceAtLeast(start + 1L),
            text = raw.trim(),
            separatorAfter = "",
        )
        pendingSpace = raw.last().isWhitespace()
    }

    private fun flushSpace() {
        if (pendingSpace && items.isNotEmpty()) {
            items[items.lastIndex] = items.last().copy(separatorAfter = " ")
        }
        pendingSpace = false
    }
}

internal fun joinLyricWords(words: List<LyricWord>): String = buildString {
    words.forEachIndexed { i, w ->
        append(w.text)
        if (i < words.lastIndex) append(w.separatorAfter)
    }
}

/**
 * Inserts Apple-style `•••` interlude rows into silent gaps (and a long intro).
 * [lines] must be sorted by start time and every line's `endMs` must be its real "stops being sung" time.
 */
internal fun insertInterludes(lines: List<LyricLine>): List<LyricLine> {
    if (lines.isEmpty()) return lines
    val out = ArrayList<LyricLine>(lines.size + 4)
    val first = lines.first()
    if (first.timeMs >= INTRO_MIN_GAP_MS) {
        out += LyricLine(timeMs = 0L, text = INTERLUDE_DOTS, isBreak = true, endMs = first.timeMs)
    }
    // Lines overlap (duets / bg vocals), so measure the gap from the furthest end seen so far.
    var coveredUntil = first.timeMs
    lines.forEachIndexed { i, line ->
        if (i > 0) {
            val gap = line.timeMs - coveredUntil
            if (gap >= INTERLUDE_MIN_GAP_MS) {
                out += LyricLine(
                    timeMs = coveredUntil + INTERLUDE_LEAD_MS,
                    text = INTERLUDE_DOTS,
                    isBreak = true,
                    endMs = line.timeMs,
                )
            }
        }
        out += line
        coveredUntil = maxOf(coveredUntil, line.endMs)
    }
    return out
}

/**
 * Assigns left/right alignment from singer ids: the first singer is [LyricAlignment.Start],
 * any other individual singer is [LyricAlignment.End]. Groups / "both" stay on the start side.
 */
internal class AgentAlignment(
    /** Singers in priority order (declaration order for TTML, first-seen for LRC). */
    private val orderedSingers: List<String>,
    private val sharedAgents: Set<String> = emptySet(),
) {
    private val primary: String? = orderedSingers.firstOrNull()

    fun of(agentId: String?): LyricAlignment = when {
        agentId == null -> LyricAlignment.Start
        agentId in sharedAgents -> LyricAlignment.Start
        agentId == primary -> LyricAlignment.Start
        else -> LyricAlignment.End
    }
}
