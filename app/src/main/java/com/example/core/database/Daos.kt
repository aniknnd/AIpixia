package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query("SELECT mediaUri FROM favorites")
    fun observeAllUris(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaUri = :uri")
    suspend fun delete(uri: String)
}

@Dao
interface CustomAlbumDao {
    @Query("SELECT * FROM custom_albums ORDER BY createdAtMs DESC")
    fun observeAlbums(): Flow<List<CustomAlbumEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAlbum(album: CustomAlbumEntity): Long

    @Query("UPDATE custom_albums SET name = :newName WHERE id = :albumId")
    suspend fun renameAlbum(albumId: Long, newName: String)

    @Query("DELETE FROM custom_albums WHERE id = :albumId")
    suspend fun deleteAlbum(albumId: Long)

    @Query("SELECT * FROM custom_album_media")
    fun observeAllAlbumMedia(): Flow<List<CustomAlbumMediaEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMedia(entity: CustomAlbumMediaEntity)

    @Query("DELETE FROM custom_album_media WHERE albumId = :albumId AND mediaUri = :mediaUri")
    suspend fun removeMedia(albumId: Long, mediaUri: String)

    @Query("DELETE FROM custom_album_media WHERE albumId = :albumId")
    suspend fun clearAlbumMedia(albumId: Long)
}

@Dao
interface HiddenAlbumDao {
    @Query("SELECT * FROM hidden_albums ORDER BY bucketName ASC")
    fun observeAll(): Flow<List<HiddenAlbumEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun hide(entity: HiddenAlbumEntity)

    @Query("DELETE FROM hidden_albums WHERE bucketId = :bucketId")
    suspend fun unhide(bucketId: String)
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_items ORDER BY addedAtMs DESC")
    fun observeAll(): Flow<List<VaultItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: VaultItemEntity): Long

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface TrashDao {
    @Query("SELECT * FROM trash_items ORDER BY deletedAtMs DESC")
    fun observeAll(): Flow<List<TrashItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: TrashItemEntity): Long

    @Query("DELETE FROM trash_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM trash_items")
    suspend fun clearAll()
}
