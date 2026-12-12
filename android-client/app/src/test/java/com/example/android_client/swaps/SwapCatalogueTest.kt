package com.example.android_client.swaps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SwapCatalogueTest {
    @Test fun recommendationNeedsACompletedQuickSwap() {
        assertNull(SwapCatalogue.suggestedCode(emptyMap()))
        assertNull(SwapCatalogue.suggestedCode(mapOf("WATER" to 0)))
        assertEquals("WALK", SwapCatalogue.suggestedCode(mapOf("STRETCH" to 2, "WALK" to 5)))
    }

    @Test fun tiesKeepTheCatalogueOrder() {
        assertEquals("STRETCH", SwapCatalogue.suggestedCode(mapOf("STRETCH" to 3, "WATER" to 3)))
    }
}
