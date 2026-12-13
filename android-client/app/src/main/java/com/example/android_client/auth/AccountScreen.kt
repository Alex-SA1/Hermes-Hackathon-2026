package com.example.android_client.auth

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.android_client.device.ChromePairingRequest
import com.example.android_client.device.DeviceManagementContent
import com.example.android_client.device.DeviceUiState
import com.example.android_client.device.RegisteredDevice
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.SectionCard
import com.example.android_client.ui.components.SectionTone

@Composable
fun AccountScreen(
    session: SessionState.SignedIn,
    devices: DeviceUiState,
    onBack: () -> Unit,
    onSignOut: () -> Unit,
    onRefreshDevices: () -> Unit,
    onRemoveDevice: (RegisteredDevice) -> Unit,
    onDecidePairing: (ChromePairingRequest, Boolean) -> Unit,
) {
    ClemScreen(title = "Account and devices", onBack = onBack) {
        SectionCard(
            SectionTone.PROGRESS, Icons.Rounded.AccountCircle,
            "You're in, ${session.user.displayName}.", "Your account is ready.",
        ) {
        if (session.error != null) {
            Spacer(Modifier.height(12.dp))
            Text(session.error, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = onSignOut, enabled = !session.signingOut) {
            Text(if (session.signingOut) "Signing out…" else "Sign out")
        }
        }
        DeviceManagementContent(devices, onRefreshDevices, onRemoveDevice, onDecidePairing)
    }
}
