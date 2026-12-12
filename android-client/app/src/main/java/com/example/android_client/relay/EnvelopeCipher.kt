package com.example.android_client.relay

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts what travels through the relay, so the server only ever sees noise.
 *
 * Format, shared with the Chrome extension (see RELAY.md): one version byte, a 12-byte nonce, then
 * AES-256-GCM ciphertext with its tag. The envelope ID is authenticated too, so the server can't
 * pass one envelope off as another.
 */
class EnvelopeCipher(private val key: SecretKey) {
    fun encrypt(envelopeId: String, plaintext: ByteArray): ByteArray {
        val nonce = ByteArray(NONCE_BYTES).also(SecureRandom()::nextBytes)
        return byteArrayOf(VERSION) + nonce + cipher(Cipher.ENCRYPT_MODE, envelopeId, nonce).doFinal(plaintext)
    }

    /** Throws when the payload was changed, belongs to another envelope, or used another key. */
    fun decrypt(envelopeId: String, payload: ByteArray): ByteArray {
        require(payload.size > HEADER_BYTES && payload[0] == VERSION) { "Not a version $VERSION envelope" }
        val nonce = payload.copyOfRange(1, HEADER_BYTES)
        return cipher(Cipher.DECRYPT_MODE, envelopeId, nonce)
            .doFinal(payload, HEADER_BYTES, payload.size - HEADER_BYTES)
    }

    private fun cipher(mode: Int, envelopeId: String, nonce: ByteArray) =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, key, GCMParameterSpec(TAG_BITS, nonce))
            updateAAD("clem-relay-v$VERSION:${envelopeId.lowercase()}".toByteArray(Charsets.UTF_8))
        }

    private companion object {
        const val VERSION: Byte = 1
        const val NONCE_BYTES = 12
        const val HEADER_BYTES = 1 + NONCE_BYTES
        const val TAG_BITS = 128
    }
}
