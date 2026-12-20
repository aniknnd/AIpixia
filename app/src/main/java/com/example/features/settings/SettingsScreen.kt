package com.example.features.settings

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.BuildConfig
import com.example.core.media.MediaFormatters
import com.example.core.media.SortOrder
import com.example.core.settings.DefaultTab
import com.example.core.storage.MediaShareHelper
import com.example.features.gallery.GalleryUiState
import com.example.features.gallery.GalleryViewModel
import com.example.ui.components.PrismGlassCard
import com.example.ui.components.PrismGradients
import com.example.ui.components.PrismWordmark
import com.example.ui.components.SectionHeader
import com.example.ui.theme.PrismAqua
import com.example.ui.theme.PrismBerry
import com.example.ui.theme.PrismCoral
import com.example.ui.theme.PrismGold
import com.example.ui.theme.PrismIndigo
import com.example.ui.theme.PrismSky
import com.example.ui.theme.PrismViolet
import com.example.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    uiState: GalleryUiState,
    viewModel: GalleryViewModel,
    onOpenVault: () -> Unit,
    onOpenStorage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings = uiState.settings
    var showHiddenDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshCacheSize()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        PrismWordmark(
            title = "Settings",
            accentBrush = PrismGradients.electricSky,
            subtitle = "Personalize Alpixia Photo Galary",
            modifier = Modifier.padding(start = 18.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { SectionHeader("Theme Palette", accentColor = PrismCoral) }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ThemeSwatchCard(
                        title = "Midnight",
                        preview = Brush.linearGradient(listOf(Color(0xFF0C0A18), PrismViolet, PrismCoral)),
                        selected = settings.themeMode == ThemeMode.DARK,
                        onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                        modifier = Modifier.weight(1f).testTag("theme_chip_dark")
                    )
                    ThemeSwatchCard(
                        title = "Sorbet",
                        preview = Brush.linearGradient(listOf(Color(0xFFF9F6FF), Color(0xFFFFB2C2), Color(0xFF9DEEE2))),
                        selected = settings.themeMode == ThemeMode.LIGHT,
                        onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                        modifier = Modifier.weight(1f).testTag("theme_chip_light")
                    )
                    ThemeSwatchCard(
                        title = "Auto",
                        preview = Brush.linearGradient(listOf(PrismSky, PrismIndigo, PrismAqua)),
                        selected = settings.themeMode == ThemeMode.SYSTEM,
                        onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                        modifier = Modifier.weight(1f).testTag("theme_chip_system")
                    )
                }
            }

            item { SectionHeader("Display & Grid", accentColor = PrismViolet) }
            item {
                PrismGlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            IconBadge(Icons.Filled.GridView, PrismGradients.velvetViolet)
                            Text("Grid Columns", style = MaterialTheme.typography.titleSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (2..5).forEach { count ->
                                FilterChip(
                                    selected = settings.gridColumns == count,
                                    onClick = { viewModel.setGridColumns(count) },
                                    label = { Text("$count cols") }
                                )
                            }
                        }

                        SettingsToggleRow(
                            title = "Compact Thumbnails",
                            subtitle = "Tighter grid spacing and sharper corners",
                            checked = settings.compactThumbnails,
                            onCheckedChange = { viewModel.setCompactThumbnails(it) }
                        )
                    }
                }
            }

            item { SectionHeader("Gallery Preferences", accentColor = PrismAqua) }
            item {
                PrismGlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Opening Tab", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(DefaultTab.entries) { tab ->
                                FilterChip(
                                    selected = settings.defaultTab == tab,
                                    onClick = { viewModel.setDefaultTab(tab) },
                                    label = { Text(tab.label) }
                                )
                            }
                        }

                        Text("Default Sort", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SortOrder.entries) { order ->
                                FilterChip(
                                    selected = settings.sortOrder == order,
                                    onClick = { viewModel.setSortOrder(order) },
                                    label = { Text(order.label) }
                                )
                            }
                        }

                        SettingsToggleRow(
                            title = "Video Duration Badges",
                            subtitle = "Show crisp length tags over video thumbnails",
                            checked = settings.showVideoDurationBadges,
                            onCheckedChange = { viewModel.setShowVideoBadges(it) }
                        )

                        SettingsClickRow(
                            icon = Icons.Filled.VisibilityOff,
                            badgeBrush = PrismGradients.aquaPulse,
                            title = "Hidden Albums",
                            subtitle = "${uiState.hiddenAlbums.size} folder${if (uiState.hiddenAlbums.size == 1) "" else "s"} hidden",
                            onClick = { showHiddenDialog = true }
                        )
                    }
                }
            }

            item { SectionHeader("Privacy & Storage", accentColor = PrismGold) }
            item {
                PrismGlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SettingsClickRow(
                            icon = Icons.Filled.Lock,
                            badgeBrush = PrismGradients.velvetViolet,
                            title = "Private Vault & PIN",
                            subtitle = "Manage your protected local media space",
                            onClick = onOpenVault
                        )
                        SettingsToggleRow(
                            title = "Biometric Unlock",
                            subtitle = "Use fingerprint or face to open Vault",
                            checked = settings.biometricEnabled,
                            onCheckedChange = { viewModel.setBiometricEnabled(it) },
                            icon = Icons.Filled.Fingerprint,
                            badgeBrush = PrismGradients.berryRose
                        )
                        SettingsClickRow(
                            icon = Icons.Filled.CleaningServices,
                            badgeBrush = PrismGradients.solarGold,
                            title = "Clear Thumbnail Cache",
                            subtitle = "Using ${MediaFormatters.formatBytes(uiState.cacheSizeBytes)}",
                            onClick = { viewModel.clearCache() },
                            modifier = Modifier.testTag("clear_cache_row")
                        )
                        SettingsClickRow(
                            icon = Icons.Filled.Info,
                            badgeBrush = PrismGradients.mintTeal,
                            title = "Storage Analyzer",
                            subtitle = "${MediaFormatters.formatBytes(uiState.storageSummary.totalBytes)} across ${uiState.allMedia.size} items",
                            onClick = onOpenStorage
                        )
                    }
                }
            }

            item { SectionHeader("About Alpixia Photo Galary", accentColor = PrismBerry) }
            item {
                PrismGlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SettingsClickRow(
                            icon = Icons.Filled.Policy,
                            badgeBrush = PrismGradients.electricSky,
                            title = "Privacy Policy",
                            subtitle = "100% offline-first — media never leaves your device",
                            onClick = { showPrivacyDialog = true }
                        )
                        SettingsClickRow(
                            icon = Icons.Filled.Info,
                            badgeBrush = PrismGradients.sunsetCoral,
                            title = "Open-Source Licenses",
                            subtitle = "AndroidX, Media3, Coil, Room, Compose, Outfit & Inter",
                            onClick = { showLicensesDialog = true }
                        )
                        SettingsClickRow(
                            icon = Icons.Filled.Share,
                            badgeBrush = PrismGradients.prismSpectrum,
                            title = "Share Alpixia Photo Galary",
                            subtitle = "Version ${BuildConfig.VERSION_NAME}",
                            onClick = {
                                MediaShareHelper.shareText(
                                    context,
                                    "Alpixia Photo Galary",
                                    "I'm organizing and editing my photos and videos privately offline with Alpixia Photo Galary."
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (showHiddenDialog) {
        AlertDialog(
            onDismissRequest = { showHiddenDialog = false },
            title = { Text("Hidden Albums") },
            text = {
                if (uiState.hiddenAlbums.isEmpty()) {
                    Text(
                        "No albums are currently hidden. Open any device folder in Albums to hide it from the main grid.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.hiddenAlbums.forEach { hidden ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(hidden.bucketName, style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = { viewModel.unhideDeviceAlbum(hidden.bucketId) }) {
                                    Text("Restore")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHiddenDialog = false }) { Text("Done") } }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Offline-First Privacy") },
            text = {
                Text(
                    "Alpixia Photo Galary works completely offline without accounts, cloud uploads, or analytics. Photos, videos, albums, duplicate hashes, vault files, and edits stay solely on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("OK") } }
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            title = { Text("Open-Source Licenses") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("• Jetpack Compose & Material 3 (Apache 2.0)", style = MaterialTheme.typography.bodySmall)
                    Text("• AndroidX Media3 ExoPlayer & Transformer (Apache 2.0)", style = MaterialTheme.typography.bodySmall)
                    Text("• AndroidX Room, DataStore, Navigation & Biometric (Apache 2.0)", style = MaterialTheme.typography.bodySmall)
                    Text("• Coil Image & Video Loader (Apache 2.0)", style = MaterialTheme.typography.bodySmall)
                    Text("• Outfit & Inter Typefaces (SIL OFL 1.1)", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showLicensesDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun ThemeSwatchCard(
    title: String,
    preview: Brush,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    PrismGlassCard(
        shape = shape,
        borderColors = if (selected) listOf(PrismCoral, PrismViolet, PrismAqua) else null,
        onClick = onClick,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(preview)
                    .then(
                        if (selected) Modifier.border(2.dp, Color.White, RoundedCornerShape(14.dp))
                        else Modifier
                    )
            )
            Text(
                title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun IconBadge(icon: ImageVector, brush: Brush) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(brush),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    badgeBrush: Brush = PrismGradients.velvetViolet,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) IconBadge(icon, badgeBrush)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsClickRow(
    icon: ImageVector,
    badgeBrush: Brush,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconBadge(icon, badgeBrush)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
