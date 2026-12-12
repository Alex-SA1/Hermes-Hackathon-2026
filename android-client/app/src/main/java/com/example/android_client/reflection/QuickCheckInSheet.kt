package com.example.android_client.reflection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.android_client.R

private val companies = listOf("ALONE" to "Alone", "FRIENDS" to "Friends", "WORK" to "Work", "HOBBY" to "Hobby")
private val reasons = listOf("Bored", "Stressed", "Avoiding something", "Habit", "Actually wanted to")

/** What the user picked in the sheet. Everything is optional. */
internal data class QuickAnswers(
    val contextCode: String? = null,
    val moodCode: String? = null,
    val reasons: List<String> = emptyList(),
    val note: String = "",
) {
    /** The reasons and the note share the check-in's one text answer. */
    val answerText: String?
        get() = listOf(reasons.joinToString(", "), note.trim()).filter { it.isNotEmpty() }
            .joinToString(". ").ifEmpty { null }

    val isEmpty get() = contextCode == null && moodCode == null && answerText == null
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun QuickCheckInSheet(
    appName: String,
    onBackToApp: (QuickAnswers) -> Unit,
    onCloseApp: (QuickAnswers) -> Unit,
    onDismiss: () -> Unit,
) {
    var context by rememberSaveable { mutableStateOf<String?>(null) }
    var mood by rememberSaveable { mutableStateOf<Mood?>(null) }
    var chosen by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var note by rememberSaveable { mutableStateOf("") }
    val answers = {
        QuickAnswers(context, mood?.code, reasons.filter { it in chosen }, note)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Quick check-in", style = MaterialTheme.typography.titleLarge)
            Label("WHO ARE YOU WITH?")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                companies.forEach { (code, label) ->
                    CheckChip(label, context == code) { context = code.takeUnless { context == code } }
                }
            }
            Label("HOW ARE YOU FEELING?")
            MoodPicker(mood) { mood = it }
            Label("WHY DID YOU OPEN ${appName.uppercase()}?")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                reasons.forEach { reason ->
                    CheckChip(reason, reason in chosen) {
                        chosen = if (reason in chosen) chosen - reason else chosen + reason
                    }
                }
            }
            OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(),
                placeholder = { Text("Add a note (optional)") }, maxLines = 4)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = { onBackToApp(answers()) }) { Text("Back to $appName") }
                Button(onClick = { onCloseApp(answers()) }) { Text("Close $appName") }
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun CheckChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(18.dp)) }
        } else null,
    )
}
