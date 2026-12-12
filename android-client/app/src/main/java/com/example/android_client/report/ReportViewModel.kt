package com.example.android_client.report

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.android_client.core.AccountData
import com.example.android_client.core.AppContainer
import com.example.android_client.reflection.JournalEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

enum class ReportRange(val label: String) { SINCE_SESSION("Since last session"), CUSTOM("Custom"), ALL("All") }

data class ReportChoices(
    val range: ReportRange = ReportRange.SINCE_SESSION,
    val custom: Period? = null,
    val sections: Set<ReportSection> = ReportSection.entries.toSet(),
    val journalIds: Set<String> = emptySet(),
)

data class ReportUiState(
    val choices: ReportChoices,
    val lastSession: LocalDate?,
    /** Null until the user picks a date that the chosen range needs. */
    val period: Period?,
    val patterns: Int,
    /** Only entries the user didn't mark private can be picked. */
    val journal: List<JournalEntry>,
    val privateItems: Int,
)

const val LAST_SESSION = "last-session"

class ReportViewModel(container: AppContainer, userId: String, private val folder: File) : ViewModel() {
    private val zone = ZoneId.systemDefault()
    private val preferences = container.visiblePreferences(userId)
    private val choices = MutableStateFlow(ReportChoices())
    private val lastSession = MutableStateFlow<LocalDate?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val source = container.visibleData(userId).flatMapLatest { it.reportSource() }

    /** Null until loaded. */
    val state = combine(source, choices, lastSession, preferences.onEach { lastSession.value = it.date(LAST_SESSION) }) {
            source, choices, lastSession, _ ->
        describe(source, choices, lastSession)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _preview = MutableStateFlow<ReportFile?>(null)
    val preview = _preview.asStateFlow()
    private val _failed = MutableStateFlow(false)
    val failed = _failed.asStateFlow()
    private val _generating = MutableStateFlow(false)
    val generating = _generating.asStateFlow()

    fun change(change: (ReportChoices) -> ReportChoices) = choices.update(change)

    fun setLastSession(date: LocalDate) {
        viewModelScope.launch {
            preferences.first().setDate(LAST_SESSION, date)
            lastSession.value = date
        }
    }

    fun openPreview() {
        val ready = state.value ?: return
        val period = ready.period ?: return
        if (!_generating.compareAndSet(false, true)) return
        _failed.value = false
        viewModelScope.launch {
            try {
                val latest = source.first()
                _preview.value = withContext(Dispatchers.IO) {
                    val report = buildReport(latest, period, ready.choices.sections, ready.choices.journalIds, zone)
                    val destination = File(File(folder, UUID.randomUUID().toString()), "ClemenTime ${period.from} to ${period.to}.pdf")
                    writeReportPdf(report.lines(), destination)
                }
                _failed.value = false
            } catch (error: IOException) {
                Log.e("ClemReport", "Could not write the report", error)
                _failed.value = true
            } finally {
                _generating.value = false
            }
        }
    }

    fun closePreview() {
        _preview.value = null
    }

    private fun describe(source: ReportSource, choices: ReportChoices, lastSession: LocalDate?): ReportUiState {
        val today = LocalDate.now(zone)
        val period = when (choices.range) {
            ReportRange.SINCE_SESSION -> lastSession?.let { Period(minOf(it, today), today) }
            ReportRange.CUSTOM -> choices.custom
            ReportRange.ALL -> Period(source.firstDay(zone) ?: today, today)
        }
        fun inPeriod(moment: Instant) = period != null && moment.atZone(zone).toLocalDate() in period
        val journal = source.journal.filter { period != null && it.entryDate in period }
        return ReportUiState(
            choices, lastSession, period,
            patterns = source.events.count { inPeriod(it.occurredAt) },
            journal = journal.filter { !it.isPrivate },
            privateItems = journal.count { it.isPrivate } + source.checkIns.count { it.isPrivate && inPeriod(it.occurredAt) },
        )
    }
}

private fun ReportSource.firstDay(zone: ZoneId): LocalDate? = listOfNotNull(
    events.minOfOrNull { it.occurredAt }?.atZone(zone)?.toLocalDate(),
    checkIns.filter { !it.isPrivate }.minOfOrNull { it.occurredAt }?.atZone(zone)?.toLocalDate(),
    journal.filter { !it.isPrivate }.minOfOrNull { it.entryDate },
).minOrNull()?.coerceAtMost(LocalDate.now(zone))

private fun AccountData.reportSource(): Flow<ReportSource> = combine(
    patternEvents.observeBetween(Instant.EPOCH, Instant.ofEpochMilli(Long.MAX_VALUE)),
    checkIns.observeAll(), journal.observeAll(), apps.observeAll(),
) { events, checkIns, journal, apps ->
    ReportSource(events, checkIns, journal, apps.associate { it.app.id to it.app.displayName })
}
