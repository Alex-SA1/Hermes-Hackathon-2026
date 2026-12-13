package com.example.android_client.core

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.android_client.apps.AppPlatform
import com.example.android_client.apps.ClassificationSource
import com.example.android_client.apps.RiskLevel
import com.example.android_client.apps.TrackedApp
import com.example.android_client.core.database.ClemenTimeDatabase
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.reflection.CheckIn
import com.example.android_client.reflection.JournalEntry
import com.example.android_client.settings.UserSettings
import com.example.android_client.settings.WorkSchedule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AccountDataTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: ClemenTimeDatabase
    private lateinit var data: AccountData

    private val instagram = TrackedApp(AppPlatform.ANDROID, "com.instagram.android", "Instagram")
    private val now: Instant = Instant.parse("2026-12-12T20:00:00Z")

    @Before
    fun openDatabase() {
        database = Room.inMemoryDatabaseBuilder(context, ClemenTimeDatabase::class.java).build()
        data = AccountData(database)
    }

    @After
    fun closeDatabase() = database.close()

    private fun event(at: Instant, id: String = UUID.randomUUID().toString(), severity: Int = 1) =
        PatternEvent(id, instagram.id, "CHECK_AND_CLOSE", at, severity, "1")

    @Test
    fun usersChoiceOfClassBeatsOurDefault() = runBlocking {
        data.apps.save(instagram)
        assertNull(data.apps.observeAll().first().single().appClass)

        data.apps.setDefaultClass(instagram.id, RiskLevel.HIGH, "SOCIAL")
        data.apps.setUserClass(instagram.id, RiskLevel.SAFE, "WORK")
        data.apps.setDefaultClass(instagram.id, RiskLevel.HIGH, "SOCIAL")

        val appClass = data.apps.observeAll().first().single().appClass!!
        assertEquals(RiskLevel.SAFE, appClass.riskLevel)
        assertEquals(ClassificationSource.USER, appClass.source)
    }

    @Test
    fun renamingAnAppKeepsItsClassAndEvents() = runBlocking {
        data.apps.save(instagram)
        data.apps.setUserClass(instagram.id, RiskLevel.HIGH, "SOCIAL")
        data.patternEvents.record(event(now))

        data.apps.save(instagram.copy(displayName = "Instagram Lite"))

        val saved = data.apps.observeAll().first().single()
        assertEquals("Instagram Lite", saved.app.displayName)
        assertEquals(RiskLevel.HIGH, saved.appClass?.riskLevel)
        assertEquals(1, data.patternEvents.observeBetween(now, now.plusSeconds(1)).first().size)
    }

    @Test
    fun eventsComeBackNewestFirstWithinTheRange() = runBlocking {
        data.apps.save(instagram)
        val older = event(now.minusSeconds(60))
        val newer = event(now)
        listOf(older, newer, event(now.minusSeconds(3600)), event(now.plusSeconds(60)))
            .forEach { data.patternEvents.record(it) }

        assertEquals(listOf(newer, older),
            data.patternEvents.observeBetween(now.minusSeconds(60), now.plusSeconds(60)).first())
    }

    @Test
    fun recordingTheSameEventTwiceKeepsTheFirst() = runBlocking {
        data.apps.save(instagram)
        val id = UUID.randomUUID().toString()
        data.patternEvents.record(event(now, id, severity = 1))
        data.patternEvents.record(event(now, id, severity = 3))

        assertEquals(1, data.patternEvents.observeBetween(now, now.plusSeconds(1)).first().single().severity)
    }

    @Test
    fun anEventForAnUnknownAppIsRefused() {
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { data.patternEvents.record(event(now)) }
        }
    }

    @Test
    fun reflectionsArePrivateByDefaultAndCanBeDeleted() = runBlocking {
        data.apps.save(instagram)
        val event = event(now).also { data.patternEvents.record(it) }
        val checkIn = CheckIn(promptCode = "INTENTION", patternEventId = event.id, moodCode = "MEH", occurredAt = now)
        val entry = JournalEntry(entryDate = LocalDate.of(2026, 12, 12), body = "Long day.", createdAt = now, updatedAt = now)
        data.checkIns.save(checkIn)
        data.journal.save(entry)

        assertEquals(checkIn, data.checkIns.observeAll().first().single())
        assertEquals(entry, data.journal.observeAll().first().single())
        assertTrue(checkIn.isPrivate && entry.isPrivate)

        data.checkIns.delete(checkIn.id)
        data.journal.delete(entry.id)
        assertTrue(data.checkIns.observeAll().first().isEmpty())
        assertTrue(data.journal.observeAll().first().isEmpty())
    }

    @Test
    fun settingsStartEmptyAndKeepTheLastSave() = runBlocking {
        assertEquals(UserSettings(), data.settings.observe().first())

        val bedtimeOnly = UserSettings(bedtime = LocalTime.of(23, 30))
        data.settings.save(bedtimeOnly)
        assertEquals(bedtimeOnly, data.settings.observe().first())

        val withWork = bedtimeOnly.copy(work = WorkSchedule(LocalTime.of(9, 0), LocalTime.of(18, 0),
            setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)))
        data.settings.save(withWork)
        assertEquals(withWork, data.settings.observe().first())
    }

    @Test
    fun accountsOnOnePhoneDoNotShareData() = runBlocking {
        val container = AppContainer(context)
        val first = UUID.randomUUID().toString()
        val second = UUID.randomUUID().toString()
        try {
            container.accountData(first).apps.save(instagram)
            assertEquals(1, container.accountData(first).apps.observeAll().first().size)
            assertTrue(container.accountData(second).apps.observeAll().first().isEmpty())
        } finally {
            listOf(first, second).forEach { context.deleteDatabase("clementine-$it.db") }
        }
    }
}
