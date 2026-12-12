package com.example.android_client.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val HOBBY_PRESETS = listOf("Guitar", "Reading", "Exercise", "Drawing", "Cooking", "Walk")

/**
 * Shared dialog contract for logging a hobby/swap activity (used by Today and reusable by Swaps / Track J).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HobbyLogDialog(
    initialActivity: String = "",
    initialMinutes: Int = 20,
    onDismiss: () -> Unit,
    onSave: (activity: String, minutes: Int) -> Unit,
) {
    var activity by rememberSaveable(initialActivity) { mutableStateOf(initialActivity) }
    var minutes by rememberSaveable(initialMinutes) { mutableStateOf(initialMinutes.coerceIn(1, 240).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log a hobby") },
        text = {
            Column {
                Text("What did you do instead?")
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    HOBBY_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = activity.equals(preset, ignoreCase = true),
                            onClick = { activity = preset },
                            label = { Text(preset) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = activity,
                    onValueChange = { activity = it },
                    label = { Text("Activity") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter(Char::isDigit).take(3) },
                    label = { Text("Minutes spent") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = activity.isNotBlank() && (minutes.toIntOrNull() ?: 0) in 1..240,
                onClick = {
                    val duration = minutes.toIntOrNull() ?: return@TextButton
                    onSave(activity.trim(), duration)
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
