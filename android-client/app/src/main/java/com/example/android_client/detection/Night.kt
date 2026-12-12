package com.example.android_client.detection

import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime

private val MORNING: LocalTime = LocalTime.of(6, 0)
val WIND_DOWN: Duration = Duration.ofHours(1)

/** One night: from bedtime to the next 06:00. */
class Night(bedtime: ZonedDateTime) {
    val start: Instant = bedtime.toInstant()
    val end: Instant = bedtime.with(MORNING).let { if (it > bedtime) it else it.plusDays(1) }.toInstant()
    val windDownStart: Instant = start - WIND_DOWN
}

/** The night we are in, or null during the day or when no bedtime is set. */
fun Usage.currentNight(): Night? = nights().find { now >= it.start && now < it.end }

/** The night that starts within the next hour, if any. */
fun Usage.nightAboutToStart(): Night? = nights().find { now >= it.windDownStart && now < it.start }

/** A bedtime after midnight belongs to tomorrow's date, and at 02:00 last evening's still counts. */
private fun Usage.nights(): List<Night> {
    val bedtime = settings.bedtime ?: return emptyList()
    return (-1L..1L).map { Night(today.plusDays(it).atTime(bedtime).atZone(zone)) }
}
