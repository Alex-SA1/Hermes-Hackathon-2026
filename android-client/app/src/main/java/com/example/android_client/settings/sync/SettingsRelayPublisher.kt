package com.example.android_client.settings.sync

import android.content.Context
import com.example.android_client.apps.AppPlatform
import com.example.android_client.apps.ClassifiedApp
import com.example.android_client.apps.ClassificationSource
import com.example.android_client.apps.RiskLevel
import com.example.android_client.core.AccountData
import com.example.android_client.device.DeviceApi
import com.example.android_client.network.ApiClient
import com.example.android_client.sync.EncryptedRelayPayload
import com.example.android_client.sync.RelayApi
import com.example.android_client.sync.RelayKeys
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

/** Publishes a bounded, read-only view of phone settings and browser site classes. */
class SettingsRelayPublisher(
    private val context: Context,
    private val devices: DeviceApi = DeviceApi(ApiClient()),
    private val relay: RelayApi = RelayApi(),
    private val keys: RelayKeys = RelayKeys(context),
) {
    suspend fun publish(userId: String, token: String, phoneDeviceId: String, account: AccountData) {
        val recipients = devices.list(token).filter { it.platform == "CHROME_EXTENSION" && !it.current }
        if (recipients.isEmpty()) return
        val settings = account.settings.observe().first()
        val schedule = settings.work?.let { work ->
            JSONObject().put("start", work.start.toString()).put("end", work.end.toString())
                .put("days", JSONArray(work.days.sortedBy { it.value }.map { it.name }))
        } ?: JSONObject.NULL
        val values = JSONObject().put("bedtime", settings.bedtime?.toString() ?: JSONObject.NULL)
            .put("work", schedule).put("goalActivity", settings.goalActivity?.take(240) ?: JSONObject.NULL)
            .put("goalSessionMinutes", settings.goalSessionMinutes ?: JSONObject.NULL)
        // Android owns the browser prompt policy. Chrome only interprets supported rule versions.
        val nudgePolicy = JSONObject().put("enabled", true).put("ruleVersion", "chrome-1")
            .put("maxSeverity", 1).put("patterns", JSONArray(listOf("LONG_BROWSE", "BROWSER_SWITCHING")))
        val allSites = account.apps.observeAll().first().filter { it.app.platform == AppPlatform.CHROME_EXTENSION }
            .sortedWith(compareByDescending<ClassifiedApp> {
                it.appClass?.source == ClassificationSource.USER
            }.thenBy { it.app.externalAppId })
        val sites = JSONArray()
        allSites.take(500).forEach { site ->
            sites.put(JSONObject().put("site", site.app.externalAppId)
                .put("riskLevel", browserRisk(site.appClass?.riskLevel))
                .put("categoryCode", site.appClass?.categoryCode ?: "OTHER")
                .put("source", site.appClass?.source?.name ?: "DEFAULT"))
        }
        val snapshot = JSONObject().put("settings", values).put("nudgePolicy", nudgePolicy).put("sites", sites)
            .put("totalSites", allSites.size).put("partial", allSites.size > sites.length())
        val hash = MessageDigest.getInstance("SHA-256").digest(snapshot.toString().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val prefs = context.getSharedPreferences("settings_relay_$userId", Context.MODE_PRIVATE)
        var firstFailure: Exception? = null
        for (recipient in recipients) {
            try {
                val pendingKey = "pending:${recipient.id}"
                val sentKey = "sent:${recipient.id}"
                for (attempt in 0..1) {
                    val pending = prefs.getString(pendingKey, null)?.let(::JSONObject)
                    if (pending == null && prefs.getString(sentKey, null) == hash) break
                    val envelope = pending ?: run {
                        val id = UUID.randomUUID().toString()
                        val payload = JSONObject().put("version", 1).put("type", "SETTINGS_SNAPSHOT")
                            .put("id", UUID.randomUUID().toString())
                            .put("generatedAt", Instant.now().toString()).put("snapshot", snapshot)
                        val encrypted = keys.encrypt(userId, id, phoneDeviceId, recipient.id,
                            payload.toString().toByteArray(Charsets.UTF_8))
                        JSONObject().put("id", id).put("nonce", encrypted.nonce)
                            .put("ciphertext", encrypted.ciphertext).put("hash", hash).also {
                                check(prefs.edit().putString(pendingKey, it.toString()).commit()) {
                                    "Could not save settings outbox"
                                }
                            }
                    }
                    relay.upload(token, envelope.getString("id"), recipient.id,
                        EncryptedRelayPayload(envelope.getString("nonce"), envelope.getString("ciphertext")))
                    check(prefs.edit().putString(sentKey, envelope.getString("hash"))
                        .remove(pendingKey).commit()) { "Could not save settings delivery" }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (firstFailure == null) firstFailure = e
            }
        }
        firstFailure?.let { throw it }
    }
}

/** Chrome currently understands three risk levels; work and money keep their category code. */
internal fun browserRisk(risk: RiskLevel?): String = when (risk) {
    RiskLevel.HIGH -> "HIGH"
    RiskLevel.SAFE, null -> "SAFE"
    RiskLevel.MEDIUM, RiskLevel.WORK, RiskLevel.MONEY -> "MEDIUM"
}
