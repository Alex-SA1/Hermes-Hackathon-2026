package com.example.android_client.dashboard.sync

import android.util.Log
import com.example.android_client.dashboard.ProgressAction
import com.example.android_client.dashboard.ProgressActionRepository
import com.example.android_client.dashboard.ProgressActionType
import com.example.android_client.device.DeviceApi
import com.example.android_client.network.ApiClient
import com.example.android_client.sync.RelayInboxDao
import org.json.JSONObject
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Accepts browser actions into Room, then confirms them to their originating browser. */
class ProgressActionInboxHandler(
    private val inbox: RelayInboxDao,
    private val actions: ProgressActionRepository,
    private val devices: DeviceApi = DeviceApi(ApiClient()),
    private val receipts: ActionReceiptSender,
) {
    suspend fun applyAvailable(userId: String, token: String, phoneDeviceId: String) {
        var after = 0L
        var chromeIds: Set<String>? = null
        while (true) {
            val page = inbox.pending(after, 100)
            if (page.isEmpty()) return
            for (row in page) {
                after = row.sequence
                val json = runCatching { JSONObject(row.payload) }.getOrNull()
                if (json?.optString("type") != "PROGRESS_ACTION") continue
                if (chromeIds == null) chromeIds = devices.list(token)
                    .filter { it.platform == "CHROME_EXTENSION" }.mapTo(mutableSetOf()) { it.id }
                if (row.senderDeviceId !in chromeIds) {
                    Log.w("ClemSync", "progress action discarded reason=sender_removed")
                    inbox.delete(row.id) // Removed browsers cannot submit actions.
                    continue
                }
                val action = runCatching { parse(json) }.getOrNull()
                if (action == null) {
                    Log.w("ClemSync", "progress action discarded reason=invalid_payload")
                    inbox.delete(row.id) // Malformed data cannot become a progress action.
                    continue
                }
                actions.record(action) // Insert-ignore makes replay safe after a crash.
                receipts.send(userId, token, phoneDeviceId, row.senderDeviceId, action.id)
                inbox.delete(row.id)
            }
        }
    }

    private fun parse(json: JSONObject): ProgressAction {
        require(json.get("version") is Number && json.getInt("version") == 1)
        val id = UUID.fromString(json.getString("id")).toString()
        val occurredAt = Instant.parse(json.getString("occurredAt"))
        require(occurredAt >= Instant.parse("2000-01-01T00:00:00Z")
            && occurredAt <= Instant.now().plus(1, ChronoUnit.DAYS))
        val type = ProgressActionType.valueOf(json.getString("actionType"))
        val fields = json.keys().asSequence().toSet()
        val common = setOf("version", "type", "id", "actionType", "occurredAt")
        return when (type) {
            ProgressActionType.URGE_RESISTED -> {
                require(fields == common)
                ProgressAction(id = id, type = type, occurredAt = occurredAt)
            }
            ProgressActionType.HABIT_SWAP -> {
                require(fields == common + setOf("activity", "minutes"))
                require(json.get("activity") is String)
                val activity = json.getString("activity")
                val rawMinutes = json.get("minutes")
                require(activity.isNotBlank() && activity == activity.trim() && activity.length <= 120)
                require(rawMinutes is Number && rawMinutes.toDouble() == rawMinutes.toInt().toDouble())
                val minutes = rawMinutes.toInt()
                require(minutes in 1..240)
                ProgressAction(id = id, type = type, occurredAt = occurredAt,
                    activity = activity, minutes = minutes)
            }
        }
    }
}
