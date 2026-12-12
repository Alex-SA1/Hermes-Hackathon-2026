package com.example.android_client.network

import android.os.SystemClock
import android.util.Log
import com.example.android_client.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class ApiException(message: String, val status: Int) : Exception(message)

class ApiClient(private val baseUrl: String = BuildConfig.API_BASE_URL) {
    suspend fun request(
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
