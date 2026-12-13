package com.example.android_client.demo

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.android_client.apps.AppPlatform
import com.example.android_client.apps.TrackedApp
import com.example.android_client.core.database.ClemenTimeDatabase
import com.example.android_client.dashboard.ProgressAction
import com.example.android_client.dashboard.ProgressActionType
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.reflection.JournalEntry
import com.example.android_client.settings.UserSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class AccountDemoSeederTest {
    @Test
    fun seedIsRepeatableAndClearPreservesPersonalRecords() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, ClemenTimeDatabase::class.java).build()
        try {
            val personalApp = TrackedApp(AppPlatform.ANDROID, "com.example.personal", "Personal app")
            val browserApp = TrackedApp(AppPlatform.CHROME_EXTENSION, "instagram.com", "instagram.com")
            val sharedBrowserApp = TrackedApp(AppPlatform.CHROME_EXTENSION, "youtube.com", "youtube.com")
            val personalEvent = PatternEvent(appId = personalApp.id, patternCode = "CHECK_AND_CLOSE",
                occurredAt = Instant.parse("2026-12-13T10:00:00Z"), severity = 1, ruleVersion = "real-rule")
            val personalJournal = JournalEntry(entryDate = LocalDate.of(2026, 12, 13), body = "My own note",
                createdAt = Instant.parse("2026-12-13T12:00:00Z"),
                updatedAt = Instant.parse("2026-12-13T12:00:00Z"))
            val personalAction = ProgressAction(type = ProgressActionType.HABIT_SWAP,
                occurredAt = Instant.parse("2026-12-13T13:00:00Z"), activity = "Running", minutes = 30)
            val browserDemo = PatternEvent(appId = browserApp.id, patternCode = "LONG_BROWSE",
                occurredAt = Instant.parse("2026-12-13T14:00:00Z"), severity = 1,
                ruleVersion = "chrome-demo-1", evidence = """{"activeMinutes":15}""")
            val personalBrowserEvent = PatternEvent(appId = sharedBrowserApp.id, patternCode = "LONG_BROWSE",
                occurredAt = Instant.parse("2026-12-13T14:10:00Z"), severity = 1,
                ruleVersion = "chrome-1", evidence = """{"activeMinutes":15}""")
            val sharedBrowserDemo = PatternEvent(appId = sharedBrowserApp.id, patternCode = "LONG_BROWSE",
                occurredAt = Instant.parse("2026-12-13T14:20:00Z"), severity = 1,
                ruleVersion = "chrome-demo-1", evidence = """{"activeMinutes":15}""")
            database.apps().upsert(personalApp)
            database.apps().upsert(browserApp)
            database.apps().upsert(sharedBrowserApp)
            database.patternEvents().insert(personalEvent)
            database.patternEvents().insert(browserDemo)
            database.patternEvents().insert(personalBrowserEvent)
            database.patternEvents().insert(sharedBrowserDemo)
            database.journal().upsert(personalJournal)
            database.progressActions().insert(personalAction)
            database.settings().upsert(UserSettings(goalActivity = "My goal", goalSessionMinutes = 25))

            val seeder = AccountDemoSeeder(database)
            val today = LocalDate.of(2026, 12, 13)
            assertTrue(seeder.seed(today, ZoneId.of("UTC")))
            assertFalse(seeder.seed(today, ZoneId.of("UTC")))
            assertEquals(24, database.accountDemo().eventCount(ACCOUNT_DEMO_RULE_VERSION))
            seeder.trigger(DemoTrigger.LOOP)
            assertEquals(25, database.accountDemo().eventCount(ACCOUNT_DEMO_RULE_VERSION))

            seeder.clear()
            assertFalse(seeder.isSeeded())
            assertEquals(personalEvent, database.patternEvents().find(personalEvent.id))
            assertEquals(null, database.patternEvents().find(browserDemo.id))
            assertEquals(null, database.patternEvents().find(sharedBrowserDemo.id))
            assertFalse(database.apps().observeAll().first().any { it.app.id == browserApp.id })
            assertEquals(personalBrowserEvent, database.patternEvents().find(personalBrowserEvent.id))
            assertTrue(database.apps().observeAll().first().any { it.app.id == sharedBrowserApp.id })
            assertEquals("My goal", database.settings().observe().first()?.goalActivity)
            assertEquals(listOf(personalJournal), database.journal().observeAll().first())
            assertEquals(listOf(personalAction), database.progressActions().observeAll().first())
        } finally {
            database.close()
        }
    }
}
