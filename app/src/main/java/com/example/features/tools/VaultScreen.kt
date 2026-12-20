package com.example.features.tools

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.FolioApplication
import com.example.core.database.VaultItemEntity
import com.example.core.media.MediaFormatters
import com.example.features.gallery.GalleryUiState
import com.example.features.gallery.GalleryViewModel
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateView
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(
    uiState: GalleryUiState,
    viewModel: GalleryViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as FolioApplication
    val vaultRepo = app.vaultRepository
    val scope = rememberCoroutineScope()

    val vaultItems by vaultRepo.vaultItems.collectAsState(initial = emptyList())
    var hasPin by remember { mutableStateOf(vaultRepo.hasPin()) }
    var isUnlocked by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinConfirm by remember { mutableStateOf("") }
    var authError by remember { mutableStateOf<String?>(null) }

    var selectedItem by remember { mutableStateOf<VaultItemEntity?>(null) }
    var itemToDelete by remember { mutableStateOf<VaultItemEntity?>(null) }

    val canBiometric = remember { vaultRepo.canUseBiometrics() }

    val importPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                var imported = 0
                for (uri in uris) {
                    if (vaultRepo.importFromUri(uri).isSuccess) imported++
                }
                viewModel.showMessage(
                    "Imported $imported private cop${if (imported == 1) "y" else "ies"} into Vault. Remove originals from Gallery if desired."
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        if (hasPin && uiState.settings.biometricEnabled && canBiometric && context is FragmentActivity) {
            vaultRepo.showBiometricPrompt(
                activity = context,
                onSuccess = { isUnlocked = true },
                onError = { authError = it }
            )
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Private Vault", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isUnlocked) {
                        IconButton(onClick = { isUnlocked = false }) {
                            Icon(Icons.Filled.Lock, contentDescription = "Lock Vault")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            if (isUnlocked) {
                FloatingActionButton(
                    onClick = {
                        importPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    modifier = Modifier.testTag("vault_import_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Import into Private Vault")
                }
            }
        }
    ) { innerPadding ->
        if (!isUnlocked) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (hasPin) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    if (hasPin) "Enter Vault PIN" else "Create a Vault PIN",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (hasPin) {
                        "Files are kept inside Alpixia's private .nomedia storage directory, hidden from public galleries."
                    } else {
                        "Set a 4–8 digit PIN to protect your private space. Your PIN hash is salted and stored only on this device."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))

                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) { pinInput = it; authError = null } },
                    label = { Text("PIN (4–8 digits)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("vault_pin_input")
                )
                if (!hasPin) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pinConfirm,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) { pinConfirm = it; authError = null } },
                        label = { Text("Confirm PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth().testTag("vault_pin_confirm")
                    )
                }
                if (authError != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(authError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        if (!hasPin) {
                            when {
                                pinInput.length < 4 -> authError = "PIN must be at least 4 digits."
                                pinInput != pinConfirm -> authError = "PIN entries do not match."
                                vaultRepo.setPin(pinInput) -> {
                                    hasPin = true
                                    isUnlocked = true
                                    pinInput = ""
                                    pinConfirm = ""
                                    viewModel.showMessage("Private Vault PIN created.")
                                }
                            }
                        } else {
                            if (vaultRepo.verifyPin(pinInput)) {
                                isUnlocked = true
                                pinInput = ""
                                authError = null
                            } else {
                                authError = "Incorrect PIN. Try again."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("vault_unlock_button")
                ) {
                    Text(if (hasPin) "Unlock Vault" else "Set PIN & Enter")
                }

                if (hasPin && canBiometric && context is FragmentActivity) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            vaultRepo.showBiometricPrompt(
                                activity = context,
                                onSuccess = { isUnlocked = true },
                                onError = { authError = it }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Use Biometrics")
                    }
                }
            }
        } else {
            if (vaultItems.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.Lock,
                    title = "Vault is empty",
                    description = "Tap + to import private photos or videos into app-protected .nomedia storage.",
                    actionLabel = "Import Media",
                    onAction = {
                        importPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    modifier = Modifier.fillMaxSize().padding(innerPadding)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(vaultItems.chunked(3), key = { "vr_${it.first().id}" }) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { item ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .clickable { selectedItem = item }
                                ) {
                                    AsyncImage(
                                        model = File(item.storedPath),
                                        contentDescription = item.originalName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (item.isVideo) {
                                        Icon(
                                            Icons.Filled.PlayArrow,
                                            contentDescription = "Video",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(6.dp)
                                                .size(18.dp)
                                        )
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }

    selectedItem?.let { item ->
        AlertDialog(
            onDismissRequest = { selectedItem = null },
            title = { Text(item.originalName, maxLines = 1) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (item.isVideo) {
                        VaultVideoPreview(file = File(item.storedPath))
                    } else {
                        AsyncImage(
                            model = File(item.storedPath),
                            contentDescription = item.originalName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(Color.Black)
                        )
                    }
                    Text(
                        "${if (item.isVideo) "Video" else "Photo"} • ${MediaFormatters.formatBytes(item.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val res = vaultRepo.restoreToGallery(item)
                                    if (res.isSuccess) {
                                        viewModel.refreshPermissionAndLoad()
                                        viewModel.showMessage("Restored copy to Gallery/Alpixia/Restored.")
                                    } else {
                                        viewModel.showMessage("Restore failed: ${res.exceptionOrNull()?.message}")
                                    }
                                    selectedItem = null
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Restore")
                        }
                        Button(
                            onClick = {
                                itemToDelete = item
                                selectedItem = null
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedItem = null }) { Text("Close") }
            }
        )
    }

    itemToDelete?.let { item ->
        ConfirmActionDialog(
            title = "Securely delete vault copy?",
            message = "This overwrites and permanently removes \"${item.originalName}\" from Alpixia's Private Vault.",
            confirmLabel = "Delete Forever",
            isDestructive = true,
            onConfirm = {
                scope.launch {
                    vaultRepo.secureDelete(item)
                    viewModel.showMessage("Vault copy securely deleted.")
                }
                itemToDelete = null
            },
            onDismiss = { itemToDelete = null }
        )
    }
}

@Composable
private fun VaultVideoPreview(file: File) {
    val context = LocalContext.current
    val player = remember(file.absolutePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(ExoMediaItem.fromUri(Uri.fromFile(file)))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        update = { it.player = player },
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(Color.Black)
    )
}
