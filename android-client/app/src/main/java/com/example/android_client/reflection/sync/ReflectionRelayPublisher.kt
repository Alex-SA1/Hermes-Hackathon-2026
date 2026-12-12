package com.example.android_client.reflection.sync

import android.content.Context
import com.example.android_client.core.AccountData
import com.example.android_client.device.DeviceApi
import com.example.android_client.network.ApiClient
import com.example.android_client.sync.EncryptedRelayPayload
import com.example.android_client.sync.RelayApi
import com.example.android_client.sync.RelayKeys
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

/** Publishes a bounded reflection view; the complete editable history stays in Room. */
class ReflectionRelayPublisher(
    private val context: Context,
    private val devices: DeviceApi = DeviceApi(ApiClient()),
    private val relay: RelayApi = RelayApi(),
    private val keys: RelayKeys = RelayKeys(context),
) {
    suspend fun publish(userId: String, token: String, phoneDeviceId: String, account: AccountData) {
        val recipients = devices.list(token).filter { it.platform == "CHROME_EXTENSION" && !it.current }
        if (recipients.isEmpty()) return
        val entries = JSONArray()
        account.journal.observeAll().first().take(10).forEach { entry ->
            entries.put(JSONObject().put("id", entry.id).put("entryDate", entry.entryDate.toString())
                .put("body", entry.body.take(2_000)).put("truncated", entry.body.length > 2_000)
                .put("isPrivate", entry.isPrivate).put("updatedAt", entry.updatedAt.toString()))
        }
        val checkIns = JSONArray()
        account.checkIns.observeAll().first().filter { it.promptCode == "REFLECTION" }.take(20).forEach { answer ->
            checkIns.put(JSONObject().put("id", answer.id).put("occurredAt", answer.occurredAt.toString())
                .put("contextCode", answer.contextCode ?: JSONObject.NULL)
                .put("moodCode", answer.moodCode ?: JSONObject.NULL))
        }
        val snapshot = JSONObject().put("entries", entries).put("checkIns", checkIns)
        val hash = MessageDigest.getInstance("SHA-256").digest(snapshot.toString().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val prefs = context.getSharedPreferences("reflection_relay_$userId", Context.MODE_PRIVATE)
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
                        val payload = JSONObject().put("version", 1).put("type", "REFLECTION_SNAPSHOT")
                            .put("id", UUID.randomUUID().toString()).put("generatedAt", Instant.now().toString())
                            .put("snapshot", snapshot)
                        val encrypted = keys.encrypt(userId, id, phoneDeviceId, recipient.id,
                            payload.toString().toByteArray(Charsets.UTF_8))
                        JSONObject().put("id", id).put("nonce", encrypted.nonce)
                            .put("ciphertext", encrypted.ciphertext).put("hash", hash).also {
                                check(prefs.edit().putString(pendingKey, it.toString()).commit()) {
                                    "Could not save reflection outbox"
                                }
                            }
                    }
                    relay.upload(token, envelope.getString("id"), recipient.id,
                        EncryptedRelayPayload(envelope.getString("nonce"), envelope.getString("ciphertext")))
                    check(prefs.edit().putString(sentKey, envelope.getString("hash"))
                        .remove(pendingKey).commit()) { "Could not save reflection delivery" }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (firstFailure == null) firstFailure = e
            }
        }
        firstFailure?.let { throw it }
    }
}
