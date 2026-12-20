package com.example.media

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.model.BurmeseVoiceProfile
import com.example.data.model.SubtitleCue
import com.example.data.repository.GeminiStudioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.sqrt

class BurmeseDubbingEngine(
    private val context: Context,
    private val geminiRepo: GeminiStudioRepository = GeminiStudioRepository()
) {

    suspend fun synthesizeSynchronizedDubTrack(
        cues: List<SubtitleCue>,
        totalDurationMs: Long,
        voiceProfile: BurmeseVoiceProfile,
        geminiApiKey: String = "",
        geminiApiKeys: List<String> = emptyList(),
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val outDir = File(context.filesDir, "dub_audio").apply { mkdirs() }
        val masterWav = File(outDir, "burmese_dub_${System.currentTimeMillis()}.wav")

        val sampleRate = 22050
        val totalSamplesLong = ((totalDurationMs.coerceAtLeast(3_000L) * sampleRate) / 1000L)
            .coerceAtLeast(1L)
        val totalDataBytesLong = totalSamplesLong * 2L

        val lockedKeys = (geminiApiKeys + listOfNotNull(geminiApiKey.takeIf { it.isNotBlank() }))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        // Lock ONE consistent Burmese (my-MM) synthesis engine across the entire video.
        // Never silently switch to English (Locale.US) mid-video when a segment retries.
        val useLockedGeminiNeuralVoice = lockedKeys.isNotEmpty()
        var offlineBurmeseTts: TextToSpeech? = null

        val sortedCues = cues.sortedBy { it.startMs }
        var synthesizedSegmentCount = 0
        var totalSpeechPeak = 0
        var totalSpeechSumSq = 0.0
        var totalSpeechSamples = 0L

        RandomAccessFile(masterWav, "rw").use { raf ->
            raf.setLength(0L)
            writeWavHeaderToRaf(raf, totalDataBytesLong.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), sampleRate)
            // Stream zero-filled PCM bed directly to disk in 16KB chunks (no multi-hour RAM allocation)
            val zeroChunk = ByteArray(16 * 1024)
            var remainingZeros = totalDataBytesLong
            while (remainingZeros > 0L) {
                val writeNow = minOf(zeroChunk.size.toLong(), remainingZeros).toInt()
                raf.write(zeroChunk, 0, writeNow)
                remainingZeros -= writeNow
            }

            try {
                if (!useLockedGeminiNeuralVoice) {
                    offlineBurmeseTts = initStrictBurmeseTts(voiceProfile)
                }

                sortedCues.forEachIndexed { index, cue ->
                    val rawText = cue.burmeseText.ifBlank { cue.englishText }.trim()
                    val normalized = normalizeBurmeseNarrationText(rawText)
                    if (normalized.isNotEmpty()) {
                        val nextStartMs = sortedCues.getOrNull(index + 1)?.startMs ?: totalDurationMs
                        val rawWindowMs = (cue.endMs - cue.startMs).coerceAtLeast(900L)
                        val nonOverlappingCeilingMs = (nextStartMs - cue.startMs - 55L).coerceAtLeast(750L)
                        val targetWindowMs = minOf(rawWindowMs, nonOverlappingCeilingMs)

                        val chunks = splitBurmeseIntoSpeechChunks(normalized, maxChunkChars = 90)
                        val chunkPcmList = mutableListOf<ShortArray>()

                        for ((chunkIdx, chunkText) in chunks.withIndex()) {
                            if (useLockedGeminiNeuralVoice && (index > 0 || chunkIdx > 0)) {
                                // Gentle pacing prevents burst RPM 429 failures mid-video
                                delay(160L)
                            }
                            val validChunk = if (useLockedGeminiNeuralVoice) {
                                synthesizeGeminiChunkWithRetries(
                                    apiKeys = lockedKeys,
                                    text = chunkText,
                                    voiceName = voiceProfile.geminiVoiceName,
                                    sampleRate = sampleRate,
                                    segmentLabel = "segment ${index + 1}.${chunkIdx + 1}"
                                )
                            } else {
                                synthesizeOfflineBurmeseChunkWithRetries(
                                    tts = offlineBurmeseTts!!,
                                    voiceProfile = voiceProfile,
                                    text = chunkText,
                                    outDir = outDir,
                                    sampleRate = sampleRate,
                                    targetWindowMs = (targetWindowMs / chunks.size.coerceAtLeast(1)).coerceAtLeast(650L),
                                    segmentLabel = "segment ${index + 1}.${chunkIdx + 1}"
                                )
                            }
                            chunkPcmList.add(validChunk)
                        }

                        val combinedSegment = concatChunksWithBreathGap(
                            chunks = chunkPcmList,
                            sampleRate = sampleRate,
                            gapMs = 55L
                        )
                        val fittedSegment = applyEdgeFade(
                            pcm = fitPcmToWindowSmooth(combinedSegment, sampleRate, targetWindowMs),
                            sampleRate = sampleRate
                        )
                        if (!isValidSpeechSegment(fittedSegment, sampleRate)) {
                            throw IllegalStateException(
                                "Generated Burmese dubbing audio for segment ${index + 1} was empty or corrupted."
                            )
                        }

                        val startSample = ((cue.startMs * sampleRate) / 1000L)
                            .coerceIn(0L, (totalSamplesLong - 1L).coerceAtLeast(0L))
                        val nextStartSample = ((nextStartMs * sampleRate) / 1000L)
                            .coerceIn(startSample, totalSamplesLong)
                        val availableSamples = (totalSamplesLong - startSample).coerceAtLeast(0L)
                        val maxAllowedSamples = (nextStartSample - startSample - ((sampleRate * 35L) / 1000L))
                            .coerceAtLeast(minOf(fittedSegment.size.toLong(), availableSamples))
                        val copyLen = minOf(
                            fittedSegment.size.toLong(),
                            availableSamples,
                            maxAllowedSamples.coerceAtLeast(0L)
                        ).toInt()

                        if (copyLen > 0) {
                            val endFadeSamples = ((sampleRate * 14) / 1000).coerceIn(1, (copyLen / 4).coerceAtLeast(1))
                            val segBuffer = ByteBuffer.allocate(copyLen * 2).order(ByteOrder.LITTLE_ENDIAN)
                            for (s in 0 until copyLen) {
                                val tailAtten = if (copyLen < fittedSegment.size && s >= copyLen - endFadeSamples) {
                                    (copyLen - 1 - s).toFloat() / endFadeSamples.toFloat()
                                } else {
                                    1f
                                }
                                val sampleVal = (fittedSegment[s] * tailAtten)
                                    .toInt()
                                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                    .toShort()
                                val absVal = abs(sampleVal.toInt())
                                if (absVal > totalSpeechPeak) totalSpeechPeak = absVal
                                totalSpeechSumSq += sampleVal.toDouble() * sampleVal.toDouble()
                                totalSpeechSamples++
                                segBuffer.putShort(sampleVal)
                            }
                            raf.seek(44L + startSample * 2L)
                            raf.write(segBuffer.array())
                        }
                        synthesizedSegmentCount++
                    }
                    onProgress((index + 1).toFloat() / sortedCues.size.coerceAtLeast(1).toFloat())
                }
            } finally {
                offlineBurmeseTts?.stop()
                offlineBurmeseTts?.shutdown()
            }
        }

        val overallRms = if (totalSpeechSamples > 0L) sqrt(totalSpeechSumSq / totalSpeechSamples.toDouble()) else 0.0
        if (synthesizedSegmentCount > 0 && (totalSpeechPeak < 180 || overallRms < 35.0)) {
            throw IllegalStateException("Burmese dubbing track validation failed (output audio contained no speech).")
        }

        masterWav
    }

    internal fun writeWavHeaderToRaf(raf: RandomAccessFile, dataSize: Int, sampleRate: Int) {
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1)
        header.putShort(1)
        header.putInt(sampleRate)
        header.putInt(sampleRate * 2)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)
        raf.seek(0L)
        raf.write(header.array())
    }

    private suspend fun synthesizeGeminiChunkWithRetries(
        apiKeys: List<String>,
        text: String,
        voiceName: String,
        sampleRate: Int,
        segmentLabel: String
    ): ShortArray {
        var lastNullReason = "Gemini Burmese voice returned empty audio"
        for (attempt in 1..3) {
            val pcm = geminiRepo.synthesizeGeminiTtsPcmWithPool(
                apiKeys = apiKeys,
                text = text,
                voiceName = voiceName,
                targetSampleRate = sampleRate
            )
            if (pcm != null && isValidSpeechSegment(pcm, sampleRate)) {
                return pcm
            }
            lastNullReason = if (pcm == null) {
                "Gemini Burmese TTS rate-limited or unreachable"
            } else {
                "Gemini Burmese TTS returned invalid/silent audio"
            }
            if (attempt < 3) {
                delay(750L * attempt)
            }
        }
        throw IllegalStateException(
            "Consistent Burmese voice synthesis failed on $segmentLabel ($lastNullReason). " +
                "Please check your network or API keys in AI Hub and tap Retry."
        )
    }

    private suspend fun synthesizeOfflineBurmeseChunkWithRetries(
        tts: TextToSpeech,
        voiceProfile: BurmeseVoiceProfile,
        text: String,
        outDir: File,
        sampleRate: Int,
        targetWindowMs: Long,
        segmentLabel: String
    ): ShortArray {
        for (attempt in 1..2) {
            val segmentFile = File(outDir, "seg_my_${System.currentTimeMillis()}_$attempt.wav")
            try {
                // Re-assert Burmese locale before each utterance so system TTS never drifts
                val myLocale = Locale.Builder().setLanguage("my").setRegion("MM").build()
                tts.language = myLocale
                tts.setPitch(voiceProfile.pitch)
                tts.setSpeechRate(voiceProfile.baseRate)
                synthesizeTtsToFile(tts, text, segmentFile)

                val rawWavSamples = readWavMonoPcm(segmentFile, sampleRate)
                val actualMs = (rawWavSamples.size * 1000L) / sampleRate
                val fitted = if (actualMs > targetWindowMs * 1.15f && actualMs > 0) {
                    val ratio = (actualMs.toFloat() / targetWindowMs.toFloat()).coerceIn(1.0f, 1.45f)
                    tts.setSpeechRate((voiceProfile.baseRate * ratio).coerceIn(0.75f, 1.50f))
                    synthesizeTtsToFile(tts, text, segmentFile)
                    readWavMonoPcm(segmentFile, sampleRate)
                } else {
                    rawWavSamples
                }
                if (isValidSpeechSegment(fitted, sampleRate)) {
                    return fitted
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Retry once before failing
            } finally {
                segmentFile.delete()
            }
            delay(250L)
        }
        throw IllegalStateException(
            "Offline Burmese (my-MM) TTS produced invalid/empty audio on $segmentLabel. " +
                "Add a Gemini API key in AI Hub for studio Burmese voice dubbing."
        )
    }

    internal fun normalizeBurmeseNarrationText(raw: String): String {
        var text = raw
            .replace(Regex("""https?://\S+"""), " ")
            .replace(Regex("""\[[^\]]*]"""), " ")
            .replace(Regex("""[*_`~#>]+"""), " ")
            .replace("|", " ")
            .replace("•", " ")

        val hasMyanmar = text.any { it in '\u1000'..'\u109F' }
        if (hasMyanmar) {
            // Convert ASCII digits to Myanmar digits inside Burmese narration so speech engines do not switch to English
            val sb = StringBuilder(text.length)
            for (ch in text) {
                if (ch in '0'..'9') {
                    sb.append(('\u1040'.code + (ch - '0')).toChar())
                } else {
                    sb.append(ch)
                }
            }
            text = sb.toString()
        }

        // Remove surrogate emojis & control chars while keeping Myanmar, Latin letters, digits, and punctuation
        val cleaned = StringBuilder(text.length)
        for (ch in text) {
            if (Character.isSurrogate(ch)) continue
            if (Character.isISOControl(ch) && ch != '\n' && ch != ' ') continue
            cleaned.append(ch)
        }

        return cleaned.toString()
            .replace(Regex("""\s+"""), " ")
            .replace(Regex("""။{2,}"""), "။")
            .replace(Regex("""၊{2,}"""), "၊")
            .trim()
    }

    internal fun splitBurmeseIntoSpeechChunks(text: String, maxChunkChars: Int = 90): List<String> {
        if (text.length <= maxChunkChars) return listOf(text)
        val rawSentences = text
            .split(Regex("""(?<=[။။.!?\n])"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val result = mutableListOf<String>()
        for (sentence in rawSentences) {
            if (sentence.length <= maxChunkChars) {
                result.add(sentence)
                continue
            }
            val subClauses = sentence
                .split(Regex("""(?<=[၊,;:])"""))
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            val current = StringBuilder()
            for (clause in subClauses) {
                if (clause.length > maxChunkChars) {
                    if (current.isNotEmpty()) {
                        result.add(current.toString().trim())
                        current.clear()
                    }
                    // Fallback word/whitespace split for very long unpunctuated clauses
                    var start = 0
                    while (start < clause.length) {
                        val targetEnd = (start + maxChunkChars).coerceAtMost(clause.length)
                        val splitAt = if (targetEnd < clause.length) {
                            clause.lastIndexOf(' ', targetEnd).takeIf { it > start + 25 } ?: targetEnd
                        } else {
                            targetEnd
                        }
                        val part = clause.substring(start, splitAt).trim()
                        if (part.isNotEmpty()) result.add(part)
                        start = splitAt
                    }
                } else if (current.length + clause.length + 1 > maxChunkChars && current.isNotEmpty()) {
                    result.add(current.toString().trim())
                    current.clear()
                    current.append(clause)
                } else {
                    if (current.isNotEmpty()) current.append(' ')
                    current.append(clause)
                }
            }
            if (current.isNotEmpty()) {
                result.add(current.toString().trim())
            }
        }
        return result.ifEmpty { listOf(text) }
    }

    private fun concatChunksWithBreathGap(
        chunks: List<ShortArray>,
        sampleRate: Int,
        gapMs: Long
    ): ShortArray {
        if (chunks.isEmpty()) return ShortArray(0)
        if (chunks.size == 1) return chunks.first()
        val gapSamples = ((sampleRate * gapMs) / 1000L).toInt().coerceAtLeast(0)
        val totalLen = chunks.sumOf { it.size } + gapSamples * (chunks.size - 1)
        val out = ShortArray(totalLen)
        var cursor = 0
        chunks.forEachIndexed { idx, chunk ->
            System.arraycopy(chunk, 0, out, cursor, chunk.size)
            cursor += chunk.size
            if (idx < chunks.lastIndex) cursor += gapSamples
        }
        return out
    }

    private fun isValidSpeechSegment(pcm: ShortArray, sampleRate: Int): Boolean {
        val minSamples = (sampleRate * 120) / 1000
        if (pcm.size < minSamples) return false
        var sumSq = 0.0
        var peak = 0
        for (s in pcm) {
            val v = abs(s.toInt())
            if (v > peak) peak = v
            sumSq += s.toDouble() * s.toDouble()
        }
        val rms = sqrt(sumSq / pcm.size)
        return peak >= 180 && rms >= 35.0
    }

    private fun applyEdgeFade(pcm: ShortArray, sampleRate: Int): ShortArray {
        if (pcm.isEmpty()) return pcm
        val fadeIn = ((sampleRate * 8) / 1000).coerceIn(1, pcm.size / 4)
        val fadeOut = ((sampleRate * 14) / 1000).coerceIn(1, pcm.size / 4)
        val out = pcm.copyOf()
        for (i in 0 until fadeIn) {
            out[i] = (out[i] * (i.toFloat() / fadeIn.toFloat())).toInt().toShort()
        }
        for (i in 0 until fadeOut) {
            val idx = out.size - 1 - i
            out[idx] = (out[idx] * (i.toFloat() / fadeOut.toFloat())).toInt().toShort()
        }
        return out
    }

    private fun fitPcmToWindowSmooth(rawPcm: ShortArray, sampleRate: Int, targetWindowMs: Long): ShortArray {
        if (rawPcm.isEmpty()) return rawPcm
        val actualMs = (rawPcm.size * 1000L) / sampleRate
        if (actualMs <= targetWindowMs * 1.12f) return rawPcm
        val ratio = (actualMs.toDouble() / targetWindowMs.toDouble()).coerceIn(1.0, 1.45)
        val outLen = (rawPcm.size / ratio).toInt().coerceAtLeast(1)
        return ShortArray(outLen) { i ->
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, rawPcm.size - 1)
            val idx1 = (idx0 + 1).coerceAtMost(rawPcm.size - 1)
            val frac = srcPos - idx0
            val sample = rawPcm[idx0] * (1.0 - frac) + rawPcm[idx1] * frac
            sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private suspend fun initStrictBurmeseTts(profile: BurmeseVoiceProfile): TextToSpeech =
        suspendCancellableCoroutine { cont ->
            var engineRef: TextToSpeech? = null
            engineRef = TextToSpeech(context.applicationContext) { status ->
                if (!cont.isActive) return@TextToSpeech
                val engine = engineRef ?: return@TextToSpeech
                if (status == TextToSpeech.SUCCESS) {
                    val myanmarLocale = Locale.Builder().setLanguage("my").setRegion("MM").build()
                    val res = engine.setLanguage(myanmarLocale)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.shutdown()
                        cont.resumeWithException(
                            IllegalStateException(
                                "Burmese (my-MM) offline speech voice is not installed on this device. " +
                                    "Add an active Gemini API key in AI Hub to use consistent Burmese neural dubbing."
                            )
                        )
                        return@TextToSpeech
                    }
                    runCatching {
                        val myVoice = engine.voices?.firstOrNull {
                            it.locale?.language.equals("my", ignoreCase = true) && !it.isNetworkConnectionRequired
                        } ?: engine.voices?.firstOrNull {
                            it.locale?.language.equals("my", ignoreCase = true)
                        }
                        if (myVoice != null) engine.voice = myVoice
                    }
                    engine.setPitch(profile.pitch)
                    engine.setSpeechRate(profile.baseRate)
                    cont.resume(engine)
                } else {
                    cont.resumeWithException(IllegalStateException("Android TextToSpeech initialization failed ($status)."))
                }
            }
        }

    private suspend fun synthesizeTtsToFile(
        tts: TextToSpeech,
        text: String,
        outputFile: File
    ) = suspendCancellableCoroutine { cont ->
        val utteranceId = UUID.randomUUID().toString()
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id == utteranceId && cont.isActive) {
                    cont.resume(Unit)
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId && cont.isActive) {
                    cont.resumeWithException(IllegalStateException("TTS synthesis error"))
                }
            }

            override fun onError(id: String?, errorCode: Int) {
                if (id == utteranceId && cont.isActive) {
                    cont.resumeWithException(IllegalStateException("TTS synthesis failed ($errorCode)"))
                }
            }
        })
        val params = Bundle()
        val result = tts.synthesizeToFile(text, params, outputFile, utteranceId)
        if (result != TextToSpeech.SUCCESS && cont.isActive) {
            cont.resumeWithException(IllegalStateException("TTS synthesizeToFile returned error $result"))
        }
    }

    private fun readWavMonoPcm(file: File, targetRate: Int): ShortArray {
        if (!file.exists() || file.length() <= 44) return ShortArray(0)
        return try {
            val extractor = MediaExtractor()
            extractor.setDataSource(file.absolutePath)
            var inputRate = targetRate
            var channels = 1
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    inputRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    break
                }
            }
            extractor.release()

            val bytes = FileInputStream(file).use { it.readBytes() }
            val dataOffset = findWavDataOffset(bytes)
            val rawShortCount = (bytes.size - dataOffset) / 2
            val rawShorts = ShortArray(rawShortCount)
            ByteBuffer.wrap(bytes, dataOffset, rawShortCount * 2)
                .order(ByteOrder.LITTLE_ENDIAN)
                .asShortBuffer()
                .get(rawShorts)

            val mono = if (channels > 1) {
                ShortArray(rawShorts.size / channels) { idx ->
                    var sum = 0
                    for (c in 0 until channels) sum += rawShorts[idx * channels + c]
                    (sum / channels).toShort()
                }
            } else {
                rawShorts
            }

            if (inputRate == targetRate || mono.isEmpty()) {
                mono
            } else {
                val outLen = ((mono.size.toLong() * targetRate) / inputRate).toInt().coerceAtLeast(1)
                ShortArray(outLen) { i ->
                    val srcPos = (i.toDouble() * inputRate) / targetRate
                    val idx0 = srcPos.toInt().coerceIn(0, mono.size - 1)
                    val idx1 = (idx0 + 1).coerceAtMost(mono.size - 1)
                    val frac = srcPos - idx0
                    val sample = mono[idx0] * (1.0 - frac) + mono[idx1] * frac
                    sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ShortArray(0)
        }
    }

    private fun findWavDataOffset(bytes: ByteArray): Int {
        for (i in 12 until bytes.size - 8) {
            if (bytes[i] == 'd'.code.toByte() &&
                bytes[i + 1] == 'a'.code.toByte() &&
                bytes[i + 2] == 't'.code.toByte() &&
                bytes[i + 3] == 'a'.code.toByte()
            ) {
                return i + 8
            }
        }
        return 44.coerceAtMost(bytes.size)
    }

    private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        val dataSize = pcm.size * 2
        val byteStream = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1)
        header.putShort(1)
        header.putInt(sampleRate)
        header.putInt(sampleRate * 2)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)
        byteStream.write(header.array())

        val pcmBuffer = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        pcm.forEach { pcmBuffer.putShort(it) }
        byteStream.write(pcmBuffer.array())

        FileOutputStream(file).use { it.write(byteStream.toByteArray()) }
    }
}
