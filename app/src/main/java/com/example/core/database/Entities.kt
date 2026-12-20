package com.example.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val mediaUri: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_albums")
data class CustomAlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "custom_album_media",
    primaryKeys = ["albumId", "mediaUri"]
)
data class CustomAlbumMediaEntity(
    val albumId: Long,
    val mediaUri: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "hidden_albums")
data class HiddenAlbumEntity(
    @PrimaryKey val bucketId: String,
    val bucketName: String,
    val hiddenAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fileName: String,
    val storedPath: String,
    val originalName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val sizeBytes: Long,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "trash_items")
data class TrashItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val storedPath: String,
    val originalName: String,
    val originalUri: String,
    val mimeType: String,
    val isVideo: Boolean,
    val sizeBytes: Long,
    val deletedAtMs: Long = System.currentTimeMillis()
)
