package com.example.android_client.today

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import com.example.android_client.R
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.EmptyState

@Composable
fun TodayScreen(onOpenSettings: () -> Unit) {
    ClemScreen(
        title = "Today",
        actions = {
            IconButton(onClick = onOpenSettings) {
                Icon(painterResource(R.drawable.ic_settings), contentDescription = "Settings")
            }
        },
    ) {
        EmptyState(R.drawable.ic_today, "Nothing to show yet",
            "Once I start noticing your habits, the time you win back shows up here.")
    }
}
