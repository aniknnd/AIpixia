package com.example.core.media

import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class MediaType {
    IMAGE,
    VIDEO
}

enum class SortOrder(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    NAME_ASC("Name A–Z"),
    SIZE_DESC("Largest")
}

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val durationMs: Long,
    val bucketId: String,
    val bucketName: String,
    val relativePath: String,
    val type: MediaType,
    val isFavorite: Boolean = false,
) {
    val isVideo: Boolean get() = type == MediaType.VIDEO
    val isScreenshot: Boolean
        get() = relativePath.contains("screenshot", ignoreCase = true) ||
            bucketName.contains("screenshot", ignoreCase = true) ||
            displayName.startsWith("Screenshot", ignoreCase = true)

    val timestampMs: Long
        get() = when {
            dateModifiedSec > 1_000_000_000_000L -> dateModifiedSec
            dateModifiedSec > 0L -> dateModifiedSec * 1000L
            dateAddedSec > 1_000_000_000_000L -> dateAddedSec
            else -> dateAddedSec * 1000L
        }

    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "${width} × ${height}" else "Unknown"
}

enum class AlbumKind {
    SMART,
    DEVICE,
    CUSTOM
}

data class AlbumItem(
    val key: String,
    val title: String,
    val kind: AlbumKind,
    val mediaCount: Int,
    val coverUri: Uri?,
    val isHidden: Boolean = false,
    val customAlbumId: Long? = null,
    val bucketId: String? = null,
)

data class MediaDateGroup(
    val label: String,
    val items: List<MediaItem>
)

data class DuplicateGroup(
    val hashHex: String,
    val sizeBytes: Long,
    val items: List<MediaItem>
) {
    val reclaimableBytes: Long get() = sizeBytes * (items.size - 1).coerceAtLeast(0)
}

data class StorageSummary(
    val totalBytes: Long,
    val photoBytes: Long,
    val videoBytes: Long,
    val photoCount: Int,
    val videoCount: Int,
    val largestPhotos: List<MediaItem>,
    val largestVideos: List<MediaItem>,
)

object MediaFormatters {

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var index = 0
        while (value >= 1024.0 && index < units.lastIndex) {
            value /= 1024.0
            index++
        }
        return if (index == 0) "${value.toLong()} ${units[index]}"
        else String.format(Locale.getDefault(), "%.1f %s", value, units[index])
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
        }
    }

    fun formatFullDate(timestampMs: Long): String {
        if (timestampMs <= 0L) return "Unknown date"
        val sdf = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
        return sdf.format(Date(timestampMs))
    }

    fun dateHeaderFor(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs <= 0L) return "Earlier"
        val calNow = Calendar.getInstance().apply { timeInMillis = nowMs }
        val calItem = Calendar.getInstance().apply { timeInMillis = timestampMs }

        val sameYear = calNow.get(Calendar.YEAR) == calItem.get(Calendar.YEAR)
        val dayDiff = calNow.get(Calendar.DAY_OF_YEAR) - calItem.get(Calendar.DAY_OF_YEAR)

        return when {
            sameYear && dayDiff == 0 -> "Today"
            sameYear && dayDiff == 1 -> "Yesterday"
            sameYear && dayDiff in 2..6 ->
                SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(timestampMs))
            sameYear ->
                SimpleDateFormat("MMMM d", Locale.getDefault()).format(Date(timestampMs))
            else ->
                SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date(timestampMs))
        }
    }

    fun groupByDate(items: List<MediaItem>, nowMs: Long = System.currentTimeMillis()): List<MediaDateGroup> {
        val ordered = LinkedHashMap<String, MutableList<MediaItem>>()
        for (item in items) {
            val header = dateHeaderFor(item.timestampMs, nowMs)
            ordered.getOrPut(header) { mutableListOf() }.add(item)
        }
        return ordered.map { (label, list) -> MediaDateGroup(label, list) }
    }

    fun sortMedia(items: List<MediaItem>, order: SortOrder): List<MediaItem> = when (order) {
        SortOrder.NEWEST -> items.sortedByDescending { it.timestampMs }
        SortOrder.OLDEST -> items.sortedBy { it.timestampMs }
        SortOrder.NAME_ASC -> items.sortedBy { it.displayName.lowercase(Locale.getDefault()) }
        SortOrder.SIZE_DESC -> items.sortedByDescending { it.sizeBytes }
    }
}
