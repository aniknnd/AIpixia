package com.example.features.photo_editor

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoFixOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.FolioApplication
import com.example.features.gallery.GalleryViewModel
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Composable
fun PhotoEditorScreen(
    sourceUri: Uri,
    viewModel: GalleryViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val mediaRepo = (context.applicationContext as FolioApplication).mediaStoreRepository
    val scope = rememberCoroutineScope()

    var basePreviewBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var renderedPreview by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var cropBasePreview by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var isLoadingImage by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }

    // Undo / Redo stacks
    var editState by remember { mutableStateOf(PhotoEditState()) }
    var undoStack by remember { mutableStateOf<List<PhotoEditState>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<PhotoEditState>>(emptyList()) }

    var activeTab by remember { mutableStateOf(EditorToolTab.FILTER) }
    var activeAdjustment by remember { mutableStateOf(0) }
    var showOriginal by remember { mutableStateOf(false) }

    // Drawing tool state
    var brushColor by remember { mutableStateOf(Color.White) }
    var brushSizeFraction by remember { mutableFloatStateOf(0.018f) }
    var isEraser by remember { mutableStateOf(false) }
    var liveStrokePoints by remember { mutableStateOf<List<DrawPoint>>(emptyList()) }
    var previewCanvasSize by remember { mutableStateOf(IntSize.Zero) }

    // Text tool state
    var showTextDialog by remember { mutableStateOf(false) }
    var textDraft by remember { mutableStateOf("") }
    var textColor by remember { mutableStateOf(Color.White) }
    var textBg by remember { mutableStateOf(false) }
    var textSizeSp by remember { mutableFloatStateOf(26f) }
    var textAlign by remember { mutableStateOf(TextAlignOption.CENTER) }
    var editingTextId by remember { mutableStateOf<Long?>(null) }

    // Interactive crop state
    val cropDraftState = remember(sourceUri) { mutableStateOf<CropRect?>(null) }
    var cropDraft by cropDraftState
    var cropAspectDraft by remember(sourceUri) { mutableStateOf(CropAspect.ORIGINAL) }
    var cropDrag by remember { mutableStateOf<CropDrag?>(null) }

    // Save dialogs
    var showSaveOptions by remember { mutableStateOf(false) }
    var showReplaceConfirm by remember { mutableStateOf(false) }

    fun pushState(next: PhotoEditState) {
        undoStack = (undoStack + editState).takeLast(30)
        redoStack = emptyList()
        editState = next
    }

    LaunchedEffect(sourceUri) {
        isLoadingImage = true
        basePreviewBitmap = PhotoProcessor.decodeOrientedBitmap(context, sourceUri, maxDimension = 1280)
        isLoadingImage = false
    }

    LaunchedEffect(basePreviewBitmap, editState) {
        val base = basePreviewBitmap ?: return@LaunchedEffect
        val next = withContext(Dispatchers.Default) {
            PhotoProcessor.renderEditedBitmap(base, editState)
        }
        renderedPreview = next
        // While cropping we must show the whole photo, not the already-cropped result.
        cropBasePreview = if (editState.cropRect != null) {
            withContext(Dispatchers.Default) {
                PhotoProcessor.renderEditedBitmap(base, editState.copy(cropRect = null))
            }
        } else next
    }

    LaunchedEffect(activeTab, editState.cropRect, editState.cropAspect) {
        if (activeTab == EditorToolTab.CROP) {
            cropDraftState.value = editState.cropRect ?: CropRect.FULL
            cropAspectDraft = editState.cropAspect
        }
    }

    /**
     * A pending crop selection must never be silently dropped when the user taps Save.
     * If they selected an area but did not press "Apply Crop", apply it now.
     */
    fun effectiveStateForExport(): PhotoEditState {
        val draft = cropDraftState.value
        return if (draft != null && draft.isValid && !draft.isFull && draft != editState.cropRect) {
            editState.copy(cropRect = draft, cropAspect = cropAspectDraft)
        } else editState
    }

    fun exportImage(replaceOriginal: Boolean) {
        val exportState = effectiveStateForExport()
        if (exportState !== editState) editState = exportState
        scope.launch {
            isExporting = true
            val result = withContext(Dispatchers.IO) {
                val fullRes = PhotoProcessor.decodeOrientedBitmap(context, sourceUri, maxDimension = 4096)
                    ?: return@withContext Result.failure<String>(IllegalStateException("Could not decode full-resolution image."))
                val processed = PhotoProcessor.renderEditedBitmap(fullRes, exportState)
                val outResult = if (replaceOriginal) {
                    mediaRepo.overwriteImage(sourceUri) { stream ->
                        PhotoProcessor.compressBitmap(processed, stream, quality = 94)
                    }.map { "Original photo updated." }
                } else {
                    val fileName = "Alpixia_${System.currentTimeMillis()}.jpg"
                    mediaRepo.saveImageToGallery(fileName, "image/jpeg", "Alpixia") { stream ->
                        PhotoProcessor.compressBitmap(processed, stream, quality = 94)
                    }.map { "Saved edited copy to Pictures/Alpixia." }
                }
                if (processed !== fullRes) processed.recycle()
                fullRes.recycle()
                outResult
            }
            isExporting = false
            result.onSuccess { msg ->
                viewModel.refreshPermissionAndLoad()
                viewModel.showMessage(msg)
                onBack()
            }.onFailure { err ->
                viewModel.showMessage(err.message ?: "Export failed.")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Top studio bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("photo_editor_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = {
                    if (undoStack.isNotEmpty()) {
                        redoStack = redoStack + editState
                        editState = undoStack.last()
                        undoStack = undoStack.dropLast(1)
                    }
                },
                enabled = undoStack.isNotEmpty()
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (undoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.3f)
                )
            }
            IconButton(
                onClick = {
                    if (redoStack.isNotEmpty()) {
                        undoStack = undoStack + editState
                        editState = redoStack.last()
                        redoStack = redoStack.dropLast(1)
                    }
                },
                enabled = redoStack.isNotEmpty()
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (redoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.3f)
                )
            }
            IconButton(
                onClick = { pushState(PhotoEditState()) },
                enabled = editState.hasChanges
            ) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = "Reset all edits",
                    tint = if (editState.hasChanges) Color.White else Color.White.copy(alpha = 0.3f)
                )
            }
            IconButton(
                onClick = { showOriginal = !showOriginal },
                enabled = editState.hasChanges
            ) {
                Icon(
                    Icons.Filled.Compare,
                    contentDescription = "Before/after comparison",
                    tint = if (showOriginal) MaterialTheme.colorScheme.primary else Color.White
                )
            }
            Button(
                onClick = { showSaveOptions = true },
                enabled = !isExporting && basePreviewBitmap != null,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier
                    .padding(start = 4.dp, end = 6.dp)
                    .testTag("photo_editor_save_button")
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save")
            }
        }

        // Main preview canvas
    var textDragStartState by remember { mutableStateOf<PhotoEditState?>(null) }

    val displayedBitmap = when {
        activeTab == EditorToolTab.CROP -> cropBasePreview ?: renderedPreview ?: basePreviewBitmap
        showOriginal -> basePreviewBitmap
        else -> renderedPreview ?: basePreviewBitmap
    }

    Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .onSizeChanged { previewCanvasSize = it }
                .pointerInput(activeTab, brushColor, brushSizeFraction, isEraser, editState, displayedBitmap) {
                    if (activeTab == EditorToolTab.CROP) {
                        val image = displayedBitmap
                        val vp = if (image != null) computeCropViewport(previewCanvasSize, image.width, image.height) else null
                        if (vp != null && image != null) {
                            val normRatio = when (val r = cropAspectDraft.ratio) {
                                null, -1f -> null
                                else -> r / (image.width.toFloat() / image.height.toFloat())
                            }
                            val handleRadius = 24.dp.toPx()
                            detectDragGestures(
                                onDragStart = { start ->
                                    val np = screenToCropNorm(start, vp)
                                    val current = cropDraftState.value ?: CropRect.FULL
                                    val mode = hitTestCropHandle(
                                        start, current, vp, handleRadius,
                                        allowEdges = cropAspectDraft == CropAspect.FREE,
                                    )
                                    val anchor = when (mode) {
                                        CropDragMode.MOVE, CropDragMode.EDGE_LEFT, CropDragMode.EDGE_TOP,
                                        CropDragMode.EDGE_RIGHT, CropDragMode.EDGE_BOTTOM -> Offset.Zero
                                        CropDragMode.CORNER_TL -> Offset(current.right, current.bottom)
                                        CropDragMode.CORNER_TR -> Offset(current.left, current.bottom)
                                        CropDragMode.CORNER_BL -> Offset(current.right, current.top)
                                        CropDragMode.CORNER_BR, CropDragMode.NEW -> np
                                    }
                                    cropDrag = CropDrag(mode, start, anchor, current)
                                    if (mode == CropDragMode.NEW) {
                                        cropDraftState.value = CropRect(np.x, np.y, np.x, np.y)
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val drag = cropDrag
                                    if (drag != null) {
                                        val np = screenToCropNorm(change.position, vp)
                                        cropDraftState.value = when (drag.mode) {
                                            CropDragMode.MOVE -> moveCropRect(
                                                drag.startRect,
                                                (change.position.x - drag.startPoint.x) / vp.width,
                                                (change.position.y - drag.startPoint.y) / vp.height,
                                            )
                                            CropDragMode.NEW -> resizeCropRect(
                                                drag.normalizedAnchor, np, normRatio
                                            )
                                            CropDragMode.CORNER_TL, CropDragMode.CORNER_TR,
                                            CropDragMode.CORNER_BL, CropDragMode.CORNER_BR -> resizeCropRect(
                                                drag.normalizedAnchor, np, normRatio
                                            )
                                            CropDragMode.EDGE_LEFT, CropDragMode.EDGE_TOP,
                                            CropDragMode.EDGE_RIGHT, CropDragMode.EDGE_BOTTOM -> resizeCropEdge(
                                                drag.mode, drag.startRect, np
                                            )
                                        }
                                    }
                                },
                                onDragEnd = { cropDrag = null },
                                onDragCancel = { cropDrag = null },
                            )
                        }
                    } else if (activeTab == EditorToolTab.DRAW) {
                        detectDragGestures(
                            onDragStart = { pos ->
                                if (size.width > 0 && size.height > 0) {
                                    liveStrokePoints = listOf(DrawPoint(pos.x / size.width, pos.y / size.height))
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                if (size.width > 0 && size.height > 0) {
                                    val pt = DrawPoint(
                                        (change.position.x / size.width).coerceIn(0f, 1f),
                                        (change.position.y / size.height).coerceIn(0f, 1f)
                                    )
                                    liveStrokePoints = liveStrokePoints + pt
                                }
                            },
                            onDragEnd = {
                                if (liveStrokePoints.size >= 2) {
                                    val stroke = DrawStroke(
                                        points = liveStrokePoints,
                                        colorArgb = brushColor.toArgb(),
                                        strokeWidthFraction = brushSizeFraction,
                                        isEraser = isEraser,
                                    )
                                    pushState(editState.copy(drawStrokes = editState.drawStrokes + stroke))
                                }
                                liveStrokePoints = emptyList()
                            },
                            onDragCancel = { liveStrokePoints = emptyList() }
                        )
                    } else if (activeTab == EditorToolTab.TEXT && editState.textOverlays.isNotEmpty()) {
                        detectDragGestures(
                            onDragStart = {
                                textDragStartState = editState
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                if (size.width > 0 && size.height > 0) {
                                    val last = editState.textOverlays.last()
                                    val updated = last.copy(
                                        normX = (last.normX + dragAmount.x / size.width).coerceIn(0.08f, 0.92f),
                                        normY = (last.normY + dragAmount.y / size.height).coerceIn(0.08f, 0.92f),
                                    )
                                    editState = editState.copy(
                                        textOverlays = editState.textOverlays.dropLast(1) + updated
                                    )
                                }
                            },
                            onDragEnd = {
                                textDragStartState?.let { prev ->
                                    if (prev != editState) {
                                        undoStack = (undoStack + prev).takeLast(30)
                                        redoStack = emptyList()
                                    }
                                }
                                textDragStartState = null
                            },
                            onDragCancel = {
                                textDragStartState?.let { editState = it }
                                textDragStartState = null
                            }
                        )
                    } else {
                        detectTapGestures(
                            onLongPress = { showOriginal = true },
                            onPress = {
                                tryAwaitRelease()
                                showOriginal = false
                            }
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (isLoadingImage) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            } else if (displayedBitmap != null) {
                Image(
                    bitmap = displayedBitmap.asImageBitmap(),
                    contentDescription = "Photo preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text("Unable to load image", color = Color.White.copy(alpha = 0.7f))
            }

            // Interactive crop selection overlay
            if (activeTab == EditorToolTab.CROP && cropDraft != null && displayedBitmap != null && !isLoadingImage) {
                val vp = computeCropViewport(previewCanvasSize, displayedBitmap.width, displayedBitmap.height)
                if (vp != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cr = cropDraft ?: return@Canvas
                        val l = vp.left + cr.left * vp.width
                        val t = vp.top + cr.top * vp.height
                        val r = vp.left + cr.right * vp.width
                        val b = vp.top + cr.bottom * vp.height
                        val dim = Color(0x99000000)

                        drawRect(dim, topLeft = Offset(0f, 0f), size = Size(size.width, max(0f, t)))
                        drawRect(dim, topLeft = Offset(0f, b), size = Size(size.width, max(0f, size.height - b)))
                        drawRect(dim, topLeft = Offset(0f, t), size = Size(max(0f, l), max(0f, b - t)))
                        drawRect(dim, topLeft = Offset(r, t), size = Size(max(0f, size.width - r), max(0f, b - t)))

                        drawRect(
                            color = Color.White,
                            topLeft = Offset(l, t),
                            size = Size(max(0f, r - l), max(0f, b - t)),
                            style = Stroke(width = 1.5.dp.toPx()),
                        )

                        val grid = Color.White.copy(alpha = 0.45f)
                        for (i in 1..2) {
                            val gx = l + (r - l) * i / 3f
                            val gy = t + (b - t) * i / 3f
                            drawLine(grid, Offset(gx, t), Offset(gx, b), 1.dp.toPx())
                            drawLine(grid, Offset(l, gy), Offset(r, gy), 1.dp.toPx())
                        }

                        val hs = 7.dp.toPx()
                        listOf(Offset(l, t), Offset(r, t), Offset(l, b), Offset(r, b)).forEach { h ->
                            drawRect(Color.White, Offset(h.x - hs, h.y - hs), Size(hs * 2f, hs * 2f))
                            drawRect(
                                Color(0xFF7C8CFF),
                                Offset(h.x - hs / 2f, h.y - hs / 2f),
                                Size(hs, hs),
                            )
                        }
                    }
                }
            }

            // Live brush stroke preview while dragging
            if (liveStrokePoints.size >= 2) {
                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                    val path = androidx.compose.ui.graphics.Path()
                    liveStrokePoints.forEachIndexed { idx, pt ->
                        val x = pt.normX * size.width
                        val y = pt.normY * size.height
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = if (isEraser) Color.White.copy(alpha = 0.45f) else brushColor,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = (brushSizeFraction * size.minDimension).coerceAtLeast(4f),
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            join = androidx.compose.ui.graphics.StrokeJoin.Round
                        )
                    )
                }
            }

            if (showOriginal && editState.hasChanges) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xCC000000),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                ) {
                    Text(
                        "ORIGINAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Active tool controls panel
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 6.dp)
            ) {
                when (activeTab) {
                    EditorToolTab.CROP -> CropToolPanel(
                        cropAspect = cropAspectDraft,
                        hasSelection = cropDraft?.isValid == true,
                        onRotate = {
                            cropDraftState.value = CropRect.FULL
                            pushState(editState.copy(rotationDegrees = (editState.rotationDegrees + 90) % 360))
                        },
                        onFlipHorizontal = {
                            cropDraftState.value = CropRect.FULL
                            pushState(editState.copy(flipHorizontal = !editState.flipHorizontal))
                        },
                        onFlipVertical = {
                            cropDraftState.value = CropRect.FULL
                            pushState(editState.copy(flipVertical = !editState.flipVertical))
                        },
                        onAspectChange = { aspect ->
                            cropAspectDraft = aspect
                            val img = cropBasePreview ?: basePreviewBitmap
                            if (img != null) {
                                cropDraftState.value = fitCropToAspect(
                                    cropDraft ?: CropRect.FULL,
                                    aspect,
                                    img.width.toFloat() / img.height.toFloat(),
                                )
                            }
                        },
                        onApply = {
                            val rect = cropDraft
                            if (rect != null && rect.isValid) {
                                pushState(
                                    editState.copy(
                                        cropRect = if (rect.isFull) null else rect,
                                        cropAspect = cropAspectDraft,
                                    )
                                )
                                viewModel.showMessage("Crop applied")
                            } else {
                                viewModel.showMessage("Select an area first, then apply")
                            }
                        },
                        onReset = {
                            cropAspectDraft = CropAspect.ORIGINAL
                            cropDraftState.value = CropRect.FULL
                            if (editState.cropRect != null || editState.cropAspect != CropAspect.ORIGINAL) {
                                pushState(editState.copy(cropRect = null, cropAspect = CropAspect.ORIGINAL))
                            }
                        },
                    )
                    EditorToolTab.ADJUST -> AdjustToolPanel(
                        adjustments = editState.adjustments,
                        activeIndex = activeAdjustment,
                        onSelectIndex = { activeAdjustment = it },
                        onChange = { nextAdj -> editState = editState.copy(adjustments = nextAdj) },
                        onCommit = { prev ->
                            if (prev != editState.adjustments) {
                                undoStack = (undoStack + editState.copy(adjustments = prev)).takeLast(30)
                                redoStack = emptyList()
                            }
                        }
                    )
                    EditorToolTab.FILTER -> FilterToolPanel(
                        selected = editState.filter,
                        onSelect = { pushState(editState.copy(filter = it)) }
                    )
                    EditorToolTab.TEXT -> TextToolPanel(
                        overlays = editState.textOverlays,
                        onAdd = {
                            editingTextId = null
                            textDraft = ""
                            textColor = Color.White
                            textBg = false
                            textSizeSp = 26f
                            textAlign = TextAlignOption.CENTER
                            showTextDialog = true
                        },
                        onEdit = { item ->
                            editingTextId = item.id
                            textDraft = item.text
                            textColor = Color(item.colorArgb)
                            textBg = item.hasBackground
                            textSizeSp = item.sizeSp
                            textAlign = item.alignment
                            showTextDialog = true
                        },
                        onDelete = { id ->
                            pushState(editState.copy(textOverlays = editState.textOverlays.filterNot { it.id == id }))
                        }
                    )
                    EditorToolTab.DRAW -> DrawToolPanel(
                        selectedColor = brushColor,
                        brushSize = brushSizeFraction,
                        isEraser = isEraser,
                        strokeCount = editState.drawStrokes.size,
                        onSelectColor = {
                            isEraser = false
                            brushColor = it
                        },
                        onChangeSize = { brushSizeFraction = it },
                        onToggleEraser = { isEraser = !isEraser },
                        onClear = { pushState(editState.copy(drawStrokes = emptyList())) }
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Bottom tool bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    EditorToolTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            EditorToolTab.CROP -> Icons.Filled.Crop
                            EditorToolTab.ADJUST -> Icons.Filled.Tune
                            EditorToolTab.FILTER -> Icons.Filled.FilterVintage
                            EditorToolTab.TEXT -> Icons.Filled.TextFields
                            EditorToolTab.DRAW -> Icons.Filled.Brush
                        }
                        val selected = tab == activeTab
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                                .clickable { activeTab = tab }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("photo_tool_${tab.name.lowercase()}")
                        ) {
                            Icon(
                                icon,
                                contentDescription = tab.label,
                                tint = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (isExporting) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Exporting Photo") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    Text("Applying full-resolution edits and saving to Gallery...")
                }
            },
            confirmButton = {}
        )
    }

    if (showTextDialog) {
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            title = { Text(if (editingTextId == null) "Add Text" else "Edit Text") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = textDraft,
                        onValueChange = { textDraft = it },
                        label = { Text("Overlay text") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Size: ${textSizeSp.toInt()} sp", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = textSizeSp,
                        onValueChange = { textSizeSp = it },
                        valueRange = 14f..56f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextAlignOption.entries.forEach { opt ->
                            FilterChip(
                                selected = textAlign == opt,
                                onClick = { textAlign = opt },
                                label = { Text(opt.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EditorColorPalette.forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        width = if (textColor == c) 2.5.dp else 1.dp,
                                        color = if (textColor == c) MaterialTheme.colorScheme.primary else Color.Gray,
                                        shape = CircleShape
                                    )
                                    .clickable { textColor = c }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Text background pill", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = textBg, onCheckedChange = { textBg = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (textDraft.isNotBlank()) {
                            val list = if (editingTextId != null) {
                                editState.textOverlays.map {
                                    if (it.id == editingTextId) it.copy(
                                        text = textDraft,
                                        colorArgb = textColor.toArgb(),
                                        sizeSp = textSizeSp,
                                        hasBackground = textBg,
                                        alignment = textAlign,
                                    ) else it
                                }
                            } else {
                                editState.textOverlays + TextOverlayItem(
                                    text = textDraft,
                                    colorArgb = textColor.toArgb(),
                                    sizeSp = textSizeSp,
                                    hasBackground = textBg,
                                    alignment = textAlign,
                                )
                            }
                            pushState(editState.copy(textOverlays = list))
                        }
                        showTextDialog = false
                    }
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showTextDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSaveOptions) {
        AlertDialog(
            onDismissRequest = { showSaveOptions = false },
            title = { Text("Save Edited Photo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Alpixia protects your original photo by default. Choose how to save this edit:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            showSaveOptions = false
                            exportImage(replaceOriginal = false)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save as New Copy")
                    }
                    OutlinedButton(
                        onClick = {
                            showSaveOptions = false
                            showReplaceConfirm = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Replace Original")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSaveOptions = false }) { Text("Cancel") }
            }
        )
    }

    if (showReplaceConfirm) {
        ConfirmActionDialog(
            title = "Overwrite original photo?",
            message = "This permanently replaces the original image file on your device and cannot be undone.",
            confirmLabel = "Replace Original",
            isDestructive = true,
            onConfirm = {
                showReplaceConfirm = false
                exportImage(replaceOriginal = true)
            },
            onDismiss = { showReplaceConfirm = false }
        )
    }
}

@Composable
private fun CropToolPanel(
    cropAspect: CropAspect,
    hasSelection: Boolean,
    onRotate: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onAspectChange: (CropAspect) -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "Drag inside to move • drag a corner to resize • drag outside to start a new area",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.72f),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onRotate, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Rotate")
            }
            OutlinedButton(onClick = onFlipHorizontal, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Flip H")
            }
            OutlinedButton(onClick = onFlipVertical, modifier = Modifier.weight(1f)) {
                Text("Flip V")
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CropAspect.entries) { aspect ->
                FilterChip(
                    selected = cropAspect == aspect,
                    onClick = { onAspectChange(aspect) },
                    label = { Text(aspect.label) }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onApply,
                enabled = hasSelection,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Apply Crop")
            }
            TextButton(onClick = onReset) { Text("Reset") }
        }
    }
}

@Composable
private fun AdjustToolPanel(
    adjustments: AdjustmentValues,
    activeIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onChange: (AdjustmentValues) -> Unit,
    onCommit: (AdjustmentValues) -> Unit,
) {
    val labels = listOf(
        "Brightness", "Contrast", "Saturation", "Exposure",
        "Warmth", "Sharpness", "Highlights", "Shadows"
    )
    var snapshotBeforeDrag by remember(activeIndex) { mutableStateOf(adjustments) }
    val currentVal = when (activeIndex) {
        0 -> adjustments.brightness
        1 -> adjustments.contrast
        2 -> adjustments.saturation
        3 -> adjustments.exposure
        4 -> adjustments.warmth
        5 -> adjustments.sharpness
        6 -> adjustments.highlights
        else -> adjustments.shadows
    }
    val range = if (activeIndex == 5) 0f..1f else -1f..1f

    fun apply(v: Float): AdjustmentValues = when (activeIndex) {
        0 -> adjustments.copy(brightness = v)
        1 -> adjustments.copy(contrast = v)
        2 -> adjustments.copy(saturation = v)
        3 -> adjustments.copy(exposure = v)
        4 -> adjustments.copy(warmth = v)
        5 -> adjustments.copy(sharpness = v)
        6 -> adjustments.copy(highlights = v)
        else -> adjustments.copy(shadows = v)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "${labels[activeIndex]}: ${(currentVal * 100).toInt()}",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )
            TextButton(onClick = {
                onCommit(adjustments)
                onChange(apply(0f))
            }) { Text("Reset") }
        }
        Slider(
            value = currentVal,
            onValueChange = { v ->
                onChange(apply(v))
            },
            onValueChangeFinished = {
                onCommit(snapshotBeforeDrag)
                snapshotBeforeDrag = adjustments
            },
            valueRange = range,
            modifier = Modifier.fillMaxWidth()
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(labels.indices.toList()) { idx ->
                FilterChip(
                    selected = idx == activeIndex,
                    onClick = {
                        snapshotBeforeDrag = adjustments
                        onSelectIndex(idx)
                    },
                    label = { Text(labels[idx]) }
                )
            }
        }
    }
}

@Composable
private fun FilterToolPanel(
    selected: FilterPreset,
    onSelect: (FilterPreset) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(FilterPreset.entries) { preset ->
            val isSelected = preset == selected
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else Color(0xFF212633),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .border(
                        width = if (isSelected) 1.5.dp else 0.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelect(preset) }
            ) {
                Text(
                    text = preset.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun TextToolPanel(
    overlays: List<TextOverlayItem>,
    onAdd: () -> Unit,
    onEdit: (TextOverlayItem) -> Unit,
    onDelete: (Long) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (overlays.isEmpty()) "Tap Add Text to place a caption"
                else "Drag on the photo to move the latest text",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f)
            )
            Button(onClick = onAdd, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Text")
            }
        }
        if (overlays.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(overlays, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF212633),
                        modifier = Modifier.clickable { onEdit(item) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                        ) {
                            Text(
                                item.text.take(16),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                            IconButton(onClick = { onDelete(item.id) }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete text",
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawToolPanel(
    selectedColor: Color,
    brushSize: Float,
    isEraser: Boolean,
    strokeCount: Int,
    onSelectColor: (Color) -> Unit,
    onChangeSize: (Float) -> Unit,
    onToggleEraser: () -> Unit,
    onClear: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Brush", style = MaterialTheme.typography.labelMedium, color = Color.White)
            Slider(
                value = brushSize,
                onValueChange = onChangeSize,
                valueRange = 0.006f..0.055f,
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = isEraser,
                onClick = onToggleEraser,
                leadingIcon = {
                    Icon(Icons.Outlined.AutoFixOff, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text("Eraser") }
            )
            if (strokeCount > 0) {
                TextButton(onClick = onClear) { Text("Clear") }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(EditorColorPalette) { color ->
                val selected = !isEraser && color == selectedColor
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                        .clickable { onSelectColor(color) }
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Crop interaction helpers
// ---------------------------------------------------------------------------

private enum class CropDragMode {
    MOVE, NEW,
    CORNER_TL, CORNER_TR, CORNER_BL, CORNER_BR,
    EDGE_LEFT, EDGE_TOP, EDGE_RIGHT, EDGE_BOTTOM,
}

private data class CropDrag(
    val mode: CropDragMode,
    val startPoint: Offset,
    val normalizedAnchor: Offset,
    val startRect: CropRect,
)

private data class CropViewport(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

/** Where the image is actually drawn inside the preview box (ContentScale.Fit). */
private fun computeCropViewport(canvas: IntSize, imageWidth: Int, imageHeight: Int): CropViewport? {
    if (canvas.width <= 0 || canvas.height <= 0 || imageWidth <= 0 || imageHeight <= 0) return null
    val scale = min(canvas.width.toFloat() / imageWidth, canvas.height.toFloat() / imageHeight)
    val w = imageWidth * scale
    val h = imageHeight * scale
    return CropViewport((canvas.width - w) / 2f, (canvas.height - h) / 2f, w, h)
}

private fun screenToCropNorm(point: Offset, vp: CropViewport): Offset = Offset(
    ((point.x - vp.left) / vp.width).coerceIn(0f, 1f),
    ((point.y - vp.top) / vp.height).coerceIn(0f, 1f),
)

private fun hitTestCropHandle(
    point: Offset,
    rect: CropRect,
    vp: CropViewport,
    radius: Float,
    allowEdges: Boolean,
): CropDragMode {
    fun sx(n: Float) = vp.left + n * vp.width
    fun sy(n: Float) = vp.top + n * vp.height

    val corners = arrayOf(
        CropDragMode.CORNER_TL to Offset(sx(rect.left), sy(rect.top)),
        CropDragMode.CORNER_TR to Offset(sx(rect.right), sy(rect.top)),
        CropDragMode.CORNER_BL to Offset(sx(rect.left), sy(rect.bottom)),
        CropDragMode.CORNER_BR to Offset(sx(rect.right), sy(rect.bottom)),
    )
    for ((mode, pos) in corners) {
        if ((point - pos).getDistance() <= radius) return mode
    }
    if (allowEdges) {
        if (abs(point.x - sx(rect.left)) <= radius && point.y in sy(rect.top)..sy(rect.bottom)) {
            return CropDragMode.EDGE_LEFT
        }
        if (abs(point.x - sx(rect.right)) <= radius && point.y in sy(rect.top)..sy(rect.bottom)) {
            return CropDragMode.EDGE_RIGHT
        }
        if (abs(point.y - sy(rect.top)) <= radius && point.x in sx(rect.left)..sx(rect.right)) {
            return CropDragMode.EDGE_TOP
        }
        if (abs(point.y - sy(rect.bottom)) <= radius && point.x in sx(rect.left)..sx(rect.right)) {
            return CropDragMode.EDGE_BOTTOM
        }
    }
    if (point.x in sx(rect.left)..sx(rect.right) && point.y in sy(rect.top)..sy(rect.bottom)) {
        return CropDragMode.MOVE
    }
    return CropDragMode.NEW
}

private fun moveCropRect(rect: CropRect, dx: Float, dy: Float): CropRect {
    val w = rect.width
    val h = rect.height
    val left = (rect.left + dx).coerceIn(0f, max(0f, 1f - w))
    val top = (rect.top + dy).coerceIn(0f, max(0f, 1f - h))
    return CropRect(left, top, left + w, top + h)
}

/** Resizes from a fixed anchor (the opposite corner) towards the pointer. */
private fun resizeCropRect(anchor: Offset, pointer: Offset, normRatio: Float?): CropRect {
    val ax = anchor.x.coerceIn(0f, 1f)
    val ay = anchor.y.coerceIn(0f, 1f)
    val px = pointer.x.coerceIn(0f, 1f)
    val py = pointer.y.coerceIn(0f, 1f)

    var w = abs(px - ax).coerceAtLeast(0.02f)
    var h = abs(py - ay).coerceAtLeast(0.02f)

    if (normRatio != null && normRatio > 0f) {
        // Keep the selected aspect ratio while never leaving the image bounds.
        if (w / h < normRatio) w = h * normRatio else h = w / normRatio
        val maxW = if (px >= ax) 1f - ax else ax
        val maxH = if (py >= ay) 1f - ay else ay
        val k = minOf(1f, maxW / w, maxH / h)
        w *= k
        h *= k
    } else {
        w = min(w, if (px >= ax) 1f - ax else ax).coerceAtLeast(0.02f)
        h = min(h, if (py >= ay) 1f - ay else ay).coerceAtLeast(0.02f)
    }

    val sx = if (px >= ax) 1f else -1f
    val sy = if (py >= ay) 1f else -1f
    val rightX = (ax + sx * w).coerceIn(0f, 1f)
    val bottomY = (ay + sy * h).coerceIn(0f, 1f)
    return CropRect(
        left = min(ax, rightX),
        top = min(ay, bottomY),
        right = max(ax, rightX),
        bottom = max(ay, bottomY),
    )
}

private fun resizeCropEdge(mode: CropDragMode, start: CropRect, pointer: Offset): CropRect = when (mode) {
    CropDragMode.EDGE_LEFT -> start.copy(left = pointer.x.coerceIn(0f, start.right - 0.02f))
    CropDragMode.EDGE_RIGHT -> start.copy(right = pointer.x.coerceIn(start.left + 0.02f, 1f))
    CropDragMode.EDGE_TOP -> start.copy(top = pointer.y.coerceIn(0f, start.bottom - 0.02f))
    CropDragMode.EDGE_BOTTOM -> start.copy(bottom = pointer.y.coerceIn(start.top + 0.02f, 1f))
    else -> start
}

private fun fitCropToAspect(rect: CropRect, aspect: CropAspect, imageAspect: Float): CropRect {
    if (aspect == CropAspect.ORIGINAL) return CropRect.FULL
    val r = aspect.ratio ?: return rect // FREE keeps the current selection
    if (r <= 0f) return rect

    val normRatio = r / imageAspect
    var w = rect.width
    var h = rect.height
    if (w / h < normRatio) w = h * normRatio else h = w / normRatio
    if (w > 1f) {
        w = 1f
        h = w / normRatio
    }
    if (h > 1f) {
        h = 1f
        w = h * normRatio
    }
    val cx = (rect.left + rect.right) / 2f
    val cy = (rect.top + rect.bottom) / 2f
    val left = (cx - w / 2f).coerceIn(0f, 1f - w)
    val top = (cy - h / 2f).coerceIn(0f, 1f - h)
    return CropRect(left, top, left + w, top + h)
}
