package com.example.android_client.detection.rules

import com.example.android_client.apps.AppCategories
import com.example.android_client.apps.RiskLevel
import com.example.android_client.detection.Session
import com.example.android_client.detection.Usage
import com.example.android_client.detection.currentNight
import com.example.android_client.patterns.PatternCodes
import com.example.android_client.patterns.PatternEvent
import java.time.Duration
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields

private val DEEP_NIGHT_HOURS = 1..4 // 01:00 to 05:00
private val QUICK_RETURN: Duration = Duration.ofMinutes(15)
private const val MIN_QUICK_RETURNS = 3
private const val MANY_OPENS = 10
private const val WEEKLY_RISE = 1.5

/**
 * Trading, crypto and gambling apps. Reports the strongest of four signs: use at night, coming back within
 * 15 minutes three times a day, half again as many opens as last week, or 10 opens in a day.
 *
 * UK Gambling Commission harm indicators. Auer & Griffiths 2022: sessions between 1 and 5 am predict
 * depositing again.
 */
fun moneyApps(usage: Usage): List<PatternEvent> =
    usage.opens.filter { (it.risk == RiskLevel.MONEY || it.category == AppCategories.MONEY) && it.isRisky }.groupBy { it.appId }
        .mapNotNull { (appId, visits) ->
            atNight(usage, appId, visits) ?: quickReturns(usage, appId, visits)
                ?: weeklyRise(usage, appId, visits) ?: manyOpens(usage, appId, visits)
        }

private fun atNight(usage: Usage, appId: String, visits: List<Session>): PatternEvent? {
    if (!visits.last().isOpen) return null
    val severity = when {
        usage.localNow.hour in DEEP_NIGHT_HOURS -> 3
        usage.currentNight() != null -> 2
        else -> return null
    }
    return usage.detected(PatternCodes.MONEY_APP, appId, severity, episode = "night/${usage.today}/$severity",
        evidence = """{"sign":"NIGHT"}""")
}

private fun quickReturns(usage: Usage, appId: String, visits: List<Session>): PatternEvent? {
    val returns = visits.zipWithNext().count { (before, after) ->
        after.start >= usage.startOfToday && Duration.between(before.end, after.start) <= QUICK_RETURN
    }
    if (returns < MIN_QUICK_RETURNS) return null
    return usage.detected(PatternCodes.MONEY_APP, appId, severity = 2, episode = "returns/${usage.today}",
        evidence = """{"sign":"QUICK_RETURNS","returns":$returns}""")
}

private fun weeklyRise(usage: Usage, appId: String, visits: List<Session>): PatternEvent? {
    if (!usage.hasHistoryOf(days = 14)) return null
    val weekAgo = usage.now.minus(7, ChronoUnit.DAYS)
    val twoWeeksAgo = usage.now.minus(14, ChronoUnit.DAYS)
    val thisWeek = visits.count { it.start >= weekAgo }
    val lastWeek = visits.count { it.start >= twoWeeksAgo && it.start < weekAgo }
    if (lastWeek == 0 || thisWeek < WEEKLY_RISE * lastWeek) return null
    val week = "${usage.today.get(IsoFields.WEEK_BASED_YEAR)}-${usage.today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}"
    return usage.detected(PatternCodes.MONEY_APP, appId, severity = 1, episode = "week/$week",
        evidence = """{"sign":"WEEKLY_RISE","opens":$thisWeek,"lastWeek":$lastWeek}""")
}

private fun manyOpens(usage: Usage, appId: String, visits: List<Session>): PatternEvent? {
    val opens = visits.count { it.start >= usage.startOfToday }
    if (opens < MANY_OPENS) return null
    return usage.detected(PatternCodes.MONEY_APP, appId, severity = 1, episode = "opens/${usage.today}",
        evidence = """{"sign":"MANY_OPENS","opens":$opens}""")
}
