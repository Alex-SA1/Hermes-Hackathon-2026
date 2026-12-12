package com.example.android_client.device

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class DeviceUiState(
    val devices: List<RegisteredDevice> = emptyList(),
    val loading: Boolean = true,
    val removingId: String? = null,
    val error: String? = null,
)

@Composable
fun DeviceManagementContent(
    state: DeviceUiState,
    onRefresh: () -> Unit,
    onRemove: (RegisteredDevice) -> Unit,
) {
    var pendingRemoval by remember { mutableStateOf<RegisteredDevice?>(null) }
    Spacer(Modifier.height(32.dp))
    HorizontalDivider()
    Spacer(Modifier.height(24.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        Text("Your devices", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        TextButton(onClick = onRefresh, enabled = !state.loading && state.removingId == null) { Text("Refresh") }
    }
    Spacer(Modifier.height(8.dp))
    Text("Manage devices connected to your account.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (state.loading && state.devices.isEmpty()) {
        Spacer(Modifier.height(20.dp))
        CircularProgressIndicator()
    }
    if (state.error != null) {
        Spacer(Modifier.height(12.dp))
        Text(state.error, color = MaterialTheme.colorScheme.error)
    }
    state.devices.forEach { device ->
        Spacer(Modifier.height(20.dp))
        Column(Modifier.fillMaxWidth()) {
            Text(device.displayName, style = MaterialTheme.typography.titleMedium)
            Text(buildString {
                append(when (device.platform to device.deviceType) {
                    "ANDROID" to "PHONE" -> "Android phone"
                    "ANDROID" to "TABLET" -> "Android tablet"
                    else -> "Chrome extension"
                })
                if (device.current) append(" · This device")
            }, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Last connected ${device.lastSeenAt.take(10)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { pendingRemoval = device },
                enabled = state.removingId == null && !state.loading) { Text("Remove") }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()
    }
    pendingRemoval?.let { device ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text("Remove ${device.displayName}?") },
            text = { Text(if (device.current) "This device will sign out."
                else "Sessions on this device will end. It will need to sign in again.") },
            confirmButton = {
                TextButton(onClick = { pendingRemoval = null; onRemove(device) }) { Text("Remove device") }
            },
            dismissButton = { TextButton(onClick = { pendingRemoval = null }) { Text("Cancel") } },
        )
    }
}
