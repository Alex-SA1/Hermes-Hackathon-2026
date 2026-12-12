package com.example.android_client.sync

import com.example.android_client.network.ApiClient
import org.json.JSONObject

data class RelayEnvelope(val id: String, val senderDeviceId: String, val sequence: Long,
                         val nonce: String, val ciphertext: String)
data class RelayPage(val messages: List<RelayEnvelope>, val nextCursor: Long, val hasMore: Boolean)

class RelayApi(private val client: ApiClient = ApiClient()) {
    suspend fun upload(token: String, id: String, recipientDeviceId: String,
                       encrypted: EncryptedRelayPayload) {
        client.request("POST", "/api/v1/relay/messages", JSONObject()
            .put("id", id).put("recipientDeviceId", recipientDeviceId)
            .put("nonce", encrypted.nonce).put("ciphertext", encrypted.ciphertext), bearer = token)
    }

    suspend fun fetch(token: String, after: Long): RelayPage {
        val response = client.request("GET", "/api/v1/relay/messages?after=$after&limit=100", bearer = token)
        val rows = response.getJSONArray("messages")
        return RelayPage((0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            RelayEnvelope(row.getString("id"), row.getString("senderDeviceId"), row.getLong("sequence"),
                row.getString("nonce"), row.getString("ciphertext"))
        }, response.getLong("nextCursor"), response.getBoolean("hasMore"))
    }

    suspend fun acknowledge(token: String, cursor: Long) {
        client.request("POST", "/api/v1/relay/acknowledgments", JSONObject().put("cursor", cursor), bearer = token)
    }
}
