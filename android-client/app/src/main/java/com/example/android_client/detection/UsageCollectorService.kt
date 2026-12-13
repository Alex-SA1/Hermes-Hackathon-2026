package com.example.android_client.detection

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.android_client.ClemenTimeApplication
import com.example.android_client.MainActivity
import com.example.android_client.R
import com.example.android_client.auth.SecureSessionStore
import com.example.android_client.sync.SyncScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps [UsageCollector] running while the user is in other apps. Android only allows that with a
 * permanent notification. Stops by itself after sign-out or when usage access is taken away.
 */
class UsageCollectorService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var running = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!showNotification()) return START_NOT_STICKY
        if (!running) {
            running = true
            scope.launch { collectUntilStopped() }
        }
        return START_STICKY
    }

    override fun onDestroy() = scope.cancel()

    private suspend fun collectUntilStopped() {
        val power = getSystemService(PowerManager::class.java)
        val access = UsageAccess(this)
        val sessionStore = SecureSessionStore(this)
        val container = (application as ClemenTimeApplication).container
        var userId: String? = null
        var collector: UsageCollector? = null

        while (scope.isActive) {
            val signedIn = sessionStore.readUser()?.id
            if (signedIn == null || !access.isGranted()) return stopSelf()
            if (collector == null || signedIn != userId) {
                userId = signedIn
                collector = UsageCollector(AndroidUsageEventSource(this), AndroidInstalledApps(this),
                    container.accountData(signedIn))
            }
            if (power.isInteractive) collectSafely(collector)
            delay(CHECK_EVERY)
        }
    }

    /** One failed look must not end detection. The next one reads the same events again. */
    private suspend fun collectSafely(collector: UsageCollector) {
        try {
            if (collector.collect()) runCatching { SyncScheduler.signal(this) }
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            Log.e(TAG, "collecting usage failed", ex)
        }
    }

    /** False when Android doesn't allow starting from the background. Opening the app starts it again. */
    private fun showNotification(): Boolean = try {
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
        true
    } catch (ex: IllegalStateException) {
        Log.w(TAG, "collector could not start type=${ex.javaClass.simpleName}")
        stopSelf()
        false
    }

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Noticing habits", NotificationManager.IMPORTANCE_LOW))
        val openApp = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_clementime)
            .setContentTitle("ClemenTime is noticing your habits")
            .setContentText("What it sees stays on this phone.")
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val TAG = "ClemDetection"
        private const val CHANNEL = "detection"
        private const val NOTIFICATION_ID = 1
        private val CHECK_EVERY = 15.seconds

        /** Safe to call often. Does nothing until someone is signed in and has given usage access. */
        fun startIfReady(context: Context) {
            if (SecureSessionStore(context).readUser() == null || !UsageAccess(context).isGranted()) return
            ContextCompat.startForegroundService(context, Intent(context, UsageCollectorService::class.java))
        }
    }
}

/** Starts the collector again after the phone restarts or the app is updated. */
class StartCollectorReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            UsageCollectorService.startIfReady(context)
        }
    }
}
