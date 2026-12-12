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
import com.example.android_client.ClementineApplication
import com.example.android_client.MainActivity
import com.example.android_client.R
import com.example.android_client.auth.SecureSessionStore
import com.example.android_client.core.AccountData
import com.example.android_client.detection.AndroidUsageEventSource
import com.example.android_client.detection.UsageAccess
import com.example.android_client.detection.buildVisits
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

/** Reads saved patterns; detection remains the only writer of real PatternEvents. */
class InterventionService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var overlay: InterventionOverlay
    private var intervention: Intervention? = null
    private var store: InterventionStore? = null
    private var preferences: FrictionPreferences? = null
    private val seenIds = mutableSetOf<String>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        overlay = InterventionOverlay(this, ::stay, ::leave, ::emergencyExit)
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
        store = InterventionStore(this, userId)
        preferences = FrictionPreferences(this, userId).also {
            overlay.setPersonalization(it.personalization())
        }
        intervention = store?.load()
        val container = (application as ClementineApplication).container
        val data = container.accountData(userId)
        scope.launch { watchEvents(container, data) }
        scope.launch { tick(data, container) }
        return START_STICKY
    }

    private suspend fun watchEvents(container: com.example.android_client.core.AppContainer, realData: AccountData) {
        var previousDemoMode: Boolean? = null
        container.demoMode.enabled.collectLatest { demo ->
            if (previousDemoMode != null && previousDemoMode != demo) {
                intervention = null
                changed()
            }
            previousDemoMode = demo
            val data = if (demo) container.demoMode.data else realData
            val since = Instant.now()
            data.patternEvents.observeBetween(since, Instant.ofEpochMilli(Long.MAX_VALUE)).collect { events ->
                events.asReversed().forEach { event ->
                    if (!seenIds.add(event.id)) return@forEach
                    if (!demo && activeAppId(realData, Instant.now()) != event.appId) return@forEach
                    val name = data.apps.observeAll().first().find { it.app.id == event.appId }
                        ?.app?.displayName ?: "this app"
                    intervention = (intervention?.onPattern(event.id, event.appId, name, Instant.now())
                        ?: Intervention.start(event.id, event.appId, name))
                    changed(notify = true)
                }
            }
        }
    }

    private suspend fun tick(realData: AccountData, container: com.example.android_client.core.AppContainer) {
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
            "A pattern is building in ${current.appName}", "You can leave now. Continuing may lead to a pause.")
        if (notify && current?.stage == Intervention.Stage.FINAL_WARNING) warn(
            "One last heads-up for ${current.appName}", "If you keep going, a 15-minute pause follows in 2 minutes.")
    }

    private fun stay(minutes: Int) {
        val now = Instant.now()
        intervention = when (intervention?.stage) {
            Intervention.Stage.INTENTION -> if (intervention?.isReminder == true)
                intervention?.dismiss(now, minutes)
            else intervention?.beginWaiting(now, minutes,
                preferences?.upcomingOpening() ?: 1, preferences?.nextChallenge() ?: 0)
            Intervention.Stage.WAITING -> intervention?.continueAfterWait(now)
            Intervention.Stage.CHALLENGE -> intervention?.completeChallenge(now).also {
                preferences?.recordUnlock()
            }
            else -> intervention?.dismiss(now, minutes)
        }
        changed()
    }

    private fun leave() {
        intervention = null
        changed()
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun emergencyExit() {
        intervention = null
        changed()
    }

    private fun createChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(SERVICE_CHANNEL,
            "Habit interventions", NotificationManager.IMPORTANCE_LOW))
        manager.createNotificationChannel(NotificationChannel(WARNING_CHANNEL,
            "Pattern warnings", NotificationManager.IMPORTANCE_HIGH))
    }

    private fun serviceNotification(): Notification = NotificationCompat.Builder(this, SERVICE_CHANNEL)
        .setSmallIcon(R.drawable.ic_today)
        .setContentTitle("ClemenTime can help you pause")
        .setContentText("Interventions are ready when a pattern appears.")
        .setContentIntent(openApp())
        .setOngoing(true)
        .build()

    private fun warn(title: String, message: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        getSystemService(NotificationManager::class.java).notify(WARNING_NOTIFICATION,
            NotificationCompat.Builder(this, WARNING_CHANNEL)
                .setSmallIcon(R.drawable.ic_today)
                .setContentTitle(title).setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(openApp()).setAutoCancel(true).build())
    }

    private fun openApp() = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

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
