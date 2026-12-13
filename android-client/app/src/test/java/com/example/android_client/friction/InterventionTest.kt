package com.example.android_client.friction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.random.Random

class InterventionTest {
    private val now = Instant.parse("2026-12-12T18:00:00Z")

    @Test
    fun repeatedPatternsGiveTwoWarningsBeforePause() {
        val gate = Intervention.start("one", "ANDROID:instagram", "Instagram")
        assertEquals(gate, gate.onPattern("two", gate.appId, gate.appName, now))
        val first = gate.dismiss().onPattern("two", gate.appId, gate.appName, now)
        assertEquals(Intervention.Stage.FIRST_WARNING, first.stage)
        val final = first.dismiss().onPattern("three", gate.appId, gate.appName, now)
        assertEquals(Intervention.Stage.FINAL_WARNING, final.stage)
        assertEquals(now.plusSeconds(120), final.deadline)
        assertEquals(final, final.tick(now.plusSeconds(119), gate.appId))
        val pause = final.tick(now.plusSeconds(120), gate.appId)
        assertEquals(Intervention.Stage.PAUSE, pause?.stage)
        assertEquals(now.plusSeconds(120 + 900), pause?.deadline)
        assertNull(pause?.tick(now.plusSeconds(120 + 900), gate.appId))
    }

    @Test
    fun leavingBeforeFinalCountdownEndsCancelsPause() {
        val final = Intervention.start("one", "ANDROID:instagram", "Instagram")
            .dismiss()
            .onPattern("two", "ANDROID:instagram", "Instagram", now)
            .dismiss()
            .onPattern("three", "ANDROID:instagram", "Instagram", now)
        assertNull(final.tick(now.plusSeconds(120), null))
        assertEquals(final, final.onPattern("three", final.appId, final.appName, now))
    }

    @Test
    fun intendedTimePromptsAgainOnlyWhenAppIsStillOpen() {
        val gate = Intervention.start("one", "ANDROID:instagram", "Instagram").dismiss(now, 5)
        assertEquals(gate, gate.tick(now.plusSeconds(299), gate.appId))
        assertNull(gate.tick(now.plusSeconds(300), null))
        val reminder = gate.tick(now.plusSeconds(300), gate.appId)
        assertEquals(true, reminder?.visible)
        assertEquals(true, reminder?.isReminder)
    }

    @Test
    fun breathingWaitAndChallengePreservePlannedTime() {
        val gate = Intervention.start("one", "ANDROID:instagram", "Instagram")
        val waiting = gate.beginWaiting(now, minutes = 10, openingNumber = 3, challenge = 4)
        assertEquals(Intervention.Stage.WAITING, waiting.stage)
        assertEquals(now.plusSeconds(90), waiting.deadline)
        assertEquals(waiting, waiting.onPattern("two", gate.appId, gate.appName, now))
        val challenge = waiting.continueAfterWait(now.plusSeconds(90))
        assertEquals(Intervention.Stage.CHALLENGE, challenge.stage)
        assertEquals(ChallengeKind.PATTERN_MEMORY, ChallengeKind.at(challenge.challengeIndex))
        val completed = challenge.completeChallenge(now.plusSeconds(100))
        assertEquals(false, completed.visible)
        assertEquals(now.plusSeconds(700), completed.deadline)
        assertEquals(Intervention.Stage.FIRST_WARNING,
            completed.onPattern("two", gate.appId, gate.appName, now.plusSeconds(101)).stage)
    }

    @Test(expected = IllegalArgumentException::class)
    fun cannotSkipBreathingTimer() {
        Intervention.start("one", "app", "App")
            .beginWaiting(now, minutes = 5, openingNumber = 1, challenge = 0)
            .continueAfterWait(now.plusSeconds(29))
    }

    @Test
    fun warningLadderTracksLoopCountsAndSegments() {
        val gate = Intervention.start("one", "ANDROID:tiktok", "TikTok")
        assertEquals(1, gate.loopCount)
        val first = gate.dismiss().onPattern("two", gate.appId, gate.appName, now)
        assertEquals(3, first.loopCount)
        assertEquals(2, first.warningSegmentsFilled)
        val final = first.dismiss().onPattern("three", gate.appId, gate.appName, now)
        assertEquals(4, final.loopCount)
        assertEquals(3, final.warningSegmentsFilled)
        val pause = final.tick(now.plusSeconds(120), gate.appId)
        assertEquals(5, pause?.loopCount)
        assertEquals(3, pause?.warningSegmentsFilled)
    }

    @Test
    fun challengePoolIncludesQuestionnaireRandomizedArrowsAndFourColors() {
        assertEquals(ChallengeKind.SHORT_QUESTIONNAIRE, ChallengeKind.at(5))
        assertEquals(listOf("Red", "Blue", "Green", "Yellow"), STROOP_COLORS.map { it.name })

        val random = Random(42)
        val arrows = (1..20).map { pickArrowPrompt(random) }.toSet()
        assertTrue(arrows.size > 1)
        arrows.forEach { prompt ->
            assertTrue(prompt.opposite in setOf("Up", "Down", "Left", "Right"))
        }

        repeat(20) {
            val stroop = pickColorWordPrompt(random)
            assertNotEquals(stroop.ink.name.uppercase(), stroop.word)
        }

        val reflection = ChallengeReflection(planned = "Not really", controlLevel = 1, alternative = "Guitar")
        val formatted = reflection.formatForJournal("TikTok")
        assertTrue(formatted.contains("TikTok"))
        assertTrue(formatted.contains("Not really"))
        assertTrue(formatted.contains("Guitar"))
    }

    @Test
    fun onlyAppHoppingCarriesTheWarningLevelToTheNextApp() {
        val now = java.time.Instant.parse("2026-12-13T10:00:00Z")
        val opened = Intervention.start("1", "ANDROID:one", "One").dismiss(now)
        val real = opened.onPattern("2", "ANDROID:two", "Two", now)
        assertEquals(Intervention.Stage.INTENTION, real.stage)
        val trigger = opened.onPattern("2", "ANDROID:two", "Two", now, demo = true)
        assertEquals(Intervention.Stage.INTENTION, trigger.stage)
        val demo = opened.onPattern("2", "ANDROID:two", "Two", now, demo = true, carryOver = true)
        assertEquals(Intervention.Stage.FIRST_WARNING, demo.stage)
        assertEquals("Two", demo.appName)
    }

    @Test
    fun onlyDemoModeShortensTheLastCountdown() {
        val now = java.time.Instant.parse("2026-12-13T10:00:00Z")
        val warned = Intervention.start("1", "ANDROID:one", "One").dismiss(now)
            .onPattern("2", "ANDROID:one", "One", now).dismiss(now)
        assertEquals(now.plusSeconds(120), warned.onPattern("3", "ANDROID:one", "One", now).deadline)
        assertEquals(now.plusSeconds(10), warned.onPattern("3", "ANDROID:one", "One", now, demo = true).deadline)
    }
}
