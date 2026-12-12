package com.example.android_client.badges

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.android_client.dashboard.BadgeId
import com.example.android_client.dashboard.BadgeKind
import com.example.android_client.dashboard.BadgeProgress
import com.example.android_client.dashboard.DashboardUiState
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.theme.ClemTheme
import java.time.ZoneId

@Composable
fun BadgesScreen(state: DashboardUiState, onOpenBadge: (BadgeId) -> Unit, onOpenRecap: () -> Unit) {
    ClemScreen(title = "Badges") {
        val badges = state.summary?.badges.orEmpty()
        if (state.loading) { Text("Finding your badges…"); return@ClemScreen }
        val streak = state.summary?.calmNightStreak ?: 0
        if (streak > 0) {
            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("$streak calm ${if (streak == 1) "night" else "nights"} in a row",
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text("No late-night loops.", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Surface(onClick = onOpenRecap, color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(20.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("This week's recap", style = MaterialTheme.typography.titleMedium)
                    Text("Time won back, urges skipped and your calmest day.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text("${badges.count { it.unlocked }} of ${badges.size} discovered",
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text("A little celebration and a little reflection. No points, no perfect streaks.",
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Choices worth celebrating", style = MaterialTheme.typography.titleLarge)
        BadgeGrid(badges.filter { it.badge.kind == BadgeKind.BOUNCE }, onOpenBadge)
        Spacer(Modifier.height(20.dp))
        Text("Patterns worth noticing", style = MaterialTheme.typography.titleLarge)
        Text("These are clues, not grades.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        BadgeGrid(badges.filter { it.badge.kind == BadgeKind.REFLECTION }, onOpenBadge)
    }
}

@Composable
private fun BadgeGrid(badges: List<BadgeProgress>, onOpenBadge: (BadgeId) -> Unit) {
    badges.chunked(3).forEach { row ->
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { progress ->
                val containerColor = when {
                    !progress.unlocked -> MaterialTheme.colorScheme.surfaceContainerHighest
                    progress.badge.kind == BadgeKind.REFLECTION -> ClemTheme.colors.warningContainer
                    else -> MaterialTheme.colorScheme.primaryContainer
                }
                val contentColor = when {
                    !progress.unlocked -> MaterialTheme.colorScheme.onSurface
                    progress.badge.kind == BadgeKind.REFLECTION -> ClemTheme.colors.onWarningContainer
                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                }
                Surface(onClick = { onOpenBadge(progress.badge) }, modifier = Modifier.weight(1f),
                    color = containerColor,
                    contentColor = contentColor,
                    shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.padding(10.dp)) {
                        Text(progress.badge.symbol, style = MaterialTheme.typography.headlineLarge,
                            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        Text(progress.badge.title, style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        Text(if (progress.unlocked) "Discovered" else "${progress.count}/${progress.badge.target}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    }
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
fun BadgeDetailScreen(progress: BadgeProgress, onBack: () -> Unit) {
    var flipped by rememberSaveable(progress.badge.name) { mutableStateOf(false) }
    ClemScreen(title = "Badge detail", onBack = onBack) {
        Surface(color = if (progress.unlocked) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxWidth().padding(24.dp)) {
                Text(progress.badge.symbol, style = MaterialTheme.typography.displayLarge)
                Text(progress.badge.title, style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold)
                Text(if (progress.unlocked) "Discovered ${progress.earnedAt?.atZone(ZoneId.systemDefault())?.toLocalDate()}"
                    else "Not discovered yet · ${progress.count} of ${progress.badge.target}",
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(if (flipped) "The bounce" else "The moment", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(if (flipped) progress.badge.meaning else progress.badge.description,
            style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        Button(onClick = { flipped = !flipped }) {
            Text(if (flipped) "See the moment" else "Flip for the bounce")
        }
        if (!progress.unlocked) {
            Spacer(Modifier.height(20.dp))
            Text("Progress comes from moments recorded on this phone. A badge can wait; your wellbeing cannot be graded.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
