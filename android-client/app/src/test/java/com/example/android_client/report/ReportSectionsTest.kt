package com.example.android_client.report

import com.example.android_client.demo.demoHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ReportSectionsTest {
    private val today = LocalDate.of(2026, 12, 12)
    private val history = demoHistory(today, ZoneOffset.UTC)
    private val source = ReportSource(history.events, history.checkIns, history.journal, emptyMap())
    private val everyEntry = history.journal.map { it.id }.toSet()

    private fun report(vararg sections: ReportSection) =
        buildReport(source, Period(today.minusDays(6), today), sections.toSet(), everyEntry, ZoneOffset.UTC)

    private fun headings(report: TherapistReport) =
        report.lines().filterIsInstance<ReportLine.Heading>().map { it.text }

    private fun summary(report: TherapistReport) = (report.lines()[2] as ReportLine.Body).text

    @Test
    fun journalEntriesNeedTheJournalSwitch() {
        assertTrue(report(ReportSection.PATTERNS).journal.isEmpty())
        val included = report(ReportSection.JOURNAL).journal
        assertTrue(included.isNotEmpty())
        assertTrue(included.none { it.isPrivate })
    }

    @Test
    fun patternsSwitchCoversTimesOfDayButNotTheTrend() {
        assertEquals(listOf("Patterns", "Times of day", "Notable days"), headings(report(ReportSection.PATTERNS)))
    }

    @Test
    fun trendsSwitchAddsTheChartAndTheComparison() {
        val on = report(ReportSection.TRENDS)
        assertEquals("Patterns per day", headings(on).first())
        assertTrue(summary(on).contains("before"))
        val off = report(ReportSection.PATTERNS)
        assertFalse(summary(off).contains("before"))
        assertFalse(off.lines().any { it is ReportLine.Body && it.text.contains("(before:") })
    }
}
