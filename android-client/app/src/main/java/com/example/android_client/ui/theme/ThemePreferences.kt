package com.example.android_client.ui.theme

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Persists the app's appearance choice on this device. Light mode is the default. */
class ThemePreferences internal constructor(
    private val readDarkMode: () -> Boolean,
    private val writeDarkMode: (Boolean) -> Unit,
) {
    constructor(context: Context) : this(
        preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    private constructor(preferences: SharedPreferences) : this(
        readDarkMode = { preferences.getBoolean(KEY_DARK_MODE, false) },
        writeDarkMode = { enabled -> preferences.edit().putBoolean(KEY_DARK_MODE, enabled).apply() },
    )

    private val _darkMode = MutableStateFlow(readDarkMode())
    val darkMode: StateFlow<Boolean> = _darkMode.asStateFlow()

    fun setDarkMode(enabled: Boolean) {
        writeDarkMode(enabled)
        _darkMode.value = enabled
    }

    private companion object {
        const val PREFS_NAME = "theme_preferences"
        const val KEY_DARK_MODE = "dark_mode"
    }
}
