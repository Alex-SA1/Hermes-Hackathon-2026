package com.example.android_client.demo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class AccountDemoHistoryTest {
    @Test
    fun sampleIdsStayStableAndReferencesPointToSyntheticAppsAndEvents() {
        val first = accountDemoHistory(LocalDate.of(2026, 12, 13), ZoneId.of("UTC"))
        val nextDay = accountDemoHistory(LocalDate.of(2026, 12, 14), ZoneId.of("UTC"))

        assertEquals(first.events.map { it.id }, nextDay.events.map { it.id })
        assertEquals(first.actions.map { it.id }, nextDay.actions.map { it.id })
        assertEquals(first.journal.map { it.id }, nextDay.journal.map { it.id })
        assertTrue(first.events.all { it.ruleVersion == ACCOUNT_DEMO_RULE_VERSION
            && it.appId in first.apps.map { app -> app.id } })
        assertTrue(first.actions.mapNotNull { it.patternEventId }.all { id -> first.events.any { it.id == id } })
        assertTrue(first.checkIns.mapNotNull { it.patternEventId }.all { id -> first.events.any { it.id == id } })
        assertTrue(first.journal.all { it.title == "Demo sample" && it.body.startsWith("Sample: ") })
    }
}
