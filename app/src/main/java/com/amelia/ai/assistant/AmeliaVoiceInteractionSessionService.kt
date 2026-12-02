package com.amelia.ai.assistant

import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import com.amelia.ai.MainActivity

/**
 * Session service invoked when Rio triggers Android's default assistant gesture (e.g. hold power / corner swipe).
 */
class AmeliaVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return AmeliaVoiceInteractionSession(this)
    }
}

class AmeliaVoiceInteractionSession(
    private val serviceContext: VoiceInteractionSessionService
) : VoiceInteractionSession(serviceContext) {

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val launchIntent = Intent(serviceContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_START_LIVE_SESSION, true)
        }
        try {
            serviceContext.startActivity(launchIntent)
        } catch (_: Exception) {
            // Ignored if system blocks launch
        }
        finish()
    }
}
