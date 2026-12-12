package com.example.android_client.swaps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.android_client.dashboard.DashboardUiState
import com.example.android_client.dashboard.HobbyLogDialog
import com.example.android_client.dashboard.badgeProgressCelebration
import com.example.android_client.ui.components.ClemScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal data class SwapIdea(
    val code: String,
    val title: String,
    val symbol: String,
    val minutes: Int,
    val subtitle: String,
)

internal fun buildSwapCatalog(goalActivity: String?, topWatchedApp: String?): List<SwapIdea> = buildList {
    if (!goalActivity.isNullOrBlank()) {
        add(
            SwapIdea(
                code = "GOAL",
                title = goalActivity.trim(),
                symbol = "♪",
                minutes = 15,
                subtitle = "15 min · goal: ${goalActivity.trim()}",
            )
        )
    } else {
        add(
            SwapIdea(
                code = "GUITAR",
                title = "Play guitar",
                symbol = "♪",
                minutes = 15,
                subtitle = "15 min · creative break",
            )
        )
    }
    add(
        SwapIdea(
            code = "READ",
            title = "Read 10 pages",
            symbol = "▤",
            minutes = 10,
            subtitle = if (topWatchedApp != null) "10 min · instead of $topWatchedApp" else "10 min · quiet reset",
        )
    )
    add(
        SwapIdea(
            code = "WALK",
            title = "Walk around the block",
            symbol = "✦",
            minutes = 10,
            subtitle = "10 min · get moving",
        )
    )
    add(
        SwapIdea(
            code = "WATER",
            title = "Drink water & stretch",
            symbol = "✿",
            minutes = 5,
            subtitle = "5 min · quick reset",
        )
    )
    add(
        SwapIdea(
            code = "CALL",
            title = "Call someone",
            symbol = "☎",
            minutes = 10,
            subtitle = "10 min · real connection",
        )
    )
}

internal fun rankSwapsForMe(catalog: List<SwapIdea>, stats: Map<String, SwapStat>): List<Pair<SwapIdea, SwapStat>> =
    catalog
        .mapNotNull { idea -> stats[idea.code]?.takeIf { it.tried > 0 }?.let { idea to it } }
        .sortedWith(compareByDescending<Pair<SwapIdea, SwapStat>> { it.second.helped }.thenByDescending { it.second.tried })

internal fun swapContextLine(now: LocalTime): String {
    val timeText = now.format(DateTimeFormatter.ofPattern("HH:mm"))
    return when (now.hour) {
        in 5..11 -> "It's $timeText. Start the morning gently — these usually help:"
        in 12..17 -> "It's $timeText. Need a quick mental reset? These usually help:"
        in 18..21 -> "It's $timeText, winding down for the evening. These usually help:"
        else -> "It's $timeText and late. These calm swaps usually help:"
    }
}

private enum class SwapsTab(val label: String) {
    FOR_RIGHT_NOW("For right now"),
    WHAT_WORKS("What works for me"),
}

@Composable
fun SwapsScreen(
    completions: SwapCompletions,
    state: DashboardUiState,
    onLogHobby: (activity: String, minutes: Int, replacedAppName: String?) -> Unit = { _, _, _ -> },
) {
    val statList by remember(completions) { completions.observeStats() }.collectAsStateWithLifecycle(emptyList())
    val statsByCode = remember(statList) { statList.associateBy { it.swapCode } }
    val topWatchedApp = state.summary?.appsToWatch?.firstOrNull()?.app?.displayName
    val catalog = remember(state.settings.goalActivity, topWatchedApp) {
        buildSwapCatalog(state.settings.goalActivity, topWatchedApp)
    }
    var selectedTab by rememberSaveable { mutableStateOf(SwapsTab.FOR_RIGHT_NOW) }
    var showHobbyDialog by rememberSaveable { mutableStateOf(false) }
    var dialogInitialActivity by rememberSaveable { mutableStateOf("") }
    var dialogInitialMinutes by rememberSaveable { mutableIntStateOf(20) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val contextLine = remember { swapContextLine(LocalTime.now()) }
    val totalSwapsCount = state.summary?.swaps ?: state.recentSwaps.size

    fun completeSwap(idea: SwapIdea, helped: Boolean) {
        saving = true
        error = false
        scope.launch {
            try {
                completions.complete(idea.code, helped = helped)
                if (helped) {
                    onLogHobby(idea.title, idea.minutes, topWatchedApp)
                    snackbarHostState.showSnackbar(badgeProgressCelebration(totalSwapsCount, idea.title))
                } else {
                    snackbarHostState.showSnackbar("Noted — we'll remember ${idea.title} didn't help this time.")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = true
            } finally {
                saving = false
            }
        }
    }

    ClemScreen(
        title = "Swaps",
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    dialogInitialActivity = state.settings.goalActivity.orEmpty()
                    dialogInitialMinutes = state.settings.goalSessionMinutes ?: 20
                    showHobbyDialog = true
                },
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ) {
                Text("+ Log a hobby", fontWeight = FontWeight.Medium)
            }
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SwapsTab.entries.forEach { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab.label) },
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        when (selectedTab) {
            SwapsTab.FOR_RIGHT_NOW -> {
                Text(
                    contextLine,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                catalog.forEach { idea ->
                    SwapIdeaCard(
                        idea = idea,
                        stat = statsByCode[idea.code],
                        enabled = !saving,
                        onStart = { completeSwap(idea, helped = true) },
                        onDidntHelp = { completeSwap(idea, helped = false) },
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }
            SwapsTab.WHAT_WORKS -> {
                val ranked = remember(catalog, statsByCode) { rankSwapsForMe(catalog, statsByCode) }
                if (ranked.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Column(Modifier.fillMaxWidth().padding(20.dp)) {
                            Text("No tried swaps yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Try a swap from \"For right now\" and we'll track which ones help you most.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Text(
                        "Ranked by how often they helped you.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    ranked.forEach { (idea, stat) ->
                        SwapIdeaCard(
                            idea = idea,
                            stat = stat,
                            enabled = !saving,
                            onStart = { completeSwap(idea, helped = true) },
                            onDidntHelp = { completeSwap(idea, helped = false) },
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }

        if (error) {
            Spacer(Modifier.height(8.dp))
            Text("Couldn't save your swap. Try again.", color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(20.dp))
        Text("What you made room for", style = MaterialTheme.typography.titleLarge)
        Text(
            "Hobbies and swaps you logged count toward reclaimed time and badges.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        if (state.recentSwaps.isEmpty()) {
            Text(
                if (state.loading) "Finding your activities…" else "No swaps yet.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            state.recentSwaps.forEach { swap ->
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(swap.activity, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        val detail = buildString {
                            append("${swap.minutes} min · ${swap.date}")
                            if (!swap.replacedAppName.isNullOrBlank()) {
                                append(" · instead of ${swap.replacedAppName}")
                            }
                        }
                        Text(detail, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        Spacer(Modifier.height(88.dp))
    }

    if (showHobbyDialog) {
        HobbyLogDialog(
            initialActivity = dialogInitialActivity,
            initialMinutes = dialogInitialMinutes,
            availableApps = state.availableAppNames,
            initialReplacedApp = topWatchedApp,
            swapsLoggedCount = totalSwapsCount,
            onDismiss = { showHobbyDialog = false },
            onSave = { activity, minutes, replacedApp ->
                onLogHobby(activity, minutes, replacedApp)
                showHobbyDialog = false
                scope.launch {
                    snackbarHostState.showSnackbar(badgeProgressCelebration(totalSwapsCount, activity))
                }
            },
        )
    }
}

@Composable
private fun SwapIdeaCard(
    idea: SwapIdea,
    stat: SwapStat?,
    enabled: Boolean,
    onStart: () -> Unit,
    onDidntHelp: () -> Unit,
) {
    val tried = stat?.tried ?: 0
    val helped = stat?.helped ?: 0
    val segments = tried.coerceIn(0, 5)
    val filledSegments = if (tried == 0) 0 else ((helped.toFloat() / tried.toFloat()) * segments).toInt().coerceIn(0, segments)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(idea.symbol, style = MaterialTheme.typography.titleLarge)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(idea.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        idea.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = onStart, enabled = enabled) {
                    Text("Start")
                }
            }
            Spacer(Modifier.height(10.dp))
            if (tried == 0) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "New. Try it once?",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "Not tried yet",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Helped $helped of $tried ${if (tried == 1) "time" else "times"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(5) { idx ->
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .background(
                                            when {
                                                idx < filledSegments -> MaterialTheme.colorScheme.tertiary
                                                idx < segments -> MaterialTheme.colorScheme.outlineVariant
                                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                            },
                                            RoundedCornerShape(3.dp),
                                        )
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = onDidntHelp, enabled = enabled) {
                        Text("Didn't help")
                    }
                }
            }
        }
    }
}
