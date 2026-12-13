package com.example.android_client.dashboard

import com.example.android_client.apps.AppClass
import com.example.android_client.apps.AppPlatform
import com.example.android_client.apps.ClassificationSource
import com.example.android_client.apps.ClassifiedApp
import com.example.android_client.apps.RiskLevel
import com.example.android_client.apps.TrackedApp
import com.example.android_client.demo.demoHistory
import com.example.android_client.detection.AppSession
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
        // today = Sat 2026-12-12 -> calendar week is Mon 7 Dec .. Sun 13 Dec; daysAgo=6 (Sun 6 Dec) is in the prior week.
        assertEquals(40, result.reclaimedMinutes)
        assertEquals(2, result.goalEquivalent)
        assertEquals(1, result.urgesResisted)
        assertEquals(2, result.swaps)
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

    @Test
    fun `high risk app trend splits sessions at local day and week boundaries`() {
        val app = TrackedApp(AppPlatform.ANDROID, "example.social", "Social app")
        val classified = ClassifiedApp(app, AppClass(app.id, RiskLevel.HIGH, "SOCIAL",
            ClassificationSource.USER, today.atStartOfDay(zone).toInstant()))
        val session = AppSession(app.id,
            today.minusDays(7).atTime(23, 50).atZone(zone).toInstant(),
            today.minusDays(6).atTime(0, 10).atZone(zone).toInstant())
        val result = summarizeDashboard(emptyList(), emptyList(), emptyList(), UserSettings(),
            today, zone, listOf(session), listOf(classified))
        val trend = result.highRiskTrends.single()
        assertEquals(10, trend.previousWeekMinutes)
        assertEquals(10, trend.recentWeekMinutes)
        assertEquals(10, trend.dailyMinutes[6])
        assertEquals(10, trend.dailyMinutes[7])
    }

    @Test
    fun `heatmap, watched apps, and tonight swaps reflect recorded patterns and goal`() {
        val tiktok = TrackedApp(AppPlatform.ANDROID, "com.zhiliaoapp.musically", "TikTok")
        val slack = TrackedApp(AppPlatform.ANDROID, "com.Slack", "Slack")
        val classified = listOf(
            ClassifiedApp(tiktok, AppClass(tiktok.id, RiskLevel.HIGH, "SOCIAL", ClassificationSource.DEFAULT, today.atStartOfDay(zone).toInstant())),
            ClassifiedApp(slack, AppClass(slack.id, RiskLevel.MEDIUM, "WORK", ClassificationSource.DEFAULT, today.atStartOfDay(zone).toInstant())),
        )
        val events = listOf(
            PatternEvent(appId = tiktok.id, patternCode = PatternCodes.CHECK_AND_CLOSE,
                occurredAt = today.atTime(22, 15).atZone(zone).toInstant(), severity = 2, ruleVersion = "test"),
            PatternEvent(appId = tiktok.id, patternCode = PatternCodes.CHECK_AND_CLOSE,
                occurredAt = today.minusDays(1).atTime(23, 0).atZone(zone).toInstant(), severity = 2, ruleVersion = "test"),
            PatternEvent(appId = slack.id, patternCode = PatternCodes.WORK_AFTER_HOURS,
                occurredAt = today.atTime(21, 30).atZone(zone).toInstant(), severity = 1, ruleVersion = "test"),
        )
        val settings = UserSettings(goalActivity = "Guitar practice", goalSessionMinutes = 25)
        val result = summarizeDashboard(events, emptyList(), emptyList(), settings, today, zone, apps = classified)

        assertEquals(7, result.trickyHeatmap.size)
        assertEquals(8, result.trickyHeatmap.first().size)
        // today is Saturday (dayOfWeek = 6 -> index 5), bucket 21:00..23:59 -> index 7
        assertEquals(2, result.trickyHeatmap[today.dayOfWeek.value - 1][7])
        assertEquals("Most patterns happen between 21:00 and 00:00.", result.trickyHoursSummary)

        assertEquals(2, result.appsToWatch.size)
        assertEquals("TikTok", result.appsToWatch[0].app.displayName)
        assertEquals(WatchRiskBadge.HIGH, result.appsToWatch[0].riskBadge)
        assertEquals("Slack", result.appsToWatch[1].app.displayName)
        assertEquals(WatchRiskBadge.WORK, result.appsToWatch[1].riskBadge)

        assertEquals(3, result.tonightSwaps.size)
        assertEquals("Guitar practice", result.tonightSwaps[0].title)
        assertEquals(25, result.tonightSwaps[0].minutes)
    }

    @Test
    fun `selecting a day computes Monday-to-Sunday week statistics containing that day`() {
        val selected = LocalDate.of(2026, 12, 10) // Thursday -> week is Mon 7 Dec .. Sun 13 Dec
        val outsidePriorWeek = ProgressAction(
            type = ProgressActionType.HABIT_SWAP,
            occurredAt = LocalDate.of(2026, 12, 6).atTime(18, 0).atZone(zone).toInstant(),
            activity = "Reading",
            minutes = 30,
        )
        val inSelectedWeekMonday = ProgressAction(
            type = ProgressActionType.HABIT_SWAP,
            occurredAt = LocalDate.of(2026, 12, 7).atTime(19, 0).atZone(zone).toInstant(),
            activity = "Guitar",
            minutes = 20,
        )
        val inSelectedWeekSunday = ProgressAction(
            type = ProgressActionType.HABIT_SWAP,
            occurredAt = LocalDate.of(2026, 12, 13).atTime(10, 0).atZone(zone).toInstant(),
            activity = "Walk",
            minutes = 15,
        )

        val result = summarizeDashboard(
            events = emptyList(),
            actions = listOf(outsidePriorWeek, inSelectedWeekMonday, inSelectedWeekSunday),
            checkIns = emptyList(),
            settings = UserSettings(),
            today = selected,
            zone = zone,
        )

        assertEquals(LocalDate.of(2026, 12, 7), result.weekStart)
        assertEquals(LocalDate.of(2026, 12, 13), result.weekEnd)
        assertEquals(35, result.reclaimedMinutes)
        assertEquals(2, result.swaps)
    }

    @Test
    fun `tonight swap ideas exclude arbitrary user-entered activities like gambling`() {
        val customHarmful = ProgressAction(
            type = ProgressActionType.HABIT_SWAP,
            occurredAt = today.atTime(20, 0).atZone(zone).toInstant(),
            activity = "Gambling",
            minutes = 20,
        )
        val curated = ProgressAction(
            type = ProgressActionType.HABIT_SWAP,
            occurredAt = today.atTime(18, 0).atZone(zone).toInstant(),
            activity = "Drawing",
            minutes = 30,
        )

        val result = summarizeDashboard(
            events = emptyList(),
            actions = listOf(customHarmful, customHarmful, curated),
            checkIns = emptyList(),
            settings = UserSettings(goalActivity = "Study", goalSessionMinutes = 20),
            today = today,
            zone = zone,
        )

        assertTrue(result.tonightSwaps.none { it.title.equals("Gambling", ignoreCase = true) })
        assertTrue(result.tonightSwaps.any { it.title == "Drawing" })
        assertEquals(3, result.tonightSwaps.size)
    }
}
