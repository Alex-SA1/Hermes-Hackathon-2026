package com.example.android_client.friction

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.android_client.ui.theme.ClemTheme
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant

/** A Compose window above the watched app. Android can always remove an overlay itself. */
class InterventionOverlay(
    context: Context,
    private val onStay: (Int) -> Unit,
    private val onLeave: () -> Unit,
    private val onEmergencyExit: () -> Unit,
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val owner = OverlayOwner()
    private val state = mutableStateOf<Intervention?>(null)
    private var view: ComposeView? = null
    private val appContext = context

    fun render(intervention: Intervention?) {
        state.value = intervention
        if (intervention == null) {
            view?.let { runCatching { windowManager.removeView(it) } }
            view = null
            return
        }
        if (view != null) return
        val composeView = ComposeView(appContext)
        composeView.setViewTreeLifecycleOwner(owner)
        composeView.setViewTreeViewModelStoreOwner(owner)
        composeView.setViewTreeSavedStateRegistryOwner(owner)
        composeView.setContent {
            ClemTheme {
                state.value?.let { InterventionContent(it, onStay, onLeave, onEmergencyExit) }
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.CENTER }
        try {
            windowManager.addView(composeView, params)
            view = composeView
        } catch (_: SecurityException) {
            // Permission may have been removed while the window was being prepared.
            state.value = null
        }
    }

    fun close() {
        render(null)
        owner.close()
    }
}

private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle = registry
    override val savedStateRegistry: SavedStateRegistry = saved.savedStateRegistry
    override val viewModelStore = ViewModelStore()

    init {
        saved.performAttach()
        saved.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun close() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        viewModelStore.clear()
    }
}

@Composable
private fun InterventionContent(
    intervention: Intervention,
    onStay: (Int) -> Unit,
    onLeave: () -> Unit,
    onEmergencyExit: () -> Unit,
) {
    var reason by remember(intervention.lastEventId) { mutableStateOf<String?>(null) }
    var minutes by remember(intervention.lastEventId) { mutableIntStateOf(5) }
    var emergencyStep by remember(intervention.lastEventId) { mutableIntStateOf(0) }
    var now by remember(intervention.deadline) { mutableStateOf(Instant.now()) }
    LaunchedEffect(intervention.deadline) {
        while (true) {
            now = Instant.now()
            delay(1_000)
        }
    }
    val pause = intervention.stage == Intervention.Stage.PAUSE
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = if (pause) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
        contentColor = if (pause) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                when (intervention.stage) {
                    Intervention.Stage.INTENTION -> "A moment to choose"
                    Intervention.Stage.FIRST_WARNING -> "A heads-up"
                    Intervention.Stage.FINAL_WARNING -> "One last heads-up"
                    Intervention.Stage.PAUSE -> "Just a pause, not a punishment"
                },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                when (intervention.stage) {
                    Intervention.Stage.INTENTION -> if (intervention.isReminder)
                        "Your planned time in ${intervention.appName} is up. Would you like to leave?"
                    else "Why are you opening ${intervention.appName}?"
                    Intervention.Stage.FIRST_WARNING ->
                        "A pattern is building in ${intervention.appName}. You can leave it here."
                    Intervention.Stage.FINAL_WARNING ->
                        "If you keep going, a 15-minute pause is next."
                    Intervention.Stage.PAUSE ->
                        "${intervention.appName} is covered for a little while. Take a breath."
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            if (intervention.stage == Intervention.Stage.FINAL_WARNING) {
                Spacer(Modifier.height(20.dp))
                val remaining = intervention.deadline?.let {
                    Duration.between(now, it).toMillis().coerceAtLeast(0)
                } ?: 0L
                LinearProgressIndicator(
                    progress = { 1f - remaining.toFloat() /
                        Intervention.FINAL_WARNING_DURATION.toMillis().toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFFB3261E),
                    trackColor = Color(0xFFFFDAD6),
                )
            }
            if (intervention.stage == Intervention.Stage.INTENTION && !intervention.isReminder) {
                Spacer(Modifier.height(20.dp))
                listOf("Reply to someone", "Watch one thing", "Just bored", "Not sure").forEach { option ->
                    FilterChip(
                        selected = reason == option,
                        onClick = { reason = option },
                        label = { Text(option) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("How long do you intend to stay?", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15).forEach { option ->
                        FilterChip(
                            selected = minutes == option,
                            onClick = { minutes = option },
                            label = { Text("$option min") },
                        )
                    }
                }
            }
            if (intervention.deadline != null) {
                Spacer(Modifier.height(24.dp))
                val remaining = Duration.between(now, intervention.deadline).seconds.coerceAtLeast(0)
                Text(
                    "%02d:%02d".format(remaining / 60, remaining % 60),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.displayLarge,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(24.dp))
            if (pause && emergencyStep > 0) {
                Text(
                    if (emergencyStep == 1) "Is it important to continue right now?"
                    else "What needs your attention?",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(12.dp))
                if (emergencyStep == 1) {
                    Button(onClick = { emergencyStep = 2 }, modifier = Modifier.fillMaxWidth()) {
                        Text("Yes, it's urgent")
                    }
                    OutlinedButton(onClick = { emergencyStep = 0 }, modifier = Modifier.fillMaxWidth()) {
                        Text("I can wait")
                    }
                } else {
                    Text("A person, safety, work, or something else: you decide what matters.")
                    Button(onClick = onEmergencyExit, modifier = Modifier.fillMaxWidth()) {
                        Text("Continue to ${intervention.appName}")
                    }
                }
            } else {
                Button(onClick = onLeave, modifier = Modifier.fillMaxWidth()) {
                    Text(if (pause) "Leave ${intervention.appName}" else "Close ${intervention.appName}")
                }
                if (!pause) {
                    OutlinedButton(onClick = { onStay(minutes) }, modifier = Modifier.fillMaxWidth()) {
                        Text(when (intervention.stage) {
                            Intervention.Stage.INTENTION -> if (intervention.isReminder)
                                "Continue for $minutes min" else "Open for $minutes min"
                            Intervention.Stage.FIRST_WARNING -> "Got it"
                            Intervention.Stage.FINAL_WARNING -> "Keep going"
                            else -> ""
                        })
                    }
                } else {
                    OutlinedButton(onClick = { emergencyStep = 1 }, modifier = Modifier.fillMaxWidth()) {
                        Text("Emergency exit")
                    }
                }
            }
        }
    }
}
