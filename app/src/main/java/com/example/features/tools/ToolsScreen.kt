package com.example.features.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ads.AdBannerSlot
import com.example.core.ads.AdPlacement
import com.example.core.ads.AdService
import com.example.core.media.MediaFormatters
import com.example.features.gallery.GalleryUiState
import com.example.ui.components.PrismGradients
import com.example.ui.components.PrismWordmark
import com.example.ui.theme.PrismAqua
import com.example.ui.theme.PrismBerry
import com.example.ui.theme.PrismCoral
import com.example.ui.theme.PrismGold
import com.example.ui.theme.PrismIndigo
import com.example.ui.theme.PrismOrchid
import com.example.ui.theme.PrismSky
import com.example.ui.theme.PrismTangerine
import com.example.ui.theme.PrismViolet

@Composable
fun ToolsScreen(
    uiState: GalleryUiState,
    adService: AdService,
    onOpenVault: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenLargeFiles: () -> Unit,
    onOpenScreenshots: () -> Unit,
    onOpenTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = uiState.storageSummary
    val total = summary.totalBytes.coerceAtLeast(1L).toFloat()
    val photoSweep = (summary.photoBytes / total) * 360f
    val videoSweep = (summary.videoBytes / total) * 360f
    val screenshotCount = uiState.allMedia.count { it.isScreenshot }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        PrismWordmark(
            title = "Toolkit",
            accentBrush = PrismGradients.solarGold,
            subtitle = "Privacy, cleanup & storage insights",
            modifier = Modifier.padding(start = 18.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Vivid Storage Hero Card with live arc ring
            item(key = "storage_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.linearGradient(listOf(PrismIndigo, PrismViolet, PrismBerry))
                        )
                        .clickable(onClick = onOpenStorage)
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.12f),
                            radius = size.minDimension * 0.7f,
                            center = Offset(size.width * 0.12f, size.height * 0.9f)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "MEDIA FOOTPRINT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                MediaFormatters.formatBytes(summary.totalBytes),
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${summary.photoCount} photos • ${summary.videoCount} videos",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                        Box(modifier = Modifier.size(86.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(
                                    color = Color.White.copy(alpha = 0.24f),
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = stroke
                                )
                                if (summary.totalBytes > 0L) {
                                    drawArc(
                                        color = PrismAqua,
                                        startAngle = -90f,
                                        sweepAngle = photoSweep.coerceAtLeast(12f),
                                        useCenter = false,
                                        style = stroke
                                    )
                                    drawArc(
                                        color = PrismGold,
                                        startAngle = -90f + photoSweep,
                                        sweepAngle = videoSweep,
                                        useCenter = false,
                                        style = stroke
                                    )
                                }
                            }
                            Icon(
                                Icons.Filled.PieChart,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            // 2-column Vibrant Bento Tool Grid
            item(key = "row_1") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BentoToolTile(
                        title = "Private Vault",
                        subtitle = "PIN & biometric lock",
                        icon = Icons.Filled.Lock,
                        gradient = listOf(PrismViolet, PrismIndigo),
                        onClick = onOpenVault,
                        modifier = Modifier.weight(1f).testTag("tool_vault_card")
                    )
                    BentoToolTile(
                        title = "Duplicates",
                        subtitle = "SHA-256 exact scan",
                        icon = Icons.Filled.FileCopy,
                        gradient = listOf(PrismGold, PrismTangerine),
                        onClick = onOpenDuplicates,
                        modifier = Modifier.weight(1f).testTag("tool_duplicates_card")
                    )
                }
            }

            item(key = "row_2") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BentoToolTile(
                        title = "Storage",
                        subtitle = "Usage & charts",
                        icon = Icons.Filled.PieChart,
                        gradient = listOf(PrismAqua, Color(0xFF0EA5E9)),
                        onClick = onOpenStorage,
                        modifier = Modifier.weight(1f).testTag("tool_storage_card")
                    )
                    BentoToolTile(
                        title = "Large Files",
                        subtitle = "Biggest media first",
                        icon = Icons.Filled.Storage,
                        gradient = listOf(PrismSky, PrismIndigo),
                        onClick = onOpenLargeFiles,
                        modifier = Modifier.weight(1f).testTag("tool_large_files_card")
                    )
                }
            }

            item(key = "row_3") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BentoToolTile(
                        title = "Screenshots",
                        subtitle = "$screenshotCount captures",
                        icon = Icons.Filled.Screenshot,
                        gradient = listOf(PrismOrchid, PrismViolet),
                        onClick = onOpenScreenshots,
                        modifier = Modifier.weight(1f).testTag("tool_screenshots_card")
                    )
                    BentoToolTile(
                        title = "Trash Bin",
                        subtitle = "${uiState.trashItems.size} recoverable",
                        icon = Icons.Filled.DeleteSweep,
                        gradient = listOf(PrismBerry, PrismCoral),
                        onClick = onOpenTrash,
                        modifier = Modifier.weight(1f).testTag("tool_trash_card")
                    )
                }
            }

            item(key = "tools_ad_slot") {
                AdBannerSlot(adService = adService, placement = AdPlacement.TOOLS_FOOTER)
            }
        }
    }
}

@Composable
private fun BentoToolTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .height(142.dp)
            .clip(shape)
            .background(Brush.linearGradient(gradient))
            .clickable(onClick = onClick)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = size.minDimension * 0.45f,
                center = Offset(size.width * 0.92f, size.height * 0.10f)
            )
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                )
            }
        }
    }
}
