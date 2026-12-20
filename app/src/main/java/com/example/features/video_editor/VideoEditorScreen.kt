package com.example.features.video_editor

import android.net.Uri
import android.provider.OpenableColumns
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.FolioApplication
import com.example.core.media.MediaFormatters
import com.example.features.gallery.GalleryViewModel
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianSurface
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(
    sourceUri: Uri,
    viewModel: GalleryViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as FolioApplication
    val exportEngine = remember { VideoExportEngine(context, app.mediaStoreRepository) }
    val scope = rememberCoroutineScope()

    var totalDurationMs by remember { mutableLongStateOf(10_000L) }
    var trimStartMs by remember { mutableLongStateOf(0L) }
    var trimEndMs by remember { mutableLongStateOf(10_000L) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(true) }

    var originalVolume by remember { mutableFloatStateOf(1f) }
    var muteOriginal by remember { mutableStateOf(false) }

    var bgAudioUri by remember { mutableStateOf<Uri?>(null) }
    var bgAudioName by remember { mutableStateOf<String?>(null) }
    var musicVolume by remember { mutableFloatStateOf(0.65f) }
    var fadeInEnabled by remember { mutableStateOf(true) }
    var fadeOutEnabled by remember { mutableStateOf(true) }

    var aspectRatio by remember { mutableStateOf(VideoAspectOption.ORIGINAL) }
    var speed by remember { mutableStateOf(PlaybackSpeedOption.NORMAL) }
    var resolution by remember { mutableStateOf(ExportResolution.ORIGINAL) }
    var exportState by remember { mutableStateOf<VideoExportState>(VideoExportState.Idle) }

    // Video preview player
    val videoPlayer = remember(sourceUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(ExoMediaItem.fromUri(sourceUri))
            repeatMode = Player.REPEAT_MODE_ALL
            prepare()
            playWhenReady = true
        }
    }

    // Optional background music preview player
    val audioPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            var name = uri.lastPathSegment ?: "Background audio"
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = c.getString(idx) ?: name
                }
            }
            bgAudioUri = uri
            bgAudioName = name
            audioPlayer.setMediaItem(ExoMediaItem.fromUri(uri))
            audioPlayer.prepare()
            audioPlayer.volume = musicVolume
            if (isPlaying) audioPlayer.play()
        }
    }

    // Keep players synced with trim range, volume, and speed
    LaunchedEffect(videoPlayer) {
        while (true) {
            val dur = videoPlayer.duration
            if (dur > 0L && dur != totalDurationMs) {
                val firstLoad = totalDurationMs == 10_000L && trimEndMs == 10_000L
                totalDurationMs = dur
                if (firstLoad || trimEndMs > dur) trimEndMs = dur
            }
            val pos = videoPlayer.currentPosition.coerceAtLeast(0L)
            currentPositionMs = pos
            if (trimEndMs > trimStartMs + 200L && pos >= trimEndMs) {
                videoPlayer.seekTo(trimStartMs)
                if (bgAudioUri != null) audioPlayer.seekTo(0L)
            }
            isPlaying = videoPlayer.isPlaying
            delay(150)
        }
    }

    LaunchedEffect(originalVolume, muteOriginal) {
        videoPlayer.volume = if (muteOriginal) 0f else originalVolume
    }

    LaunchedEffect(musicVolume) {
        audioPlayer.volume = musicVolume
    }

    LaunchedEffect(speed) {
        videoPlayer.playbackParameters = PlaybackParameters(speed.factor)
    }

    DisposableEffect(Unit) {
        onDispose {
            exportEngine.cancelExport()
            videoPlayer.release()
            audioPlayer.release()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("video_editor_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Video Studio", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                    "Original clip stays untouched",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f)
                )
            }
            Button(
                onClick = {
                    videoPlayer.pause()
                    audioPlayer.pause()
                    val config = VideoEditConfig(
                        sourceUri = sourceUri,
                        totalDurationMs = totalDurationMs,
                        trimStartMs = trimStartMs,
                        trimEndMs = trimEndMs,
                        originalVolume = originalVolume,
                        muteOriginalAudio = muteOriginal,
                        backgroundAudioUri = bgAudioUri,
                        backgroundAudioName = bgAudioName,
                        musicVolume = musicVolume,
                        fadeInMs = if (fadeInEnabled) 1000L else 0L,
                        fadeOutMs = if (fadeOutEnabled) 1500L else 0L,
                        aspectRatio = aspectRatio,
                        speed = speed,
                        resolution = resolution,
                    )
                    exportEngine.startExport(config, scope) { st ->
                        exportState = st
                    }
                },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.padding(end = 6.dp).testTag("video_editor_export_button")
            ) {
                Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export")
            }
        }

        // Video Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(Color.Black)
                .clickable {
                    if (videoPlayer.isPlaying) {
                        videoPlayer.pause()
                        audioPlayer.pause()
                    } else {
                        if (videoPlayer.currentPosition >= trimEndMs) {
                            videoPlayer.seekTo(trimStartMs)
                            audioPlayer.seekTo(0L)
                        }
                        videoPlayer.play()
                        if (bgAudioUri != null) audioPlayer.play()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = videoPlayer
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { it.player = videoPlayer },
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color(0x88000000)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "${MediaFormatters.formatDuration(currentPositionMs)} / ${MediaFormatters.formatDuration(totalDurationMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xAA000000))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        // Scrollable editing controls
        Surface(
            color = ObsidianSurface,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Trim section
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.ContentCut, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text("Trim Range", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        }
                        Text(
                            "${MediaFormatters.formatDuration(trimStartMs)} – ${MediaFormatters.formatDuration(trimEndMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    RangeSlider(
                        value = trimStartMs.toFloat()..trimEndMs.toFloat().coerceAtLeast(trimStartMs.toFloat() + 1f),
                        onValueChange = { range ->
                            val s = range.start.toLong().coerceIn(0L, totalDurationMs)
                            val e = range.endInclusive.toLong().coerceIn(s + 200L, totalDurationMs.coerceAtLeast(200L))
                            trimStartMs = s
                            trimEndMs = e
                        },
                        onValueChangeFinished = {
                            videoPlayer.seekTo(trimStartMs)
                            if (bgAudioUri != null) audioPlayer.seekTo(0L)
                        },
                        valueRange = 0f..totalDurationMs.toFloat().coerceAtLeast(500f),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Output length: ${MediaFormatters.formatDuration(((trimEndMs - trimStartMs) / speed.factor).toLong())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }

                // Original audio
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = Color(0xFF212633),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    if (muteOriginal) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Original Video Audio", style = MaterialTheme.typography.titleSmall, color = Color.White)
                            }
                            TextButton(onClick = { muteOriginal = !muteOriginal }) {
                                Text(if (muteOriginal) "Unmute" else "Mute")
                            }
                        }
                        Slider(
                            value = originalVolume,
                            onValueChange = {
                                originalVolume = it
                                if (it > 0f) muteOriginal = false
                            },
                            enabled = !muteOriginal,
                            valueRange = 0f..1.25f
                        )
                    }
                }

                // Background music
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = Color(0xFF212633),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                Text("Background Music", style = MaterialTheme.typography.titleSmall, color = Color.White)
                            }
                            if (bgAudioUri != null) {
                                IconButton(onClick = {
                                    bgAudioUri = null
                                    bgAudioName = null
                                    audioPlayer.stop()
                                    audioPlayer.clearMediaItems()
                                }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove music", tint = Color.White.copy(alpha = 0.7f))
                                }
                            }
                        }

                        if (bgAudioUri == null) {
                            OutlinedButton(
                                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                                modifier = Modifier.fillMaxWidth().testTag("pick_bg_audio_button")
                            ) {
                                Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Choose Audio File")
                            }
                        } else {
                            Text(
                                bgAudioName ?: "Selected audio",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("Music volume: ${(musicVolume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                            Slider(value = musicVolume, onValueChange = { musicVolume = it }, valueRange = 0f..1.25f)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Fade in (1.0s)", style = MaterialTheme.typography.bodySmall, color = Color.White)
                                Switch(checked = fadeInEnabled, onCheckedChange = { fadeInEnabled = it })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Fade out (1.5s)", style = MaterialTheme.typography.bodySmall, color = Color.White)
                                Switch(checked = fadeOutEnabled, onCheckedChange = { fadeOutEnabled = it })
                            }
                        }
                    }
                }

                // Crop Aspect Ratio
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Aspect Ratio Crop", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VideoAspectOption.entries) { opt ->
                            FilterChip(
                                selected = aspectRatio == opt,
                                onClick = { aspectRatio = opt },
                                label = { Text(opt.label) }
                            )
                        }
                    }
                }

                // Playback Speed
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Speed", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlaybackSpeedOption.entries.forEach { opt ->
                            FilterChip(
                                selected = speed == opt,
                                onClick = { speed = opt },
                                label = { Text(opt.label) }
                            )
                        }
                    }
                }

                // Export Resolution
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Export Resolution (MP4 / H.264)", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportResolution.entries.forEach { res ->
                            FilterChip(
                                selected = resolution == res,
                                onClick = { resolution = res },
                                label = { Text(res.label) }
                            )
                        }
                    }
                }
            }
        }
    }

    when (val st = exportState) {
        VideoExportState.Idle -> Unit
        is VideoExportState.Running -> {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("Exporting Video") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(st.stageLabel, style = MaterialTheme.typography.bodyMedium)
                        LinearProgressIndicator(
                            progress = { st.progressPercent / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = {
                        exportEngine.cancelExport()
                        exportState = VideoExportState.Idle
                    }) { Text("Cancel Export") }
                }
            )
        }
        is VideoExportState.Success -> {
            AlertDialog(
                onDismissRequest = {
                    exportState = VideoExportState.Idle
                    viewModel.refreshPermissionAndLoad()
                    onBack()
                },
                icon = {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = { Text("Export Complete") },
                text = { Text("Saved \"${st.displayName}\" to Movies/Alpixia. Your original video is safe.") },
                confirmButton = {
                    Button(onClick = {
                        exportState = VideoExportState.Idle
                        viewModel.refreshPermissionAndLoad()
                        onBack()
                    }) { Text("Done") }
                }
            )
        }
        is VideoExportState.Failed -> {
            AlertDialog(
                onDismissRequest = { exportState = VideoExportState.Idle },
                title = { Text("Export Failed") },
                text = { Text(st.message) },
                confirmButton = {
                    Button(onClick = { exportState = VideoExportState.Idle }) { Text("OK") }
                }
            )
        }
    }
}
