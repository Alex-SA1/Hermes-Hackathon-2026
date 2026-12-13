package com.example.android_client.demo

import androidx.room.withTransaction
import com.example.android_client.core.database.ClemenTimeDatabase
import com.example.android_client.patterns.PatternEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Imports removable sample history into one account database, without changing its personal settings. */
class AccountDemoSeeder(private val database: ClemenTimeDatabase) {
    private val dao = database.accountDemo()

    suspend fun isSeeded(): Boolean = dao.eventCount(ACCOUNT_DEMO_RULE_VERSION) > 0

    suspend fun seed(today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Boolean =
        database.withTransaction {
            if (isSeeded()) return@withTransaction false
            val history = accountDemoHistory(today, zone)
            dao.insertApps(history.apps)
            dao.insertClasses(history.classes)
            dao.insertEvents(history.events)
            dao.insertSessions(history.sessions)
            dao.insertActions(history.actions)
            dao.insertCheckIns(history.checkIns)
            dao.insertJournal(history.journal)
            true
        }

    suspend fun trigger(trigger: DemoTrigger): PatternEvent =
        database.withTransaction {
            check(isSeeded()) { "Add the sample history first" }
            val app = accountDemoHistory(LocalDate.now(), ZoneId.systemDefault()).apps
                .first { it.displayName == trigger.app.app.displayName }
            val event = PatternEvent(appId = app.id, patternCode = trigger.code,
                occurredAt = Instant.now(), severity = trigger.severity,
                ruleVersion = ACCOUNT_DEMO_RULE_VERSION, evidence = trigger.evidence)
            dao.insertEvent(event)
            event
        }

    suspend fun clear() {
        database.withTransaction {
            val history = accountDemoHistory(LocalDate.now(), ZoneId.systemDefault())
            val browserApps = dao.appIdsForRule(CHROME_DEMO_RULE_VERSION)
            dao.deleteActions(history.actions.map { it.id }, ACCOUNT_DEMO_RULE_VERSION)
            dao.deleteActions(emptyList(), CHROME_DEMO_RULE_VERSION)
            dao.deleteCheckIns(history.checkIns.map { it.id }, ACCOUNT_DEMO_RULE_VERSION)
            dao.deleteCheckIns(emptyList(), CHROME_DEMO_RULE_VERSION)
            dao.deleteJournal(history.journal.map { it.id })
            dao.deleteEvents(ACCOUNT_DEMO_RULE_VERSION)
            dao.deleteEvents(CHROME_DEMO_RULE_VERSION)
            dao.deleteApps(history.apps.map { it.id }) // Cascades only the synthetic app sessions and classes.
            dao.deleteUnreferencedDemoApps(browserApps) // Preserve sites with real events or a user class.
        }
    }

    private companion object {
        const val CHROME_DEMO_RULE_VERSION = "chrome-demo-1"
    }
}
