package com.example.android_client.dashboard

import com.example.android_client.demo.demoHistory
import com.example.android_client.patterns.PatternCodes
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.settings.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DashboardSummaryTest {
    private val today = LocalDate.of(2026, 12, 12)
    private val zone = ZoneId.of("Europe/Bucharest")

    @Test
    fun `empty history does not invent progress or a quiet streak`() {
        val result = summarizeDashboard(emptyList(), emptyList(), emptyList(), UserSettings(), today, zone)
        assertEquals(0, result.reclaimedMinutes)
        assertEquals(0, result.urgesResisted)
        assertNull(result.goalEquivalent)
        assertTrue(result.records.isEmpty())
        assertTrue(result.peakHours.isEmpty())
        assertTrue(result.badges.none { it.unlocked })
    }

    @Test
    fun `demo progress uses logged swaps and local event dates`() {
        val history = demoHistory(today, zone)
        val result = summarizeDashboard(history.events, history.actions, history.checkIns,
            history.settings, today, zone)
        assertEquals(60, result.reclaimedMinutes)
        assertEquals(3, result.goalEquivalent)
        assertEquals(2, result.urgesResisted) // the seventh day ago is outside the rolling seven days
        assertEquals(3, result.swaps)
        assertEquals(14, result.trend.size)
        assertEquals(24, result.trend.sumOf { it.patterns } + history.events.count {
            it.occurredAt.atZone(zone).toLocalDate() == today.minusDays(14)
        })
        assertTrue(result.badges.first { it.badge == BadgeId.BOOMERANG }.unlocked)
        assertTrue(result.badges.first { it.badge == BadgeId.NIGHT_LIGHT }.unlocked)
        assertFalse(result.badges.first { it.badge == BadgeId.TEN_NOS }.unlocked)
    }

    @Test
    fun `boomerang needs a resisted action linked to a check and close event`() {
        val event = PatternEvent(appId = "ANDROID:test", patternCode = PatternCodes.CHECK_AND_CLOSE,
            occurredAt = today.atTime(21, 0).atZone(zone).toInstant(), severity = 1, ruleVersion = "test")
        val unlinked = ProgressAction(type = ProgressActionType.URGE_RESISTED,
            occurredAt = event.occurredAt.plusSeconds(60))
        val before = summarizeDashboard(listOf(event), listOf(unlinked), emptyList(), UserSettings(), today, zone)
        assertFalse(before.badges.first { it.badge == BadgeId.BOOMERANG }.unlocked)
        val linked = unlinked.copy(patternEventId = event.id)
        val after = summarizeDashboard(listOf(event), listOf(linked), emptyList(), UserSettings(), today, zone)
        assertTrue(after.badges.first { it.badge == BadgeId.BOOMERANG }.unlocked)
    }
}
