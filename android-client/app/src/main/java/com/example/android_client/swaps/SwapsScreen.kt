package com.example.android_client.swaps

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.android_client.R
import com.example.android_client.dashboard.DashboardUiState
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.EmptyState

@Composable
fun SwapsScreen(state: DashboardUiState) {
    ClemScreen(title = "Swaps") {
        if (state.loading) {
            Text("Finding your swaps…")
        } else if (state.recentSwaps.isEmpty()) {
            EmptyState(R.drawable.ic_swaps, "No swaps yet",
                "When you try something instead of scrolling, log it on Today. It will show up here.")
        } else {
            Text("What you made room for", style = MaterialTheme.typography.titleLarge)
            Text("Activities you logged, newest first.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            state.recentSwaps.forEach { swap ->
                Spacer(Modifier.height(8.dp))
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(swap.activity, style = MaterialTheme.typography.titleMedium)
                        Text("${swap.minutes} min · ${swap.date}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
