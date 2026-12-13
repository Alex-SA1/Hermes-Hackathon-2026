package com.example.android_client.reflection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CheckInHostTest {
    private val today = LocalDate.of(2026, 12, 12)
    private val yesterday = today.minusDays(1)

    @Test
    fun asksSomeoneWhoHasCheckedInBeforeButNotToday() {
        assertTrue(shouldAskHowAreYou(yesterday, listOf(yesterday), today))
    }

    @Test
    fun leavesNewUsersAndAnsweredDaysAlone() {
        assertFalse(shouldAskHowAreYou(null, emptyList(), today))
        assertFalse(shouldAskHowAreYou(today, listOf(yesterday), today))
        assertFalse(shouldAskHowAreYou(null, listOf(today), today))
    }

    @Test
    fun joinsReasonsAndNoteIntoOneAnswer() {
        assertEquals("Bored, Habit. after class",
            QuickAnswers(reasons = listOf("Bored", "Habit"), note = " after class ").answerText)
        assertNull(QuickAnswers(note = "  ").answerText)
        assertTrue(QuickAnswers().isEmpty)
    }

    @Test
    fun closingAnAppFromCheckInCountsAsAnUrgeResisted() {
        assertTrue(shouldRecordUrgeResisted(CheckInOutcome.CLOSED))
        assertFalse(shouldRecordUrgeResisted(CheckInOutcome.KEPT_GOING))
        assertFalse(shouldRecordUrgeResisted(CheckInOutcome.FINE))
        assertFalse(shouldRecordUrgeResisted(null))
    }
}
