package com.example.android_client.friction

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.android_client.ClemenTimeApplication
import com.example.android_client.MainActivity
import com.example.android_client.R
import com.example.android_client.apps.CategoryPrompts
import com.example.android_client.auth.SecureSessionStore
import com.example.android_client.core.AccountData
import com.example.android_client.core.AppContainer
import com.example.android_client.dashboard.ProgressAction
import com.example.android_client.dashboard.ProgressActionType
import com.example.android_client.demo.DemoApp
import com.example.android_client.detection.AndroidUsageEventSource
import com.example.android_client.detection.UsageAccess
import com.example.android_client.detection.buildVisits
import com.example.android_client.patterns.PatternCodes
import com.example.android_client.reflection.JournalEntry
import com.example.android_client.sync.SyncScheduler
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Reads saved patterns; detection remains the only writer of real PatternEvents. */
class InterventionService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var overlay: InterventionOverlay
    private var intervention: Intervention? = null
    private var store: InterventionStore? = null
    private var preferences: FrictionPreferences? = null
    private var activeUserId: String? = null
    private val seenIds = mutableSetOf<String>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        overlay = InterventionOverlay(
            context = this,
            onStay = ::stay,
            onLeave = ::leave,
            onEmergencyExit = ::emergencyExit,
            onReflection = ::recordReflection,
            onStartSwap = ::startSwap,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) return START_NOT_STICKY
        val userId = SecureSessionStore(this).readUser()?.id ?: return START_NOT_STICKY
        if (store != null) {
            preferences?.let { overlay.setPersonalization(it.personalization()) }
            return START_STICKY
        }
        createChannels()
        try {
            val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
            ServiceCompat.startForeground(this, SERVICE_NOTIFICATION, serviceNotification(), type)
        } catch (_: IllegalStateException) {
            stopSelf()
            return START_NOT_STICKY
        }
        activeUserId = userId
        store = InterventionStore(this, userId)
        preferences = FrictionPreferences(this, userId).also {
            overlay.setPersonalization(it.personalization())
        }
        intervention = store?.load()
        val container = (application as ClemenTimeApplication).container
        val data = container.accountData(userId)
        scope.launch { watchEvents(container, data) }
        scope.launch { tick(data, container) }
        scope.launch { watchDemoPause(container) }
        scope.launch { watchDemoChallenge(container) }
        return START_STICKY
    }

    private suspend fun watchDemoPause(container: AppContainer) {
        container.demoMode.pauseRequested.collect { requested ->
            if (!requested || !container.demoMode.enabled.value) return@collect
            val app = DemoApp.INSTAGRAM.app
            intervention = Intervention.start("", app.id, app.displayName).pauseNow(Instant.now())
            changed()
            container.demoMode.pauseShown()
        }
    }

    private suspend fun watchDemoChallenge(container: AppContainer) {
        container.demoMode.challengeRequested.collect { requested ->
            if (!requested || !container.demoMode.enabled.value) return@collect
            val app = DemoApp.INSTAGRAM.app
            // Each press shows the next kind of challenge.
            intervention = Intervention.start("", app.id, app.displayName)
                .challengeNow(preferences?.nextChallenge() ?: 0)
            changed()
            container.demoMode.challengeShown()
        }
    }

    private suspend fun watchEvents(container: AppContainer, realData: AccountData) {
        var previousDemoMode: Boolean? = null
        container.demoMode.enabled.collectLatest { demo ->
            if (previousDemoMode != null && previousDemoMode != demo) {
                intervention = null
                changed()
            }
            previousDemoMode = demo
            val data = if (demo) container.demoMode.data else realData
            refreshSwapSuggestion(data)
            val since = Instant.now()
            data.patternEvents.observeBetween(since, Instant.ofEpochMilli(Long.MAX_VALUE)).collect { events ->
                events.asReversed().forEach { event ->
                    if (!seenIds.add(event.id)) return@forEach
                    if (!demo && activeAppId(realData, Instant.now()) != event.appId) return@forEach
                    val classified = data.apps.observeAll().first().find { it.app.id == event.appId }
                    val name = classified?.app?.displayName ?: "this app"
                    val category = classified?.appClass?.categoryCode
                        ?: CategoryPrompts.fallbackCategory(event.appId)
                    refreshSwapSuggestion(data, category)
                    intervention = (intervention?.onPattern(event.id, event.appId, name, Instant.now(), category, demo,
                        carryOver = demo && event.patternCode == PatternCodes.APP_SWITCHING)
                        ?: Intervention.start(event.id, event.appId, name, category))
                    changed(notify = true)
                }
            }
        }
    }

    private suspend fun refreshSwapSuggestion(data: AccountData, categoryCode: String? = null) {
        val actions = data.progressActions.observeAll().first()
        val settings = data.settings.observe().first()
        val topSwap = actions
            .filter { it.type == ProgressActionType.HABIT_SWAP && !it.activity.isNullOrBlank() }
            .groupBy { it.activity!!.trim().lowercase() }
            .values
            .maxByOrNull { it.size }
        val suggestion = when {
            topSwap != null -> {
                val sample = topSwap.first()
                val avgMinutes = topSwap.mapNotNull { it.minutes }.average().takeIf { !it.isNaN() }?.toInt() ?: 15
                PauseSwapSuggestion(sample.activity!!.trim(), avgMinutes.coerceIn(5, 60), topSwap.size)
            }
            !settings.goalActivity.isNullOrBlank() ->
                PauseSwapSuggestion(settings.goalActivity.trim(), (settings.goalSessionMinutes ?: 15).coerceIn(5, 60), 0)
            else -> CategoryPrompts.fallbackSwap(categoryCode).let { (title, minutes) ->
                PauseSwapSuggestion(title, minutes, 0)
            }
        }
        overlay.setSwapSuggestion(suggestion)
    }

    private suspend fun tick(realData: AccountData, container: AppContainer) {
        while (scope.isActive) {
            if (!Settings.canDrawOverlays(this)) {
                stopSelf()
                return
            }
            val now = Instant.now()
            val current = intervention
            if (current != null) {
                val demo = container.demoMode.enabled.value
                val active = if (demo) current.appId else activeAppId(realData, now)
                val next = if (!demo && active != current.appId && current.stage != Intervention.Stage.PAUSE)
                    null else current.tick(now, active)
                if (next != current) {
                    intervention = next
                    changed()
                } else {
                    overlay.render(if (active == current.appId && current.visible) current else null)
                }
            }
            delay(1_000)
        }
    }

    private suspend fun activeAppId(data: AccountData, now: Instant): String? {
        if (!UsageAccess(this).isGranted()) return null
        val latest = data.appSessions.latest() ?: return null
        val visits = withContext(Dispatchers.IO) {
            AndroidUsageEventSource(this@InterventionService).read(latest.startedAt, now)
        }
        return buildVisits(visits, now).lastOrNull { it.isOpen }?.let { "ANDROID:${it.packageName}" }
    }

    private fun changed(notify: Boolean = false) {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        val current = intervention
        store?.save(current)
        overlay.render(current?.takeIf { it.visible })
        if (notify && current?.stage == Intervention.Stage.FIRST_WARNING) warn(
            "A pattern is building in ${current.appName}",
            "Loop ${current.loopCount} of ${current.maxLoops}. Continuing may lead to a pause.",
        )
        val demo = (application as ClemenTimeApplication).container.demoMode.enabled.value
        val countdown = if (demo) "10 seconds" else "2 minutes"
        if (notify && current?.stage == Intervention.Stage.FINAL_WARNING) warn(
            "One last heads-up for ${current.appName}",
            "Loop ${current.loopCount} of ${current.maxLoops}. A 15-minute pause follows in $countdown.",
        )
    }

    private fun stay(minutes: Int) {
        val now = Instant.now()
        intervention = when (intervention?.stage) {
            Intervention.Stage.INTENTION -> if (intervention?.isReminder == true)
                intervention?.dismiss(now, minutes)
            else intervention?.beginWaiting(
                now, minutes,
                preferences?.upcomingOpening() ?: 1,
                preferences?.nextChallenge() ?: 0,
            )
            Intervention.Stage.WAITING -> intervention?.continueAfterWait(now)
            Intervention.Stage.CHALLENGE -> intervention?.completeChallenge(now).also {
                preferences?.recordUnlock()
            }
            else -> intervention?.dismiss(now, minutes)
        }
        changed()
    }

    private fun recordReflection(reflection: ChallengeReflection) {
        val userId = activeUserId ?: return
        val appName = intervention?.appName ?: "this app"
        val container = (application as ClemenTimeApplication).container
        scope.launch {
            val data = container.visibleData(userId).first()
            val now = Instant.now()
            data.journal.save(
                JournalEntry(
                    entryDate = LocalDate.now(),
                    title = "Reflection before $appName",
                    body = reflection.formatForJournal(appName),
                    isPrivate = true,
                    createdAt = now,
                    updatedAt = now,
                )
            )
        }
    }

    private fun startSwap(swap: PauseSwapSuggestion) {
        val userId = activeUserId
        if (userId != null) {
            val container = (application as ClemenTimeApplication).container
            scope.launch {
                val data = container.visibleData(userId).first()
                data.progressActions.record(
                    ProgressAction(
                        type = ProgressActionType.HABIT_SWAP,
                        occurredAt = Instant.now(),
                        activity = swap.title,
                        minutes = swap.minutes,
                    )
                )
            }
        }
        leave()
    }

    private fun leave() {
        val current = intervention
        val userId = activeUserId
        if (current != null && userId != null) {
            val container = (application as ClemenTimeApplication).container
            scope.launch {
                val data = container.visibleData(userId).first()
                data.progressActions.record(
                    ProgressAction(
                        type = ProgressActionType.URGE_RESISTED,
                        occurredAt = Instant.now(),
                        patternEventId = current.lastEventId.takeIf { it.isNotBlank() },
                    )
                )
                runCatching { SyncScheduler.signal(applicationContext) }
            }
        }
        intervention = null
        changed()
        startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun emergencyExit() {
        intervention = null
        changed()
    }

    private fun createChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(SERVICE_CHANNEL, "Habit interventions", NotificationManager.IMPORTANCE_LOW)
        )
        manager.createNotificationChannel(
            NotificationChannel(WARNING_CHANNEL, "Pattern warnings", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    private fun serviceNotification(): Notification = NotificationCompat.Builder(this, SERVICE_CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_clementime)
        .setContentTitle("ClemenTime can help you pause")
        .setContentText("Interventions are ready when a pattern appears.")
        .setContentIntent(openApp())
        .setOngoing(true)
        .build()

    private fun warn(title: String, message: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        getSystemService(NotificationManager::class.java).notify(
            WARNING_NOTIFICATION,
            NotificationCompat.Builder(this, WARNING_CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_clementime)
                .setContentTitle(title).setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(openApp()).setAutoCancel(true).build(),
        )
    }

    private fun openApp() = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    override fun onDestroy() {
        overlay.close()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val SERVICE_CHANNEL = "friction-service"
        private const val WARNING_CHANNEL = "friction-warnings"
        private const val SERVICE_NOTIFICATION = 40
        private const val WARNING_NOTIFICATION = 41

        fun startIfReady(context: Context) {
            if (!Settings.canDrawOverlays(context) || SecureSessionStore(context).readUser() == null) return
            ContextCompat.startForegroundService(context, Intent(context, InterventionService::class.java))
        }
    }
}
