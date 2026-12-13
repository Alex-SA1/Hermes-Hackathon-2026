package com.example.android_client.reflection

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.android_client.MainActivity
import com.example.android_client.R
import com.example.android_client.auth.SecureSessionStore
import com.example.android_client.ui.theme.Clementine
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

internal enum class DailyCheckInSlot(
    val scheduledTime: LocalTime,
    val title: String,
    val message: String,
) {
    MIDDAY(
        scheduledTime = LocalTime.of(13, 0),
        title = "Midday check-in",
        message = "How are you feeling right now? Tap for a quick mood check-in.",
    ),
    EVENING(
        scheduledTime = LocalTime.of(20, 30),
        title = "Evening check-in",
        message = "Winding down? Take a second to check in with yourself.",
    ),
}

/** Computes the delay until the next scheduled daily check-in (13:00 or 20:30 local time). */
internal fun nextCheckInDelay(now: ZonedDateTime): Duration {
    val todaySlots = DailyCheckInSlot.entries.map { slot ->
        now.toLocalDate().atTime(slot.scheduledTime).atZone(now.zone)
    }
    val next = todaySlots.firstOrNull { it.isAfter(now) }
        ?: now.toLocalDate().plusDays(1).atTime(DailyCheckInSlot.MIDDAY.scheduledTime).atZone(now.zone)
    return Duration.between(now, next)
}

/** Chooses the copy matching the current time of day when the worker wakes up. */
internal fun currentCheckInSlot(time: LocalTime): DailyCheckInSlot =
    if (time.isBefore(LocalTime.of(17, 0))) DailyCheckInSlot.MIDDAY else DailyCheckInSlot.EVENING

/** Posts a gentle twice-daily check-in notification (13:00 and 20:30) and schedules the next one. */
class DailyCheckInWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (SecureSessionStore(applicationContext).readUser() == null) return Result.success()
        postNotification()
        DailyCheckInScheduler.scheduleNext(applicationContext)
        return Result.success()
    }

    private fun postNotification() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        val hasPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            applicationContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission || !manager.areNotificationsEnabled()) return

        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Daily check-ins", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val slot = currentCheckInSlot(LocalTime.now())
        val openCheckIn = PendingIntent.getActivity(
            applicationContext,
            NOTIFICATION_ID,
            Intent(applicationContext, MainActivity::class.java)
                .putExtra(DailyCheckInScheduler.EXTRA_DAILY_CHECK_IN, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_clementime)
            .setColor(Clementine.toArgb())
            .setContentTitle(slot.title)
            .setContentText(slot.message)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(openCheckIn)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private companion object {
        const val CHANNEL_ID = "daily_check_ins"
        const val NOTIFICATION_ID = 52
    }
}

object DailyCheckInScheduler {
    const val EXTRA_DAILY_CHECK_IN = "daily_check_in"
    private const val WORK_NAME = "daily-check-in"

    fun scheduleNext(context: Context, now: ZonedDateTime = ZonedDateTime.now()) {
        val delayMillis = nextCheckInDelay(now).toMillis().coerceAtLeast(1_000L)
        val request = OneTimeWorkRequestBuilder<DailyCheckInWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    fun isFromNotification(intent: Intent?): Boolean =
        intent?.getBooleanExtra(EXTRA_DAILY_CHECK_IN, false) == true
}
