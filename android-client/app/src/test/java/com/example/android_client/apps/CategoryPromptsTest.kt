package com.example.android_client.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryPromptsTest {

    @Test
    fun `video apps are never asked about replying to someone`() {
        val reasons = CategoryPrompts.intentionReasons(AppCategories.VIDEO)
        assertFalse(reasons.any { it.contains("reply", ignoreCase = true) })
        assertTrue("Watch one thing" in reasons)
    }

    @Test
    fun `messaging apps keep the reply reason`() {
        assertTrue("Reply to someone" in CategoryPrompts.intentionReasons(AppCategories.MESSAGING))
    }

    @Test
    fun `every category offers four reasons ending with not sure`() {
        listOf(
            AppCategories.SOCIAL, AppCategories.VIDEO, AppCategories.MESSAGING, AppCategories.WORK,
            AppCategories.MONEY, AppCategories.BROWSER, AppCategories.GAME, AppCategories.NEWS,
            AppCategories.SHOPPING, AppCategories.OTHER, null, "SOMETHING_NEW",
        ).forEach { code ->
            val reasons = CategoryPrompts.intentionReasons(code)
            assertEquals(4, reasons.size)
            assertEquals("Not sure", reasons.last())
        }
    }

    @Test
    fun `popular apps get the category from the Play audit`() {
        assertEquals(AppCategories.VIDEO, CategoryPrompts.fallbackCategory("ANDROID:com.google.android.youtube"))
        assertEquals(AppCategories.SOCIAL, CategoryPrompts.fallbackCategory("ANDROID:com.zhiliaoapp.musically"))
        assertEquals(AppCategories.MESSAGING, CategoryPrompts.fallbackCategory("ANDROID:com.whatsapp"))
        assertEquals(AppCategories.GAME, CategoryPrompts.fallbackCategory("ANDROID:com.roblox.client"))
        assertEquals(AppCategories.SHOPPING, CategoryPrompts.fallbackCategory("ANDROID:com.einnovation.temu"))
        assertEquals(AppCategories.OTHER, CategoryPrompts.fallbackCategory("ANDROID:com.spotify.music"))
    }
}
