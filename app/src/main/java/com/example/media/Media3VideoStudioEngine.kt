package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.Effect
import com.example.R
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.model.AspectRatioOption
import com.example.data.model.BlurBoxState
import com.example.data.model.CaptionPosition
import com.example.data.model.CaptionStyleOption
import com.example.data.model.RealEstateGraphicsSpec
import com.example.data.model.RecapTransformConfig
import com.example.data.model.SubtitleCue
import com.example.data.model.VideoBorderStyle
import com.example.data.model.VideoColorGrade
import com.example.data.model.VideoEditSpec
import com.example.data.model.VideoMotionPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

data class VideoMetadataInfo(
    val durationMs: Long,
    val width: Int,
    val height: Int
)

enum class CameraMotionStyle(val label: String) {
    ZOOM_IN("Slow Push-In"),
    ZOOM_OUT("Cinematic Pull-Out"),
    PAN_RIGHT("Smooth Pan"),
    ORBIT_DRIFT("Handheld Orbit")
}

@UnstableApi
class Media3VideoStudioEngine(private val context: Context) {

    suspend fun copyUriToStudioCache(uri: Uri, prefix: String): File = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "studio_videos").apply { mkdirs() }
        val ext = context.contentResolver.getType(uri)?.substringAfterLast("/") ?: "mp4"
        val dest = File(dir, "${prefix}_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("Unable to read selected media URI.")
        dest
    }

    suspend fun getVideoMetadata(videoFile: File): VideoMetadataInfo = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoFile.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 10_000L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 1080
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 1920
            VideoMetadataInfo(durationMs = durationMs, width = width, height = height)
        } finally {
            retriever.release()
        }
    }

    suspend fun extractKeyframes(videoFile: File, count: Int = 5): List<Bitmap> =
        extractKeyframesInRange(videoFile, 0L, Long.MAX_VALUE, count)

    suspend fun extractKeyframesInRange(
        videoFile: File,
        startMs: Long,
        endMs: Long,
        count: Int = 4
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoFile.absolutePath)
            val totalMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 10_000L
            val safeStart = startMs.coerceIn(0L, (totalMs - 500L).coerceAtLeast(0L))
            val safeEnd = if (endMs == Long.MAX_VALUE) totalMs else endMs.coerceIn(safeStart + 500L, totalMs)
            val span = (safeEnd - safeStart).coerceAtLeast(500L)
            val safeCount = count.coerceIn(1, 12)
            val frames = mutableListOf<Bitmap>()
            for (i in 0 until safeCount) {
                val timeMs = safeStart + ((span * (i + 0.5)) / safeCount).toLong()
                val timeUs = timeMs.coerceIn(0L, totalMs) * 1000L
                val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (frame != null) {
                    val scaled = scaleBitmapMax(frame, 720)
                    frames.add(scaled)
                }
            }
            frames
        } finally {
            retriever.release()
        }
    }

    suspend fun extractMostDramaticFrame(videoFile: File): Bitmap? = withContext(Dispatchers.IO) {
        val frames = extractKeyframes(videoFile, count = 6)
        if (frames.isEmpty()) return@withContext null
        // Pick the frame with highest visual contrast variance
        frames.maxByOrNull { bmp ->
            var sum = 0L
            var sumSq = 0L
            var samples = 0
            val stepX = (bmp.width / 16).coerceAtLeast(1)
            val stepY = (bmp.height / 16).coerceAtLeast(1)
            var y = 0
            while (y < bmp.height) {
                var x = 0
                while (x < bmp.width) {
                    val pixel = bmp.getPixel(x, y)
                    val luma = (Color.red(pixel) * 30 + Color.green(pixel) * 59 + Color.blue(pixel) * 11) / 100
                    sum += luma
                    sumSq += luma * luma
                    samples++
                    x += stepX
                }
                y += stepY
            }
            if (samples == 0) 0L else (sumSq / samples) - ((sum / samples) * (sum / samples))
        }
    }

    suspend fun extractAudioTrackForAi(videoFile: File, maxBytes: Int = 10 * 1024 * 1024): ByteArray? =
        extractAudioRangeForAi(videoFile, 0L, Long.MAX_VALUE, maxBytes)

    suspend fun extractAudioRangeForAi(
        videoFile: File,
        startMs: Long,
        endMs: Long,
        maxBytes: Int = 8 * 1024 * 1024
    ): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val extractor = android.media.MediaExtractor()
            extractor.setDataSource(videoFile.absolutePath)
            var audioTrack = -1
            var audioFormat: android.media.MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(android.media.MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrack < 0 || audioFormat == null) {
                extractor.release()
                return@runCatching null
            }
            val tempAudio = File(context.cacheDir, "recap_aud_${System.currentTimeMillis()}.mp4")
            try {
                extractor.selectTrack(audioTrack)
                val startUs = startMs.coerceAtLeast(0L) * 1000L
                val endUs = if (endMs == Long.MAX_VALUE) Long.MAX_VALUE else endMs.coerceAtLeast(startMs + 500L) * 1000L
                if (startUs > 0L) {
                    extractor.seekTo(startUs, android.media.MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                }
                val muxer = android.media.MediaMuxer(
                    tempAudio.absolutePath,
                    android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
                )
                val muxTrack = muxer.addTrack(audioFormat)
                muxer.start()
                val buf = java.nio.ByteBuffer.allocate(256 * 1024)
                val info = android.media.MediaCodec.BufferInfo()
                while (true) {
                    val size = extractor.readSampleData(buf, 0)
                    if (size < 0) break
                    val sampleTimeUs = extractor.sampleTime
                    if (sampleTimeUs > endUs) break
                    info.offset = 0
                    info.size = size
                    info.presentationTimeUs = (sampleTimeUs - startUs).coerceAtLeast(0L)
                    info.flags = if ((extractor.sampleFlags and android.media.MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        android.media.MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else 0
                    muxer.writeSampleData(muxTrack, buf, info)
                    if (tempAudio.length() >= maxBytes) break
                    extractor.advance()
                }
                muxer.stop()
                muxer.release()
                extractor.release()
                val bytes = tempAudio.readBytes()
                if (bytes.size in 512..maxBytes) bytes else null
            } finally {
                tempAudio.delete()
            }
        }.getOrNull()
    }

    suspend fun renderRecapExport(
        sourceVideo: File,
        dubAudioWav: File?,
        cues: List<SubtitleCue>,
        blurBox: BlurBoxState,
        antiCopyrightEnabled: Boolean,
        watermarkText: String,
        resolution: String,
        trimStartMs: Long,
        trimEndMs: Long,
        originalAudioVolume: Float,
        dubAudioVolume: Float,
        subtitleColorHex: Int,
        transformConfig: RecapTransformConfig = RecapTransformConfig(),
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.Main) {
        val outDir = File(context.filesDir, "exports").apply { mkdirs() }
        val resolvedRes = transformConfig.resolution.ifBlank { resolution }
        val outputFile = File(outDir, "firechat_recap_${resolvedRes}_${System.currentTimeMillis()}.mp4")

        val meta = getVideoMetadata(sourceVideo)
        val effectiveStart = if (transformConfig.trimStartMs > 0L) transformConfig.trimStartMs else trimStartMs
        val effectiveEndRaw = when {
            transformConfig.trimEndMs > effectiveStart -> transformConfig.trimEndMs
            trimEndMs > effectiveStart -> trimEndMs
            else -> meta.durationMs
        }
        val effectiveEnd = effectiveEndRaw.coerceAtMost(meta.durationMs)

        val videoItemBuilder = MediaItem.Builder().setUri(Uri.fromFile(sourceVideo))
        if (effectiveStart > 0L || (effectiveEnd in 1 until meta.durationMs)) {
            videoItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(effectiveStart.coerceAtLeast(0L))
                    .setEndPositionMs(effectiveEnd.coerceAtLeast(effectiveStart + 500L))
                    .build()
            )
        }

        val targetHeight = if (resolvedRes == "4K") 2160 else 1080
        val aspectOverride = transformConfig.aspectRatioOverride.trim()
        val (renderW, renderH) = when (aspectOverride) {
            "9:16" -> if (resolvedRes == "4K") 2160 to 3840 else 1080 to 1920
            "16:9" -> if (resolvedRes == "4K") 3840 to 2160 else 1920 to 1080
            "1:1" -> if (resolvedRes == "4K") 2160 to 2160 else 1080 to 1080
            "3:4" -> 1080 to 1440
            "4:3" -> 1440 to 1080
            "4:5" -> 1080 to 1350
            else -> {
                val rw = if (meta.width > meta.height) (targetHeight * 16) / 9 else (targetHeight * 9) / 16
                rw to targetHeight
            }
        }

        val videoEffects = mutableListOf<Effect>()
        if (aspectOverride.isNotBlank()) {
            videoEffects.add(
                Presentation.createForWidthAndHeight(
                    renderW,
                    renderH,
                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                )
            )
        } else {
            videoEffects.add(Presentation.createForHeight(targetHeight))
        }

        val pacingSpeed = transformConfig.pacingSpeedMultiplier.coerceIn(0.6f, 2.0f)
        val applySpeedChange = abs(pacingSpeed - 1.0f) > 0.03f
        if (applySpeedChange) {
            videoEffects.add(SpeedChangeEffect(pacingSpeed))
        }

        // Apply visual color grade transformation
        when (transformConfig.colorGrade) {
            VideoColorGrade.NONE -> Unit
            VideoColorGrade.VIVID -> {
                videoEffects.add(RgbAdjustment.Builder().setRedScale(1.08f).setGreenScale(1.04f).setBlueScale(1.02f).build())
                videoEffects.add(Contrast(0.14f))
            }
            VideoColorGrade.TEAL_ORANGE -> {
                videoEffects.add(RgbAdjustment.Builder().setRedScale(1.10f).setGreenScale(1.00f).setBlueScale(0.90f).build())
                videoEffects.add(Contrast(0.12f))
            }
            VideoColorGrade.NOIR_BW -> {
                videoEffects.add(RgbFilter.createGrayscaleFilter())
                videoEffects.add(Contrast(0.22f))
            }
            VideoColorGrade.WARM_SUNSET -> {
                videoEffects.add(RgbAdjustment.Builder().setRedScale(1.12f).setGreenScale(1.02f).setBlueScale(0.84f).build())
                videoEffects.add(Contrast(0.08f))
            }
            VideoColorGrade.CRISP_STUDIO -> {
                if (!antiCopyrightEnabled || !transformConfig.antiCopyrightTransformEnabled) {
                    videoEffects.add(RgbAdjustment.Builder().setRedScale(1.02f).setGreenScale(1.02f).setBlueScale(1.03f).build())
                    videoEffects.add(Contrast(0.06f))
                }
            }
            VideoColorGrade.CINEMA -> {
                videoEffects.add(RgbAdjustment.Builder().setRedScale(1.05f).setGreenScale(0.98f).setBlueScale(0.93f).build())
                videoEffects.add(Contrast(0.16f))
            }
        }

        val effectiveAntiCopy = antiCopyrightEnabled && transformConfig.antiCopyrightTransformEnabled
        if (effectiveAntiCopy) {
            videoEffects.add(
                RgbAdjustment.Builder()
                    .setRedScale(1.04f)
                    .setGreenScale(1.01f)
                    .setBlueScale(0.96f)
                    .build()
            )
            videoEffects.add(Contrast(0.08f))
            // Subtle micro-zoom / framing variance transformation
            videoEffects.add(MatrixTransformation { timeUs ->
                val m = Matrix()
                val pulse = 1.02f + 0.01f * sin((timeUs / 1_000_000.0) * 0.7).toFloat()
                m.postScale(pulse, pulse)
                m
            })
        }

        val myanmarTypeface = runCatching { ResourcesCompat.getFont(context, R.font.padauk) }.getOrNull()
        val effectiveBlurBox = if (transformConfig.enableWatermarkBlurBox) {
            blurBox
        } else {
            blurBox.copy(enabled = false)
        }
        val effectiveCues = if (transformConfig.enableBurmeseSubtitles) cues else emptyList()
        val effectiveWatermark = transformConfig.watermarkText.ifBlank { watermarkText }.ifBlank { "Firechatai" }

        val studioOverlay = StudioDynamicOverlay(
            frameWidth = renderW.coerceAtLeast(720),
            frameHeight = renderH.coerceAtLeast(720),
            blurBox = effectiveBlurBox,
            cues = effectiveCues,
            trimStartMs = effectiveStart,
            antiCopyrightEnabled = transformConfig.enableMovingAntiCopyWatermark && effectiveAntiCopy,
            watermarkText = effectiveWatermark,
            subtitleColor = subtitleColorHex,
            myanmarTypeface = myanmarTypeface
        )
        videoEffects.add(OverlayEffect(listOf(studioOverlay)))

        val origAudioProcessors = buildList {
            if (originalAudioVolume > 0.02f) {
                if (applySpeedChange) {
                    add(SonicAudioProcessor().apply { setSpeed(pacingSpeed) })
                }
                add(
                    ChannelMixingAudioProcessor().apply {
                        val gain = originalAudioVolume.coerceIn(0f, 1.5f)
                        putChannelMixingMatrix(ChannelMixingMatrix(2, 2, floatArrayOf(gain, 0f, 0f, gain)))
                    }
                )
            }
        }

        val mainEditedVideo = EditedMediaItem.Builder(videoItemBuilder.build())
            .setRemoveAudio(originalAudioVolume <= 0.02f)
            .setEffects(
                androidx.media3.transformer.Effects(
                    origAudioProcessors,
                    videoEffects
                )
            )
            .build()

        val videoSequence = EditedMediaItemSequence.Builder(mainEditedVideo).build()

        val shouldUseDub = transformConfig.enableBurmeseDubbing &&
            dubAudioWav != null && dubAudioWav.exists() && dubAudioVolume > 0.02f
        val composition = if (shouldUseDub) {
            val dubGain = dubAudioVolume.coerceIn(0f, 1.5f)
            val dubProcessor = ChannelMixingAudioProcessor().apply {
                putChannelMixingMatrix(
                    ChannelMixingMatrix(1, 2, floatArrayOf(dubGain, dubGain))
                )
            }
            val dubItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(dubAudioWav!!)))
                .setRemoveVideo(true)
                .setEffects(androidx.media3.transformer.Effects(listOf(dubProcessor), emptyList()))
                .build()
            val dubSequence = EditedMediaItemSequence.Builder(dubItem).build()
            Composition.Builder(videoSequence, dubSequence).build()
        } else {
            Composition.Builder(videoSequence).build()
        }

        runTransformer(composition, outputFile, onProgress)
        outputFile
    }

    suspend fun renderImageToVideo(
        sourceBitmap: Bitmap,
        aspectRatio: AspectRatioOption,
        motionStyle: CameraMotionStyle,
        durationMs: Long = 5_000L,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.Main) {
        val cacheDir = File(context.filesDir, "studio_images").apply { mkdirs() }
        val imageFile = File(cacheDir, "i2v_src_${System.currentTimeMillis()}.png")
        withContext(Dispatchers.IO) {
            FileOutputStream(imageFile).use { out ->
                sourceBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }

        val outDir = File(context.filesDir, "exports").apply { mkdirs() }
        val outputFile = File(outDir, "firechat_motion_${System.currentTimeMillis()}.mp4")

        val (targetW, targetH) = when (aspectRatio) {
            AspectRatioOption.LANDSCAPE_16_9 -> 1920 to 1080
            AspectRatioOption.PORTRAIT_9_16 -> 1080 to 1920
            AspectRatioOption.SQUARE_1_1 -> 1080 to 1080
            AspectRatioOption.PORTRAIT_3_4 -> 1080 to 1440
            AspectRatioOption.LANDSCAPE_4_3 -> 1440 to 1080
            AspectRatioOption.PORTRAIT_4_5 -> 1080 to 1350
            AspectRatioOption.LANDSCAPE_5_4 -> 1350 to 1080
            AspectRatioOption.PORTRAIT_1_4 -> 512 to 2048
            AspectRatioOption.LANDSCAPE_4_1 -> 2048 to 512
            AspectRatioOption.PORTRAIT_1_8 -> 384 to 2048
            AspectRatioOption.LANDSCAPE_8_1 -> 2048 to 384
        }

        val motionEffect = MatrixTransformation { presentationTimeUs ->
            val t = (presentationTimeUs.toFloat() / (durationMs * 1000f)).coerceIn(0f, 1f)
            val m = Matrix()
            when (motionStyle) {
                CameraMotionStyle.ZOOM_IN -> {
                    val scale = 1.0f + 0.18f * t
                    m.postScale(scale, scale)
                }
                CameraMotionStyle.ZOOM_OUT -> {
                    val scale = 1.18f - 0.18f * t
                    m.postScale(scale, scale)
                }
                CameraMotionStyle.PAN_RIGHT -> {
                    m.postScale(1.16f, 1.16f)
                    m.postTranslate(-0.08f + 0.16f * t, 0f)
                }
                CameraMotionStyle.ORBIT_DRIFT -> {
                    val scale = 1.12f + 0.04f * sin(t * PI).toFloat()
                    m.postScale(scale, scale)
                    m.postTranslate(0.04f * sin(t * 2 * PI).toFloat(), 0.02f * sin(t * PI).toFloat())
                }
            }
            m
        }

        val imageMediaItem = MediaItem.Builder()
            .setUri(Uri.fromFile(imageFile))
            .setImageDurationMs(durationMs)
            .build()

        val editedImage = EditedMediaItem.Builder(imageMediaItem)
            .setFrameRate(30)
            .setEffects(
                androidx.media3.transformer.Effects(
                    emptyList(),
                    listOf(
                        Presentation.createForWidthAndHeight(targetW, targetH, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP),
                        motionEffect
                    )
                )
            )
            .build()

        val composition = Composition.Builder(
            EditedMediaItemSequence.Builder(editedImage).build()
        ).build()

        runTransformer(composition, outputFile, onProgress)
        outputFile
    }

    /**
     * Executes an interactive Chatbox [VideoEditSpec] against either a source video file OR a
     * generated/attached still image, producing a mobile-safe 720p MP4 with real Media3 shaders,
     * camera keyframes, border frames, blur cover boxes, timed Burmese subtitles, and
     * animated Real Estate Motion Graphics.
     */
    suspend fun renderVideoFromEditSpec(
        sourceVideo: File?,
        sourceBitmap: Bitmap?,
        spec: VideoEditSpec,
        dubAudioWav: File? = null,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.Main) {
        val outDir = File(context.filesDir, "exports").apply { mkdirs() }
        val outputFile = File(outDir, "firechat_fx_${spec.preset}_${System.currentTimeMillis()}.mp4")

        val ratio = AspectRatioOption.fromLabel(spec.aspectRatio)
        val (targetW, targetH) = when (ratio) {
            AspectRatioOption.LANDSCAPE_16_9 -> 1280 to 720
            AspectRatioOption.PORTRAIT_9_16 -> 720 to 1280
            AspectRatioOption.SQUARE_1_1 -> 720 to 720
            AspectRatioOption.PORTRAIT_3_4 -> 720 to 960
            AspectRatioOption.LANDSCAPE_4_3 -> 960 to 720
            AspectRatioOption.PORTRAIT_4_5 -> 720 to 900
            AspectRatioOption.LANDSCAPE_5_4 -> 900 to 720
            AspectRatioOption.PORTRAIT_1_4 -> 360 to 1440
            AspectRatioOption.LANDSCAPE_4_1 -> 1440 to 360
            AspectRatioOption.PORTRAIT_1_8 -> 256 to 1536
            AspectRatioOption.LANDSCAPE_8_1 -> 1536 to 256
        }

        val totalDurationMs: Long
        val mediaItem: MediaItem
        val isStillImage: Boolean

        if (sourceVideo != null && sourceVideo.exists()) {
            isStillImage = false
            val meta = getVideoMetadata(sourceVideo)
            val safeEnd = if (spec.trimEndMs > spec.trimStartMs) {
                spec.trimEndMs.coerceAtMost(meta.durationMs)
            } else {
                meta.durationMs
            }
            val safeStart = spec.trimStartMs.coerceIn(0L, (safeEnd - 500L).coerceAtLeast(0L))
            totalDurationMs = (safeEnd - safeStart).coerceAtLeast(2_000L)

            val builder = MediaItem.Builder().setUri(Uri.fromFile(sourceVideo))
            if (safeStart > 0L || safeEnd < meta.durationMs) {
                builder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(safeStart)
                        .setEndPositionMs(safeEnd)
                        .build()
                )
            }
            mediaItem = builder.build()
        } else {
            isStillImage = true
            val bmp = sourceBitmap ?: error("Source image or video is required to render.")
            val cacheDir = File(context.filesDir, "studio_images").apply { mkdirs() }
            val imageFile = File(cacheDir, "fx_src_${System.currentTimeMillis()}.jpg")
            withContext(Dispatchers.IO) {
                FileOutputStream(imageFile).use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
            }
            totalDurationMs = (if (spec.trimEndMs > 1_000L) spec.trimEndMs else 6_000L).coerceIn(3_000L, 15_000L)
            mediaItem = MediaItem.Builder()
                .setUri(Uri.fromFile(imageFile))
                .setImageDurationMs(totalDurationMs)
                .build()
        }

        val videoEffects = mutableListOf<Effect>()
        videoEffects.add(
            Presentation.createForWidthAndHeight(targetW, targetH, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)
        )

        // Color Grading Shaders
        when (spec.colorGrade) {
            VideoColorGrade.NONE -> Unit
            VideoColorGrade.VIVID -> {
                videoEffects.add(RgbAdjustment.Builder().setRedScale(1.08f).setGreenScale(1.04f).setBlueScale(1.02f).build())
                videoEffects.add(Contrast(0.14f))
            }
            VideoColorGrade.TEAL_ORANGE -> {
                videoEffects.add(RgbAdjustment.Builder().setRedScale(1.10f).setGreenScale(1.00f).setBlueScale(0.90f).build())
                videoEffects.add(Contrast(0.12f))
            }
            VideoColorGrade.NOIR_BW -> {
                videoEffects.add(RgbFilter.createGrayscaleFilter())
                videoEffects.add(Contrast(0.22f))
            }
            VideoColorGrade.WARM_SUNSET -> {
                videoEffects.add(RgbAdjustment.Builder().setRedScale(1.12f).setGreenScale(1.02f).setBlueScale(0.84f).build())
                videoEffects.add(Contrast(0.08f))
            }
            VideoColorGrade.CRISP_STUDIO -> {
                videoEffects.add(RgbAdjustment.Builder().setRedScale(1.02f).setGreenScale(1.02f).setBlueScale(1.03f).build())
                videoEffects.add(Contrast(0.10f))
            }
            VideoColorGrade.CINEMA -> {
                videoEffects.add(RgbAdjustment.Builder().setRedScale(1.05f).setGreenScale(0.98f).setBlueScale(0.93f).build())
                videoEffects.add(Contrast(0.16f))
            }
        }

        // Camera Motion Keyframes
        val amp = spec.zoomIntensity.coerceIn(0f, 0.35f)
        if (spec.motionPreset != VideoMotionPreset.STATIC && amp > 0.01f) {
            videoEffects.add(MatrixTransformation { presentationTimeUs ->
                val t = (presentationTimeUs.toFloat() / (totalDurationMs * 1000f)).coerceIn(0f, 1f)
                val m = Matrix()
                when (spec.motionPreset) {
                    VideoMotionPreset.ZOOM_IN -> {
                        val s = 1.0f + amp * t
                        m.postScale(s, s)
                    }
                    VideoMotionPreset.ZOOM_OUT -> {
                        val s = (1.0f + amp) - amp * t
                        m.postScale(s, s)
                    }
                    VideoMotionPreset.PAN_RIGHT -> {
                        m.postScale(1.0f + amp, 1.0f + amp)
                        m.postTranslate(-(amp * 0.5f) + amp * t, 0f)
                    }
                    VideoMotionPreset.ORBIT_DRIFT -> {
                        val s = 1.0f + amp * 0.7f + 0.03f * sin(t * PI).toFloat()
                        m.postScale(s, s)
                        m.postTranslate(0.03f * sin(t * 2 * PI).toFloat(), 0.02f * sin(t * PI).toFloat())
                    }
                    VideoMotionPreset.PULSE_ZOOM -> {
                        val pulse = 1.0f + (amp * 0.65f) * abs(sin(t * 4.0 * PI)).toFloat()
                        m.postScale(pulse, pulse)
                    }
                    VideoMotionPreset.STATIC -> Unit
                }
                m
            })
        }

        val myanmarTypeface = runCatching { ResourcesCompat.getFont(context, R.font.padauk) }.getOrNull()
        val overlay = SpecDynamicOverlay(
            frameWidth = targetW,
            frameHeight = targetH,
            totalDurationMs = totalDurationMs,
            spec = spec,
            myanmarTypeface = myanmarTypeface
        )
        videoEffects.add(OverlayEffect(listOf(overlay)))

        val origAudioProcessor = ChannelMixingAudioProcessor().apply {
            val gain = spec.originalVolume.coerceIn(0f, 1.5f)
            putChannelMixingMatrix(ChannelMixingMatrix(2, 2, floatArrayOf(gain, 0f, 0f, gain)))
        }

        val editedBuilder = EditedMediaItem.Builder(mediaItem)
            .setEffects(
                androidx.media3.transformer.Effects(
                    if (!isStillImage && spec.originalVolume > 0.02f) listOf(origAudioProcessor) else emptyList(),
                    videoEffects
                )
            )
        if (isStillImage) {
            editedBuilder.setFrameRate(30)
        } else if (spec.originalVolume <= 0.02f) {
            editedBuilder.setRemoveAudio(true)
        }

        val videoSequence = EditedMediaItemSequence.Builder(editedBuilder.build()).build()
        val composition = if (dubAudioWav != null && dubAudioWav.exists() && spec.dubVolume > 0.02f) {
            val dubGain = spec.dubVolume.coerceIn(0f, 1.5f)
            val dubProcessor = ChannelMixingAudioProcessor().apply {
                putChannelMixingMatrix(ChannelMixingMatrix(1, 2, floatArrayOf(dubGain, dubGain)))
            }
            val dubItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(dubAudioWav)))
                .setRemoveVideo(true)
                .setEffects(androidx.media3.transformer.Effects(listOf(dubProcessor), emptyList()))
                .build()
            Composition.Builder(videoSequence, EditedMediaItemSequence.Builder(dubItem).build()).build()
        } else {
            Composition.Builder(videoSequence).build()
        }

        runTransformer(composition, outputFile, onProgress)
        outputFile
    }

    suspend fun saveVideoToGallery(videoFile: File, displayName: String): Uri = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "$displayName.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/FirechatAI")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val uri = resolver.insert(collection, values)
            ?: throw IllegalStateException("Failed to create MediaStore video entry.")
        resolver.openOutputStream(uri)?.use { out ->
            FileInputStream(videoFile).use { input ->
                input.copyTo(out)
            }
        } ?: throw IllegalStateException("Failed to write exported video to gallery.")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        uri
    }

    private suspend fun runTransformer(
        composition: Composition,
        outputFile: File,
        onProgress: (Float) -> Unit
    ) = suspendCancellableCoroutine { cont ->
        val mainHandler = Handler(Looper.getMainLooper())
        val progressHolder = ProgressHolder()
        var isFinished = false

        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    isFinished = true
                    onProgress(1f)
                    if (cont.isActive) cont.resume(Unit)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exception: ExportException
                ) {
                    isFinished = true
                    if (cont.isActive) cont.resumeWithException(exception)
                }
            })
            .build()

        transformer.start(composition, outputFile.absolutePath)

        val pollRunnable = object : Runnable {
            override fun run() {
                if (isFinished || !cont.isActive) return
                val state = transformer.getProgress(progressHolder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress((progressHolder.progress / 100f).coerceIn(0f, 0.99f))
                }
                mainHandler.postDelayed(this, 250L)
            }
        }
        mainHandler.post(pollRunnable)

        cont.invokeOnCancellation {
            isFinished = true
            mainHandler.removeCallbacks(pollRunnable)
            mainHandler.post { transformer.cancel() }
        }
    }

    private fun scaleBitmapMax(bitmap: Bitmap, maxDim: Int): Bitmap {
        val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height, 1f)
        if (ratio >= 1f) return bitmap
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}

@UnstableApi
private class StudioDynamicOverlay(
    private val frameWidth: Int,
    private val frameHeight: Int,
    private val blurBox: BlurBoxState,
    private val cues: List<SubtitleCue>,
    private val trimStartMs: Long,
    private val antiCopyrightEnabled: Boolean,
    private val watermarkText: String,
    private val subtitleColor: Int,
    private val myanmarTypeface: Typeface? = null
) : BitmapOverlay() {

    private val overlayBitmap = Bitmap.createBitmap(frameWidth, frameHeight, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(overlayBitmap)

    private val blurFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb((180 + (blurBox.intensity * 65).toInt()).coerceIn(80, 245), 20, 19, 18)
        style = Paint.Style.FILL
    }
    private val blurBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(70, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val subBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(195, 16, 15, 14)
        style = Paint.Style.FILL
    }
    private val subTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = subtitleColor
        textSize = (frameHeight * 0.036f).coerceIn(24f, 64f)
        typeface = myanmarTypeface ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isFakeBoldText = true
        setShadowLayer(4f, 0f, 2f, Color.BLACK)
    }
    private val watermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(145, 255, 255, 255)
        textSize = (frameHeight * 0.024f).coerceIn(18f, 44f)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        setShadowLayer(3f, 0f, 1f, Color.argb(160, 0, 0, 0))
    }

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
        val currentMs = trimStartMs + (presentationTimeUs / 1000L)

        // 1. Watermark / Subtitle Blur Cover Box
        if (blurBox.enabled) {
            val left = blurBox.x * frameWidth
            val top = blurBox.y * frameHeight
            val right = (blurBox.x + blurBox.width) * frameWidth
            val bottom = (blurBox.y + blurBox.height) * frameHeight
            val rect = RectF(left, top, right, bottom)
            canvas.drawRoundRect(rect, 18f, 18f, blurFillPaint)
            canvas.drawRoundRect(rect, 18f, 18f, blurBorderPaint)
        }

        // 2. Timed Burmese Subtitle Caption
        val activeCue = cues.firstOrNull { currentMs in it.startMs..it.endMs }
        if (activeCue != null && activeCue.burmeseText.isNotBlank()) {
            val maxTextWidth = (frameWidth * 0.86f).toInt().coerceAtLeast(120)
            val layout = StaticLayout.Builder.obtain(
                activeCue.burmeseText,
                0,
                activeCue.burmeseText.length,
                subTextPaint,
                maxTextWidth
            ).setAlignment(Layout.Alignment.ALIGN_CENTER).build()

            val padX = 28f
            val padY = 16f
            val boxW = layout.width + padX * 2
            val boxH = layout.height + padY * 2
            val boxLeft = (frameWidth - boxW) / 2f
            val boxTop = (frameHeight * 0.80f - boxH / 2f).coerceIn(24f, frameHeight - boxH - 24f)

            canvas.drawRoundRect(
                RectF(boxLeft, boxTop, boxLeft + boxW, boxTop + boxH),
                20f,
                20f,
                subBgPaint
            )
            canvas.save()
            canvas.translate(boxLeft + padX, boxTop + padY)
            layout.draw(canvas)
            canvas.restore()
        }

        // 3. Anti-Copyright Dynamic Bouncing/Floating Brand Watermark
        if (antiCopyrightEnabled && watermarkText.isNotBlank()) {
            val seconds = presentationTimeUs / 1_000_000.0
            val textW = watermarkPaint.measureText(watermarkText)
            val margin = 36f
            val travelX = (frameWidth - textW - margin * 2).coerceAtLeast(1f)
            val travelY = (frameHeight - 120f - margin * 2).coerceAtLeast(1f)
            val normX = abs(((seconds * 0.14) % 2.0) - 1.0).toFloat()
            val normY = abs(((seconds * 0.09 + 0.35) % 2.0) - 1.0).toFloat()
            val wx = margin + normX * travelX
            val wy = margin + 40f + normY * travelY
            canvas.drawText(watermarkText, wx, wy, watermarkPaint)
        }

        return overlayBitmap
    }
}

@UnstableApi
private class SpecDynamicOverlay(
    private val frameWidth: Int,
    private val frameHeight: Int,
    private val totalDurationMs: Long,
    private val spec: VideoEditSpec,
    private val myanmarTypeface: Typeface? = null
) : BitmapOverlay() {

    private val overlayBitmap = Bitmap.createBitmap(frameWidth, frameHeight, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(overlayBitmap)
    private val minDim = minOf(frameWidth, frameHeight).toFloat()

    private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val alpha = (spec.vignetteStrength.coerceIn(0f, 0.85f) * 210).toInt()
        shader = RadialGradient(
            frameWidth / 2f,
            frameHeight / 2f,
            maxOf(frameWidth, frameHeight) * 0.65f,
            intArrayOf(Color.TRANSPARENT, Color.argb(alpha, 8, 8, 10)),
            floatArrayOf(0.55f, 1.0f),
            Shader.TileMode.CLAMP
        )
    }

    private val blurFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb((180 + (spec.blurBox.intensity * 65).toInt()).coerceIn(80, 245), 20, 19, 18)
        style = Paint.Style.FILL
    }

    private val subBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(205, 16, 15, 14)
        style = Paint.Style.FILL
    }
    private val subTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = spec.captionColorHex
        textSize = (frameHeight * 0.036f).coerceIn(22f, 52f)
        typeface = myanmarTypeface ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isFakeBoldText = true
        setShadowLayer(5f, 0f, 2f, Color.BLACK)
    }

    private val reCardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(218, 18, 17, 16)
        style = Paint.Style.FILL
    }
    private val reCardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(232, 184, 120)
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    private val reBadgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(217, 119, 87)
        style = Paint.Style.FILL
    }
    private val rePricePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = (minDim * 0.044f).coerceIn(22f, 44f)
        typeface = myanmarTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        isFakeBoldText = true
    }
    private val reDetailPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(240, 236, 228)
        textSize = (minDim * 0.030f).coerceIn(17f, 30f)
        typeface = myanmarTypeface ?: Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    private val reCtaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(232, 184, 120)
        textSize = (minDim * 0.028f).coerceIn(16f, 28f)
        typeface = myanmarTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        isFakeBoldText = true
    }

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
        val currentMs = spec.trimStartMs + (presentationTimeUs / 1000L)
        val seconds = presentationTimeUs / 1_000_000f

        // 1. Subtle Vignette
        if (spec.vignetteStrength > 0.05f) {
            canvas.drawRect(0f, 0f, frameWidth.toFloat(), frameHeight.toFloat(), vignettePaint)
        }

        // 2. Blur / Mask Cover Box
        if (spec.blurBox.enabled) {
            val rect = RectF(
                spec.blurBox.x * frameWidth,
                spec.blurBox.y * frameHeight,
                (spec.blurBox.x + spec.blurBox.width) * frameWidth,
                (spec.blurBox.y + spec.blurBox.height) * frameHeight
            )
            canvas.drawRoundRect(rect, 16f, 16f, blurFillPaint)
        }

        // 3. Real Estate Motion Graphics Card (animated slide-in & pop badge)
        if (spec.realEstate.enabled) {
            drawRealEstateOverlay(spec.realEstate, seconds)
        } else if (!spec.lowerThirdTitle.isNullOrBlank() || !spec.hookHeadline.isNullOrBlank()) {
            val headline = spec.hookHeadline ?: spec.lowerThirdTitle.orEmpty()
            val anim = (seconds / 0.6f).coerceIn(0f, 1f)
            val ease = 1f - (1f - anim) * (1f - anim)
            val titleW = (frameWidth * 0.84f).toInt().coerceAtLeast(160)
            val layout = StaticLayout.Builder.obtain(headline, 0, headline.length, reDetailPaint, titleW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build()
            val boxW = layout.width + 44f
            val boxH = layout.height + 24f
            val bx = (frameWidth - boxW) / 2f
            val by = (frameHeight * 0.10f) - (1f - ease) * 32f
            canvas.drawRoundRect(RectF(bx, by, bx + boxW, by + boxH), 16f, 16f, reCardBgPaint)
            canvas.drawRoundRect(RectF(bx, by, bx + boxW, by + boxH), 16f, 16f, reCardStrokePaint)
            canvas.save()
            canvas.translate(bx + 22f, by + 12f)
            layout.draw(canvas)
            canvas.restore()
        }

        // 4. Timed Burmese & English Captions
        if (spec.captionsEnabled && spec.cues.isNotEmpty()) {
            val activeCue = spec.cues.firstOrNull { currentMs in it.startMs..it.endMs }
                ?: spec.cues.firstOrNull { (presentationTimeUs / 1000L) in it.startMs..it.endMs }
            val captionText = activeCue?.let { it.burmeseText.ifBlank { it.englishText } }.orEmpty()
            if (captionText.isNotBlank()) {
                val maxW = (frameWidth * 0.84f).toInt().coerceAtLeast(140)
                val layout = StaticLayout.Builder.obtain(captionText, 0, captionText.length, subTextPaint, maxW)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .build()
                val padX = 26f
                val padY = 14f
                val boxW = if (spec.captionStyle == CaptionStyleOption.BAR) frameWidth * 0.90f else layout.width + padX * 2
                val boxH = layout.height + padY * 2
                val boxLeft = (frameWidth - boxW) / 2f
                val anchorFraction = when (spec.captionPosition) {
                    CaptionPosition.TOP -> 0.14f
                    CaptionPosition.CENTER -> 0.50f
                    CaptionPosition.BOTTOM -> if (spec.realEstate.enabled) 0.64f else 0.80f
                }
                val boxTop = (frameHeight * anchorFraction - boxH / 2f).coerceIn(28f, frameHeight - boxH - 28f)
                if (spec.captionStyle != CaptionStyleOption.OUTLINE) {
                    canvas.drawRoundRect(
                        RectF(boxLeft, boxTop, boxLeft + boxW, boxTop + boxH),
                        18f,
                        18f,
                        subBgPaint
                    )
                }
                canvas.save()
                canvas.translate((frameWidth - layout.width) / 2f, boxTop + padY)
                layout.draw(canvas)
                canvas.restore()
            }
        }

        // 5. Border / Edge Frame Effects (နယ်စပ်လုပ်ပေးခြင်း)
        drawBorderTreatment(spec.borderStyle, spec.borderColorHex, spec.borderWidthDp)

        // 6. Optional Progress Bar
        if (spec.progressBarEnabled && totalDurationMs > 0L) {
            val progress = ((presentationTimeUs / 1000f) / totalDurationMs.toFloat()).coerceIn(0f, 1f)
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(217, 119, 87) }
            canvas.drawRect(0f, frameHeight - 8f, frameWidth * progress, frameHeight.toFloat(), barPaint)
        }

        return overlayBitmap
    }

    private fun drawRealEstateOverlay(re: RealEstateGraphicsSpec, seconds: Float) {
        val anim = (seconds / 0.75f).coerceIn(0f, 1f)
        val ease = 1f - (1f - anim) * (1f - anim) * (1f - anim)
        val safeMargin = frameWidth * 0.055f

        // Top-left animated Price + Property Type Pill
        val priceLabel = buildString {
            if (re.propertyType.isNotBlank()) append(re.propertyType.uppercase())
            if (re.price.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(re.price)
            }
        }.ifBlank { "FEATURED PROPERTY" }

        val badgeTextW = rePricePaint.measureText(priceLabel).coerceAtMost(frameWidth * 0.82f)
        val badgeW = badgeTextW + 36f
        val badgeH = rePricePaint.textSize + 24f
        val slideOffset = -(1f - ease) * 140f
        val topRect = RectF(safeMargin + slideOffset, frameHeight * 0.06f, safeMargin + slideOffset + badgeW, frameHeight * 0.06f + badgeH)
        canvas.drawRoundRect(topRect, 14f, 14f, reBadgeBgPaint)
        canvas.drawText(priceLabel, topRect.left + 18f, topRect.centerY() + rePricePaint.textSize * 0.34f, rePricePaint)

        // Bottom Property Details Lower-Third Card
        val detailLines = buildList {
            if (re.location.isNotBlank()) add("📍 ${re.location}")
            val specsRow = listOfNotNull(
                re.sizeSqft.takeIf { it.isNotBlank() },
                re.bedsBaths.takeIf { it.isNotBlank() }
            ).joinToString("   •   ")
            if (specsRow.isNotBlank()) add("📐 $specsRow")
        }.joinToString("\n").ifBlank { "Premium Residence · Move-In Ready" }

        val cardW = frameWidth - safeMargin * 2
        val textLayout = StaticLayout.Builder.obtain(detailLines, 0, detailLines.length, reDetailPaint, (cardW - 36f).toInt().coerceAtLeast(120))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.15f)
            .build()

        val ctaHeight = if (re.agentCta.isNotBlank()) reCtaPaint.textSize + 14f else 0f
        val cardH = textLayout.height + ctaHeight + 34f
        val yRise = (1f - ease) * 90f
        val cardTop = frameHeight * 0.88f - cardH + yRise
        val cardRect = RectF(safeMargin, cardTop, frameWidth - safeMargin, cardTop + cardH)

        canvas.drawRoundRect(cardRect, 18f, 18f, reCardBgPaint)
        canvas.drawRoundRect(cardRect, 18f, 18f, reCardStrokePaint)
        canvas.save()
        canvas.translate(cardRect.left + 18f, cardRect.top + 16f)
        textLayout.draw(canvas)
        canvas.restore()

        if (re.agentCta.isNotBlank()) {
            canvas.drawText(
                re.agentCta,
                cardRect.left + 18f,
                cardRect.bottom - 14f,
                reCtaPaint
            )
        }
    }

    private fun drawBorderTreatment(style: VideoBorderStyle, borderColorHex: Int, widthDp: Float) {
        if (style == VideoBorderStyle.NONE) return
        val strokeW = (widthDp * (minDim / 360f)).coerceIn(6f, 44f)
        val half = strokeW / 2f

        when (style) {
            VideoBorderStyle.NONE -> Unit
            VideoBorderStyle.SOLID -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = borderColorHex
                    this.style = Paint.Style.STROKE
                    strokeWidth = strokeW
                }
                canvas.drawRect(half, half, frameWidth - half, frameHeight - half, p)
            }
            VideoBorderStyle.GRADIENT -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = strokeW
                    shader = LinearGradient(
                        0f, 0f, frameWidth.toFloat(), frameHeight.toFloat(),
                        intArrayOf(Color.rgb(217, 119, 87), Color.rgb(232, 184, 120), Color.rgb(86, 194, 168)),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRoundRect(RectF(half, half, frameWidth - half, frameHeight - half), 26f, 26f, p)
            }
            VideoBorderStyle.DOUBLE -> {
                val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = borderColorHex
                    this.style = Paint.Style.STROKE
                    strokeWidth = strokeW
                }
                val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(215, 255, 255, 255)
                    this.style = Paint.Style.STROKE
                    strokeWidth = (strokeW * 0.25f).coerceAtLeast(2.5f)
                }
                canvas.drawRect(half, half, frameWidth - half, frameHeight - half, outer)
                val inset = strokeW + 10f
                canvas.drawRect(inset, inset, frameWidth - inset, frameHeight - inset, inner)
            }
            VideoBorderStyle.ROUNDED_AMBIENT -> {
                val matte = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(235, 16, 15, 14)
                    this.style = Paint.Style.STROKE
                    strokeWidth = strokeW * 1.4f
                }
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(190, 232, 184, 120)
                    this.style = Paint.Style.STROKE
                    strokeWidth = 3f
                }
                canvas.drawRoundRect(RectF(half, half, frameWidth - half, frameHeight - half), 38f, 38f, matte)
                val inset = strokeW * 0.72f
                canvas.drawRoundRect(RectF(inset, inset, frameWidth - inset, frameHeight - inset), 30f, 30f, glow)
            }
        }
    }
}
