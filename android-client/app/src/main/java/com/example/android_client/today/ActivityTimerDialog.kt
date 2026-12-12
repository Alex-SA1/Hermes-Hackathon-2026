package com.example.android_client.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Live countdown session dialog launched from "Use it for <goal> -> Start" and "Try tonight instead" chips.
 * Distinct from HobbyLogDialog (which manually logs a past activity).
 */
@Composable
fun ActivityTimerDialog(
    activity: String,
    plannedMinutes: Int,
    onDismiss: () -> Unit,
    onFinishAndLog: (activity: String, loggedMinutes: Int) -> Unit,
) {
    val totalSeconds = (plannedMinutes.coerceIn(1, 240)) * 60
    var remainingSeconds by rememberSaveable(activity, plannedMinutes) { mutableIntStateOf(totalSeconds) }
    var running by rememberSaveable(activity, plannedMinutes) { mutableStateOf(true) }

    LaunchedEffect(running, remainingSeconds) {
        if (running && remainingSeconds > 0) {
            delay(1_000)
            remainingSeconds -= 1
        }
    }

    val elapsedSeconds = (totalSeconds - remainingSeconds).coerceAtLeast(0)
    val minutesToLog = if (remainingSeconds == 0) {
        plannedMinutes.coerceIn(1, 240)
    } else {
        ((elapsedSeconds + 59) / 60).coerceAtLeast(1)
    }
    val fraction = remainingSeconds.toFloat() / totalSeconds.coerceAtLeast(1).toFloat()
    val accent = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(activity, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (remainingSeconds == 0) "Session complete! Ready to log it?"
                    else if (running) "Enjoy your time away from the scroll."
                    else "Paused — pick back up whenever you're ready.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                Box(Modifier.size(164.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 10.dp.toPx()
                        val diameter = size.minDimension - stroke
                        val topLeft = Offset(stroke / 2f, stroke / 2f)
                        val arcSize = Size(diameter, diameter)
                        drawArc(
                            color = track,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = accent,
                            startAngle = -90f,
                            sweepAngle = 360f * fraction,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                    Text(
                        "%02d:%02d".format(remainingSeconds / 60, remainingSeconds % 60),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (remainingSeconds > 0) {
                        OutlinedButton(onClick = { running = !running }) {
                            Text(if (running) "Pause" else "Resume")
                        }
                    }
                    Button(onClick = { onFinishAndLog(activity, minutesToLog) }) {
                        Text(if (remainingSeconds == 0) "Log $minutesToLog min" else "Finish & log")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
