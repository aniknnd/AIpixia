package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        CustomAlbumEntity::class,
        CustomAlbumMediaEntity::class,
        HiddenAlbumEntity::class,
        VaultItemEntity::class,
        TrashItemEntity::class,
    ],
    version = 1,
    exportSchema = false
)
abstract class FolioDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun customAlbumDao(): CustomAlbumDao
    abstract fun hiddenAlbumDao(): HiddenAlbumDao
    abstract fun vaultDao(): VaultDao
    abstract fun trashDao(): TrashDao

    companion object {
        @Volatile
        private var INSTANCE: FolioDatabase? = null

        fun getInstance(context: Context): FolioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FolioDatabase::class.java,
                    "folio_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
