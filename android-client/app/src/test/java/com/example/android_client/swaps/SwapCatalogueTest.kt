package com.example.android_client.swaps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SwapCatalogueTest {
    @Test fun recommendationNeedsACompletedQuickSwap() {
        val catalog = buildSwapCatalog(null, null)
        assertNull(suggestedSwapCode(catalog, emptyMap()))
        assertNull(suggestedSwapCode(catalog, mapOf("WATER" to 0)))
        assertEquals("WALK", suggestedSwapCode(catalog, mapOf("READ" to 2, "WALK" to 5)))
    }

    @Test fun tiesKeepTheCatalogueOrder() {
        assertEquals("READ", suggestedSwapCode(buildSwapCatalog(null, null), mapOf("READ" to 3, "WATER" to 3)))
    }
}
