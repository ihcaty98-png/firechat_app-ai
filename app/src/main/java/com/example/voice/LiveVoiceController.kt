package com.example.voice

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class LiveVoiceController(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var pendingSpeakRequest: Pair<String, () -> Unit>? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager: AudioManager? =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _rmsDb = MutableStateFlow(0f)
    val rmsDb: StateFlow<Float> = _rmsDb.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    fun clearError() {
        _voiceError.value = null
    }

    fun setSpeakerphone(enabled: Boolean) {
        runCatching {
            audioManager?.let { am ->
                am.mode = if (enabled) AudioManager.MODE_NORMAL else AudioManager.MODE_IN_COMMUNICATION
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = enabled
            }
        }
    }

    fun ensureTtsInitialized(languageTag: String = "my-MM") {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                val locale = Locale.forLanguageTag(languageTag)
                val res = tts?.setLanguage(locale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.language = Locale.US
                }
                val queued = pendingSpeakRequest
                pendingSpeakRequest = null
                if (queued != null) {
                    mainHandler.post { speakReply(queued.first, queued.second) }
                }
            } else {
                val queued = pendingSpeakRequest
                pendingSpeakRequest = null
                queued?.second?.let { onDone -> mainHandler.post(onDone) }
            }
        }
    }

    fun startListening(
        languageCode: String = "my-MM",
        onNoMatchOrTimeout: (() -> Unit)? = null,
        onRecoverableError: ((Int) -> Unit)? = null,
        onFinalResult: (String) -> Unit
    ) {
        mainHandler.post {
            _voiceError.value = null
            _partialTranscript.value = ""
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _voiceError.value = "Speech recognition service is unavailable on this device."
                return@post
            }
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {
                        _rmsDb.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _isListening.value = false
                        _rmsDb.value = 0f
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                        _rmsDb.value = 0f
                        when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                                onNoMatchOrTimeout?.invoke()
                            }
                            SpeechRecognizer.ERROR_CLIENT -> {
                                // Intentional cancel/restart
                            }
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                                _voiceError.value = "Microphone permission is required for Live Voice."
                            }
                            SpeechRecognizer.ERROR_AUDIO,
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                            SpeechRecognizer.ERROR_SERVER -> {
                                if (onRecoverableError != null) {
                                    onRecoverableError(error)
                                } else {
                                    _voiceError.value = "Voice input interrupted ($error). Tap Retry or Mic to continue."
                                }
                            }
                            else -> {
                                if (onRecoverableError != null) {
                                    onRecoverableError(error)
                                } else {
                                    _voiceError.value = "Voice input interrupted ($error). Tap Retry or Mic to continue."
                                }
                            }
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        _rmsDb.value = 0f
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (text.isNotBlank()) {
                            _partialTranscript.value = text
                            onFinalResult(text)
                        } else {
                            onNoMatchOrTimeout?.invoke()
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            _partialTranscript.value = partial
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageCode)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1700L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1300L)
            }
            speechRecognizer?.startListening(intent)
        }
    }

    fun stopListening() {
        mainHandler.post {
            _isListening.value = false
            _rmsDb.value = 0f
            runCatching { speechRecognizer?.cancel() }
        }
    }

    fun speakReply(text: String, onDone: () -> Unit = {}) {
        ensureTtsInitialized()
        val engine = tts
        if (engine == null || !isTtsReady) {
            pendingSpeakRequest = text to onDone
            return
        }
        pendingSpeakRequest = null
        val utteranceId = UUID.randomUUID().toString()
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {
                if (id == utteranceId) _isSpeaking.value = true
            }

            override fun onDone(id: String?) {
                if (id == utteranceId) {
                    _isSpeaking.value = false
                    mainHandler.post { onDone() }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) {
                    _isSpeaking.value = false
                    mainHandler.post { onDone() }
                }
            }
        })
        val hasBurmese = text.any { it in '\u1000'..'\u109F' }
        val targetLocale = if (hasBurmese) Locale("my", "MM") else Locale.US
        val langResult = engine.setLanguage(targetLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.language = Locale.US
        }
        engine.speak(text.take(1600), TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stopSpeakingOnly() {
        pendingSpeakRequest = null
        runCatching { tts?.stop() }
        _isSpeaking.value = false
    }

    fun stopSpeaking() {
        stopSpeakingOnly()
    }

    fun release() {
        mainHandler.post {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
        }
        setSpeakerphone(true)
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
