package com.example.android_client.dashboard.sync

import android.content.Context
import com.example.android_client.sync.EncryptedRelayPayload
import com.example.android_client.sync.RelayApi
import com.example.android_client.sync.RelayKeys
import org.json.JSONObject
import java.time.Instant
import java.util.UUID

/** Durable, encrypted phone confirmation for a browser action. */
class ActionReceiptSender(context: Context, private val relay: RelayApi = RelayApi(),
                          private val keys: RelayKeys = RelayKeys(context)) {
    private val preferences = context.getSharedPreferences("action_receipts", Context.MODE_PRIVATE)

    suspend fun send(userId: String, token: String, phoneDeviceId: String,
                     browserDeviceId: String, actionId: String) {
        val pendingKey = "$userId:$browserDeviceId:$actionId"
        val envelope = preferences.getString(pendingKey, null)?.let(::JSONObject) ?: run {
            val id = UUID.randomUUID().toString()
            val payload = JSONObject().put("version", 1).put("type", "ACTION_APPLIED")
                .put("id", actionId).put("actionId", actionId)
                .put("appliedAt", Instant.now().toString())
            val encrypted = keys.encrypt(userId, id, phoneDeviceId, browserDeviceId,
                payload.toString().toByteArray(Charsets.UTF_8))
            JSONObject().put("id", id).put("nonce", encrypted.nonce)
                .put("ciphertext", encrypted.ciphertext).also {
                    check(preferences.edit().putString(pendingKey, it.toString()).commit()) {
                        "Could not save action confirmation"
                    }
                }
        }
        relay.upload(token, envelope.getString("id"), browserDeviceId,
            EncryptedRelayPayload(envelope.getString("nonce"), envelope.getString("ciphertext")))
        check(preferences.edit().remove(pendingKey).commit()) { "Could not finish action confirmation" }
    }
}
