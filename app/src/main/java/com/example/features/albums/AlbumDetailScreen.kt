package com.example.features.albums

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.media.AlbumKind
import com.example.features.gallery.GalleryUiState
import com.example.features.gallery.GalleryViewModel
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MediaThumbnailTile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    albumKey: String,
    uiState: GalleryUiState,
    viewModel: GalleryViewModel,
    onBack: () -> Unit,
    onOpenViewer: (Uri, String) -> Unit,
) {
    val album = viewModel.findAlbum(albumKey)
    val media = remember(uiState.allMedia, uiState.customAlbums, uiState.settings.sortOrder, albumKey) {
        viewModel.mediaForAlbum(albumKey)
    }

    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteAlbumConfirm by remember { mutableStateOf(false) }
    var renameText by remember(album?.title) { mutableStateOf(album?.title ?: "") }

    val selectionMode = uiState.selectedUris.isNotEmpty()
    val columns = uiState.settings.gridColumns.coerceIn(2, 5)
    val gap = 4.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .background(Color.Transparent)
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        if (selectionMode) "${uiState.selectedUris.size} selected"
                        else album?.title ?: "Album",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (!selectionMode && album != null) {
                        val kindLabel = when (album.kind) {
                            AlbumKind.CUSTOM -> "Virtual album • Originals stay safe"
                            AlbumKind.SMART -> "Smart collection"
                            AlbumKind.DEVICE -> "Device folder"
                        }
                        Text(
                            "$kindLabel • ${media.size} items",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            navigationIcon = {
                IconButton(onClick = { if (selectionMode) viewModel.clearSelection() else onBack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                if (selectionMode && album?.kind == AlbumKind.CUSTOM && album.customAlbumId != null) {
                    IconButton(onClick = {
                        uiState.selectedUris.forEach { uri ->
                            viewModel.removeMediaFromCustomAlbum(album.customAlbumId, uri)
                        }
                        viewModel.clearSelection()
                    }) {
                        Icon(Icons.Filled.RemoveCircleOutline, contentDescription = "Remove from album")
                    }
                } else if (album != null && album.kind != AlbumKind.SMART) {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Album options")
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        if (album.kind == AlbumKind.CUSTOM) {
                            DropdownMenuItem(
                                text = { Text("Rename Album") },
                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    showRenameDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Virtual Album") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    showDeleteAlbumConfirm = true
                                }
                            )
                        }
                        if (album.kind == AlbumKind.DEVICE && album.bucketId != null) {
                            DropdownMenuItem(
                                text = { Text("Hide from Main Gallery") },
                                leadingIcon = { Icon(Icons.Outlined.VisibilityOff, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    viewModel.hideDeviceAlbum(album.bucketId, album.title)
                                    onBack()
                                }
                            )
                        }
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        )

        if (media.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.Collections,
                title = "This album is empty",
                description = if (album?.kind == AlbumKind.CUSTOM) {
                    "Long-press items in Photos to add them to this virtual album."
                } else {
                    "No items match this collection yet."
                },
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                items(media.chunked(columns)) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                                    else onOpenViewer(item.uri, albumKey)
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
    }

    if (showRenameDialog && album?.customAlbumId != null) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Album") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameCustomAlbum(album.customAlbumId, renameText)
                        showRenameDialog = false
                    },
                    enabled = renameText.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteAlbumConfirm && album?.customAlbumId != null) {
        ConfirmActionDialog(
            title = "Delete virtual album?",
            message = "Only the album grouping \"${album.title}\" will be removed. All original photos and videos remain completely safe in your Gallery.",
            confirmLabel = "Delete Album",
            isDestructive = true,
            onConfirm = {
                showDeleteAlbumConfirm = false
                viewModel.deleteCustomAlbum(album.customAlbumId)
                onBack()
            },
            onDismiss = { showDeleteAlbumConfirm = false }
        )
    }
}
