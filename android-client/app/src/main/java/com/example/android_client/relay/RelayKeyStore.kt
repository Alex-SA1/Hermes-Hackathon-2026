package com.example.android_client.relay

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.android_client.core.security.KeystoreBox
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * The key an account's devices share. The phone makes it; the server never gets it.
 *
 * Unlike a Keystore key it has to be shareable, because a paired device needs a copy. So it is kept in
 * private preferences, locked with a Keystore key that can't leave the phone.
 */
class RelayKeyStore(context: Context) {
    private val preferences = context.getSharedPreferences("relay_keys", Context.MODE_PRIVATE)
    private val box = KeystoreBox("clem_relay_key")

    fun keyFor(userId: String): SecretKey = synchronized(lock) { saved(userId) ?: create(userId) }

    private fun saved(userId: String): SecretKey? {
        val stored = preferences.getString(userId, null) ?: return null
        return try {
            SecretKeySpec(box.unlock(Base64.decode(stored, Base64.NO_WRAP)), "AES")
        } catch (_: AEADBadTagException) {
            // Locked with a Keystore key that no longer exists, so it can't be recovered and devices have
            // to be paired again. Any other error may pass, so it is thrown and the key is kept.
            Log.e("ClemRelay", "relay key unreadable, creating a new one")
            null
        }
    }

    private fun create(userId: String): SecretKey {
        val key = ByteArray(KEY_BYTES).also(SecureRandom()::nextBytes)
        check(preferences.edit().putString(userId, Base64.encodeToString(box.lock(key), Base64.NO_WRAP)).commit()) {
            "Could not save the relay key"
        }
        return SecretKeySpec(key, "AES")
    }

    private companion object {
        const val KEY_BYTES = 32
        val lock = Any()
    }
}
