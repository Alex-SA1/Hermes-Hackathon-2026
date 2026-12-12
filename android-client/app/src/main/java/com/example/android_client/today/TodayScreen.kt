package com.example.android_client.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.android_client.R
import com.example.android_client.apps.AppIcon
import com.example.android_client.dashboard.DashboardUiState
import com.example.android_client.dashboard.HobbyLogDialog
import com.example.android_client.dashboard.SwapSuggestion
import com.example.android_client.dashboard.WatchRiskBadge
import com.example.android_client.dashboard.WatchedAppInsight
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.theme.ClemTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY_LABELS = listOf("M", "T", "W", "T", "F", "S", "S")
private val HOUR_BUCKETS = listOf("00", "03", "06", "09", "12", "15", "18", "21")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    state: DashboardUiState, onOpenSettings: () -> Unit, onSaveGoal: (String, Int) -> Unit,
    onResisted: () -> Unit, onSwap: (String, Int, String?) -> Unit, onClearError: () -> Unit,
) {
    var showGoalDialog by rememberSaveable { mutableStateOf(false) }
    var showHobbyDialog by rememberSaveable { mutableStateOf(false) }
    var goalActivity by rememberSaveable { mutableStateOf("") }
    var goalMinutes by rememberSaveable { mutableStateOf("20") }
    var hobbyInitialActivity by rememberSaveable { mutableStateOf("") }
    var hobbyInitialMinutes by rememberSaveable { mutableIntStateOf(20) }
    val summary = state.summary
    val todayLabel = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault()))
    }
    val greeting = remember { timeGreeting(LocalTime.now().hour) }

    fun openHobbyLog(activity: String, minutes: Int) {
        hobbyInitialActivity = activity
        hobbyInitialMinutes = minutes
        showHobbyDialog = true
    }

    ClemScreen(
        title = "Today",
        actions = {
            IconButton(onClick = onOpenSettings) {
                Icon(painterResource(R.drawable.ic_settings), contentDescription = "Settings")
            }
        },
        floatingActionButton = {
            if (!state.loading && summary != null) {
                ExtendedFloatingActionButton(
                    onClick = {
                        openHobbyLog(
                            activity = state.settings.goalActivity.orEmpty(),
                            minutes = state.settings.goalSessionMinutes ?: 20,
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ) {
                    Text("+ Log a hobby", fontWeight = FontWeight.Medium)
                }
            }
        },
    ) {
        Text(todayLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(greeting, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))

        if (state.loading || summary == null) {
            Text("Finding your moments…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val goal = state.settings.goalActivity
            val sessionMinutes = state.settings.goalSessionMinutes ?: 20
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("Time reclaimed this week", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        formatMinutes(summary.reclaimedMinutes),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        if (goal == null) "What would you like to make time for?"
                        else "Enough for ${summary.goalEquivalent ?: 0} $goal ${if (summary.goalEquivalent == 1) "session" else "sessions"}",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        "From alternative activities you logged. No guessed screen time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    if (goal != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Use it for",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(goal, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                }
                                Button(onClick = { openHobbyLog(goal, sessionMinutes) }) {
                                    Text("Start")
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = {
                            goalActivity = goal
                            goalMinutes = sessionMinutes.toString()
                            showGoalDialog = true
                        }) { Text("Edit goal") }
                    } else {
                        Button(onClick = {
                            goalActivity = ""
                            goalMinutes = "20"
                            showGoalDialog = true
                        }) { Text("Set a goal") }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard("Urges resisted", summary.urgesResisted, MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f))
                MetricCard("Habit swaps", summary.swaps, MaterialTheme.colorScheme.tertiaryContainer, Modifier.weight(1f))
            }

            Spacer(Modifier.height(20.dp))
            Text("Capture a choice", style = MaterialTheme.typography.titleLarge)
            Text(
                "Log only what really happened. These moments stay on this phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onResisted, modifier = Modifier.weight(1f)) {
                    Text(if (state.latestLoopId == null) "I paused an urge" else "I left this loop")
                }
                Button(
                    onClick = { openHobbyLog(goal.orEmpty(), sessionMinutes) },
                    modifier = Modifier.weight(1f),
                ) { Text("Log a swap") }
            }

            Spacer(Modifier.height(24.dp))
            Text("Your tricky hours", style = MaterialTheme.typography.titleLarge)
            Text(
                summary.trickyHoursSummary ?: "No patterns recorded yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            TrickyHoursHeatmap(summary.trickyHeatmap)

            Spacer(Modifier.height(24.dp))
            Text("Apps to keep an eye on", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            if (summary.appsToWatch.isEmpty()) {
                Text(
                    "Apps with noticed patterns will appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                summary.appsToWatch.forEach { insight ->
                    WatchedAppRow(insight)
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(20.dp))
            Text("Try tonight instead", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                summary.tonightSwaps.forEach { suggestion ->
                    TonightSwapChip(suggestion) {
                        openHobbyLog(suggestion.title, suggestion.minutes)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Text("Last two weeks", style = MaterialTheme.typography.titleLarge)
            Text(
                "Detected patterns, day by day",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            val maxCount = (summary.trend.maxOfOrNull { it.patterns } ?: 0).coerceAtLeast(1)
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    summary.trend.forEach { day ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (day.patterns == 0) "" else day.patterns.toString(),
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Box(
                                Modifier.fillMaxWidth().height((8 + day.patterns * 56 / maxCount).dp)
                                    .semantics { contentDescription = "${day.date}: ${day.patterns} patterns" }
                                    .background(
                                        if (day.patterns == 0) MaterialTheme.colorScheme.outlineVariant
                                        else MaterialTheme.colorScheme.primary,
                                        MaterialTheme.shapes.small,
                                    )
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(summary.trend.first().date.toString(), style = MaterialTheme.typography.labelSmall)
                Text(summary.trend.last().date.toString(), style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "This week: ${summary.currentWeekPatterns} noticed · Last week: ${summary.previousWeekPatterns} noticed",
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(Modifier.height(24.dp))
            Text("High-risk app trend", style = MaterialTheme.typography.titleLarge)
            Text(
                "Compared to your usual over the last two weeks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (summary.highRiskTrends.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("No high-risk app sessions recorded yet. Usage Access and app classes are in Settings.")
            }
            summary.highRiskTrends.forEach { app ->
                Spacer(Modifier.height(8.dp))
                val delta = app.recentWeekMinutes - app.previousWeekMinutes
                val deltaLabel = when {
                    delta < 0 -> "${formatMinutes(-delta)} less"
                    delta > 0 -> "${formatMinutes(delta)} more"
                    else -> "Same as last week"
                }
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(app.appName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(
                                deltaLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (delta <= 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            "Last 7 days: ${formatMinutes(app.recentWeekMinutes)} · Previous 7: ${formatMinutes(app.previousWeekMinutes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        val maxMinutes = app.dailyMinutes.maxOrNull()?.coerceAtLeast(1) ?: 1
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            app.dailyMinutes.forEachIndexed { index, value ->
                                Box(
                                    Modifier.weight(1f).height((8 + value * 40 / maxMinutes).dp)
                                        .semantics {
                                            contentDescription = "${summary.trend[index].date}: ${formatMinutes(value)} in ${app.appName}"
                                        }
                                        .background(
                                            if (value == 0) MaterialTheme.colorScheme.outlineVariant
                                            else MaterialTheme.colorScheme.primary,
                                            MaterialTheme.shapes.small,
                                        )
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Text("Your records", style = MaterialTheme.typography.titleLarge)
            if (summary.records.isEmpty()) Text("Your first recorded moment will appear here.")
            summary.records.forEach { record ->
                Spacer(Modifier.height(8.dp))
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(record.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                record.whenLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            record.value.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            // Keep the last card clear of the floating Log a hobby button.
            Spacer(Modifier.height(88.dp))
        }
    }

    if (showGoalDialog) {
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text("Your goal") },
            text = {
                Column {
                    Text("What would an extra session look like?")
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(goalActivity, { goalActivity = it }, label = { Text("Activity") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        goalMinutes,
                        { goalMinutes = it.filter(Char::isDigit).take(3) },
                        label = { Text("Minutes per session") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = goalActivity.isNotBlank() && (goalMinutes.toIntOrNull() ?: 0) in 1..240,
                    onClick = {
                        val duration = goalMinutes.toIntOrNull() ?: return@TextButton
                        onSaveGoal(goalActivity, duration)
                        showGoalDialog = false
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showGoalDialog = false }) { Text("Cancel") } },
        )
    }

    if (showHobbyDialog) {
        HobbyLogDialog(
            initialActivity = hobbyInitialActivity,
            initialMinutes = hobbyInitialMinutes,
            availableApps = state.availableAppNames,
            swapsLoggedCount = summary?.swaps ?: 0,
            onDismiss = { showHobbyDialog = false },
            onSave = { activity, minutes, replacedApp ->
                onSwap(activity, minutes, replacedApp)
                showHobbyDialog = false
            },
        )
    }

    if (state.error != null) {
        AlertDialog(
            onDismissRequest = onClearError,
            title = { Text("Couldn't save") },
            text = { Text(state.error) },
            confirmButton = { TextButton(onClick = onClearError) { Text("OK") } },
        )
    }
}

@Composable
private fun TrickyHoursHeatmap(grid: List<List<Int>>) {
    val maxVal = grid.flatten().maxOrNull()?.coerceAtLeast(1) ?: 1
    val emptyColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val lowColor = MaterialTheme.colorScheme.primaryContainer
    val midColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    val highColor = MaterialTheme.colorScheme.primary

    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(22.dp))
                HOUR_BUCKETS.forEach { hour ->
                    Text(
                        text = hour,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            DAY_LABELS.forEachIndexed { dayIndex, dayLabel ->
                val row = grid.getOrElse(dayIndex) { List(8) { 0 } }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(18.dp),
                    )
                    row.forEachIndexed { bucketIndex, count ->
                        val cellColor = when {
                            count == 0 -> emptyColor
                            count * 3 <= maxVal -> lowColor
                            count * 3 <= maxVal * 2 -> midColor
                            else -> highColor
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .height(20.dp)
                                .semantics {
                                    contentDescription = "$dayLabel ${HOUR_BUCKETS[bucketIndex]}:00, $count patterns"
                                }
                                .background(cellColor, RoundedCornerShape(6.dp))
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Calm", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                listOf(emptyColor, lowColor, midColor, highColor).forEach { swatch ->
                    Box(Modifier.size(12.dp).background(swatch, RoundedCornerShape(3.dp)))
                    Spacer(Modifier.width(4.dp))
                }
                Text("Loopy", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun WatchedAppRow(insight: WatchedAppInsight) {
    val (badgeBg, badgeFg) = when (insight.riskBadge) {
        WatchRiskBadge.HIGH -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        WatchRiskBadge.MONEY -> ClemTheme.colors.warningContainer to ClemTheme.colors.onWarningContainer
        WatchRiskBadge.WORK -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        WatchRiskBadge.MEDIUM -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        WatchRiskBadge.SAFE -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(insight.app)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(insight.app.displayName, style = MaterialTheme.typography.titleMedium)
                Text(
                    insight.patternSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(color = badgeBg, contentColor = badgeFg, shape = RoundedCornerShape(12.dp)) {
                Text(
                    insight.riskBadge.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun TonightSwapChip(suggestion: SwapSuggestion, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(suggestion.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(6.dp))
            Text("${suggestion.minutes} min", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun MetricCard(title: String, value: Int, color: Color, modifier: Modifier) {
    Surface(modifier = modifier, color = color, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(value.toString(), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("This week", style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun timeGreeting(hour: Int): String = when (hour) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

private fun formatMinutes(minutes: Int) = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60}h"
    else -> "${minutes / 60}h ${minutes % 60}m"
}
