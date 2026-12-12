package com.example.android_client.swaps.sync

import android.content.Context
import com.example.android_client.core.AccountData
import com.example.android_client.device.DeviceApi
import com.example.android_client.network.ApiClient
import com.example.android_client.swaps.buildSwapCatalog
import com.example.android_client.swaps.suggestedSwapCode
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

/** Publishes phone-confirmed swap counts and recent timed activities to approved browsers. */
class SwapsRelayPublisher(
    private val context: Context,
    private val devices: DeviceApi = DeviceApi(ApiClient()),
    private val relay: RelayApi = RelayApi(),
    private val keys: RelayKeys = RelayKeys(context),
) {
    suspend fun publish(userId: String, token: String, phoneDeviceId: String, account: AccountData) {
        val recipients = devices.list(token).filter { it.platform == "CHROME_EXTENSION" && !it.current }
        if (recipients.isEmpty()) return
        val counts = account.swapCompletions.observeCounts().first().associate { it.swapCode to it.completions }
        val settings = account.settings.observe().first()
        val catalog = buildSwapCatalog(settings.goalActivity, topWatchedApp = null)
        val ideas = JSONArray().apply {
            catalog.forEach { idea ->
                put(JSONObject().put("code", idea.code).put("label", idea.title)
                    .put("completions", counts[idea.code] ?: 0))
            }
        }
        val timed = account.timedSwapHistory.recent(30)
        val history = JSONArray().apply {
            timed.records.forEach { action ->
                put(JSONObject().put("id", action.id).put("activity", action.activity.take(240))
                    .put("minutes", action.minutes).put("occurredAt", action.occurredAt.toString()))
            }
        }
        val snapshot = JSONObject().put("ideas", ideas)
            .put("suggestedCode", suggestedSwapCode(catalog, counts) ?: JSONObject.NULL)
            .put("history", history).put("historyTotal", timed.total)
            .put("goalActivity", settings.goalActivity?.take(240) ?: JSONObject.NULL)
            .put("goalSessionMinutes", settings.goalSessionMinutes ?: JSONObject.NULL)
        val hash = MessageDigest.getInstance("SHA-256").digest(snapshot.toString().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val prefs = context.getSharedPreferences("swaps_relay_$userId", Context.MODE_PRIVATE)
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
                        val payload = JSONObject().put("version", 1).put("type", "SWAPS_SNAPSHOT")
                            .put("id", UUID.randomUUID().toString())
                            .put("generatedAt", Instant.now().toString()).put("snapshot", snapshot)
                        val encrypted = keys.encrypt(userId, id, phoneDeviceId, recipient.id,
                            payload.toString().toByteArray(Charsets.UTF_8))
                        JSONObject().put("id", id).put("nonce", encrypted.nonce)
                            .put("ciphertext", encrypted.ciphertext).put("hash", hash).also {
                                check(prefs.edit().putString(pendingKey, it.toString()).commit()) {
                                    "Could not save swaps outbox"
                                }
                            }
                    }
                    relay.upload(token, envelope.getString("id"), recipient.id,
                        EncryptedRelayPayload(envelope.getString("nonce"), envelope.getString("ciphertext")))
                    check(prefs.edit().putString(sentKey, envelope.getString("hash"))
                        .remove(pendingKey).commit()) { "Could not save swaps delivery" }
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
