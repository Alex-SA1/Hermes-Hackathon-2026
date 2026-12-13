package com.example.android_client.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.android_client.R
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.SectionCard
import com.example.android_client.ui.components.SectionTone

private enum class SettingsDialog { GOAL, NUDGES, CHALLENGES, PRIVACY }

/** Each feature adds its own row here when it has something to set. */
@Composable
fun SettingsScreen(
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    goalActivity: String? = null,
    goalSessionMinutes: Int? = null,
    onSaveGoal: (String, Int) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenDemoMode: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenPauseScreen: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenCoachDemo: (() -> Unit)?,
) {
    var activeDialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    var goalText by rememberSaveable(goalActivity) { mutableStateOf(goalActivity.orEmpty()) }
    var goalMinutesText by rememberSaveable(goalSessionMinutes) {
        mutableStateOf((goalSessionMinutes ?: 20).toString())
    }

    ClemScreen(title = "Settings", onBack = onBack) {
        SettingsToggleRow(
            icon = Icons.Rounded.DarkMode,
            title = "Dark mode",
            description = if (darkMode) "Using warm dark colors" else "Using warm light colors",
            checked = darkMode,
            onCheckedChange = onDarkModeChange,
        )

        Spacer(Modifier.height(12.dp))
        SectionCard(SectionTone.PROGRESS, Icons.Rounded.Person, "You", "What your time is for") {
        SettingsRow(
            icon = Icons.Rounded.Flag,
            title = "Goal",
            description = goalActivity ?: "What would you do with an extra hour?",
            onClick = {
                goalText = goalActivity.orEmpty()
                goalMinutesText = (goalSessionMinutes ?: 20).toString()
                activeDialog = SettingsDialog.GOAL
            },
        )
        Spacer(Modifier.height(8.dp))
        SettingsRow(Icons.Rounded.Bedtime, "Sleep and work", "Your bedtime and work hours", onOpenSchedule)

        }
        Spacer(Modifier.height(12.dp))
        SectionCard(SectionTone.WARNING, Icons.Rounded.NotificationsActive, "Nudges", "When and how I step in") {
        SettingsRow(Icons.Rounded.Apps, "Apps to watch", "Which apps pull you in", onOpenApps)
        Spacer(Modifier.height(8.dp))
        SettingsRow(Icons.Rounded.Notifications, "Nudges per day", "Up to 5 · one per app per hour") {
            activeDialog = SettingsDialog.NUDGES
        }
        Spacer(Modifier.height(8.dp))
        SettingsRow(Icons.Rounded.Extension, "Challenges", "Wait, arrows, colours, maths, memory, questions") {
            activeDialog = SettingsDialog.CHALLENGES
        }
        Spacer(Modifier.height(8.dp))
        SettingsRow(Icons.Rounded.Wallpaper, "Pause screen", "Your photo and message for a pause", onOpenPauseScreen)
        Spacer(Modifier.height(8.dp))
        SettingsRow(Icons.Rounded.QueryStats, "Usage access", "Lets me notice patterns", onOpenUsageAccess)
        Spacer(Modifier.height(8.dp))
        SettingsRow(Icons.Rounded.Layers, "Pause over apps", "Let me show a pause when you need one", onOpenOverlayPermission)

        }
        Spacer(Modifier.height(12.dp))
        SectionCard(SectionTone.GOOD, Icons.Rounded.Shield, "Privacy and data", "What stays yours") {
        SettingsRow(Icons.Rounded.VerifiedUser, "Our promise", "No data selling. No targeted ads. Ever.") {
            activeDialog = SettingsDialog.PRIVACY
        }
        Spacer(Modifier.height(8.dp))
        SettingsBadgeRow(
            icon = Icons.Rounded.Memory,
            title = "AI Coach (Premium)",
            description = "Opt-in. Messages are processed, never stored",
            badge = "Soon",
        )
        Spacer(Modifier.height(8.dp))
        SettingsRow(Icons.Rounded.Description, "Therapist report", "Choose what to include in a PDF", onOpenReport)
        Spacer(Modifier.height(8.dp))
        SettingsRow(Icons.Rounded.Science, "Demo mode", "Look around with sample data", onOpenDemoMode)
        if (onOpenCoachDemo != null) {
            Spacer(Modifier.height(8.dp))
            SettingsRow(Icons.Rounded.Chat, "Coach demo", "Try a sample conversation and suggestion", onOpenCoachDemo)
        }

        }
        Spacer(Modifier.height(12.dp))
        SectionCard(SectionTone.PROGRESS, Icons.Rounded.ManageAccounts, "Account", "Sign-in and devices") {
        SettingsRow(Icons.Rounded.AccountCircle, "Account and devices", "Sign out, or remove a device", onOpenAccount)
        }
        Spacer(Modifier.height(16.dp))
    }

    when (activeDialog) {
        SettingsDialog.GOAL -> AlertDialog(
            onDismissRequest = { activeDialog = null },
            title = { Text("Your goal") },
            text = {
                Column {
                    Text("Every minute you win back goes toward this on your Today screen.")
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = goalText,
                        onValueChange = { goalText = it },
                        label = { Text("Activity") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = goalMinutesText,
                        onValueChange = { goalMinutesText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Minutes per session") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = goalText.isNotBlank() && (goalMinutesText.toIntOrNull() ?: 0) in 1..240,
                    onClick = {
                        val minutes = goalMinutesText.toIntOrNull() ?: return@TextButton
                        onSaveGoal(goalText.trim(), minutes)
                        activeDialog = null
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { activeDialog = null }) { Text("Cancel") } },
        )

        SettingsDialog.NUDGES -> AlertDialog(
            onDismissRequest = { activeDialog = null },
            title = { Text("Nudges per day") },
            text = {
                Text(
                    "ClemenTime keeps nudges gentle: at most 5 per day and no more than one per app per hour, " +
                        "so you stay in charge without notification fatigue."
                )
            },
            confirmButton = { TextButton(onClick = { activeDialog = null }) { Text("Got it") } },
        )

        SettingsDialog.CHALLENGES -> AlertDialog(
            onDismissRequest = { activeDialog = null },
            title = { Text("Challenges") },
            text = {
                Text(
                    "Before opening a high-risk app during a loop, ClemenTime rotates through a breathing wait " +
                        "and short cognitive tasks: quote typing, opposite arrow, colour-word, small maths, " +
                        "pattern memory, and short reflection questions."
                )
            },
            confirmButton = { TextButton(onClick = { activeDialog = null }) { Text("Got it") } },
        )

        SettingsDialog.PRIVACY -> AlertDialog(
            onDismissRequest = { activeDialog = null },
            title = { Text("Our promise") },
            text = {
                Text(
                    "No data selling, no targeted ads, ever. Your journal, check-ins, and usage history stay " +
                        "on this phone in local storage. Private notes are never included in therapist reports."
                )
            },
            confirmButton = { TextButton(onClick = { activeDialog = null }) { Text("Got it") } },
        )

        null -> Unit
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        ListItem(
            leadingContent = { Icon(icon, contentDescription = null) },
            headlineContent = { Text(title) },
            supportingContent = { Text(description) },
            trailingContent = { Switch(checked = checked, onCheckedChange = null) },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        )
    }
}

@Composable
private fun SettingsBadgeRow(icon: ImageVector, title: String, description: String, badge: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        ListItem(
            leadingContent = { Icon(icon, contentDescription = null) },
            headlineContent = { Text(title) },
            supportingContent = { Text(description) },
            trailingContent = {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        badge,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        )
    }
}

@Composable
private fun SettingsRow(icon: ImageVector, title: String, description: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        ListItem(
            leadingContent = { Icon(icon, contentDescription = null) },
            headlineContent = { Text(title) },
            supportingContent = { Text(description) },
            trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        )
    }
}
