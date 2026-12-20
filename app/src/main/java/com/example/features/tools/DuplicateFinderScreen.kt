package com.example.features.tools

import android.app.Activity
import android.content.IntentSender
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.media.MediaFormatters
import com.example.features.gallery.GalleryUiState
import com.example.features.gallery.GalleryViewModel
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicateFinderScreen(
    uiState: GalleryUiState,
    viewModel: GalleryViewModel,
    onBack: () -> Unit,
) {
    val scanState by viewModel.duplicateState.collectAsState()
    var selectedForDeletion by remember { mutableStateOf<Set<Uri>>(emptySet()) }
    var showConfirm by remember { mutableStateOf(false) }

    val deleteSenderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            viewModel.commitPendingTrash(selectedForDeletion)
            selectedForDeletion = emptySet()
            viewModel.showMessage("Selected duplicate files removed.")
        } else {
            viewModel.discardPendingTrash()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .background(Color.Transparent)
    ) {
        TopAppBar(
            title = { Text("Duplicate Finder", style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                IconButton(onClick = {
                    viewModel.cancelDuplicateScan()
                    onBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                if (scanState.hasScanned && !scanState.isScanning) {
                    IconButton(onClick = {
                        selectedForDeletion = emptySet()
                        viewModel.startDuplicateScan()
                    }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Rescan")
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        )

        if (scanState.isScanning) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Hashing identical-size media with SHA-256…", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { scanState.progress },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text("${(scanState.progress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(18.dp))
                OutlinedButton(onClick = { viewModel.cancelDuplicateScan() }) {
                    Text("Cancel Scan")
                }
            }
        } else if (!scanState.hasScanned) {
            EmptyStateView(
                icon = Icons.Filled.FileCopy,
                title = "Find exact duplicates",
                description = "Alpixia computes local SHA-256 hashes for same-size files. Nothing is ever deleted automatically.",
                actionLabel = "Scan ${uiState.allMedia.size} Items",
                onAction = { viewModel.startDuplicateScan() },
                modifier = Modifier.weight(1f)
            )
        } else if (scanState.groups.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.FileCopy,
                title = "No duplicates found",
                description = "Every photo and video in your accessible library is unique.",
                actionLabel = "Scan Again",
                onAction = { viewModel.startDuplicateScan() },
                modifier = Modifier.weight(1f)
            )
        } else {
            val totalReclaimable = scanState.groups.sumOf { it.reclaimableBytes }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "dup_summary") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "${scanState.groups.size} duplicate groups found",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                "Up to ${MediaFormatters.formatBytes(totalReclaimable)} recoverable. Select copies below to remove.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                items(scanState.groups, key = { it.hashHex }) { group ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${group.items.size} identical files",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    "${MediaFormatters.formatBytes(group.sizeBytes)} each",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            group.items.forEachIndexed { idx, item ->
                                val isChecked = item.uri in selectedForDeletion
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isChecked) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                                            else MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                        .clickable {
                                            selectedForDeletion = if (isChecked) selectedForDeletion - item.uri
                                            else selectedForDeletion + item.uri
                                        }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AsyncImage(
                                        model = item.uri,
                                        contentDescription = item.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            item.displayName,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1
                                        )
                                        Text(
                                            "${item.resolutionLabel} • ${item.bucketName}" +
                                                if (idx == 0) " • Oldest" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        if (isChecked) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                                        contentDescription = "Select duplicate",
                                        tint = if (isChecked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectedForDeletion.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${selectedForDeletion.size} selected",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { showConfirm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Delete")
                        }
                    }
                }
            }
        }
    }

    if (showConfirm) {
        val itemsToDelete = uiState.allMedia.filter { it.uri in selectedForDeletion }
        ConfirmActionDialog(
            title = "Delete ${itemsToDelete.size} selected duplicates?",
            message = "Recovery copies are saved in Alpixia's Recently Deleted before Android confirms deletion.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                showConfirm = false
                viewModel.archiveToAppTrashAndDelete(itemsToDelete) { sender: IntentSender? ->
                    if (sender != null) {
                        deleteSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
                    }
                }
            },
            onDismiss = { showConfirm = false }
        )
    }
}
