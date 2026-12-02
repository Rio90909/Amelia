package com.amelia.ai.voice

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
import android.speech.tts.Voice
import com.amelia.ai.data.ai.AmeliaAiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.sin

data class DeviceVoiceOption(
    val name: String,
    val label: String,
    val localeTag: String
)

class AmeliaVoiceEngine(
    private val context: Context,
    private val scope: CoroutineScope
) : TextToSpeech.OnInitListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var lipSyncJob: Job? = null

    private var continuousMode = false
    private var wakeWordOnly = false
    private var isMuted = false
    private var preferredVoiceName: String = ""
    private var onFinalSpeechResult: ((String, Boolean) -> Unit)? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _voiceAmplitude = MutableStateFlow(0f)
    val voiceAmplitude: StateFlow<Float> = _voiceAmplitude.asStateFlow()

    private val _mouthOpenness = MutableStateFlow(0f)
    val mouthOpenness: StateFlow<Float> = _mouthOpenness.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<DeviceVoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<DeviceVoiceOption>> = _availableVoices.asStateFlow()

    private val _voiceStatusNote = MutableStateFlow("")
    val voiceStatusNote: StateFlow<String> = _voiceStatusNote.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts?.setSpeechRate(1.02f)
            tts?.setPitch(1.06f)
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                    startLipSyncLoop()
                }

                override fun onDone(utteranceId: String?) {
                    stopLipSyncLoop()
                    _isSpeaking.value = false
                    if (continuousMode && !isMuted) {
                        scheduleContinuousRestart(500L)
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    stopLipSyncLoop()
                    _isSpeaking.value = false
                }
            })
            refreshInstalledVoices()
        }
    }

    fun refreshInstalledVoices() {
        val engine = tts ?: return
        if (!ttsReady) return
        val voices: Set<Voice> = try {
            engine.voices.orEmpty()
        } catch (_: Exception) {
            emptySet()
        }

        val options = voices
            .filter { v ->
                val lang = v.locale?.language.orEmpty()
                (lang == "en" || lang == "hi") && !v.isNetworkConnectionRequired
            }
            .sortedWith(compareBy<Voice> { it.locale.language }.thenBy { it.name })
            .take(18)
            .mapIndexed { idx, v ->
                val langLabel = if (v.locale.language == "hi") "Hindi" else "English (${v.locale.country.ifBlank { "Global" }})"
                DeviceVoiceOption(
                    name = v.name,
                    label = "Voice ${idx + 1} · $langLabel",
                    localeTag = v.locale.toLanguageTag()
                )
            }
        _availableVoices.value = options
    }

    fun setPreferredVoice(voiceName: String) {
        preferredVoiceName = voiceName
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        if (muted) {
            stopListening()
        }
    }

    fun setSpeakerphone(enabled: Boolean) {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            audioManager?.mode = if (enabled) AudioManager.MODE_IN_COMMUNICATION else AudioManager.MODE_NORMAL
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = enabled
        } catch (_: Exception) {
        }
    }

    fun speak(rawText: String, forceHindi: Boolean = false) {
        if (!ttsReady) return
        val speakable = sanitizeForSpeech(rawText)
        if (speakable.isBlank()) return

        val engine = tts ?: return
        val useHindi = forceHindi || AmeliaAiClient.looksLikeHindi(speakable)

        try {
            val installed = engine.voices.orEmpty()
            val selected = if (preferredVoiceName.isNotBlank() && !useHindi) {
                installed.firstOrNull { it.name == preferredVoiceName }
            } else {
                null
            }

            if (selected != null) {
                engine.voice = selected
            } else {
                val locale = if (useHindi) Locale("hi", "IN") else Locale("en", "IN")
                val res = engine.setLanguage(locale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                }
            }
            engine.speak(speakable, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        } catch (_: Exception) {
            _isSpeaking.value = false
        }
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        stopLipSyncLoop()
        _isSpeaking.value = false
    }

    fun startListening(
        continuous: Boolean = false,
        wakeWordOnlyMode: Boolean = false,
        preferHindi: Boolean = false,
        onResult: (transcript: String, triggeredByWakeWord: Boolean) -> Unit
    ) {
        if (isMuted) return
        continuousMode = continuous
        wakeWordOnly = wakeWordOnlyMode
        onFinalSpeechResult = onResult

        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _voiceStatusNote.value = "Speech recognition isn't available on this device."
                _isListening.value = false
                return@post
            }

            stopSpeaking()
            destroyRecognizerOnMain()

            val recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _voiceStatusNote.value = if (wakeWordOnly) "Say \"Hey Amelia\"…" else "Listening…"
                }

                override fun onBeginningOfSpeech() {
                    _isListening.value = true
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _voiceAmplitude.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _voiceAmplitude.value = 0f
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _voiceAmplitude.value = 0f
                    if (continuousMode && !isMuted && !_isSpeaking.value) {
                        scheduleContinuousRestart(900L)
                    } else if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        _voiceStatusNote.value = "Tap mic to speak again"
                    }
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _voiceAmplitude.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    val best = matches.firstOrNull()?.trim().orEmpty()
                    _partialTranscript.value = ""

                    if (best.isNotBlank()) {
                        val lower = best.lowercase()
                        val hasWakeWord = lower.contains("hey amelia") ||
                            lower.contains("hi amelia") ||
                            lower.contains("amelia") ||
                            best.contains("अमेलिया")

                        if (wakeWordOnly) {
                            if (hasWakeWord) {
                                val stripped = best
                                    .replace(Regex("(?i)(hey|hi|ok|hello)?\\s*amelia[,\\s]*"), "")
                                    .replace("हे अमेलिया", "")
                                    .replace("अमेलिया", "")
                                    .trim()
                                onFinalSpeechResult?.invoke(stripped.ifBlank { "Hey Amelia" }, true)
                            } else if (continuousMode && !isMuted) {
                                scheduleContinuousRestart(650L)
                            }
                        } else {
                            onFinalSpeechResult?.invoke(best, hasWakeWord)
                        }
                    } else if (continuousMode && !isMuted && !_isSpeaking.value) {
                        scheduleContinuousRestart(700L)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _partialTranscript.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (preferHindi) "hi-IN" else "en-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            try {
                recognizer.startListening(intent)
            } catch (_: Exception) {
                _isListening.value = false
            }
        }
    }

    fun stopListening() {
        continuousMode = false
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            destroyRecognizerOnMain()
            _isListening.value = false
            _voiceAmplitude.value = 0f
            _partialTranscript.value = ""
        }
    }

    private fun scheduleContinuousRestart(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (continuousMode && !isMuted && !_isSpeaking.value) {
                val cb = onFinalSpeechResult ?: return@postDelayed
                startListening(
                    continuous = true,
                    wakeWordOnlyMode = wakeWordOnly,
                    preferHindi = false,
                    onResult = cb
                )
            }
        }, delayMs)
    }

    private fun destroyRecognizerOnMain() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
        }
    }

    private fun startLipSyncLoop() {
        lipSyncJob?.cancel()
        lipSyncJob = scope.launch(Dispatchers.Default) {
            var phase = 0.0
            while (isActive && _isSpeaking.value) {
                val wave = 0.48 + 0.32 * sin(phase) + 0.20 * sin(phase * 2.37 + 0.9)
                _mouthOpenness.value = wave.toFloat().coerceIn(0.08f, 1f)
                phase += 0.42
                delay(48L)
            }
            _mouthOpenness.value = 0f
        }
    }

    private fun stopLipSyncLoop() {
        lipSyncJob?.cancel()
        lipSyncJob = null
        _mouthOpenness.value = 0f
    }

    private fun sanitizeForSpeech(text: String): String {
        val withoutCode = text.replace(Regex("```[\\s\\S]*?```"), " I've written the code for you — tap View code to check it out. ")
        return withoutCode
            .replace(Regex("[*_#`~]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun release() {
        stopListening()
        stopSpeaking()
        tts?.shutdown()
        tts = null
    }
}
