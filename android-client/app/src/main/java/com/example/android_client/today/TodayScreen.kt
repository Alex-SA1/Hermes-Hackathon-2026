package com.example.android_client.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.android_client.R
import com.example.android_client.dashboard.DashboardUiState
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.theme.Mint
import com.example.android_client.ui.theme.PeachSelected

@Composable
fun TodayScreen(
    state: DashboardUiState, onOpenSettings: () -> Unit, onSaveGoal: (String, Int) -> Unit,
    onResisted: () -> Unit, onSwap: (String, Int) -> Unit, onClearError: () -> Unit,
) {
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    var activity by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("20") }
    val summary = state.summary
    ClemScreen(title = "Today", actions = {
        IconButton(onClick = onOpenSettings) {
            Icon(painterResource(R.drawable.ic_settings), contentDescription = "Settings")
        }
    }) {
        if (state.loading || summary == null) {
            Text("Finding your moments…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("Time reclaimed this week", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(formatMinutes(summary.reclaimedMinutes), style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    val goal = state.settings.goalActivity
                    Text(if (goal == null) "What would you like to make time for?"
                        else "Enough for ${summary.goalEquivalent ?: 0} $goal ${if (summary.goalEquivalent == 1) "session" else "sessions"}",
                        style = MaterialTheme.typography.bodyLarge)
                    Text("From alternative activities you logged. No guessed screen time.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = {
                        activity = goal.orEmpty(); minutes = (state.settings.goalSessionMinutes ?: 20).toString(); dialog = "goal"
                    }) { Text(if (goal == null) "Set a goal" else "Edit goal") }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard("Urges resisted", summary.urgesResisted, PeachSelected, Modifier.weight(1f))
                MetricCard("Habit swaps", summary.swaps, Mint, Modifier.weight(1f))
            }
            Spacer(Modifier.height(20.dp))
            Text("Capture a choice", style = MaterialTheme.typography.titleLarge)
            Text("Log only what really happened. These moments stay on this phone.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onResisted, modifier = Modifier.weight(1f)) {
                    Text(if (state.latestLoopId == null) "I paused an urge" else "I left this loop")
                }
                Button(onClick = {
                    activity = state.settings.goalActivity.orEmpty(); minutes = "20"; dialog = "swap"
                }, modifier = Modifier.weight(1f)) { Text("Log a swap") }
            }
            Spacer(Modifier.height(24.dp))
            Text("Last two weeks", style = MaterialTheme.typography.titleLarge)
            Text("Detected patterns, day by day", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            val maxCount = (summary.trend.maxOfOrNull { it.patterns } ?: 0).coerceAtLeast(1)
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom) {
                    summary.trend.forEach { day ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (day.patterns == 0) "" else day.patterns.toString(),
                                style = MaterialTheme.typography.labelSmall)
                            Box(Modifier.fillMaxWidth().height((8 + day.patterns * 56 / maxCount).dp)
                                .semantics { contentDescription = "${day.date}: ${day.patterns} patterns" }
                                .background(if (day.patterns == 0) MaterialTheme.colorScheme.outlineVariant
                                else MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(summary.trend.first().date.toString(), style = MaterialTheme.typography.labelSmall)
                Text(summary.trend.last().date.toString(), style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(8.dp))
            Text("This week: ${summary.currentWeekPatterns} noticed · Last week: ${summary.previousWeekPatterns} noticed",
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(24.dp))
            Text("High-risk app trend", style = MaterialTheme.typography.titleLarge)
            Text("Time in classified high-risk apps over the last two weeks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (summary.highRiskTrends.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("No high-risk app sessions recorded yet. Usage Access and app classes are in Settings.")
            }
            summary.highRiskTrends.forEach { app ->
                Spacer(Modifier.height(8.dp))
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(app.appName, style = MaterialTheme.typography.titleMedium)
                        Text("Last 7 days: ${formatMinutes(app.recentWeekMinutes)} · Previous 7: ${formatMinutes(app.previousWeekMinutes)}",
                            style = MaterialTheme.typography.bodySmall)
                        val maxMinutes = app.dailyMinutes.maxOrNull()?.coerceAtLeast(1) ?: 1
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.Bottom) {
                            app.dailyMinutes.forEachIndexed { index, value ->
                                Box(Modifier.weight(1f).height((8 + value * 40 / maxMinutes).dp)
                                    .semantics {
                                        contentDescription = "${summary.trend[index].date}: ${formatMinutes(value)} in ${app.appName}"
                                    }
                                    .background(if (value == 0) MaterialTheme.colorScheme.outlineVariant
                                        else MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("Tricky hours", style = MaterialTheme.typography.titleLarge)
            Text(if (summary.peakHours.isEmpty()) "No patterns recorded yet." else
                summary.peakHours.joinToString("  ·  ") { (hour, count) ->
                    "${"%02d".format(hour)}:00 · $count ${if (count == 1) "pattern" else "patterns"}"
                }, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(24.dp))
            Text("Your records", style = MaterialTheme.typography.titleLarge)
            if (summary.records.isEmpty()) Text("Your first recorded moment will appear here.")
            summary.records.forEach { record ->
                Spacer(Modifier.height(8.dp))
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(record.label, style = MaterialTheme.typography.titleSmall)
                            Text(record.whenLabel, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(record.value.toString(), style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (dialog != null) {
        val isGoal = dialog == "goal"
        AlertDialog(onDismissRequest = { dialog = null },
            title = { Text(if (isGoal) "Your goal" else "Log an activity") },
            text = {
                Column {
                    Text(if (isGoal) "What would an extra session look like?" else "What did you do instead?")
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(activity, { activity = it }, label = { Text("Activity") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit).take(3) },
                        label = { Text(if (isGoal) "Minutes per session" else "Minutes spent") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = activity.isNotBlank() && (minutes.toIntOrNull() ?: 0) in 1..240,
                    onClick = {
                        val duration = minutes.toIntOrNull() ?: return@TextButton
                        if (isGoal) onSaveGoal(activity, duration) else onSwap(activity, duration)
                        dialog = null
                    }) { Text("Save") }
            }, dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } })
    }
    if (state.error != null) AlertDialog(onDismissRequest = onClearError,
        title = { Text("Couldn't save") }, text = { Text(state.error) },
        confirmButton = { TextButton(onClick = onClearError) { Text("OK") } })
}

@Composable
private fun MetricCard(title: String, value: Int, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Surface(modifier = modifier, color = color, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(value.toString(), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("This week", style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun formatMinutes(minutes: Int) = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60}h"
    else -> "${minutes / 60}h ${minutes % 60}m"
}
