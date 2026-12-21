package com.example.smusic.data

import kotlin.math.roundToLong

/**
 * Apple Music TTML lyrics parser (syllable / word / line timing, duets, background vocals).
 *
 * Format reference: Apple "iTunes Video and Audio Asset Guide → TTML for Lyrics":
 *  - `<p begin end ttm:agent>` is one line; `<span begin end>` inside is one syllable/word.
 *  - `ttm:agent` on `<div>`/`<p>`/`<span>` names the singer; ids are declared in `<ttm:agent xml:id>`.
 *    Different agents may overlap in time, so lines are NOT strictly sequential.
 *  - `<span ttm:role="x-bg">` *wraps more timed spans* = background vocal, either first or last in the `<p>`.
 *  - `x-translation` / `x-roman` spans carry non-sung helper text and are never rendered as lyrics.
 */
internal object TtmlLyricsParser {

    private val SKIPPED_ROLES = setOf("x-translation", "x-roman", "x-transliteration")
    private val SHARED_AGENT_TYPES = setOf("group", "other")

    private class RawLine(val line: LyricLine, val agentId: String?)

    fun parse(raw: String): List<LyricLine> {
        val root = LyricsXml.parse(raw) ?: return emptyList()
        val body = if (root.localName == "body") root else root.findDescendant("body") ?: root

        val declaredAgents = LinkedHashMap<String, String>() // id -> type
        root.descendants("agent").forEach { a ->
            val id = a.attr("id") ?: return@forEach
            declaredAgents[id] = (a.attr("type") ?: "person").lowercase()
        }

        val collected = ArrayList<RawLine>()
        walk(body, inheritedAgent = null, out = collected)
        if (collected.isEmpty()) return emptyList()

        val usedAgents = collected.mapNotNull { it.agentId }.toSet()
        val singers = (declaredAgents.keys + usedAgents)
            .distinct()
            .filter { it in usedAgents && declaredAgents[it] !in SHARED_AGENT_TYPES }
        val shared = (declaredAgents.filterValues { it in SHARED_AGENT_TYPES }.keys).toSet()
        val alignment = AgentAlignment(singers, shared)

        // Sorted strictly by start so binary search + "what is on screen now" stay valid.
        // Stable sort + main-line-before-background on ties keeps a lead line above its backing vocal.
        val ordered = collected
            .map { it.line.copy(agentId = it.agentId, alignment = alignment.of(it.agentId)) }
            .sortedWith(compareBy<LyricLine> { it.timeMs }.thenBy { if (it.isBackground) 1 else 0 })
        return insertInterludes(ordered)
    }

    private fun walk(node: LyricsXml.Element, inheritedAgent: String?, out: MutableList<RawLine>) {
        for (child in node.childElements()) {
            when (child.localName) {
                "div", "body" -> walk(child, child.attr("agent") ?: inheritedAgent, out)
                "p" -> parseParagraph(child, child.attr("agent") ?: inheritedAgent, out)
            }
        }
    }

    private fun parseParagraph(p: LyricsXml.Element, agentFromParent: String?, out: MutableList<RawLine>) {
        val pBegin = parseTime(p.attr("begin"))
        val pEnd = parseTime(p.attr("end")) ?: run {
            val dur = parseTime(p.attr("dur"))
            if (pBegin != null && dur != null) pBegin + dur else null
        }

        val main = LyricWordBuilder()
        val backgrounds = ArrayList<Pair<LyricWordBuilder, LyricsXml.Element>>()
        var spanAgent: String? = null
        collect(p, main, backgrounds) { spanAgent = spanAgent ?: it }
        val agentId = agentFromParent ?: spanAgent

        val mainWords = main.words
        if (mainWords.isNotEmpty()) {
            val start = mainWords.first().startMs
            // p.end also covers the background vocal, so only trust it when there is none.
            val end = if (backgrounds.isEmpty()) {
                maxOf(mainWords.maxOf { it.endMs }, pEnd ?: 0L)
            } else {
                mainWords.maxOf { it.endMs }
            }
            out += RawLine(
                LyricLine(timeMs = start, text = joinLyricWords(mainWords), words = mainWords, endMs = end),
                agentId,
            )
        } else {
            // Line-synced TTML (no word spans): the text belongs to the whole <p>.
            val plain = main.untimedText
            if (plain.isNotEmpty() && pBegin != null) {
                val end = (pEnd ?: pBegin).coerceAtLeast(pBegin)
                out += RawLine(LyricLine(timeMs = pBegin, text = plain, endMs = end), agentId)
            }
        }

        for ((builder, el) in backgrounds) {
            val words = builder.words
            if (words.isNotEmpty()) {
                out += RawLine(
                    LyricLine(
                        timeMs = words.first().startMs,
                        text = joinLyricWords(words),
                        words = words,
                        endMs = words.maxOf { it.endMs },
                        isBackground = true,
                    ),
                    agentId,
                )
            } else if (builder.untimedText.isNotEmpty()) {
                val start = parseTime(el.attr("begin")) ?: pBegin ?: continue
                val end = parseTime(el.attr("end")) ?: pEnd ?: start
                out += RawLine(
                    LyricLine(timeMs = start, text = builder.untimedText, endMs = end, isBackground = true),
                    agentId,
                )
            }
        }
    }

    /**
     * Walks the *whole* subtree of [el] (this is what the old regex parser could not do):
     * timed spans become syllables of [target], `x-bg` spans open a new background builder.
     */
    private fun collect(
        el: LyricsXml.Element,
        target: LyricWordBuilder,
        backgrounds: MutableList<Pair<LyricWordBuilder, LyricsXml.Element>>,
        onSpanAgent: (String) -> Unit,
    ) {
        for (child in el.children) {
            when (child) {
                is String -> target.addText(child)
                is LyricsXml.Element -> {
                    if (child.localName == "br") {
                        target.addText(" ")
                        continue
                    }
                    child.attr("agent")?.let(onSpanAgent)
                    val role = child.attr("role")?.lowercase()
                    when {
                        role in SKIPPED_ROLES -> Unit
                        role == "x-bg" -> {
                            val bg = LyricWordBuilder()
                            collect(child, bg, backgrounds = ArrayList(), onSpanAgent = {})
                            backgrounds += bg to child
                        }
                        else -> {
                            val begin = parseTime(child.attr("begin"))
                            val end = parseTime(child.attr("end")) ?: run {
                                val dur = parseTime(child.attr("dur"))
                                if (begin != null && dur != null) begin + dur else null
                            }
                            val hasElementChildren = child.children.any { it is LyricsXml.Element }
                            if (begin != null && end != null && !hasElementChildren) {
                                target.addWord(child.textContent(), begin, end)
                            } else {
                                // wrapper span (or untimed span): descend, keep syllables in order
                                collect(child, target, backgrounds, onSpanAgent)
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * SMIL / TTML clock & offset times: `1:23.456`, `00:01:23.456`, `83.456`, `83.456s`, `83456ms`, `2m`, `1h`.
     */
    internal fun parseTime(raw: String?): Long? {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return null
        fun num(v: String) = v.toDoubleOrNull()
        return when {
            s.endsWith("ms", true) -> num(s.dropLast(2))?.roundToLong()
            s.endsWith("h", true) -> num(s.dropLast(1))?.times(3_600_000.0)?.roundToLong()
            s.endsWith("m", true) -> num(s.dropLast(1))?.times(60_000.0)?.roundToLong()
            s.endsWith("s", true) -> num(s.dropLast(1))?.times(1000.0)?.roundToLong()
            ':' in s -> {
                val parts = s.split(':')
                val nums = parts.map { num(it) ?: return null }
                when (nums.size) {
                    3 -> (nums[0] * 3_600_000.0 + nums[1] * 60_000.0 + nums[2] * 1000.0).roundToLong()
                    2 -> (nums[0] * 60_000.0 + nums[1] * 1000.0).roundToLong()
                    else -> null
                }
            }
            else -> num(s)?.times(1000.0)?.roundToLong()
        }?.coerceAtLeast(0L)
    }
}
