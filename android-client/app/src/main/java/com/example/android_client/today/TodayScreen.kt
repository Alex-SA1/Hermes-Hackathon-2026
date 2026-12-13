package com.example.android_client.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.android_client.R
import com.example.android_client.dashboard.DashboardUiState
import com.example.android_client.dashboard.BrowserActivity
import com.example.android_client.dashboard.HobbyLogDialog
import com.example.android_client.dashboard.StartSwapDialog
import com.example.android_client.dashboard.closeAppToHome
import com.example.android_client.ui.components.ClemScreen
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    state: DashboardUiState,
    onOpenSettings: () -> Unit,
    onOpenThisWeek: () -> Unit = {},
    onSelectDate: (LocalDate) -> Unit = {},
    onSaveGoal: (String, Int) -> Unit,
    onSwap: (String, Int, String?, () -> Unit) -> Unit,
    onClearError: () -> Unit,
    onSyncNow: () -> Unit = {},
    dayReflectionSection: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    var showGoalDialog by rememberSaveable { mutableStateOf(false) }
    var showHobbyDialog by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var startSwapActivity by rememberSaveable { mutableStateOf<String?>(null) }
    var startSwapMinutes by rememberSaveable { mutableIntStateOf(20) }
    var goalActivity by rememberSaveable { mutableStateOf("") }
    var goalMinutes by rememberSaveable { mutableStateOf("20") }
    val summary = state.summary
    val today = remember { LocalDate.now() }
    val selectedDate = state.selectedDate
    val isToday = selectedDate == today
    val screenTitle = remember(selectedDate, today) {
        when (selectedDate) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> selectedDate.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
        }
    }
    val dateLabel = remember(selectedDate) {
        selectedDate.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault()))
    }
    val greeting = remember(isToday) {
        if (isToday) timeGreeting(LocalTime.now().hour) else "Day overview"
    }
    val weekRangeLabel = remember(summary?.weekStart, summary?.weekEnd) {
        val start = summary?.weekStart ?: return@remember null
        val end = summary.weekEnd
        val fmt = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
        "${start.format(fmt)} – ${end.format(fmt)}"
    }

    ClemScreen(
        title = screenTitle,
        actions = {
            IconButton(onClick = { showDatePicker = true }) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = "Pick a day")
            }
            IconButton(onClick = onOpenSettings) {
                Icon(painterResource(R.drawable.ic_settings), contentDescription = "Settings")
            }
        },
        floatingActionButton = {
            if (!state.loading && summary != null) {
                ExtendedFloatingActionButton(
                    onClick = { showHobbyDialog = true },
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ) {
                    Text("+ Log a hobby", fontWeight = FontWeight.Medium)
                }
            }
        },
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(dateLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(greeting, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            }
            if (!isToday) {
                TextButton(onClick = { onSelectDate(today) }) {
                    Text("Back to today")
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (state.loading || summary == null) {
            Text("Finding your moments…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val goal = state.settings.goalActivity
            val sessionMinutes = state.settings.goalSessionMinutes ?: 20

            // Clicking the reclaimed-time hero card opens the "This week" overview for the selected day's week.
            Surface(
                onClick = onOpenThisWeek,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Time reclaimed this week", style = MaterialTheme.typography.titleMedium)
                            if (weekRangeLabel != null) {
                                Text(
                                    weekRangeLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            "This week ›",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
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
                                Button(onClick = {
                                    startSwapActivity = goal
                                    startSwapMinutes = sessionMinutes
                                }) {
                                    Text("Start")
                                }
                            }
                        }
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
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("From Chrome", style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton(onClick = onSyncNow) { Text("Sync now") }
                    }
                    if (state.browserActivity.isEmpty()) {
                        Text("Browser activity will appear here after Chrome and this phone sync.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        state.browserActivity.forEach { activity ->
                            Spacer(Modifier.height(8.dp))
                            Text(activity.site, style = MaterialTheme.typography.titleSmall)
                            Text(browserActivityLabel(activity), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            val topSwapName = state.recentSwaps
                .groupingBy { it.activity }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard(
                    title = "Urges resisted",
                    value = summary.urgesResisted,
                    subtitle = "Tracked automatically",
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f),
                )
                MetricCard(
                    title = "Habit swaps",
                    value = summary.swaps,
                    subtitle = if (topSwapName != null) "$topSwapName worked best" else "This week",
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(16.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Compared to your usual",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "last 2 weeks",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    if (summary.highRiskTrends.isEmpty()) {
                        Text(
                            "App time comparisons will appear here once Usage Access records high-risk app sessions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        summary.highRiskTrends.forEachIndexed { idx, app ->
                            if (idx > 0) Spacer(Modifier.height(10.dp))
                            val delta = app.recentWeekMinutes - app.previousWeekMinutes
                            val deltaLabel = when {
                                delta < 0 -> "${formatMinutes(-delta)} less"
                                delta > 0 -> "${formatMinutes(delta)} more"
                                else -> "Same as last week"
                            }
                            val arrow = when {
                                delta < 0 -> "↘"
                                delta > 0 -> "↗"
                                else -> "→"
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            app.appName.firstOrNull()?.uppercase() ?: "?",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(app.appName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        deltaLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    arrow,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (delta <= 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            dayReflectionSection()

            Spacer(Modifier.height(20.dp))
            Text("Your records", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            if (summary.records.isEmpty()) {
                Text(
                    "Your first recorded moment will appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                summary.records.forEach { record ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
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
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            // Keep the bottom card clear of the floating Log a hobby button.
            Spacer(Modifier.height(88.dp))
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(selectedDate) {
            selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val todayUtcMillis = remember(today) {
            today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis <= todayUtcMillis

                override fun isSelectableYear(year: Int): Boolean =
                    year <= today.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            onSelectDate(if (picked.isAfter(today)) today else picked)
                        }
                        showDatePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = pickerState)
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
            initialActivity = state.settings.goalActivity.orEmpty(),
            initialMinutes = state.settings.goalSessionMinutes ?: 20,
            availableApps = state.availableAppNames,
            swapsLoggedCount = summary?.swaps ?: 0,
            onDismiss = { showHobbyDialog = false },
            onSave = { activity, minutes, replacedApp ->
                onSwap(activity, minutes, replacedApp) {}
                showHobbyDialog = false
            },
        )
    }

    startSwapActivity?.let { active ->
        StartSwapDialog(
            activity = active,
            minutes = startSwapMinutes,
            onCancel = { startSwapActivity = null },
            onLogAndClose = {
                startSwapActivity = null
                onSwap(active, startSwapMinutes, null) {
                    closeAppToHome(context)
                }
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
private fun MetricCard(title: String, value: Int, subtitle: String, color: Color, modifier: Modifier) {
    Surface(modifier = modifier, color = color, shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp)) {
            Text(value.toString(), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

private fun browserActivityLabel(activity: BrowserActivity): String {
    val pattern = when (activity.patternCode) {
        "LONG_BROWSE" -> "Long browser visit"
        "BROWSER_SWITCHING" -> "Rapid site switching"
        else -> "Browser pattern"
    }
    val time = activity.occurredAt.atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
    return "${if (activity.sample) "Demo · " else ""}$pattern · $time"
}
