package com.example.android_client.demo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DemoHistoryTest {
    private val zone = ZoneId.of("Europe/Bucharest")
    private val today = LocalDate.of(2026, 12, 12)
    private val history = demoHistory(today, zone)

    @Test
    fun `history covers the two weeks before today`() {
        val days = history.events.map { it.occurredAt.atZone(zone).toLocalDate() }
        assertEquals(today.minusDays(14), days.min())
        assertEquals(today.minusDays(1), days.max())
    }

    @Test
    fun `the second week is calmer than the first`() {
        val middle = today.minusDays(7).atStartOfDay(zone).toInstant()
        val (firstWeek, secondWeek) = history.events.partition { it.occurredAt < middle }
        assertTrue(secondWeek.size < firstWeek.size)
        assertTrue(secondWeek.maxOf { it.severity } < firstWeek.maxOf { it.severity })
    }

    @Test
    fun `every check-in answers one of the events`() {
        val eventIds = history.events.map { it.id }.toSet()
        assertTrue(history.checkIns.isNotEmpty())
        assertTrue(history.checkIns.all { it.patternEventId in eventIds })
    }

    @Test
    fun `invented events are marked as demo`() {
        assertTrue(history.events.all { it.ruleVersion == DEMO_RULE_VERSION })
    }

    @Test
    fun `sample sessions support a calmer high risk app trend`() {
        assertEquals(13, history.sessions.size)
        val first = history.sessions.filter { it.startedAt < today.minusDays(6).atStartOfDay(zone).toInstant() }
        val recent = history.sessions - first.toSet()
        assertTrue(first.sumOf { it.endedAt.epochSecond - it.startedAt.epochSecond } >
            recent.sumOf { it.endedAt.epochSecond - it.startedAt.epochSecond })
    }
}
