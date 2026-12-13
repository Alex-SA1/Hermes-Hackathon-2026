package com.example.android_client.badges

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.android_client.dashboard.BadgeId
import com.example.android_client.dashboard.BadgeKind
import com.example.android_client.dashboard.BadgeProgress
import com.example.android_client.dashboard.DashboardUiState
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.SectionCard
import com.example.android_client.ui.components.SectionTone
import com.example.android_client.ui.theme.ClemTheme
import java.time.ZoneId

@Composable
fun BadgesScreen(state: DashboardUiState, onOpenBadge: (BadgeId) -> Unit, onOpenRecap: () -> Unit) {
    ClemScreen(title = "Badges") {
        val badges = state.summary?.badges.orEmpty()
        if (state.loading) { Text("Finding your badges…"); return@ClemScreen }
        val streak = state.summary?.calmNightStreak ?: 0
        if (streak > 0) {
            SectionCard(
                SectionTone.GOOD, Icons.Rounded.Bedtime,
                "$streak calm ${if (streak == 1) "night" else "nights"} in a row", "No late-night loops.",
            )
            Spacer(Modifier.height(12.dp))
        }
        SectionCard(
            SectionTone.PROGRESS, Icons.Rounded.CalendarMonth, "This week's recap",
            "Time won back, urges skipped and your calmest day.", onClick = onOpenRecap,
        )
        Spacer(Modifier.height(12.dp))
        SectionCard(
            SectionTone.PROGRESS, Icons.Rounded.Stars, "Choices worth celebrating",
            "${badges.count { it.unlocked }} of ${badges.size} discovered. No points, no perfect streaks.",
        ) {
        BadgeGrid(badges.filter { it.badge.kind == BadgeKind.BOUNCE }, onOpenBadge)
        }
        Spacer(Modifier.height(12.dp))
        SectionCard(SectionTone.WARNING, Icons.Rounded.Lightbulb, "Patterns worth noticing", "These are clues, not grades.") {
            BadgeGrid(badges.filter { it.badge.kind == BadgeKind.REFLECTION }, onOpenBadge)
        }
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
                Column(
                    Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                        .clickable { onOpenBadge(progress.badge) }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(color = containerColor, contentColor = contentColor, shape = CircleShape,
                        modifier = Modifier.size(64.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(progress.badge.symbol, style = MaterialTheme.typography.headlineMedium)
                        }
                    }
                    Text(progress.badge.title, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                    ProgressDots(progress)
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

private const val MAX_DOTS = 5

/** Up to five dots; larger targets are shown in proportion. */
@Composable
private fun ProgressDots(progress: BadgeProgress) {
    val dots = progress.badge.target.coerceIn(1, MAX_DOTS)
    val filled = if (progress.unlocked) dots else progress.count * dots / progress.badge.target.coerceAtLeast(1)
    val label = if (progress.unlocked) "Discovered" else "${progress.count} of ${progress.badge.target}"
    Row(
        Modifier.semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(dots) { index ->
            Box(
                Modifier.size(6.dp).background(
                    if (index < filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    CircleShape,
                ),
            )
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
