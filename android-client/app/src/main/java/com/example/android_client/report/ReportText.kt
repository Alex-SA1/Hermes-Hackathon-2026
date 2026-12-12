package com.example.android_client.report

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The report as a list of things to draw, top to bottom. Deciding what it says is separate from drawing it. */
sealed interface ReportLine {
    data class Title(val text: String) : ReportLine
    data class Heading(val text: String) : ReportLine
    data class Body(val text: String) : ReportLine
    data class Note(val text: String) : ReportLine
    data class Bar(val label: String, val count: Int, val longest: Int) : ReportLine
}

/** Longer periods are drawn per week, so the chart stays readable. */
private const val MOST_DAILY_BARS = 14

internal fun LocalDate.readable(): String = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
internal fun Period.readable() = if (days == 1) from.readable() else "${from.readable()} to ${to.readable()}"

fun TherapistReport.lines(): List<ReportLine> = buildList {
    add(ReportLine.Title("Phone use summary"))
    add(ReportLine.Body(period.readable()))
    add(ReportLine.Body(summary()))
    add(ReportLine.Note("ClemenTime notices patterns in how apps are used on this phone. It's a starting point for a talk, not a diagnosis."))
    if (ReportSection.PATTERNS in sections && total > 0) {
        addPatterns(this@lines)
        add(ReportLine.Heading("Times of day"))
        addBars(times.map { (part, count) -> part.label to count })
    }
    if (ReportSection.TRENDS in sections && total > 0) addTrend(this@lines)
    if (ReportSection.CHECK_INS in sections) addCheckIns(this@lines)
    if (notableDays.isNotEmpty() && ReportSection.PATTERNS in sections) addNotableDays(notableDays)
    if (journal.isNotEmpty()) {
        add(ReportLine.Heading("From the journal"))
        journal.forEach {
            add(ReportLine.Note(listOfNotNull(it.entryDate.readable(), it.title).joinToString(" · ")))
            add(ReportLine.Body(it.body))
        }
    }
}

private fun TherapistReport.summary(): String {
    val now = "${times(total, "pattern")} noticed in ${times(period.days, "day")}"
    if (ReportSection.TRENDS !in sections) return "$now."
    return if (totalBefore == null) "$now. There isn't enough earlier history to compare with."
    else "$now, compared with $totalBefore in the ${times(period.days, "day")} before."
}

private fun MutableList<ReportLine>.addPatterns(report: TherapistReport) {
    add(ReportLine.Heading("Patterns"))
    report.patterns.forEach { pattern ->
        val wording = wordingOf(pattern.code)
        val before = pattern.countBefore?.takeIf { ReportSection.TRENDS in report.sections }
            ?.let { " (before: $it)" }.orEmpty()
        add(ReportLine.Body("${wording.name}: ${pattern.count}$before. ${pattern.apps.joinToString()}"))
        if (wording.meaning.isNotEmpty()) add(ReportLine.Note(wording.meaning))
    }
}

private fun MutableList<ReportLine>.addTrend(report: TherapistReport) {
    val daily = report.period.days <= MOST_DAILY_BARS
    add(ReportLine.Heading(if (daily) "Patterns per day" else "Patterns per week"))
    addBars(report.trend(if (daily) 1 else 7))
}

private fun TherapistReport.trend(step: Int): List<Pair<String, Int>> =
    generateSequence(period.from) { it.plusDays(step.toLong()) }.takeWhile { it <= period.to }.map { start ->
        val label = if (step == 1) start.readable() else "From ${start.readable()}"
        label to (0L until step).sumOf { perDay[start.plusDays(it)] ?: 0 }
    }.toList()

private fun MutableList<ReportLine>.addCheckIns(report: TherapistReport) {
    if (report.contexts.isEmpty() && report.moods.isEmpty()) return
    add(ReportLine.Heading("What was going on"))
    report.contexts.forEach { context ->
        val linked = if (ReportSection.PATTERNS in report.sections) context.patterns.named() else ""
        add(ReportLine.Body("${contextName(context.code)}: ${context.count}" + if (linked.isEmpty()) "" else ". $linked"))
    }
    if (report.moods.isNotEmpty()) {
        add(ReportLine.Body("Mood: " + report.moods.entries.joinToString { (mood, count) -> "${readable(mood)} $count" }))
    }
}

private fun MutableList<ReportLine>.addNotableDays(days: List<NotableDay>) {
    add(ReportLine.Heading("Notable days"))
    days.forEach { day ->
        add(ReportLine.Body(listOf(day.date.readable(), day.patterns.named()).filter { it.isNotEmpty() }.joinToString(": ")))
        day.answers.forEach { add(ReportLine.Note("“$it”")) }
    }
}

private fun MutableList<ReportLine>.addBars(bars: List<Pair<String, Int>>) {
    val longest = bars.maxOfOrNull { it.second } ?: return
    bars.forEach { (label, count) -> add(ReportLine.Bar(label, count, longest)) }
}

private fun Map<String, Int>.named() = entries.joinToString { (code, count) -> "${wordingOf(code).name} $count" }
private fun times(count: Int, word: String) = if (count == 1) "1 $word" else "$count ${word}s"
