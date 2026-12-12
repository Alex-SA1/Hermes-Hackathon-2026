package com.example.android_client.detection.rules

import com.example.android_client.apps.RiskLevel
import com.example.android_client.detection.Usage
import com.example.android_client.patterns.PatternCodes
import com.example.android_client.patterns.PatternEvent
import java.time.Duration

private val NUDGE: Duration = Duration.ofMinutes(15)
private val WARNING: Duration = Duration.ofMinutes(30)

/**
 * Staying in a high-risk app without a break: a nudge after 15 minutes, a warning after 30.
 *
 * Rixen 2023: 10+ minute sessions are about 89% scrolling. Meinhardt 2025: nudge at 15 min.
 * Tran 2019: around 30 min is where people end a session.
 */
fun longScroll(usage: Usage): List<PatternEvent> {
    val session = usage.opens.lastOrNull() ?: return emptyList()
    if (!session.isOpen || session.risk != RiskLevel.HIGH || session.duration < NUDGE) return emptyList()

    val severity = if (session.duration >= WARNING) 2 else 1
    return listOf(usage.detected(PatternCodes.LONG_SCROLL, session.appId, severity,
        episode = "${session.start}/$severity", evidence = """{"minutes":${session.duration.toMinutes()}}"""))
}
