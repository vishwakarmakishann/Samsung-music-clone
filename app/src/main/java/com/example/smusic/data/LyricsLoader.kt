package com.example.smusic.data

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.compose.runtime.Immutable
import com.example.smusic.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.Charset

@Immutable
data class LyricWord(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

@Immutable
data class LyricLine(
    val timeMs: Long,
    val text: String,
    val isBreak: Boolean = false,
    val words: List<LyricWord> = emptyList(),
)

@Immutable
data class TrackLyrics(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val source: String,
)

/**
 * Pure-Kotlin LRC parser & multi-source local lyrics loader:
 * 1. Exact sidecar `.lrc` next to the audio file (e.g. `Daylight.mp3` -> `Daylight.lrc`)
 * 2. Case-insensitive / title-matched `.lrc` inside the same folder
 * 3. Embedded ID3v2 `USLT` unsynchronized lyrics frame fallback (works without All Files Access)
 */
object LyricsLoader {
    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val WORD_TAG_REGEX = Regex("""<\d{1,2}:\d{2}(?:[.:]\d{1,3})?>""")
    private val OFFSET_REGEX = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val META_TAG_REGEX = Regex("""^\[[a-zA-Z]{2,}:.*]$""")
    private const val BREAK_GAP_MS = 7_500L

    fun hasAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

    suspend fun loadForTrack(context: Context, track: Track?): TrackLyrics? = withContext(Dispatchers.IO) {
        if (track == null) return@withContext null

        // 0. App-specific aligned Enhanced LRC overrides (never touches user originals, no extra permission needed)
        findWordLrcOverride(context, track)?.let { file ->
            val raw = runCatching { readTextSmart(file) }.getOrNull()
            if (!raw.isNullOrBlank()) {
                val parsed = parseLrc(raw)
                if (parsed.isNotEmpty()) {
                    return@withContext TrackLyrics(lines = parsed, isSynced = true, source = "word:${file.name}")
                }
            }
        }

        // 1. Sidecar .lrc file right next to audio file
        findSidecarLrcFile(track)?.let { file ->
            val raw = runCatching { readTextSmart(file) }.getOrNull()
            if (!raw.isNullOrBlank()) {
                val parsed = parseLrc(raw)
                if (parsed.isNotEmpty()) {
                    return@withContext TrackLyrics(lines = parsed, isSynced = true, source = file.name)
                }
            }
        }

        // 2. Embedded ID3v2 USLT lyrics fallback (no extra permission required)
        readEmbeddedUnsyncedLyrics(context, track.contentUri)?.let { raw ->
            val synced = parseLrc(raw)
            if (synced.isNotEmpty()) {
                return@withContext TrackLyrics(lines = synced, isSynced = true, source = "embedded")
            }
            val plainLines = raw.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapIndexed { idx, line -> LyricLine(timeMs = idx * 4000L, text = line) }
            if (plainLines.isNotEmpty()) {
                return@withContext TrackLyrics(lines = plainLines, isSynced = false, source = "embedded")
            }
        }

        null
    }

    private fun findWordLrcOverride(context: Context, track: Track): File? {
        val dir = context.getExternalFilesDir("word_lrc") ?: return null
        if (!dir.exists() || !dir.isDirectory) return null
        val baseFromFile = track.fileName.substringBeforeLast('.').trim()
        val candidates = buildList {
            if (baseFromFile.isNotEmpty()) add("$baseFromFile.lrc")
            if (track.title.isNotBlank()) add("${track.title.trim()}.lrc")
        }
        candidates.forEach { name ->
            val direct = File(dir, name)
            if (direct.exists() && direct.isFile && direct.canRead()) return direct
        }
        val targets = candidates.map { it.lowercase() }.toSet()
        return runCatching {
            dir.listFiles { f -> f.isFile && f.name.endsWith(".lrc", ignoreCase = true) }
                ?.firstOrNull { it.name.lowercase() in targets && it.canRead() }
        }.getOrNull()
    }

    private fun findSidecarLrcFile(track: Track): File? {
        if (track.folderPath.isBlank()) return null
        val dir = File(track.folderPath)
        if (!dir.exists() || !dir.isDirectory || !dir.canRead()) return null

        val baseFromFile = track.fileName.substringBeforeLast('.').trim()
        val candidates = buildList {
            if (baseFromFile.isNotEmpty()) add("$baseFromFile.lrc")
            if (track.title.isNotBlank()) add("${track.title.trim()}.lrc")
        }
        candidates.forEach { name ->
            val direct = File(dir, name)
            if (direct.exists() && direct.isFile && direct.canRead()) return direct
        }
        // Case-insensitive sibling match (covers slightly different casing)
        val targets = candidates.map { it.lowercase() }.toSet()
        return runCatching {
            dir.listFiles { f -> f.isFile && f.name.endsWith(".lrc", ignoreCase = true) }
                ?.firstOrNull { it.name.lowercase() in targets && it.canRead() }
        }.getOrNull()
    }

    private fun readTextSmart(file: File): String {
        val bytes = file.readBytes()
        return when {
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> String(bytes, Charsets.UTF_8)
        }
    }

    /**
     * Parses standard LRC text (supporting multi-timestamp lines, `[offset:]`, and enhanced `<mm:ss.xx>` stripping).
     */
    fun parseLrc(raw: String): List<LyricLine> {
        val offsetMs = OFFSET_REGEX.find(raw)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val entries = ArrayList<LyricLine>()

        raw.lineSequence().forEach { lineRaw ->
            val line = lineRaw.trim()
            if (line.isEmpty()) return@forEach
            val matches = TIMESTAMP_REGEX.findAll(line).toList()
            if (matches.isEmpty()) {
                if (META_TAG_REGEX.matches(line)) return@forEach
                return@forEach
            }
            val body = line.substring(matches.last().range.last + 1).trim()
            val text = body.replace(WORD_TAG_REGEX, "").replace(Regex("""\s+"""), " ").trim()
            if (text.isEmpty()) return@forEach
            val parsedWords = parseEnhancedWords(body, offsetMs)
            matches.forEach { m ->
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = m.groupValues[3]
                val fracMs = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val timeMs = (min * 60_000L + sec * 1_000L + fracMs - offsetMs).coerceAtLeast(0L)
                // Only attach word timings to the matching primary line timestamp (multi-timestamp chorus reuses line text)
                val lineWords = if (matches.size == 1) parsedWords else emptyList()
                entries += LyricLine(timeMs = timeMs, text = text, words = lineWords)
            }
        }

        if (entries.isEmpty()) return emptyList()
        entries.sortBy { it.timeMs }

        // Insert Apple Music-style instrumental dots on long intros / section breaks
        val result = ArrayList<LyricLine>(entries.size + 4)
        if (entries.first().timeMs >= BREAK_GAP_MS) {
            result += LyricLine(timeMs = 0L, text = "•••", isBreak = true)
        }
        for (i in entries.indices) {
            result += entries[i]
            val next = entries.getOrNull(i + 1) ?: break
            if (next.timeMs - entries[i].timeMs >= BREAK_GAP_MS + 3_500L) {
                result += LyricLine(timeMs = entries[i].timeMs + 4_500L, text = "•••", isBreak = true)
            }
        }
        return result
    }

    /**
     * Parses Enhanced LRC word timing tags (`<mm:ss.xx>Word <mm:ss.xx>next ... <mm:ss.xx>`).
     * Supports optional trailing end timestamp tag so held notes stay lit cleanly.
     */
    private fun parseEnhancedWords(body: String, offsetMs: Long): List<LyricWord> {
        val tags = WORD_TAG_REGEX.findAll(body).toList()
        if (tags.isEmpty()) return emptyList()
        val rawTokens = ArrayList<Pair<Long, String>>(tags.size)
        var trailingEndMs: Long? = null
        tags.forEachIndexed { idx, match ->
            val tMs = parseTagTimeMs(match.value, offsetMs)
            val nextStart = tags.getOrNull(idx + 1)?.range?.first ?: body.length
            val wordText = body.substring(match.range.last + 1, nextStart).trim()
            if (wordText.isNotEmpty()) {
                rawTokens += tMs to wordText
            } else if (idx == tags.lastIndex) {
                trailingEndMs = tMs
            }
        }
        if (rawTokens.isEmpty()) return emptyList()
        return rawTokens.mapIndexed { idx, (startMs, wordText) ->
            val endMs = when {
                idx < rawTokens.lastIndex -> rawTokens[idx + 1].first.coerceAtLeast(startMs + 40L)
                trailingEndMs != null -> trailingEndMs!!.coerceAtLeast(startMs + 60L)
                else -> startMs + 450L
            }
            LyricWord(startMs = startMs, endMs = endMs, text = wordText)
        }
    }

    private fun parseTagTimeMs(tag: String, offsetMs: Long): Long {
        val inner = tag.removePrefix("<").removeSuffix(">")
        val minPart = inner.substringBefore(':')
        val secAndFrac = inner.substringAfter(':')
        val secPart = secAndFrac.substringBefore('.').substringBefore(':')
        val fracPart = when {
            '.' in secAndFrac -> secAndFrac.substringAfter('.')
            ':' in secAndFrac -> secAndFrac.substringAfter(':')
            else -> ""
        }
        val min = minPart.toLongOrNull() ?: 0L
        val sec = secPart.toLongOrNull() ?: 0L
        val fracMs = when (fracPart.length) {
            0 -> 0L
            1 -> (fracPart.toLongOrNull() ?: 0L) * 100L
            2 -> (fracPart.toLongOrNull() ?: 0L) * 10L
            else -> fracPart.take(3).toLongOrNull() ?: 0L
        }
        return (min * 60_000L + sec * 1_000L + fracMs - offsetMs).coerceAtLeast(0L)
    }

    /**
     * Returns the index of the active lyric line for [positionMs], or `-1` if before the first line.
     */
    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var lo = 0
        var hi = lines.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }

    /**
     * Lightweight pure-Kotlin ID3v2 `USLT` frame reader for embedded unsynced/LRC lyrics.
     */
    private fun readEmbeddedUnsyncedLyrics(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val header = ByteArray(10)
            if (stream.read(header) != 10) return@use null
            if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
                return@use null
            }
            val major = header[3].toInt() and 0xFF
            if (major < 3 || major > 4) return@use null
            val tagSize = ((header[6].toInt() and 0x7F) shl 21) or
                ((header[7].toInt() and 0x7F) shl 14) or
                ((header[8].toInt() and 0x7F) shl 7) or
                (header[9].toInt() and 0x7F)
            val safeSize = tagSize.coerceAtMost(512 * 1024)
            val data = ByteArray(safeSize)
            var read = 0
            while (read < safeSize) {
                val n = stream.read(data, read, safeSize - read)
                if (n <= 0) break
                read += n
            }
            var pos = 0
            while (pos + 10 <= read) {
                val id = String(data, pos, 4, Charsets.ISO_8859_1)
                if (id[0].code == 0) break
                val frameSize = if (major == 4) {
                    ((data[pos + 4].toInt() and 0x7F) shl 21) or
                        ((data[pos + 5].toInt() and 0x7F) shl 14) or
                        ((data[pos + 6].toInt() and 0x7F) shl 7) or
                        (data[pos + 7].toInt() and 0x7F)
                } else {
                    ((data[pos + 4].toInt() and 0xFF) shl 24) or
                        ((data[pos + 5].toInt() and 0xFF) shl 16) or
                        ((data[pos + 6].toInt() and 0xFF) shl 8) or
                        (data[pos + 7].toInt() and 0xFF)
                }
                if (frameSize <= 0 || pos + 10 + frameSize > read) break
                if (id == "USLT" && frameSize > 4) {
                    val enc = data[pos + 10].toInt() and 0xFF
                    var textStart = pos + 14 // skip encoding + 3-byte lang
                    val end = pos + 10 + frameSize
                    val charset: Charset = when (enc) {
                        1 -> Charsets.UTF_16
                        2 -> Charsets.UTF_16BE
                        3 -> Charsets.UTF_8
                        else -> Charsets.ISO_8859_1
                    }
                    // Skip null-terminated content descriptor
                    if (enc == 1 || enc == 2) {
                        while (textStart + 1 < end && !(data[textStart].toInt() == 0 && data[textStart + 1].toInt() == 0)) {
                            textStart += 2
                        }
                        textStart += 2
                    } else {
                        while (textStart < end && data[textStart].toInt() != 0) textStart++
                        textStart++
                    }
                    if (textStart < end) {
                        return@use String(data, textStart, end - textStart, charset).trim().takeIf { it.isNotEmpty() }
                    }
                }
                pos += 10 + frameSize
            }
            null
        }
    }.getOrNull()
}
