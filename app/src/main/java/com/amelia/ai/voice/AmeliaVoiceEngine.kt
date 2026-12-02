package com.amelia.ai.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Amelia v5 Voice Engine:
 * - Zero Android/Google local TTS fallback. Plays API-synthesized audio ONLY:
 *   1) Raw 24kHz PCM from Firebase Gemini / Gemini TTS via AudioTrack with real-time RMS lip-sync
 *   2) MP3/WAV from ElevenLabs, Cartesia Sonic, and Fish Audio via MediaPlayer
 * - Google Voice Access-style continuous listening ONLY while liveSessionActive == true.
 * - Immediately releases hardware mic & audio when live session stops, user says "okay bye bye",
 *   ends call, or swipes app from recents.
 */
class AmeliaVoiceEngine(
    private val context: Context,
    private val onRecognizedText: (String) -> Unit,
    private val onStatusUpdate: (String) -> Unit = {},
    private val onAmplitudeChanged: (Float) -> Unit = {},
    private val onPartialWordsChanged: (String) -> Unit = {}
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private var speechRecognizer: SpeechRecognizer? = null
    private var audioTrack: AudioTrack? = null
    private var mediaPlayer: MediaPlayer? = null
    private var playbackThread: Thread? = null
    private val stopPlaybackFlag = AtomicBoolean(false)

    @Volatile
    private var liveSessionActive: Boolean = false
    private var currentRecognitionLocale: String = "en-IN"

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _mouthOpenness = MutableStateFlow(0f)
    val mouthOpenness: StateFlow<Float> = _mouthOpenness.asStateFlow()

    fun setLiveSessionActive(active: Boolean) {
        liveSessionActive = active
        if (!active) {
            releaseMicrophoneImmediately()
            stopPlaybackInternal()
        }
    }

    fun startListening(preferHindi: Boolean = false) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onStatusUpdate("Speech recognition is not available on this device.")
                return@post
            }
            stopPlaybackInternal()
            currentRecognitionLocale = if (preferHindi) "hi-IN" else "en-IN"
            startRecognizerInternal()
        }
    }

    fun stopListening() {
        releaseMicrophoneImmediately()
    }

    fun releaseMicrophoneImmediately() {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            _isListening.value = false
            _partialTranscript.value = ""
            onPartialWordsChanged("")
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            } catch (_: Exception) {
                // Ignore recognizer release errors
            }
            speechRecognizer = null
        }
    }

    /**
     * Plays 16-bit signed mono PCM audio returned by Firebase Gemini or Gemini TTS API.
     */
    fun playPcmAudio(
        pcmBytes: ByteArray,
        sampleRateHz: Int = 24000,
        onComplete: () -> Unit = {}
    ) {
        releaseMicrophoneImmediately()
        stopPlaybackInternal()

        if (pcmBytes.isEmpty()) {
            mainHandler.post(onComplete)
            return
        }

        stopPlaybackFlag.set(false)
        _isSpeaking.value = true

        playbackThread = Thread {
            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRateHz,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()

                val format = AudioFormat.Builder()
                    .setSampleRate(sampleRateHz)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()

                track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                audioTrack = track
                track.play()

                val chunkSize = 2400
                var offset = 0
                while (offset < pcmBytes.size && !stopPlaybackFlag.get()) {
                    val toWrite = minOf(chunkSize, pcmBytes.size - offset)
                    val written = track.write(pcmBytes, offset, toWrite)
                    if (written <= 0) break

                    val rms = computePcm16Rms(pcmBytes, offset, written)
                    val normalized = (rms / 6500f).coerceIn(0.08f, 1f)
                    _mouthOpenness.value = normalized
                    onAmplitudeChanged(normalized)
                    offset += written
                }
            } catch (_: Exception) {
                // Handled gracefully
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) {
                    // Ignore release error
                }
                if (audioTrack === track) audioTrack = null
                finishPlaybackOnMain(onComplete)
            }
        }.apply {
            name = "AmeliaApiVoicePcmPlayer"
            start()
        }
    }

    /**
     * Plays MP3/WAV encoded audio returned by ElevenLabs, Cartesia Sonic, or Fish Audio TTS APIs.
     */
    fun playEncodedAudio(
        audioBytes: ByteArray,
        mimeType: String = "audio/mpeg",
        onComplete: () -> Unit = {}
    ) {
        releaseMicrophoneImmediately()
        stopPlaybackInternal()

        if (audioBytes.isEmpty()) {
            mainHandler.post(onComplete)
            return
        }

        stopPlaybackFlag.set(false)
        _isSpeaking.value = true

        playbackThread = Thread {
            val ext = if (mimeType.contains("wav")) "wav" else "mp3"
            val tempFile = File(context.cacheDir, "amelia_tts_${System.currentTimeMillis()}.$ext")
            try {
                tempFile.writeBytes(audioBytes)
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(tempFile.absolutePath)
                    prepare()
                    start()
                }
                mediaPlayer = player

                var phase = 0.0
                while (!stopPlaybackFlag.get() && runCatching { player.isPlaying }.getOrDefault(false)) {
                    phase += 0.45
                    val pulse = (0.28f + abs(sin(phase)).toFloat() * 0.55f).coerceIn(0.15f, 0.9f)
                    _mouthOpenness.value = pulse
                    onAmplitudeChanged(pulse)
                    Thread.sleep(60L)
                }
            } catch (_: Exception) {
                // Gracefully complete
            } finally {
                try {
                    mediaPlayer?.stop()
                    mediaPlayer?.release()
                } catch (_: Exception) {
                    // Ignore
                }
                mediaPlayer = null
                runCatching { tempFile.delete() }
                finishPlaybackOnMain(onComplete)
            }
        }.apply {
            name = "AmeliaApiVoiceEncodedPlayer"
            start()
        }
    }

    private fun finishPlaybackOnMain(onComplete: () -> Unit) {
        _mouthOpenness.value = 0f
        _isSpeaking.value = false
        onAmplitudeChanged(0f)

        mainHandler.post {
            onComplete()
            if (liveSessionActive && !stopPlaybackFlag.get()) {
                mainHandler.postDelayed({
                    if (liveSessionActive && !_isSpeaking.value) {
                        startRecognizerInternal()
                    }
                }, 350L)
            }
        }
    }

    fun stopPlayback() {
        stopPlaybackInternal()
    }

    private fun stopPlaybackInternal() {
        stopPlaybackFlag.set(true)
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.stop()
        } catch (_: Exception) {
            // Ignore
        }
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {
            // Ignore
        }
        mediaPlayer = null
        playbackThread = null
        _isSpeaking.value = false
        _mouthOpenness.value = 0f
        onAmplitudeChanged(0f)
    }

    private fun startRecognizerInternal() {
        if (_isSpeaking.value) return
        try {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _partialTranscript.value = ""
                }

                override fun onBeginningOfSpeech() {
                    _isListening.value = true
                }

                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _partialTranscript.value = ""
                    onPartialWordsChanged("")
                    // Re-arm ONLY while Rio explicitly keeps an active live session running
                    if (liveSessionActive && !_isSpeaking.value &&
                        (error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                            error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
                    ) {
                        mainHandler.postDelayed({
                            if (liveSessionActive && !_isSpeaking.value) {
                                startRecognizerInternal()
                            }
                        }, 550L)
                    } else if (!liveSessionActive) {
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Allow microphone permission to talk to Amelia."
                            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — tap the mic to try again."
                            else -> ""
                        }
                        if (msg.isNotBlank()) onStatusUpdate(msg)
                    }
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    _partialTranscript.value = ""
                    onPartialWordsChanged(spoken)
                    if (spoken.isNotBlank()) {
                        onRecognizedText(spoken)
                    } else if (liveSessionActive && !_isSpeaking.value) {
                        mainHandler.postDelayed({
                            if (liveSessionActive && !_isSpeaking.value) startRecognizerInternal()
                        }, 450L)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _partialTranscript.value = partial
                        onPartialWordsChanged(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentRecognitionLocale)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            }
            recognizer.startListening(intent)
        } catch (_: Exception) {
            _isListening.value = false
            onStatusUpdate("Could not start microphone listener.")
        }
    }

    private fun computePcm16Rms(bytes: ByteArray, offset: Int, length: Int): Float {
        if (length < 2) return 0f
        var sumSquares = 0.0
        var count = 0
        var i = offset
        val end = offset + length - 1
        while (i < end) {
            val lo = bytes[i].toInt() and 0xFF
            val hi = bytes[i + 1].toInt()
            val sample = (hi shl 8) or lo
            sumSquares += sample.toDouble() * sample.toDouble()
            count++
            i += 2
        }
        return if (count == 0) 0f else sqrt(sumSquares / count).toFloat()
    }

    fun destroy() {
        liveSessionActive = false
        stopPlaybackInternal()
        releaseMicrophoneImmediately()
    }
}
