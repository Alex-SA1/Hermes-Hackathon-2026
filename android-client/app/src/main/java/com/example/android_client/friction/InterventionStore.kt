package com.example.android_client.friction

import android.content.Context
import com.example.android_client.apps.AppCategories
import java.time.Instant

/** Keeps a warning or pause deadline across process restarts without storing reflection answers. */
class InterventionStore(context: Context, userId: String) {
    private val preferences = context.getSharedPreferences("friction-$userId", Context.MODE_PRIVATE)

    fun load(): Intervention? {
        val appId = preferences.getString("appId", null) ?: return null
        val stage = runCatching {
            Intervention.Stage.valueOf(preferences.getString("stage", "")!!)
        }.getOrNull() ?: return null
        val deadline = preferences.getLong("deadline", -1L).takeIf { it >= 0 }?.let(Instant::ofEpochMilli)
        return Intervention(
            appId = appId,
            appName = preferences.getString("appName", "this app") ?: "this app",
            stage = stage,
            lastEventId = preferences.getString("lastEventId", "") ?: "",
            visible = preferences.getBoolean("visible", true),
            deadline = deadline,
            isReminder = preferences.getBoolean("isReminder", false),
            intendedMinutes = preferences.getInt("intendedMinutes", 5),
            challengeIndex = preferences.getInt("challengeIndex", 0),
            loopCount = preferences.getInt("loopCount", 1),
            maxLoops = preferences.getInt("maxLoops", Intervention.DEFAULT_MAX_LOOPS),
            waitingDurationSeconds = preferences.getInt("waitingDurationSeconds", 30),
            categoryCode = preferences.getString("categoryCode", null) ?: AppCategories.OTHER,
        )
    }

    fun save(value: Intervention?) {
        if (value == null) return preferences.edit().clear().apply()
        preferences.edit()
            .putString("appId", value.appId)
            .putString("appName", value.appName)
            .putString("stage", value.stage.name)
            .putString("lastEventId", value.lastEventId)
            .putBoolean("visible", value.visible)
            .putLong("deadline", value.deadline?.toEpochMilli() ?: -1L)
            .putBoolean("isReminder", value.isReminder)
            .putInt("intendedMinutes", value.intendedMinutes)
            .putInt("challengeIndex", value.challengeIndex)
            .putInt("loopCount", value.loopCount)
            .putInt("maxLoops", value.maxLoops)
            .putInt("waitingDurationSeconds", value.waitingDurationSeconds)
            .putString("categoryCode", value.categoryCode)
            .apply()
    }
}
