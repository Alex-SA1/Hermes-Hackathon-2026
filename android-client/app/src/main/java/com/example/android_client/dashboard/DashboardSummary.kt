package com.example.android_client.dashboard

import com.example.android_client.apps.ClassifiedApp
import com.example.android_client.apps.RiskLevel
import com.example.android_client.detection.AppSession
import com.example.android_client.patterns.PatternCodes
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.reflection.CheckIn
import com.example.android_client.settings.UserSettings
import java.time.DayOfWeek
import java.time.Instant
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class TrendDay(val date: LocalDate, val patterns: Int)
data class RecordStat(val label: String, val value: Int, val whenLabel: String)
data class HighRiskTrend(val appName: String, val dailyMinutes: List<Int>) {
    val previousWeekMinutes: Int get() = dailyMinutes.take(7).sum()
    val recentWeekMinutes: Int get() = dailyMinutes.takeLast(7).sum()
}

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
    val trend = (0L..13L).map { offset ->
        val date = recentStart.plusDays(offset)
        TrendDay(date, events.count { it.occurredAt.date() == date })
    }
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val previousStart = weekStart.minusWeeks(1)
    val thisWeek = events.count { it.occurredAt.date() in weekStart..today }
    val previousWeek = events.count { it.occurredAt.date() in previousStart..weekStart.minusDays(1) }
    val sevenDayStart = today.minusDays(6)
    val recentActions = actions.filter { it.occurredAt.date() in sevenDayStart..today }
    val swaps = recentActions.filter { it.type == ProgressActionType.HABIT_SWAP }
    val reclaimed = swaps.sumOf { it.minutes ?: 0 }
    val peakHours = events.filter { it.occurredAt.date() in recentStart..today }
        .groupingBy { it.occurredAt.atZone(zone).hour }.eachCount().entries
        .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenBy { it.key })
        .take(3).map { it.key to it.value }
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
    return DashboardSummary(reclaimed, resisted.count { it.occurredAt.date() in sevenDayStart..today }, swaps.size,
        settings.goalSessionMinutes?.let { reclaimed / it }, trend, peakHours, thisWeek, previousWeek,
        records, badges, highRiskTrends)
}

private fun swapsFrom(actions: List<ProgressAction>) =
    actions.filter { it.type == ProgressActionType.HABIT_SWAP }.map { it.occurredAt }
