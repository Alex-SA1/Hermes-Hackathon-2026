package com.example.android_client.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private data class HobbyPreset(val label: String, val symbol: String)

private val HOBBY_GRID = listOf(
    HobbyPreset("Guitar", "♪"),
    HobbyPreset("Reading", "▤"),
    HobbyPreset("Exercise", "✦"),
    HobbyPreset("Drawing", "✎"),
    HobbyPreset("Cooking", "✿"),
    HobbyPreset("Board game", "◈"),
)

/** Encouraging message shown after logging a hobby/swap. */
fun badgeProgressCelebration(swapsCountBefore: Int, activity: String): String {
    val next = swapsCountBefore + 1
    val target = BadgeId.SWAP_GARDENER.target
    return when {
        next == 1 -> "First swap logged ($activity)! You unlocked A New Route."
        next < target -> "Logged $activity. ${target - next} more to unlock ${BadgeId.SWAP_GARDENER.title}."
        next == target -> "Logged $activity! You unlocked ${BadgeId.SWAP_GARDENER.title}!"
        else -> "Logged $activity. Nice choice!"
    }
}

/**
 * Full hobby/swap logging dialog shared between Today (Track G) and Swaps (Track J).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HobbyLogDialog(
    initialActivity: String = "",
    initialMinutes: Int = 20,
    availableApps: List<String> = emptyList(),
    initialReplacedApp: String? = null,
    swapsLoggedCount: Int = 0,
    onDismiss: () -> Unit,
    onSave: (activity: String, minutes: Int, replacedAppName: String?) -> Unit,
) {
    var activity by rememberSaveable(initialActivity) { mutableStateOf(initialActivity) }
    var minutes by rememberSaveable(initialMinutes) { mutableStateOf(initialMinutes.coerceIn(5, 240).toString()) }
    var replacedApp by rememberSaveable(initialReplacedApp) { mutableStateOf(initialReplacedApp) }
    val parsedMinutes = (minutes.toIntOrNull() ?: 20).coerceIn(5, 120)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log a hobby") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "WHAT DID YOU DO?",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                HOBBY_GRID.chunked(3).forEach { row ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { preset ->
                            val selected = activity.equals(preset.label, ignoreCase = true)
                            Surface(
                                onClick = { activity = preset.label },
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(preset.symbol, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        preset.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = activity,
                    onValueChange = { activity = it },
                    label = { Text("Activity") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "FOR HOW LONG?",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "${minutes.toIntOrNull() ?: 0} minutes",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Slider(
                    value = parsedMinutes.toFloat(),
                    onValueChange = { minutes = ((it / 5f).roundToInt() * 5).coerceIn(5, 120).toString() },
                    valueRange = 5f..120f,
                )
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter(Char::isDigit).take(3) },
                    label = { Text("Minutes spent") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (availableApps.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Instead of (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FilterChip(
                            selected = replacedApp == null,
                            onClick = { replacedApp = null },
                            label = { Text("None") },
                        )
                        availableApps.take(6).forEach { appName ->
                            FilterChip(
                                selected = replacedApp == appName,
                                onClick = { replacedApp = if (replacedApp == appName) null else appName },
                                label = { Text(appName) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                val nextCount = swapsLoggedCount + 1
                val remaining = (BadgeId.SWAP_GARDENER.target - nextCount).coerceAtLeast(0)
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(
                        text = if (remaining > 0)
                            "That'll be swap $nextCount. $remaining more for ${BadgeId.SWAP_GARDENER.title}."
                        else "Every swap adds to your reclaimed time.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = activity.isNotBlank() && (minutes.toIntOrNull() ?: 0) in 1..240,
                onClick = {
                    val duration = minutes.toIntOrNull() ?: return@TextButton
                    onSave(activity.trim(), duration, replacedApp)
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
