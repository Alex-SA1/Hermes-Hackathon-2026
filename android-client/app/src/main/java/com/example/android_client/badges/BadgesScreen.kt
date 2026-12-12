package com.example.android_client.badges

import androidx.compose.runtime.Composable
import com.example.android_client.R
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.EmptyState

@Composable
fun BadgesScreen() {
    ClemScreen(title = "Badges") {
        EmptyState(R.drawable.ic_badges, "No badges yet",
            "Badges celebrate bouncing back, not being perfect.")
    }
}
