package com.example.android_client.swaps

import com.example.android_client.dashboard.ProgressAction
import com.example.android_client.dashboard.ProgressActionType
import com.example.android_client.dashboard.badgeProgressCelebration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SwapsTest {

    @Test
    fun `catalog highlights user goal and top watched app`() {
        val catalog = buildSwapCatalog(goalActivity = "Guitar course", topWatchedApp = "TikTok")

        assertEquals("Guitar course", catalog.first().title)
        assertTrue(catalog.first().subtitle.contains("goal: Guitar course"))
        assertTrue(catalog.any { it.subtitle.contains("instead of TikTok") })
    }

    @Test
    fun `what works for me ranks tried swaps by helpfulness and omits untried`() {
        val catalog = buildSwapCatalog(goalActivity = "Guitar", topWatchedApp = null)
        val stats = mapOf(
            "WALK" to SwapStat("WALK", tried = 3, helped = 1),
            "GOAL" to SwapStat("GOAL", tried = 5, helped = 4),
            "READ" to SwapStat("READ", tried = 5, helped = 3),
        )

        val ranked = rankSwapsForMe(catalog, stats)

        assertEquals(listOf("GOAL", "READ", "WALK"), ranked.map { it.first.code })
    }

    @Test
    fun `celebration copy tracks progress toward Swap Gardener`() {
        assertTrue(badgeProgressCelebration(0, "Guitar").contains("A New Route"))
        assertTrue(badgeProgressCelebration(2, "Guitar").contains("2 more"))
        assertTrue(badgeProgressCelebration(4, "Guitar").contains("Swap Gardener"))
    }

    @Test
    fun `habit swap records optional replaced app name`() {
        val swap = ProgressAction(
            type = ProgressActionType.HABIT_SWAP,
            occurredAt = Instant.EPOCH,
            activity = "Guitar",
            minutes = 30,
            replacedAppName = "TikTok",
        )
        assertEquals("TikTok", swap.replacedAppName)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `urge resisted cannot carry replaced app metadata`() {
        ProgressAction(
            type = ProgressActionType.URGE_RESISTED,
            occurredAt = Instant.EPOCH,
            replacedAppName = "TikTok",
        )
    }
}
