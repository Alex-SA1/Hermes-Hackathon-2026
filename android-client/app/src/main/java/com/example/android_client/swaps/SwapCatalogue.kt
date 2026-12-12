package com.example.android_client.swaps

data class SwapIdea(val code: String, val label: String)

/** Phone-owned quick swap choices shared by Android UI and encrypted browser summaries. */
object SwapCatalogue {
    val ideas = listOf(
        SwapIdea("STRETCH", "Stretch"),
        SwapIdea("WATER", "Drink water"),
        SwapIdea("WALK", "Take a short walk"),
    )

    /** A completed choice becomes the suggestion; ties keep the stable catalogue order. */
    fun suggestedCode(counts: Map<String, Int>): String? = ideas
        .filter { (counts[it.code] ?: 0) > 0 }
        .maxByOrNull { counts[it.code] ?: 0 }?.code
}
