package com.example.android_client.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class ConvertersTest {
    private val converters = Converters()

    @Test
    fun `work days use Monday as bit 1 and Sunday as bit 64`() {
        assertEquals(1, converters.daysToMask(setOf(DayOfWeek.MONDAY)))
        assertEquals(64, converters.daysToMask(setOf(DayOfWeek.SUNDAY)))
        assertEquals(127, converters.daysToMask(DayOfWeek.entries.toSet()))
    }

    @Test
    fun `work days survive a round trip`() {
        val weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
        assertEquals(weekdays, converters.maskToDays(converters.daysToMask(weekdays)))
    }

    @Test
    fun `dates and times survive a round trip`() {
        val instant = Instant.parse("2026-12-12T23:30:00.123Z")
        assertEquals(instant, converters.millisToInstant(converters.instantToMillis(instant)))
        val date = LocalDate.of(2026, 2, 28)
        assertEquals(date, converters.textToDate(converters.dateToText(date)))
        val time = LocalTime.of(23, 30)
        assertEquals(time, converters.textToTime(converters.timeToText(time)))
    }

    @Test
    fun `missing values stay missing`() {
        assertNull(converters.instantToMillis(null))
        assertNull(converters.textToTime(null))
        assertNull(converters.maskToDays(null))
    }
}
