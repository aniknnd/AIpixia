package com.example.features.gallery

import android.app.Activity
import android.content.IntentSender
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ads.AdBannerSlot
import com.example.core.ads.AdPlacement
import com.example.core.ads.AdService
import com.example.core.media.SortOrder
import com.example.core.permissions.MediaPermissionHelper
import com.example.core.permissions.MediaPermissionStatus
import com.example.core.storage.MediaShareHelper
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MediaThumbnailTile
import com.example.ui.components.PermissionHeroCard
import com.example.ui.components.PrismGlassCard
import com.example.ui.components.PrismGradientButton
import com.example.ui.components.PrismGradients
import com.example.ui.components.PrismIconPill
import com.example.ui.components.PrismWordmark
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PrismAqua
import com.example.ui.theme.PrismBerry
import com.example.ui.theme.PrismCoral
import com.example.ui.theme.PrismGold
import com.example.ui.theme.PrismViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotosScreen(
    uiState: GalleryUiState,
    viewModel: GalleryViewModel,
    adService: AdService,
    onOpenViewer: (Uri, String) -> Unit,
    onOpenVideos: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    var showSearch by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showAddToAlbumSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var newAlbumName by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionAndLoad()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 40)
    ) { uris ->
        viewModel.onPickedMediaUris(uris)
    }

    val deleteSenderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            viewModel.commitPendingTrash(uiState.selectedUris)
            viewModel.clearSelection()
            viewModel.showMessage("Moved selected media to Trash.")
        } else {
            viewModel.discardPendingTrash()
        }
    }

    val selectionMode = uiState.selectedUris.isNotEmpty()
    val columns = uiState.settings.gridColumns.coerceIn(2, 5)
    val gap = if (uiState.settings.compactThumbnails) 3.dp else 6.dp
    val accentCycle = remember { listOf(PrismCoral, PrismViolet, PrismAqua, PrismGold, PrismBerry) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        if (selectionMode) {
            TopAppBar(
                title = {
                    Text(
                        "${uiState.selectedUris.size} selected",
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.clearSelection() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel selection")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.favoriteSelected(true) }) {
                        Icon(Icons.Filled.FavoriteBorder, contentDescription = "Favorite selected")
                    }
                    IconButton(onClick = { showAddToAlbumSheet = true }) {
                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = "Add to album")
                    }
                    IconButton(onClick = {
                        MediaShareHelper.shareMultiple(context, uiState.selectedUris.toList())
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = "Share selected")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Delete selected",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
                )
            )
        } else {
            // Bold Editorial Prism Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PrismWordmark(
                    title = "Alpixia",
                    accentBrush = PrismGradients.sunsetCoral,
                    subtitle = "${uiState.allMedia.count { !it.isVideo }} photos • ${uiState.allMedia.count { it.isVideo }} videos"
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PrismIconPill(
                        icon = if (showSearch) Icons.Filled.Close else Icons.Outlined.Search,
                        contentDescription = "Search photos",
                        activeBrush = if (showSearch) PrismGradients.sunsetCoral else null,
                        onClick = {
                            showSearch = !showSearch
                            if (!showSearch) viewModel.updateSearchQuery("")
                        },
                        modifier = Modifier.testTag("photos_search_button")
                    )
                    PrismIconPill(
                        icon = Icons.Filled.GridView,
                        contentDescription = "Change grid columns",
                        onClick = {
                            val next = when (columns) {
                                2 -> 3
                                3 -> 4
                                4 -> 5
                                else -> 2
                            }
                            viewModel.setGridColumns(next)
                        },
                        modifier = Modifier.testTag("photos_columns_button")
                    )
                    Box {
                        PrismIconPill(
                            icon = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Sort photos",
                            onClick = { showSortMenu = true },
                            modifier = Modifier.testTag("photos_sort_button")
                        )
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            order.label,
                                            fontWeight = if (order == uiState.settings.sortOrder) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (order == uiState.settings.sortOrder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        viewModel.setSortOrder(order)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = showSearch && !selectionMode) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = { viewModel.updateSearchQuery(it) },
                placeholder = { Text("Search filenames or folders…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = PrismCoral) },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = if (isDark) Color(0xCC1D1736) else Color.White,
                    unfocusedContainerColor = if (isDark) Color(0x991A1530) else Color.White,
                    focusedBorderColor = PrismCoral,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("photos_search_input")
            )
        }

        // Colorful gradient filter pills
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ColorfulFilterPill(
                    label = "All Moments",
                    selected = !uiState.photosFilterFavoritesOnly,
                    brush = PrismGradients.sunsetCoral,
                    onClick = { if (uiState.photosFilterFavoritesOnly) viewModel.toggleFavoritesFilter() },
                    modifier = Modifier.testTag("filter_all_photos")
                )
            }
            item {
                ColorfulFilterPill(
                    label = "Favorites",
                    icon = if (uiState.photosFilterFavoritesOnly) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    selected = uiState.photosFilterFavoritesOnly,
                    brush = PrismGradients.berryRose,
                    onClick = { viewModel.toggleFavoritesFilter() },
                    modifier = Modifier.testTag("filter_favorites")
                )
            }
            item {
                ColorfulFilterPill(
                    label = "Videos",
                    icon = Icons.Filled.VideoLibrary,
                    selected = false,
                    brush = PrismGradients.aquaPulse,
                    onClick = onOpenVideos,
                    modifier = Modifier.testTag("open_videos_chip")
                )
            }
            item {
                ColorfulFilterPill(
                    label = "Pick Media",
                    icon = Icons.Outlined.AddPhotoAlternate,
                    selected = false,
                    brush = PrismGradients.velvetViolet,
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    }
                )
            }
        }

        if (uiState.isLoading) {
            LinearProgressIndicator(
                color = PrismCoral,
                trackColor = PrismViolet.copy(alpha = 0.2f),
                modifier = Modifier.fillMaxWidth()
            )
        }

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { viewModel.refreshPermissionAndLoad(isPullRefresh = true) },
            modifier = Modifier.weight(1f)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 112.dp),
            ) {
                if (uiState.permissionStatus != MediaPermissionStatus.GRANTED) {
                    item(key = "permission_banner") {
                        PermissionHeroCard(
                            title = if (uiState.permissionStatus == MediaPermissionStatus.LIMITED) {
                                "Limited Media Access"
                            } else {
                                "Your Vibrant Archive"
                            },
                            subtitle = if (uiState.permissionStatus == MediaPermissionStatus.LIMITED) {
                                "Alpixia sees only selected photos. Allow full access to unlock date grouping, smart albums, duplicate scanning, and storage charts."
                            } else {
                                "Grant media access to explore your library offline, or open specific memories using the zero-permission System Photo Picker."
                            },
                            isLimited = uiState.permissionStatus == MediaPermissionStatus.LIMITED,
                            onGrantClick = {
                                permissionLauncher.launch(MediaPermissionHelper.requiredPermissions())
                            },
                            onPickPhotosClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            }
                        )
                    }
                }

                // Colorful Quick Stats Bento Strip when media exists
                if (uiState.allMedia.isNotEmpty() && !selectionMode && uiState.searchQuery.isBlank()) {
                    item(key = "quick_bento_strip") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MiniStatPill(
                                label = "Photos",
                                value = uiState.allMedia.count { !it.isVideo }.toString(),
                                brush = PrismGradients.sunsetCoral,
                                modifier = Modifier.weight(1f)
                            )
                            MiniStatPill(
                                label = "Favorites",
                                value = uiState.allMedia.count { it.isFavorite }.toString(),
                                brush = PrismGradients.velvetViolet,
                                onClick = { viewModel.toggleFavoritesFilter() },
                                modifier = Modifier.weight(1f)
                            )
                            MiniStatPill(
                                label = "Videos",
                                value = uiState.allMedia.count { it.isVideo }.toString(),
                                brush = PrismGradients.aquaPulse,
                                onClick = onOpenVideos,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (uiState.groupedPhotos.isEmpty() && !uiState.isLoading) {
                    item(key = "empty_photos") {
                        EmptyStateView(
                            icon = Icons.Filled.PhotoLibrary,
                            title = if (uiState.searchQuery.isNotBlank()) "No matching photos"
                            else if (uiState.photosFilterFavoritesOnly) "No favorites yet"
                            else "Ready for your photos",
                            description = if (uiState.searchQuery.isNotBlank()) {
                                "Try another filename or folder."
                            } else if (uiState.photosFilterFavoritesOnly) {
                                "Tap the heart in the viewer to collect your best moments."
                            } else {
                                "Allow device access or pick photos directly to begin browsing and editing."
                            },
                            actionLabel = "Pick Photos",
                            accentBrush = PrismGradients.sunsetCoral,
                            onAction = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            }
                        )
                    }
                } else {
                    uiState.groupedPhotos.forEachIndexed { gIdx, group ->
                        val accent = accentCycle[gIdx % accentCycle.size]
                        item(key = "header_${group.label}") {
                            SectionHeader(
                                title = group.label,
                                subtitle = "${group.items.size} ${if (group.items.size == 1) "photo" else "photos"}",
                                accentColor = accent,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        val rows = group.items.chunked(columns)
                        items(
                            items = rows.withIndex().toList(),
                            key = { (idx, row) -> "row_${group.label}_${idx}_${row.first().id}" }
                        ) { (_, rowItems) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = if (uiState.settings.compactThumbnails) 6.dp else 12.dp)
                                    .padding(bottom = gap),
                                horizontalArrangement = Arrangement.spacedBy(gap)
                            ) {
                                rowItems.forEach { item ->
                                    MediaThumbnailTile(
                                        item = item,
                                        isSelected = item.uri in uiState.selectedUris,
                                        selectionMode = selectionMode,
                                        showDurationBadge = uiState.settings.showVideoDurationBadges,
                                        compactCorners = uiState.settings.compactThumbnails,
                                        onClick = {
                                            if (selectionMode) viewModel.toggleSelection(item.uri)
                                            else onOpenViewer(item.uri, "photos")
                                        },
                                        onLongClick = { viewModel.toggleSelection(item.uri) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(columns - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                item(key = "ad_slot") {
                    AdBannerSlot(adService = adService, placement = AdPlacement.GALLERY_FOOTER)
                }
            }
        }
    }

    if (showAddToAlbumSheet) {
        ModalBottomSheet(onDismissRequest = { showAddToAlbumSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Add to Album", style = MaterialTheme.typography.headlineSmall)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newAlbumName,
                        onValueChange = { newAlbumName = it },
                        placeholder = { Text("New album name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    PrismGradientButton(
                        text = "Create",
                        brush = PrismGradients.velvetViolet,
                        onClick = {
                            if (newAlbumName.isNotBlank()) {
                                viewModel.createCustomAlbum(newAlbumName, uiState.selectedUris.toList())
                                newAlbumName = ""
                                showAddToAlbumSheet = false
                            }
                        }
                    )
                }
                uiState.customAlbums.forEach { album ->
                    val id = album.customAlbumId ?: return@forEach
                    PrismGlassCard(
                        shape = RoundedCornerShape(16.dp),
                        onClick = {
                            viewModel.addMediaToCustomAlbum(id, uiState.selectedUris.toList())
                            showAddToAlbumSheet = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(album.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${album.mediaCount} items",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        val selectedItems = uiState.allMedia.filter { it.uri in uiState.selectedUris }
        ConfirmActionDialog(
            title = "Move ${selectedItems.size} items to Trash?",
            message = "A recovery copy will be kept in Alpixia's Recently Deleted before Android confirms deletion.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                viewModel.archiveToAppTrashAndDelete(selectedItems) { sender: IntentSender? ->
                    if (sender != null) {
                        deleteSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
                    }
                }
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun ColorfulFilterPill(
    label: String,
    selected: Boolean,
    brush: Brush,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .then(
                if (selected) Modifier.background(brush)
                else Modifier
                    .background(if (isDark) Color(0x99201A3B) else Color(0xE6FFFFFF))
                    .border(
                        1.dp,
                        if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFFE0D6F2),
                        shape
                    )
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MiniStatPill(
    label: String,
    value: String,
    brush: Brush,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(brush)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.88f),
            )
        }
    }
}
