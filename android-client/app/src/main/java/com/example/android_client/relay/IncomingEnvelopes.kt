package com.example.android_client.relay

import android.util.Log
import com.example.android_client.apps.AppPlatform
import com.example.android_client.apps.TrackedApp
import com.example.android_client.core.AccountData
import com.example.android_client.patterns.PatternEvent
import org.json.JSONException
import org.json.JSONObject
import java.security.GeneralSecurityException
import java.time.DateTimeException
import java.time.Instant

/** Opens envelopes from the user's other devices and merges what is inside into Room. */
class IncomingEnvelopes(private val cipher: EnvelopeCipher, private val data: AccountData) {

    /**
     * Returns normally once the envelope is dealt with and may be acknowledged. One we can't read is
     * logged and dropped: it will never become readable, and keeping it would block the ones behind it.
     * A database error is thrown instead, so the envelope stays on the server and is tried again.
     */
    suspend fun apply(envelope: Envelope) {
        val (app, event) = try {
            read(envelope)
        } catch (ex: Exception) {
            if (!ex.meansUnreadable()) throw ex
            Log.e("ClemRelay", "envelope dropped id=${envelope.id} type=${ex.javaClass.simpleName}")
            return
        }
        data.apps.save(app)
        data.patternEvents.record(event)
    }

    private fun read(envelope: Envelope): Pair<TrackedApp, PatternEvent> {
        val message = JSONObject(String(cipher.decrypt(envelope.id, envelope.payload), Charsets.UTF_8))
        require(message.getString("type") == "PATTERN_EVENT") { "Unknown message type" }
        val app = message.getJSONObject("app").let {
            TrackedApp(AppPlatform.valueOf(it.getString("platform")), it.getString("externalAppId"),
                it.getString("displayName"))
        }
        val event = message.getJSONObject("event").let {
            PatternEvent(
                id = it.getString("id"),
                appId = app.id,
                patternCode = it.getString("patternCode"),
                occurredAt = Instant.parse(it.getString("occurredAt")),
                severity = it.getInt("severity"),
                ruleVersion = it.getString("ruleVersion"),
                evidence = (it.optJSONObject("evidence") ?: JSONObject()).toString(),
            )
        }
        return app to event
    }

    private fun Exception.meansUnreadable() = this is GeneralSecurityException || this is JSONException ||
        this is IllegalArgumentException || this is DateTimeException
}
