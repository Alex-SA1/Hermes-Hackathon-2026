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
import com.example.android_client.sync.ApprovedKey

data class DeviceUiState(
    val devices: List<RegisteredDevice> = emptyList(),
    val pairings: List<ChromePairingRequest> = emptyList(),
    val approvedKeys: List<ApprovedKey> = emptyList(),
    val loading: Boolean = true,
    val removingId: String? = null,
    val pairingActionId: String? = null,
    val error: String? = null,
)

@Composable
fun DeviceManagementContent(
    state: DeviceUiState,
    onRefresh: () -> Unit,
    onRemove: (RegisteredDevice) -> Unit,
    onDecidePairing: (ChromePairingRequest, Boolean) -> Unit,
) {
    var pendingRemoval by remember { mutableStateOf<RegisteredDevice?>(null) }
    var pendingApproval by remember { mutableStateOf<ChromePairingRequest?>(null) }
    Spacer(Modifier.height(32.dp))
    HorizontalDivider()
    Spacer(Modifier.height(24.dp))
    Text("Chrome pairing requests", style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold)
    Text("Sign in on Chrome, then compare the six-digit code shown in both places before approving.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (state.pairings.isEmpty() && !state.loading) Text("No pending requests.")
    state.pairings.forEach { pairing ->
        Spacer(Modifier.height(16.dp))
        Text(pairing.displayName, style = MaterialTheme.typography.titleMedium)
        Text("Code: ${pairing.verificationCode}", style = MaterialTheme.typography.titleLarge)
        Text("Key fingerprint: ${pairing.keyFingerprint}", style = MaterialTheme.typography.bodyMedium)
        Text("Expires ${pairing.expiresAt.take(16).replace('T', ' ')} UTC",
            style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { pendingApproval = pairing },
                enabled = state.pairingActionId == null) { Text("Approve") }
            TextButton(onClick = { onDecidePairing(pairing, false) },
                enabled = state.pairingActionId == null) { Text("Deny") }
        }
    }
    if (state.approvedKeys.isNotEmpty()) {
        Spacer(Modifier.height(20.dp))
        Text("Recently approved phone keys", style = MaterialTheme.typography.titleMedium)
        Text("After approval, compare the matching fingerprint in Chrome before enabling encrypted sync.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        state.approvedKeys.forEach { approved ->
            Spacer(Modifier.height(8.dp))
            Text("${approved.displayName}: ${approved.fingerprint}", style = MaterialTheme.typography.bodyMedium)
        }
    }
    Spacer(Modifier.height(24.dp))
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
    pendingApproval?.let { pairing ->
        AlertDialog(
            onDismissRequest = { pendingApproval = null },
            title = { Text("Approve ${pairing.displayName}?") },
            text = { Text("Only approve if Chrome shows the same code ${pairing.verificationCode} and key fingerprint ${pairing.keyFingerprint}. This grants the extension access to your encrypted activity sync.") },
            confirmButton = {
                TextButton(onClick = { pendingApproval = null; onDecidePairing(pairing, true) }) {
                    Text("Approve extension")
                }
            },
            dismissButton = { TextButton(onClick = { pendingApproval = null }) { Text("Cancel") } },
        )
    }
}
