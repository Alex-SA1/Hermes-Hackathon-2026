package com.example.android_client.core.navigation

import androidx.annotation.DrawableRes
import com.example.android_client.R

/** The four tabs of the bottom bar, in order. */
enum class TopLevelDestination(
    val route: String,
    val label: String,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val selectedIcon: Int,
) {
    TODAY("today", "Today", R.drawable.ic_today, R.drawable.ic_today_filled),
    SWAPS("swaps", "Swaps", R.drawable.ic_swaps, R.drawable.ic_swaps_filled),
    JOURNAL("journal", "Journal", R.drawable.ic_journal, R.drawable.ic_journal_filled),
    BADGES("badges", "Badges", R.drawable.ic_badges, R.drawable.ic_badges_filled),
}
