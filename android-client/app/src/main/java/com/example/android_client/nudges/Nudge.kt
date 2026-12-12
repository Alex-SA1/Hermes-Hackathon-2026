package com.example.android_client.nudges

import android.content.Intent
import com.example.android_client.patterns.PatternCodes
import com.example.android_client.patterns.PatternEvent

/** What one nudge is about. It travels in intent extras, so a tap still knows it after the app was closed. */
data class Nudge(val userId: String, val eventId: String, val appId: String, val appName: String, val title: String) {
    fun writeTo(intent: Intent): Intent = intent
        .putExtra(USER_ID, userId).putExtra(EVENT_ID, eventId).putExtra(APP_ID, appId)
        .putExtra(APP_NAME, appName).putExtra(TITLE, title)

    companion object {
        private const val USER_ID = "nudge_user"
        private const val EVENT_ID = "nudge_event"
        private const val APP_ID = "nudge_app"
        private const val APP_NAME = "nudge_app_name"
        private const val TITLE = "nudge_title"

        fun from(intent: Intent): Nudge? {
            fun read(key: String) = intent.getStringExtra(key)
            return Nudge(
                read(USER_ID) ?: return null, read(EVENT_ID) ?: return null, read(APP_ID) ?: return null,
                read(APP_NAME) ?: return null, read(TITLE) ?: return null,
            )
        }
    }
}

/** Says what was noticed, using only the counts the rule stored. No score, no blame. */
internal fun nudgeTitle(event: PatternEvent, appName: String): String {
    fun count(name: String) = Regex("\"$name\":(\\d+)").find(event.evidence)?.groupValues?.get(1)?.toInt()
    fun minutes(value: Int) = if (value == 1) "1 minute" else "$value minutes"
    val window = count("windowMinutes")
    return when (event.patternCode) {
        PatternCodes.CHECK_AND_CLOSE -> count("opens")?.let { opens ->
            window?.let { "$opens $appName checks in ${minutes(it)}" }
        } ?: "Another $appName loop"
        PatternCodes.LONG_SCROLL -> count("minutes")?.let { "${minutes(it)} on $appName" } ?: "A long scroll on $appName"
        PatternCodes.WAKE_UP_CHECK -> count("minutesAfterWaking")?.let { "$appName, ${minutes(it)} after waking" }
            ?: "$appName right after waking"
        PatternCodes.LATE_NIGHT -> "$appName, late at night"
        PatternCodes.APP_SWITCHING -> count("switches")?.let { switches ->
            window?.let { "$switches app switches in ${minutes(it)}" }
        } ?: "Lots of jumping between apps"
        PatternCodes.WORK_AFTER_HOURS -> "Back in $appName after hours"
        PatternCodes.MONEY_APP -> "Another look at $appName"
        else -> "A pattern in $appName"
    }
}
