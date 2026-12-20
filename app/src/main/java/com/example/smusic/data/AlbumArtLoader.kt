package com.example.smusic.data

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.smusic.data.model.Track
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Holds both Android [Bitmap] (for color sampling) and Compose [ImageBitmap] (for zero-alloc drawing).
 */
@Immutable
data class CachedArtwork(
    val bitmap: Bitmap,
    val imageBitmap: ImageBitmap,
)

/**
 * Production-grade local album artwork loader & cache:
 * - Zero `readBytes()` heap spikes (2-pass FD / buffered stream decode)
 * - In-flight request deduplication per `albumId` + size bucket
 * - `RGB_565` for opaque list thumbnails (50% less RAM & GPU upload bandwidth)
 * - Immediate bitmap return with asynchronous disk JPEG writes & bounded pruning
 */
@Stable
class AlbumArtLoader(
    private val contentResolver: ContentResolver,
    private val diskCacheDir: File? = null,
    private val customCoversDir: File? = null,
) {
    constructor(context: Context) : this(
        contentResolver = context.contentResolver,
        diskCacheDir = File(context.cacheDir, DISK_CACHE_DIR_NAME).apply { mkdirs() },
        customCoversDir = File(context.filesDir, CUSTOM_COVERS_DIR_NAME).apply { mkdirs() },
    )

    /** Bumped whenever the user picks a custom cover for an album, track, or playlist. */
    var coverVersion by mutableIntStateOf(0)
        private set

    @OptIn(ExperimentalCoroutinesApi::class)
    private val loaderDispatcher = Dispatchers.IO.limitedParallelism(4)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val diskWriteScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(2))

    private val inFlight = ConcurrentHashMap<String, Deferred<CachedArtwork?>>()

    private val cache = object : LruCache<String, CachedArtwork>(computeMaxMemoryKb()) {
        override fun sizeOf(key: String, value: CachedArtwork): Int =
            (value.bitmap.allocationByteCount / 1024).coerceAtLeast(1)
    }

    init {
        diskCacheDir?.let { dir ->
            diskWriteScope.launch { pruneDiskCacheIfNeeded(dir) }
        }
    }

    /**
     * Synchronous fast-path check so already-cached thumbnails render on frame 0 without flicker or coroutines.
     */
    fun getCached(track: Track?, sizePx: Int): CachedArtwork? {
        if (track == null) return null
        return cache.get(cacheKey(track, normalizeBucket(sizePx)))
    }

    /**
     * Loads and caches album art for [track] at a normalized bucket matching [sizePx], or null if none exists.
     * Concurrent callers asking for the same key share a single decode.
     */
    suspend fun loadAlbumArt(track: Track, sizePx: Int): CachedArtwork? {
        val bucket = normalizeBucket(sizePx)
        val key = cacheKey(track, bucket)
        cache.get(key)?.let { return it }

        // Deduplicate concurrent decodes for identical albumId + size bucket
        val created = CompletableDeferred<CachedArtwork?>()
        val existing = inFlight.putIfAbsent(key, created)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val loaded = withContext(loaderDispatcher) {
                val useRgb565 = bucket <= RGB_565_MAX_BUCKET
                loadCustomCoverBitmap(trackCustomCoverKey(track), bucket, useRgb565)
                    ?: loadCustomCoverBitmap(albumCustomCoverKey(track.albumId), bucket, useRgb565)
                    ?: loadFromDiskCache(key, useRgb565)
                    ?: (
                        loadFromAlbumArtUri(track.albumArtUri, bucket, useRgb565)
                            ?: loadFromContentThumbnail(track.contentUri, bucket)
                            ?: loadFromEmbeddedMetadata(track.contentUri, bucket, useRgb565)
                        )?.also { bitmap ->
                        enqueueDiskWrite(key, bitmap)
                    }
            }
            val entry = loaded?.let { bitmap ->
                CachedArtwork(bitmap = bitmap, imageBitmap = bitmap.asImageBitmap()).also {
                    cache.put(key, it)
                }
            }
            created.complete(entry)
            entry
        } catch (t: Throwable) {
            created.complete(null)
            null
        } finally {
            inFlight.remove(key, created)
        }
    }

    /**
     * Asynchronously pre-warms the top [limit] distinct album covers so frame 1 & first scroll are instant.
     */
    fun prewarm(tracks: List<Track>, sizePx: Int, limit: Int = 14) {
        if (tracks.isEmpty()) return
        val seenKeys = HashSet<String>(limit)
        val toWarm = ArrayList<Track>(limit)
        val bucket = normalizeBucket(sizePx)
        for (track in tracks) {
            val key = cacheKey(track, bucket)
            if (cache.get(key) == null && seenKeys.add(key)) {
                toWarm += track
                if (toWarm.size >= limit) break
            }
        }
        if (toWarm.isEmpty()) return
        diskWriteScope.launch {
            toWarm.forEach { track ->
                loadAlbumArt(track, bucket)
            }
        }
    }

    /**
     * Loads a user-chosen custom cover (e.g. "playlist_<key>" or "album_<id>") if saved.
     */
    suspend fun loadCustomCover(customKey: String, sizePx: Int): CachedArtwork? {
        val bucket = normalizeBucket(sizePx)
        val memKey = "custom_${customKey}_$bucket"
        cache.get(memKey)?.let { return it }
        val bmp = withContext(loaderDispatcher) {
            loadCustomCoverBitmap(customKey, bucket, bucket <= RGB_565_MAX_BUCKET)
        } ?: return null
        return CachedArtwork(bitmap = bmp, imageBitmap = bmp.asImageBitmap()).also {
            cache.put(memKey, it)
        }
    }

    /**
     * Saves a user-picked image URI as a persistent custom cover (for album, track, or playlist),
     * clears stale memory/disk cache entries, and bumps [coverVersion] for instant UI refresh.
     */
    suspend fun saveCustomCoverFromUri(customKey: String, uri: Uri): Boolean {
        val dir = customCoversDir ?: return false
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                if (!dir.exists()) dir.mkdirs()
                val safeName = sanitizeKey(customKey)
                val dest = File(dir, "$safeName.jpg")
                val tmp = File(dir, "$safeName.tmp")
                val decoded = decodeFromTwoPassStream(uri, 1024, useRgb565 = false) ?: return@runCatching false
                FileOutputStream(tmp).use { out ->
                    decoded.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                if (dest.exists()) dest.delete()
                tmp.renameTo(dest)
            }.getOrDefault(false)
        }
        if (ok) {
            evictKeyPrefix(customKey)
            coverVersion++
        }
        return ok
    }

    private fun loadCustomCoverBitmap(customKey: String?, reqSize: Int, useRgb565: Boolean): Bitmap? {
        if (customKey.isNullOrBlank()) return null
        val dir = customCoversDir ?: return null
        val file = File(dir, "${sanitizeKey(customKey)}.jpg")
        if (!file.exists() || file.length() <= 0L) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqSize)
                if (useRgb565) inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    private fun evictKeyPrefix(prefix: String) {
        val safe = sanitizeKey(prefix)
        val snapshot = cache.snapshot()
        snapshot.keys.filter { it.startsWith(safe) || it.startsWith("custom_$safe") }.forEach {
            cache.remove(it)
        }
        diskCacheDir?.let { dir ->
            dir.listFiles { f -> f.name.startsWith(safe) }?.forEach { runCatching { it.delete() } }
        }
    }

    private fun enqueueDiskWrite(key: String, bitmap: Bitmap) {
        val dir = diskCacheDir ?: return
        diskWriteScope.launch {
            runCatching {
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, "$key.jpg")
                if (!file.exists()) {
                    val tmp = File(dir, "$key.tmp")
                    FileOutputStream(tmp).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 84, out)
                    }
                    tmp.renameTo(file)
                }
            }
        }
    }

    private fun loadFromDiskCache(key: String, useRgb565: Boolean): Bitmap? {
        val dir = diskCacheDir ?: return null
        val file = File(dir, "$key.jpg")
        if (!file.exists() || file.length() <= 0L) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply {
                if (useRgb565) inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    private fun loadFromAlbumArtUri(albumArtUri: Uri, reqSize: Int, useRgb565: Boolean): Bitmap? =
        try {
            // Fast path: seekable file descriptor (zero giant ByteArray allocation)
            contentResolver.openFileDescriptor(albumArtUri, "r")?.use { pfd ->
                val fd = pfd.fileDescriptor
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFileDescriptor(fd, null, bounds)
                if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqSize)
                        if (useRgb565) inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    BitmapFactory.decodeFileDescriptor(fd, null, opts)
                } else {
                    null
                }
            } ?: decodeFromTwoPassStream(albumArtUri, reqSize, useRgb565)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun decodeFromTwoPassStream(uri: Uri, reqSize: Int, useRgb565: Boolean): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { stream ->
            BufferedInputStream(stream, 16 * 1024).use { buffered ->
                BitmapFactory.decodeStream(buffered, null, bounds)
            }
        } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqSize)
            if (useRgb565) inPreferredConfig = Bitmap.Config.RGB_565
        }
        return contentResolver.openInputStream(uri)?.use { stream ->
            BufferedInputStream(stream, 16 * 1024).use { buffered ->
                BitmapFactory.decodeStream(buffered, null, opts)
            }
        }
    }

    private fun loadFromContentThumbnail(uri: Uri, sizePx: Int): Bitmap? =
        try {
            contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun loadFromEmbeddedMetadata(uri: Uri, reqSize: Int, useRgb565: Boolean): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                retriever.setDataSource(pfd.fileDescriptor)
                val picture = retriever.embeddedPicture ?: return null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(picture, 0, picture.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqSize)
                    if (useRgb565) inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeByteArray(picture, 0, picture.size, opts)
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun pruneDiskCacheIfNeeded(dir: File) {
        runCatching {
            val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".jpg") } ?: return
            var totalBytes = files.sumOf { it.length() }
            if (totalBytes <= MAX_DISK_CACHE_BYTES) return
            files.sortedBy { it.lastModified() }.forEach { f ->
                if (totalBytes <= TARGET_DISK_CACHE_BYTES) return@forEach
                val len = f.length()
                if (f.delete()) totalBytes -= len
            }
        }
    }

    companion object {
        private const val MAX_CACHE_KB = 24 * 1024
        private const val RGB_565_MAX_BUCKET = 320
        private const val DISK_CACHE_DIR_NAME = "art_thumbs"
        private const val CUSTOM_COVERS_DIR_NAME = "custom_covers"
        private const val MAX_DISK_CACHE_BYTES = 40L * 1024L * 1024L
        private const val TARGET_DISK_CACHE_BYTES = 28L * 1024L * 1024L

        fun albumCustomCoverKey(albumId: Long): String? = if (albumId > 0L) "album_$albumId" else null
        fun trackCustomCoverKey(track: Track): String = "track_${track.id}"
        fun playlistCustomCoverKey(playlistKey: String): String = "playlist_${sanitizeKey(playlistKey)}"

        private fun sanitizeKey(raw: String): String =
            raw.replace(Regex("[^a-zA-Z0-9_-]"), "_")

        private fun computeMaxMemoryKb(): Int {
            val maxHeapKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
            return (maxHeapKb / 8).coerceIn(8 * 1024, MAX_CACHE_KB)
        }

        private fun normalizeBucket(sizePx: Int): Int = when {
            sizePx <= 160 -> 128
            sizePx <= 400 -> 320
            else -> 640
        }

        private fun cacheKey(track: Track, bucket: Int): String =
            if (track.albumId > 0L) "album_${track.albumId}_$bucket" else "track_${track.id}_$bucket"

        internal fun calculateInSampleSize(width: Int, height: Int, reqSize: Int): Int {
            var inSampleSize = 1
            if (height > reqSize || width > reqSize) {
                val halfHeight = height / 2
                val halfWidth = width / 2
                while ((halfHeight / inSampleSize) >= reqSize && (halfWidth / inSampleSize) >= reqSize) {
                    inSampleSize *= 2
                }
            }
            return inSampleSize.coerceAtLeast(1)
        }
    }
}
