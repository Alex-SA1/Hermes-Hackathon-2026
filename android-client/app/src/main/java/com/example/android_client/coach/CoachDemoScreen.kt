package com.example.android_client.coach

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.SectionCard
import com.example.android_client.ui.components.SectionTone

private const val SAMPLE_BEDTIME = "11:30 PM"
private const val SUGGESTED_BEDTIME = "11:00 PM"

private enum class DemoPrompt(val question: String, val reply: String) {
    PATTERNS(
        "What did you notice?",
        "In this sample week, three late-night scrolling sessions started near bedtime. That could be a good moment for a small change.",
    ),
    CHANGE(
        "What could I try tonight?",
        "If you want to wind down earlier, try setting your bedtime to $SUGGESTED_BEDTIME. You can preview the change below.",
    ),
}

@Composable
fun CoachDemoScreen(onBack: () -> Unit) {
    var asked by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var applied by rememberSaveable { mutableStateOf(false) }

    ClemScreen(title = "Coach demo", onBack = onBack) {
        SectionCard(
            SectionTone.GOOD, Icons.Rounded.Chat, "Your coach", "Sample conversation for the presentation",
        ) {
            Text("Want to reflect on your phone use or try a small change?")
        }
        Spacer(Modifier.height(12.dp))
        asked.forEach { name ->
            val prompt = DemoPrompt.valueOf(name)
            CoachMessage("You", prompt.question, fromCoach = false)
            CoachMessage("Coach", prompt.reply, fromCoach = true)
        }
        DemoPrompt.entries.filter { it.name !in asked }.forEach { prompt ->
            OutlinedButton(onClick = { asked = ArrayList(asked + prompt.name) }) {
                Text(prompt.question)
            }
        }
        if (DemoPrompt.CHANGE.name in asked) {
            BedtimeSuggestion(applied = applied, onApply = { applied = true })
        }
    }
}

@Composable
private fun CoachMessage(speaker: String, message: String, fromCoach: Boolean) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        colors = CardDefaults.cardColors(containerColor = if (fromCoach) colors.surfaceContainer else colors.primaryContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(speaker, style = MaterialTheme.typography.labelLarge)
            Text(message)
        }
    }
}

@Composable
private fun BedtimeSuggestion(applied: Boolean, onApply: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Try an earlier bedtime", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column {
                    Text("Before", style = MaterialTheme.typography.labelLarge)
                    Text(SAMPLE_BEDTIME)
                }
                Column {
                    Text("After", style = MaterialTheme.typography.labelLarge)
                    Text(SUGGESTED_BEDTIME)
                }
            }
            if (applied) {
                Text("Demo bedtime is now $SUGGESTED_BEDTIME.")
            } else {
                Text("This changes the sample bedtime for this demo.")
                Button(onClick = onApply) { Text("Apply to demo") }
            }
        }
    }
}
