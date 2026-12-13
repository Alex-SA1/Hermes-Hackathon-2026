package com.example.android_client.demo

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.android_client.ClemenTimeApplication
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

class DemoModeViewModel(application: Application) : AndroidViewModel(application) {
    private val demo = (application as ClemenTimeApplication).container.demoMode
    private val busy = MutableStateFlow(false)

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

    private companion object {
        val FAR_FUTURE: Instant = Instant.ofEpochMilli(Long.MAX_VALUE)
    }
}
