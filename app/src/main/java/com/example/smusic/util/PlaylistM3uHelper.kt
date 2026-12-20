package com.example.smusic.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.smusic.data.model.PlaylistItem
import com.example.smusic.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

data class M3uImportResult(
    val playlistName: String,
    val matchedTrackIds: List<Long>,
)

/**
 * Real SAF-backed M3U / M3U8 playlist importer and exporter.
 */
object PlaylistM3uHelper {
    suspend fun importPlaylist(
        context: Context,
        uri: Uri,
        libraryTracks: List<Track>,
    ): M3uImportResult? = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = queryDisplayName(context, uri)
                ?.substringBeforeLast('.')
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: "Imported playlist"
            val byFileName = libraryTracks.associateBy { it.fileName.lowercase() }
            val byTitle = libraryTracks.associateBy { it.title.lowercase() }
            val byPathTail = libraryTracks.associateBy {
                val fn = it.fileName.ifBlank { it.title }
                "${it.folderName}/$fn".lowercase()
            }

            val matched = LinkedHashSet<Long>()
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                    reader.lineSequence().forEach { raw ->
                        val line = raw.trim()
                        if (line.isEmpty() || line.startsWith("#")) return@forEach
                        val normalized = line.replace('\\', '/').lowercase()
                        val fileName = normalized.substringAfterLast('/')
                        val tail = normalized.split('/').takeLast(2).joinToString("/")
                        val baseName = fileName.substringBeforeLast('.')
                        val hit = byPathTail[tail] ?: byFileName[fileName] ?: byTitle[baseName]
                        if (hit != null) matched += hit.id
                    }
                }
            }
            M3uImportResult(playlistName = displayName, matchedTrackIds = matched.toList())
        }.getOrNull()
    }

    suspend fun exportPlaylists(
        context: Context,
        uri: Uri,
        playlists: List<PlaylistItem>,
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val content = buildString {
                appendLine("#EXTM3U")
                playlists.forEach { pl ->
                    appendLine("#PLAYLIST:${pl.name}")
                    pl.tracks.forEach { track ->
                        val sec = (track.durationMs / 1000L).coerceAtLeast(0L)
                        val fn = track.fileName.ifBlank { "${track.title}.mp3" }
                        appendLine("#EXTINF:$sec,${track.artist} - ${track.title}")
                        if (track.folderPath.isNotBlank()) {
                            appendLine("${track.folderPath.trimEnd('/')}/$fn")
                        } else {
                            appendLine(fn)
                        }
                    }
                }
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return@runCatching false
            true
        }.getOrDefault(false)
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
}
