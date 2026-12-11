package com.example.engine

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

enum class VoiceEngineState {
    IDLE,
    WAKE_ARMED,
    LISTENING,
    SPEAKING
}

data class VoiceOption(
    val id: String,
    val displayName: String,
    val localeTag: String
)

class VoiceEngine(private val appContext: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private var wakePhraseNormalized = "hey jarvis"
    private var preferOffline = false
    private var continuousWakeEnabled = false
    private var awaitingCommandAfterWake = false
    private var onCommandCaptured: ((String) -> Unit)? = null
    private var onWakeDetected: (() -> Unit)? = null
    private var onErrorMessage: ((String) -> Unit)? = null

    private val _state = MutableStateFlow(VoiceEngineState.IDLE)
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    val isRecognitionAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(appContext)

    init {
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                tts?.language = Locale.getDefault()
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.value = VoiceEngineState.SPEAKING
                    }

                    override fun onDone(utteranceId: String?) {
                        _state.value = if (continuousWakeEnabled) {
                            VoiceEngineState.WAKE_ARMED
                        } else {
                            VoiceEngineState.IDLE
                        }
                        if (continuousWakeEnabled) {
                            scheduleWakeRestart(350L)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.value = if (continuousWakeEnabled) {
                            VoiceEngineState.WAKE_ARMED
                        } else {
                            VoiceEngineState.IDLE
                        }
                    }
                })
                loadInstalledVoices()
            }
        }
    }

    private fun loadInstalledVoices() {
        val rawVoices = tts?.voices.orEmpty()
        val sorted = rawVoices
            .filter { !it.isNetworkConnectionRequired || it.quality >= android.speech.tts.Voice.QUALITY_NORMAL }
            .sortedWith(
                compareByDescending<android.speech.tts.Voice> { it.quality }
                    .thenBy { it.locale.displayLanguage }
            )
            .take(18)
        _availableVoices.value = sorted.map { v ->
            val qualityTag = if (v.quality >= android.speech.tts.Voice.QUALITY_HIGH) "HD" else "Std"
            VoiceOption(
                id = v.name,
                displayName = "${v.locale.displayLanguage} (${v.locale.country.ifBlank { "Global" }}) • $qualityTag",
                localeTag = v.locale.toLanguageTag()
            )
        }
    }

    fun applyTtsConfig(pitch: Float, rate: Float, voiceId: String) {
        if (!ttsReady) return
        tts?.setPitch(pitch.coerceIn(0.6f, 1.5f))
        tts?.setSpeechRate(rate.coerceIn(0.6f, 1.6f))
        if (voiceId.isNotBlank()) {
            tts?.voices?.firstOrNull { it.name == voiceId }?.let { chosen ->
                tts?.voice = chosen
            }
        }
    }

    fun speak(text: String) {
        if (!ttsReady || text.isBlank()) return
        stopListeningInternal()
        val cleanText = text.replace(Regex("[*_`#]"), "").trim()
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        tts?.stop()
        _state.value = if (continuousWakeEnabled) VoiceEngineState.WAKE_ARMED else VoiceEngineState.IDLE
    }

    fun configureCallbacks(
        onCommand: (String) -> Unit,
        onWake: () -> Unit,
        onError: (String) -> Unit
    ) {
        onCommandCaptured = onCommand
        onWakeDetected = onWake
        onErrorMessage = onError
    }

    fun updateRecognitionPrefs(wakePhrase: String, offlinePreferred: Boolean) {
        wakePhraseNormalized = wakePhrase.trim().lowercase(Locale.ROOT).ifBlank { "hey jarvis" }
        preferOffline = offlinePreferred
    }

    fun setWakeWordMonitoring(enabled: Boolean) {
        continuousWakeEnabled = enabled
        awaitingCommandAfterWake = false
        if (enabled) {
            if (_state.value != VoiceEngineState.SPEAKING) {
                startListeningInternal(forWakeWord = true)
            }
        } else {
            stopListeningInternal()
            _state.value = VoiceEngineState.IDLE
        }
    }

    fun startDirectCommandCapture() {
        awaitingCommandAfterWake = true
        stopSpeaking()
        startListeningInternal(forWakeWord = false)
    }

    fun stopCapture() {
        awaitingCommandAfterWake = false
        stopListeningInternal()
        _state.value = if (continuousWakeEnabled) VoiceEngineState.WAKE_ARMED else VoiceEngineState.IDLE
    }

    private fun startListeningInternal(forWakeWord: Boolean) {
        mainHandler.post {
            if (!isRecognitionAvailable) {
                onErrorMessage?.invoke("Speech recognition service unavailable on this device.")
                _state.value = VoiceEngineState.IDLE
                return@post
            }
            try {
                speechRecognizer?.destroy()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(buildListener(forWakeWord))
                }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
                }
                _partialTranscript.value = ""
                _state.value = if (forWakeWord) VoiceEngineState.WAKE_ARMED else VoiceEngineState.LISTENING
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                Log.e("VoiceEngine", "Failed to start SpeechRecognizer", e)
                onErrorMessage?.invoke(e.localizedMessage ?: "Voice listener error")
                _state.value = VoiceEngineState.IDLE
            }
        }
    }

    private fun stopListeningInternal() {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            try {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            } catch (_: Exception) {
            } finally {
                speechRecognizer = null
                _amplitude.value = 0f
            }
        }
    }

    private fun scheduleWakeRestart(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (continuousWakeEnabled && _state.value != VoiceEngineState.SPEAKING) {
                startListeningInternal(forWakeWord = true)
            }
        }, delayMs)
    }

    private fun buildListener(forWakeWord: Boolean): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _amplitude.value = normalized
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                _amplitude.value = 0f
            }

            override fun onError(error: Int) {
                _amplitude.value = 0f
                if (forWakeWord && continuousWakeEnabled) {
                    scheduleWakeRestart(900L)
                } else {
                    _state.value = if (continuousWakeEnabled) VoiceEngineState.WAKE_ARMED else VoiceEngineState.IDLE
                    val readable = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Tap the core to try again."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network recognition error. Enable Offline Mode for local speech."
                        else -> "Voice input paused (code $error)."
                    }
                    if (error != SpeechRecognizer.ERROR_NO_MATCH) {
                        onErrorMessage?.invoke(readable)
                    }
                    if (continuousWakeEnabled) scheduleWakeRestart(1000L)
                }
            }

            override fun onResults(results: Bundle?) {
                _amplitude.value = 0f
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                    .trim()
                _partialTranscript.value = ""

                if (spoken.isBlank()) {
                    if (continuousWakeEnabled) scheduleWakeRestart(700L)
                    else _state.value = VoiceEngineState.IDLE
                    return
                }

                if (forWakeWord && !awaitingCommandAfterWake) {
                    val lower = spoken.lowercase(Locale.ROOT)
                    if (lower.contains(wakePhraseNormalized)) {
                        val afterWake = lower.substringAfter(wakePhraseNormalized).trim()
                        onWakeDetected?.invoke()
                        if (afterWake.isNotBlank()) {
                            onCommandCaptured?.invoke(afterWake)
                        } else {
                            awaitingCommandAfterWake = true
                            startListeningInternal(forWakeWord = false)
                        }
                    } else if (continuousWakeEnabled) {
                        scheduleWakeRestart(500L)
                    }
                } else {
                    awaitingCommandAfterWake = false
                    _state.value = if (continuousWakeEnabled) VoiceEngineState.WAKE_ARMED else VoiceEngineState.IDLE
                    onCommandCaptured?.invoke(spoken)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (!forWakeWord) {
                    _partialTranscript.value = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    fun release() {
        continuousWakeEnabled = false
        stopListeningInternal()
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
