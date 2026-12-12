package com.example.android_client.detection.rules

import com.example.android_client.apps.AppCategories
import com.example.android_client.apps.RiskLevel
import com.example.android_client.detection.Session
import com.example.android_client.detection.Usage
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.settings.UserSettings
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Builds small phone histories. Times are local, in a zone with daylight saving. */
abstract class RuleTest {
    protected val zone: ZoneId = ZoneId.of("Europe/Bucharest")

    protected fun at(local: String): Instant = LocalDateTime.parse(local).atZone(zone).toInstant()

    protected fun visit(
        app: String, start: Instant, seconds: Long, risk: RiskLevel = RiskLevel.HIGH,
        category: String = AppCategories.SOCIAL, isOpen: Boolean = false,
    ) = Session(app, start, start.plusSeconds(seconds), risk, category, isOpen)

    protected fun usage(
        now: Instant, sessions: List<Session>, settings: UserSettings = UserSettings(),
        recent: List<PatternEvent> = emptyList(), unlocks: List<Instant> = emptyList(),
    ) = Usage(now, zone, settings, sessions.sortedBy { it.start }, recent) { since -> unlocks.filter { it >= since } }
}
