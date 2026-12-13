package com.example.android_client.friction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Four arrow keys laid out like a direction pad. */
@Composable
internal fun ArrowPad(onDirection: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        PadKey(Modifier.size(72.dp), onClick = { onDirection("Up") }) { Icon(Icons.Rounded.ArrowUpward, "Up") }
        Row {
            PadKey(Modifier.size(72.dp), onClick = { onDirection("Left") }) { Icon(Icons.Rounded.KeyboardArrowLeft, "Left") }
            Spacer(Modifier.size(72.dp))
            PadKey(Modifier.size(72.dp), onClick = { onDirection("Right") }) { Icon(Icons.Rounded.KeyboardArrowRight, "Right") }
        }
        PadKey(Modifier.size(72.dp), onClick = { onDirection("Down") }) { Icon(Icons.Rounded.ArrowDownward, "Down") }
    }
}

/** A number keypad that edits [value]; the screen's own button still checks the answer. */
@Composable
internal fun NumberPad(value: String, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            value.ifEmpty { "?" },
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", DELETE))
            .forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { key ->
                        val size = Modifier.weight(1f).height(52.dp)
                        when (key) {
                            "" -> Spacer(size)
                            DELETE -> PadKey(size, onClick = { onChange(value.dropLast(1)) }) {
                                Icon(Icons.AutoMirrored.Rounded.Backspace, "Delete")
                            }
                            else -> PadKey(size, onClick = { onChange((value + key).take(MAX_DIGITS)) }) {
                                Text(key, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
    }
}

private const val DELETE = "delete"
private const val MAX_DIGITS = 3

@Composable
private fun PadKey(modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        onClick,
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}
