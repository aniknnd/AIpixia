package com.example.features.viewer

import android.app.Activity
import android.content.IntentSender
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.FolioApplication
import com.example.core.media.MediaExifDetails
import com.example.core.media.MediaFormatters
import com.example.core.media.MediaItem
import com.example.core.storage.MediaShareHelper
import com.example.features.gallery.GalleryUiState
import com.example.features.gallery.GalleryViewModel
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.theme.FolioRose
import com.example.ui.theme.ViewerBlack
import kotlinx.coroutines.delay

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaViewerScreen(
    initialUri: Uri,
    scopeKey: String,
    uiState: GalleryUiState,
    viewModel: GalleryViewModel,
    onBack: () -> Unit,
    onEditPhoto: (Uri) -> Unit,
    onEditVideo: (Uri) -> Unit,
) {
    val context = LocalContext.current
    val mediaRepo = (context.applicationContext as FolioApplication).mediaStoreRepository
    val items = remember(uiState.allMedia, scopeKey) {
        viewModel.mediaForScope(scopeKey).ifEmpty {
            uiState.allMedia.filter { it.uri == initialUri }
        }
    }
    if (items.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().background(ViewerBlack),
            contentAlignment = Alignment.Center
        ) {
            Text("Media item unavailable", color = Color.White)
        }
        return
    }

    val startIndex = remember(items, initialUri) {
        items.indexOfFirst { it.uri == initialUri }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = startIndex, pageCount = { items.size })
    val safePage = pagerState.currentPage.coerceIn(0, items.lastIndex)
    val currentItem = items.getOrNull(safePage) ?: items.first()
    val liveCurrentItem = uiState.allMedia.find { it.uri == currentItem.uri } ?: currentItem

    var showChrome by remember { mutableStateOf(true) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showAlbumSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var exifDetails by remember { mutableStateOf<MediaExifDetails?>(null) }

    // Toggle immersive system bars with chrome visibility
    DisposableEffect(showChrome) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (showChrome) controller.show(WindowInsetsCompat.Type.systemBars())
            else controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(showInfoSheet, liveCurrentItem.uri) {
        if (showInfoSheet && !liveCurrentItem.isVideo) {
            exifDetails = mediaRepo.readExifDetails(liveCurrentItem.uri)
        }
    }

    val deleteSenderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            viewModel.commitPendingTrash(setOf(liveCurrentItem.uri))
            viewModel.showMessage("Moved to Trash.")
            if (items.size <= 1) onBack()
        } else {
            viewModel.discardPendingTrash()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ViewerBlack)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val pageItem = items[page]
            if (pageItem.isVideo) {
                VideoViewerPage(
                    item = pageItem,
                    isActivePage = page == pagerState.currentPage,
                    showChrome = showChrome,
                    onToggleChrome = { showChrome = !showChrome }
                )
            } else {
                ZoomablePhotoPage(
                    item = pageItem,
                    onToggleChrome = { showChrome = !showChrome }
                )
            }
        }

        // Top Bar overlay
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent))
                    )
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("viewer_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(
                        text = liveCurrentItem.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1
                    )
                    Text(
                        text = MediaFormatters.formatFullDate(liveCurrentItem.timestampMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                }
                IconButton(onClick = { showInfoSheet = true }) {
                    Icon(Icons.Filled.Info, contentDescription = "Media info", tint = Color.White)
                }
                Box {
                    IconButton(onClick = { showMoreMenu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "More actions", tint = Color.White)
                    }
                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Add to Album") },
                            onClick = {
                                showMoreMenu = false
                                showAlbumSheet = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Details & EXIF") },
                            onClick = {
                                showMoreMenu = false
                                showInfoSheet = true
                            }
                        )
                    }
                }
            }
        }

        // Bottom Action Bar overlay
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9000000)))
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ViewerActionButton(
                    icon = Icons.Filled.Share,
                    label = "Share",
                    onClick = {
                        MediaShareHelper.shareUri(context, liveCurrentItem.uri, liveCurrentItem.mimeType)
                    }
                )
                ViewerActionButton(
                    icon = Icons.Filled.Edit,
                    label = "Edit",
                    onClick = {
                        if (liveCurrentItem.isVideo) onEditVideo(liveCurrentItem.uri)
                        else onEditPhoto(liveCurrentItem.uri)
                    },
                    modifier = Modifier.testTag("viewer_edit_button")
                )
                ViewerActionButton(
                    icon = if (liveCurrentItem.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    label = "Favorite",
                    tint = if (liveCurrentItem.isFavorite) FolioRose else Color.White,
                    onClick = { viewModel.toggleFavorite(liveCurrentItem) },
                    modifier = Modifier.testTag("viewer_favorite_button")
                )
                ViewerActionButton(
                    icon = Icons.Filled.Delete,
                    label = "Delete",
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.testTag("viewer_delete_button")
                )
            }
        }
    }

    if (showInfoSheet) {
        ModalBottomSheet(onDismissRequest = { showInfoSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Media Information", style = MaterialTheme.typography.headlineSmall)
                InfoRow("Filename", liveCurrentItem.displayName)
                InfoRow("Type", liveCurrentItem.mimeType)
                InfoRow("Size", MediaFormatters.formatBytes(liveCurrentItem.sizeBytes))
                InfoRow("Resolution", liveCurrentItem.resolutionLabel)
                if (liveCurrentItem.isVideo) {
                    InfoRow("Duration", MediaFormatters.formatDuration(liveCurrentItem.durationMs))
                }
                InfoRow("Album", liveCurrentItem.bucketName)
                if (liveCurrentItem.relativePath.isNotBlank()) {
                    InfoRow("Path", liveCurrentItem.relativePath)
                }
                InfoRow("Modified", MediaFormatters.formatFullDate(liveCurrentItem.timestampMs))
                exifDetails?.let { exif ->
                    if (!exif.cameraMake.isNullOrBlank() || !exif.cameraModel.isNullOrBlank()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text("Camera EXIF", style = MaterialTheme.typography.titleSmall)
                        InfoRow("Camera", listOfNotNull(exif.cameraMake, exif.cameraModel).joinToString(" "))
                        exif.fNumber?.let { InfoRow("Aperture", it) }
                        exif.exposureTime?.let { InfoRow("Shutter", it) }
                        exif.iso?.let { InfoRow("ISO", it) }
                        exif.dateTaken?.let { InfoRow("Captured", it) }
                    }
                }
            }
        }
    }

    if (showAlbumSheet) {
        ModalBottomSheet(onDismissRequest = { showAlbumSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Add to Virtual Album", style = MaterialTheme.typography.headlineSmall)
                if (uiState.customAlbums.isEmpty()) {
                    Text(
                        "Create a custom album in the Albums tab first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uiState.customAlbums.forEach { album ->
                        val id = album.customAlbumId ?: return@forEach
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.addMediaToCustomAlbum(id, listOf(liveCurrentItem.uri))
                                    showAlbumSheet = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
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
    }

    if (showDeleteConfirm) {
        ConfirmActionDialog(
            title = "Move to Trash?",
            message = "A recovery copy will be stored in Alpixia's Recently Deleted before Android confirms deletion.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                viewModel.archiveToAppTrashAndDelete(listOf(liveCurrentItem)) { sender: IntentSender? ->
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
private fun ZoomablePhotoPage(
    item: MediaItem,
    onToggleChrome: () -> Unit,
) {
    var scale by remember(item.uri) { mutableFloatStateOf(1f) }
    var offset by remember(item.uri) { mutableStateOf(Offset.Zero) }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
        scale = nextScale
        offset = if (nextScale > 1.02f) offset + panChange else Offset.Zero
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onToggleChrome() },
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.6f
                        }
                    }
                )
            }
            .then(
                if (scale > 1.01f) Modifier.transformable(state = transformState)
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = item.uri,
            contentDescription = item.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoViewerPage(
    item: MediaItem,
    isActivePage: Boolean,
    showChrome: Boolean,
    onToggleChrome: () -> Unit,
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(isActivePage) }
    var isMuted by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(item.durationMs.coerceAtLeast(1L)) }

    val player = remember(item.uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(ExoMediaItem.fromUri(item.uri))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
        }
    }

    LaunchedEffect(isActivePage) {
        player.playWhenReady = isActivePage
        isPlaying = isActivePage
    }

    LaunchedEffect(player, isActivePage) {
        while (isActivePage) {
            currentPosMs = player.currentPosition.coerceAtLeast(0L)
            if (player.duration > 0L) durationMs = player.duration
            isPlaying = player.isPlaying
            delay(200)
        }
    }

    DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onToggleChrome() },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    this.player = player
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { it.player = player },
            modifier = Modifier.fillMaxSize()
        )

        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            IconButton(
                onClick = {
                    if (player.isPlaying) player.pause() else player.play()
                    isPlaying = !isPlaying
                },
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(Color(0x99000000))
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 78.dp, start = 16.dp, end = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    MediaFormatters.formatDuration(currentPosMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
                Slider(
                    value = (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { frac ->
                        val target = (frac * durationMs).toLong()
                        currentPosMs = target
                        player.seekTo(target)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                Text(
                    MediaFormatters.formatDuration(durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
                IconButton(onClick = {
                    isMuted = !isMuted
                    player.volume = if (isMuted) 0f else 1f
                }) {
                    Icon(
                        if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute" else "Mute",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewerActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f))
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}
