package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.core.ads.AdService
import com.example.core.ads.NoOpAdService
import com.example.core.database.FolioDatabase
import com.example.core.media.MediaStoreRepository
import com.example.core.security.VaultRepository
import com.example.core.settings.AppSettingsRepository
import com.example.core.storage.MediaToolsEngine

class FolioApplication : Application(), ImageLoaderFactory {

    lateinit var database: FolioDatabase
        private set
    lateinit var settingsRepository: AppSettingsRepository
        private set
    lateinit var mediaStoreRepository: MediaStoreRepository
        private set
    lateinit var vaultRepository: VaultRepository
        private set
    lateinit var toolsEngine: MediaToolsEngine
        private set
    lateinit var adService: AdService
        private set

    override fun onCreate() {
        super.onCreate()
        database = FolioDatabase.getInstance(this)
        settingsRepository = AppSettingsRepository(this)
        mediaStoreRepository = MediaStoreRepository(this)
        vaultRepository = VaultRepository(this, database.vaultDao(), mediaStoreRepository)
        toolsEngine = MediaToolsEngine(this)
        adService = NoOpAdService()
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.22)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("folio_image_cache"))
                    .maxSizeBytes(180L * 1024L * 1024L)
                    .build()
            }
            .crossfade(160)
            .build()
    }
}
