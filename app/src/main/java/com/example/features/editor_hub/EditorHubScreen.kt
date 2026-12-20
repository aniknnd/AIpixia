package com.example.features.editor_hub

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.media.MediaFormatters
import com.example.features.gallery.GalleryUiState
import com.example.features.gallery.GalleryViewModel
import com.example.ui.components.PrismGlassCard
import com.example.ui.components.PrismGradients
import com.example.ui.components.PrismWordmark
import com.example.ui.components.SectionHeader
import com.example.ui.theme.PrismAqua
import com.example.ui.theme.PrismCoral
import com.example.ui.theme.PrismSky
import com.example.ui.theme.PrismTangerine
import com.example.ui.theme.PrismViolet

@Composable
fun EditorHubScreen(
    uiState: GalleryUiState,
    viewModel: GalleryViewModel,
    onEditPhoto: (Uri) -> Unit,
    onEditVideo: (Uri) -> Unit,
    modifier: Modifier = Modifier,
) {
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onPickedMediaUris(listOf(uri))
            onEditPhoto(uri)
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onPickedMediaUris(listOf(uri))
            onEditVideo(uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        PrismWordmark(
            title = "Studio",
            accentBrush = PrismGradients.aquaPulse,
            subtitle = "On-device creative suite",
            modifier = Modifier.padding(start = 18.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "photo_studio_card") {
                StudioFeatureBanner(
                    title = "Photo Studio",
                    subtitle = "Crop, 8 filters, exposure, warmth, sharpness, text & freehand brush",
                    badge = "FULL-RES EXPORT",
                    icon = Icons.Filled.AutoFixHigh,
                    gradient = listOf(PrismCoral, PrismTangerine, Color(0xFFFFB545)),
                    isWaveform = false,
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("launch_photo_editor_card")
                )
            }

            item(key = "video_studio_card") {
                StudioFeatureBanner(
                    title = "Video Studio",
                    subtitle = "Trim timeline, mix background music with fades, crop ratio & export MP4",
                    badge = "MEDIA3 ENGINE",
                    icon = Icons.Filled.MovieCreation,
                    gradient = listOf(PrismAqua, PrismSky, PrismViolet),
                    isWaveform = true,
                    onClick = {
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("launch_video_editor_card")
                )
            }

            if (uiState.visiblePhotos.isNotEmpty()) {
                item(key = "recent_photos_header") {
                    SectionHeader(
                        title = "Quick Edit Photos",
                        subtitle = "Tap any moment to open Photo Studio",
                        accentColor = PrismCoral
                    )
                }
                item(key = "recent_photos_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(uiState.visiblePhotos.take(15), key = { "ep_${it.id}" }) { photo ->
                            Box(
                                modifier = Modifier
                                    .size(118.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { onEditPhoto(photo.uri) }
                            ) {
                                AsyncImage(
                                    model = photo.uri,
                                    contentDescription = photo.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.visibleVideos.isNotEmpty()) {
                item(key = "recent_videos_header") {
                    SectionHeader(
                        title = "Quick Edit Clips",
                        subtitle = "Tap any clip to trim or add music",
                        accentColor = PrismAqua
                    )
                }
                item(key = "recent_videos_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(uiState.visibleVideos.take(12), key = { "ev_${it.id}" }) { video ->
                            Box(
                                modifier = Modifier
                                    .width(164.dp)
                                    .aspectRatio(16f / 10f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { onEditVideo(video.uri) }
                            ) {
                                AsyncImage(
                                    model = video.uri,
                                    contentDescription = video.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xB30C0A18))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = PrismAqua,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        MediaFormatters.formatDuration(video.durationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "safety_note") {
                PrismGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(PrismGradients.velvetViolet),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            "Exports always save as a fresh copy to Alpixia. Originals are never overwritten without your explicit confirmation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioFeatureBanner(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    gradient: List<Color>,
    isWaveform: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(178.dp)
            .clip(shape)
            .background(Brush.linearGradient(gradient))
            .clickable(onClick = onClick)
    ) {
        // Custom decorative vector geometry drawn in Canvas for editorial energy
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (isWaveform) {
                val barHeights = listOf(0.28f, 0.56f, 0.36f, 0.78f, 0.48f, 0.68f, 0.32f, 0.86f, 0.42f, 0.60f)
                val barW = 10.dp.toPx()
                val gap = 7.dp.toPx()
                val startX = size.width - barHeights.size * (barW + gap) - 18.dp.toPx()
                barHeights.forEachIndexed { idx, frac ->
                    val h = size.height * 0.52f * frac
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.22f),
                        topLeft = Offset(startX + idx * (barW + gap), size.height * 0.5f - h / 2f),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            } else {
                drawCircle(
                    color = Color.White.copy(alpha = 0.20f),
                    radius = size.minDimension * 0.58f,
                    center = Offset(size.width * 0.90f, size.height * 0.18f)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.18f),
                    topLeft = Offset(size.width * 0.72f, size.height * 0.32f),
                    size = Size(78.dp.toPx(), 96.dp.toPx()),
                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.26f),
                    topLeft = Offset(size.width * 0.64f, size.height * 0.44f),
                    size = Size(68.dp.toPx(), 74.dp.toPx()),
                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.26f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x38000000))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.26f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Open", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            Column(modifier = Modifier.fillMaxWidth(0.76f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 2
                )
            }
        }
    }
}
