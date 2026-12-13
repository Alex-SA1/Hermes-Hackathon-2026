package com.example.android_client.dashboard

import com.example.android_client.apps.AppCategories
import com.example.android_client.apps.AppPlatform
import com.example.android_client.apps.ClassifiedApp
import com.example.android_client.apps.RiskLevel
import com.example.android_client.apps.TrackedApp
import com.example.android_client.detection.AppSession
import com.example.android_client.patterns.PatternCodes
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.reflection.CheckIn
import com.example.android_client.settings.UserSettings
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class TrendDay(val date: LocalDate, val patterns: Int)
data class RecordStat(val label: String, val value: Int, val whenLabel: String)
data class HighRiskTrend(val appName: String, val dailyMinutes: List<Int>) {
    val previousWeekMinutes: Int get() = dailyMinutes.take(7).sum()
    val recentWeekMinutes: Int get() = dailyMinutes.takeLast(7).sum()
}

enum class WatchRiskBadge(val label: String) {
    HIGH("High"),
    MONEY("Money"),
    WORK("Work"),
    MEDIUM("Medium"),
    SAFE("Safe"),
}

data class WatchedAppInsight(
    val app: TrackedApp,
    val patternSummary: String,
    val riskBadge: WatchRiskBadge,
    val eventCount: Int,
)

data class SwapSuggestion(
    val title: String,
    val minutes: Int,
)

data class DashboardSummary(
    val reclaimedMinutes: Int,
    val urgesResisted: Int,
    val swaps: Int,
    val goalEquivalent: Int?,
    val trend: List<TrendDay>,
    val peakHours: List<Pair<Int, Int>>,
    val currentWeekPatterns: Int,
    val previousWeekPatterns: Int,
    val records: List<RecordStat>,
    val badges: List<BadgeProgress>,
    val highRiskTrends: List<HighRiskTrend>,
    val trickyHeatmap: List<List<Int>> = List(7) { List(8) { 0 } },
    val trickyHoursSummary: String? = null,
    val appsToWatch: List<WatchedAppInsight> = emptyList(),
    val tonightSwaps: List<SwapSuggestion> = emptyList(),
    val calmNightStreak: Int = 0,
    val weekStart: LocalDate = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
    val weekEnd: LocalDate = weekStart.plusDays(6),
)

enum class BadgeKind { BOUNCE, REFLECTION }

enum class BadgeId(val title: String, val symbol: String, val kind: BadgeKind, val target: Int,
                   val description: String, val meaning: String) {
    FIRST_STEP("A New Route", "✦", BadgeKind.BOUNCE, 1,
        "Log your first activity instead of scrolling.", "A different choice is a start worth noticing."),
    SWAP_GARDENER("Swap Gardener", "✿", BadgeKind.BOUNCE, 5,
        "Log five activities you chose instead.", "Small swaps make room for what matters to you."),
    QUIET_NO("A Quiet No", "◕", BadgeKind.BOUNCE, 1,
        "Record a moment when you chose to pause.", "You noticed an urge and made your own choice."),
    TEN_NOS("Ten Tiny No's", "★", BadgeKind.BOUNCE, 10,
        "Record ten urges you resisted.", "Each choice counts; perfection is not the goal."),
    BOOMERANG("The Boomerang", "↶", BadgeKind.BOUNCE, 1,
        "Leave a detected check-and-close loop.", "You came back to the app, then chose to leave again."),
    HONEST_MOMENT("The Open Book", "▤", BadgeKind.BOUNCE, 5,
        "Make five check-ins about how things felt.", "Naming a pattern can help you understand it."),
    LOOP_SPOTTER("Loop Spotter", "◎", BadgeKind.REFLECTION, 5,
        "Notice five check-and-close patterns.", "Repeated checking may be a cue to ask what you needed."),
    NIGHT_LIGHT("The Night Light", "☾", BadgeKind.REFLECTION, 3,
        "Notice three late-night patterns.", "Late-night moments deserve curiosity, not blame."),
    AFTER_HOURS("The Last Email", "✉", BadgeKind.REFLECTION, 3,
        "Notice three after-hours work patterns.", "Work can spill into rest; noticing is the first step."),
}

data class BadgeProgress(val badge: BadgeId, val count: Int, val earnedAt: Instant?) {
    val unlocked get() = earnedAt != null
}

/** All counts come from recorded events and deliberate actions; no absence of events implies a calm day. */
fun summarizeDashboard(
    events: List<PatternEvent>, actions: List<ProgressAction>, checkIns: List<CheckIn>,
    settings: UserSettings, today: LocalDate, zone: ZoneId,
    sessions: List<AppSession> = emptyList(), apps: List<ClassifiedApp> = emptyList(),
): DashboardSummary {
    fun Instant.date() = atZone(zone).toLocalDate()
    val recentStart = today.minusDays(13)
    val recentEvents = events.filter { it.occurredAt.date() in recentStart..today }
    val trend = (0L..13L).map { offset ->
        val date = recentStart.plusDays(offset)
        TrendDay(date, recentEvents.count { it.occurredAt.date() == date })
    }
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekEnd = weekStart.plusDays(6)
    val previousStart = weekStart.minusWeeks(1)
    val previousEnd = weekStart.minusDays(1)
    val weekEvents = events.filter { it.occurredAt.date() in weekStart..weekEnd }
    val thisWeek = weekEvents.size
    val previousWeek = events.count { it.occurredAt.date() in previousStart..previousEnd }
    val weekActions = actions.filter { it.occurredAt.date() in weekStart..weekEnd }
    val swaps = weekActions.filter { it.type == ProgressActionType.HABIT_SWAP }
    val reclaimed = swaps.sumOf { it.minutes ?: 0 }
    val peakHours = weekEvents
        .groupingBy { it.occurredAt.atZone(zone).hour }.eachCount().entries
        .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenBy { it.key })
        .take(3).map { it.key to it.value }
    val trickyHeatmap = buildHeatmap(weekEvents, zone)
    val trickyHoursSummary = summarizeTrickyHours(trickyHeatmap)
    val appsToWatch = buildAppsToWatch(weekEvents, apps, zone)
    val tonightSwaps = buildTonightSwaps(settings, actions)
    val dailyResisted = actions.filter { it.type == ProgressActionType.URGE_RESISTED }
        .groupingBy { it.occurredAt.date() }.eachCount()
    val weeklySwaps = actions.filter { it.type == ProgressActionType.HABIT_SWAP }
        .groupingBy { it.occurredAt.date().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }.eachCount()
    val records = buildList {
        dailyResisted.maxByOrNull { it.value }?.let { add(RecordStat("Most urges resisted in a day", it.value, it.key.toString())) }
        weeklySwaps.maxByOrNull { it.value }?.let { add(RecordStat("Most swaps in a week", it.value, "Week of ${it.key}")) }
        events.groupingBy { it.occurredAt.date() }.eachCount().maxByOrNull { it.value }?.let {
            add(RecordStat("Most patterns noticed in a day", it.value, it.key.toString()))
        }
    }
    val eventById = events.associateBy { it.id }
    val resisted = actions.filter { it.type == ProgressActionType.URGE_RESISTED }
    fun earned(instants: List<Instant>, target: Int) = instants.sorted().getOrNull(target - 1)
    val badgeInstants = mapOf(
        BadgeId.FIRST_STEP to swapsFrom(actions),
        BadgeId.SWAP_GARDENER to swapsFrom(actions),
        BadgeId.QUIET_NO to resisted.map { it.occurredAt },
        BadgeId.TEN_NOS to resisted.map { it.occurredAt },
        BadgeId.BOOMERANG to resisted.filter { eventById[it.patternEventId]?.patternCode == PatternCodes.CHECK_AND_CLOSE }.map { it.occurredAt },
        BadgeId.HONEST_MOMENT to checkIns.map { it.occurredAt },
        BadgeId.LOOP_SPOTTER to events.filter { it.patternCode == PatternCodes.CHECK_AND_CLOSE }.map { it.occurredAt },
        BadgeId.NIGHT_LIGHT to events.filter { it.patternCode == PatternCodes.LATE_NIGHT }.map { it.occurredAt },
        BadgeId.AFTER_HOURS to events.filter { it.patternCode == PatternCodes.WORK_AFTER_HOURS }.map { it.occurredAt },
    )
    val badges = BadgeId.entries.map { badge ->
        val instants = badgeInstants.getValue(badge)
        BadgeProgress(badge, instants.size.coerceAtMost(badge.target), earned(instants, badge.target))
    }
    val highRiskTrends = apps.filter { it.appClass?.riskLevel == RiskLevel.HIGH }.map { app ->
        val appSessions = sessions.filter { it.appId == app.app.id }
        HighRiskTrend(app.app.displayName, trend.map { day ->
            val start = day.date.atStartOfDay(zone).toInstant()
            val end = day.date.plusDays(1).atStartOfDay(zone).toInstant()
            appSessions.sumOf { session ->
                val overlapStart = maxOf(start, session.startedAt)
                val overlapEnd = minOf(end, session.endedAt)
                if (overlapEnd > overlapStart) Duration.between(overlapStart, overlapEnd).toMinutes().toInt() else 0
            }
        })
    }.filter { it.dailyMinutes.any { minutes -> minutes > 0 } }
        .sortedByDescending { it.dailyMinutes.sum() }.take(3)
    return DashboardSummary(
        reclaimedMinutes = reclaimed,
        urgesResisted = resisted.count { it.occurredAt.date() in weekStart..weekEnd },
        swaps = swaps.size,
        goalEquivalent = settings.goalSessionMinutes?.let { reclaimed / it },
        trend = trend,
        peakHours = peakHours,
        currentWeekPatterns = thisWeek,
        previousWeekPatterns = previousWeek,
        records = records,
        badges = badges,
        highRiskTrends = highRiskTrends,
        trickyHeatmap = trickyHeatmap,
        trickyHoursSummary = trickyHoursSummary,
        appsToWatch = appsToWatch,
        tonightSwaps = tonightSwaps,
        calmNightStreak = calmNightStreak(recentEvents, today, zone),
        weekStart = weekStart,
        weekEnd = weekEnd,
    )
}

/** Consecutive nights (most recent first, capped to the tracked window) with no late-night pattern. */
private fun calmNightStreak(recentEvents: List<PatternEvent>, today: LocalDate, zone: ZoneId): Int {
    val lateNightDates = recentEvents.filter { it.patternCode == PatternCodes.LATE_NIGHT }
        .map { it.occurredAt.atZone(zone).toLocalDate() }.toSet()
    var streak = 0
    var day = today
    while (day !in lateNightDates && streak < TRACKED_WINDOW_DAYS) {
        streak++
        day = day.minusDays(1)
    }
    return streak
}

private const val TRACKED_WINDOW_DAYS = 14

private fun buildHeatmap(events: List<PatternEvent>, zone: ZoneId): List<List<Int>> {
    val grid = Array(7) { IntArray(8) }
    for (event in events) {
        val local = event.occurredAt.atZone(zone)
        val dayIndex = local.dayOfWeek.value - 1
        val bucketIndex = local.hour / 3
        grid[dayIndex][bucketIndex]++
    }
    return grid.map { it.toList() }
}

private fun summarizeTrickyHours(heatmap: List<List<Int>>): String? {
    val bucketTotals = (0 until 8).map { bucket -> heatmap.sumOf { row -> row[bucket] } }
    val maxTotal = bucketTotals.maxOrNull() ?: 0
    if (maxTotal == 0) return null
    val peakBucket = bucketTotals.indexOfFirst { it == maxTotal }
    val startHour = peakBucket * 3
    val endHour = (startHour + 3) % 24
    return "Most patterns happen between ${"%02d".format(startHour)}:00 and ${"%02d".format(endHour)}:00."
}

private fun buildAppsToWatch(
    recentEvents: List<PatternEvent>,
    apps: List<ClassifiedApp>,
    zone: ZoneId,
): List<WatchedAppInsight> {
    if (recentEvents.isEmpty()) return emptyList()
    val appsById = apps.associateBy { it.app.id }
    return recentEvents
        .groupBy { it.appId }
        .entries
        .sortedByDescending { it.value.size }
        .take(4)
        .map { (appId, appEvents) ->
            val classified = appsById[appId]
            val trackedApp = classified?.app ?: TrackedApp(
                id = appId,
                platform = AppPlatform.ANDROID,
                externalAppId = appId.substringAfter(':'),
                displayName = appId.substringAfter(':'),
            )
            val dominantCode = appEvents.groupingBy { it.patternCode }.eachCount().maxBy { it.value }.key
            val uniqueDays = appEvents.map { it.occurredAt.atZone(zone).toLocalDate() }.distinct().size
            WatchedAppInsight(
                app = trackedApp,
                patternSummary = formatPatternInsight(dominantCode, appEvents.size, uniqueDays),
                riskBadge = riskBadgeFor(classified),
                eventCount = appEvents.size,
            )
        }
}

private fun formatPatternInsight(code: String, count: Int, days: Int): String {
    val dayWord = if (days == 1) "day" else "days"
    val nightWord = if (days == 1) "night" else "nights"
    val timeWord = if (count == 1) "time" else "times"
    return when (code) {
        PatternCodes.CHECK_AND_CLOSE -> "Check-and-close · $count $timeWord"
        PatternCodes.LATE_NIGHT -> "Late night · $days $nightWord"
        PatternCodes.LONG_SCROLL -> "Long scroll · $count $timeWord"
        PatternCodes.WAKE_UP_CHECK -> "Wake-up check · $days $dayWord"
        PatternCodes.WORK_AFTER_HOURS -> "After work hours · $days $dayWord"
        PatternCodes.MONEY_APP -> "Money check · $count $timeWord"
        PatternCodes.APP_SWITCHING -> "Fast switching · $count $timeWord"
        PatternCodes.LONG_BROWSE -> "Long browser visit · $count $timeWord"
        PatternCodes.BROWSER_SWITCHING -> "Fast site switching · $count $timeWord"
        else -> "$count $timeWord across $days $dayWord"
    }
}

private fun riskBadgeFor(classified: ClassifiedApp?): WatchRiskBadge {
    val appClass = classified?.appClass
    return when {
        appClass?.riskLevel == RiskLevel.MONEY || appClass?.categoryCode == AppCategories.MONEY -> WatchRiskBadge.MONEY
        appClass?.riskLevel == RiskLevel.WORK || appClass?.categoryCode == AppCategories.WORK -> WatchRiskBadge.WORK
        appClass?.riskLevel == RiskLevel.HIGH -> WatchRiskBadge.HIGH
        appClass?.riskLevel == RiskLevel.MEDIUM -> WatchRiskBadge.MEDIUM
        else -> WatchRiskBadge.SAFE
    }
}

private val CURATED_SWAP_NAMES = setOf(
    "guitar", "guitar practice", "play guitar", "reading", "read 10 pages",
    "exercise", "drawing", "cooking", "board game", "walk", "short walk",
    "walk around the block", "stretch", "drink water & stretch", "call someone",
    "study", "meditation",
)

private fun buildTonightSwaps(settings: UserSettings, actions: List<ProgressAction>): List<SwapSuggestion> {
    val suggestions = mutableListOf<SwapSuggestion>()
    val seen = mutableSetOf<String>()
    fun addUnique(title: String, minutes: Int) {
        val clean = title.trim()
        if (clean.isNotEmpty() && seen.add(clean.lowercase())) {
            suggestions.add(SwapSuggestion(clean, minutes.coerceIn(5, 120)))
        }
    }

    settings.goalActivity?.trim()?.takeIf { it.lowercase() in CURATED_SWAP_NAMES }?.let { goal ->
        addUnique(goal, settings.goalSessionMinutes ?: 20)
    }

    actions.filter {
        it.type == ProgressActionType.HABIT_SWAP &&
            !it.activity.isNullOrBlank() &&
            it.activity.trim().lowercase() in CURATED_SWAP_NAMES
    }
        .groupBy { it.activity!!.trim().lowercase() }
        .values
        .sortedByDescending { it.size }
        .forEach { group ->
            val sample = group.first()
            val avgMinutes = group.mapNotNull { it.minutes }.average().takeIf { !it.isNaN() }?.toInt() ?: 15
            addUnique(sample.activity!!, avgMinutes)
        }

    val defaults = listOf(
        SwapSuggestion("Read 10 pages", 15),
        SwapSuggestion("Short walk", 15),
        SwapSuggestion("Stretch", 10),
    )
    for (fallback in defaults) {
        if (suggestions.size >= 3) break
        addUnique(fallback.title, fallback.minutes)
    }
    return suggestions.take(3)
}

private fun swapsFrom(actions: List<ProgressAction>) =
    actions.filter { it.type == ProgressActionType.HABIT_SWAP }.map { it.occurredAt }
