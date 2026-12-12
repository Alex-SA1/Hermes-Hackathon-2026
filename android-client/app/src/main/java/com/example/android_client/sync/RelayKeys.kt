package com.example.android_client.sync

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import org.json.JSONArray
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Owns the readable relay key on Android. The server sees only a public key and an encrypted handoff. */
class RelayKeys(context: Context) {
    private val preferences = context.getSharedPreferences("relay_keys", Context.MODE_PRIVATE)
    private val random = SecureRandom()

    @Synchronized
    fun wrapFor(userId: String, pairingId: String, browserPublicKey: String): String {
        val browser = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(decode(browserPublicKey)))
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"))
        val phone = generator.generateKeyPair()
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(phone.private)
        agreement.doPhase(browser, true)
        val wrapKey = hkdf(agreement.generateSecret(), pairingId)
        val nonce = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(wrapKey, "AES"), GCMParameterSpec(128, nonce))
        cipher.updateAAD(pairingId.toByteArray(Charsets.UTF_8))
        val wrapped = cipher.doFinal(accountKey(userId))
        return JSONObject().put("version", 1).put("phonePublicKey", encode(phone.public.encoded))
            .put("nonce", encode(nonce)).put("ciphertext", encode(wrapped)).toString()
    }

    fun decrypt(userId: String, id: String, senderId: String, recipientId: String,
                nonce: String, ciphertext: String): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(accountKey(userId), "AES"),
            GCMParameterSpec(128, decode(nonce)))
        cipher.updateAAD("$id:$senderId:$recipientId".toByteArray(Charsets.UTF_8))
        return cipher.doFinal(decode(ciphertext))
    }

    fun encrypt(userId: String, id: String, senderId: String, recipientId: String,
                payload: ByteArray): EncryptedRelayPayload {
        require(payload.size <= 256_000) { "Relay payload is too large" }
        val nonce = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(accountKey(userId), "AES"),
            GCMParameterSpec(128, nonce))
        cipher.updateAAD("$id:$senderId:$recipientId".toByteArray(Charsets.UTF_8))
        return EncryptedRelayPayload(encode(nonce), encode(cipher.doFinal(payload)))
    }

    fun rememberApproved(userId: String, pairingId: String, displayName: String, envelope: String) {
        val fingerprint = fingerprint(JSONObject(envelope).getString("phonePublicKey"))
        val key = "$userId:approved"
        synchronized(keyLock) {
            val existing = JSONArray(preferences.getString(key, "[]"))
            val updated = JSONArray().put(JSONObject().put("pairingId", pairingId)
                .put("displayName", displayName).put("fingerprint", fingerprint))
            for (index in 0 until existing.length()) {
                val old = existing.getJSONObject(index)
                if (old.getString("pairingId") != pairingId && updated.length() < 5) updated.put(old)
            }
            check(preferences.edit().putString(key, updated.toString()).commit()) {
                "Could not save the approved phone key fingerprint"
            }
        }
    }

    fun approved(userId: String): List<ApprovedKey> {
        val rows = JSONArray(preferences.getString("$userId:approved", "[]"))
        return (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            ApprovedKey(row.getString("pairingId"), row.getString("displayName"), row.getString("fingerprint"))
        }
    }

    private fun accountKey(userId: String): ByteArray = synchronized(keyLock) {
        preferences.getString(userId, null)?.let { stored ->
            val bytes = decode(stored)
            require(bytes.size > 12)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, storageKey(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            return@synchronized cipher.doFinal(bytes.copyOfRange(12, bytes.size))
        }
        val key = ByteArray(32).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, storageKey())
        check(preferences.edit().putString(userId, encode(cipher.iv + cipher.doFinal(key))).commit()) {
            "Could not save this account's relay key"
        }
        key
    }

    private fun storageKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("clem_relay_storage", null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder("clem_relay_storage",
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return generator.generateKey()
    }

    private fun hkdf(secret: ByteArray, pairingId: String): ByteArray {
        val extract = Mac.getInstance("HmacSHA256")
        extract.init(SecretKeySpec(pairingId.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val prk = extract.doFinal(secret)
        val expand = Mac.getInstance("HmacSHA256")
        expand.init(SecretKeySpec(prk, "HmacSHA256"))
        return expand.doFinal("clem-pairing-v1".toByteArray(Charsets.UTF_8) + byteArrayOf(1)).copyOf(32)
    }

    companion object {
        private val keyLock = Any()
        fun fingerprint(publicKey: String): String = MessageDigest.getInstance("SHA-256")
            .digest(decode(publicKey)).take(6).joinToString("") { "%02x".format(it) }
        private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        private fun decode(value: String): ByteArray = Base64.decode(value,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}

data class ApprovedKey(val pairingId: String, val displayName: String, val fingerprint: String)
data class EncryptedRelayPayload(val nonce: String, val ciphertext: String)
