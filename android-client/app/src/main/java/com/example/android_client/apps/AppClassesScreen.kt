package com.example.android_client.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.android_client.ui.theme.ClemTheme
import kotlinx.coroutines.launch

internal val RiskLevel.label get() = when (this) {
    RiskLevel.HIGH -> "High"
    RiskLevel.MONEY -> "Money"
    RiskLevel.MEDIUM -> "Medium"
    RiskLevel.WORK -> "Work"
    RiskLevel.SAFE -> "Safe"
}

internal val RiskLevel.explanation get() = when (this) {
    RiskLevel.HIGH -> "Infinite feed or compulsive habit."
    RiskLevel.MONEY -> "Judged on opens, not minutes."
    RiskLevel.MEDIUM -> "Higher bar before a nudge."
    RiskLevel.WORK -> "Only outside work hours."
    RiskLevel.SAFE -> "Never count it."
}

@Composable
fun AppClassesScreen(viewModel: AppClassesViewModel, onBack: () -> Unit) {
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf<RiskLevel?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    ClemScreen(
        title = "Apps to watch",
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) {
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
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                    label = { Text("All") },
                )
            }
            items(RiskLevel.entries) { level ->
                FilterChip(
                    selected = selectedFilter == level,
                    onClick = { selectedFilter = if (selectedFilter == level) null else level },
                    label = { Text(level.label) },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        val query = search.trim()
        val groups = remember(loaded, query, selectedFilter) {
            val filtered = loaded.filter { app ->
                val matchesFilter = selectedFilter == null || app.risk == selectedFilter
                val matchesQuery = query.isEmpty() ||
                    app.app.displayName.contains(query, ignoreCase = true) ||
                    categoryTitle(app.appClass?.categoryCode).contains(query, ignoreCase = true) ||
                    app.risk.label.contains(query, ignoreCase = true)
                matchesFilter && matchesQuery
            }
            groupAppsByCategory(filtered)
        }
        if (groups.isEmpty()) {
            Text(
                if (query.isNotEmpty()) "No apps match \"$query\"." else "No apps in this class yet.",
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
            RiskDialog(app, onDismiss = { editingId = null }) { chosen ->
                val previous = app.risk
                editingId = null
                if (chosen != previous) {
                    viewModel.setRisk(app, chosen)
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = "${app.app.displayName} moved to ${chosen.label}",
                            actionLabel = "Undo",
                            duration = SnackbarDuration.Short,
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.setRisk(app, previous)
                        }
                    }
                }
            }
        }
    }
}

private val ClassifiedApp.risk get() = appClass?.riskLevel ?: RiskLevel.SAFE

@Composable
private fun AppRow(app: ClassifiedApp, onClick: () -> Unit) {
    val (chipBg, chipFg) = when (app.risk) {
        RiskLevel.HIGH -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        RiskLevel.MONEY -> ClemTheme.colors.warningContainer to ClemTheme.colors.onWarningContainer
        RiskLevel.MEDIUM -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        RiskLevel.WORK -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        RiskLevel.SAFE -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
    val reason = if (app.appClass?.source == ClassificationSource.USER) {
        "Marked ${app.risk.label.lowercase()} by you"
    } else {
        app.risk.explanation
    }
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(app.app)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(app.app.displayName, style = MaterialTheme.typography.titleMedium)
                Text(
                    reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(color = chipBg, contentColor = chipFg, shape = RoundedCornerShape(12.dp)) {
                Text(
                    app.risk.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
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
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = app.risk == level, onClick = null)
                        Column(Modifier.padding(start = 16.dp)) {
                            Text(level.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                level.explanation,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
