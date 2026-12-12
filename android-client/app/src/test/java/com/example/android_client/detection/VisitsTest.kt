package com.example.android_client.detection

import com.example.android_client.detection.PhoneEvent.Locked
import com.example.android_client.detection.PhoneEvent.ScreenLeft
import com.example.android_client.detection.PhoneEvent.ScreenOpened
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class VisitsTest {
    private fun at(second: Long): Instant = Instant.ofEpochSecond(second)

    @Test
    fun switchingAppsEndsOneVisitAndStartsTheNext() {
        val visits = buildVisits(listOf(
            ScreenOpened(at(0), "chat", "List"), ScreenLeft(at(10), "chat", "List"),
            ScreenOpened(at(11), "video", "Feed"),
        ), now = at(20))
        assertEquals(listOf(Visit("chat", at(0), at(10), false), Visit("video", at(11), at(20), true)), visits)
    }

    @Test
    fun movingBetweenScreensOfOneAppIsOneVisit() {
        val visits = buildVisits(listOf(
            ScreenOpened(at(0), "chat", "List"), ScreenLeft(at(5), "chat", "List"),
            ScreenOpened(at(6), "chat", "Thread"), ScreenLeft(at(7), "chat", "List"),
            Locked(at(30)),
        ), now = at(60))
        assertEquals(listOf(Visit("chat", at(0), at(30), false)), visits)
    }

    @Test
    fun afterLockingTheSameAppIsANewVisit() {
        val visits = buildVisits(listOf(
            ScreenOpened(at(0), "chat", "List"), Locked(at(5)), ScreenOpened(at(50), "chat", "List"),
        ), now = at(60))
        assertEquals(listOf(at(0), at(50)), visits.map { it.start })
        assertEquals(listOf(false, true), visits.map { it.isOpen })
    }

    @Test
    fun strayEventsAreHarmless() {
        assertTrue(buildVisits(listOf(ScreenLeft(at(1), "chat", "List"), Locked(at(2))), now = at(3)).isEmpty())
    }
}
