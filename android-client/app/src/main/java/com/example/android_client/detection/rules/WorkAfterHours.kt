package com.example.android_client.detection.rules

import com.example.android_client.apps.AppCategories
import com.example.android_client.apps.RiskLevel
import com.example.android_client.detection.Usage
import com.example.android_client.detection.nightAboutToStart
import com.example.android_client.patterns.PatternCodes
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.settings.WorkSchedule
import java.time.Duration
import java.time.Instant

private const val MIN_SESSIONS = 3
private val MIN_SPREAD: Duration = Duration.ofMinutes(60)
private val WRAP_UP: Duration = Duration.ofMinutes(25)

/**
 * Work that keeps coming back in free time: 3 separate visits to work apps spread over an hour, or any in
 * the hour before bedtime. Wrapping up for up to 25 minutes right after work is fine. Once per day.
 *
 * Kühner 2023: after-hours work goes with less detachment (ρ = −0.38). Chen & Karahanna 2018: short
 * sessions that close a task help.
 */
fun workAfterHours(usage: Usage): List<PatternEvent> {
    val work = usage.settings.work ?: return emptyList()
    val freeSince = usage.freeTimeSince(work) ?: return emptyList()
    val visits = usage.opens.filter { (it.risk == RiskLevel.WORK || it.category == AppCategories.WORK) && it.isRisky && it.start >= freeSince }
    if (visits.isEmpty()) return emptyList()

    val keepsComingBack = visits.size >= MIN_SESSIONS &&
        Duration.between(visits.first().start, visits.last().start) >= MIN_SPREAD
    val windDownStart = usage.nightAboutToStart()?.windDownStart
    val beforeBedtime = windDownStart != null && visits.any { visit ->
        val isWrapUp = visit.duration <= WRAP_UP && visit.start <= freeSince + WRAP_UP && visits.size == 1
        visit.end > windDownStart && !isWrapUp
    }
    if (!keepsComingBack && !beforeBedtime) return emptyList()

    return listOf(usage.detectedOnce(PatternCodes.WORK_AFTER_HOURS, visits.last().appId, severity = 1,
        episode = usage.today,
        evidence = """{"sessions":${visits.size},"beforeBedtime":$beforeBedtime}"""))
}

/** When today's free time began: the last shift's end, or midnight. Null during work. */
private fun Usage.freeTimeSince(work: WorkSchedule): Instant? {
    val shifts = listOf(today.minusDays(1), today).filter { it.dayOfWeek in work.days }.map { day ->
        val start = day.atTime(work.start).atZone(zone)
        val end = day.atTime(work.end).atZone(zone)
        // A night shift ends the next day.
        start.toInstant() to (if (end > start) end else end.plusDays(1)).toInstant()
    }
    if (shifts.any { (start, end) -> now >= start && now < end }) return null
    return shifts.map { (_, end) -> end }.filter { it <= now && it > startOfToday }.maxOrNull() ?: startOfToday
}
