package com.amelia.ai.assistant

import android.content.Intent
import android.speech.RecognitionService

/**
 * Lightweight RecognitionService declaration required alongside VoiceInteractionService
 * so Android lists Amelia in Settings -> Default digital assistant app.
 */
class AmeliaRecognitionService : RecognitionService() {
    override fun onStartListening(recognizerIntent: Intent?, listener: Callback?) {
        listener?.readyForSpeech(android.os.Bundle())
    }

    override fun onCancel(listener: Callback?) = Unit

    override fun onStopListening(listener: Callback?) = Unit
}
