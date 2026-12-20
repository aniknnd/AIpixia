package com.example.features.video_editor

import android.net.Uri

enum class VideoAspectOption(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    SQUARE("1:1", 1f),
    FOUR_FIVE("4:5", 4f / 5f),
    SIXTEEN_NINE("16:9", 16f / 9f),
    NINE_SIXTEEN("9:16", 9f / 16f),
}

enum class ExportResolution(val label: String, val maxHeight: Int?) {
    ORIGINAL("Original", null),
    HD_1080("1080p", 1080),
    HD_720("720p", 720),
}

enum class PlaybackSpeedOption(val label: String, val factor: Float) {
    HALF("0.5×", 0.5f),
    NORMAL("1×", 1.0f),
    ONE_HALF("1.5×", 1.5f),
    DOUBLE("2×", 2.0f),
}

data class VideoEditConfig(
    val sourceUri: Uri,
    val totalDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = totalDurationMs,
    val originalVolume: Float = 1f,
    val muteOriginalAudio: Boolean = false,
    val backgroundAudioUri: Uri? = null,
    val backgroundAudioName: String? = null,
    val musicVolume: Float = 0.65f,
    val fadeInMs: Long = 1000L,
    val fadeOutMs: Long = 1500L,
    val aspectRatio: VideoAspectOption = VideoAspectOption.ORIGINAL,
    val speed: PlaybackSpeedOption = PlaybackSpeedOption.NORMAL,
    val resolution: ExportResolution = ExportResolution.ORIGINAL,
) {
    val selectedDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(100L)

    val outputDurationMs: Long
        get() = (selectedDurationMs / speed.factor).toLong().coerceAtLeast(100L)
}

sealed interface VideoExportState {
    data object Idle : VideoExportState
    data class Running(val progressPercent: Int, val stageLabel: String) : VideoExportState
    data class Success(val savedUri: Uri, val displayName: String) : VideoExportState
    data class Failed(val message: String) : VideoExportState
}
