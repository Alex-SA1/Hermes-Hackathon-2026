package com.example.android_client.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePreferencesTest {

    @Test
    fun `defaults to light mode when no preference is saved`() {
        var stored = false
        val preferences = ThemePreferences(
            readDarkMode = { stored },
            writeDarkMode = { stored = it },
        )

        assertFalse(preferences.darkMode.value)
    }

    @Test
    fun `toggling dark mode updates state and persists across instances`() {
        var stored = false
        val preferences = ThemePreferences(
            readDarkMode = { stored },
            writeDarkMode = { stored = it },
        )

        preferences.setDarkMode(true)
        assertTrue(preferences.darkMode.value)
        assertTrue(stored)

        val reloaded = ThemePreferences(
            readDarkMode = { stored },
            writeDarkMode = { stored = it },
        )
        assertTrue(reloaded.darkMode.value)

        reloaded.setDarkMode(false)
        assertFalse(reloaded.darkMode.value)
        assertFalse(stored)
    }

    @Test
    fun `light and dark color schemes use their respective warm palettes`() {
        val light = clemColorScheme(darkTheme = false)
        val dark = clemColorScheme(darkTheme = true)

        assertEquals(WarmBackground, light.background)
        assertEquals(Clementine, light.primary)
        assertEquals(DarkBackground, dark.background)
        assertEquals(DarkPrimary, dark.primary)

        assertEquals(WarningContainer, clemExtendedColors(darkTheme = false).warningContainer)
        assertEquals(DarkWarningContainer, clemExtendedColors(darkTheme = true).warningContainer)
    }
}
