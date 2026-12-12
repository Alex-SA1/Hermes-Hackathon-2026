package com.example.android_client.sync

import android.content.Context
import com.example.android_client.core.AccountData
import com.example.android_client.dashboard.DashboardRelaySnapshot
import com.example.android_client.device.DeviceApi
import com.example.android_client.network.ApiClient
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

/** Retries the same encrypted envelope until the relay accepts it, then sends only changed summaries. */
class DashboardRelayPublisher(private val context: Context,
                              private val devices: DeviceApi = DeviceApi(ApiClient()),
                              private val relay: RelayApi = RelayApi(),
                              private val keys: RelayKeys = RelayKeys(context)) {
    suspend fun publish(userId: String, token: String, senderDeviceId: String, account: AccountData) {
        val recipients = devices.list(token).filter { it.platform == "CHROME_EXTENSION" && !it.current }
        if (recipients.isEmpty()) return
        val summary = DashboardRelaySnapshot.from(account)
        val content = summary.toString()
        val hash = MessageDigest.getInstance("SHA-256").digest(content.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val preferences = context.getSharedPreferences("dashboard_relay_$userId", Context.MODE_PRIVATE)
        var firstFailure: Exception? = null
        for (recipient in recipients) {
            try {
                val pendingKey = "pending:${recipient.id}"
                val sentKey = "sent:${recipient.id}"
                for (attempt in 0..1) {
                    val pending = preferences.getString(pendingKey, null)?.let(::JSONObject)
                    if (pending == null && preferences.getString(sentKey, null) == hash) break
                    val envelope = pending ?: run {
                        val id = UUID.randomUUID().toString()
                        val payload = JSONObject().put("version", 1).put("type", "DASHBOARD_SNAPSHOT")
                            .put("id", UUID.randomUUID().toString())
                            .put("generatedAt", Instant.now().toString()).put("summary", summary)
                        val encrypted = keys.encrypt(userId, id, senderDeviceId, recipient.id,
                            payload.toString().toByteArray(Charsets.UTF_8))
                        JSONObject().put("id", id).put("recipientDeviceId", recipient.id)
                            .put("nonce", encrypted.nonce).put("ciphertext", encrypted.ciphertext)
                            .put("hash", hash).also {
                                check(preferences.edit().putString(pendingKey, it.toString()).commit()) {
                                    "Could not save dashboard outbox"
                                }
                            }
                    }
                    relay.upload(token, envelope.getString("id"), recipient.id,
                        EncryptedRelayPayload(envelope.getString("nonce"), envelope.getString("ciphertext")))
                    check(preferences.edit().putString(sentKey, envelope.getString("hash"))
                        .remove(pendingKey).commit()) { "Could not save dashboard delivery" }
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
