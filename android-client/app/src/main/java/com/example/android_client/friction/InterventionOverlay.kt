package com.example.android_client.friction

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.android_client.ClemenTimeApplication
import com.example.android_client.apps.CategoryPrompts
import com.example.android_client.ui.theme.AccentOrange
import com.example.android_client.ui.theme.ClemTheme
import com.example.android_client.ui.theme.PauseBackground
import com.example.android_client.ui.theme.WarmBackground
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.delay

data class PauseSwapSuggestion(
    val title: String,
    val minutes: Int,
    val helpedCount: Int = 0,
)

/** A Compose window above the watched app. Android can always remove an overlay itself. */
class InterventionOverlay(
    context: Context,
    private val onStay: (Int) -> Unit,
    private val onLeave: () -> Unit,
    private val onEmergencyExit: () -> Unit,
    private val onReflection: (ChallengeReflection) -> Unit = {},
    private val onStartSwap: (PauseSwapSuggestion) -> Unit = {},
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val owner = OverlayOwner()
    private val state = mutableStateOf<Intervention?>(null)
    private val personalization = mutableStateOf(FrictionPreferences.PausePersonalization("", null))
    private val swapSuggestion = mutableStateOf(PauseSwapSuggestion("a short walk", 15, 0))
    private var view: ComposeView? = null
    private val appContext = context

    fun setPersonalization(value: FrictionPreferences.PausePersonalization) {
        personalization.value = value
    }

    fun setSwapSuggestion(value: PauseSwapSuggestion) {
        swapSuggestion.value = value
    }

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
            val darkMode by (appContext.applicationContext as ClemenTimeApplication)
                .container.themePreferences.darkMode.collectAsState()
            ClemTheme(darkTheme = darkMode) {
                state.value?.let {
                    InterventionContent(
                        intervention = it,
                        personalization = personalization.value,
                        swapSuggestion = swapSuggestion.value,
                        onStay = onStay,
                        onLeave = onLeave,
                        onEmergencyExit = onEmergencyExit,
                        onReflection = onReflection,
                        onStartSwap = onStartSwap,
                    )
                }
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
    personalization: FrictionPreferences.PausePersonalization,
    swapSuggestion: PauseSwapSuggestion,
    onStay: (Int) -> Unit,
    onLeave: () -> Unit,
    onEmergencyExit: () -> Unit,
    onReflection: (ChallengeReflection) -> Unit,
    onStartSwap: (PauseSwapSuggestion) -> Unit,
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
    val firstWarning = intervention.stage == Intervention.Stage.FIRST_WARNING
    val finalWarning = intervention.stage == Intervention.Stage.FINAL_WARNING
    val waiting = intervention.stage == Intervention.Stage.WAITING

    val (surfaceColor, contentColor) = when (intervention.stage) {
        Intervention.Stage.FIRST_WARNING -> ClemTheme.colors.warningContainer to ClemTheme.colors.onWarningContainer
        Intervention.Stage.FINAL_WARNING -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        Intervention.Stage.PAUSE -> PauseBackground to WarmBackground
        else -> MaterialTheme.colorScheme.background to MaterialTheme.colorScheme.onBackground
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = surfaceColor,
        contentColor = contentColor,
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            if (intervention.stage == Intervention.Stage.CHALLENGE) {
                ChallengeContent(
                    index = intervention.challengeIndex,
                    appName = intervention.appName,
                    onComplete = { onStay(intervention.intendedMinutes) },
                    onLeave = onLeave,
                    onReflection = onReflection,
                )
                return@Column
            }

            if (pause && personalization.photoPath != null) {
                val bitmap = remember(personalization.photoPath, personalization.revision) {
                    BitmapFactory.decodeFile(
                        personalization.photoPath,
                        BitmapFactory.Options().apply { inSampleSize = 4 },
                    )?.asImageBitmap()
                }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Your pause photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(200.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }

            if (firstWarning || finalWarning) {
                WarningLadderMeter(
                    filledSegments = intervention.warningSegmentsFilled,
                    loopCount = intervention.loopCount,
                    maxLoops = intervention.maxLoops,
                    activeColor = if (finalWarning) MaterialTheme.colorScheme.error else Color(0xFFB26A00),
                    trackColor = contentColor.copy(alpha = 0.2f),
                )
                Spacer(Modifier.height(16.dp))
            }

            Text(
                when (intervention.stage) {
                    Intervention.Stage.INTENTION -> "A moment to choose"
                    Intervention.Stage.WAITING -> "Take a breathing pause"
                    Intervention.Stage.CHALLENGE -> "A quick challenge"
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
                    Intervention.Stage.WAITING ->
                        "Breathe in slowly, then breathe out. You can continue when the timer ends."
                    Intervention.Stage.CHALLENGE -> "One short task before continuing."
                    Intervention.Stage.FIRST_WARNING ->
                        "Loops in ${intervention.appName} are climbing. Keep going and a 15-minute pause comes after one more warning."
                    Intervention.Stage.FINAL_WARNING ->
                        "Next loop pauses ${intervention.appName} for 15 minutes. Want to wind down on your own terms?"
                    Intervention.Stage.PAUSE ->
                        "${intervention.appName} is covered for a little while. Take a breath."
                },
                style = MaterialTheme.typography.bodyLarge,
            )

            if (pause && personalization.note.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text("“${personalization.note}”", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
            }

            if (finalWarning) {
                Spacer(Modifier.height(20.dp))
                val remaining = intervention.deadline?.let {
                    Duration.between(now, it).toMillis().coerceAtLeast(0)
                } ?: 0L
                LinearProgressIndicator(
                    progress = {
                        1f - remaining.toFloat() / Intervention.FINAL_WARNING_DURATION.toMillis().toFloat()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.error,
                    trackColor = contentColor.copy(alpha = 0.2f),
                )
            }

            if (intervention.stage == Intervention.Stage.INTENTION && !intervention.isReminder) {
                Spacer(Modifier.height(20.dp))
                CategoryPrompts.intentionReasons(intervention.categoryCode).forEach { option ->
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
                val remainingSeconds = Duration.between(now, intervention.deadline).seconds.coerceAtLeast(0)
                if (waiting || pause) {
                    val totalSeconds = if (pause) {
                        Intervention.PAUSE_DURATION.seconds.toInt()
                    } else {
                        intervention.waitingDurationSeconds.coerceAtLeast(1)
                    }
                    BreathingCountdownCircle(
                        remainingSeconds = remainingSeconds,
                        totalSeconds = totalSeconds,
                        accentColor = if (pause) AccentOrange else MaterialTheme.colorScheme.primary,
                        trackColor = contentColor.copy(alpha = 0.22f),
                        size = if (pause && personalization.photoPath != null) 144.dp else 188.dp,
                    )
                } else {
                    Text(
                        "%02d:%02d".format(remainingSeconds / 60, remainingSeconds % 60),
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.displayLarge,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            if (pause && emergencyStep == 0) {
                Spacer(Modifier.height(20.dp))
                Surface(
                    color = WarmBackground.copy(alpha = 0.12f),
                    contentColor = WarmBackground,
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Try ${swapSuggestion.minutes} min of ${swapSuggestion.title}?",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            if (swapSuggestion.helpedCount > 0)
                                "It helped ${swapSuggestion.helpedCount} ${if (swapSuggestion.helpedCount == 1) "time" else "times"} recently."
                            else "A calm alternative while you pause.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = WarmBackground.copy(alpha = 0.85f),
                        )
                        Button(
                            onClick = { onStartSwap(swapSuggestion) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Start a swap")
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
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
                    OutlinedButton(
                        onClick = { emergencyStep = 0 },
                        colors = if (pause) lightOutlinedColors() else ButtonDefaults.outlinedButtonColors(),
                        border = if (pause) lightOutline() else ButtonDefaults.outlinedButtonBorder(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("I can wait")
                    }
                } else {
                    Text("A person, safety, work, or something else: you decide what matters.")
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onEmergencyExit, modifier = Modifier.fillMaxWidth()) {
                        Text("Continue to ${intervention.appName}")
                    }
                }
            } else {
                Button(onClick = onLeave, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        when {
                            pause -> "Leave ${intervention.appName}"
                            finalWarning -> "Wind down now"
                            else -> "Close ${intervention.appName}"
                        }
                    )
                }
                if (!pause) {
                    OutlinedButton(
                        onClick = {
                            onStay(
                                if (intervention.stage == Intervention.Stage.WAITING)
                                    intervention.intendedMinutes else minutes
                            )
                        },
                        enabled = intervention.stage != Intervention.Stage.WAITING ||
                            intervention.deadline?.let { !now.isBefore(it) } == true,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            when (intervention.stage) {
                                Intervention.Stage.INTENTION -> if (intervention.isReminder)
                                    "Continue for $minutes min" else "Open for $minutes min"
                                Intervention.Stage.WAITING -> "Continue to a quick challenge"
                                Intervention.Stage.CHALLENGE -> "Continue"
                                Intervention.Stage.FIRST_WARNING -> "Got it"
                                Intervention.Stage.FINAL_WARNING -> "Keep going"
                                else -> ""
                            }
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = { emergencyStep = 1 },
                        colors = lightOutlinedColors(),
                        border = lightOutline(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Emergency exit")
                    }
                }
            }
        }
    }
}

/** For buttons on the dark pause screen, where the default orange outline is unreadable. */
@Composable
private fun lightOutlinedColors() = ButtonDefaults.outlinedButtonColors(contentColor = WarmBackground)

private fun lightOutline() = BorderStroke(1.dp, WarmBackground.copy(alpha = 0.7f))

@Composable
private fun WarningLadderMeter(
    filledSegments: Int,
    loopCount: Int,
    maxLoops: Int,
    activeColor: Color,
    trackColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { index ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(10.dp)
                        .background(
                            if (index < filledSegments) activeColor else trackColor,
                            RoundedCornerShape(5.dp),
                        )
                )
            }
        }
        Text(
            "Loop $loopCount of $maxLoops",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun BreathingCountdownCircle(
    remainingSeconds: Long,
    totalSeconds: Int,
    accentColor: Color,
    trackColor: Color,
    size: Dp,
) {
    val transition = rememberInfiniteTransition(label = "breathing")
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    var breathingIn by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(4_000)
            breathingIn = !breathingIn
        }
    }
    val fraction = (remainingSeconds.toFloat() / totalSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val strokeWidth = 10.dp.toPx()
                val diameter = this.size.minDimension - strokeWidth
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                val arcSize = Size(diameter, diameter)
                drawCircle(
                    color = accentColor.copy(alpha = 0.18f),
                    radius = (diameter / 2f) * pulse,
                )
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
            Text(
                "%02d:%02d".format(remainingSeconds / 60, remainingSeconds % 60),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (breathingIn) "Breathe in with the circle…" else "Breathe out slowly…",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
