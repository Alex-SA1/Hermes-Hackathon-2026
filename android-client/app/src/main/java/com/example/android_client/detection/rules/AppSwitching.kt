package com.example.android_client.detection.rules

import com.example.android_client.detection.Session
import com.example.android_client.detection.Usage
import com.example.android_client.detection.median
import com.example.android_client.patterns.PatternCodes
import com.example.android_client.patterns.PatternEvent
import java.time.Duration
import java.time.Instant

private val WINDOW: Duration = Duration.ofMinutes(5)
private const val MIN_SWITCHES = 8
private const val MIN_APPS = 3
private const val LONGEST_STAY_SECONDS = 30.0
private const val TIMES_USUAL = 1.5

/**
 * Jumping between risky apps without settling: 8 switches in 5 minutes across 3 apps, usually staying
 * 30 seconds or less, and 1.5 times what is normal for this user at this hour.
 *
 * The evidence is weak (Yeykelis 2014: switching every 19 s is common), so severity stays at 1.
 */
fun appSwitching(usage: Usage): List<PatternEvent> {
    if (!usage.hasHistoryOf(Usage.BASELINE_DAYS)) return emptyList()
    val risky = usage.opens.filter { it.isRisky }
    val since = maxOf(usage.now - WINDOW, usage.lastDetected(PatternCodes.APP_SWITCHING) ?: Instant.MIN)
    val recent = risky.filter { it.start >= since }

    val switches = recent.switches()
    val apps = recent.groupBy { it.appId }
    if (switches < MIN_SWITCHES || apps.size < MIN_APPS) return emptyList()
    if (recent.map { it.duration.seconds.toDouble() }.median() > LONGEST_STAY_SECONDS) return emptyList()
    val usual = usage.usualForThisHour { from, until -> risky.filter { it.start >= from && it.start < until }.busiestWindow() }
    if (switches < TIMES_USUAL * usual) return emptyList()

    return listOf(usage.detected(PatternCodes.APP_SWITCHING, apps.maxBy { it.value.size }.key, severity = 1,
        episode = recent.last().start,
        evidence = """{"switches":$switches,"apps":${apps.size},"windowMinutes":${WINDOW.toMinutes()}}"""))
}

private fun List<Session>.switches() = zipWithNext().count { (a, b) -> a.appId != b.appId }

private fun List<Session>.busiestWindow() =
    maxOfOrNull { first -> filter { it.start >= first.start && it.start < first.start + WINDOW }.switches() } ?: 0
