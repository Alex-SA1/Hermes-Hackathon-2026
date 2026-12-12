package com.example.android_client.device

import com.example.android_client.network.ApiClient
import com.example.android_client.sync.RelayKeys

data class RegisteredDevice(
    val id: String,
    val platform: String,
    val deviceType: String,
    val displayName: String,
    val lastSeenAt: String,
    val current: Boolean,
)

data class ChromePairingRequest(
    val id: String,
    val displayName: String,
    val verificationCode: String,
    val browserPublicKey: String,
    val keyFingerprint: String,
    val expiresAt: String,
)

class DeviceApi(private val client: ApiClient) {
    suspend fun pendingChromePairings(accessToken: String): List<ChromePairingRequest> {
        val pairings = client.request("GET", "/api/v1/devices/chrome-pairings", bearer = accessToken)
            .getJSONArray("pairings")
        return (0 until pairings.length()).map { index ->
            val item = pairings.getJSONObject(index)
            val publicKey = item.getString("browserPublicKey")
            ChromePairingRequest(item.getString("id"), item.getString("displayName"),
                item.getString("verificationCode"), publicKey,
                RelayKeys.fingerprint(publicKey), item.getString("expiresAt"))
        }
    }

    suspend fun decideChromePairing(accessToken: String, pairingId: String, approve: Boolean, keyEnvelope: String? = null) {
        client.request("POST", "/api/v1/devices/chrome-pairings/$pairingId/${if (approve) "approve" else "deny"}",
            body = if (approve) org.json.JSONObject().put("keyEnvelope", keyEnvelope) else null,
            bearer = accessToken)
    }

    suspend fun registerCurrent(accessToken: String, descriptor: DeviceDescriptor): String =
        client.request("PUT", "/api/v1/devices/current", body = descriptor.toJson(), bearer = accessToken)
            .getString("id")

    suspend fun list(accessToken: String): List<RegisteredDevice> {
        val devices = client.request("GET", "/api/v1/devices", bearer = accessToken).getJSONArray("devices")
        return (0 until devices.length()).map { index ->
            val item = devices.getJSONObject(index)
            RegisteredDevice(item.getString("id"), item.getString("platform"),
                item.getString("deviceType"), item.getString("displayName"),
                item.getString("lastSeenAt"), item.getBoolean("current"))
        }
    }

    suspend fun remove(accessToken: String, deviceId: String) {
        client.request("DELETE", "/api/v1/devices/$deviceId", bearer = accessToken)
    }
}
