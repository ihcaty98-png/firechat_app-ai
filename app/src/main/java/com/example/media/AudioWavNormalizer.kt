package com.example.media

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.math.abs

/**
 * Decodes arbitrary audio or video tracks (MP4, M4A, MP3, OGG, OPUS, WEBM, 3GP, WAV)
 * into clean standard 16kHz mono PCM16 RIFF .wav files suitable for ElevenLabs voice cloning
 * and Gemini inline audio understanding.
 */
object AudioWavNormalizer {

    const val TARGET_SAMPLE_RATE = 16_000
    private const val MAX_SAMPLE_DURATION_MS = 55_000L
    private const val MIN_SAMPLE_DURATION_MS = 1_000L

    suspend fun normalizeToWav(
        context: Context,
        sourceFile: File
    ): File = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() < 512L) {
            throw IllegalArgumentException("Reference audio sample is missing or empty.")
        }

        val samplesDir = File(context.filesDir, "voice_samples").apply { mkdirs() }
        val outWav = File(samplesDir, "voice_norm_${System.currentTimeMillis()}.wav")

        val decoded = (
            decodeViaMediaCodec(sourceFile)
                ?: if (sourceFile.extension.equals("wav", ignoreCase = true)) {
                    decodeRawPcmWavFallback(sourceFile)
                } else {
                    null
                }
            ) ?: throw IllegalStateException(
            "Could not decode audio stream from ${sourceFile.name}. Try WAV, MP3, M4A, or record directly in-app."
        )

        val (pcmMono16k, durationMs) = decoded
        if (durationMs < MIN_SAMPLE_DURATION_MS || pcmMono16k.size < TARGET_SAMPLE_RATE) {
            throw IllegalArgumentException(
                "Voice sample is too short (${String.format("%.1f", durationMs / 1000f)}s). Please provide at least 1.0 second of clear speech."
            )
        }
        var peak = 0
        for (s in pcmMono16k) {
            val a = abs(s.toInt())
            if (a > peak) peak = a
        }
        if (peak < 28) {
            throw IllegalArgumentException("Voice sample appears completely silent. Please record or pick a clearer clip.")
        }

        writePcm16MonoWav(outWav, pcmMono16k, TARGET_SAMPLE_RATE)
        outWav
    }

    private fun decodeViaMediaCodec(sourceFile: File): Pair<ShortArray, Long>? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(sourceFile.absolutePath)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/", ignoreCase = true)) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return null

            extractor.selectTrack(audioTrackIndex)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: return null
            var sampleRate = if (audioFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else TARGET_SAMPLE_RATE
            var channels = if (audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else 1

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(audioFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            val maxMonoSamples = ((TARGET_SAMPLE_RATE * MAX_SAMPLE_DURATION_MS) / 1000L).toInt()
            val accumulatedMono = ByteArrayOutputStream(TARGET_SAMPLE_RATE * 2 * 10)
            var totalSourceFrames = 0L

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val readSize = extractor.readSampleData(inBuf, 0)
                            if (readSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val pts = extractor.sampleTime.coerceAtLeast(0L)
                                codec.queueInputBuffer(inIdx, 0, readSize, pts, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            val chunk = ByteArray(bufferInfo.size)
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            outBuf.get(chunk)

                            val pcmEncoding = runCatching {
                                if (codec.outputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                                    codec.outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                                } else AudioFormat.ENCODING_PCM_16BIT
                            }.getOrDefault(AudioFormat.ENCODING_PCM_16BIT)

                            val monoShorts = extractMono16Bit(chunk, channels, pcmEncoding)
                            totalSourceFrames += monoShorts.size
                            val resampled = resampleLinear(monoShorts, sampleRate, TARGET_SAMPLE_RATE)
                            val byteBuf = ByteBuffer.allocate(resampled.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                            resampled.forEach { byteBuf.putShort(it) }
                            accumulatedMono.write(byteBuf.array())

                            if (accumulatedMono.size() / 2 >= maxMonoSamples) {
                                outputDone = true
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            val rawOut = accumulatedMono.toByteArray()
            val finalCount = (rawOut.size / 2).coerceAtMost(maxMonoSamples)
            if (finalCount <= 0) return null
            val outShorts = ShortArray(finalCount)
            ByteBuffer.wrap(rawOut, 0, finalCount * 2)
                .order(ByteOrder.LITTLE_ENDIAN)
                .asShortBuffer()
                .get(outShorts)
            val durationMs = (finalCount * 1000L) / TARGET_SAMPLE_RATE
            outShorts to durationMs
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun decodeRawPcmWavFallback(file: File): Pair<ShortArray, Long>? {
        return runCatching {
            val bytes = file.readBytes()
            if (bytes.size < 44) return null
            val headerStr = String(bytes, 0, 4, Charsets.US_ASCII)
            val waveStr = String(bytes, 8, 4, Charsets.US_ASCII)
            if (headerStr != "RIFF" || waveStr != "WAVE") return null
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val channels = bb.getShort(22).toInt().coerceAtLeast(1)
            val sampleRate = bb.getInt(24).coerceAtLeast(8000)
            val bitsPerSample = bb.getShort(34).toInt()
            if (bitsPerSample != 16) return null

            var offset = 12
            var dataStart = 44
            var dataSize = bytes.size - 44
            while (offset + 8 <= bytes.size) {
                val id = String(bytes, offset, 4, Charsets.US_ASCII)
                val sz = bb.getInt(offset + 4).coerceAtLeast(0)
                if (id == "data") {
                    dataStart = offset + 8
                    dataSize = sz.coerceAtMost(bytes.size - dataStart)
                    break
                }
                offset += 8 + sz + (sz % 2)
            }
            if (dataSize <= 0 || dataStart >= bytes.size) return null
            val pcmSlice = bytes.copyOfRange(dataStart, dataStart + dataSize)
            val mono = extractMono16Bit(pcmSlice, channels, AudioFormat.ENCODING_PCM_16BIT)
            val resampled = resampleLinear(mono, sampleRate, TARGET_SAMPLE_RATE)
            val maxSamples = ((TARGET_SAMPLE_RATE * MAX_SAMPLE_DURATION_MS) / 1000L).toInt()
            val trimmed = if (resampled.size > maxSamples) resampled.copyOf(maxSamples) else resampled
            val durationMs = (trimmed.size * 1000L) / TARGET_SAMPLE_RATE
            trimmed to durationMs
        }.getOrNull()
    }

    private fun extractMono16Bit(chunk: ByteArray, channels: Int, pcmEncoding: Int): ShortArray {
        val ch = channels.coerceAtLeast(1)
        return if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
            val floats = chunk.size / 4
            val frames = floats / ch
            val fb = ByteBuffer.wrap(chunk, 0, floats * 4).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            ShortArray(frames) { frame ->
                var acc = 0f
                for (c in 0 until ch) {
                    acc += fb.get(frame * ch + c)
                }
                val avg = (acc / ch).coerceIn(-1f, 1f)
                (avg * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        } else {
            val shorts = chunk.size / 2
            val frames = shorts / ch
            val sb = ByteBuffer.wrap(chunk, 0, shorts * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            ShortArray(frames) { frame ->
                var acc = 0
                for (c in 0 until ch) {
                    acc += sb.get(frame * ch + c).toInt()
                }
                (acc / ch).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
    }

    private fun resampleLinear(input: ShortArray, inRate: Int, outRate: Int): ShortArray {
        if (input.isEmpty() || inRate <= 0 || inRate == outRate) return input
        val outLen = ((input.size.toLong() * outRate) / inRate).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        val ratio = inRate.toDouble() / outRate.toDouble()
        for (i in 0 until outLen) {
            val pos = i * ratio
            val idx0 = pos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceAtMost(input.lastIndex)
            val frac = pos - idx0
            val v = input[idx0] * (1.0 - frac) + input[idx1] * frac
            out[i] = v.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    fun writePcm16MonoWav(file: File, pcm: ShortArray, sampleRate: Int = TARGET_SAMPLE_RATE) {
        val dataSize = pcm.size * 2
        val header = createWavHeader(dataSize, sampleRate)
        val pcmBuffer = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        pcm.forEach { pcmBuffer.putShort(it) }
        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcmBuffer.array())
        }
    }

    fun createWavHeader(dataSize: Int, sampleRate: Int = TARGET_SAMPLE_RATE): ByteArray =
        ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()
}

/**
 * In-app microphone recorder producing verified 16kHz mono PCM16 RIFF .wav voice samples
 * for instant ElevenLabs cloning and Gemini voice matching.
 */
class WavMicRecorder(private val context: Context) {

    @Volatile
    private var recording = false
    private var audioRecord: AudioRecord? = null
    private var workerThread: Thread? = null
    private var outputFile: File? = null
    private var writtenDataBytes: Long = 0L

    @SuppressLint("MissingPermission")
    fun startRecording(): Result<File> {
        if (recording) {
            return Result.failure(IllegalStateException("Recording already in progress."))
        }
        val sampleRate = AudioWavNormalizer.TARGET_SAMPLE_RATE
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            return Result.failure(IllegalStateException("Microphone hardware buffer unavailable."))
        }
        val dir = File(context.filesDir, "voice_samples").apply { mkdirs() }
        val target = File(dir, "rec_voice_${System.currentTimeMillis()}.wav")
        val rec = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf * 2, 4096)
            )
        }.getOrElse {
            return Result.failure(IllegalStateException("Unable to initialize microphone: ${it.localizedMessage}"))
        }
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { rec.release() }
            return Result.failure(IllegalStateException("Microphone failed to initialize (check permission)."))
        }

        return try {
            FileOutputStream(target).use { it.write(AudioWavNormalizer.createWavHeader(0, sampleRate)) }
            writtenDataBytes = 0L
            outputFile = target
            audioRecord = rec
            recording = true
            rec.startRecording()

            workerThread = thread(name = "FirechatWavMicRecorder") {
                val buf = ByteArray(maxOf(minBuf, 2048))
                runCatching {
                    FileOutputStream(target, true).use { fos ->
                        while (recording) {
                            val read = rec.read(buf, 0, buf.size)
                            if (read > 0) {
                                fos.write(buf, 0, read)
                                writtenDataBytes += read
                            }
                        }
                    }
                }
            }
            Result.success(target)
        } catch (t: Throwable) {
            recording = false
            runCatching { rec.stop() }
            runCatching { rec.release() }
            audioRecord = null
            Result.failure(IllegalStateException("Recording failed: ${t.localizedMessage}"))
        }
    }

    fun stopAndFinalize(): Result<File> {
        recording = false
        val rec = audioRecord
        audioRecord = null
        runCatching { rec?.stop() }
        runCatching { workerThread?.join(1500L) }
        workerThread = null
        runCatching { rec?.release() }

        val file = outputFile ?: return Result.failure(IllegalStateException("No recorded audio file found."))
        outputFile = null
        val dataSize = (file.length() - 44L).coerceAtLeast(0L).toInt()
        if (dataSize < AudioWavNormalizer.TARGET_SAMPLE_RATE * 2) {
            runCatching { file.delete() }
            return Result.failure(IllegalArgumentException("Recording too short — speak for at least 1.5 seconds."))
        }
        runCatching {
            RandomAccessFile(file, "rw").use { raf ->
                raf.seek(4)
                raf.write(intToLittleEndian(36 + dataSize))
                raf.seek(40)
                raf.write(intToLittleEndian(dataSize))
            }
        }
        return Result.success(file)
    }

    fun cancel() {
        recording = false
        val rec = audioRecord
        audioRecord = null
        runCatching { rec?.stop() }
        runCatching { workerThread?.join(600L) }
        workerThread = null
        runCatching { rec?.release() }
        outputFile?.let { runCatching { it.delete() } }
        outputFile = null
    }

    private fun intToLittleEndian(v: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()
}
