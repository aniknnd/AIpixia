package com.example.features.video_editor

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.core.media.MediaStoreRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Custom PCM 16-bit AudioProcessor applying real gain, fade-in, and fade-out
 * during Media3 Transformer export so mixed audio is genuinely baked into the MP4.
 */
@OptIn(UnstableApi::class)
class GainFadeAudioProcessor(
    private val gain: Float,
    private val totalDurationMs: Long,
    private val fadeInMs: Long,
    private val fadeOutMs: Long,
) : BaseAudioProcessor() {

    private var processedFrames: Long = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != androidx.media3.common.C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(1)
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val bytesPerFrame = 2 * channels
        val frameCount = remaining / bytesPerFrame

        val src = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        val dst = outputBuffer.order(ByteOrder.LITTLE_ENDIAN)

        for (frame in 0 until frameCount) {
            val currentMs = ((processedFrames + frame) * 1000L) / sampleRate
            val fadeInFactor = if (fadeInMs > 0L && currentMs < fadeInMs) {
                (currentMs.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
            } else 1f
            val timeFromEndMs = (totalDurationMs - currentMs).coerceAtLeast(0L)
            val fadeOutFactor = if (fadeOutMs > 0L && timeFromEndMs < fadeOutMs) {
                (timeFromEndMs.toFloat() / fadeOutMs.toFloat()).coerceIn(0f, 1f)
            } else 1f
            val effectiveGain = gain * fadeInFactor * fadeOutFactor

            for (ch in 0 until channels) {
                val sample = src.short.toInt()
                val scaled = (sample * effectiveGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                dst.putShort(scaled.toShort())
            }
        }
        // Drain any odd trailing byte safely
        while (src.hasRemaining()) dst.put(src.get())

        processedFrames += frameCount
        outputBuffer.flip()
    }

    override fun onReset() {
        processedFrames = 0L
    }
}

@OptIn(UnstableApi::class)
class VideoExportEngine(
    private val context: Context,
    private val mediaStoreRepository: MediaStoreRepository,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTransformer: Transformer? = null
    private var progressJob: Job? = null
    private var tempOutputFile: File? = null

    fun startExport(
        config: VideoEditConfig,
        scope: CoroutineScope,
        onStateChanged: (VideoExportState) -> Unit,
    ) {
        cancelExport()

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "Alpixia_Video_${System.currentTimeMillis()}.mp4"
        val outFile = File(exportDir, fileName)
        tempOutputFile = outFile

        // Quick disk space sanity check (~8 MB minimum buffer)
        if (exportDir.usableSpace < 8L * 1024L * 1024L) {
            onStateChanged(VideoExportState.Failed("Not enough free storage to export video."))
            return
        }

        mainHandler.post {
            try {
                onStateChanged(VideoExportState.Running(0, "Preparing export…"))

                val clipStart = config.trimStartMs.coerceAtLeast(0L)
                val clipEnd = config.trimEndMs.coerceAtLeast(clipStart + 100L)

                val clippedVideoItem = MediaItem.Builder()
                    .setUri(config.sourceUri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clipStart)
                            .setEndPositionMs(clipEnd)
                            .build()
                    )
                    .build()

                val videoEffects = mutableListOf<Effect>()
                config.aspectRatio.ratio?.let { ratio ->
                    videoEffects.add(
                        Presentation.createForAspectRatio(ratio, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)
                    )
                }
                config.resolution.maxHeight?.let { maxH ->
                    videoEffects.add(Presentation.createForHeight(maxH))
                }
                if (config.speed.factor != 1.0f) {
                    videoEffects.add(SpeedChangeEffect(config.speed.factor))
                }

                val videoAudioProcessors = mutableListOf<AudioProcessor>()
                if (config.speed.factor != 1.0f) {
                    videoAudioProcessors.add(SonicAudioProcessor().apply { setSpeed(config.speed.factor) })
                }
                val removeOriginalAudio = config.muteOriginalAudio || config.originalVolume <= 0.01f
                if (!removeOriginalAudio && config.originalVolume < 0.99f) {
                    videoAudioProcessors.add(
                        GainFadeAudioProcessor(
                            gain = config.originalVolume.coerceIn(0f, 1.5f),
                            totalDurationMs = config.outputDurationMs,
                            fadeInMs = 0L,
                            fadeOutMs = 0L
                        )
                    )
                }

                val editedVideo = EditedMediaItem.Builder(clippedVideoItem)
                    .setRemoveAudio(removeOriginalAudio)
                    .setEffects(Effects(videoAudioProcessors, videoEffects))
                    .build()

                val sequences = mutableListOf<EditedMediaItemSequence>()
                sequences.add(EditedMediaItemSequence.Builder(editedVideo).build())

                // Background audio track mixed directly inside Media3 Composition
                val bgAudioUri = config.backgroundAudioUri
                if (bgAudioUri != null && config.musicVolume > 0.01f) {
                    val audioItem = MediaItem.Builder()
                        .setUri(bgAudioUri)
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(0L)
                                .setEndPositionMs(config.outputDurationMs)
                                .build()
                        )
                        .build()
                    val audioProcessors = listOf<AudioProcessor>(
                        GainFadeAudioProcessor(
                            gain = config.musicVolume.coerceIn(0f, 1.5f),
                            totalDurationMs = config.outputDurationMs,
                            fadeInMs = config.fadeInMs,
                            fadeOutMs = config.fadeOutMs,
                        )
                    )
                    val editedAudio = EditedMediaItem.Builder(audioItem)
                        .setRemoveVideo(true)
                        .setEffects(Effects(audioProcessors, emptyList()))
                        .build()
                    sequences.add(EditedMediaItemSequence.Builder(editedAudio).build())
                }

                val composition = Composition.Builder(sequences).build()

                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            progressJob?.cancel()
                            onStateChanged(VideoExportState.Running(98, "Saving to Movies/Alpixia…"))
                            scope.launch(Dispatchers.IO) {
                                val saved = mediaStoreRepository.copyFileToVideoGallery(
                                    sourceFile = outFile,
                                    displayName = fileName,
                                    mimeType = "video/mp4",
                                    relativeSubfolder = "Alpixia"
                                )
                                outFile.delete()
                                saved.onSuccess { uri ->
                                    onStateChanged(VideoExportState.Success(uri, fileName))
                                }.onFailure { err ->
                                    onStateChanged(
                                        VideoExportState.Failed(err.message ?: "Failed to save exported video.")
                                    )
                                }
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            progressJob?.cancel()
                            outFile.delete()
                            onStateChanged(
                                VideoExportState.Failed(
                                    exportException.localizedMessage ?: "Video export failed on this device."
                                )
                            )
                        }
                    })
                    .build()

                activeTransformer = transformer
                transformer.start(composition, outFile.absolutePath)

                // Poll progress smoothly
                val holder = ProgressHolder()
                progressJob = scope.launch(Dispatchers.Main) {
                    while (activeTransformer != null) {
                        val state = activeTransformer?.getProgress(holder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            val pct = holder.progress.coerceIn(0, 96)
                            onStateChanged(VideoExportState.Running(pct, "Encoding video… $pct%"))
                        }
                        delay(250)
                    }
                }
            } catch (t: Throwable) {
                outFile.delete()
                onStateChanged(VideoExportState.Failed(t.localizedMessage ?: "Could not start video export."))
            }
        }
    }

    fun cancelExport() {
        progressJob?.cancel()
        progressJob = null
        val fileToDelete = tempOutputFile
        tempOutputFile = null
        mainHandler.post {
            runCatching { activeTransformer?.cancel() }
            activeTransformer = null
            runCatching { fileToDelete?.delete() }
        }
    }
}
