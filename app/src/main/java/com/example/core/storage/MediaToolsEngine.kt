package com.example.core.storage

import android.content.Context
import coil.Coil
import com.example.core.media.DuplicateGroup
import com.example.core.media.MediaItem
import com.example.core.media.StorageSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

class MediaToolsEngine(private val context: Context) {

    fun calculateStorageSummary(items: List<MediaItem>): StorageSummary {
        val photos = items.filter { !it.isVideo }
        val videos = items.filter { it.isVideo }
        val photoBytes = photos.sumOf { it.sizeBytes }
        val videoBytes = videos.sumOf { it.sizeBytes }
        return StorageSummary(
            totalBytes = photoBytes + videoBytes,
            photoBytes = photoBytes,
            videoBytes = videoBytes,
            photoCount = photos.size,
            videoCount = videos.size,
            largestPhotos = photos.sortedByDescending { it.sizeBytes }.take(8),
            largestVideos = videos.sortedByDescending { it.sizeBytes }.take(8),
        )
    }

    /**
     * Finds identical files by first grouping on exact file size, then computing
     * full SHA-256 cryptographic hashes only for same-size candidates.
     */
    suspend fun findDuplicates(
        items: List<MediaItem>,
        onProgress: (Float) -> Unit = {}
    ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val sizeBuckets = items
            .filter { it.sizeBytes > 0L }
            .groupBy { it.sizeBytes }
            .filterValues { it.size >= 2 }

        val candidates = sizeBuckets.values.flatten()
        if (candidates.isEmpty()) {
            onProgress(1f)
            return@withContext emptyList()
        }

        val hashGroups = LinkedHashMap<String, MutableList<MediaItem>>()
        val total = candidates.size.toFloat()

        candidates.forEachIndexed { index, item ->
            coroutineContext.ensureActive()
            val hash = sha256OfUri(item)
            if (hash != null) {
                val key = "$hash:${item.sizeBytes}"
                hashGroups.getOrPut(key) { mutableListOf() }.add(item)
            }
            onProgress((index + 1) / total)
        }

        hashGroups.entries
            .filter { it.value.size >= 2 }
            .map { (key, list) ->
                val hashHex = key.substringBefore(':')
                DuplicateGroup(
                    hashHex = hashHex,
                    sizeBytes = list.first().sizeBytes,
                    items = list.sortedBy { it.timestampMs }
                )
            }
            .sortedByDescending { it.reclaimableBytes }
    }

    private fun sha256OfUri(item: MediaItem): String? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            context.contentResolver.openInputStream(item.uri)?.use { stream ->
                val buffer = ByteArray(16 * 1024)
                var read: Int
                while (stream.read(buffer).also { read = it } != -1) {
                    digest.update(buffer, 0, read)
                }
            } ?: return null
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

    suspend fun getCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        folderSize(context.cacheDir)
    }

    suspend fun clearCaches(): Unit = withContext(Dispatchers.IO) {
        runCatching {
            val imageLoader = Coil.imageLoader(context)
            imageLoader.memoryCache?.clear()
            imageLoader.diskCache?.clear()
        }
        runCatching {
            context.cacheDir.listFiles()?.forEach { child ->
                child.deleteRecursively()
            }
        }
    }

    private fun folderSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) total += f.length()
        }
        return total
    }
}
