package com.example.android_client.nudges

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import com.example.android_client.MainActivity
import com.example.android_client.R
import com.example.android_client.core.AccountData
import com.example.android_client.ui.theme.Clementine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import java.time.Instant

internal class PatternNudges(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val preferences = context.getSharedPreferences("pattern_nudges", Context.MODE_PRIVATE)

    suspend fun observe(userId: String, sources: Flow<AccountData>, onNudge: (Nudge) -> Unit) {
        sources.collectLatest { source ->
            // Each account or demo database starts with its own live observation window.
            val from = Instant.ofEpochMilli(System.currentTimeMillis() + 1)
            val seen = mutableSetOf<String>()
            source.patternEvents.observeBetween(from, Instant.ofEpochMilli(Long.MAX_VALUE)).collect { events ->
                // Several rules can fire together: one nudge, about the latest.
                // Chrome activity is reflected in Android history but must not trigger a phone notification.
                val latest = events.filter { seen.add(it.id) && it.appId.startsWith("ANDROID:") }
                    .maxByOrNull { it.occurredAt } ?: return@collect
                val appName = source.apps.observeAll().first()
                    .find { it.app.id == latest.appId }?.app?.displayName ?: "this app"
                onNudge(Nudge(userId, latest.id, latest.appId, appName, nudgeTitle(latest, appName)))
            }
        }
    }

    fun needsPermission() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    fun markPermissionRequested(): Boolean {
        if (preferences.getBoolean("permission_requested", false)) return false
        preferences.edit().putBoolean("permission_requested", true).apply()
        return true
    }

    fun post(nudge: Nudge) {
        if (needsPermission() || !manager.areNotificationsEnabled()) return
        // A channel's importance can't be raised later, so the quieter first channel is replaced.
        manager.deleteNotificationChannel(OLD_CHANNEL_ID)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.nudge_channel), NotificationManager.IMPORTANCE_HIGH),
        )
        val message = context.getString(R.string.nudge_message)
        val openCheckIn = PendingIntent.getActivity(
            context, 0,
            nudge.writeTo(Intent(context, MainActivity::class.java))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            FLAGS,
        )
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_clementime)
            .setColor(Clementine.toArgb())
            .setContentTitle(nudge.title)
            .setContentText(message)
            .setStyle(Notification.BigTextStyle().bigText(message))
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(openCheckIn)
            .setAutoCancel(true)
        NudgeAnswer.entries.forEach { notification.addAction(action(nudge, it)) }
        manager.notify(NOTIFICATION_ID, notification.build())
    }

    private fun action(nudge: Nudge, answer: NudgeAnswer): Notification.Action {
        val target = if (answer == NudgeAnswer.WILL_STOP) NudgeStopActivity::class.java else NudgeAnswerReceiver::class.java
        val intent = nudge.writeTo(Intent(context, target)).putExtra(EXTRA_ANSWER, answer.name)
        // A distinct request code per answer, or Android would reuse one intent's extras for all three.
        val code = answer.ordinal + 1
        val pending = if (answer == NudgeAnswer.WILL_STOP) {
            PendingIntent.getActivity(context, code, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS)
        } else {
            PendingIntent.getBroadcast(context, code, intent, FLAGS)
        }
        val icon = Icon.createWithResource(context, R.drawable.ic_nudge)
        return Notification.Action.Builder(icon, answer.label, pending).build()
    }

    companion object {
        internal const val NOTIFICATION_ID = 1
        private const val OLD_CHANNEL_ID = "pattern_nudges"
        private const val CHANNEL_ID = "pattern_nudges_heads_up"
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    }
}
