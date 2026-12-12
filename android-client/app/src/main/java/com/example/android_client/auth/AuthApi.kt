package com.example.android_client.auth

import com.example.android_client.device.DeviceDescriptor
import com.example.android_client.network.ApiClient
import org.json.JSONObject

data class RegisteredUser(val id: String, val displayName: String, val email: String?)
data class RegisteredSession(val accessToken: String, val user: RegisteredUser, val deviceId: String)

class AuthApi(private val client: ApiClient = ApiClient()) {
    suspend fun challenge(requestId: String): String =
        client.request("POST", "/api/v1/auth/google/challenges", requestId = requestId).getString("nonce")

    suspend fun register(idToken: String, nonce: String, device: DeviceDescriptor, requestId: String): RegisteredSession {
        return exchangeGoogleToken("/api/v1/auth/google", idToken, nonce, device, requestId)
    }

    suspend fun login(idToken: String, nonce: String, device: DeviceDescriptor, requestId: String): RegisteredSession {
        return exchangeGoogleToken("/api/v1/auth/google/login", idToken, nonce, device, requestId)
    }

    private suspend fun exchangeGoogleToken(path: String, idToken: String, nonce: String,
                                            device: DeviceDescriptor, requestId: String): RegisteredSession {
        val body = JSONObject().put("idToken", idToken).put("nonce", nonce).put("device", device.toJson())
        val response = client.request("POST", path, body = body, requestId = requestId)
        return RegisteredSession(response.getString("accessToken"), response.getJSONObject("user").toUser(),
            response.getString("deviceId"))
    }

    suspend fun me(accessToken: String): RegisteredUser =
        client.request("GET", "/api/v1/users/me", bearer = accessToken).toUser()

    suspend fun logout(accessToken: String) {
        client.request("DELETE", "/api/v1/auth/sessions/current", bearer = accessToken)
    }

    private fun JSONObject.toUser() = RegisteredUser(
        getString("id"), getString("displayName"), optString("email").takeIf { it.isNotBlank() && it != "null" }
    )

}
