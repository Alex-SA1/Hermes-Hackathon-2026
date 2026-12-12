package com.example.android_client.report

import com.example.android_client.patterns.PatternEvent
import com.example.android_client.reflection.CheckIn
import com.example.android_client.reflection.JournalEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Both days are included. */
data class Period(val from: LocalDate, val to: LocalDate) {
    init {
        require(from <= to) { "A period can't end before it starts" }
    }

    val days: Int get() = ChronoUnit.DAYS.between(from, to).toInt() + 1

    /** The same number of days, right before this one. */
    val previous: Period get() = Period(from.minusDays(days.toLong()), from.minusDays(1))

    operator fun contains(date: LocalDate) = date in from..to
}

enum class ReportSection(val label: String, val detail: String) {
    PATTERNS("Patterns and times of day", "Loops, late nights, after-hours work"),
    TRENDS("Trends", "Patterns over time"),
    CHECK_INS("Check-in answers", "Why, mood, who you were with"),
    JOURNAL("Journal excerpts", "Only entries you pick"),
}

enum class PartOfDay(val label: String, val hours: IntRange) {
    NIGHT("Night, 00 to 06", 0..5),
    MORNING("Morning, 06 to 12", 6..11),
    AFTERNOON("Afternoon, 12 to 18", 12..17),
    EVENING("Evening, 18 to 24", 18..23),
}

/** Everything the user has, private answers and notes included. Only [buildReport] decides what may leave. */
data class ReportSource(
    val events: List<PatternEvent>,
    val checkIns: List<CheckIn>,
    val journal: List<JournalEntry>,
    val appNames: Map<String, String>,
)

data class PatternSummary(val code: String, val count: Int, val countBefore: Int?, val apps: List<String>)
data class ContextSummary(val code: String, val count: Int, val patterns: Map<String, Int>)
data class NotableDay(val date: LocalDate, val patterns: Map<String, Int>, val answers: List<String>)

/** What the therapist gets. Severity is internal, so it isn't in here. */
data class TherapistReport(
    val period: Period,
    val sections: Set<ReportSection>,
    val total: Int,
    /** Null when we weren't watching for the whole period before, so a comparison would be unfair. */
    val totalBefore: Int?,
    val perDay: Map<LocalDate, Int>,
    val patterns: List<PatternSummary>,
    val times: Map<PartOfDay, Int>,
    val contexts: List<ContextSummary>,
    val moods: Map<String, Int>,
    val notableDays: List<NotableDay>,
    val journal: List<JournalEntry>,
)

private const val BUSIEST_DAYS = 3

/** Private answers and notes are dropped first, so nothing below can use them by accident. */
fun buildReport(
    source: ReportSource, period: Period, sections: Set<ReportSection>, journalIds: Set<String>, zone: ZoneId,
): TherapistReport {
    fun Instant.day() = atZone(zone).toLocalDate()
    val events = source.events.filter { it.occurredAt.day() in period }
    val sharedCheckIns = if (ReportSection.CHECK_INS !in sections) emptyList() else
        source.checkIns.filter { !it.isPrivate && it.occurredAt.day() in period }
    val before = eventsBefore(source.events, period, zone)
    val eventsById = events.associateBy { it.id }

    return TherapistReport(
        period = period,
        sections = sections,
        total = events.size,
        totalBefore = before?.size,
        perDay = events.countBy { it.occurredAt.day() },
        patterns = events.groupBy { it.patternCode }.map { (code, same) ->
            PatternSummary(code, same.size, before?.count { it.patternCode == code },
                same.countBy { source.appNames[it.appId] ?: "Unknown app" }.keys.toList())
        }.sortedByDescending { it.count },
        times = PartOfDay.entries.associateWith { part ->
            events.count { it.occurredAt.atZone(zone).hour in part.hours }
        },
        contexts = sharedCheckIns.filter { it.contextCode != null }.groupBy { it.contextCode!! }.map { (code, same) ->
            ContextSummary(code, same.size, same.mapNotNull { eventsById[it.patternEventId] }.countBy { it.patternCode })
        }.sortedByDescending { it.count },
        moods = sharedCheckIns.mapNotNull { it.moodCode }.countBy { it },
        notableDays = notableDays(events.groupBy { it.occurredAt.day() }, sharedCheckIns.groupBy { it.occurredAt.day() }),
        journal = if (ReportSection.JOURNAL !in sections) emptyList() else
            source.journal.filter { !it.isPrivate && it.id in journalIds && it.entryDate in period }
                .sortedBy { it.entryDate },
    )
}

private fun eventsBefore(events: List<PatternEvent>, period: Period, zone: ZoneId): List<PatternEvent>? {
    val previous = period.previous
    val firstDay = events.minOfOrNull { it.occurredAt }?.atZone(zone)?.toLocalDate() ?: return null
    if (firstDay > previous.from) return null
    return events.filter { it.occurredAt.atZone(zone).toLocalDate() in previous }
}

/** The busiest days, plus every day the user wrote something they're willing to share. Oldest first. */
private fun notableDays(
    events: Map<LocalDate, List<PatternEvent>>, checkIns: Map<LocalDate, List<CheckIn>>,
): List<NotableDay> {
    val answers = checkIns.mapValues { (_, day) -> day.sortedBy { it.occurredAt }.mapNotNull { it.answerText?.ifBlank { null } } }
        .filterValues { it.isNotEmpty() }
    val busiest = events.entries
        .sortedWith(compareByDescending<Map.Entry<LocalDate, List<PatternEvent>>> { it.value.size }.thenByDescending { it.key })
        .take(BUSIEST_DAYS).map { it.key }
    return (busiest + answers.keys).distinct().sorted().map { day ->
        NotableDay(day, events[day].orEmpty().countBy { it.patternCode }, answers[day].orEmpty())
    }
}

/** Most frequent first. */
private fun <T, K> Iterable<T>.countBy(key: (T) -> K): Map<K, Int> =
    groupingBy(key).eachCount().entries.sortedByDescending { it.value }.associate { it.key to it.value }
