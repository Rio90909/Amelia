package com.amelia.ai.assistant

import android.service.voice.VoiceInteractionService

/**
 * Registers Amelia as an eligible Android Default Digital Assistant.
 */
class AmeliaVoiceInteractionService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
    }
}
