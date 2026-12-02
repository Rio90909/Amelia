package com.amelia.ai.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.amelia.ai.MainActivity
import com.amelia.ai.R
import com.amelia.ai.accessibility.AmeliaAccessibilityService
import com.amelia.ai.accessibility.EdgeLightState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Foreground service active ONLY while Rio explicitly starts a Live Session / Call.
 * Keeps Amelia's live session & pink glowing edge light alive across apps until Rio ends it,
 * then stops completely with zero background residue.
 */
class AmeliaLiveSessionService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_END_SESSION -> {
                _isRunning.value = false
                AmeliaAccessibilityService.setEdgeLightState(EdgeLightState.OFF)
                onSessionEndedExternally?.invoke()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                createChannelIfNeeded()
                val notification = buildNotification()
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        startForeground(
                            NOTIFICATION_ID,
                            notification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                        )
                    } else {
                        startForeground(NOTIFICATION_ID, notification)
                    }
                    _isRunning.value = true
                    AmeliaAccessibilityService.setEdgeLightState(EdgeLightState.LISTENING)
                } catch (_: Exception) {
                    _isRunning.value = false
                    stopSelf()
                }
                return START_NOT_STICKY
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // CRITICAL v5: Removing Amelia from background/recents MUST stop live session completely,
        // release the microphone, and turn off the pink edge light with zero background residue.
        _isRunning.value = false
        AmeliaAccessibilityService.setEdgeLightState(EdgeLightState.OFF)
        onSessionEndedExternally?.invoke()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        _isRunning.value = false
        AmeliaAccessibilityService.setEdgeLightState(EdgeLightState.OFF)
        super.onDestroy()
    }

    private fun createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.live_session_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.live_session_channel_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            1001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val endIntent = Intent(this, AmeliaLiveSessionService::class.java).apply {
            action = ACTION_END_SESSION
        }
        val endPending = PendingIntent.getService(
            this,
            1002,
            endIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.live_session_notification_title))
            .setContentText(getString(R.string.live_session_notification_text))
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.live_session_end_action), endPending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "amelia_live_session_channel"
        private const val NOTIFICATION_ID = 4041
        const val ACTION_START_SESSION = "com.amelia.ai.action.START_LIVE_SESSION"
        const val ACTION_END_SESSION = "com.amelia.ai.action.END_LIVE_SESSION"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        @Volatile
        var onSessionEndedExternally: (() -> Unit)? = null

        fun start(context: Context) {
            val intent = Intent(context, AmeliaLiveSessionService::class.java).apply {
                action = ACTION_START_SESSION
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                // Gracefully degrade if OS restricts background FGS launch
            }
        }

        fun stop(context: Context) {
            _isRunning.value = false
            AmeliaAccessibilityService.setEdgeLightState(EdgeLightState.OFF)
            val intent = Intent(context, AmeliaLiveSessionService::class.java).apply {
                action = ACTION_END_SESSION
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
                // Service already stopped
            }
        }
    }
}
