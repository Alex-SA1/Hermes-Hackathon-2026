package com.example.android_client.reflection

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class DailyCheckInSchedulerTest {
    private val zone = ZoneId.of("Europe/Bucharest")

    @Test
    fun `schedules midday at 13_00 in the morning and evening at 20_30 in the afternoon`() {
        val morning = ZonedDateTime.of(2026, 12, 13, 9, 0, 0, 0, zone)
        assertEquals(Duration.ofHours(4), nextCheckInDelay(morning))

        val atMidday = ZonedDateTime.of(2026, 12, 13, 13, 0, 0, 0, zone)
        assertEquals(Duration.ofHours(7).plusMinutes(30), nextCheckInDelay(atMidday))

        val afternoon = ZonedDateTime.of(2026, 12, 13, 15, 15, 0, 0, zone)
        assertEquals(Duration.ofHours(5).plusMinutes(15), nextCheckInDelay(afternoon))

        val lateNight = ZonedDateTime.of(2026, 12, 13, 21, 0, 0, 0, zone)
        assertEquals(Duration.ofHours(16), nextCheckInDelay(lateNight))
    }

    @Test
    fun `picks midday copy before 17_00 and evening copy from 17_00 onward`() {
        assertEquals(DailyCheckInSlot.MIDDAY, currentCheckInSlot(LocalTime.of(13, 0)))
        assertEquals(DailyCheckInSlot.EVENING, currentCheckInSlot(LocalTime.of(20, 30)))
    }
}
