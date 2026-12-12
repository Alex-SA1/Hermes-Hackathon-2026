package com.example.android_client.sync

import com.example.android_client.network.ApiClient
import org.json.JSONObject

class SyncApi(private val client: ApiClient = ApiClient()) {
    suspend fun upload(token: String, event: JSONObject) {
        client.request("POST", "/api/v1/pattern-events", event, bearer = token)
    }
    suspend fun changes(token: String, cursor: Long): SyncPage {
        val response = client.request("GET", "/api/v1/sync/changes?after=$cursor&limit=100", bearer = token)
        val rows = response.getJSONArray("changes")
        val changes = (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            SyncChange(row.getLong("sequence"), row.getString("resourceType"),
                row.getString("resourceId"), row.getString("operation"))
        }
        return SyncPage(changes, response.getLong("nextCursor"), response.getBoolean("hasMore"))
    }
    suspend fun resource(token: String, change: SyncChange): JSONObject? {
        val path = when (change.resourceType) {
            "PATTERN_EVENT" -> "/api/v1/pattern-events/${change.resourceId}"
            "USER_APP" -> "/api/v1/apps/${change.resourceId}"
            else -> null
        }
        return path?.let { client.request("GET", it, bearer = token) }
    }
}

data class SyncPage(val changes: List<SyncChange>, val nextCursor: Long, val hasMore: Boolean)
