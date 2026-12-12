package com.example.android_client.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.android_client.core.AppContainer
import com.example.android_client.sync.SyncScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ScheduleViewModel(container: AppContainer, userId: String, private val context: Context) : ViewModel() {
    private val visibleData = container.visibleData(userId)
    private val saving = Mutex()

    /** Null until loaded, so the screen never shows "Not set" by mistake. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val settings = visibleData.flatMapLatest { it.settings.observe() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** One change at a time, so two quick taps can't overwrite each other. */
    fun update(change: (UserSettings) -> UserSettings) {
        viewModelScope.launch {
            saving.withLock {
                val settings = visibleData.first().settings
                settings.save(change(settings.observe().first()))
                runCatching { SyncScheduler.signal(context) }
            }
        }
    }
}
