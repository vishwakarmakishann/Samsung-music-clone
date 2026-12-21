package com.example.smusic.data

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import com.example.smusic.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.Charset

/**
 * Local lyrics loader + format front door (models live in LyricsModels.kt):
 * 0. App-specific `word_lrc/` overrides (`.ttml` preferred, then `.lrc` — no extra permission needed)
 * 1. Sidecar `.ttml` or `.lrc` right next to the audio file (case-insensitive match)
 * 2. Embedded ID3v2 `USLT` unsynchronized lyrics frame fallback (works without All Files Access)
 *
 * Every candidate file is tried in priority order and the first one that actually *parses* wins, so a
 * broken `.ttml` falls through to the `.lrc` next to it instead of showing "no lyrics".
 */
object LyricsLoader {
    fun hasAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

    suspend fun loadForTrack(context: Context, track: Track?): TrackLyrics? = withContext(Dispatchers.IO) {
        if (track == null) return@withContext null

        // 0. App-specific aligned overrides (.ttml syllable-synced preferred, then Enhanced .lrc)
        loadFirstParsable(lyricsCandidates(context.getExternalFilesDir("word_lrc"), track), sourcePrefix = "word:")
            ?.let { return@withContext it }

        // 1. Sidecar .ttml or .lrc file right next to audio file
        if (track.folderPath.isNotBlank()) {
            loadFirstParsable(lyricsCandidates(File(track.folderPath), track), sourcePrefix = "")
                ?.let { return@withContext it }
        }

        // 2. Embedded ID3v2 USLT lyrics fallback (no extra permission required)
        readEmbeddedUnsyncedLyrics(context, track.contentUri)?.let { raw ->
            parseAuto(raw)?.let { parsed ->
                return@withContext TrackLyrics(lines = parsed, isSynced = true, source = "embedded")
            }
            val plainLines = raw.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapIndexed { idx, line ->
                    LyricLine(timeMs = idx * 4000L, text = line, endMs = idx * 4000L + 4000L)
                }
            if (plainLines.isNotEmpty()) {
                return@withContext TrackLyrics(lines = plainLines, isSynced = false, source = "embedded")
            }
        }

        null
    }

    private fun loadFirstParsable(candidates: List<File>, sourcePrefix: String): TrackLyrics? {
        for (file in candidates) {
            val raw = runCatching { readTextSmart(file) }.getOrNull()
            if (raw.isNullOrBlank()) continue
            val parsed = parseAuto(raw, hint = file.name) ?: continue
            return TrackLyrics(lines = parsed, isSynced = true, source = "$sourcePrefix${file.name}")
        }
        return null
    }

    /** Picks the parser from the file extension, falling back to sniffing the content. */
    private fun parseAuto(raw: String, hint: String = ""): List<LyricLine>? {
        val looksLikeXml = raw.trimStart().startsWith("<")
        val parsed = when {
            hint.endsWith(".ttml", ignoreCase = true) || looksLikeXml -> parseTtml(raw)
            else -> parseLrc(raw)
        }
        return parsed.takeIf { it.isNotEmpty() }
    }

    /** `.ttml` files first (exact stem, then case-insensitive), then `.lrc` — in that order. */
    private fun lyricsCandidates(dir: File?, track: Track): List<File> {
        if (dir == null || !dir.exists() || !dir.isDirectory || !dir.canRead()) return emptyList()
        val baseFromFile = track.fileName.substringBeforeLast('.').trim()
        val stems = buildList {
            if (baseFromFile.isNotEmpty()) add(baseFromFile)
            if (track.title.isNotBlank() && !track.title.trim().equals(baseFromFile, ignoreCase = true)) {
                add(track.title.trim())
            }
        }
        val siblings = runCatching {
            dir.listFiles { f ->
                f.isFile && (f.name.endsWith(".ttml", ignoreCase = true) || f.name.endsWith(".lrc", ignoreCase = true))
            }?.toList()
        }.getOrNull().orEmpty()

        val result = LinkedHashSet<File>()
        for (ext in listOf("ttml", "lrc")) {
            for (stem in stems) {
                val direct = File(dir, "$stem.$ext")
                if (direct.isFile && direct.canRead()) result += direct
            }
            val targets = stems.map { "${it.lowercase()}.$ext" }.toSet()
            siblings.filter { it.name.lowercase() in targets && it.canRead() }.forEach { result += it }
        }
        return result.toList()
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

    /** Standard & Enhanced LRC (word tags), duet speaker tags, `[offset:]`, multi-timestamp lines. */
    fun parseLrc(raw: String): List<LyricLine> = LrcLyricsParser.parse(raw)

    /** Apple Music TTML: syllable/word/line timing, duet agents, `x-bg` background vocals. */
    fun parseTtml(raw: String): List<LyricLine> = TtmlLyricsParser.parse(raw)

    /**
     * Index of the last line that has *started* at [positionMs] (`-1` before the first line).
     * Assumes [lines] is sorted by start time (the parsers guarantee it).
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
     * The line the list should scroll to: the newest *lead* line that has started. Background vocals
     * never steal the scroll anchor from the lead line they belong to.
     */
    fun findAnchorLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var i = findActiveLineIndex(lines, positionMs)
        while (i >= 0 && lines[i].isBackground) i--
        return i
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
