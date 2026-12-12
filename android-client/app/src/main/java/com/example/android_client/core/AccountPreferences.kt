package com.example.android_client.core

import android.content.Context
import java.time.LocalDate

/** A few dates per account that don't need a table. The sample data has its own, like its own database. */
class AccountPreferences(context: Context, private val account: String) {
    private val preferences = context.getSharedPreferences("account_values", Context.MODE_PRIVATE)

    fun date(name: String): LocalDate? =
        preferences.getLong(key(name), MISSING).takeIf { it != MISSING }?.let(LocalDate::ofEpochDay)

    fun setDate(name: String, date: LocalDate?) = preferences.edit().run {
        if (date == null) remove(key(name)) else putLong(key(name), date.toEpochDay())
        apply()
    }

    fun flag(name: String): Boolean = preferences.getBoolean(key(name), false)

    fun setFlag(name: String, value: Boolean) = preferences.edit().putBoolean(key(name), value).apply()

    fun clear() = preferences.edit().run {
        preferences.all.keys.filter { it.startsWith(key("")) }.forEach(::remove)
        apply()
    }

    private fun key(name: String) = "$account/$name"

    private companion object {
        const val MISSING = Long.MIN_VALUE
    }
}
