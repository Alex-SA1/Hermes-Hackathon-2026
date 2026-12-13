package com.example.android_client.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.android_client.apps.AppIcon
import com.example.android_client.dashboard.DashboardUiState
import com.example.android_client.dashboard.StartSwapDialog
import com.example.android_client.dashboard.SwapSuggestion
import com.example.android_client.dashboard.WatchRiskBadge
import com.example.android_client.dashboard.WatchedAppInsight
import com.example.android_client.dashboard.closeAppToHome
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.theme.ClemTheme
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WEEK_DAYS = listOf("M", "T", "W", "T", "F", "S", "S")
private val BUCKET_HOURS = listOf("00", "03", "06", "09", "12", "15", "18", "21")

/** Weekly insights page for the Monday–Sunday week containing the selected day on Today. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThisWeekScreen(
    state: DashboardUiState,
    onBack: () -> Unit,
    onLogSwap: (String, Int, String?, () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    var startSwapActivity by rememberSaveable { mutableStateOf<String?>(null) }
    var startSwapMinutes by rememberSaveable { mutableIntStateOf(15) }
    val summary = state.summary
    val weekRange = remember(summary?.weekStart, summary?.weekEnd) {
        val start = summary?.weekStart ?: return@remember null
        val end = summary.weekEnd
        val fmt = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())
        "${start.format(fmt)} – ${end.format(fmt)}"
    }

    ClemScreen(title = "This week", onBack = onBack) {
        if (state.loading || summary == null) {
            Text("Finding your week…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@ClemScreen
        }

        if (weekRange != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(
                    text = weekRange,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        // Section 1: Tricky hours heatmap
        WeekSectionCard(
            eyebrow = "PATTERNS BY HOUR",
            title = "Your tricky hours",
            subtitle = summary.trickyHoursSummary ?: "No patterns recorded in this week.",
        ) {
            TrickyHoursHeatmap(summary.trickyHeatmap)
        }

        Spacer(Modifier.height(20.dp))

        // Section 2: Apps to keep an eye on
        WeekSectionCard(
            eyebrow = "WATCHLIST",
            title = "Apps to keep an eye on",
            subtitle = "Apps with noticed patterns during this week.",
        ) {
            if (summary.appsToWatch.isEmpty()) {
                Text(
                    "No apps triggered patterns in this week.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                summary.appsToWatch.forEachIndexed { idx, insight ->
                    if (idx > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                    WatchedAppRow(insight)
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // Section 3: Try tonight instead
        WeekSectionCard(
            eyebrow = "SWAP IDEAS",
            title = "Try tonight instead",
            subtitle = "Tap an idea when you're ready to put the phone down.",
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                summary.tonightSwaps.forEach { suggestion ->
                    TonightSwapChip(suggestion) {
                        startSwapActivity = suggestion.title
                        startSwapMinutes = suggestion.minutes
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // Section 4: Last two weeks trend
        WeekSectionCard(
            eyebrow = "TREND",
            title = "Last two weeks",
            subtitle = "This week: ${summary.currentWeekPatterns} noticed · Last week: ${summary.previousWeekPatterns} noticed",
        ) {
            val maxCount = (summary.trend.maxOfOrNull { it.patterns } ?: 0).coerceAtLeast(1)
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                summary.trend.forEach { day ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (day.patterns == 0) "" else day.patterns.toString(),
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Box(
                            Modifier.fillMaxWidth().height((8 + day.patterns * 56 / maxCount).dp)
                                .semantics { contentDescription = "${day.date}: ${day.patterns} patterns" }
                                .background(
                                    if (day.patterns == 0) MaterialTheme.colorScheme.outlineVariant
                                    else MaterialTheme.colorScheme.primary,
                                    MaterialTheme.shapes.small,
                                )
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    summary.trend.first().date.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    summary.trend.last().date.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    startSwapActivity?.let { active ->
        StartSwapDialog(
            activity = active,
            minutes = startSwapMinutes,
            onCancel = { startSwapActivity = null },
            onLogAndClose = {
                startSwapActivity = null
                onLogSwap(active, startSwapMinutes, null) {
                    closeAppToHome(context)
                }
            },
        )
    }
}

@Composable
private fun WeekSectionCard(
    eyebrow: String,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun TrickyHoursHeatmap(grid: List<List<Int>>) {
    val maxVal = grid.flatten().maxOrNull()?.coerceAtLeast(1) ?: 1
    val emptyColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val lowColor = MaterialTheme.colorScheme.primaryContainer
    val midColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    val highColor = MaterialTheme.colorScheme.primary

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(22.dp))
            BUCKET_HOURS.forEach { hour ->
                Text(
                    text = hour,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        WEEK_DAYS.forEachIndexed { dayIndex, dayLabel ->
            val row = grid.getOrElse(dayIndex) { List(8) { 0 } }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = dayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(18.dp),
                )
                row.forEachIndexed { bucketIndex, count ->
                    val cellColor = when {
                        count == 0 -> emptyColor
                        count * 3 <= maxVal -> lowColor
                        count * 3 <= maxVal * 2 -> midColor
                        else -> highColor
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(20.dp)
                            .semantics {
                                contentDescription = "$dayLabel ${BUCKET_HOURS[bucketIndex]}:00, $count patterns"
                            }
                            .background(cellColor, RoundedCornerShape(6.dp))
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Calm", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            listOf(emptyColor, lowColor, midColor, highColor).forEach { swatch ->
                Box(Modifier.size(12.dp).background(swatch, RoundedCornerShape(3.dp)))
                Spacer(Modifier.width(4.dp))
            }
            Text("Loopy", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WatchedAppRow(insight: WatchedAppInsight) {
    val (badgeBg, badgeFg) = when (insight.riskBadge) {
        WatchRiskBadge.HIGH -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        WatchRiskBadge.MONEY -> ClemTheme.colors.warningContainer to ClemTheme.colors.onWarningContainer
        WatchRiskBadge.WORK -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        WatchRiskBadge.MEDIUM -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        WatchRiskBadge.SAFE -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(insight.app)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(insight.app.displayName, style = MaterialTheme.typography.titleMedium)
            Text(
                insight.patternSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(color = badgeBg, contentColor = badgeFg, shape = RoundedCornerShape(12.dp)) {
            Text(
                insight.riskBadge.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun TonightSwapChip(suggestion: SwapSuggestion, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(suggestion.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(6.dp))
            Text("${suggestion.minutes} min", style = MaterialTheme.typography.labelMedium)
        }
    }
}
