package com.example.android_client.relay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.GeneralSecurityException
import java.util.Base64
import javax.crypto.spec.SecretKeySpec

class EnvelopeCipherTest {
    private val id = "3f2504e0-4f89-41d3-9a0c-0305e82c3301"
    private val cipher = EnvelopeCipher(SecretKeySpec(ByteArray(32) { it.toByte() }, "AES"))
    private val message = """{"hello":"phone"}"""

    @Test
    fun whatGoesInComesOut() {
        assertEquals(message, String(cipher.decrypt(id, cipher.encrypt(id, message.toByteArray()))))
    }

    @Test
    fun theSameMessageNeverLooksTheSameTwice() {
        assertFalse(cipher.encrypt(id, message.toByteArray()).contentEquals(cipher.encrypt(id, message.toByteArray())))
    }

    /** Made with the browser's WebCrypto, which is what the Chrome extension will use. */
    @Test
    fun opensAnEnvelopeMadeByTheBrowser() {
        val payload = Base64.getDecoder().decode("AWRlZmdoaWprbG1ubzM5tgMVhTm8BEAvgLULD98/cEtL5hJo9BkG4Ned5uJMgg==")
        assertEquals(message, String(cipher.decrypt(id, payload)))
        assertEquals(message, String(cipher.decrypt(id.uppercase(), payload)))
    }

    @Test
    fun refusesChangedMovedOrForeignEnvelopes() {
        val payload = cipher.encrypt(id, message.toByteArray())
        val changed = payload.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
        val otherKey = EnvelopeCipher(SecretKeySpec(ByteArray(32), "AES"))

        assertThrows(GeneralSecurityException::class.java) { cipher.decrypt(id, changed) }
        assertThrows(GeneralSecurityException::class.java) { cipher.decrypt("another-id", payload) }
        assertThrows(GeneralSecurityException::class.java) { otherKey.decrypt(id, payload) }
        assertThrows(IllegalArgumentException::class.java) { cipher.decrypt(id, byteArrayOf(1, 2, 3)) }
        assertThrows(IllegalArgumentException::class.java) { cipher.decrypt(id, byteArrayOf(2) + payload.drop(1)) }
    }
}
