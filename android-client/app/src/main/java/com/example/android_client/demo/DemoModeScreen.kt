package com.example.android_client.demo

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DataUsage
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.android_client.BuildConfig
import com.example.android_client.nudges.Nudge
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.SectionCard
import com.example.android_client.ui.components.SectionTone

@Composable
fun DemoModeScreen(
    userId: String,
    onBack: () -> Unit,
    onAskHowAreYou: () -> Unit,
    onShowNudge: (Nudge) -> Unit,
    onOpenReport: () -> Unit,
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
        if (state.enabled) DemoControls(state, viewModel::trigger, viewModel::simulatePause, viewModel::showChallenge, onOpenReport, onAskHowAreYou)
        if (BuildConfig.DEBUG) {
            Spacer(Modifier.height(12.dp))
            SectionCard(SectionTone.GOOD, Icons.Rounded.AccountCircle, "This account", "Marked sample history") {
            Text("Your own records and settings stay untouched.",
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
            }
            OutlinedButton(onClick = { viewModel.clearAccount(userId) }, enabled = !account.busy,
                modifier = Modifier.fillMaxWidth()) { Text("Remove sample account data") }
            account.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun DemoControls(
    state: DemoUiState,
    onTrigger: (DemoTrigger) -> Unit,
    onSimulatePause: () -> Boolean,
    onShowChallenge: () -> Boolean,
    onOpenReport: () -> Unit,
    onAskHowAreYou: () -> Unit,
) {
    var overlayMissing by remember { mutableStateOf(false) }
    Spacer(Modifier.height(12.dp))
    SectionCard(SectionTone.PROGRESS, Icons.Rounded.DataUsage, "In the sample", "Two made-up weeks") {
    Text("${state.patterns} patterns", style = MaterialTheme.typography.bodyLarge)
    Text("${state.checkIns} check-ins", style = MaterialTheme.typography.bodyLarge)
    Text("${state.journalEntries} journal entries", style = MaterialTheme.typography.bodyLarge)
    }
    Spacer(Modifier.height(12.dp))
    SectionCard(SectionTone.WARNING, Icons.Rounded.Bolt, "Demo mode", "Adds it as if it had just happened") {
        val button = Modifier.fillMaxWidth().padding(vertical = 4.dp).height(48.dp)
        DemoTrigger.entries.forEach { trigger ->
            FilledTonalButton(onClick = { onTrigger(trigger) }, modifier = button) { Text(trigger.label) }
        }
        FilledTonalButton(onClick = { overlayMissing = !onShowChallenge() }, modifier = button) {
            Text("Show a challenge")
        }
        FilledTonalButton(onClick = { overlayMissing = !onSimulatePause() }, modifier = button) {
            Text("Simulate 15-min pause")
        }
        FilledTonalButton(onClick = onOpenReport, modifier = button) { Text("Open therapist report") }
        FilledTonalButton(onClick = onAskHowAreYou, modifier = button) { Text("Ask how I am") }
        if (overlayMissing) Text("Allow Pause over apps in Settings first.", color = MaterialTheme.colorScheme.error)
    }
}
