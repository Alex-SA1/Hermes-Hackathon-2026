package com.example.android_client.auth

import android.os.SystemClock
import android.util.Log
import com.example.android_client.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class RegisteredUser(val id: String, val displayName: String, val email: String?)
data class RegisteredSession(val accessToken: String, val user: RegisteredUser)

class ApiException(message: String, val status: Int) : Exception(message)

class AuthApi(private val baseUrl: String = BuildConfig.API_BASE_URL) {
    suspend fun challenge(requestId: String): String =
        request("POST", "/api/v1/auth/google/challenges", requestId = requestId).getString("nonce")

    suspend fun register(idToken: String, nonce: String, requestId: String): RegisteredSession {
        return exchangeGoogleToken("/api/v1/auth/google", idToken, nonce, requestId)
    }

    suspend fun login(idToken: String, nonce: String, requestId: String): RegisteredSession {
        return exchangeGoogleToken("/api/v1/auth/google/login", idToken, nonce, requestId)
    }

    private suspend fun exchangeGoogleToken(path: String, idToken: String, nonce: String, requestId: String): RegisteredSession {
        val body = JSONObject().put("idToken", idToken).put("nonce", nonce)
        val response = request("POST", path, body = body, requestId = requestId)
        return RegisteredSession(response.getString("accessToken"), response.getJSONObject("user").toUser())
    }

    suspend fun me(accessToken: String): RegisteredUser =
        request("GET", "/api/v1/users/me", bearer = accessToken).toUser()

    suspend fun logout(accessToken: String) {
        request("DELETE", "/api/v1/auth/sessions/current", bearer = accessToken)
    }

    private fun JSONObject.toUser() = RegisteredUser(
        getString("id"), getString("displayName"), optString("email").takeIf { it.isNotBlank() && it != "null" }
    )

    private suspend fun request(
        method: String,
        path: String,
        body: JSONObject? = null,
        bearer: String? = null,
        requestId: String = UUID.randomUUID().toString(),
    ): JSONObject = withContext(Dispatchers.IO) {
        val startedAt = SystemClock.elapsedRealtime()
        Log.i("ClemAuthApi", "requestId=$requestId request started method=$method baseUrl=$baseUrl path=$path")
        val connection = (URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            instanceFollowRedirects = false
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-Request-Id", requestId)
            if (bearer != null) setRequestProperty("Authorization", "Bearer $bearer")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            Log.i("ClemAuthApi", "requestId=$requestId response status=$status durationMs=${SystemClock.elapsedRealtime() - startedAt}")
            val response = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val message = runCatching { JSONObject(response).optString("error") }
                    .getOrNull()?.takeIf { it.isNotBlank() } ?: "Request failed"
                throw ApiException(message, status)
            }
            if (response.isBlank()) JSONObject() else JSONObject(response)
        } catch (ex: Exception) {
            Log.e("ClemAuthApi", "requestId=$requestId request failed path=$path type=${ex.javaClass.simpleName} status=${(ex as? ApiException)?.status ?: "none"} durationMs=${SystemClock.elapsedRealtime() - startedAt}")
            throw ex
        } finally {
            connection.disconnect()
        }
    }
}
