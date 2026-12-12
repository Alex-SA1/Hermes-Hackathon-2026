package com.example.android_client.apps

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.android_client.core.AppContainer
import com.example.android_client.sync.SyncScheduler
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppClassesViewModel internal constructor(
    private val repositoryForMode: (Boolean) -> AppRepository,
    private val demoEnabled: Flow<Boolean>,
    private val deviceApps: DeviceAppCatalog,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val syncContext: Context? = null,
) : ViewModel() {
    constructor(container: AppContainer, userId: String, context: Context) : this(
        repositoryForMode = { demo -> if (demo) container.demoMode.data.apps else container.accountData(userId).apps },
        demoEnabled = container.demoMode.enabled,
        deviceApps = container.deviceApps,
        syncContext = context.applicationContext,
    )

    /** Null until installed apps are synced (outside demo mode) and loaded from Room. */
    val apps: StateFlow<List<ClassifiedApp>?> =
        observeClassifiedApps(repositoryForMode, demoEnabled, deviceApps, ioDispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Only the risk is the user's call. The category says what kind of app it is, so it stays. */
    fun setRisk(app: ClassifiedApp, riskLevel: RiskLevel) {
        viewModelScope.launch {
            val demo = demoEnabled.first()
            updateAppRisk(repositoryForMode(demo), app, riskLevel)
            if (!demo) syncContext?.let { runCatching { SyncScheduler.signal(it) } }
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun observeClassifiedApps(
    repositoryForMode: (Boolean) -> AppRepository,
    demoEnabled: Flow<Boolean>,
    deviceApps: DeviceAppCatalog,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
): Flow<List<ClassifiedApp>> = demoEnabled.flatMapLatest { demo ->
    val repository = repositoryForMode(demo)
    if (demo) {
        repository.observeAll()
    } else {
        flow {
            val installed = withContext(ioDispatcher) { deviceApps.installedApps() }
            repository.syncInstalled(installed)
            emitAll(repository.observeAll())
        }
    }
}

internal suspend fun updateAppRisk(repository: AppRepository, app: ClassifiedApp, riskLevel: RiskLevel) {
    val category = app.appClass?.categoryCode ?: AppCategories.OTHER
    repository.setUserClass(app.app.id, riskLevel, category)
}
