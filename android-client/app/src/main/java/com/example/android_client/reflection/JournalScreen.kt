package com.example.android_client.reflection

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.android_client.apps.AppRepository
import com.example.android_client.patterns.PatternEventRepository
import com.example.android_client.sync.SyncScheduler
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.SectionCard
import com.example.android_client.ui.components.SectionTone
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val contexts = mapOf("ALONE" to "Alone", "FRIENDS" to "With friends", "WORK" to "At work", "HOBBY" to "Doing a hobby")
private val localDate = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
private val localTime = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
private const val EVENING_HOUR = 20
private const val INSIGHT_MIN_COUNT = 3

private fun moodOf(code: String?) = Mood.entries.find { it.code == code }

/** Selected day's journal entry and check-ins, embedded directly inside the Today/Day screen. */
@Composable
fun DayReflectionSection(
    selectedDate: LocalDate,
    journal: JournalRepository,
    checkIns: CheckInRepository,
    patternEvents: PatternEventRepository,
    apps: AppRepository,
    onOpenSwaps: () -> Unit,
) {
    val notes by remember(journal) { journal.observeAll() }.collectAsStateWithLifecycle(initialValue = null)
    val answers by remember(checkIns) { checkIns.observeAll() }.collectAsStateWithLifecycle(emptyList())
    val events by remember(patternEvents) { patternEvents.observeBetween(Instant.EPOCH, Instant.ofEpochMilli(Long.MAX_VALUE)) }
        .collectAsStateWithLifecycle(emptyList())
    val trackedApps by remember(apps) { apps.observeAll() }.collectAsStateWithLifecycle(emptyList())
    val appNameByEventId = remember(events, trackedApps) {
        val displayNames = trackedApps.associate { it.app.id to it.app.displayName }
        events.associate { it.id to displayNames[it.appId] }
    }
    val zone = ZoneId.systemDefault()
    val dayEntries = remember(notes, selectedDate) {
        notes.orEmpty().filter { it.entryDate == selectedDate }.sortedByDescending { it.updatedAt }
    }
    val primaryEntry = dayEntries.firstOrNull()
    val dayCheckIns = remember(answers, selectedDate) {
        answers.filter { it.occurredAt.atZone(zone).toLocalDate() == selectedDate }
            .sortedByDescending { it.occurredAt }
    }
    val scope = rememberCoroutineScope()
    var editor by rememberSaveable(selectedDate.toString()) { mutableStateOf<String?>(null) }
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

    SectionCard(SectionTone.PROGRESS, Icons.Rounded.EditNote, "Journal & check-ins", "Write a few lines or answer in a tap") {
        Column(Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { error = false; editor = "check_in" }) {
                    Text("Check in")
                }
                Button(
                    onClick = { error = false; editor = "journal" },
                    enabled = notes != null,
                ) {
                    Text(if (primaryEntry == null) "Write entry" else "Edit entry")
                }
            }

            val insightText = remember(answers) { insight(answers) }
            if (insightText != null && selectedDate == LocalDate.now()) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                ) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(insightText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            TextButton(onClick = onOpenSwaps, contentPadding = PaddingValues(0.dp)) {
                                Text("Set it up")
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            if (dayEntries.isEmpty() && dayCheckIns.isEmpty()) {
                Text(
                    text = "No journal entry or check-ins for this day yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                var shownAny = false
                dayEntries.forEach { entry ->
                    if (shownAny) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    JournalRow(entry)
                    shownAny = true
                }
                dayCheckIns.forEach { checkIn ->
                    if (shownAny) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    CheckInRow(checkIn, checkIn.patternEventId?.let(appNameByEventId::get))
                    shownAny = true
                }
            }
        }
    }

    val dismiss = { if (!saving) editor = null }
    when (editor) {
        "check_in" -> CheckInEditor(saving, error, dismiss) { context, mood ->
            save {
                val occurredAt = if (selectedDate == LocalDate.now()) Instant.now()
                else selectedDate.atTime(LocalTime.now()).atZone(zone).toInstant()
                checkIns.save(
                    CheckIn(
                        promptCode = "REFLECTION",
                        contextCode = context,
                        moodCode = mood,
                        occurredAt = occurredAt,
                    )
                )
            }
        }
        "journal" -> if (notes != null) JournalEditor(primaryEntry, saving, error, dismiss) { body, mood, private ->
            save {
                val now = Instant.now()
                journal.save(
                    primaryEntry?.copy(body = body, moodCode = mood, isPrivate = private, updatedAt = now)
                        ?: JournalEntry(
                            entryDate = selectedDate,
                            body = body,
                            moodCode = mood,
                            isPrivate = private,
                            createdAt = now,
                            updatedAt = now,
                        ),
                )
            }
        }
    }
}

@Composable
fun JournalScreen(
    journal: JournalRepository,
    checkIns: CheckInRepository,
    patternEvents: PatternEventRepository,
    apps: AppRepository,
    onOpenSwaps: () -> Unit,
) {
    val notes by remember(journal) { journal.observeAll() }.collectAsStateWithLifecycle(initialValue = null)
    val answers by remember(checkIns) { checkIns.observeAll() }.collectAsStateWithLifecycle(emptyList())
    val events by remember(patternEvents) { patternEvents.observeBetween(Instant.EPOCH, Instant.ofEpochMilli(Long.MAX_VALUE)) }
        .collectAsStateWithLifecycle(emptyList())
    val trackedApps by remember(apps) { apps.observeAll() }.collectAsStateWithLifecycle(emptyList())
    val appNameByEventId = remember(events, trackedApps) {
        val displayNames = trackedApps.associate { it.app.id to it.app.displayName }
        events.associate { it.id to displayNames[it.appId] }
    }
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
        SectionCard(SectionTone.PROGRESS, Icons.Rounded.EditNote, "Today", "Write a few lines or answer in a tap") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { error = false; editor = "check_in" }) { Text("Check in") }
                Button(
                    onClick = { error = false; editor = "journal" },
                    enabled = notes != null,
                ) { Text(if (todayNote == null) "Write today's entry" else "Edit today's entry") }
            }
        }

        val insightText = remember(answers) { insight(answers) }
        insightText?.let { text ->
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            ) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        TextButton(onClick = onOpenSwaps, contentPadding = PaddingValues(0.dp)) {
                            Text("Set it up")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionCard(SectionTone.GOOD, Icons.Rounded.History, "History", "Your answers and entries, newest first") {
        val groups = remember(notes, answers, appNameByEventId) { groupHistory(notes.orEmpty(), answers, appNameByEventId) }
        if (notes != null && groups.isEmpty()) Text("Your journal is empty.")
        groups.forEach { group ->
            Text(group.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            group.items.forEach { item ->
                when (item) {
                    is HistoryItem.Journal -> JournalRow(item.entry)
                    is HistoryItem.Check -> CheckInRow(item.checkIn, item.appName)
                }
            }
        }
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
        "journal" -> if (notes != null) JournalEditor(todayNote, saving, error, dismiss) { body, mood, private ->
            save {
                val now = Instant.now()
                journal.save(
                    todayNote?.copy(body = body, moodCode = mood, isPrivate = private, updatedAt = now)
                        ?: JournalEntry(
                            entryDate = today, body = body, moodCode = mood, isPrivate = private,
                            createdAt = now, updatedAt = now,
                        ),
                )
                runCatching { SyncScheduler.signal(appContext) }
            }
        }
    }
}

private sealed interface HistoryItem {
    val at: Instant
    data class Journal(val entry: JournalEntry) : HistoryItem { override val at: Instant get() = entry.updatedAt }
    data class Check(val checkIn: CheckIn, val appName: String?) : HistoryItem { override val at: Instant get() = checkIn.occurredAt }
}

private class HistoryGroup(val label: String, val items: List<HistoryItem>)

private fun groupHistory(
    notes: List<JournalEntry>,
    answers: List<CheckIn>,
    appNameByEventId: Map<String, String?>,
): List<HistoryGroup> {
    val zone = ZoneId.systemDefault()
    val items = notes.map(HistoryItem::Journal) +
        answers.map { HistoryItem.Check(it, it.patternEventId?.let(appNameByEventId::get)) }
    val today = LocalDate.now()
    return items.sortedByDescending { it.at }
        .groupBy { it.at.atZone(zone).toLocalDate() }
        .toSortedMap(compareByDescending { it })
        .map { (date, dayItems) ->
            val label = when (date) {
                today -> "Tonight"
                today.minusDays(1) -> "Yesterday"
                else -> date.format(localDate)
            }
            HistoryGroup(label, dayItems)
        }
}

/** "You often say X after 8pm when you're Y", when the same mood+context repeats at night. */
private fun insight(answers: List<CheckIn>): String? {
    val evening = answers.filter { it.occurredAt.atZone(ZoneId.systemDefault()).hour >= EVENING_HOUR }
    val (mood, context) = evening
        .filter { it.moodCode != null && it.contextCode != null }
        .groupingBy { it.moodCode to it.contextCode }
        .eachCount()
        .maxByOrNull { it.value }
        ?.takeIf { it.value >= INSIGHT_MIN_COUNT }
        ?.key ?: return null
    val moodLabel = moodOf(mood)?.label?.lowercase() ?: return null
    val contextLabel = contexts[context]?.lowercase() ?: return null
    return "You often feel $moodLabel after 8pm when you're $contextLabel. Want a bedtime swap ready for that?"
}

@Composable
private fun JournalRow(entry: JournalEntry) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            moodOf(entry.moodCode)?.let {
                Icon(painterResource(it.icon), contentDescription = it.label, modifier = Modifier.padding(top = 2.dp))
            }
            Text(
                if (entry.isPrivate) "Journal · Private" else "Journal",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        entry.title?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
        Text(entry.body)
    }
}

@Composable
private fun CheckInRow(answer: CheckIn, appName: String?) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            moodOf(answer.moodCode)?.let {
                Icon(painterResource(it.icon), contentDescription = it.label, modifier = Modifier.padding(top = 2.dp))
            }
            Text(
                "${appName ?: "Check-in"} · ${answer.occurredAt.atZone(ZoneId.systemDefault()).format(localTime)}",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val selections = listOfNotNull(
            answer.contextCode?.let { contexts[it] ?: it },
            CheckInOutcome.label(answer.outcomeCode),
        )
        if (selections.isNotEmpty()) Text(selections.joinToString(" · "))
        answer.answerText?.let { Text("“$it”") }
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
    var mood by rememberSaveable { mutableStateOf<Mood?>(null) }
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
                MoodPicker(mood) { mood = it }
                if (error) Text("Couldn't save your check-in. Try again.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && context != null && mood != null,
                onClick = { onSave(requireNotNull(context), requireNotNull(mood).code) },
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
    onSave: (String, String?, Boolean) -> Unit,
) {
    var body by rememberSaveable { mutableStateOf(entry?.body.orEmpty()) }
    var mood by rememberSaveable { mutableStateOf(moodOf(entry?.moodCode)) }
    var private by rememberSaveable { mutableStateOf(entry?.isPrivate ?: true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Today's journal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Today, overall", style = MaterialTheme.typography.labelLarge)
                MoodPicker(mood) { mood = it }
                OutlinedTextField(
                    body, { body = it },
                    label = { Text("What pulled you to your phone today, and what pulled you away?") },
                    minLines = 3, maxLines = 6,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().toggleable(
                        value = private,
                        enabled = !saving,
                        role = Role.Switch,
                        onValueChange = { private = it },
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Keep private")
                        Text(
                            "Never in a therapist report",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = private, onCheckedChange = null)
                }
                if (error) Text("Couldn't save your entry. Try again.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(enabled = !saving && body.isNotBlank(), onClick = { onSave(body.trim(), mood?.code, private) }) {
                Text("Save entry")
            }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )
}
