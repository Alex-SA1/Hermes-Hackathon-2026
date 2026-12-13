package com.example.android_client.demo

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.android_client.apps.AppPlatform
import com.example.android_client.apps.TrackedApp
import com.example.android_client.core.database.ClementineDatabase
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
        val database = Room.inMemoryDatabaseBuilder(context, ClementineDatabase::class.java).build()
        try {
            val personalApp = TrackedApp(AppPlatform.ANDROID, "com.example.personal", "Personal app")
            val personalEvent = PatternEvent(appId = personalApp.id, patternCode = "CHECK_AND_CLOSE",
                occurredAt = Instant.parse("2026-12-13T10:00:00Z"), severity = 1, ruleVersion = "real-rule")
            val personalJournal = JournalEntry(entryDate = LocalDate.of(2026, 12, 13), body = "My own note",
                createdAt = Instant.parse("2026-12-13T12:00:00Z"),
                updatedAt = Instant.parse("2026-12-13T12:00:00Z"))
            val personalAction = ProgressAction(type = ProgressActionType.HABIT_SWAP,
                occurredAt = Instant.parse("2026-12-13T13:00:00Z"), activity = "Running", minutes = 30)
            database.apps().upsert(personalApp)
            database.patternEvents().insert(personalEvent)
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
            assertEquals("My goal", database.settings().observe().first()?.goalActivity)
            assertEquals(listOf(personalJournal), database.journal().observeAll().first())
            assertEquals(listOf(personalAction), database.progressActions().observeAll().first())
        } finally {
            database.close()
        }
    }
}
