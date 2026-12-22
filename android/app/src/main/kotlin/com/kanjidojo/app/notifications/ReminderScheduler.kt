package com.kanjidojo.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.kanjidojo.app.MainActivity
import com.kanjidojo.app.R
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val TAG = "ReminderScheduler"
    const val CHANNEL_ID = "study_reminders"
    private const val UNIQUE_WORK_NAME = "kanji_dojo_daily_reminder"
    private const val NOTIFICATION_ID = 1001

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Daily Study Reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Gentle daily reminders for due kanji cards"
        }
        manager.createNotificationChannel(channel)
    }

    fun computeInitialDelayMillis(
        targetHour: Int,
        targetMinute: Int,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val safeHour = targetHour.coerceIn(0, 23)
        val safeMinute = targetMinute.coerceIn(0, 59)
        val nowZoned = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val candidateToday = nowZoned
            .toLocalDate()
            .atTime(safeHour, safeMinute)
            .atZone(zoneId)
        val nextTrigger = if (candidateToday.isAfter(nowZoned)) {
            candidateToday
        } else {
            candidateToday.plusDays(1)
        }
        return Duration.between(nowZoned, nextTrigger).toMillis().coerceAtLeast(0L)
    }

    fun scheduleDaily(context: Context, hour: Int, minute: Int) {
        ensureChannel(context)
        val delayMillis = computeInitialDelayMillis(hour, minute)
        val request = PeriodicWorkRequestBuilder<StudyReminderWorker>(1L, TimeUnit.DAYS)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
    }

    fun sendTestNotification(context: Context, dueCount: Int, streak: Int): Boolean {
        return postReminderNotification(
            context = context,
            dueCount = dueCount,
            streak = streak,
            isTest = true,
        )
    }

    internal fun postReminderNotification(
        context: Context,
        dueCount: Int,
        streak: Int,
        isTest: Boolean,
    ): Boolean {
        ensureChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                Log.w(TAG, "POST_NOTIFICATIONS permission not granted; skipping reminder")
                return false
            }
        }

        val notificationManager = NotificationManagerCompat.from(context)
        if (!notificationManager.areNotificationsEnabled()) {
            Log.w(TAG, "System notifications disabled for Kanji Dojo")
            return false
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.kanjidojo.app.OPEN_MODE"
            data = Uri.parse("kanjidojo://mode/FLASHCARDS")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (isTest) {
            "Kanji Dojo · Test Reminder"
        } else {
            "Kanji Dojo · Daily Study"
        }
        val body = when {
            dueCount > 0 && streak > 0 ->
                "$dueCount card(s) due for review. Keep your ${streak}-day streak alive."
            dueCount > 0 ->
                "$dueCount card(s) ready in your queue. Tap to start a quick session."
            streak > 0 ->
                "All caught up! Practice Sentence Forge or Kanji Rush to extend your ${streak}-day streak."
            else ->
                "Time for a quick kanji session. Tap to jump back in."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_kanji)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .build()

        return try {
            notificationManager.notify(NOTIFICATION_ID, notification)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException posting reminder notification", e)
            false
        }
    }
}
