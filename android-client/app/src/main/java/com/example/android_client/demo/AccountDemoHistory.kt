package com.example.android_client.demo

import com.example.android_client.apps.AppClass
import com.example.android_client.apps.AppPlatform
import com.example.android_client.apps.ClassificationSource
import com.example.android_client.apps.TrackedApp
import com.example.android_client.dashboard.ProgressAction
import com.example.android_client.detection.AppSession
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.reflection.CheckIn
import com.example.android_client.reflection.JournalEntry
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Fixed IDs make account seeding repeatable and allow removal without touching personal records. */
internal fun accountDemoId(kind: String, index: Int): String =
    UUID.nameUUIDFromBytes("clem-account-demo-v1:$kind:$index".toByteArray(Charsets.UTF_8)).toString()

internal const val ACCOUNT_DEMO_RULE_VERSION = "demo-account-v1"

internal data class AccountDemoHistory(
    val apps: List<TrackedApp>,
    val classes: List<AppClass>,
    val events: List<PatternEvent>,
    val sessions: List<AppSession>,
    val actions: List<ProgressAction>,
    val checkIns: List<CheckIn>,
    val journal: List<JournalEntry>,
)

internal fun accountDemoHistory(today: LocalDate, zone: ZoneId): AccountDemoHistory {
    val sample = demoHistory(today, zone)
    val appsByOriginalId = DemoApp.entries.associate { demo ->
        demo.app.id to TrackedApp(AppPlatform.ANDROID, "demo.clementine.${demo.name.lowercase()}", demo.app.displayName)
    }
    val events = sample.events.mapIndexed { index, event ->
        event.copy(id = accountDemoId("event", index), appId = appsByOriginalId.getValue(event.appId).id,
            ruleVersion = ACCOUNT_DEMO_RULE_VERSION)
    }
    val eventIds = sample.events.map { it.id }.zip(events.map { it.id }).toMap()
    return AccountDemoHistory(
        apps = appsByOriginalId.values.toList(),
        classes = DemoApp.entries.map { demo ->
            AppClass(appsByOriginalId.getValue(demo.app.id).id, demo.riskLevel, demo.categoryCode,
                ClassificationSource.DEFAULT, today.atStartOfDay(zone).toInstant())
        },
        events = events,
        sessions = sample.sessions.map { it.copy(appId = appsByOriginalId.getValue(it.appId).id) },
        actions = sample.actions.mapIndexed { index, action ->
            action.copy(id = accountDemoId("action", index),
                patternEventId = action.patternEventId?.let(eventIds::get))
        },
        checkIns = sample.checkIns.mapIndexed { index, checkIn ->
            checkIn.copy(id = accountDemoId("check-in", index),
                promptCode = "DEMO_PATTERN_CHECK_IN",
                patternEventId = checkIn.patternEventId?.let(eventIds::get),
                answerText = checkIn.answerText?.let { "Sample: $it" })
        },
        journal = sample.journal.mapIndexed { index, entry ->
            entry.copy(id = accountDemoId("journal", index), title = "Demo sample",
                body = "Sample: ${entry.body}")
        },
    )
}
