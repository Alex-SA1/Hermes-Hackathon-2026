package com.example.android_client.detection

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.android_client.apps.AppPlatform
import com.example.android_client.apps.RiskLevel
import com.example.android_client.apps.TrackedApp
import com.example.android_client.apps.defaultClassOf
import com.example.android_client.core.AccountData
import com.example.android_client.core.database.ClemenTimeDatabase
import com.example.android_client.detection.PhoneEvent.Locked
import com.example.android_client.detection.PhoneEvent.ScreenOpened
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class UsageCollectorTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val start: Instant = Instant.parse("2026-12-12T12:00:00Z")
    private val phone = mutableListOf<PhoneEvent>()
    private lateinit var database: ClemenTimeDatabase
    private lateinit var data: AccountData

    @Before
    fun open() {
        database = Room.inMemoryDatabaseBuilder(context, ClemenTimeDatabase::class.java).build()
        data = AccountData(database)
    }

    @After
    fun close() = database.close()

    private fun minute(minutes: Long) = start.plusSeconds(minutes * 60)

    /** A new collector every time, as after a restart: nothing may depend on memory. */
    private fun collect(now: Instant) = runBlocking {
        UsageCollector(
            events = { from, until -> phone.filter { it.at >= from && it.at < until } },
            installedApps = { name ->
                if (name == "launcher") null
                else InstalledApp(TrackedApp(AppPlatform.ANDROID, name, name), defaultClassOf(name, -1))
            },
            data = data,
        ).collect(now)
    }

    private fun events() = runBlocking { data.patternEvents.observeBetween(Instant.EPOCH, minute(9999)).first() }

    @Test
    fun aVisitGrowsWhileOpenAndGetsItsRealEnd() = runBlocking {
        phone += ScreenOpened(minute(0), INSTAGRAM, "Feed")
        collect(minute(2))
        assertEquals(minute(2), data.appSessions.all().single().endedAt)

        phone += ScreenOpened(minute(3), "launcher", "Home")
        collect(minute(10))
        val visit = data.appSessions.all().single()
        assertEquals(minute(0), visit.startedAt)
        assertEquals(minute(3), visit.endedAt)
        assertEquals("the home screen isn't an app", 1, data.apps.observeAll().first().size)
    }

    @Test
    fun aLongScrollIsRecordedOncePerStage() {
        phone += ScreenOpened(minute(0), INSTAGRAM, "Feed")
        listOf(14L, 15L, 16L, 20L).forEach { collect(minute(it)) }
        assertEquals(listOf("LONG_SCROLL" to 1), events().map { it.patternCode to it.severity })

        phone += Locked(minute(31))
        listOf(30L, 31L, 32L).forEach { collect(minute(it)) }
        assertEquals(listOf(2, 1), events().map { it.severity })
    }

    /** The clock is more precise than the database, which keeps milliseconds. */
    @Test
    fun anOpenVisitIsRecognisedWithARealClock() {
        phone += ScreenOpened(minute(0), INSTAGRAM, "Feed")
        collect(minute(16).plusNanos(123_456))
        assertEquals(listOf("LONG_SCROLL"), events().map { it.patternCode })
    }

    @Test
    fun theUsersChoiceDecidesWhatCounts() = runBlocking {
        phone += ScreenOpened(minute(0), INSTAGRAM, "Feed")
        collect(minute(1))
        data.apps.setUserClass("ANDROID:$INSTAGRAM", RiskLevel.SAFE, "SOCIAL")
        collect(minute(20))
        assertTrue(events().isEmpty())
    }

    @Test
    fun oldVisitsAreForgotten() = runBlocking {
        phone += listOf(ScreenOpened(minute(0), INSTAGRAM, "Feed"), Locked(minute(1)))
        collect(minute(2))
        collect(minute(16L * 24 * 60))
        assertTrue(data.appSessions.all().isEmpty())
    }

    @Test
    fun realAppsAreFoundButNotOurselvesOrSystemPieces() {
        val apps = AndroidInstalledApps(context)
        assertNotNull(apps.find("com.android.settings"))
        assertNull(apps.find(context.packageName))
        assertNull(apps.find("com.android.systemui"))
        assertNull(apps.find("not.installed"))
    }

    private companion object {
        const val INSTAGRAM = "com.instagram.android"
    }
}
