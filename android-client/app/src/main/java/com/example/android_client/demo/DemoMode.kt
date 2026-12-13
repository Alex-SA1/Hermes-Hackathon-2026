package com.example.android_client.demo

import android.content.Context
import com.example.android_client.core.AccountData
import com.example.android_client.core.AccountPreferences
import com.example.android_client.core.database.ClemenTimeDatabase
import com.example.android_client.patterns.PatternCodes
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.report.LAST_SESSION
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** What the trigger button can fake. */
enum class DemoTrigger(val label: String, val code: String, val app: DemoApp, val severity: Int, val evidence: String) {
    LOOP("Instagram loop", PatternCodes.CHECK_AND_CLOSE, DemoApp.INSTAGRAM, 2, """{"opens":6,"windowMinutes":20}"""),
    LONG_SCROLL("Long TikTok scroll", PatternCodes.LONG_SCROLL, DemoApp.TIKTOK, 1, """{"minutes":15}"""),
    LATE_NIGHT("Late night YouTube", PatternCodes.LATE_NIGHT, DemoApp.YOUTUBE, 2, """{"minutes":25}"""),
    APP_HOPPING("Simulate app hopping", PatternCodes.APP_SWITCHING, DemoApp.YOUTUBE, 1,
        """{"switches":8,"apps":3,"windowMinutes":5}"""),
}

/** A session a week ago, so the report compares the calm week with the rough one. */
private const val DAYS_SINCE_DEMO_SESSION = 6L

/** Sample data for showing the app. It has its own database file, so the user's real data is never touched. */
class DemoMode(context: Context, private val database: ClemenTimeDatabase) {
    private val preferences = context.getSharedPreferences("demo_mode", Context.MODE_PRIVATE)
    private val _enabled = MutableStateFlow(preferences.getBoolean("enabled", false))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()
    val data = AccountData(database)
    val accountPreferences = AccountPreferences(context, "demo")

    /** Starts over with a fresh two weeks ending yesterday. */
    suspend fun turnOn(today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()) {
        withContext(Dispatchers.IO) { database.clearAllTables() }
        DemoApp.entries.forEach { demo ->
            data.apps.save(demo.app)
            data.apps.setDefaultClass(demo.app.id, demo.riskLevel, demo.categoryCode)
        }
        val history = demoHistory(today, zone)
        history.events.forEach { data.patternEvents.record(it) }
        data.appSessions.save(history.sessions)
        history.actions.forEach { data.progressActions.record(it) }
        history.checkIns.forEach { data.checkIns.save(it) }
        history.journal.forEach { data.journal.save(it) }
        data.settings.save(history.settings)
        accountPreferences.clear()
        accountPreferences.setDate(LAST_SESSION, today.minusDays(DAYS_SINCE_DEMO_SESSION))
        setEnabled(true)
    }

    fun turnOff() {
        _pauseRequested.value = false
        _challengeRequested.value = false
        setEnabled(false)
    }

    private val _pauseRequested = MutableStateFlow(false)

    /** Set by the demo button; the intervention service shows the pause and clears it. */
    val pauseRequested: StateFlow<Boolean> = _pauseRequested.asStateFlow()

    fun requestPause() {
        _pauseRequested.value = true
    }

    fun pauseShown() {
        _pauseRequested.value = false
    }

    private val _challengeRequested = MutableStateFlow(false)

    /** The same, for a challenge without the gate and the breathing wait before it. */
    val challengeRequested: StateFlow<Boolean> = _challengeRequested.asStateFlow()

    fun requestChallenge() {
        _challengeRequested.value = true
    }

    fun challengeShown() {
        _challengeRequested.value = false
    }

    /** Records a pattern as if a rule had just detected it. */
    suspend fun trigger(trigger: DemoTrigger) = data.patternEvents.record(
        PatternEvent(
            appId = trigger.app.app.id,
            patternCode = trigger.code,
            occurredAt = Instant.now(),
            severity = trigger.severity,
            ruleVersion = DEMO_RULE_VERSION,
            evidence = trigger.evidence,
        )
    )

    private fun setEnabled(value: Boolean) {
        preferences.edit().putBoolean("enabled", value).apply()
        _enabled.value = value
    }
}
