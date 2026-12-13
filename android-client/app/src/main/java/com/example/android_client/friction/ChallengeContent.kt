package com.example.android_client.friction

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.delay

/** Answers from the short questionnaire challenge, saved privately to the journal. */
data class ChallengeReflection(
    val planned: String,
    val controlLevel: Int,
    val alternative: String,
) {
    fun formatForJournal(appName: String): String {
        val controlText = when (controlLevel) {
            0 -> "On autopilot"
            1 -> "Mostly autopilot"
            2 -> "Somewhere in between"
            3 -> "Mostly in control"
            else -> "Fully in control"
        }
        return buildString {
            appendLine("Before opening $appName:")
            appendLine("• Planned to open: $planned")
            appendLine("• Felt: $controlText")
            append("• Rather be doing: $alternative")
        }
    }
}

internal data class ArrowPrompt(val symbol: String, val opposite: String)

internal val ARROW_PROMPTS = listOf(
    ArrowPrompt("↑", "Down"),
    ArrowPrompt("↓", "Up"),
    ArrowPrompt("←", "Right"),
    ArrowPrompt("→", "Left"),
)

internal fun pickArrowPrompt(random: Random = Random.Default): ArrowPrompt =
    ARROW_PROMPTS[random.nextInt(ARROW_PROMPTS.size)]

internal data class ColorOption(val name: String, val color: Color)

internal val STROOP_COLORS = listOf(
    ColorOption("Red", Color(0xFFC62828)),
    ColorOption("Blue", Color(0xFF1565C0)),
    ColorOption("Green", Color(0xFF2E7D32)),
    ColorOption("Yellow", Color(0xFFC58B00)),
)

internal data class ColorWordPrompt(val word: String, val ink: ColorOption)

internal fun pickColorWordPrompt(random: Random = Random.Default): ColorWordPrompt {
    val ink = STROOP_COLORS[random.nextInt(STROOP_COLORS.size)]
    val words = STROOP_COLORS.filter { it.name != ink.name }
    val word = words[random.nextInt(words.size)].name.uppercase()
    return ColorWordPrompt(word, ink)
}

private val ALTERNATIVE_OPTIONS = listOf("Sleeping", "Guitar", "Talking to someone", "Nothing, this is fine")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChallengeContent(
    index: Int,
    appName: String,
    onComplete: () -> Unit,
    onLeave: () -> Unit,
    onReflection: (ChallengeReflection) -> Unit = {},
) {
    val kind = ChallengeKind.at(index)
    var answer by remember(index) { mutableStateOf("") }
    var message by remember(index) { mutableStateOf("") }
    val chosen = remember(index) { mutableStateListOf<Int>() }
    var showingPattern by remember(index) { mutableStateOf(true) }
    val arrowPrompt = remember(index) { pickArrowPrompt() }
    val colorPrompt = remember(index) { pickColorWordPrompt() }
    var planned by remember(index) { mutableStateOf<String?>(null) }
    var controlSlider by remember(index) { mutableFloatStateOf(2f) }
    var alternative by remember(index) { mutableStateOf<String?>(null) }

    LaunchedEffect(index) {
        if (kind == ChallengeKind.PATTERN_MEMORY) {
            delay(3_000)
            showingPattern = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "A quick challenge",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.tertiary,
        )
        Text("Before continuing to $appName", style = MaterialTheme.typography.titleLarge)
        when (kind) {
            ChallengeKind.QUOTE -> {
                Text("Type: I can choose what matters now.")
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it },
                    label = { Text("Type the sentence") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            ChallengeKind.OPPOSITE_ARROW -> {
                Text("Tap the direction opposite to this arrow")
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        arrowPrompt.symbol,
                        style = MaterialTheme.typography.displayLarge,
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
                    )
                }
                listOf(listOf("Up", "Down"), listOf("Left", "Right")).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { direction ->
                            OutlinedButton(
                                onClick = {
                                    if (direction == arrowPrompt.opposite) onComplete()
                                    else message = "Try the opposite direction."
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text(direction) }
                        }
                    }
                }
            }
            ChallengeKind.COLOR_WORD -> {
                Text("What colour is the ink? Ignore what the word says.")
                Text(
                    colorPrompt.word,
                    color = colorPrompt.ink.color,
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                )
                listOf(listOf("Red", "Blue"), listOf("Green", "Yellow")).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { colorName ->
                            OutlinedButton(
                                onClick = {
                                    if (colorName == colorPrompt.ink.name) onComplete()
                                    else message = "Look at the ink colour."
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text(colorName) }
                        }
                    }
                }
            }
            ChallengeKind.SMALL_MATHS -> {
                Text("What is 7 + 4?")
                OutlinedTextField(
                    value = answer,
                    onValueChange = { value -> answer = value.filter(Char::isDigit).take(3) },
                    label = { Text("Answer") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            ChallengeKind.PATTERN_MEMORY -> {
                Text(if (showingPattern) "Remember the highlighted squares" else "Tap the same squares")
                for (row in 0..3) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (column in 0..3) {
                            val cell = row * 4 + column
                            val highlighted = if (showingPattern) cell in listOf(1, 6, 9) else cell in chosen
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (highlighted) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.primaryContainer,
                                    )
                                    .toggleable(value = highlighted, enabled = !showingPattern, role = Role.Checkbox) {
                                        if (cell in chosen) chosen.remove(cell) else chosen.add(cell)
                                    }
                                    .semantics { contentDescription = "Square ${cell + 1}" },
                            )
                        }
                    }
                }
            }
            ChallengeKind.SHORT_QUESTIONNAIRE -> {
                Text("Did you plan to open $appName right now?", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Yes, planned", "Not really").forEach { option ->
                        FilterChip(
                            selected = planned == option,
                            onClick = { planned = option },
                            label = { Text(option) },
                        )
                    }
                }
                Text("How in control do you feel?", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = controlSlider,
                    onValueChange = { controlSlider = it },
                    valueRange = 0f..4f,
                    steps = 3,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("On autopilot", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Fully in control", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("What would you rather be doing?", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ALTERNATIVE_OPTIONS.forEach { option ->
                        FilterChip(
                            selected = alternative == option,
                            onClick = { alternative = option },
                            label = { Text(option) },
                        )
                    }
                }
            }
        }
        if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
        if (kind == ChallengeKind.QUOTE || kind == ChallengeKind.SMALL_MATHS ||
            kind == ChallengeKind.PATTERN_MEMORY || kind == ChallengeKind.SHORT_QUESTIONNAIRE) {
            val ready = when (kind) {
                ChallengeKind.PATTERN_MEMORY -> !showingPattern
                ChallengeKind.SHORT_QUESTIONNAIRE -> planned != null && alternative != null
                else -> true
            }
            Button(
                onClick = {
                    if (kind == ChallengeKind.SHORT_QUESTIONNAIRE) {
                        onReflection(
                            ChallengeReflection(
                                planned = planned ?: "Not really",
                                controlLevel = controlSlider.roundToInt(),
                                alternative = alternative ?: "Nothing, this is fine",
                            )
                        )
                        onComplete()
                    } else {
                        val correct = when (kind) {
                            ChallengeKind.QUOTE -> answer.trim().replace(Regex("\\s+"), " ")
                                .equals("I can choose what matters now.", ignoreCase = true)
                            ChallengeKind.SMALL_MATHS -> answer == "11"
                            ChallengeKind.PATTERN_MEMORY -> chosen.toSet() == setOf(1, 6, 9)
                            else -> false
                        }
                        if (correct) onComplete() else message = "Take another look and try again."
                    }
                },
                enabled = ready,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Continue") }
        }
        OutlinedButton(onClick = onLeave, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("Close $appName")
        }
    }
}
