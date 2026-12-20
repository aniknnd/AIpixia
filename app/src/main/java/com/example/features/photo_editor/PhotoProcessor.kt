package com.example.features.photo_editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

object PhotoProcessor {

    suspend fun decodeOrientedBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int,
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sample = 1
            val largest = max(bounds.outWidth, bounds.outHeight)
            while (largest / sample > maxDimension * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return@runCatching null

            val exifRotation = readExifOrientationDegrees(context, uri)
            val scaled = scaleDownIfNeeded(raw, maxDimension)
            if (exifRotation != 0f) {
                val m = Matrix().apply { postRotate(exifRotation) }
                val rotated = Bitmap.createBitmap(scaled, 0, 0, scaled.width, scaled.height, m, true)
                if (rotated !== scaled && scaled !== raw) scaled.recycle()
                if (rotated !== raw) raw.recycle()
                rotated
            } else {
                if (scaled !== raw) raw.recycle()
                scaled
            }
        }.getOrNull()
    }

    private fun readExifOrientationDegrees(context: Context, uri: Uri): Float {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / largest.toFloat()
        val w = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    fun buildColorMatrix(filter: FilterPreset, adj: AdjustmentValues): ColorMatrix {
        val result = ColorMatrix()

        // 1. Filter preset base matrix
        when (filter) {
            FilterPreset.ORIGINAL -> Unit
            FilterPreset.NATURAL -> {
                result.postConcat(saturationMatrix(1.12f))
                result.postConcat(contrastBrightnessMatrix(1.06f, 6f))
            }
            FilterPreset.WARM -> {
                result.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.10f, 0f, 0f, 0f, 8f,
                            0f, 1.02f, 0f, 0f, 2f,
                            0f, 0f, 0.88f, 0f, -6f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            FilterPreset.COOL -> {
                result.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            0.90f, 0f, 0f, 0f, -4f,
                            0f, 1.02f, 0f, 0f, 4f,
                            0f, 0f, 1.14f, 0f, 10f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            FilterPreset.VINTAGE -> {
                result.postConcat(saturationMatrix(0.70f))
                result.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.08f, 0.08f, 0f, 0f, 14f,
                            0.04f, 0.96f, 0.04f, 0f, 8f,
                            0f, 0.05f, 0.78f, 0f, 12f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            FilterPreset.BW -> {
                result.postConcat(saturationMatrix(0f))
                result.postConcat(contrastBrightnessMatrix(1.16f, -4f))
            }
            FilterPreset.CINEMATIC -> {
                result.postConcat(saturationMatrix(0.86f))
                result.postConcat(contrastBrightnessMatrix(1.18f, -10f))
                result.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.05f, 0f, 0f, 0f, 4f,
                            0f, 0.99f, 0f, 0f, 0f,
                            0f, 0f, 1.08f, 0f, 12f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            FilterPreset.SOFT -> {
                result.postConcat(saturationMatrix(0.92f))
                result.postConcat(contrastBrightnessMatrix(0.92f, 14f))
            }
        }

        // 2. Exposure (multiplicative gain in EV-like steps)
        if (adj.exposure != 0f) {
            val gain = 2f.pow(adj.exposure * 1.1f)
            result.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        gain, 0f, 0f, 0f, 0f,
                        0f, gain, 0f, 0f, 0f,
                        0f, 0f, gain, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // 3. Brightness & Contrast
        if (adj.brightness != 0f || adj.contrast != 0f) {
            val contrastScale = (1f + adj.contrast * 0.7f).coerceIn(0.3f, 2.2f)
            val brightnessShift = adj.brightness * 85f
            result.postConcat(contrastBrightnessMatrix(contrastScale, brightnessShift))
        }

        // 4. Saturation
        if (adj.saturation != 0f) {
            result.postConcat(saturationMatrix((1f + adj.saturation).coerceIn(0f, 2.2f)))
        }

        // 5. Warmth (red/blue balance)
        if (adj.warmth != 0f) {
            val w = adj.warmth * 26f
            result.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1f, 0f, 0f, 0f, w,
                        0f, 1f, 0f, 0f, w * 0.15f,
                        0f, 0f, 1f, 0f, -w,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        return result
    }

    private fun saturationMatrix(sat: Float): ColorMatrix = ColorMatrix().apply { setSaturation(sat) }

    private fun contrastBrightnessMatrix(scale: Float, translate: Float): ColorMatrix {
        val offset = translate + (1f - scale) * 127.5f
        return ColorMatrix(
            floatArrayOf(
                scale, 0f, 0f, 0f, offset,
                0f, scale, 0f, 0f, offset,
                0f, 0f, scale, 0f, offset,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    /**
     * Renders the complete edit state into a real Bitmap containing all pixels changes:
     * rotate, flip, crop aspect, color matrix, highlights/shadows curve, sharpness kernel,
     * drawing/eraser strokes, and text overlays.
     */
    fun renderEditedBitmap(source: Bitmap, state: PhotoEditState): Bitmap {
        // Step 1: Rotate & flip
        val transform = Matrix().apply {
            postRotate((state.rotationDegrees % 360).toFloat())
            postScale(
                if (state.flipHorizontal) -1f else 1f,
                if (state.flipVertical) -1f else 1f
            )
        }
        val oriented = Bitmap.createBitmap(source, 0, 0, source.width, source.height, transform, true)

        // Step 2: Aspect crop centered
        val cropped = applyAspectCrop(oriented, state.cropAspect)
        if (cropped !== oriented && oriented !== source) oriented.recycle()

        // Step 3: Filter + Color adjustments (deterministic 4x5 ColorMatrix applied directly)
        val output = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawBitmap(cropped, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        if (cropped !== source) cropped.recycle()

        if (state.filter != FilterPreset.ORIGINAL ||
            state.adjustments.brightness != 0f ||
            state.adjustments.contrast != 0f ||
            state.adjustments.saturation != 0f ||
            state.adjustments.exposure != 0f ||
            state.adjustments.warmth != 0f
        ) {
            applyColorMatrixInPlace(output, buildColorMatrix(state.filter, state.adjustments))
        }

        // Step 4: Highlights & Shadows tonal curve LUT
        if (abs(state.adjustments.highlights) > 0.01f || abs(state.adjustments.shadows) > 0.01f) {
            applyToneCurveInPlace(output, state.adjustments.highlights, state.adjustments.shadows)
        }

        // Step 5: Unsharp-style subtle sharpening
        val finalBitmap = if (state.adjustments.sharpness > 0.02f) {
            applySharpen(output, state.adjustments.sharpness).also {
                if (it !== output) output.recycle()
            }
        } else output

        val overlayCanvas = Canvas(finalBitmap)

        // Step 6: Drawing layer (so eraser only erases drawing strokes, not the photo!)
        if (state.drawStrokes.isNotEmpty()) {
            val drawLayer = Bitmap.createBitmap(finalBitmap.width, finalBitmap.height, Bitmap.Config.ARGB_8888)
            val drawCanvas = Canvas(drawLayer)
            val minSide = min(finalBitmap.width, finalBitmap.height).toFloat()

            for (stroke in state.drawStrokes) {
                if (stroke.points.isEmpty()) continue
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    strokeWidth = (stroke.strokeWidthFraction * minSide).coerceAtLeast(3f)
                    if (stroke.isEraser) {
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                    } else {
                        color = stroke.colorArgb
                    }
                }
                val path = Path()
                stroke.points.forEachIndexed { idx, pt ->
                    val px = pt.normX * finalBitmap.width
                    val py = pt.normY * finalBitmap.height
                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawCanvas.drawPath(path, paint)
            }
            overlayCanvas.drawBitmap(drawLayer, 0f, 0f, null)
            drawLayer.recycle()
        }

        // Step 7: Text overlays
        for (item in state.textOverlays) {
            if (item.text.isBlank()) continue
            val scaledSize = (item.sizeSp / 360f) * min(finalBitmap.width, finalBitmap.height).coerceAtLeast(320)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = item.colorArgb
                textSize = scaledSize.coerceAtLeast(18f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = when (item.alignment) {
                    TextAlignOption.LEFT -> Paint.Align.LEFT
                    TextAlignOption.CENTER -> Paint.Align.CENTER
                    TextAlignOption.RIGHT -> Paint.Align.RIGHT
                }
                if (!item.hasBackground) {
                    setShadowLayer(scaledSize * 0.14f, 0f, scaledSize * 0.06f, Color.argb(170, 0, 0, 0))
                }
            }
            val lines = item.text.split("\n")
            val lineHeight = textPaint.fontSpacing
            val centerX = item.normX * finalBitmap.width
            val startY = item.normY * finalBitmap.height - ((lines.size - 1) * lineHeight) / 2f

            if (item.hasBackground) {
                val maxWidth = lines.maxOfOrNull { textPaint.measureText(it) } ?: 0f
                val padX = scaledSize * 0.45f
                val padY = scaledSize * 0.30f
                val left = when (item.alignment) {
                    TextAlignOption.LEFT -> centerX - padX
                    TextAlignOption.CENTER -> centerX - maxWidth / 2f - padX
                    TextAlignOption.RIGHT -> centerX - maxWidth - padX
                }
                val top = startY + textPaint.ascent() - padY
                val bottom = startY + (lines.size - 1) * lineHeight + textPaint.descent() + padY
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(178, 12, 14, 20)
                }
                overlayCanvas.drawRoundRect(
                    RectF(left, top, left + maxWidth + padX * 2f, bottom),
                    scaledSize * 0.3f,
                    scaledSize * 0.3f,
                    bgPaint
                )
            }
            lines.forEachIndexed { idx, line ->
                overlayCanvas.drawText(line, centerX, startY + idx * lineHeight, textPaint)
            }
        }

        return finalBitmap
    }

    private fun applyAspectCrop(bitmap: Bitmap, aspect: CropAspect): Bitmap {
        val ratio = aspect.ratio
        if (ratio == null || ratio <= 0f) return bitmap
        val w = bitmap.width
        val h = bitmap.height
        val current = w.toFloat() / h.toFloat()
        if (abs(current - ratio) < 0.01f) return bitmap
        return if (current > ratio) {
            val targetW = (h * ratio).roundToInt().coerceIn(1, w)
            val startX = (w - targetW) / 2
            Bitmap.createBitmap(bitmap, startX, 0, targetW, h)
        } else {
            val targetH = (w / ratio).roundToInt().coerceIn(1, h)
            val startY = (h - targetH) / 2
            Bitmap.createBitmap(bitmap, 0, startY, w, targetH)
        }
    }

    private fun applyColorMatrixInPlace(bitmap: Bitmap, matrix: ColorMatrix) {
        val m = matrix.array
        val m0 = m[0]; val m1 = m[1]; val m2 = m[2]; val m3 = m[3]; val m4 = m[4]
        val m5 = m[5]; val m6 = m[6]; val m7 = m[7]; val m8 = m[8]; val m9 = m[9]
        val m10 = m[10]; val m11 = m[11]; val m12 = m[12]; val m13 = m[13]; val m14 = m[14]

        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        for (idx in pixels.indices) {
            val p = pixels[idx]
            val a = (p ushr 24) and 0xFF
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF

            val nr = (m0 * r + m1 * g + m2 * b + m3 * a + m4).roundToInt().coerceIn(0, 255)
            val ng = (m5 * r + m6 * g + m7 * b + m8 * a + m9).roundToInt().coerceIn(0, 255)
            val nb = (m10 * r + m11 * g + m12 * b + m13 * a + m14).roundToInt().coerceIn(0, 255)
            pixels[idx] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    private fun applyToneCurveInPlace(bitmap: Bitmap, highlights: Float, shadows: Float) {
        val lut = IntArray(256)
        for (i in 0..255) {
            val x = i / 255f
            val shadowWeight = (1f - x).pow(2f)
            val highlightWeight = x.pow(2f)
            val adjusted = x + shadows * 0.32f * shadowWeight + highlights * 0.32f * highlightWeight
            lut[i] = (adjusted * 255f).roundToInt().coerceIn(0, 255)
        }
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        for (idx in pixels.indices) {
            val p = pixels[idx]
            val a = p and 0xFF000000.toInt()
            val r = lut[(p shr 16) and 0xFF]
            val g = lut[(p shr 8) and 0xFF]
            val b = lut[p and 0xFF]
            pixels[idx] = a or (r shl 16) or (g shl 8) or b
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    private fun applySharpen(src: Bitmap, amount: Float): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 3 || h < 3) return src
        val strength = amount.coerceIn(0f, 1f) * 0.9f
        val pixels = IntArray(w * h)
        val out = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        System.arraycopy(pixels, 0, out, 0, pixels.size)

        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val i = row + x
                val c = pixels[i]
                val l = pixels[i - 1]
                val r = pixels[i + 1]
                val u = pixels[i - w]
                val d = pixels[i + w]

                val a = c and 0xFF000000.toInt()
                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF

                val lapR = 4 * cr - ((l shr 16) and 0xFF) - ((r shr 16) and 0xFF) - ((u shr 16) and 0xFF) - ((d shr 16) and 0xFF)
                val lapG = 4 * cg - ((l shr 8) and 0xFF) - ((r shr 8) and 0xFF) - ((u shr 8) and 0xFF) - ((d shr 8) and 0xFF)
                val lapB = 4 * cb - (l and 0xFF) - (r and 0xFF) - (u and 0xFF) - (d and 0xFF)

                val nr = (cr + lapR * strength).roundToInt().coerceIn(0, 255)
                val ng = (cg + lapG * strength).roundToInt().coerceIn(0, 255)
                val nb = (cb + lapB * strength).roundToInt().coerceIn(0, 255)
                out[i] = a or (nr shl 16) or (ng shl 8) or nb
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    fun compressBitmap(bitmap: Bitmap, outputStream: OutputStream, quality: Int = 94) {
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(60, 100), outputStream)
    }
}
