package com.example.android_client.swaps

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.android_client.dashboard.DashboardUiState
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.sync.SyncScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun SwapsScreen(completions: SwapCompletions, state: DashboardUiState) {
    val records by remember(completions) { completions.observeCounts() }.collectAsStateWithLifecycle(emptyList())
    val counts = records.associate { it.swapCode to it.completions }
    val suggestion = SwapCatalogue.suggestedCode(counts)
    val labels = SwapCatalogue.ideas.associate { it.code to it.label }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }

    ClemScreen(title = "Swaps") {
        Text("Quick swaps", style = MaterialTheme.typography.titleLarge)
        if (suggestion != null) {
            Text("Suggested swap: ${labels.getValue(suggestion)}")
        } else {
            Text("Try a small activity instead of scrolling. Your most-completed swap will appear here.")
        }
        SwapCatalogue.ideas.forEach { (code, label) ->
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
            Text("${counts[code] ?: 0} completed")
            Button(enabled = !saving, onClick = {
                saving = true
                error = false
                scope.launch {
                    try {
                        completions.complete(code)
                        runCatching { SyncScheduler.signal(context) }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        error = true
                    } finally {
                        saving = false
                    }
                }
            }) { Text("Mark $label complete") }
        }
        if (error) Text("Couldn't save your swap. Try again.", color = MaterialTheme.colorScheme.error)

        Spacer(Modifier.height(24.dp))
        Text("Timed activities", style = MaterialTheme.typography.titleLarge)
        Text("What you made room for")
        Text("Activities logged on Today count toward reclaimed time and badges.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (state.recentSwaps.isEmpty()) {
            Text(if (state.loading) "Finding your activities…" else "No timed activities yet.")
        } else {
            state.recentSwaps.forEach { swap ->
                Spacer(Modifier.height(8.dp))
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(swap.activity, style = MaterialTheme.typography.titleMedium)
                        Text("${swap.minutes} min · ${swap.date}")
                    }
                }
            }
        }
    }
}
