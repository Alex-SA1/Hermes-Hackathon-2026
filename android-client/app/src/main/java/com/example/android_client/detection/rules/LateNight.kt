package com.example.android_client.detection.rules

import com.example.android_client.detection.Session
import com.example.android_client.detection.Usage
import com.example.android_client.detection.currentNight
import com.example.android_client.detection.nightAboutToStart
import com.example.android_client.detection.total
import com.example.android_client.patterns.PatternCodes
import com.example.android_client.patterns.PatternEvent
import java.time.Duration
import java.time.Instant

private val ENOUGH: Duration = Duration.ofMinutes(10)
private val GLANCE: Duration = Duration.ofSeconds(30)
private const val MIN_OPENS = 3

/**
 * After bedtime: 10 minutes or 3 opens. In the hour before it: a gentler nudge after 10 minutes.
 * Once per night each. Clocks, calls, music and meditation are safe apps, so they never count.
 *
 * Hjetland 2025: each hour of screens in bed, insomnia OR 1.59. Zhong 2025: screens in the hour
 * before bed go with poorer sleep (PR 1.33).
 */
fun lateNight(usage: Usage): List<PatternEvent> {
    usage.currentNight()?.let { night ->
        val visits = usage.riskyVisitsSince(night.start)
        val time = visits.timeSince(night.start, usage)
        if (time < ENOUGH && visits.count { it.start >= night.start } < MIN_OPENS) return emptyList()
        return listOf(usage.lateNightEvent(visits, night.start, severity = 2, beforeBedtime = false))
    }
    usage.nightAboutToStart()?.let { night ->
        val visits = usage.riskyVisitsSince(night.windDownStart)
        if (visits.timeSince(night.windDownStart, usage) < ENOUGH) return emptyList()
        return listOf(usage.lateNightEvent(visits, night.windDownStart, severity = 1, beforeBedtime = true))
    }
    return emptyList()
}

private fun Usage.riskyVisitsSince(from: Instant) =
    opens.filter { it.isRisky && it.end > from && it.duration >= GLANCE }

private fun List<Session>.timeSince(from: Instant, usage: Usage) = map { it.timeWithin(from, usage.now) }.total()

/** Named after the app that took the most time. The ID leaves the app out, so a night is reported once. */
private fun Usage.lateNightEvent(visits: List<Session>, from: Instant, severity: Int, beforeBedtime: Boolean): PatternEvent {
    val appId = visits.groupBy { it.appId }.maxBy { (_, ofApp) -> ofApp.timeSince(from, this) }.key
    val minutes = visits.timeSince(from, this).toMinutes()
    return detectedOnce(PatternCodes.LATE_NIGHT, appId, severity, episode = from,
        evidence = """{"minutes":$minutes,"opens":${visits.size},"beforeBedtime":$beforeBedtime}""")
}
