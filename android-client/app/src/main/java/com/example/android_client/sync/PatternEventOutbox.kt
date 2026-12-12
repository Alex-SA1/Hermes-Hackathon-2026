package com.example.android_client.sync

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/** Local detectors call this after applying their rule. The UUID survives every retry. */
class PatternEventOutbox(private val context: Context) {
    suspend fun enqueue(
        appPackage: String,
        appDisplayName: String,
        patternCode: String,
        occurredAtMillis: Long,
        severity: Int,
        ruleVersion: String,
        evidence: JSONObject = JSONObject(),
    ): String = withContext(Dispatchers.IO) {
        val store = SyncStore(context)
        val userId = store.activeUser() ?: error("Sign in before syncing pattern events")
        val id = UUID.randomUUID().toString()
        val timestamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(occurredAtMillis))
        val payload = JSONObject()
            .put("id", id)
            .put("app", JSONObject().put("platform", "ANDROID")
                .put("externalAppId", appPackage).put("displayName", appDisplayName))
            .put("patternCode", patternCode).put("occurredAt", timestamp)
            .put("severity", severity).put("ruleVersion", ruleVersion).put("evidence", evidence)
        store.queueEvent(userId, payload)
        SyncScheduler.signal(context)
        id
    }
}
