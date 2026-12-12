package com.example.android_client.detection.rules

import com.example.android_client.apps.RiskLevel
import com.example.android_client.detection.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoopRulesTest : RuleTest() {
    private val now = at("2026-12-12T21:40:00")
    private val longAgo = visit("old", at("2026-12-01T12:00:00"), 60)

    private fun checks(count: Int, seconds: Long = 10, risk: RiskLevel = RiskLevel.HIGH) =
        (1..count).map { visit("insta", now.minusSeconds(it * 120L), seconds, risk) }

    /** The same hour on each of the last 7 days. */
    private fun everyDay(sessions: (daysAgo: Long) -> List<Session>) = (1L..7L).flatMap(sessions)

    @Test
    fun fiveQuickChecksAreALoop() {
        val event = checkAndClose(usage(now, checks(5) + longAgo)).single()
        assertEquals("CHECK_AND_CLOSE", event.patternCode)
        assertEquals("insta", event.appId)
        assertEquals(1, event.severity)
        assertEquals("""{"opens":5,"windowMinutes":30}""", event.evidence)
    }

    @Test
    fun fewerLongerSlippedOrSafeOpensAreNot() {
        assertTrue(checkAndClose(usage(now, checks(4) + longAgo)).isEmpty())
        assertTrue(checkAndClose(usage(now, checks(5, seconds = 30) + longAgo)).isEmpty())
        assertTrue(checkAndClose(usage(now, checks(5, seconds = 1) + longAgo)).isEmpty())
        assertTrue(checkAndClose(usage(now, checks(5, risk = RiskLevel.SAFE) + longAgo)).isEmpty())
    }

    @Test
    fun nothingIsALoopInTheFirstWeek() {
        assertTrue(checkAndClose(usage(now, checks(9) + visit("old", at("2026-12-06T12:00:00"), 60))).isEmpty())
    }

    @Test
    fun aLoopHasToBeTwiceWhatIsUsual() {
        fun withUsual(perHour: Int) = usage(now, checks(6) + longAgo + everyDay { day ->
            (1..perHour).map { visit("insta", at("2026-12-12T21:00:00").minusSeconds(day * 86_400 - it * 60L), 10) }
        })
        assertEquals(1, checkAndClose(withUsual(3)).size)
        assertTrue(checkAndClose(withUsual(4)).isEmpty())
    }

    @Test
    fun eachCheckCountsOnceAndRepeatsAreMoreSevere() {
        val first = checkAndClose(usage(now, checks(5) + longAgo)).single()
        val later = now.plusSeconds(600)
        fun after(newChecks: Int) = usage(later,
            checks(5) + longAgo + (1..newChecks).map { visit("insta", now.plusSeconds(it * 60L), 10) }, recent = listOf(first))

        assertTrue(checkAndClose(after(4)).isEmpty())
        assertEquals(2, checkAndClose(after(5)).single().severity)
    }

    private fun hops(count: Int, apps: Int, seconds: Long = 15) =
        (0 until count).map { visit("app${it % apps}", now.minusSeconds(290L - it * 30), seconds) }

    @Test
    fun jumpingBetweenThreeAppsIsSwitching() {
        val event = appSwitching(usage(now, hops(9, apps = 3) + longAgo)).single()
        assertEquals(1, event.severity)
        assertEquals("""{"switches":8,"apps":3,"windowMinutes":5}""", event.evidence)
    }

    @Test
    fun fewerSwitchesOrAppsOrLongerStaysAreNot() {
        assertTrue(appSwitching(usage(now, hops(8, apps = 3) + longAgo)).isEmpty())
        assertTrue(appSwitching(usage(now, hops(9, apps = 2) + longAgo)).isEmpty())
        assertTrue(appSwitching(usage(now, hops(9, apps = 3, seconds = 31) + longAgo)).isEmpty())
    }

    @Test
    fun switchingThatIsNormalForTheUserIsLeftAlone() {
        val usual = everyDay { day -> hops(9, apps = 3).map { it.copy(start = it.start.minusSeconds(day * 86_400), end = it.end.minusSeconds(day * 86_400)) } }
        assertTrue(appSwitching(usage(now, hops(9, apps = 3) + usual + longAgo)).isEmpty())
    }
}
