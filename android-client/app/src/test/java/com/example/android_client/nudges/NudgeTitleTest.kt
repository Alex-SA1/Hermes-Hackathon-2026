package com.example.android_client.nudges

import com.example.android_client.patterns.PatternCodes
import com.example.android_client.patterns.PatternEvent
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class NudgeTitleTest {
    private fun title(code: String, evidence: String = "{}") = nudgeTitle(
        PatternEvent(appId = "ANDROID:x", patternCode = code, occurredAt = Instant.EPOCH, severity = 1,
            ruleVersion = "test", evidence = evidence),
        "TikTok",
    )

    @Test
    fun usesTheCountsTheRuleStored() {
        assertEquals("6 TikTok checks in 20 minutes",
            title(PatternCodes.CHECK_AND_CLOSE, """{"opens":6,"windowMinutes":20}"""))
        assertEquals("15 minutes on TikTok", title(PatternCodes.LONG_SCROLL, """{"minutes":15}"""))
        assertEquals("TikTok, 1 minute after waking",
            title(PatternCodes.WAKE_UP_CHECK, """{"minutesAfterWaking":1}"""))
    }

    @Test
    fun stillReadsWellWithoutCounts() {
        assertEquals("Another TikTok loop", title(PatternCodes.CHECK_AND_CLOSE))
        assertEquals("A pattern in TikTok", title("SOMETHING_NEW"))
    }
}
