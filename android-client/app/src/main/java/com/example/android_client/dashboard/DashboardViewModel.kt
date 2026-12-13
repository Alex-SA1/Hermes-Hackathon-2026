package com.example.android_client.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.android_client.ClemenTimeApplication
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.reflection.CheckIn
import com.example.android_client.settings.UserSettings
import com.example.android_client.sync.SyncScheduler
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val loading: Boolean = true,
    val selectedDate: LocalDate = LocalDate.now(),
    val settings: UserSettings = UserSettings(),
    val summary: DashboardSummary? = null,
    val latestLoopId: String? = null,
    val error: String? = null,
    val recentSwaps: List<SwapRecord> = emptyList(),
    val availableAppNames: List<String> = emptyList(),
    val browserActivity: List<BrowserActivity> = emptyList(),
)

data class BrowserActivity(val site: String, val patternCode: String, val occurredAt: Instant, val sample: Boolean)

data class SwapRecord(
    val activity: String,
    val minutes: Int,
    val date: LocalDate,
    val replacedAppName: String? = null,
)

private data class DashboardInputs(
    val events: List<PatternEvent>, val actions: List<ProgressAction>, val checkIns: List<CheckIn>,
    val settings: UserSettings, val message: String?,
)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as ClemenTimeApplication).container
    private val userId = MutableStateFlow<String?>(null)
    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val error = MutableStateFlow<String?>(null)

    val state = userId.filterNotNull().flatMapLatest { id ->
        container.visibleData(id).flatMapLatest { data ->
            val inputs = combine(
                data.patternEvents.observeBetween(Instant.EPOCH, Instant.parse("9999-12-31T23:59:59Z")),
                data.progressActions.observeAll(), data.checkIns.observeAll(), data.settings.observe(), error,
            ) { events, actions, checkIns, settings, message ->
                DashboardInputs(events, actions, checkIns, settings, message)
            }
            combine(inputs, data.appSessions.observeAll(), data.apps.observeAll(), selectedDate) { snapshot, sessions, apps, chosenDate ->
                val (events, actions, checkIns, settings, message) = snapshot
                val zone = ZoneId.systemDefault()
                DashboardUiState(
                    loading = false,
                    selectedDate = chosenDate,
                    settings = settings,
                    summary = summarizeDashboard(events, actions, checkIns, settings, chosenDate, zone, sessions, apps),
                    latestLoopId = events.firstOrNull {
                        it.patternCode == com.example.android_client.patterns.PatternCodes.CHECK_AND_CLOSE &&
                            it.occurredAt.atZone(zone).toLocalDate() == chosenDate
                    }?.id,
                    error = message,
                    browserActivity = events.asSequence()
                        .filter { it.appId.startsWith("CHROME_EXTENSION:") && it.occurredAt.atZone(zone).toLocalDate() == chosenDate }
                        .sortedByDescending { it.occurredAt }
                        .take(3)
                        .map { BrowserActivity(it.appId.removePrefix("CHROME_EXTENSION:"), it.patternCode,
                            it.occurredAt, it.ruleVersion == "chrome-demo-1") }
                        .toList(),
                    recentSwaps = actions.filter { it.type == ProgressActionType.HABIT_SWAP }
                        .sortedByDescending { it.occurredAt }.take(20).map {
                            SwapRecord(
                                activity = it.activity.orEmpty(),
                                minutes = it.minutes ?: 0,
                                date = it.occurredAt.atZone(zone).toLocalDate(),
                                replacedAppName = it.replacedAppName,
                            )
                        },
                    availableAppNames = run {
                        val highest = apps.filter {
                            val risk = it.appClass?.riskLevel
                            risk == com.example.android_client.apps.RiskLevel.HIGH ||
                                risk == com.example.android_client.apps.RiskLevel.MONEY
                        }
                        val pool = highest.ifEmpty {
                            apps.filter {
                                val risk = it.appClass?.riskLevel
                                risk != null && risk != com.example.android_client.apps.RiskLevel.SAFE
                            }
                        }
                        pool.sortedWith(
                            compareBy<com.example.android_client.apps.ClassifiedApp> {
                                it.appClass?.riskLevel ?: com.example.android_client.apps.RiskLevel.SAFE
                            }.thenBy { it.app.displayName.lowercase() }
                        ).map { it.app.displayName }.distinct().take(6)
                    },
                )
            }.onStart { emit(DashboardUiState(selectedDate = selectedDate.value)) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    fun bind(id: String) { userId.value = id }

    fun selectDate(date: LocalDate) { selectedDate.value = date }

    fun saveGoal(activity: String, sessionMinutes: Int) = write {
        require(activity.isNotBlank() && sessionMinutes in 1..240)
        val data = container.visibleData(userId.value ?: return@write).first()
        data.settings.save(data.settings.observe().first().copy(
            goalActivity = activity.trim(), goalSessionMinutes = sessionMinutes))
    }

    fun recordResisted() = write {
        val data = container.visibleData(userId.value ?: return@write).first()
        data.progressActions.record(ProgressAction(type = ProgressActionType.URGE_RESISTED,
            occurredAt = Instant.now(), patternEventId = state.value.latestLoopId))
    }

    fun recordSwap(
        activity: String,
        minutes: Int,
        replacedAppName: String? = null,
        onSaved: () -> Unit = {},
    ) = write(onSaved) {
        require(activity.isNotBlank() && minutes in 1..240)
        val data = container.visibleData(userId.value ?: return@write).first()
        data.progressActions.record(
            ProgressAction(
                type = ProgressActionType.HABIT_SWAP,
                occurredAt = Instant.now(),
                activity = activity.trim(),
                minutes = minutes,
                replacedAppName = replacedAppName?.trim()?.takeIf { it.isNotEmpty() },
            )
        )
    }

    fun clearError() { error.value = null }

    fun syncNow() { SyncScheduler.signal(getApplication()) }

    private fun write(onSaved: () -> Unit = {}, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                error.value = null
                runCatching { SyncScheduler.signal(getApplication()) }
                onSaved()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error.value = "Could not save this just now. Please try again."
            }
        }
    }
}
