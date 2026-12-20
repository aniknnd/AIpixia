package com.example.features.gallery

import android.app.Application
import android.content.IntentSender
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FolioApplication
import com.example.core.database.CustomAlbumEntity
import com.example.core.database.CustomAlbumMediaEntity
import com.example.core.database.FavoriteEntity
import com.example.core.database.HiddenAlbumEntity
import com.example.core.database.TrashItemEntity
import com.example.core.media.AlbumItem
import com.example.core.media.AlbumKind
import com.example.core.media.DuplicateGroup
import com.example.core.media.MediaDateGroup
import com.example.core.media.MediaFormatters
import com.example.core.media.MediaItem
import com.example.core.media.MediaType
import com.example.core.media.SortOrder
import com.example.core.media.StorageSummary
import com.example.core.permissions.MediaPermissionHelper
import com.example.core.permissions.MediaPermissionStatus
import com.example.core.settings.DefaultTab
import com.example.core.settings.FolioSettings
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class DuplicateScanState(
    val isScanning: Boolean = false,
    val progress: Float = 0f,
    val hasScanned: Boolean = false,
    val groups: List<DuplicateGroup> = emptyList(),
)

data class GalleryUiState(
    val permissionStatus: MediaPermissionStatus = MediaPermissionStatus.DENIED,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val searchQuery: String = "",
    val photosFilterFavoritesOnly: Boolean = false,
    val selectedUris: Set<Uri> = emptySet(),
    val allMedia: List<MediaItem> = emptyList(),
    val visiblePhotos: List<MediaItem> = emptyList(),
    val groupedPhotos: List<MediaDateGroup> = emptyList(),
    val visibleVideos: List<MediaItem> = emptyList(),
    val smartAlbums: List<AlbumItem> = emptyList(),
    val deviceAlbums: List<AlbumItem> = emptyList(),
    val customAlbums: List<AlbumItem> = emptyList(),
    val hiddenAlbums: List<HiddenAlbumEntity> = emptyList(),
    val trashItems: List<TrashItemEntity> = emptyList(),
    val storageSummary: StorageSummary = StorageSummary(0, 0, 0, 0, 0, emptyList(), emptyList()),
    val settings: FolioSettings = FolioSettings(),
    val cacheSizeBytes: Long = 0L,
    val message: String? = null,
)

class GalleryViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FolioApplication
    private val mediaRepo = app.mediaStoreRepository
    private val db = app.database
    private val settingsRepo = app.settingsRepository
    private val toolsEngine = app.toolsEngine

    private val _rawMedia = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _pickedMedia = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _permissionStatus = MutableStateFlow(MediaPermissionHelper.checkStatus(application))
    private val _isLoading = MutableStateFlow(false)
    private val _isRefreshing = MutableStateFlow(false)
    private val _searchQuery = MutableStateFlow("")
    private val _favoritesOnly = MutableStateFlow(false)
    private val _selectedUris = MutableStateFlow<Set<Uri>>(emptySet())
    private val _cacheSizeBytes = MutableStateFlow(0L)
    private val _snackbarMessage = MutableStateFlow<String?>(null)

    private val _duplicateState = MutableStateFlow(DuplicateScanState())
    val duplicateState: StateFlow<DuplicateScanState> = _duplicateState.asStateFlow()
    private var duplicateJob: Job? = null

    private val _albumMediaLinks = db.customAlbumDao().observeAllAlbumMedia()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _customAlbumEntities = db.customAlbumDao().observeAlbums()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<FolioSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FolioSettings())

    private val _initialSettings = MutableStateFlow<FolioSettings?>(null)
    val initialSettings: StateFlow<FolioSettings?> = _initialSettings.asStateFlow()

    private data class CoreInputs(
        val raw: List<MediaItem>,
        val picked: List<MediaItem>,
        val favUris: Set<String>,
        val hidden: List<HiddenAlbumEntity>,
        val settings: FolioSettings,
    )

    private val coreInputs = combine(
        _rawMedia,
        _pickedMedia,
        db.favoriteDao().observeAllUris(),
        db.hiddenAlbumDao().observeAll(),
        settingsRepo.settings,
    ) { raw, picked, favs, hidden, prefs ->
        CoreInputs(raw, picked, favs.toSet(), hidden, prefs)
    }

    private data class UiMeta(
        val permission: MediaPermissionStatus,
        val loading: Boolean,
        val refreshing: Boolean,
        val query: String,
        val favOnly: Boolean,
        val selected: Set<Uri>,
        val cacheBytes: Long,
        val msg: String?,
    )

    private val uiMeta = combine(
        _permissionStatus,
        _isLoading,
        _isRefreshing,
        _searchQuery,
        _favoritesOnly,
    ) { perm, loading, refreshing, q, favOnly ->
        listOf(perm, loading, refreshing, q, favOnly)
    }.combine(
        combine(_selectedUris, _cacheSizeBytes, _snackbarMessage) { sel, cache, msg ->
            Triple(sel, cache, msg)
        }
    ) { list, triple ->
        UiMeta(
            permission = list[0] as MediaPermissionStatus,
            loading = list[1] as Boolean,
            refreshing = list[2] as Boolean,
            query = list[3] as String,
            favOnly = list[4] as Boolean,
            selected = triple.first,
            cacheBytes = triple.second,
            msg = triple.third,
        )
    }

    val uiState: StateFlow<GalleryUiState> = combine(
        coreInputs,
        _customAlbumEntities,
        _albumMediaLinks,
        db.trashDao().observeAll(),
        uiMeta,
    ) { core, customAlbums, albumLinks, trash, meta ->
        val mergedByUri = LinkedHashMap<String, MediaItem>()
        for (m in core.picked) mergedByUri[m.uri.toString()] = m
        for (m in core.raw) mergedByUri[m.uri.toString()] = m

        val allMedia = mergedByUri.values.map { item ->
            item.copy(isFavorite = item.uri.toString() in core.favUris)
        }

        val hiddenIds = core.hidden.map { it.bucketId }.toSet()
        val unhiddenMedia = allMedia.filter { it.bucketId !in hiddenIds }

        val q = meta.query.trim()
        val filteredPhotos = unhiddenMedia
            .filter { !it.isVideo }
            .filter { !meta.favOnly || it.isFavorite }
            .filter { q.isEmpty() || it.displayName.contains(q, ignoreCase = true) || it.bucketName.contains(q, ignoreCase = true) }
        val sortedPhotos = MediaFormatters.sortMedia(filteredPhotos, core.settings.sortOrder)

        val filteredVideos = unhiddenMedia
            .filter { it.isVideo }
            .filter { q.isEmpty() || it.displayName.contains(q, ignoreCase = true) || it.bucketName.contains(q, ignoreCase = true) }
        val sortedVideos = MediaFormatters.sortMedia(filteredVideos, core.settings.sortOrder)

        val smartAlbums = buildList {
            val favs = allMedia.filter { it.isFavorite }
            add(AlbumItem("smart:favorites", "Favorites", AlbumKind.SMART, favs.size, favs.firstOrNull()?.uri))
            val recent = unhiddenMedia.sortedByDescending { it.timestampMs }.take(60)
            add(AlbumItem("smart:recent", "Recently Added", AlbumKind.SMART, recent.size, recent.firstOrNull()?.uri))
            val screenshots = unhiddenMedia.filter { it.isScreenshot }
            add(AlbumItem("smart:screenshots", "Screenshots", AlbumKind.SMART, screenshots.size, screenshots.firstOrNull()?.uri))
            val videos = unhiddenMedia.filter { it.isVideo }
            add(AlbumItem("smart:videos", "Videos", AlbumKind.SMART, videos.size, videos.firstOrNull()?.uri))
        }

        val deviceAlbums = allMedia
            .groupBy { it.bucketId }
            .map { (bucketId, list) ->
                val sorted = list.sortedByDescending { it.timestampMs }
                AlbumItem(
                    key = "device:$bucketId",
                    title = sorted.firstOrNull()?.bucketName ?: "Folder",
                    kind = AlbumKind.DEVICE,
                    mediaCount = sorted.size,
                    coverUri = sorted.firstOrNull()?.uri,
                    isHidden = bucketId in hiddenIds,
                    bucketId = bucketId,
                )
            }
            .filter { !it.isHidden }
            .sortedByDescending { it.mediaCount }

        val mediaByUriStr = allMedia.associateBy { it.uri.toString() }
        val linksByAlbum = albumLinks.groupBy { it.albumId }
        val customAlbumItems = customAlbums.map { entity ->
            val members = linksByAlbum[entity.id].orEmpty()
                .mapNotNull { mediaByUriStr[it.mediaUri] }
                .sortedByDescending { it.timestampMs }
            AlbumItem(
                key = "custom:${entity.id}",
                title = entity.name,
                kind = AlbumKind.CUSTOM,
                mediaCount = members.size,
                coverUri = members.firstOrNull()?.uri,
                customAlbumId = entity.id,
            )
        }

        GalleryUiState(
            permissionStatus = meta.permission,
            isLoading = meta.loading,
            isRefreshing = meta.refreshing,
            searchQuery = meta.query,
            photosFilterFavoritesOnly = meta.favOnly,
            selectedUris = meta.selected,
            allMedia = allMedia,
            visiblePhotos = sortedPhotos,
            groupedPhotos = MediaFormatters.groupByDate(sortedPhotos),
            visibleVideos = sortedVideos,
            smartAlbums = smartAlbums,
            deviceAlbums = deviceAlbums,
            customAlbums = customAlbumItems,
            hiddenAlbums = core.hidden,
            trashItems = trash,
            storageSummary = toolsEngine.calculateStorageSummary(allMedia),
            settings = core.settings,
            cacheSizeBytes = meta.cacheBytes,
            message = meta.msg,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GalleryUiState())

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { loaded ->
                if (_initialSettings.value == null) {
                    _initialSettings.value = loaded
                }
            }
        }
        refreshPermissionAndLoad()
        refreshCacheSize()
    }

    fun refreshPermissionAndLoad(isPullRefresh: Boolean = false) {
        val status = MediaPermissionHelper.checkStatus(getApplication())
        _permissionStatus.value = status
        if (!MediaPermissionHelper.canReadAnyMedia(status)) {
            _isRefreshing.value = false
            _isLoading.value = false
            return
        }
        viewModelScope.launch {
            if (isPullRefresh) _isRefreshing.value = true else _isLoading.value = true
            val loaded = mediaRepo.loadAllMedia()
            _rawMedia.value = loaded
            _isLoading.value = false
            _isRefreshing.value = false
        }
    }

    fun onPickedMediaUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val newItems = uris.mapNotNull { mediaRepo.mediaItemFromUri(it) }
            val existing = _pickedMedia.value.associateBy { it.uri.toString() }.toMutableMap()
            newItems.forEach { existing[it.uri.toString()] = it }
            _pickedMedia.value = existing.values.toList()
            showMessage("Added ${newItems.size} item${if (newItems.size == 1) "" else "s"} to Alpixia.")
        }
    }

    fun mediaForScope(scopeKey: String): List<MediaItem> {
        val state = uiState.value
        return when {
            scopeKey == "all" -> MediaFormatters.sortMedia(state.allMedia, state.settings.sortOrder)
            scopeKey == "photos" -> state.visiblePhotos
            scopeKey == "videos" -> state.visibleVideos
            scopeKey == "large" -> state.allMedia.sortedByDescending { it.sizeBytes }
            scopeKey.startsWith("smart:") || scopeKey.startsWith("device:") || scopeKey.startsWith("custom:") ->
                mediaForAlbum(scopeKey)
            else -> state.visiblePhotos
        }
    }

    fun mediaForAlbum(albumKey: String): List<MediaItem> {
        val state = uiState.value
        val order = state.settings.sortOrder
        return when {
            albumKey == "smart:favorites" -> MediaFormatters.sortMedia(state.allMedia.filter { it.isFavorite }, order)
            albumKey == "smart:recent" -> state.allMedia.sortedByDescending { it.timestampMs }.take(60)
            albumKey == "smart:screenshots" -> MediaFormatters.sortMedia(state.allMedia.filter { it.isScreenshot }, order)
            albumKey == "smart:videos" -> MediaFormatters.sortMedia(state.allMedia.filter { it.isVideo }, order)
            albumKey.startsWith("device:") -> {
                val bucketId = albumKey.removePrefix("device:")
                MediaFormatters.sortMedia(state.allMedia.filter { it.bucketId == bucketId }, order)
            }
            albumKey.startsWith("custom:") -> {
                val id = albumKey.removePrefix("custom:").toLongOrNull() ?: return emptyList()
                val memberUris = _albumMediaLinks.value.filter { it.albumId == id }.map { it.mediaUri }.toSet()
                MediaFormatters.sortMedia(state.allMedia.filter { it.uri.toString() in memberUris }, order)
            }
            else -> emptyList()
        }
    }

    fun findAlbum(albumKey: String): AlbumItem? {
        val s = uiState.value
        return (s.smartAlbums + s.deviceAlbums + s.customAlbums).find { it.key == albumKey }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleFavoritesFilter() {
        _favoritesOnly.value = !_favoritesOnly.value
    }

    fun toggleSelection(uri: Uri) {
        val current = _selectedUris.value.toMutableSet()
        if (!current.add(uri)) current.remove(uri)
        _selectedUris.value = current
    }

    fun selectAll(uris: Collection<Uri>) {
        _selectedUris.value = uris.toSet()
    }

    fun clearSelection() {
        _selectedUris.value = emptySet()
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch {
            val uriStr = item.uri.toString()
            if (item.isFavorite) {
                db.favoriteDao().delete(uriStr)
            } else {
                db.favoriteDao().insert(FavoriteEntity(uriStr))
            }
        }
    }

    fun favoriteSelected(favorite: Boolean) {
        val uris = _selectedUris.value.toList()
        viewModelScope.launch {
            for (uri in uris) {
                if (favorite) db.favoriteDao().insert(FavoriteEntity(uri.toString()))
                else db.favoriteDao().delete(uri.toString())
            }
            clearSelection()
            showMessage(if (favorite) "Added to Favorites." else "Removed from Favorites.")
        }
    }

    // Albums CRUD
    fun createCustomAlbum(name: String, initialUris: List<Uri> = emptyList()) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val albumId = db.customAlbumDao().insertAlbum(CustomAlbumEntity(name = trimmed))
            for (uri in initialUris) {
                db.customAlbumDao().addMedia(CustomAlbumMediaEntity(albumId, uri.toString()))
            }
            clearSelection()
            showMessage("Created album \"$trimmed\".")
        }
    }

    fun renameCustomAlbum(albumId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            db.customAlbumDao().renameAlbum(albumId, trimmed)
            showMessage("Album renamed to \"$trimmed\".")
        }
    }

    fun deleteCustomAlbum(albumId: Long) {
        viewModelScope.launch {
            db.customAlbumDao().clearAlbumMedia(albumId)
            db.customAlbumDao().deleteAlbum(albumId)
            showMessage("Virtual album removed. Original media was kept safe.")
        }
    }

    fun addMediaToCustomAlbum(albumId: Long, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            for (uri in uris) {
                db.customAlbumDao().addMedia(CustomAlbumMediaEntity(albumId, uri.toString()))
            }
            clearSelection()
            showMessage("Added ${uris.size} item${if (uris.size == 1) "" else "s"} to album.")
        }
    }

    fun removeMediaFromCustomAlbum(albumId: Long, uri: Uri) {
        viewModelScope.launch {
            db.customAlbumDao().removeMedia(albumId, uri.toString())
            showMessage("Removed from album. Original file remains in Gallery.")
        }
    }

    fun hideDeviceAlbum(bucketId: String, bucketName: String) {
        viewModelScope.launch {
            db.hiddenAlbumDao().hide(HiddenAlbumEntity(bucketId, bucketName))
            showMessage("\"$bucketName\" hidden from main gallery.")
        }
    }

    fun unhideDeviceAlbum(bucketId: String) {
        viewModelScope.launch {
            db.hiddenAlbumDao().unhide(bucketId)
            showMessage("Album restored to main gallery.")
        }
    }

    // Recycle bin & deletion (staged until Android confirms RESULT_OK!)
    private var pendingTrashBatch: List<Pair<File, TrashItemEntity>> = emptyList()

    fun prepareDeleteRequest(uris: List<Uri>): IntentSender? =
        mediaRepo.createTrashRequestSender(uris) ?: mediaRepo.createDeleteRequestSender(uris)

    fun archiveToAppTrashAndDelete(items: List<MediaItem>, onRequestIntentSender: (IntentSender?) -> Unit) {
        viewModelScope.launch {
            discardPendingTrash()
            val staged = mutableListOf<Pair<File, TrashItemEntity>>()
            for (item in items) {
                val backupFile = mediaRepo.copyToAppTrashFile(item)
                if (backupFile != null) {
                    staged.add(
                        backupFile to TrashItemEntity(
                            storedPath = backupFile.absolutePath,
                            originalName = item.displayName,
                            originalUri = item.uri.toString(),
                            mimeType = item.mimeType,
                            isVideo = item.isVideo,
                            sizeBytes = backupFile.length(),
                        )
                    )
                }
            }
            val sender = prepareDeleteRequest(items.map { it.uri })
            if (sender != null) {
                pendingTrashBatch = staged
                onRequestIntentSender(sender)
            } else {
                val count = mediaRepo.deleteDirectLegacy(items.map { it.uri })
                if (count > 0) {
                    staged.forEach { (_, entity) -> db.trashDao().insert(entity) }
                    pruneDeletedDuplicates(items.map { it.uri }.toSet())
                    showMessage("Deleted $count item(s). Recovery copies saved in Recently Deleted.")
                } else {
                    staged.forEach { (file, _) -> file.delete() }
                    showMessage("Android denied deletion permission for selected item(s).")
                }
                refreshPermissionAndLoad()
            }
        }
    }

    fun commitPendingTrash(deletedUris: Set<Uri> = emptySet()) {
        val batch = pendingTrashBatch
        pendingTrashBatch = emptyList()
        if (batch.isEmpty() && deletedUris.isEmpty()) return
        viewModelScope.launch {
            val committedUris = deletedUris.toMutableSet()
            batch.forEach { (_, entity) ->
                db.trashDao().insert(entity)
                committedUris.add(Uri.parse(entity.originalUri))
            }
            if (committedUris.isNotEmpty()) {
                pruneDeletedDuplicates(committedUris)
            }
            refreshPermissionAndLoad()
        }
    }

    fun discardPendingTrash() {
        val batch = pendingTrashBatch
        pendingTrashBatch = emptyList()
        if (batch.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            batch.forEach { (file, _) -> file.delete() }
        }
    }

    private fun pruneDeletedDuplicates(deletedUris: Set<Uri>) {
        if (deletedUris.isEmpty() || _duplicateState.value.groups.isEmpty()) return
        val remaining = _duplicateState.value.groups.mapNotNull { group ->
            val kept = group.items.filterNot { it.uri in deletedUris }
            if (kept.size >= 2) group.copy(items = kept) else null
        }
        _duplicateState.value = _duplicateState.value.copy(groups = remaining)
    }

    fun restoreTrashItem(item: TrashItemEntity) {
        viewModelScope.launch {
            val file = File(item.storedPath)
            if (!file.exists()) {
                db.trashDao().deleteById(item.id)
                showMessage("Recovery copy no longer exists.")
                return@launch
            }
            val res = if (item.isVideo) {
                mediaRepo.copyFileToVideoGallery(file, item.originalName, item.mimeType, "Alpixia/Restored")
            } else {
                mediaRepo.saveImageToGallery(item.originalName, item.mimeType, "Alpixia/Restored") { out ->
                    file.inputStream().use { it.copyTo(out) }
                }
            }
            if (res.isSuccess) {
                file.delete()
                db.trashDao().deleteById(item.id)
                refreshPermissionAndLoad()
                showMessage("Restored \"${item.originalName}\" to Gallery.")
            } else {
                showMessage("Could not restore file: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun deleteTrashItemPermanently(item: TrashItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            File(item.storedPath).delete()
            db.trashDao().deleteById(item.id)
            withContext(Dispatchers.Main) { showMessage("Permanently removed from Recently Deleted.") }
        }
    }

    fun emptyAppTrash() {
        viewModelScope.launch(Dispatchers.IO) {
            uiState.value.trashItems.forEach { File(it.storedPath).delete() }
            db.trashDao().clearAll()
            withContext(Dispatchers.Main) { showMessage("Recently Deleted emptied.") }
        }
    }

    // Duplicate Finder
    fun startDuplicateScan() {
        duplicateJob?.cancel()
        duplicateJob = viewModelScope.launch {
            _duplicateState.value = DuplicateScanState(isScanning = true, progress = 0f, hasScanned = false)
            val groups = toolsEngine.findDuplicates(uiState.value.allMedia) { p ->
                _duplicateState.value = _duplicateState.value.copy(progress = p)
            }
            _duplicateState.value = DuplicateScanState(
                isScanning = false,
                progress = 1f,
                hasScanned = true,
                groups = groups
            )
        }
    }

    fun cancelDuplicateScan() {
        duplicateJob?.cancel()
        _duplicateState.value = _duplicateState.value.copy(isScanning = false)
    }

    // Settings
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    fun setGridColumns(columns: Int) = viewModelScope.launch { settingsRepo.setGridColumns(columns) }
    fun setCompactThumbnails(compact: Boolean) = viewModelScope.launch { settingsRepo.setCompactThumbnails(compact) }
    fun setSortOrder(order: SortOrder) = viewModelScope.launch { settingsRepo.setSortOrder(order) }
    fun setDefaultTab(tab: DefaultTab) = viewModelScope.launch { settingsRepo.setDefaultTab(tab) }
    fun setShowVideoBadges(show: Boolean) = viewModelScope.launch { settingsRepo.setShowVideoBadges(show) }
    fun setBiometricEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setBiometricEnabled(enabled) }
    fun setHideVaultPreview(hide: Boolean) = viewModelScope.launch { settingsRepo.setHideVaultPreview(hide) }

    fun refreshCacheSize() {
        viewModelScope.launch {
            _cacheSizeBytes.value = toolsEngine.getCacheSizeBytes()
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            toolsEngine.clearCaches()
            refreshCacheSize()
            showMessage("Thumbnail cache cleared.")
        }
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun consumeMessage() {
        _snackbarMessage.value = null
    }
}
