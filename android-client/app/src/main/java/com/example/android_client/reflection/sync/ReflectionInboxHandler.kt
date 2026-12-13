package com.example.android_client.reflection.sync

import android.content.Context
import android.util.Log
import com.example.android_client.device.DeviceApi
import com.example.android_client.network.ApiClient
import com.example.android_client.patterns.PatternEventRepository
import com.example.android_client.reflection.CheckIn
import com.example.android_client.reflection.CheckInRepository
import com.example.android_client.reflection.JournalEntry
import com.example.android_client.reflection.JournalRepository
import com.example.android_client.sync.EncryptedRelayPayload
import com.example.android_client.sync.RelayApi
import com.example.android_client.sync.RelayInboxDao
import com.example.android_client.sync.RelayKeys
import org.json.JSONObject
import org.json.JSONException
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Imports browser reflections once, using stable record IDs and a durable encrypted receipt. */
class ReflectionInboxHandler(
    private val context: Context,
    private val inbox: RelayInboxDao,
    private val checkIns: CheckInRepository,
    private val journal: JournalRepository,
    private val patterns: PatternEventRepository,
    private val devices: DeviceApi = DeviceApi(ApiClient()),
    private val relay: RelayApi = RelayApi(),
    private val keys: RelayKeys = RelayKeys(context),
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
                if (json?.optString("type") != "REFLECTION_WRITE") continue
                if (chromeIds == null) chromeIds = devices.list(token)
                    .filter { it.platform == "CHROME_EXTENSION" }.mapTo(mutableSetOf()) { it.id }
                if (row.senderDeviceId !in chromeIds) {
                    Log.w("ClemSync", "reflection discarded reason=sender_removed")
                    inbox.delete(row.id)
                    continue
                }
                val recordId = try {
                    apply(json)
                } catch (_: IllegalArgumentException) {
                    null
                } catch (_: JSONException) {
                    null
                } catch (_: java.time.DateTimeException) {
                    null
                }
                if (recordId == null) {
                    Log.w("ClemSync", "reflection discarded reason=invalid_payload")
                    inbox.delete(row.id)
                    continue
                }
                sendReceipt(userId, token, phoneDeviceId, row.senderDeviceId, recordId)
                inbox.delete(row.id)
            }
        }
    }

    private suspend fun apply(json: JSONObject): String {
        require(json.get("version") is Number && json.getInt("version") == 1)
        require(json.get("id") is String && json.get("recordType") is String && json.get("occurredAt") is String)
        val id = UUID.fromString(json.getString("id")).toString()
        val timestamp = Instant.parse(json.getString("occurredAt"))
        require(timestamp >= Instant.parse("2000-01-01T00:00:00Z") &&
            timestamp <= Instant.now().plus(1, ChronoUnit.DAYS))
        val fields = json.keys().asSequence().toSet()
        when (json.getString("recordType")) {
            "CHECK_IN" -> {
                require(fields == setOf("version", "type", "id", "recordType", "occurredAt", "contextCode", "moodCode"))
                require(json.get("contextCode") is String && json.get("moodCode") is String)
                val context = json.getString("contextCode")
                val mood = json.getString("moodCode")
                require(context in setOf("ALONE", "FRIENDS", "WORK", "HOBBY"))
                require(mood in setOf("AWFUL", "MEH", "OKAY", "GOOD"))
                checkIns.createIfAbsent(CheckIn(id = id, promptCode = "REFLECTION", contextCode = context,
                    moodCode = mood, occurredAt = timestamp, isPrivate = true))
            }
            "JOURNAL" -> {
                require(fields == setOf("version", "type", "id", "recordType", "occurredAt", "entryDate", "body", "isPrivate"))
                require(json.get("entryDate") is String && json.get("body") is String)
                val date = LocalDate.parse(json.getString("entryDate"))
                require(date in LocalDate.of(2000, 1, 1)..LocalDate.now().plusDays(2))
                val body = json.getString("body")
                require(body.isNotBlank() && body == body.trim() && body.length <= 8_000)
                require(json.get("isPrivate") is Boolean)
                journal.createIfAbsent(JournalEntry(id = id, entryDate = date, body = body,
                    isPrivate = json.getBoolean("isPrivate"), createdAt = timestamp, updatedAt = timestamp))
            }
            "NUDGE_RESPONSE" -> {
                require(fields == setOf("version", "type", "id", "recordType", "occurredAt",
                    "patternEventId", "site", "choice"))
                require(json.get("patternEventId") is String && json.get("site") is String && json.get("choice") is String)
                val eventId = UUID.fromString(json.getString("patternEventId")).toString()
                val site = json.getString("site")
                require(site.length in 1..253 && site.contains('.') && site.matches(Regex("[a-z0-9.-]+"))
                    && !site.startsWith('.') && !site.endsWith('.') && !site.contains(".."))
                val choice = json.getString("choice")
                require(choice == "CONTINUE" || choice == "TAKE_BREAK")
                val answer = if (choice == "CONTINUE") "Continued intentionally after a browser prompt for $site"
                    else "Chose a break after a browser prompt for $site"
                val related = patterns.find(eventId)?.takeIf {
                    it.appId == "CHROME_EXTENSION:$site" &&
                        (it.ruleVersion == "chrome-1" || it.ruleVersion == "chrome-demo-1")
                }
                checkIns.createIfAbsent(CheckIn(id = id, promptCode = "BROWSER_PAUSE",
                    patternEventId = related?.id, answerText = answer,
                    occurredAt = timestamp, isPrivate = true))
            }
            else -> throw IllegalArgumentException("Unknown reflection record")
        }
        return id
    }

    private suspend fun sendReceipt(userId: String, token: String, phoneId: String, browserId: String, recordId: String) {
        val prefs = context.getSharedPreferences("reflection_receipts", Context.MODE_PRIVATE)
        val key = "$userId:$browserId:$recordId"
        val envelope = prefs.getString(key, null)?.let(::JSONObject) ?: run {
            val id = UUID.randomUUID().toString()
            val payload = JSONObject().put("version", 1).put("type", "REFLECTION_APPLIED")
                .put("id", recordId).put("appliedAt", Instant.now().toString())
            val encrypted = keys.encrypt(userId, id, phoneId, browserId, payload.toString().toByteArray(Charsets.UTF_8))
            JSONObject().put("id", id).put("nonce", encrypted.nonce).put("ciphertext", encrypted.ciphertext).also {
                check(prefs.edit().putString(key, it.toString()).commit()) { "Could not save reflection receipt" }
            }
        }
        relay.upload(token, envelope.getString("id"), browserId,
            EncryptedRelayPayload(envelope.getString("nonce"), envelope.getString("ciphertext")))
        check(prefs.edit().remove(key).commit()) { "Could not finish reflection receipt" }
    }
}
