package com.example.android_client.sync

import com.example.android_client.apps.AppPlatform
import com.example.android_client.apps.AppRepository
import com.example.android_client.apps.ClassificationSource
import com.example.android_client.apps.RiskLevel
import com.example.android_client.apps.TrackedApp
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.patterns.PatternEventRepository
import org.json.JSONObject
import java.time.Instant
import java.util.UUID

/** Applies browser events through feature repositories. Unknown payload types stay in the local inbox. */
class PatternEventInboxHandler(
    private val inbox: RelayInboxDao,
    private val apps: AppRepository,
    private val patterns: PatternEventRepository,
) {
    suspend fun applyAvailable() {
        var after = 0L
        while (true) {
            val page = inbox.pending(after, 100)
            if (page.isEmpty()) return
            for (row in page) {
                after = row.sequence
                val json = runCatching { JSONObject(row.payload) }.getOrNull()
                if (json?.optString("type") != "PATTERN_EVENT") continue
                val event = runCatching { parse(json) }.getOrNull()
                if (event == null) {
                    inbox.delete(row.id) // Malformed data cannot become a PatternEvent.
                    continue
                }
                val app = TrackedApp(AppPlatform.CHROME_EXTENSION, event.site, event.site)
                apps.save(app)
                val chosen = apps.findClass(app.id)
                if (chosen?.source == ClassificationSource.USER && chosen.riskLevel == RiskLevel.SAFE) {
                    inbox.delete(row.id) // Android's user choice is authoritative.
                    continue
                }
                apps.setDefaultClass(app.id, event.riskLevel, event.categoryCode)
                patterns.record(PatternEvent(event.id, app.id, event.patternCode, event.occurredAt,
                    event.severity, event.ruleVersion, event.evidence))
                inbox.delete(row.id) // Replaying after a crash is safe: app upsert and event ID are idempotent.
            }
        }
    }

    private fun parse(json: JSONObject): BrowserEvent {
        require(json.getInt("version") == 1)
        val id = UUID.fromString(json.getString("id")).toString()
        val app = json.getJSONObject("app")
        val site = app.getString("site")
        require(site.length in 1..253 && site.contains('.') &&
            site.matches(Regex("[a-z0-9.-]+")) && !site.contains(".."))
        val risk = RiskLevel.valueOf(app.getString("riskLevel"))
        require(risk != RiskLevel.SAFE)
        val category = app.getString("categoryCode")
        require(category.length in 1..40 && category.matches(Regex("[A-Z_]+")))
        val code = json.getString("patternCode")
        require(code == "LONG_BROWSE" || code == "BROWSER_SWITCHING")
        val severity = json.getInt("severity")
        require(severity in 1..2)
        val version = json.getString("ruleVersion")
        require(version == "chrome-1" || version == CHROME_DEMO_RULE_VERSION)
        val details = json.getJSONObject("evidence")
        val fields = details.keys().asSequence().toSet()
        require(fields.all { details.get(it) is Number })
        if (code == "LONG_BROWSE") {
            require(risk == RiskLevel.HIGH && fields == setOf("activeMinutes"))
            require((details.getInt("activeMinutes") == 15 && severity == 1)
                || (details.getInt("activeMinutes") == 30 && severity == 2))
        } else {
            require(severity == 1 && fields == setOf("switches", "sites", "windowMinutes"))
            require(details.getInt("switches") >= 8 && details.getInt("sites") >= 3
                && details.getInt("windowMinutes") == 5)
        }
        val evidence = details.toString()
        require(evidence.length <= 2048)
        return BrowserEvent(id, site, risk, category, code,
            Instant.parse(json.getString("occurredAt")), severity, version, evidence)
    }

    private data class BrowserEvent(val id: String, val site: String, val riskLevel: RiskLevel,
        val categoryCode: String, val patternCode: String, val occurredAt: Instant,
        val severity: Int, val ruleVersion: String, val evidence: String)

    private companion object {
        const val CHROME_DEMO_RULE_VERSION = "chrome-demo-1"
    }
}
