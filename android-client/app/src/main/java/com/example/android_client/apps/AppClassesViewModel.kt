package com.example.android_client.apps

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

class AppClassesViewModel(container: AppContainer, userId: String, private val context: Context) : ViewModel() {
    private val visibleData = container.visibleData(userId)

    /** Null until loaded. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val apps = visibleData.flatMapLatest { it.apps.observeAll() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Only the risk is the user's call. The category says what kind of app it is, so it stays. */
    fun setRisk(app: ClassifiedApp, riskLevel: RiskLevel) {
        val category = app.appClass?.categoryCode ?: AppCategories.OTHER
        viewModelScope.launch {
            visibleData.first().apps.setUserClass(app.app.id, riskLevel, category)
            runCatching { SyncScheduler.signal(context) }
        }
    }
}
