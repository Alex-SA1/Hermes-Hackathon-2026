package com.example.android_client.reflection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.sync.SyncScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val contexts = mapOf("ALONE" to "Alone", "FRIENDS" to "With friends", "WORK" to "At work", "HOBBY" to "Doing a hobby")
private val moods = mapOf("AWFUL" to "Awful", "MEH" to "Meh", "OKAY" to "Okay", "GOOD" to "Good")
private val localDate = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
private val localDateTime = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)

@Composable
fun JournalScreen(journal: JournalRepository, checkIns: CheckInRepository) {
    val notes by remember(journal) { journal.observeAll() }.collectAsStateWithLifecycle(initialValue = null)
    val answers by remember(checkIns) { checkIns.observeAll() }.collectAsStateWithLifecycle(emptyList())
    val today = LocalDate.now()
    val todayNote = notes?.firstOrNull { it.entryDate == today }
    val scope = rememberCoroutineScope()
    val appContext = LocalContext.current
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }

    fun save(write: suspend () -> Unit) {
        if (saving) return
        saving = true
        error = false
        scope.launch {
            try {
                write()
                editor = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = true
            } finally {
                saving = false
            }
        }
    }

    ClemScreen(title = "Journal") {
        Button(onClick = { error = false; editor = "check_in" }) { Text("Check in") }
        Button(
            onClick = { error = false; editor = "journal" },
            enabled = notes != null,
        ) { Text(if (todayNote == null) "Write today's entry" else "Edit today's entry") }

        SectionTitle("Journal entries")
        notes?.let { entries ->
            if (entries.isEmpty()) Text("Your journal is empty.")
            entries.forEach { entry ->
                Text(
                    if (entry.isPrivate) "${entry.entryDate.format(localDate)} · Private" else entry.entryDate.format(localDate),
                    style = MaterialTheme.typography.labelLarge,
                )
                entry.title?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
                Text(entry.body, modifier = Modifier.padding(bottom = 12.dp))
            }
        }
        SectionTitle("Past answers")
        if (answers.isEmpty()) Text("Your check-ins will appear here.")
        answers.forEach { answer ->
            Text(
                answer.occurredAt.atZone(ZoneId.systemDefault()).format(localDateTime),
                style = MaterialTheme.typography.labelLarge,
            )
            val selections = listOfNotNull(
                answer.contextCode?.let { contexts[it] ?: it },
                answer.moodCode?.let { moods[it] ?: it },
            )
            if (selections.isNotEmpty()) Text(selections.joinToString(" · "))
            answer.answerText?.let { Text(it) }
            Text(if (answer.isPrivate) "Private" else "Check-in", modifier = Modifier.padding(bottom = 12.dp))
        }
    }

    val dismiss = { if (!saving) editor = null }
    when (editor) {
        "check_in" -> CheckInEditor(saving, error, dismiss) { context, mood ->
            save {
                checkIns.save(CheckIn(
                    promptCode = "REFLECTION",
                    contextCode = context,
                    moodCode = mood,
                    occurredAt = Instant.now(),
                ))
                runCatching { SyncScheduler.signal(appContext) }
            }
        }
        "journal" -> if (notes != null) JournalEditor(todayNote, saving, error, dismiss) { body, private ->
            save {
                val now = Instant.now()
                journal.save(
                    todayNote?.copy(body = body, isPrivate = private, updatedAt = now)
                        ?: JournalEntry(entryDate = today, body = body, isPrivate = private, createdAt = now, updatedAt = now),
                )
                runCatching { SyncScheduler.signal(appContext) }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckInEditor(
    saving: Boolean,
    error: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var context by rememberSaveable { mutableStateOf<String?>(null) }
    var mood by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Check in") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("What were you doing?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    contexts.forEach { (code, label) ->
                        FilterChip(selected = code == context, onClick = { context = code }, label = { Text(label) })
                    }
                }
                Text("How did you feel?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    moods.forEach { (code, label) ->
                        FilterChip(selected = code == mood, onClick = { mood = code }, label = { Text(label) })
                    }
                }
                if (error) Text("Couldn't save your check-in. Try again.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && context != null && mood != null,
                onClick = { onSave(requireNotNull(context), requireNotNull(mood)) },
            ) { Text("Save check-in") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun JournalEditor(
    entry: JournalEntry?,
    saving: Boolean,
    error: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Boolean) -> Unit,
) {
    var body by rememberSaveable { mutableStateOf(entry?.body.orEmpty()) }
    var private by rememberSaveable { mutableStateOf(entry?.isPrivate ?: true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Today's journal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(body, { body = it }, label = { Text("Journal note") }, minLines = 3, maxLines = 6)
                Row(
                    modifier = Modifier.fillMaxWidth().toggleable(
                        value = private,
                        enabled = !saving,
                        role = Role.Switch,
                        onValueChange = { private = it },
                    ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Private entry")
                    Switch(checked = private, onCheckedChange = null)
                }
                if (error) Text("Couldn't save your entry. Try again.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(enabled = !saving && body.isNotBlank(), onClick = { onSave(body.trim(), private) }) {
                Text("Save entry")
            }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )
}
