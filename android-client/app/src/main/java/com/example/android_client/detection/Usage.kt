package com.example.android_client.detection

import com.example.android_client.apps.RiskLevel
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.settings.UserSettings
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Goes up when a rule's numbers change, so old events keep their meaning. */
const val RULE_VERSION = "1"

/** A visit together with how risky its app is for this user. */
data class Session(
    val appId: String,
    val start: Instant,
    val end: Instant,
    val risk: RiskLevel,
    val category: String,
    val isOpen: Boolean = false,
) {
    val duration: Duration get() = Duration.between(start, end)
    val isRisky get() = risk != RiskLevel.SAFE

    /** How much of this visit falls between [from] and [until]. */
    fun timeWithin(from: Instant, until: Instant): Duration =
        Duration.between(maxOf(start, from), minOf(end, until)).coerceAtLeast(Duration.ZERO)
}

/** Everything a rule may look at. Rules only read this, so they can be tested without a phone. */
class Usage(
    val now: Instant,
    val zone: ZoneId,
    val settings: UserSettings,
    sessions: List<Session>,
    /** Patterns already recorded in the last day. */
    private val recentEvents: List<PatternEvent> = emptyList(),
    /** Asks Android only when a rule needs it, because it means reading hours of events. */
    val unlocksSince: (Instant) -> List<Instant> = { emptyList() },
) {
    private val trackedSince = sessions.firstOrNull()?.start

    /** Visits worth counting, oldest first. Under two seconds is a slip or an app passing by. */
    val opens = sessions.filter { it.isOpen || it.duration >= SHORTEST_OPEN }

    val localNow: ZonedDateTime = now.atZone(zone)
    val today: LocalDate = localNow.toLocalDate()
    val startOfToday: Instant = today.atStartOfDay(zone).toInstant()

    fun hasHistoryOf(days: Long) = trackedSince != null && trackedSince <= now.minus(days, ChronoUnit.DAYS)

    /** The user's normal: [count] for the current clock hour on each of the last 7 days, and the middle one. */
    fun usualForThisHour(count: (from: Instant, until: Instant) -> Int): Double =
        (1L..BASELINE_DAYS).map { daysAgo ->
            val hour = localNow.minusDays(daysAgo).truncatedTo(ChronoUnit.HOURS)
            count(hour.toInstant(), hour.plusHours(1).toInstant()).toDouble()
        }.median()

    fun lastDetected(patternCode: String, appId: String? = null): Instant? =
        recentEvents.filter { it.patternCode == patternCode && (appId == null || it.appId == appId) }
            .maxOfOrNull { it.occurredAt }

    fun timesDetectedToday(patternCode: String, appId: String): Int =
        recentEvents.count { it.patternCode == patternCode && it.appId == appId && it.occurredAt >= startOfToday }

    /**
     * Builds the event a rule reports. The same [episode] of the same app always gives the same ID, and an
     * ID is only stored once, so a rule can keep reporting an episode without repeating it.
     */
    fun detected(patternCode: String, appId: String, severity: Int, episode: Any, evidence: String) =
        event("$patternCode|$appId|$episode", patternCode, appId, severity, evidence)

    /** Like [detected], but once for all apps together. [appId] only says which app stood out. */
    fun detectedOnce(patternCode: String, appId: String, severity: Int, episode: Any, evidence: String) =
        event("$patternCode|$episode", patternCode, appId, severity, evidence)

    private fun event(key: String, patternCode: String, appId: String, severity: Int, evidence: String) = PatternEvent(
        id = UUID.nameUUIDFromBytes(key.toByteArray()).toString(),
        appId = appId,
        patternCode = patternCode,
        occurredAt = now,
        severity = severity,
        ruleVersion = RULE_VERSION,
        evidence = evidence,
    )

    companion object {
        const val BASELINE_DAYS = 7L
        private val SHORTEST_OPEN: Duration = Duration.ofSeconds(2)
    }
}

fun List<Double>.median(): Double {
    if (isEmpty()) return 0.0
    val sorted = sorted()
    val middle = size / 2
    return if (size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
}

fun Iterable<Duration>.total(): Duration = fold(Duration.ZERO, Duration::plus)
