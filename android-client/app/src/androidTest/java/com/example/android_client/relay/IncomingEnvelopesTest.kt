package com.example.android_client.relay

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.android_client.core.AccountData
import com.example.android_client.core.database.ClementineDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.util.UUID
import javax.crypto.spec.SecretKeySpec

@RunWith(AndroidJUnit4::class)
class IncomingEnvelopesTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val cipher = EnvelopeCipher(SecretKeySpec(ByteArray(32) { 7 }, "AES"))
    private lateinit var database: ClementineDatabase
    private lateinit var data: AccountData
    private lateinit var incoming: IncomingEnvelopes

    @Before
    fun open() {
        database = Room.inMemoryDatabaseBuilder(context, ClementineDatabase::class.java).build()
        data = AccountData(database)
        incoming = IncomingEnvelopes(cipher, data)
    }

    @After
    fun close() = database.close()

    private fun message(severity: Int = 2, platform: String = "CHROME_EXTENSION") = """
        {"type":"PATTERN_EVENT",
         "app":{"platform":"$platform","externalAppId":"youtube.com","displayName":"YouTube"},
         "event":{"id":"8a6e0804-2bd0-4672-b79d-d97027f9071a","patternCode":"LONG_SCROLL",
                  "occurredAt":"2026-12-12T20:00:00Z","severity":$severity,"ruleVersion":"1",
                  "evidence":{"minutes":32}}}
    """

    private fun envelope(text: String): Envelope {
        val id = UUID.randomUUID().toString()
        return Envelope(id, cipher.encrypt(id, text.toByteArray()))
    }

    private suspend fun events() = data.patternEvents.observeBetween(Instant.EPOCH, Instant.parse("2100-01-01T00:00:00Z")).first()

    @Test
    fun aBrowserEventLandsInRoomOnceEvenIfDeliveredTwice() = runBlocking {
        incoming.apply(envelope(message()))
        incoming.apply(envelope(message()))

        val event = events().single()
        assertEquals("CHROME_EXTENSION:youtube.com", event.appId)
        assertEquals("LONG_SCROLL", event.patternCode)
        assertEquals("""{"minutes":32}""", event.evidence)
        assertEquals("YouTube", data.apps.observeAll().first().single().app.displayName)
    }

    @Test
    fun unreadableEnvelopesAreDroppedWithoutSavingAnything() = runBlocking {
        val good = envelope(message())
        incoming.apply(Envelope(UUID.randomUUID().toString(), good.payload))
        incoming.apply(Envelope(good.id, byteArrayOf(1, 2, 3)))
        incoming.apply(envelope("not json"))
        incoming.apply(envelope("""{"type":"SOMETHING_NEW"}"""))
        incoming.apply(envelope(message(severity = 9)))
        incoming.apply(envelope(message(platform = "FRIDGE")))

        assertTrue(events().isEmpty())
        assertTrue(data.apps.observeAll().first().isEmpty())
    }

    @Test
    fun aDatabaseErrorIsNotSwallowed() {
        database.close()
        assertThrows(Exception::class.java) { runBlocking { incoming.apply(envelope(message())) } }
    }

    @Test
    fun eachAccountKeepsItsOwnKeyAndItIsStoredLocked() {
        val first = UUID.randomUUID().toString()
        val second = UUID.randomUUID().toString()
        val preferences = context.getSharedPreferences("relay_keys", Context.MODE_PRIVATE)
        try {
            val key = RelayKeyStore(context).keyFor(first).encoded
            assertEquals(32, key.size)
            assertArrayEquals(key, RelayKeyStore(context).keyFor(first).encoded)
            assertFalse(key.contentEquals(RelayKeyStore(context).keyFor(second).encoded))
            val stored = android.util.Base64.decode(preferences.getString(first, null), android.util.Base64.NO_WRAP)
            assertFalse(stored.toList().windowed(key.size).contains(key.toList()))
        } finally {
            preferences.edit().remove(first).remove(second).commit()
        }
    }
}
