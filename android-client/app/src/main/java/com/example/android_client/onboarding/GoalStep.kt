package com.example.android_client.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

private data class GoalPreset(val label: String, val icon: ImageVector)

private val GOAL_PRESETS = listOf(
    GoalPreset("Learn guitar", Icons.Rounded.MusicNote),
    GoalPreset("Read more", Icons.AutoMirrored.Rounded.MenuBook),
    GoalPreset("Sleep earlier", Icons.Rounded.Nightlight),
    GoalPreset("See friends", Icons.Rounded.Group),
    GoalPreset("Move more", Icons.AutoMirrored.Rounded.DirectionsRun),
    GoalPreset("Study", Icons.Rounded.School),
    GoalPreset("Make things", Icons.Rounded.Palette),
)

@Composable
fun GoalStep(goalActivity: String, onSelect: (String) -> Unit) {
    Column {
        Text("What would you do with an extra hour a day?",
            style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Text("This is your goal. Every minute you win back goes towards it on your home screen.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = goalActivity,
            onValueChange = onSelect,
            label = { Text("Your goal") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        Text("OR PICK ONE", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GOAL_PRESETS.forEach { preset ->
                val selected = preset.label == goalActivity
                FilterChip(
                    selected = selected,
                    onClick = { onSelect(preset.label) },
                    label = { Text(preset.label) },
                    leadingIcon = {
                        Icon(if (selected) Icons.Rounded.Check else preset.icon, contentDescription = null,
                            modifier = Modifier.height(FilterChipDefaults.IconSize))
                    },
                )
            }
        }
    }
}
