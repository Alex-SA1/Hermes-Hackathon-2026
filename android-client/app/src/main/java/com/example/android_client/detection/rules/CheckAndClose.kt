package com.example.android_client.detection.rules

import com.example.android_client.detection.Usage
import com.example.android_client.patterns.PatternCodes
import com.example.android_client.patterns.PatternEvent
import java.time.Duration
import java.time.Instant

private val CHECK: Duration = Duration.ofSeconds(30)
private val WINDOW: Duration = Duration.ofMinutes(30)
private const val MIN_CHECKS = 5
private const val TIMES_USUAL = 2

/**
 * Opening the same app again and again, only for a moment: 5 checks under 30 seconds in half an hour,
 * and at least twice what is normal for this user at this hour.
 *
 * Oulasvirta 2012: checks last under 30 s. Hartanto 2023: checking often predicts cognitive failures.
 * Five in thirty minutes is our own choice.
 */
fun checkAndClose(usage: Usage): List<PatternEvent> {
    if (!usage.hasHistoryOf(Usage.BASELINE_DAYS)) return emptyList()
    val checks = usage.opens.filter { it.isRisky && !it.isOpen && it.duration < CHECK }

    return checks.groupBy { it.appId }.mapNotNull { (appId, ofApp) ->
        // Each check counts once: after a detection it takes five new ones.
        val since = maxOf(usage.now - WINDOW, usage.lastDetected(PatternCodes.CHECK_AND_CLOSE, appId) ?: Instant.MIN)
        val count = ofApp.count { it.start >= since }
        val usual = usage.usualForThisHour { from, until -> ofApp.count { it.start >= from && it.start < until } }
        if (count < MIN_CHECKS || count < TIMES_USUAL * usual) return@mapNotNull null

        val severity = (1 + usage.timesDetectedToday(PatternCodes.CHECK_AND_CLOSE, appId)).coerceAtMost(3)
        usage.detected(PatternCodes.CHECK_AND_CLOSE, appId, severity, episode = ofApp.last().start,
            evidence = """{"opens":$count,"windowMinutes":${WINDOW.toMinutes()}}""")
    }
}
