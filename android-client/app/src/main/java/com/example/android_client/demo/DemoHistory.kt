package com.example.android_client.demo

import com.example.android_client.apps.AppPlatform
import com.example.android_client.apps.RiskLevel
import com.example.android_client.apps.TrackedApp
import com.example.android_client.dashboard.ProgressAction
import com.example.android_client.dashboard.ProgressActionType
import com.example.android_client.detection.AppSession
import com.example.android_client.patterns.PatternCodes
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.reflection.CheckIn
import com.example.android_client.reflection.JournalEntry
import com.example.android_client.settings.UserSettings
import com.example.android_client.settings.WorkSchedule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Marks invented events, so they can never be mistaken for something a real rule detected. */
const val DEMO_RULE_VERSION = "demo"

enum class DemoApp(packageName: String, displayName: String, val riskLevel: RiskLevel, val categoryCode: String) {
    INSTAGRAM("com.instagram.android", "Instagram", RiskLevel.HIGH, "SOCIAL"),
    TIKTOK("com.zhiliaoapp.musically", "TikTok", RiskLevel.HIGH, "SOCIAL"),
    YOUTUBE("com.google.android.youtube", "YouTube", RiskLevel.HIGH, "VIDEO"),
    GMAIL("com.google.android.gm", "Gmail", RiskLevel.MEDIUM, "WORK"),
    TRADING("com.example.demo.trading", "Trading app", RiskLevel.MEDIUM, "MONEY");

    val app = TrackedApp(AppPlatform.ANDROID, packageName, displayName)
}

data class DemoHistory(
    val events: List<PatternEvent>,
    val sessions: List<AppSession>,
    val actions: List<ProgressAction>,
    val checkIns: List<CheckIn>,
    val journal: List<JournalEntry>,
    val settings: UserSettings,
)

private class Moment(
    val daysAgo: Long, val time: String, val code: String, val app: DemoApp, val severity: Int,
    val evidence: String, val context: String? = null, val mood: String? = null, val answer: String? = null,
    val isPrivate: Boolean = false,
)

private class Note(val daysAgo: Long, val body: String, val isPrivate: Boolean = true)

/**
 * Two weeks that tell one story: a rough first week with evening loops and late nights, then a calmer
 * second one. Written by hand, so every demo shows the same thing. Nothing is added for today:
 * that is what the trigger button is for.
 */
private val moments = listOf(
    Moment(14, "08:02", PatternCodes.WAKE_UP_CHECK, DemoApp.INSTAGRAM, 1, """{"minutesAfterWaking":2}"""),
    Moment(14, "21:14", PatternCodes.CHECK_AND_CLOSE, DemoApp.INSTAGRAM, 2, """{"opens":8,"windowMinutes":27}""", "ALONE", "MEH", "Just bored"),
    Moment(14, "23:58", PatternCodes.LATE_NIGHT, DemoApp.TIKTOK, 2, """{"minutes":41}"""),
    Moment(13, "13:20", PatternCodes.LONG_SCROLL, DemoApp.TIKTOK, 1, """{"minutes":22}"""),
    Moment(13, "21:40", PatternCodes.CHECK_AND_CLOSE, DemoApp.INSTAGRAM, 2, """{"opens":7,"windowMinutes":25}""", "ALONE", "AWFUL", "Avoiding an assignment", isPrivate = true),
    Moment(13, "23:47", PatternCodes.LATE_NIGHT, DemoApp.INSTAGRAM, 2, """{"minutes":36}"""),
    Moment(12, "20:05", PatternCodes.LONG_SCROLL, DemoApp.YOUTUBE, 2, """{"minutes":34}""", "ALONE", "MEH"),
    Moment(12, "21:30", PatternCodes.APP_SWITCHING, DemoApp.INSTAGRAM, 1, """{"switches":11,"windowMinutes":5}"""),
    Moment(11, "02:10", PatternCodes.MONEY_APP, DemoApp.TRADING, 3, """{"opens":4}""", "ALONE", "AWFUL", "Could not stop checking the price", isPrivate = true),
    Moment(11, "08:01", PatternCodes.WAKE_UP_CHECK, DemoApp.INSTAGRAM, 1, """{"minutesAfterWaking":1}"""),
    Moment(11, "21:22", PatternCodes.CHECK_AND_CLOSE, DemoApp.INSTAGRAM, 2, """{"opens":9,"windowMinutes":29}"""),
    Moment(10, "20:15", PatternCodes.WORK_AFTER_HOURS, DemoApp.GMAIL, 1, """{"sessions":4,"spreadMinutes":80}""", "WORK", "MEH"),
    Moment(10, "23:52", PatternCodes.LATE_NIGHT, DemoApp.TIKTOK, 2, """{"minutes":29}"""),
    Moment(9, "21:10", PatternCodes.CHECK_AND_CLOSE, DemoApp.INSTAGRAM, 2, """{"opens":6,"windowMinutes":28}""", "ALONE", "MEH", "Habit"),
    Moment(9, "22:05", PatternCodes.LONG_SCROLL, DemoApp.TIKTOK, 1, """{"minutes":19}"""),
    Moment(8, "19:45", PatternCodes.LONG_SCROLL, DemoApp.YOUTUBE, 1, """{"minutes":24}""", "FRIENDS", "GOOD", "We were watching together"),
    Moment(8, "23:49", PatternCodes.LATE_NIGHT, DemoApp.INSTAGRAM, 1, """{"minutes":16}"""),
    Moment(7, "21:18", PatternCodes.CHECK_AND_CLOSE, DemoApp.INSTAGRAM, 1, """{"opens":6,"windowMinutes":30}""", "ALONE", "OKAY"),
    Moment(6, "08:04", PatternCodes.WAKE_UP_CHECK, DemoApp.INSTAGRAM, 1, """{"minutesAfterWaking":4}"""),
    Moment(6, "21:35", PatternCodes.CHECK_AND_CLOSE, DemoApp.INSTAGRAM, 1, """{"opens":5,"windowMinutes":26}""", "HOBBY", "GOOD", "Looked up a chord, then closed it"),
    Moment(5, "20:40", PatternCodes.LONG_SCROLL, DemoApp.TIKTOK, 1, """{"minutes":17}"""),
    Moment(4, "19:30", PatternCodes.WORK_AFTER_HOURS, DemoApp.GMAIL, 1, """{"sessions":3,"spreadMinutes":65}"""),
    Moment(3, "21:25", PatternCodes.CHECK_AND_CLOSE, DemoApp.INSTAGRAM, 1, """{"opens":5,"windowMinutes":29}""", "ALONE", "GOOD", "Noticed it and stopped"),
    Moment(1, "23:44", PatternCodes.LATE_NIGHT, DemoApp.INSTAGRAM, 1, """{"minutes":11}""", "ALONE", "OKAY"),
)

private val notes = listOf(
    Note(13, "I keep opening Instagram when I should be writing. It's never because I want to see something."),
    Note(11, "Bad night. Checked prices at 2 and couldn't fall asleep after."),
    Note(8, "Movie night with friends. Screens feel different when I'm not alone.", isPrivate = false),
    Note(6, "Played guitar for half an hour instead of scrolling.", isPrivate = false),
    Note(2, "No loops today. Didn't even notice until now.", isPrivate = false),
)

fun demoHistory(today: LocalDate, zone: ZoneId): DemoHistory {
    val events = moments.map { moment ->
        moment to PatternEvent(
            appId = moment.app.app.id,
            patternCode = moment.code,
            occurredAt = today.minusDays(moment.daysAgo).atTime(LocalTime.parse(moment.time)).atZone(zone).toInstant(),
            severity = moment.severity,
            ruleVersion = DEMO_RULE_VERSION,
            evidence = moment.evidence,
        )
    }
    return DemoHistory(
        events = events.map { (_, event) -> event },
        sessions = (1L..13L).map { daysAgo ->
            val start = today.minusDays(daysAgo).atTime(20, 0).atZone(zone).toInstant()
            AppSession(DemoApp.INSTAGRAM.app.id, start,
                start.plusSeconds(if (daysAgo >= 7) 50 * 60L else 20 * 60L))
        },
        actions = listOf(
            ProgressAction(type = ProgressActionType.URGE_RESISTED,
                occurredAt = today.minusDays(7).atTime(21, 20).atZone(zone).toInstant(),
                patternEventId = events.first { it.first.daysAgo == 7L }.second.id),
            ProgressAction(type = ProgressActionType.URGE_RESISTED,
                occurredAt = today.minusDays(6).atTime(21, 37).atZone(zone).toInstant(),
                patternEventId = events.first { it.first.daysAgo == 6L && it.first.code == PatternCodes.CHECK_AND_CLOSE }.second.id),
            ProgressAction(type = ProgressActionType.URGE_RESISTED,
                occurredAt = today.minusDays(3).atTime(21, 27).atZone(zone).toInstant(),
                patternEventId = events.first { it.first.daysAgo == 3L }.second.id),
            ProgressAction(type = ProgressActionType.HABIT_SWAP,
                occurredAt = today.minusDays(6).atTime(21, 40).atZone(zone).toInstant(),
                activity = "Guitar practice", minutes = 20),
            ProgressAction(type = ProgressActionType.HABIT_SWAP,
                occurredAt = today.minusDays(3).atTime(21, 35).atZone(zone).toInstant(),
                activity = "Reading", minutes = 20),
            ProgressAction(type = ProgressActionType.HABIT_SWAP,
                occurredAt = today.minusDays(2).atTime(19, 0).atZone(zone).toInstant(),
                activity = "Guitar practice", minutes = 20),
        ),
        checkIns = events.filter { (moment, _) -> moment.mood != null }.map { (moment, event) ->
            CheckIn(
                promptCode = "PATTERN_CHECK_IN",
                patternEventId = event.id,
                contextCode = moment.context,
                moodCode = moment.mood,
                answerText = moment.answer,
                occurredAt = event.occurredAt.plusSeconds(60),
                isPrivate = moment.isPrivate,
            )
        },
        journal = notes.map { note ->
            val date = today.minusDays(note.daysAgo)
            val writtenAt = date.atTime(22, 30).atZone(zone).toInstant()
            JournalEntry(entryDate = date, body = note.body, isPrivate = note.isPrivate,
                createdAt = writtenAt, updatedAt = writtenAt)
        },
        settings = UserSettings(
            bedtime = LocalTime.of(23, 30),
            goalActivity = "guitar practice", goalSessionMinutes = 20,
            work = WorkSchedule(LocalTime.of(9, 0), LocalTime.of(18, 0),
                setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)),
        ),
    )
}
