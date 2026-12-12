package com.example.android_client.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.android_client.settings.SUGGESTED_WAKE_TIME
import com.example.android_client.settings.SUGGESTED_WORK
import com.example.android_client.settings.TimeRow
import com.example.android_client.settings.WorkHours
import com.example.android_client.settings.WorkSchedule
import com.example.android_client.settings.WorkSwitch
import java.time.LocalTime

@Composable
fun ScheduleStep(
    bedtime: LocalTime,
    wakeTime: LocalTime,
    work: WorkSchedule?,
    onBedtimeChange: (LocalTime) -> Unit,
    onWakeTimeChange: (LocalTime) -> Unit,
    onWorkChange: (WorkSchedule?) -> Unit,
) {
    Column {
        Text("When do you sleep and work?", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Text(
            "Late-night scrolling and after-hours work are judged against these, so normal use never gets flagged.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Text("SLEEP", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        TimeRow("Bedtime", bedtime, bedtime, onBedtimeChange)
        Spacer(Modifier.height(8.dp))
        TimeRow("Wake up", wakeTime, SUGGESTED_WAKE_TIME, onWakeTimeChange)
        Spacer(Modifier.height(24.dp))
        Text("WORK DAYS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        WorkSwitch(on = work != null) { on -> onWorkChange(if (on) SUGGESTED_WORK else null) }
        work?.let { schedule -> WorkHours(schedule) { change -> onWorkChange(change(schedule)) } }
    }
}
