package com.example.android_client.detection.rules

import com.example.android_client.apps.RiskLevel
import com.example.android_client.detection.Usage
import com.example.android_client.patterns.PatternCodes
import com.example.android_client.patterns.PatternEvent
import java.time.Duration

private val SOON: Duration = Duration.ofMinutes(5)
private val RESTED: Duration = Duration.ofHours(4)

/**
 * Opening a high-risk app within 5 minutes of the first unlock after 4 hours without the phone.
 *
 * Haug 2015: waiting 31–60 minutes after waking goes with far lower odds of smartphone addiction (OR 0.25).
 */
fun wakeUpCheck(usage: Usage): List<PatternEvent> {
    val session = usage.opens.lastOrNull { it.risk == RiskLevel.HIGH } ?: return emptyList()
    if (session.start < usage.now - SOON) return emptyList()

    val firstUnlock = usage.unlocksSince(session.start - RESTED).filter { it <= session.start }.minOrNull()
    if (firstUnlock == null || firstUnlock < session.start - SOON) return emptyList()

    // Safe apps don't count as being awake: an alarm rings before the first unlock.
    val wasInUse = usage.opens.any { it.isRisky && it.start < firstUnlock && it.end > firstUnlock - RESTED }
    if (wasInUse) return emptyList()

    val minutes = Duration.between(firstUnlock, session.start).toMinutes()
    return listOf(usage.detected(PatternCodes.WAKE_UP_CHECK, session.appId, severity = 1, episode = firstUnlock,
        evidence = """{"minutesAfterWaking":$minutes}"""))
}
