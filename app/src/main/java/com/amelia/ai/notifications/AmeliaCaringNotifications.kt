package com.amelia.ai.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.amelia.ai.MainActivity
import com.amelia.ai.R
import com.amelia.ai.data.prefs.AmeliaPreferences
import kotlinx.coroutines.flow.first
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Gentle, non-spammy proactive caring check-ins from Amelia.
 * - Respects Settings toggle & user-chosen gentle frequency (6h / 12h / 24h).
 * - Respects quiet hours (10 PM - 8 AM) so Amelia never wakes Rio at night.
 * - Only sends a check-in if Rio has not interacted recently.
 */
class AmeliaCaringNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = AmeliaPreferences(applicationContext)
        val settings = prefs.settingsFlow.first()

        if (!settings.caringNotificationsEnabled) {
            return Result.success()
        }

        // Quiet hours guard (22:00 - 08:00)
        val hour = LocalTime.now().hour
        if (hour >= 22 || hour < 8) {
            return Result.success()
        }

        // Avoid spamming if user chatted recently
        val now = System.currentTimeMillis()
        val minIdleMillis = TimeUnit.HOURS.toMillis(
            (settings.caringIntervalHours / 2L).coerceAtLeast(3L)
        )
        if (settings.lastInteractionAtMillis > 0L && (now - settings.lastInteractionAtMillis) < minIdleMillis) {
            return Result.success()
        }

        val name = settings.userName.ifBlank { "Rio" }
        val message = AmeliaCaringScheduler.pickWarmMessage(name, now)
        AmeliaCaringScheduler.postCaringNotification(applicationContext, message)
        return Result.success()
    }
}

object AmeliaCaringScheduler {
    private const val WORK_NAME = "amelia_caring_checkins"
    private const val CHANNEL_ID = "amelia_caring_channel"
    private const val NOTIFICATION_ID = 5052

    const val EXTRA_OPEN_CHAT_FROM_CARING = "com.amelia.ai.EXTRA_OPEN_CHAT_FROM_CARING"
    const val EXTRA_CARING_MESSAGE = "com.amelia.ai.EXTRA_CARING_MESSAGE"

    fun syncSchedule(context: Context, enabled: Boolean, intervalHours: Int) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val safeHours = intervalHours.coerceIn(6, 24).toLong()
        val request = PeriodicWorkRequestBuilder<AmeliaCaringNotificationWorker>(
            safeHours,
            TimeUnit.HOURS
        )
            .setInitialDelay(safeHours, TimeUnit.HOURS)
            .build()

        wm.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun pickWarmMessage(userName: String, seed: Long = System.currentTimeMillis()): String {
        val messages = listOf(
            "I was missing talking to you, $userName. How is your day going?",
            "How are you doing, $userName? Come say hi whenever you have a minute.",
            "Hey $userName, just checking in on you — hope you're taking care of yourself today.",
            "Missed our chats, $userName! Want to talk, brainstorm, or relax for a bit?",
            "Thinking of you, $userName — tell me something good that happened today."
        )
        val idx = ((seed / 1000L) % messages.size).toInt().coerceIn(0, messages.lastIndex)
        return messages[idx]
    }

    fun postCaringNotification(context: Context, body: String): Boolean {
        if (!hasNotificationPermission(context)) return false
        createChannelIfNeeded(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHAT_FROM_CARING, true)
            putExtra(EXTRA_CARING_MESSAGE, body)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            5053,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Amelia")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun createChannelIfNeeded(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.caring_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.caring_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }
    }
}
