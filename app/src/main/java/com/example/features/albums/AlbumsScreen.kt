package com.example.features.albums

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.ads.AdBannerSlot
import com.example.core.ads.AdPlacement
import com.example.core.ads.AdService
import com.example.core.media.AlbumItem
import com.example.features.gallery.GalleryUiState
import com.example.features.gallery.GalleryViewModel
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PrismGlassCard
import com.example.ui.components.PrismGradientButton
import com.example.ui.components.PrismGradients
import com.example.ui.components.PrismWordmark
import com.example.ui.components.SectionHeader
import com.example.ui.theme.PrismAqua
import com.example.ui.theme.PrismBerry
import com.example.ui.theme.PrismCoral
import com.example.ui.theme.PrismGold
import com.example.ui.theme.PrismOrchid
import com.example.ui.theme.PrismViolet

@Composable
fun AlbumsScreen(
    uiState: GalleryUiState,
    viewModel: GalleryViewModel,
    adService: AdService,
    onOpenAlbum: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var newAlbumName by remember { mutableStateOf("") }
    var showHiddenSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        // Editorial Prism Header with inline Gradient Create Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PrismWordmark(
                title = "Albums",
                accentBrush = PrismGradients.velvetViolet,
                subtitle = "${uiState.customAlbums.size} virtual • ${uiState.deviceAlbums.size} device"
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (uiState.hiddenAlbums.isNotEmpty()) {
                    PrismGlassCard(
                        shape = RoundedCornerShape(50),
                        onClick = { showHiddenSheet = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${uiState.hiddenAlbums.size}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                PrismGradientButton(
                    text = "New",
                    leadingIcon = Icons.Filled.Add,
                    brush = PrismGradients.velvetViolet,
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("create_album_fab")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp)
        ) {
            // Vibrant Bento Smart Collections (staggered height!)
            item(key = "smart_header") {
                SectionHeader(
                    title = "Smart Collections",
                    subtitle = "Auto-curated in real time",
                    accentColor = PrismViolet
                )
            }
            item(key = "smart_bento") {
                val favs = uiState.smartAlbums.find { it.key == "smart:favorites" }
                val recent = uiState.smartAlbums.find { it.key == "smart:recent" }
                val shots = uiState.smartAlbums.find { it.key == "smart:screenshots" }
                val videos = uiState.smartAlbums.find { it.key == "smart:videos" }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (favs != null) {
                            BentoSmartTile(
                                album = favs,
                                icon = Icons.Filled.Favorite,
                                gradient = listOf(PrismBerry, PrismCoral),
                                heightDp = 152,
                                onClick = { onOpenAlbum(favs.key) }
                            )
                        }
                        if (shots != null) {
                            BentoSmartTile(
                                album = shots,
                                icon = Icons.Filled.Screenshot,
                                gradient = listOf(PrismViolet, PrismOrchid),
                                heightDp = 104,
                                onClick = { onOpenAlbum(shots.key) }
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (recent != null) {
                            BentoSmartTile(
                                album = recent,
                                icon = Icons.Filled.History,
                                gradient = listOf(PrismGold, PrismCoral),
                                heightDp = 104,
                                onClick = { onOpenAlbum(recent.key) }
                            )
                        }
                        if (videos != null) {
                            BentoSmartTile(
                                album = videos,
                                icon = Icons.Filled.VideoLibrary,
                                gradient = listOf(PrismAqua, Color(0xFF38B6FF)),
                                heightDp = 152,
                                onClick = { onOpenAlbum(videos.key) }
                            )
                        }
                    }
                }
            }

            // Custom Virtual Albums
            item(key = "custom_header") {
                Spacer(Modifier.height(12.dp))
                SectionHeader(
                    title = "Custom Virtual Albums",
                    subtitle = "Organize freely — originals stay safe",
                    accentColor = PrismCoral
                )
            }
            if (uiState.customAlbums.isEmpty()) {
                item(key = "custom_empty") {
                    PrismGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        borderColors = listOf(PrismViolet.copy(alpha = 0.45f), PrismOrchid.copy(alpha = 0.2f)),
                        onClick = { showCreateDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(PrismGradients.velvetViolet),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Create your first virtual album", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Collect trips, moods, or projects without duplicating files.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                items(uiState.customAlbums.chunked(2), key = { "custom_${it.first().key}" }) { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { album ->
                            AlbumGridCard(
                                album = album,
                                badge = "Virtual",
                                badgeBrush = PrismGradients.velvetViolet,
                                onClick = { onOpenAlbum(album.key) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            // Device Folders
            item(key = "device_header") {
                Spacer(Modifier.height(12.dp))
                SectionHeader(
                    title = "Device Folders",
                    subtitle = "${uiState.deviceAlbums.size} physical directories",
                    accentColor = PrismAqua
                )
            }
            if (uiState.deviceAlbums.isEmpty()) {
                item(key = "device_empty") {
                    EmptyStateView(
                        icon = Icons.Filled.Collections,
                        title = "No device folders yet",
                        description = "Allow media access in Photos to discover your Camera, Downloads, and Screenshots folders.",
                        accentBrush = PrismGradients.aquaPulse
                    )
                }
            } else {
                items(uiState.deviceAlbums.chunked(2), key = { "device_${it.first().key}" }) { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { album ->
                            AlbumGridCard(
                                album = album,
                                badge = "Folder",
                                badgeBrush = PrismGradients.aquaPulse,
                                onClick = { onOpenAlbum(album.key) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            item(key = "albums_ad_slot") {
                AdBannerSlot(adService = adService, placement = AdPlacement.ALBUMS_FOOTER)
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Virtual Album") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Virtual albums group references safely without duplicating or deleting originals.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newAlbumName,
                        onValueChange = { newAlbumName = it },
                        label = { Text("Album name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_album_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createCustomAlbum(newAlbumName)
                        newAlbumName = ""
                        showCreateDialog = false
                    },
                    enabled = newAlbumName.isNotBlank(),
                    modifier = Modifier.testTag("confirm_create_album_button")
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showHiddenSheet) {
        AlertDialog(
            onDismissRequest = { showHiddenSheet = false },
            title = { Text("Hidden Folders") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.hiddenAlbums.forEach { hidden ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(hidden.bucketName, style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { viewModel.unhideDeviceAlbum(hidden.bucketId) }) {
                                Text("Show")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHiddenSheet = false }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun BentoSmartTile(
    album: AlbumItem,
    icon: ImageVector,
    gradient: List<Color>,
    heightDp: Int,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(shape)
            .background(Brush.linearGradient(gradient))
            .clickable(onClick = onClick)
            .testTag("smart_album_${album.key}")
    ) {
        if (album.coverUri != null) {
            AsyncImage(
                model = album.coverUri,
                contentDescription = album.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(gradient.first().copy(alpha = 0.48f), gradient.last().copy(alpha = 0.85f))
                        )
                    )
            )
        } else {
            // Playful translucent geometric circles for rich visual depth when empty
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.16f),
                    radius = size.minDimension * 0.55f,
                    center = Offset(size.width * 0.9f, size.height * 0.15f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.10f),
                    radius = size.minDimension * 0.35f,
                    center = Offset(size.width * 0.15f, size.height * 0.9f)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "${album.mediaCount}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
            }
            Column {
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (album.mediaCount == 1) "1 memory" else "${album.mediaCount} memories",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun AlbumGridCard(
    album: AlbumItem,
    badge: String,
    badgeBrush: Brush,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.05f)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (album.coverUri != null) {
                AsyncImage(
                    model = album.coverUri,
                    contentDescription = album.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    Icons.Filled.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(badgeBrush)
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = album.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${album.mediaCount} ${if (album.mediaCount == 1) "item" else "items"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
