package com.example.android_client.swaps

internal data class SwapIdea(
    val code: String,
    val title: String,
    val symbol: String,
    val minutes: Int,
    val subtitle: String,
)

/** Shared phone catalogue used by the Android screen and its encrypted browser summary. */
internal fun buildSwapCatalog(goalActivity: String?, topWatchedApp: String?): List<SwapIdea> = buildList {
    val goal = goalActivity?.trim().orEmpty()
    add(if (goal.isNotEmpty()) {
        SwapIdea("GOAL", goal, "♫", 15, "15 min · goal: $goal")
    } else {
        SwapIdea("GUITAR", "Play guitar", "♫", 15, "15 min · creative break")
    })
    add(SwapIdea("READ", "Read 10 pages", "▤", 10,
        if (topWatchedApp != null) "10 min · instead of $topWatchedApp" else "10 min · quiet reset"))
    add(SwapIdea("WALK", "Walk around the block", "✦", 10, "10 min · get moving"))
    add(SwapIdea("WATER", "Drink water & stretch", "✿", 5, "5 min · quick reset"))
    add(SwapIdea("CALL", "Call someone", "☎", 10, "10 min · real connection"))
}

/** A completed choice becomes the suggestion; ties keep the catalogue order. */
internal fun suggestedSwapCode(catalog: List<SwapIdea>, counts: Map<String, Int>): String? = catalog
    .filter { (counts[it.code] ?: 0) > 0 }
    .maxByOrNull { counts[it.code] ?: 0 }?.code
