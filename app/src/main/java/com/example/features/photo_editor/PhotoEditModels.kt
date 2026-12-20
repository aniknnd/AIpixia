package com.example.features.photo_editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

enum class EditorToolTab(val label: String) {
    CROP("Crop"),
    ADJUST("Adjust"),
    FILTER("Filters"),
    TEXT("Text"),
    DRAW("Draw")
}

enum class CropAspect(val label: String, val ratio: Float?) {
    FREE("Free", null),
    ORIGINAL("Original", -1f),
    SQUARE("1:1", 1f),
    FOUR_THREE("4:3", 4f / 3f),
    THREE_FOUR("3:4", 3f / 4f),
    SIXTEEN_NINE("16:9", 16f / 9f),
    NINE_SIXTEEN("9:16", 9f / 16f),
}

enum class FilterPreset(val label: String) {
    ORIGINAL("Original"),
    NATURAL("Natural"),
    WARM("Warm"),
    COOL("Cool"),
    VINTAGE("Vintage"),
    BW("B&W"),
    CINEMATIC("Cinematic"),
    SOFT("Soft"),
}

enum class TextAlignOption(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

/**
 * Normalized crop selection (0f..1f) relative to the rotated/flipped image.
 * This is what makes a "select an area and cut it" crop possible.
 */
data class CropRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    val isFull: Boolean
        get() = left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f

    val isValid: Boolean
        get() = width >= 0.02f && height >= 0.02f &&
            left >= 0f && top >= 0f && right <= 1f && bottom <= 1f

    companion object {
        val FULL = CropRect(0f, 0f, 1f, 1f)
    }
}

data class TextOverlayItem(
    val id: Long = System.nanoTime(),
    val text: String,
    val normX: Float = 0.5f,
    val normY: Float = 0.5f,
    val sizeSp: Float = 26f,
    val colorArgb: Int = Color.White.toArgb(),
    val hasBackground: Boolean = false,
    val alignment: TextAlignOption = TextAlignOption.CENTER,
)

data class DrawPoint(
    val normX: Float,
    val normY: Float,
)

data class DrawStroke(
    val points: List<DrawPoint>,
    val colorArgb: Int,
    val strokeWidthFraction: Float,
    val isEraser: Boolean = false,
)

data class AdjustmentValues(
    val brightness: Float = 0f,    // -1f..1f
    val contrast: Float = 0f,      // -1f..1f
    val saturation: Float = 0f,    // -1f..1f
    val exposure: Float = 0f,      // -1f..1f
    val warmth: Float = 0f,        // -1f..1f
    val sharpness: Float = 0f,     // 0f..1f
    val highlights: Float = 0f,    // -1f..1f
    val shadows: Float = 0f,       // -1f..1f
) {
    val isDefault: Boolean
        get() = brightness == 0f && contrast == 0f && saturation == 0f &&
            exposure == 0f && warmth == 0f && sharpness == 0f &&
            highlights == 0f && shadows == 0f
}

data class PhotoEditState(
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropAspect: CropAspect = CropAspect.ORIGINAL,
    val cropRect: CropRect? = null,
    val filter: FilterPreset = FilterPreset.ORIGINAL,
    val adjustments: AdjustmentValues = AdjustmentValues(),
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val drawStrokes: List<DrawStroke> = emptyList(),
) {
    val hasChanges: Boolean
        get() = rotationDegrees % 360 != 0 ||
            flipHorizontal ||
            flipVertical ||
            cropAspect != CropAspect.ORIGINAL ||
            cropRect != null ||
            filter != FilterPreset.ORIGINAL ||
            !adjustments.isDefault ||
            textOverlays.isNotEmpty() ||
            drawStrokes.isNotEmpty()
}

val EditorColorPalette = listOf(
    Color(0xFFFFFFFF),
    Color(0xFF0F1117),
    Color(0xFF7C8CFF),
    Color(0xFFFF6B81),
    Color(0xFFFFC15E),
    Color(0xFF5CE1B5),
    Color(0xFF4CC9F0),
    Color(0xFFFF9F1C),
)
