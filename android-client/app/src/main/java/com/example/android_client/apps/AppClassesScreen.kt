package com.example.android_client.apps

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.android_client.R
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.EmptyState

private val RiskLevel.label get() = when (this) {
    RiskLevel.HIGH -> "Compulsive"
    RiskLevel.MEDIUM -> "Sometimes"
    RiskLevel.SAFE -> "Fine"
}

private val RiskLevel.explanation get() = when (this) {
    RiskLevel.HIGH -> "I often open it without meaning to."
    RiskLevel.MEDIUM -> "It depends on the day."
    RiskLevel.SAFE -> "Never count it."
}

@Composable
fun AppClassesScreen(viewModel: AppClassesViewModel, onBack: () -> Unit) {
    val apps by viewModel.apps.collectAsState()
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }

    ClemScreen(title = "Apps to watch", onBack = onBack) {
        val loaded = apps ?: return@ClemScreen
        if (loaded.isEmpty()) {
            EmptyState(R.drawable.ic_today, "No apps yet", "Apps show up here once usage access is on and you've opened them.")
            return@ClemScreen
        }
        Text("This is my first guess. You know better, so change what's off.", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        loaded.sortedBy { it.risk }.forEach { app ->
            AppRow(app) { editingId = app.app.id }
            Spacer(Modifier.height(8.dp))
        }
        loaded.find { it.app.id == editingId }?.let { app ->
            RiskDialog(app, onDismiss = { editingId = null }) {
                viewModel.setRisk(app, it)
                editingId = null
            }
        }
    }
}

private val ClassifiedApp.risk get() = appClass?.riskLevel ?: RiskLevel.SAFE

@Composable
private fun AppRow(app: ClassifiedApp, onClick: () -> Unit) {
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(app.app.displayName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(app.risk.label, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RiskDialog(app: ClassifiedApp, onDismiss: () -> Unit, onPick: (RiskLevel) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("How is ${app.app.displayName} for you?") },
        text = {
            Column(Modifier.selectableGroup()) {
                RiskLevel.entries.forEach { level ->
                    Row(
                        Modifier.fillMaxWidth()
                            .selectable(selected = app.risk == level, role = Role.RadioButton) { onPick(level) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = app.risk == level, onClick = null)
                        Column(Modifier.padding(start = 16.dp)) {
                            Text(level.label, style = MaterialTheme.typography.titleMedium)
                            Text(level.explanation, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
