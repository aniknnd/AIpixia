package com.example.core.media

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

data class MediaExifDetails(
    val cameraMake: String? = null,
    val cameraModel: String? = null,
    val fNumber: String? = null,
    val exposureTime: String? = null,
    val iso: String? = null,
    val focalLength: String? = null,
    val dateTaken: String? = null,
    val orientation: String? = null,
)

class MediaStoreRepository(private val context: Context) {

    private val resolver: ContentResolver = context.contentResolver

    suspend fun loadAllMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        val images = queryCollection(
            collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            },
            type = MediaType.IMAGE,
        )
        val videos = queryCollection(
            collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            },
            type = MediaType.VIDEO,
        )
        (images + videos).sortedByDescending { it.timestampMs }
    }

    private fun queryCollection(collection: Uri, type: MediaType): List<MediaItem> {
        val items = mutableListOf<MediaItem>()
        val projection = mutableListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.MediaColumns.RELATIVE_PATH)
        }
        if (type == MediaType.VIDEO) {
            projection.add(MediaStore.Video.VideoColumns.DURATION)
        }

        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"

        runCatching {
            resolver.query(collection, projection.toTypedArray(), null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val widthCol = cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
                val dateAddedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
                val dateModCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val bucketIdCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_ID)
                val bucketNameCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else -1
                val durationCol = if (type == MediaType.VIDEO) {
                    cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(collection, id)
                    val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "Media_$id" else "Media_$id"
                    val mime = if (mimeCol >= 0) {
                        cursor.getString(mimeCol) ?: if (type == MediaType.VIDEO) "video/mp4" else "image/jpeg"
                    } else if (type == MediaType.VIDEO) "video/mp4" else "image/jpeg"
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                    val width = if (widthCol >= 0) cursor.getInt(widthCol).coerceAtLeast(0) else 0
                    val height = if (heightCol >= 0) cursor.getInt(heightCol).coerceAtLeast(0) else 0
                    val dateAdded = if (dateAddedCol >= 0) cursor.getLong(dateAddedCol) else 0L
                    val dateMod = if (dateModCol >= 0) cursor.getLong(dateModCol) else dateAdded
                    val bucketId = if (bucketIdCol >= 0) cursor.getString(bucketIdCol) ?: "default" else "default"
                    val bucketName = if (bucketNameCol >= 0) cursor.getString(bucketNameCol) ?: "Gallery" else "Gallery"
                    val relPath = if (relPathCol >= 0) cursor.getString(relPathCol) ?: "" else ""
                    val duration = if (durationCol >= 0) cursor.getLong(durationCol).coerceAtLeast(0L) else 0L

                    if (size <= 0L && type == MediaType.IMAGE) continue

                    items.add(
                        MediaItem(
                            id = id,
                            uri = uri,
                            displayName = name,
                            mimeType = mime,
                            sizeBytes = size,
                            width = width,
                            height = height,
                            dateAddedSec = dateAdded,
                            dateModifiedSec = dateMod,
                            durationMs = duration,
                            bucketId = bucketId,
                            bucketName = bucketName,
                            relativePath = relPath,
                            type = type,
                        )
                    )
                }
            }
        }
        return items
    }

    suspend fun mediaItemFromUri(uri: Uri): MediaItem? = withContext(Dispatchers.IO) {
        runCatching {
            val mime = resolver.getType(uri) ?: "image/jpeg"
            val isVideo = mime.startsWith("video/")
            var name = uri.lastPathSegment ?: "Picked Media"
            var size = 0L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nIdx >= 0) name = c.getString(nIdx) ?: name
                    if (sIdx >= 0) size = c.getLong(sIdx).coerceAtLeast(0L)
                }
            }
            MediaItem(
                id = uri.hashCode().toLong(),
                uri = uri,
                displayName = name,
                mimeType = mime,
                sizeBytes = size,
                width = 0,
                height = 0,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                dateModifiedSec = System.currentTimeMillis() / 1000L,
                durationMs = 0L,
                bucketId = "picked",
                bucketName = "Selected",
                relativePath = "",
                type = if (isVideo) MediaType.VIDEO else MediaType.IMAGE,
            )
        }.getOrNull()
    }

    suspend fun readExifDetails(uri: Uri): MediaExifDetails? = withContext(Dispatchers.IO) {
        runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                MediaExifDetails(
                    cameraMake = exif.getAttribute(ExifInterface.TAG_MAKE),
                    cameraModel = exif.getAttribute(ExifInterface.TAG_MODEL),
                    fNumber = exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { "f/$it" },
                    exposureTime = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.let { exp ->
                        val d = exp.toDoubleOrNull()
                        if (d != null && d > 0 && d < 1) "1/${(1.0 / d).toInt()} s" else "${exp}s"
                    },
                    iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.let { "ISO $it" },
                    focalLength = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH),
                    dateTaken = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                    orientation = exif.getAttribute(ExifInterface.TAG_ORIENTATION),
                )
            }
        }.getOrNull()
    }

    suspend fun saveImageToGallery(
        displayName: String,
        mimeType: String = "image/jpeg",
        relativeSubfolder: String = "Alpixia",
        writeBlock: (OutputStream) -> Unit
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/$relativeSubfolder"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create MediaStore entry for image.")
            try {
                resolver.openOutputStream(uri)?.use(writeBlock)
                    ?: error("Could not open output stream for $uri")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val done = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    resolver.update(uri, done, null, null)
                }
                uri
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            }
        }
    }

    suspend fun copyFileToVideoGallery(
        sourceFile: File,
        displayName: String,
        mimeType: String = "video/mp4",
        relativeSubfolder: String = "Alpixia",
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_MOVIES}/$relativeSubfolder"
                    )
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create MediaStore entry for video.")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: error("Could not write exported video.")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val done = ContentValues().apply {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    }
                    resolver.update(uri, done, null, null)
                }
                uri
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            }
        }
    }

    /**
     * Overwrites an existing image only after explicit user confirmation.
     * Falls back to returning failure if scoped storage blocks direct write.
     */
    suspend fun overwriteImage(targetUri: Uri, writeBlock: (OutputStream) -> Unit): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                resolver.openOutputStream(targetUri, "wt")?.use(writeBlock)
                    ?: error("Write permission denied for original image.")
            }
        }

    fun createDeleteRequestSender(uris: List<Uri>): IntentSender? {
        if (uris.isEmpty()) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                MediaStore.createDeleteRequest(resolver, uris).intentSender
            }.getOrNull()
        } else null
    }

    fun createTrashRequestSender(uris: List<Uri>): IntentSender? {
        if (uris.isEmpty()) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                MediaStore.createTrashRequest(resolver, uris, true).intentSender
            }.getOrNull()
        } else null
    }

    suspend fun deleteDirectLegacy(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        var deleted = 0
        for (uri in uris) {
            runCatching {
                if (resolver.delete(uri, null, null) > 0) deleted++
            }
        }
        deleted
    }

    suspend fun copyToAppTrashFile(item: MediaItem): File? = withContext(Dispatchers.IO) {
        runCatching {
            val trashDir = File(context.filesDir, "trash").apply {
                if (!exists()) mkdirs()
                File(this, ".nomedia").apply { if (!exists()) createNewFile() }
            }
            val dest = File(trashDir, "${System.currentTimeMillis()}_${item.displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}")
            resolver.openInputStream(item.uri)?.use { input ->
                dest.outputStream().use { out -> input.copyTo(out) }
            } ?: return@runCatching null
            dest
        }.getOrNull()
    }
}
