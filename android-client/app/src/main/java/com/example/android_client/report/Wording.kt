package com.example.android_client.report

import com.example.android_client.patterns.PatternCodes

/** Plain words for the codes we store. A code we don't know yet is shown as readable text, never hidden. */
internal class PatternWording(val name: String, val meaning: String)

internal fun wordingOf(patternCode: String): PatternWording = when (patternCode) {
    PatternCodes.CHECK_AND_CLOSE -> PatternWording("Quick repeated checks", "Opening an app briefly, many times in a row.")
    PatternCodes.LONG_SCROLL -> PatternWording("Long scrolls", "Staying in a feed for a long time without a break.")
    PatternCodes.WAKE_UP_CHECK -> PatternWording("Checking right after waking", "Opening a feed within minutes of waking up.")
    PatternCodes.LATE_NIGHT -> PatternWording("Late nights", "Using these apps around or after their chosen bedtime.")
    PatternCodes.APP_SWITCHING -> PatternWording("Jumping between apps", "Moving quickly from app to app.")
    PatternCodes.WORK_AFTER_HOURS -> PatternWording("Work after hours", "Going back to work apps in free time.")
    PatternCodes.MONEY_APP -> PatternWording("Money app checks", "Checking a money app at night or again and again.")
    PatternCodes.LONG_BROWSE -> PatternWording("Long browser visits", "Staying on a high-risk website while Chrome was active.")
    PatternCodes.BROWSER_SWITCHING -> PatternWording("Jumping between websites", "Moving quickly among several high-risk or medium-risk sites.")
    else -> PatternWording(readable(patternCode), "")
}

internal fun contextName(code: String) = when (code) {
    "FRIENDS" -> "With friends"
    "WORK" -> "At work"
    "HOBBY" -> "During a hobby"
    else -> readable(code)
}

internal fun readable(code: String) = code.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase)
