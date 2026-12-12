package com.example.android_client.friction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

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
}
