package com.example.android_client.core.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.android_client.ClemenTimeApplication
import com.example.android_client.apps.AppClassesScreen
import com.example.android_client.apps.AppClassesViewModel
import com.example.android_client.auth.AccountScreen
import com.example.android_client.auth.SessionState
import com.example.android_client.badges.BadgeDetailScreen
import com.example.android_client.badges.BadgesScreen
import com.example.android_client.badges.WeeklyRecapScreen
import com.example.android_client.coach.CoachDemoScreen
import com.example.android_client.dashboard.BadgeId
import com.example.android_client.dashboard.DashboardViewModel
import com.example.android_client.demo.DemoModeScreen
import com.example.android_client.nudges.Nudge
import com.example.android_client.detection.UsageAccess
import com.example.android_client.detection.UsageAccessScreen
import com.example.android_client.detection.UsageCollectorService
import com.example.android_client.device.ChromePairingRequest
import com.example.android_client.device.DeviceUiState
import com.example.android_client.device.RegisteredDevice
import com.example.android_client.friction.InterventionService
import com.example.android_client.friction.OverlayPermissionScreen
import com.example.android_client.friction.PauseScreenSettings
import com.example.android_client.reflection.DailyCheckInScheduler
import com.example.android_client.reflection.DayReflectionSection
import com.example.android_client.reflection.JournalScreen
import com.example.android_client.report.ReportScreen
import com.example.android_client.report.ReportViewModel
import com.example.android_client.settings.ScheduleScreen
import com.example.android_client.settings.ScheduleViewModel
import com.example.android_client.settings.SettingsScreen
import com.example.android_client.swaps.SwapsScreen
import com.example.android_client.today.ThisWeekScreen
import com.example.android_client.today.TodayScreen
import java.io.File

private const val SETTINGS = "settings"
private const val THIS_WEEK = "this-week"
private const val ACCOUNT = "account"
private const val DEMO_MODE = "demo-mode"
private const val BADGE_DETAIL = "badge/{id}"
private const val SCHEDULE = "schedule"
private const val APP_CLASSES = "app-classes"
private const val USAGE_ACCESS = "usage-access"
private const val OVERLAY_PERMISSION = "overlay-permission"
private const val PAUSE_SCREEN = "pause-screen"
private const val THERAPIST_REPORT = "therapist-report"
private const val REPORT_PREVIEW = "therapist_report_preview"
private const val WEEKLY_RECAP = "weekly-recap"
private const val COACH_DEMO = "coach-demo"

/** The signed-in app. Signing out removes all of it, so Back can never return to a signed-in screen. */
@Composable
fun MainNavigation(
    session: SessionState.SignedIn,
    devices: DeviceUiState,
    onSignOut: () -> Unit,
    onRefreshDevices: () -> Unit,
    onRemoveDevice: (RegisteredDevice) -> Unit,
    onDecidePairing: (ChromePairingRequest, Boolean) -> Unit,
    onAskHowAreYou: () -> Unit,
    onShowDemoNudge: (Nudge) -> Unit,
) {
    val dashboard: DashboardViewModel = viewModel(key = "dashboard-${session.user.id}")
    LaunchedEffect(session.user.id) { dashboard.bind(session.user.id) }
    val dashboardState by dashboard.state.collectAsState()
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val context = LocalContext.current
    val container = (context.applicationContext as ClemenTimeApplication).container
    val userId = session.user.id
    val currentTab = TopLevelDestination.entries.find { it.route == entry?.destination?.route }
    val source = remember(container, userId) { container.visibleData(userId) }
    val visibleData by source.collectAsStateWithLifecycle(initialValue = null)
    val demoEnabled by container.demoMode.enabled.collectAsStateWithLifecycle()
    val darkMode by container.themePreferences.darkMode.collectAsStateWithLifecycle()

    LaunchedEffect(userId) {
        UsageCollectorService.startIfReady(context)
        InterventionService.startIfReady(context)
        DailyCheckInScheduler.scheduleNext(context)
        val access = UsageAccess(context)
        if (access.shouldIntroduce()) {
            access.markIntroduced()
            navController.openOnce(USAGE_ACCESS)
        }
    }

    Scaffold(
        // Each screen handles the status bar itself, through its own title bar.
        contentWindowInsets = WindowInsets(0.dp),
        bottomBar = { if (currentTab != null) BottomBar(currentTab, navController::openTab) },
    ) { padding ->
        NavHost(
            navController,
            startDestination = TopLevelDestination.TODAY.route,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable(TopLevelDestination.TODAY.route) {
                TodayScreen(
                    state = dashboardState,
                    onOpenSettings = { navController.openOnce(SETTINGS) },
                    onOpenThisWeek = { navController.openOnce(THIS_WEEK) },
                    onSelectDate = dashboard::selectDate,
                    onSaveGoal = dashboard::saveGoal,
                    onSwap = dashboard::recordSwap,
                    onClearError = dashboard::clearError,
                    onSyncNow = dashboard::syncNow,
                    dayReflectionSection = {
                        visibleData?.let { data ->
                            key(data, dashboardState.selectedDate) {
                                DayReflectionSection(
                                    selectedDate = dashboardState.selectedDate,
                                    journal = data.journal,
                                    checkIns = data.checkIns,
                                    patternEvents = data.patternEvents,
                                    apps = data.apps,
                                    onOpenSwaps = { navController.openTab(TopLevelDestination.SWAPS) },
                                )
                            }
                        }
                    },
                )
            }
            composable(THIS_WEEK) {
                ThisWeekScreen(
                    state = dashboardState,
                    onBack = navController::navigateUp,
                    onLogSwap = dashboard::recordSwap,
                )
            }
            composable(TopLevelDestination.SWAPS.route) {
                visibleData?.let { data ->
                    key(data) {
                        SwapsScreen(
                            completions = data.swapCompletions,
                            state = dashboardState,
                            onLogHobby = dashboard::recordSwap,
                        )
                    }
                }
            }
            composable(TopLevelDestination.JOURNAL.route) {
                visibleData?.let { data ->
                    key(data) {
                        JournalScreen(
                            journal = data.journal,
                            checkIns = data.checkIns,
                            patternEvents = data.patternEvents,
                            apps = data.apps,
                            onOpenSwaps = { navController.openTab(TopLevelDestination.SWAPS) },
                        )
                    }
                }
            }
            composable(TopLevelDestination.BADGES.route) {
                BadgesScreen(dashboardState,
                    onOpenBadge = { badge -> navController.openOnce("badge/${badge.name}") },
                    onOpenRecap = { navController.openOnce(WEEKLY_RECAP) })
            }
            composable(WEEKLY_RECAP) {
                val summary = dashboardState.summary
                if (summary != null) {
                    visibleData?.let { data ->
                        WeeklyRecapScreen(summary, dashboardState.settings.goalActivity, data.journal,
                            onBack = navController::navigateUp)
                    }
                }
            }
            composable(BADGE_DETAIL) { detail ->
                val badge = runCatching { BadgeId.valueOf(detail.arguments?.getString("id").orEmpty()) }.getOrNull()
                val progress = dashboardState.summary?.badges?.firstOrNull { it.badge == badge }
                if (progress != null) BadgeDetailScreen(progress, navController::navigateUp)
            }
            composable(SETTINGS) {
                SettingsScreen(
                    darkMode = darkMode,
                    onDarkModeChange = container.themePreferences::setDarkMode,
                    goalActivity = dashboardState.settings.goalActivity,
                    goalSessionMinutes = dashboardState.settings.goalSessionMinutes,
                    onSaveGoal = dashboard::saveGoal,
                    onBack = navController::navigateUp,
                    onOpenSchedule = { navController.openOnce(SCHEDULE) },
                    onOpenApps = { navController.openOnce(APP_CLASSES) },
                    onOpenUsageAccess = { navController.openOnce(USAGE_ACCESS) },
                    onOpenAccount = { navController.openOnce(ACCOUNT) },
                    onOpenDemoMode = { navController.openOnce(DEMO_MODE) },
                    onOpenOverlayPermission = { navController.openOnce(OVERLAY_PERMISSION) },
                    onOpenPauseScreen = { navController.openOnce(PAUSE_SCREEN) },
                    onOpenReport = { navController.openOnce(THERAPIST_REPORT) },
                    onOpenCoachDemo = if (demoEnabled) ({ navController.openOnce(COACH_DEMO) }) else null,
                )
            }
            composable(SCHEDULE) {
                ScheduleScreen(viewModel { ScheduleViewModel(container, userId, context.applicationContext) }, onBack = navController::navigateUp)
            }
            composable(APP_CLASSES) {
                AppClassesScreen(viewModel { AppClassesViewModel(container, userId, context.applicationContext) }, onBack = navController::navigateUp)
            }
            composable(USAGE_ACCESS) { UsageAccessScreen(onBack = navController::navigateUp) }
            composable(OVERLAY_PERMISSION) { OverlayPermissionScreen(onBack = navController::navigateUp) }
            composable(PAUSE_SCREEN) { PauseScreenSettings(userId, onBack = navController::navigateUp) }
            composable(DEMO_MODE) {
                DemoModeScreen(userId = userId, onBack = navController::navigateUp,
                    onAskHowAreYou = onAskHowAreYou, onShowNudge = onShowDemoNudge,
                    onOpenReport = { navController.openOnce(REPORT_PREVIEW) })
            }
            composable(COACH_DEMO) {
                CoachDemoScreen(onBack = navController::navigateUp)
            }
            composable(THERAPIST_REPORT) {
                ReportScreen(
                    viewModel { ReportViewModel(container, userId, File(context.cacheDir, "reports")) },
                    onBack = navController::navigateUp,
                )
            }
            composable(REPORT_PREVIEW) {
                ReportScreen(
                    viewModel { ReportViewModel(container, userId, File(context.cacheDir, "reports")) },
                    onBack = navController::navigateUp,
                    openPreview = true,
                )
            }
            composable(ACCOUNT) {
                AccountScreen(session, devices, onBack = navController::navigateUp,
                    onSignOut, onRefreshDevices, onRemoveDevice, onDecidePairing)
            }
        }
    }
}

@Composable
private fun BottomBar(current: TopLevelDestination, onOpen: (TopLevelDestination) -> Unit) {
    NavigationBar {
        TopLevelDestination.entries.forEach { tab ->
            val selected = tab == current
            NavigationBarItem(
                selected = selected,
                onClick = { onOpen(tab) },
                icon = { Icon(painterResource(if (selected) tab.selectedIcon else tab.icon), contentDescription = null) },
                label = { Text(tab.label) },
            )
        }
    }
}

/** Switches tabs: each tab remembers where it was, and Back always leads to Today. */
private fun NavHostController.openTab(tab: TopLevelDestination) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** A double tap must not open the same screen twice. */
private fun NavHostController.openOnce(route: String) = navigate(route) { launchSingleTop = true }
