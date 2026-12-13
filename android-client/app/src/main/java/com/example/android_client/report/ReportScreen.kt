package com.example.android_client.report

import android.app.DatePickerDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.SectionCard
import com.example.android_client.ui.components.SectionTone
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportScreen(model: ReportViewModel, onBack: () -> Unit, openPreview: Boolean = false) {
    val context = LocalContext.current
    val state by model.state.collectAsStateWithLifecycle()
    val preview by model.preview.collectAsStateWithLifecycle()
    val failed by model.failed.collectAsStateWithLifecycle()
    val generating by model.generating.collectAsStateWithLifecycle()
    var pickingEntries by rememberSaveable { mutableStateOf(false) }

    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state?.period) {
        if (openPreview && !opened && state?.period != null) {
            opened = true
            model.openPreview()
        }
    }

    preview?.let { file ->
        BackHandler(onBack = model::closePreview)
        PdfPreview(file, model::closePreview)
        return
    }

    if (pickingEntries) {
        BackHandler { pickingEntries = false }
        ClemScreen(title = "Pick entries", onBack = { pickingEntries = false }) {
            val current = state
            if (current != null) {
                if (current.journal.isEmpty()) Text("There are no shareable entries in this date range.")
                current.journal.forEach { entry ->
                    ReportOption(
                        label = entry.title ?: entry.entryDate.readable(),
                        detail = entry.body,
                        checked = entry.id in current.choices.journalIds,
                    ) { checked ->
                        model.change { it.copy(journalIds = it.journalIds.withSelection(entry.id, checked)) }
                    }
                }
            }
            Button(onClick = { pickingEntries = false }) { Text("Done") }
        }
        return
    }

    ClemScreen(title = "Therapist report", onBack = onBack) {
        val current = state
        if (current == null) {
            CircularProgressIndicator()
            return@ClemScreen
        }
        val today = LocalDate.now()
        SectionCard(SectionTone.PROGRESS, Icons.Rounded.DateRange, "Date range", "Which days go in") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReportRange.entries.forEach { range ->
                FilterChip(
                    selected = current.choices.range == range,
                    onClick = {
                        model.change {
                            it.copy(
                                range = range,
                                custom = if (range == ReportRange.CUSTOM) it.custom ?: Period(today, today) else it.custom,
                            )
                        }
                    },
                    label = { Text(range.label) },
                )
            }
        }
        when (current.choices.range) {
            ReportRange.SINCE_SESSION -> OutlinedButton(onClick = {
                pickDate(context, current.lastSession ?: today, latest = today, onPick = model::setLastSession)
            }) {
                Text(current.lastSession?.let { "Last session: ${it.readable()}" } ?: "Set last session date")
            }
            ReportRange.CUSTOM -> current.period?.let { period ->
                OutlinedButton(onClick = {
                    pickDate(context, period.from, latest = period.to) { date ->
                        model.change { it.copy(custom = Period(date, period.to)) }
                    }
                }) { Text("Start: ${period.from.readable()}") }
                OutlinedButton(onClick = {
                    pickDate(context, period.to, earliest = period.from, latest = today) { date ->
                        model.change { it.copy(custom = Period(period.from, date)) }
                    }
                }) { Text("End: ${period.to.readable()}") }
            }
            ReportRange.ALL -> current.period?.let { Text(it.readable()) }
        }
        current.period?.let { Text("${current.patterns} patterns in this range") }
        }
        Spacer(Modifier.height(12.dp))
        SectionCard(SectionTone.GOOD, Icons.Rounded.Checklist, "Include in the report", "You choose what is shared") {
        val selected = current.journal.count { it.id in current.choices.journalIds }
        ReportSection.entries.forEach { section ->
            val picked = if (section == ReportSection.JOURNAL) " · $selected picked" else ""
            ListItem(
                headlineContent = { Text(section.label) },
                supportingContent = { Text(section.detail + picked) },
                trailingContent = { Switch(section in current.choices.sections, onCheckedChange = null) },
                modifier = Modifier.toggleable(section in current.choices.sections, role = Role.Switch) { checked ->
                    model.change { it.copy(sections = it.sections.withSelection(section, checked)) }
                },
            )
        }
        ListItem(
            headlineContent = { Text("Private notes") },
            supportingContent = { Text("Stay on your phone") },
            trailingContent = { Text("Never") },
        )
        if (ReportSection.JOURNAL in current.choices.sections) {
            OutlinedButton(enabled = current.period != null, onClick = { pickingEntries = true }) {
                Text(if (selected == 0) "Pick entries" else "Pick entries ($selected selected)")
            }
        }
        }
        if (failed) Text("Couldn't create the PDF. Try again.", color = MaterialTheme.colorScheme.error)
        Button(
            enabled = current.period != null && !generating,
            onClick = model::openPreview,
            modifier = Modifier.padding(top = 12.dp),
        ) { Text(if (generating) "Creating PDF…" else "Preview PDF") }
    }
}

@Composable
private fun ReportOption(label: String, checked: Boolean, detail: String? = null, onCheck: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = onCheck)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(checked, onCheckedChange = null)
        Text(detail?.let { "$label · $it" } ?: label, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PdfPreview(report: ReportFile, onClose: () -> Unit) {
    val context = LocalContext.current
    var page by rememberSaveable(report.file.path) { mutableIntStateOf(0) }
    var shareFailed by remember(report) { mutableStateOf(false) }
    val rendered by produceState<Result<Bitmap>?>(null, report, page) {
        value = null
        value = withContext(Dispatchers.IO) { runCatching { renderPage(report.file, page, width = 900) } }
    }

    ClemScreen(title = "PDF preview", onBack = onClose) {
        val bitmap = rendered?.getOrNull()
        Button(enabled = bitmap != null, onClick = {
            shareFailed = !shareReport(context, report)
        }) { Text("Share PDF") }
        if (shareFailed) Text("Couldn't open the share sheet.", color = MaterialTheme.colorScheme.error)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(enabled = page > 0, onClick = { page-- }) { Text("Previous") }
            Text("Page ${page + 1} of ${report.pageTexts.size}")
            OutlinedButton(enabled = page < report.pageTexts.lastIndex, onClick = { page++ }) { Text("Next") }
        }
        when {
            bitmap != null -> Image(bitmap.asImageBitmap(), report.pageTexts[page], Modifier.fillMaxWidth())
            rendered == null -> CircularProgressIndicator()
            else -> Text("Couldn't show this page.", color = MaterialTheme.colorScheme.error)
        }
    }
}

private fun shareReport(context: Context, report: ReportFile): Boolean = try {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", report.file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("Therapist report", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Share therapist report"))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: IllegalArgumentException) {
    false
}

private fun pickDate(
    context: Context,
    current: LocalDate,
    earliest: LocalDate? = null,
    latest: LocalDate,
    onPick: (LocalDate) -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val dialog = DatePickerDialog(context, { _, year, month, day ->
        onPick(LocalDate.of(year, month + 1, day))
    }, current.year, current.monthValue - 1, current.dayOfMonth)
    earliest?.let { dialog.datePicker.minDate = it.atStartOfDay(zone).toInstant().toEpochMilli() }
    dialog.datePicker.maxDate = latest.atStartOfDay(zone).toInstant().toEpochMilli()
    dialog.show()
}

private fun <T> Set<T>.withSelection(item: T, checked: Boolean) = if (checked) this + item else this - item
