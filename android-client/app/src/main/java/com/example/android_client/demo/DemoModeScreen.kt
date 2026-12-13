package com.example.android_client.demo

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.android_client.BuildConfig
import com.example.android_client.nudges.Nudge
import com.example.android_client.ui.components.ClemScreen

@Composable
fun DemoModeScreen(
    userId: String,
    onBack: () -> Unit,
    onAskHowAreYou: () -> Unit,
    onShowNudge: (Nudge) -> Unit,
    viewModel: DemoModeViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()
    val account by viewModel.accountState.collectAsState()
    LaunchedEffect(userId) { viewModel.bindAccount(userId) }
    ClemScreen(title = "Demo mode", onBack = onBack) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
            Row(
                Modifier.fillMaxWidth()
                    .toggleable(state.enabled, enabled = !state.busy, role = Role.Switch, onValueChange = viewModel::setEnabled)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 16.dp)) {
                    Text("Show sample data", style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface)
                    Text("Two made-up weeks, kept apart from your own data.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // The whole row is the switch, so it has one big touch target.
                Switch(checked = state.enabled, onCheckedChange = null, enabled = !state.busy)
            }
        }
        if (state.enabled) DemoControls(state, viewModel::trigger, onAskHowAreYou)
        if (BuildConfig.DEBUG) {
            Spacer(Modifier.height(24.dp))
            Text("This account", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Add clearly marked sample history to this signed-in account. Your own records and settings stay untouched.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(
                onClick = { viewModel.showAccountNudge(userId, DemoTrigger.LOOP, onShowNudge) },
                enabled = !account.loading && !account.busy,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text("Show Instagram nudge") }
            Text("One tap adds sample history, switches to this account, and shows the notification.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(
                onClick = { viewModel.seedAccount(userId) },
                enabled = !account.loading && !account.busy && !account.seeded,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (account.seeded) "Sample history added" else "Populate this account") }
            if (account.seeded) {
                Spacer(Modifier.height(16.dp))
                Text("More demo nudges", style = MaterialTheme.typography.titleMedium)
                DemoTrigger.entries.filterNot { it == DemoTrigger.LOOP }.forEach { trigger ->
                    FilledTonalButton(onClick = { viewModel.showAccountNudge(userId, trigger, onShowNudge) },
                        enabled = !account.busy,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).height(48.dp)) {
                        Text(trigger.label)
                    }
                }
                OutlinedButton(onClick = { viewModel.clearAccount(userId) }, enabled = !account.busy,
                    modifier = Modifier.fillMaxWidth()) { Text("Remove sample account data") }
            }
            account.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            account.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun DemoControls(state: DemoUiState, onTrigger: (DemoTrigger) -> Unit, onAskHowAreYou: () -> Unit) {
    Spacer(Modifier.height(24.dp))
    Text("In the sample", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    Text("${state.patterns} patterns", style = MaterialTheme.typography.bodyLarge)
    Text("${state.checkIns} check-ins", style = MaterialTheme.typography.bodyLarge)
    Text("${state.journalEntries} journal entries", style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(24.dp))
    Text("Trigger a pattern", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Text("Adds it as if it had just happened.", style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
    DemoTrigger.entries.forEach { trigger ->
        FilledTonalButton(onClick = { onTrigger(trigger) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).height(48.dp)) { Text(trigger.label) }
    }
    Spacer(Modifier.height(24.dp))
    Text("Check-ins", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    FilledTonalButton(onClick = onAskHowAreYou,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).height(48.dp)) { Text("Ask how I am") }
}
