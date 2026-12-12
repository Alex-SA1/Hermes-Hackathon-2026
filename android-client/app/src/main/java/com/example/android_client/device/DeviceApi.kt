package com.example.android_client.device

import com.example.android_client.network.ApiClient

data class RegisteredDevice(
    val id: String,
    val platform: String,
    val deviceType: String,
    val displayName: String,
    val lastSeenAt: String,
    val current: Boolean,
)

class DeviceApi(private val client: ApiClient) {
    suspend fun registerCurrent(accessToken: String, descriptor: DeviceDescriptor) {
        client.request("PUT", "/api/v1/devices/current", body = descriptor.toJson(), bearer = accessToken)
    }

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
