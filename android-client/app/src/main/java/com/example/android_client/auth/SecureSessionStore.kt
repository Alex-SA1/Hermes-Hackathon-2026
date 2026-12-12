package com.example.android_client.auth

import android.content.Context
import android.util.Base64
import com.example.android_client.core.security.KeystoreBox

class SecureSessionStore(context: Context) {
    private val preferences = context.getSharedPreferences("session", Context.MODE_PRIVATE)
    private val box = KeystoreBox("clem_session_key")

    fun save(token: String) {
        val locked = box.lock(token.toByteArray(Charsets.UTF_8))
        preferences.edit().putString("token", Base64.encodeToString(locked, Base64.NO_WRAP)).apply()
    }

    fun read(): String? {
        val stored = preferences.getString("token", null) ?: return null
        return try {
            String(box.unlock(Base64.decode(stored, Base64.DEFAULT)), Charsets.UTF_8)
        } catch (_: Exception) {
            clear()
            null
        }
    }

    /** Who the saved session belongs to, so the app can open without asking the server. */
    fun saveUser(user: RegisteredUser) {
        preferences.edit()
            .putString("user_id", user.id)
            .putString("user_name", user.displayName)
            .putString("user_email", user.email)
            .apply()
    }

    fun readUser(): RegisteredUser? {
        val id = preferences.getString("user_id", null) ?: return null
        val name = preferences.getString("user_name", null) ?: return null
        return RegisteredUser(id, name, preferences.getString("user_email", null))
    }

    fun clear() {
        preferences.edit().clear().apply()
    }
}
