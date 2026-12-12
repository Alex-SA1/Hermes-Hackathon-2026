package com.example.android_client.swaps

import androidx.compose.runtime.Composable
import com.example.android_client.R
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.EmptyState

@Composable
fun SwapsScreen() {
    ClemScreen(title = "Swaps") {
        EmptyState(R.drawable.ic_swaps, "No swaps yet",
            "Swaps are small things to do instead of scrolling. The ones you try will show up here.")
    }
}
