package com.example.android_client.nudges

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.android_client.MainActivity
import com.example.android_client.R
import com.example.android_client.core.AccountData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import java.time.Instant

internal class PatternNudges(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val preferences = context.getSharedPreferences("pattern_nudges", Context.MODE_PRIVATE)

    suspend fun observe(sources: Flow<AccountData>, onNewPattern: () -> Unit) {
        sources.collectLatest { source ->
            // Each account or demo database starts with its own live observation window.
            val from = Instant.ofEpochMilli(System.currentTimeMillis() + 1)
            val seen = mutableSetOf<String>()
            source.patternEvents.observeBetween(from, Instant.ofEpochMilli(Long.MAX_VALUE)).collect { events ->
                val newCount = events.count { seen.add(it.id) && it.appId.startsWith("ANDROID:") }
                if (newCount > 0) onNewPattern()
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

    fun post() {
        if (needsPermission() || !manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.nudge_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_today_filled)
            .setContentTitle(context.getString(R.string.nudge_title))
            .setContentText(context.getString(R.string.nudge_message))
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        manager.notify(1, notification)
    }

    private companion object {
        const val CHANNEL_ID = "pattern_nudges"
    }
}
