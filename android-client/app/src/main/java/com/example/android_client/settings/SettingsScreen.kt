package com.example.android_client.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.android_client.R
import com.example.android_client.ui.components.ClemScreen

/** Each feature adds its own row here when it has something to set. */
@Composable
fun SettingsScreen(
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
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
    ClemScreen(title = "Settings", onBack = onBack) {
        SettingsToggleRow(
            title = "Dark mode",
            description = if (darkMode) "Using warm dark colors" else "Using warm light colors",
            checked = darkMode,
            onCheckedChange = onDarkModeChange,
        )
        Spacer(Modifier.height(8.dp))
        SettingsRow("Sleep and work", "Your bedtime and work hours", onOpenSchedule)
        Spacer(Modifier.height(8.dp))
        SettingsRow("Apps to watch", "Which apps pull you in", onOpenApps)
        Spacer(Modifier.height(8.dp))
        SettingsRow("Usage access", "Lets me notice patterns", onOpenUsageAccess)
        Spacer(Modifier.height(8.dp))
        SettingsRow("Pause over apps", "Let me show a pause when you need one", onOpenOverlayPermission)
        Spacer(Modifier.height(8.dp))
        SettingsRow("Pause screen", "Your photo and message for a pause", onOpenPauseScreen)
        Spacer(Modifier.height(8.dp))
        SettingsRow("Account and devices", "Sign out, or remove a device", onOpenAccount)
        Spacer(Modifier.height(8.dp))
        SettingsRow("Demo mode", "Look around with sample data", onOpenDemoMode)
        Spacer(Modifier.height(8.dp))
        SettingsRow("Therapist report", "Choose what to include in a PDF", onOpenReport)
        if (onOpenCoachDemo != null) {
            Spacer(Modifier.height(8.dp))
            SettingsRow("Coach demo", "Try a sample conversation and suggestion", onOpenCoachDemo)
        }
    }
}

@Composable
private fun SettingsToggleRow(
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
            headlineContent = { Text(title) },
            supportingContent = { Text(description) },
            trailingContent = { Switch(checked = checked, onCheckedChange = null) },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        )
    }
}

@Composable
private fun SettingsRow(title: String, description: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = { Text(description) },
            trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        )
    }
}
