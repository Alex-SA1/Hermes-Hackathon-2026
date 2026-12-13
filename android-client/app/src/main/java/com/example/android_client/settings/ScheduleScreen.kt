package com.example.android_client.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.SectionCard
import com.example.android_client.ui.components.SectionTone
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

val SUGGESTED_BEDTIME: LocalTime = LocalTime.of(23, 0)
val SUGGESTED_WAKE_TIME: LocalTime = LocalTime.of(7, 0)
val SUGGESTED_WORK = WorkSchedule(LocalTime.of(9, 0), LocalTime.of(18, 0),
    DayOfWeek.entries.filter { it < DayOfWeek.SATURDAY }.toSet())

@Composable
fun ScheduleScreen(viewModel: ScheduleViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsState()
    ClemScreen(title = "Sleep and work", onBack = onBack) {
        val loaded = settings ?: return@ClemScreen
        SectionCard(SectionTone.PROGRESS, Icons.Rounded.Bedtime, "Sleep", "A late scroll is worth a nudge") {
        TimeRow("Bedtime", loaded.bedtime, SUGGESTED_BEDTIME) { time -> viewModel.update { it.copy(bedtime = time) } }
        Spacer(Modifier.height(8.dp))
        TimeRow("Wake up", loaded.wakeTime, SUGGESTED_WAKE_TIME) { time -> viewModel.update { it.copy(wakeTime = time) } }
        }
        Spacer(Modifier.height(12.dp))
        SectionCard(SectionTone.GOOD, Icons.Rounded.Work, "Work", "So is a work email out of hours") {
        WorkSwitch(on = loaded.work != null) { on -> viewModel.update { it.copy(work = if (on) SUGGESTED_WORK else null) } }
        loaded.work?.let { work ->
            WorkHours(work) { change -> viewModel.update { it.copy(work = it.work?.let(change)) } }
        }
        }
    }
}

@Composable
fun WorkSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("I have work hours", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Switch(checked = on, onCheckedChange = null)
        }
    }
}

@Composable
fun WorkHours(work: WorkSchedule, onChange: ((WorkSchedule) -> WorkSchedule) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    Spacer(Modifier.height(8.dp))
    TimeRow("Work starts", work.start, work.start) { time -> onChange { it.copy(start = time) } }
    Spacer(Modifier.height(8.dp))
    TimeRow("Work ends", work.end, work.end) { time -> onChange { it.copy(end = time) } }
    Spacer(Modifier.height(16.dp))
    Text("Work days", style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DayOfWeek.entries.forEach { day ->
            val selected = day in work.days
            FilterChip(
                selected = selected,
                // A schedule needs at least one day. To have none, turn work hours off.
                enabled = !selected || work.days.size > 1,
                onClick = { onChange { it.withDayToggled(day) } },
                label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
            )
        }
    }
}

/** Ignores a change that would leave no days: two quick taps can both arrive before the chip is disabled. */
private fun WorkSchedule.withDayToggled(day: DayOfWeek): WorkSchedule {
    val changed = if (day in days) days - day else days + day
    return if (changed.isEmpty()) this else copy(days = changed)
}

@Composable
fun TimeRow(title: String, time: LocalTime?, suggested: LocalTime, onPick: (LocalTime) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    Surface(onClick = { picking = true }, color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(time?.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)) ?: "Not set",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (picking) TimeDialog(title, time ?: suggested, onDismiss = { picking = false }) {
        picking = false
        onPick(it)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(title: String, initial: LocalTime, onDismiss: () -> Unit, onPick: (LocalTime) -> Unit) {
    val picker = rememberTimePickerState(initial.hour, initial.minute)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(picker) },
        confirmButton = { TextButton(onClick = { onPick(LocalTime.of(picker.hour, picker.minute)) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
