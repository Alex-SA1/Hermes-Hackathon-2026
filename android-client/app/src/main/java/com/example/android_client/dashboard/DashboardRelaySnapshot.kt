package com.example.android_client.dashboard

import com.example.android_client.core.AccountData
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A small, read-only view for the user's approved browsers; it contains no notes or raw visits. */
object DashboardRelaySnapshot {
    suspend fun from(account: AccountData, now: Instant = Instant.now(),
                     zone: ZoneId = ZoneId.systemDefault()): JSONObject {
        val events = account.patternEvents.observeBetween(Instant.EPOCH,
            Instant.parse("9999-12-31T23:59:59Z")).first()
        val actions = account.progressActions.observeAll().first()
        val checkIns = account.checkIns.observeAll().first()
        val settings = account.settings.observe().first()
        val today = LocalDate.ofInstant(now, zone)
        val summary = summarizeDashboard(events, actions, checkIns, settings, today, zone)
        val badges = summary.badges.filter { it.unlocked }
            .sortedByDescending { it.earnedAt }.take(3)
        val recentSwaps = actions.filter { it.type == ProgressActionType.HABIT_SWAP }
            .sortedByDescending { it.occurredAt }.take(2)
        return JSONObject()
            .put("reclaimedMinutes", summary.reclaimedMinutes)
            .put("urgesResisted", summary.urgesResisted)
            .put("swaps", summary.swaps)
            .put("goalActivity", settings.goalActivity?.take(240) ?: JSONObject.NULL)
            .put("goalSessionMinutes", settings.goalSessionMinutes ?: JSONObject.NULL)
            .put("goalEquivalent", summary.goalEquivalent ?: JSONObject.NULL)
            .put("trend", JSONArray().apply { summary.trend.forEach { day ->
                put(JSONObject().put("date", day.date.toString()).put("patterns", day.patterns))
            } })
            .put("peakHours", JSONArray().apply { summary.peakHours.forEach { (hour, count) ->
                put(JSONObject().put("hour", hour).put("patterns", count))
            } })
            .put("currentWeekPatterns", summary.currentWeekPatterns)
            .put("previousWeekPatterns", summary.previousWeekPatterns)
            .put("unlockedBadgeCount", summary.badges.count { it.unlocked })
            .put("badgeCount", summary.badges.size)
            .put("badgeHighlights", JSONArray().apply { badges.forEach { progress ->
                put(JSONObject().put("id", progress.badge.name)
                    .put("title", progress.badge.title).put("symbol", progress.badge.symbol)
                    .put("kind", progress.badge.kind.name)
                    .put("earnedAt", progress.earnedAt.toString()))
            } })
            .put("badges", JSONArray().apply { summary.badges.forEach { progress ->
                put(JSONObject().put("id", progress.badge.name)
                    .put("title", progress.badge.title).put("symbol", progress.badge.symbol)
                    .put("kind", progress.badge.kind.name)
                    .put("target", progress.badge.target).put("count", progress.count)
                    .put("description", progress.badge.description)
                    .put("meaning", progress.badge.meaning)
                    .put("earnedAt", progress.earnedAt?.toString() ?: JSONObject.NULL))
            } })
            .put("recentSwaps", JSONArray().apply { recentSwaps.forEach { action ->
                put(JSONObject().put("activity", action.activity?.take(240))
                    .put("minutes", action.minutes)
                    .put("date", LocalDate.ofInstant(action.occurredAt, zone).toString()))
            } })
    }
}
