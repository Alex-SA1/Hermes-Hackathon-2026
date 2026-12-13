package com.example.android_client.demo

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.android_client.ClementineApplication
import com.example.android_client.nudges.Nudge
import com.example.android_client.nudges.nudgeTitle
import com.example.android_client.sync.SyncScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant

data class DemoUiState(
    val enabled: Boolean = false,
    val busy: Boolean = false,
    val patterns: Int = 0,
    val checkIns: Int = 0,
    val journalEntries: Int = 0,
)

data class AccountDemoUiState(
    val loading: Boolean = true,
    val busy: Boolean = false,
    val seeded: Boolean = false,
    val message: String? = null,
    val error: String? = null,
)

class DemoModeViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as ClementineApplication).container
    private val demo = container.demoMode
    private val busy = MutableStateFlow(false)
    val accountState = MutableStateFlow(AccountDemoUiState())

    val state = combine(
        demo.enabled,
        busy,
        demo.data.patternEvents.observeBetween(Instant.EPOCH, FAR_FUTURE),
        demo.data.checkIns.observeAll(),
        demo.data.journal.observeAll(),
    ) { enabled, busy, patterns, checkIns, journal ->
        DemoUiState(enabled, busy, patterns.size, checkIns.size, journal.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DemoUiState(demo.enabled.value))

    fun setEnabled(enabled: Boolean) {
        if (busy.value) return
        if (!enabled) return demo.turnOff()
        busy.value = true
        viewModelScope.launch {
            try { demo.turnOn() } finally { busy.value = false }
        }
    }

    fun trigger(trigger: DemoTrigger) {
        viewModelScope.launch { demo.trigger(trigger) }
    }

    fun bindAccount(userId: String) {
        viewModelScope.launch {
            try {
                accountState.value = AccountDemoUiState(seeded = container.accountData(userId).demoSeed.isSeeded(),
                    loading = false)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                accountState.value = AccountDemoUiState(loading = false, error = "Could not read account demo data.")
            }
        }
    }

    fun seedAccount(userId: String) = runAccount(userId) { seeder ->
        if (seeder.seed()) "Sample history added to this account." else "Sample history is already here."
    }

    fun clearAccount(userId: String) = runAccount(userId) { seeder ->
        seeder.clear()
        "Sample account history removed. Your own records are still here."
    }

    fun showAccountNudge(userId: String, trigger: DemoTrigger, onNudge: (Nudge) -> Unit) = runAccount(userId) { seeder ->
        seeder.seed()
        demo.turnOff()
        val event = seeder.trigger(trigger)
        onNudge(Nudge(userId, event.id, event.appId, trigger.app.app.displayName,
            nudgeTitle(event, trigger.app.app.displayName)))
        "${trigger.label} added. Allow notifications if asked, then pull down to see the nudge."
    }

    private fun runAccount(userId: String, action: suspend (AccountDemoSeeder) -> String) {
        if (accountState.value.busy) return
        viewModelScope.launch {
            accountState.value = accountState.value.copy(busy = true, message = null, error = null)
            try {
                val seeder = container.accountData(userId).demoSeed
                val message = action(seeder)
                runCatching { SyncScheduler.signal(getApplication()) }
                accountState.value = AccountDemoUiState(loading = false, seeded = seeder.isSeeded(), message = message)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                accountState.value = accountState.value.copy(loading = false, error = error.message ?: "Demo action failed.")
            } finally {
                accountState.value = accountState.value.copy(busy = false)
            }
        }
    }

    private companion object {
        val FAR_FUTURE: Instant = Instant.ofEpochMilli(Long.MAX_VALUE)
    }
}
