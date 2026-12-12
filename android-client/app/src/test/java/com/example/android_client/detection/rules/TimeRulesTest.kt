package com.example.android_client.detection.rules

import com.example.android_client.apps.AppCategories
import com.example.android_client.apps.RiskLevel
import com.example.android_client.settings.UserSettings
import com.example.android_client.settings.WorkSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime

class TimeRulesTest : RuleTest() {
    private val sleeper = UserSettings(bedtime = LocalTime.of(23, 30))

    private fun scrolling(minutes: Long, risk: RiskLevel = RiskLevel.HIGH, isOpen: Boolean = true): List<String> {
        val start = at("2026-12-12T18:00:00")
        return longScroll(usage(start.plusSeconds(minutes * 60), listOf(visit("tiktok", start, minutes * 60, risk, isOpen = isOpen))))
            .map { "${it.severity} ${it.id}" }
    }

    @Test
    fun scrollingIsNudgedAt15MinutesAndWarnedAt30() {
        assertTrue(scrolling(14).isEmpty())
        assertTrue(scrolling(15).single().startsWith("1 "))
        assertEquals("the same stage is one event", scrolling(15), scrolling(29))
        assertTrue(scrolling(30).single().startsWith("2 "))
        assertTrue(scrolling(40, risk = RiskLevel.MEDIUM).isEmpty())
        assertTrue("only while it is happening", scrolling(40, isOpen = false).isEmpty())
    }

    private fun wakingUp(unlock: String, open: String, vararg before: Pair<String, RiskLevel>) = at(open).let { start ->
        wakeUpCheck(usage(start.plusSeconds(20), before.map { (time, risk) -> visit("before", at(time), 60, risk) } +
            visit("insta", start, 20, isOpen = true), unlocks = listOf(at(unlock))))
    }

    @Test
    fun aFeedWithinFiveMinutesOfWakingIsNoticed() {
        val evening = "2026-12-12T23:00:00" to RiskLevel.HIGH
        assertEquals("""{"minutesAfterWaking":3}""",
            wakingUp("2026-12-13T07:00:00", "2026-12-13T07:03:00", evening).single().evidence)
        assertTrue(wakingUp("2026-12-13T07:00:00", "2026-12-13T07:06:00", evening).isEmpty())
    }

    @Test
    fun wakingUpNeedsFourHoursWithoutThePhone() {
        assertTrue(wakingUp("2026-12-13T07:00:00", "2026-12-13T07:03:00", "2026-12-13T04:00:00" to RiskLevel.HIGH).isEmpty())
        assertEquals("an alarm is fine", 1,
            wakingUp("2026-12-13T07:00:00", "2026-12-13T07:03:00", "2026-12-13T06:58:00" to RiskLevel.SAFE).size)
    }

    private fun night(now: String, settings: UserSettings, vararg visits: Pair<String, Long>) =
        lateNight(usage(at(now), visits.map { (time, seconds) -> visit("yt", at(time), seconds) }, settings))

    @Test
    fun afterBedtimeTenMinutesOrThreeOpensCount() {
        assertTrue(night("2026-12-13T00:30:00", sleeper, "2026-12-13T00:00:00" to 599).isEmpty())
        assertEquals(2, night("2026-12-13T00:30:00", sleeper, "2026-12-13T00:00:00" to 600).single().severity)
        assertEquals(1, night("2026-12-13T00:30:00", sleeper, "2026-12-13T00:00:00" to 40,
            "2026-12-13T00:05:00" to 40, "2026-12-13T00:10:00" to 40).size)
        assertTrue("glances don't count", night("2026-12-13T00:30:00", sleeper, "2026-12-13T00:00:00" to 20,
            "2026-12-13T00:05:00" to 20, "2026-12-13T00:10:00" to 20).isEmpty())
    }

    @Test
    fun onlyTimeAfterBedtimeCountsAndANightIsOneEvent() {
        assertTrue(night("2026-12-12T23:35:00", sleeper, "2026-12-12T23:00:00" to 35 * 60).isEmpty())
        val before = night("2026-12-12T23:50:00", sleeper, "2026-12-12T23:31:00" to 900).single()
        val after = night("2026-12-13T02:00:00", sleeper, "2026-12-12T23:31:00" to 900).single()
        assertEquals(before.id, after.id)
    }

    @Test
    fun theHourBeforeBedtimeGetsAGentlerNudge() {
        val event = night("2026-12-12T23:00:00", sleeper, "2026-12-12T22:40:00" to 600).single()
        assertEquals(1, event.severity)
        assertTrue(event.evidence.contains(""""beforeBedtime":true"""))
        assertNotEquals(event.id, night("2026-12-13T00:30:00", sleeper, "2026-12-13T00:00:00" to 600).single().id)
    }

    @Test
    fun aBedtimeAfterMidnightWorksAndNoBedtimeMeansNoRule() {
        val owl = UserSettings(bedtime = LocalTime.of(1, 0))
        assertTrue(night("2026-12-12T23:55:00", owl, "2026-12-12T23:30:00" to 1200).isEmpty())
        assertEquals(2, night("2026-12-13T01:30:00", owl, "2026-12-13T01:05:00" to 1200).single().severity)
        assertTrue(night("2026-12-13T01:30:00", UserSettings(), "2026-12-13T01:05:00" to 1200).isEmpty())
        assertTrue("morning", night("2026-12-13T06:30:00", owl, "2026-12-13T06:05:00" to 1200).isEmpty())
    }

    // 2026-12-11 is a Friday.
    private val employee = UserSettings(bedtime = LocalTime.of(23, 30), work = WorkSchedule(LocalTime.of(9, 0),
        LocalTime.of(18, 0), setOf(DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)))

    private fun mail(now: String, vararg visits: Pair<String, Long>, settings: UserSettings = employee) =
        workAfterHours(usage(at(now), visits.map { (time, seconds) ->
            visit("mail", at(time), seconds, RiskLevel.MEDIUM, AppCategories.WORK) }, settings))

    @Test
    fun workThatKeepsComingBackIsNoticed() {
        assertEquals(1, mail("2026-12-11T20:30:00", "2026-12-11T19:00:00" to 60, "2026-12-11T19:30:00" to 60, "2026-12-11T20:00:00" to 60).size)
        assertTrue("within an hour", mail("2026-12-11T20:30:00", "2026-12-11T19:10:00" to 60, "2026-12-11T19:30:00" to 60, "2026-12-11T20:00:00" to 60).isEmpty())
        assertTrue("during work", mail("2026-12-11T17:00:00", "2026-12-11T10:00:00" to 60, "2026-12-11T12:00:00" to 60, "2026-12-11T14:00:00" to 60).isEmpty())
        assertEquals("a day off", 1, mail("2026-12-12T15:00:00", "2026-12-12T10:00:00" to 60, "2026-12-12T12:00:00" to 60, "2026-12-12T14:00:00" to 60).size)
        assertTrue("no work hours", mail("2026-12-12T15:00:00", "2026-12-12T10:00:00" to 60, "2026-12-12T12:00:00" to 60, "2026-12-12T14:00:00" to 60, settings = sleeper).isEmpty())
    }

    @Test
    fun workBeforeBedtimeIsNoticedButWrappingUpIsFine() {
        assertEquals(1, mail("2026-12-11T22:45:00", "2026-12-11T22:40:00" to 60).size)
        assertTrue(mail("2026-12-11T21:00:00", "2026-12-11T20:55:00" to 60).isEmpty())
        val lateShift = employee.copy(work = WorkSchedule(LocalTime.of(14, 0), LocalTime.of(22, 30), setOf(DayOfWeek.FRIDAY)))
        assertTrue(mail("2026-12-11T22:55:00", "2026-12-11T22:31:00" to 1200, settings = lateShift).isEmpty())
        assertEquals(1, mail("2026-12-11T23:05:00", "2026-12-11T22:31:00" to 1600, settings = lateShift).size)
    }

    private fun trading(now: Instant, opens: List<Instant>, seconds: Long = 60, isOpen: Boolean = false, settings: UserSettings = sleeper) =
        moneyApps(usage(now, opens.sorted().mapIndexed { i, start ->
            visit("trade", start, seconds, RiskLevel.MEDIUM, AppCategories.MONEY, isOpen = isOpen && i == opens.lastIndex) }, settings))

    @Test
    fun moneyAppsAtNightAreMoreSevereFromOneToFive() {
        fun tradingAt(time: String, settings: UserSettings = sleeper) =
            at("2026-12-13T$time").let { trading(it.plusSeconds(60), listOf(it), isOpen = true, settings = settings) }
        assertEquals(2, tradingAt("00:10:00").single().severity)
        assertEquals(3, tradingAt("01:00:00").single().severity)
        assertEquals(3, tradingAt("04:58:00", UserSettings()).single().severity)
        assertEquals(2, tradingAt("05:10:00").single().severity)
        assertTrue(tradingAt("06:10:00").isEmpty())
    }

    @Test
    fun comingBackToAMoneyAppThreeTimesIsNoticed() {
        val start = at("2026-12-12T12:00:00")
        fun every(minutes: Long, opens: Int) = (0 until opens).map { start.plusSeconds(it * minutes * 60) }
        val evening = at("2026-12-12T19:00:00")
        assertEquals(2, trading(evening, every(10, 4)).single().severity)
        assertTrue(trading(evening, every(10, 3)).isEmpty())
        assertTrue(trading(evening, every(20, 4)).isEmpty())
        assertEquals(1, trading(evening, every(20, 10)).single().severity)
        assertTrue(trading(evening, every(20, 9)).isEmpty())
    }

    @Test
    fun halfAgainAsManyOpensAsLastWeekIsNoticed() {
        val now = at("2026-12-12T19:00:00")
        fun days(vararg ago: Long) = ago.map { now.minusSeconds(it * 86_400 - 3600) }
        assertTrue(trading(now, days(1, 2, 3, 9, 10)).isEmpty()) // Not two weeks of history yet.
        assertEquals(1, trading(now, days(1, 2, 3, 9, 10, 15)).single().severity)
        assertTrue(trading(now, days(1, 2, 9, 10, 15)).isEmpty())
    }
}
