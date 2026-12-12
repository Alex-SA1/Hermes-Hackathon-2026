package com.example.android_client.apps

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }

    ClemScreen(title = "Apps to watch", onBack = onBack) {
        val loaded = apps
        if (loaded == null) {
            Text("Finding apps on this phone…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@ClemScreen
        }
        if (loaded.isEmpty()) {
            EmptyState(R.drawable.ic_today, "No apps yet", "No launchable apps were found on this phone.")
            return@ClemScreen
        }
        Text("This is my first guess. You know better, so change what's off.", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search apps") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        val query = search.trim()
        val groups = remember(loaded, query) {
            val filtered = loaded.filter { app ->
                query.isEmpty() ||
                    app.app.displayName.contains(query, ignoreCase = true) ||
                    categoryTitle(app.appClass?.categoryCode).contains(query, ignoreCase = true)
            }
            groupAppsByCategory(filtered)
        }
        if (groups.isEmpty()) {
            Text(
                "No apps match \"$query\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        groups.forEachIndexed { index, group ->
            if (index > 0) Spacer(Modifier.height(12.dp))
            Text(
                text = group.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            )
            group.apps.forEach { app ->
                AppRow(app) { editingId = app.app.id }
                Spacer(Modifier.height(8.dp))
            }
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
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app.app)
            Spacer(Modifier.width(12.dp))
            Text(app.app.displayName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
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
