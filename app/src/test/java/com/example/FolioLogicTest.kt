package com.example

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.example.core.media.MediaFormatters
import com.example.core.media.MediaItem
import com.example.core.media.MediaType
import com.example.core.media.SortOrder
import com.example.features.photo_editor.AdjustmentValues
import com.example.features.photo_editor.CropAspect
import com.example.features.photo_editor.FilterPreset
import com.example.features.photo_editor.PhotoEditState
import com.example.features.photo_editor.PhotoProcessor
import com.example.features.video_editor.PlaybackSpeedOption
import com.example.features.video_editor.VideoEditConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FolioLogicTest {

    @Test
    fun sortMedia_ordersBySizeAndName() {
        val a = MediaItem(1, Uri.parse("content://media/1"), "zebra.jpg", "image/jpeg", 500, 100, 100, 10, 10, 0, "b1", "Camera", "", MediaType.IMAGE)
        val b = MediaItem(2, Uri.parse("content://media/2"), "alpha.jpg", "image/jpeg", 2000, 100, 100, 20, 20, 0, "b1", "Camera", "", MediaType.IMAGE)

        val byName = MediaFormatters.sortMedia(listOf(a, b), SortOrder.NAME_ASC)
        assertEquals("alpha.jpg", byName.first().displayName)

        val bySize = MediaFormatters.sortMedia(listOf(a, b), SortOrder.SIZE_DESC)
        assertEquals(2000L, bySize.first().sizeBytes)
    }

    @Test
    fun photoEditState_tracksHasChangesCorrectly() {
        val clean = PhotoEditState()
        assertFalse(clean.hasChanges)
        assertTrue(clean.copy(filter = FilterPreset.CINEMATIC).hasChanges)
        assertTrue(clean.copy(cropAspect = CropAspect.SQUARE).hasChanges)
        assertTrue(clean.copy(adjustments = AdjustmentValues(exposure = 0.25f)).hasChanges)
    }

    @Test
    fun photoProcessor_cropRotateAndFilterActuallyModifyOutput() {
        val src = Bitmap.createBitmap(120, 60, Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.rgb(200, 80, 40))

        // Square crop produces 60x60 bitmap
        val cropped = PhotoProcessor.renderEditedBitmap(
            src,
            PhotoEditState(cropAspect = CropAspect.SQUARE)
        )
        assertEquals(60, cropped.width)
        assertEquals(60, cropped.height)

        // 90° rotation swaps dimensions
        val rotated = PhotoProcessor.renderEditedBitmap(
            src,
            PhotoEditState(rotationDegrees = 90)
        )
        assertEquals(60, rotated.width)
        assertEquals(120, rotated.height)

        // B&W filter changes saturated orange pixel to grayscale (r == g == b)
        val bw = PhotoProcessor.renderEditedBitmap(
            src,
            PhotoEditState(filter = FilterPreset.BW)
        )
        val pixel = bw.getPixel(30, 30)
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        assertEquals(r, g)
        assertEquals(g, b)
        assertNotEquals(Color.rgb(200, 80, 40), pixel)
    }

    @Test
    fun videoEditConfig_computesOutputDurationWithSpeed() {
        val cfg = VideoEditConfig(
            sourceUri = Uri.parse("content://media/v1"),
            totalDurationMs = 20_000L,
            trimStartMs = 4_000L,
            trimEndMs = 14_000L,
            speed = PlaybackSpeedOption.DOUBLE
        )
        assertEquals(10_000L, cfg.selectedDurationMs)
        assertEquals(5_000L, cfg.outputDurationMs)
    }
}
