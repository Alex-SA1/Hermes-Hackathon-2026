package com.example.android_client.badges

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.android_client.dashboard.BadgeProgress
import com.example.android_client.dashboard.DashboardSummary
import com.example.android_client.dashboard.TrendDay
import com.example.android_client.reflection.JournalEntry
import com.example.android_client.reflection.JournalRepository
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.SectionCard
import com.example.android_client.ui.components.SectionTone
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch

/** Sunday recap: a week of counts in one place, with a shortcut into the journal. */
@Composable
fun WeeklyRecapScreen(summary: DashboardSummary, goalActivity: String?, journal: JournalRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf(false) }
    val week = summary.trend.takeLast(7)
    val calmestDay = week.minByOrNull { it.patterns }
    val newBadge = recentBadge(summary)
    val recapText = buildRecapText(summary, goalActivity, calmestDay, newBadge)

    ClemScreen(title = "Week recap", onBack = onBack) {
        Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text("This week you got back", style = MaterialTheme.typography.titleMedium)
                Text(formatMinutes(summary.reclaimedMinutes), style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold)
                goalActivity?.let { Text("Spent on $it, instead of scrolling.", style = MaterialTheme.typography.bodyMedium) }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RecapStat("Urges skipped", summary.urgesResisted, Modifier.weight(1f))
            RecapStat("Swaps tried", summary.swaps, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        SectionCard(SectionTone.PROGRESS, Icons.Rounded.Insights, "Your week in short", "What stood out") {
        calmestDay?.takeIf { it.patterns == 0 }?.let {
            Text("Calmest day: ${it.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}",
                style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(8.dp))
        }
        summary.trickyHoursSummary?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(8.dp))
        }
        newBadge?.let {
            Text("New badge: ${it.badge.symbol} ${it.badge.title}", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
        }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                enabled = !saved,
                onClick = {
                    scope.launch {
                        journal.save(JournalEntry(
                            entryDate = LocalDate.now(), title = "Week recap", body = recapText,
                            createdAt = Instant.now(), updatedAt = Instant.now(),
                        ))
                        saved = true
                    }
                },
                modifier = Modifier.weight(1f),
            ) { Text(if (saved) "Saved to journal" else "Save to journal") }
            Button(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Plan next week") }
        }
    }
}

@Composable
private fun RecapStat(label: String, value: Int, modifier: Modifier) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(value.toString(), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        }
    }
}

private fun recentBadge(summary: DashboardSummary): BadgeProgress? {
    val weekAgo = LocalDate.now().minusDays(6)
    return summary.badges
        .filter { it.earnedAt != null && it.earnedAt.atZone(ZoneId.systemDefault()).toLocalDate() >= weekAgo }
        .maxByOrNull { it.earnedAt!! }
}

private fun buildRecapText(
    summary: DashboardSummary, goalActivity: String?, calmestDay: TrendDay?, newBadge: BadgeProgress?,
): String = buildString {
    append("This week I got back ${formatMinutes(summary.reclaimedMinutes)}")
    goalActivity?.let { append(", spent on $it") }
    append(". ${summary.urgesResisted} urges skipped, ${summary.swaps} swaps tried.")
    if (calmestDay != null && calmestDay.patterns == 0) {
        append(" Calmest day: ${calmestDay.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}.")
    }
    newBadge?.let { append(" New badge: ${it.badge.title}.") }
}

private fun formatMinutes(minutes: Int) = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60}h"
    else -> "${minutes / 60}h ${minutes % 60}m"
}
