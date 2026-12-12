package com.example.android_client.friction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun ChallengeContent(index: Int, appName: String, onComplete: () -> Unit, onLeave: () -> Unit) {
    val kind = ChallengeKind.at(index)
    var answer by remember(index) { mutableStateOf("") }
    var message by remember(index) { mutableStateOf("") }
    val chosen = remember(index) { mutableStateListOf<Int>() }
    var showingPattern by remember(index) { mutableStateOf(true) }
    LaunchedEffect(index) {
        if (kind == ChallengeKind.PATTERN_MEMORY) {
            delay(3_000)
            showingPattern = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("A quick challenge", style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.tertiary)
        Text("Before continuing to $appName", style = MaterialTheme.typography.titleLarge)
        when (kind) {
            ChallengeKind.QUOTE -> {
                Text("Type: I can choose what matters now.")
                OutlinedTextField(value = answer, onValueChange = { answer = it },
                    label = { Text("Type the sentence") }, modifier = Modifier.fillMaxWidth())
            }
            ChallengeKind.OPPOSITE_ARROW -> {
                Text("Tap the direction opposite to this arrow")
                Text("→", style = MaterialTheme.typography.displayLarge)
                listOf(listOf("Up", "Down"), listOf("Left", "Right")).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { direction ->
                            OutlinedButton(onClick = { if (direction == "Left") onComplete()
                                else message = "Try the opposite direction." },
                                modifier = Modifier.weight(1f)) { Text(direction) }
                        }
                    }
                }
            }
            ChallengeKind.COLOR_WORD -> {
                Text("Choose the ink color, not the word")
                Text("BLUE", color = Color(0xFFB3261E), style = MaterialTheme.typography.displayMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Red", "Blue", "Green").forEach { color ->
                        OutlinedButton(onClick = { if (color == "Red") onComplete()
                            else message = "Look at the ink color." }) { Text(color) }
                    }
                }
            }
            ChallengeKind.SMALL_MATHS -> {
                Text("What is 7 + 4?")
                OutlinedTextField(value = answer, onValueChange = { value ->
                    answer = value.filter(Char::isDigit).take(3)
                }, label = { Text("Answer") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
            ChallengeKind.PATTERN_MEMORY -> {
                Text(if (showingPattern) "Remember the highlighted squares" else "Tap the same squares")
                for (row in 0..3) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (column in 0..3) {
                            val cell = row * 4 + column
                            val highlighted = if (showingPattern) cell in listOf(1, 6, 9)
                                else cell in chosen
                            OutlinedButton(onClick = {
                                if (!showingPattern) {
                                    if (cell in chosen) chosen.remove(cell) else chosen.add(cell)
                                }
                            }, modifier = Modifier.weight(1f), enabled = !showingPattern) {
                                Text(if (highlighted) "●" else "·")
                            }
                        }
                    }
                }
            }
        }
        if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
        if (kind == ChallengeKind.QUOTE || kind == ChallengeKind.SMALL_MATHS ||
            kind == ChallengeKind.PATTERN_MEMORY) {
            Button(onClick = {
                val correct = when (kind) {
                    ChallengeKind.QUOTE -> answer.trim().replace(Regex("\\s+"), " ")
                        .equals("I can choose what matters now.", ignoreCase = true)
                    ChallengeKind.SMALL_MATHS -> answer == "11"
                    ChallengeKind.PATTERN_MEMORY -> chosen.toSet() == setOf(1, 6, 9)
                    else -> false
                }
                if (correct) onComplete() else message = "Take another look and try again."
            }, enabled = !showingPattern || kind != ChallengeKind.PATTERN_MEMORY,
                modifier = Modifier.fillMaxWidth()) { Text("Continue") }
        }
        OutlinedButton(onClick = onLeave, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("Close $appName")
        }
    }
}
