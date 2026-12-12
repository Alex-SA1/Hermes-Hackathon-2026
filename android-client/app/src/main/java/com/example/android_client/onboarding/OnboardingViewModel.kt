package com.example.android_client.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.android_client.core.AppContainer
import com.example.android_client.settings.UserSettings
import com.example.android_client.settings.WorkSchedule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime

/** One screen the user picked from the preset list, or typed themselves. */
data class OnboardingDraft(
    val step: Int = 0,
    val goalActivity: String = "",
    val bedtime: LocalTime = LocalTime.of(23, 0),
    val wakeTime: LocalTime = LocalTime.of(7, 0),
    val work: WorkSchedule? = null,
    val finished: Boolean = false,
)

private const val GOAL_SESSION_MINUTES = 20
const val ONBOARDING_STEPS = 4

/** Key for [com.example.android_client.core.AccountPreferences.flag]. */
const val ONBOARDING_DONE_FLAG = "onboarding_done"

class OnboardingViewModel(private val container: AppContainer, private val userId: String) : ViewModel() {
    private val _draft = MutableStateFlow(OnboardingDraft())
    val draft: StateFlow<OnboardingDraft> = _draft.asStateFlow()

    fun next() = _draft.update { it.copy(step = (it.step + 1).coerceAtMost(ONBOARDING_STEPS - 1)) }

    /** Returns false at the first step, so the caller knows to leave onboarding instead. */
    fun back(): Boolean {
        val current = _draft.value.step
        if (current == 0) return false
        _draft.update { it.copy(step = current - 1) }
        return true
    }

    fun selectGoal(activity: String) = _draft.update { it.copy(goalActivity = activity) }
    fun setBedtime(time: LocalTime) = _draft.update { it.copy(bedtime = time) }
    fun setWakeTime(time: LocalTime) = _draft.update { it.copy(wakeTime = time) }
    fun setWork(work: WorkSchedule?) = _draft.update { it.copy(work = work) }

    /** Saves the schedule and, if the user picked one, the goal. Then signals the screen is done. */
    fun finish() {
        viewModelScope.launch {
            val draft = _draft.value
            val settings = container.visibleData(userId).first().settings
            settings.save(
                UserSettings(
                    bedtime = draft.bedtime,
                    wakeTime = draft.wakeTime,
                    work = draft.work,
                    goalActivity = draft.goalActivity.takeIf { it.isNotBlank() },
                    goalSessionMinutes = draft.goalActivity.takeIf { it.isNotBlank() }?.let { GOAL_SESSION_MINUTES },
                )
            )
            _draft.update { it.copy(finished = true) }
        }
    }
}
