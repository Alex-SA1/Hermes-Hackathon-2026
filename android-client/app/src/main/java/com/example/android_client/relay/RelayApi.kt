package com.example.android_client.relay

import com.example.android_client.network.ApiClient
import java.util.Base64

class Envelope(val id: String, val payload: ByteArray)

class EnvelopePage(val envelopes: List<Envelope>, val hasMore: Boolean)

class RelayApi(private val client: ApiClient = ApiClient()) {
    suspend fun waiting(token: String): EnvelopePage {
        val response = client.request("GET", "/api/v1/relay/envelopes", bearer = token)
        val rows = response.getJSONArray("envelopes")
        val envelopes = (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            Envelope(row.getString("id"), Base64.getDecoder().decode(row.getString("payload")))
        }
        return EnvelopePage(envelopes, response.getBoolean("hasMore"))
    }

    /** Tells the server we have it, which deletes the server's copy. */
    suspend fun acknowledge(token: String, envelopeId: String) {
        client.request("DELETE", "/api/v1/relay/envelopes/$envelopeId", bearer = token)
    }
}
