package com.example.android_client.sync

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.WorkManager
import com.example.android_client.auth.SecureSessionStore
import com.example.android_client.ClemenTimeApplication
import com.example.android_client.dashboard.sync.ActionReceiptSender
import com.example.android_client.dashboard.sync.ProgressActionInboxHandler
import com.example.android_client.reflection.sync.ReflectionInboxHandler
import com.example.android_client.reflection.sync.ReflectionRelayPublisher
import com.example.android_client.settings.sync.SettingsRelayPublisher
import com.example.android_client.swaps.sync.SwapsRelayPublisher
import com.example.android_client.network.ApiException
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val session = SecureSessionStore(applicationContext)
        val userId = session.readUser()?.id ?: return Result.success()
        val token = session.read() ?: return Result.success()
        val deviceId = session.readDeviceId()
        return try {
            if (deviceId != null) {
                val account = (applicationContext as ClemenTimeApplication).container.accountData(userId)
                val inbox = account.relayInbox
                val relay = RelayApi()
                val keys = RelayKeys(applicationContext)
                var cursor = inbox.cursor() ?: 0L
                relay.acknowledge(token, cursor) // Finish an acknowledgment interrupted after a local commit.
                do {
                    val page = relay.fetch(token, cursor)
                    val received = page.messages.map { message ->
                        val payload = keys.decrypt(userId, message.id, message.senderDeviceId,
                            deviceId, message.nonce, message.ciphertext)
                        RelayInbox(message.id, message.senderDeviceId, message.sequence,
                            payload.toString(Charsets.UTF_8), java.time.Instant.now())
                    }
                    if (page.nextCursor > cursor) {
                        inbox.apply(received, page.nextCursor)
                        cursor = page.nextCursor
                        relay.acknowledge(token, cursor)
                    }
                } while (page.hasMore)
                PatternEventInboxHandler(inbox, account.apps, account.patternEvents).applyAvailable()
                ProgressActionInboxHandler(inbox, account.progressActions,
                    receipts = ActionReceiptSender(applicationContext))
                    .applyAvailable(userId, token, deviceId)
                ReflectionInboxHandler(applicationContext, inbox, account.checkIns, account.journal, account.patternEvents)
                    .applyAvailable(userId, token, deviceId)
                DashboardRelayPublisher(applicationContext).publish(userId, token, deviceId, account)
                ReflectionRelayPublisher(applicationContext).publish(userId, token, deviceId, account)
                SettingsRelayPublisher(applicationContext).publish(userId, token, deviceId, account)
                SwapsRelayPublisher(applicationContext).publish(userId, token, deviceId, account)
            }
            Result.success()
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: ApiException) {
            Log.w("ClemSync", "sync HTTP failure status=${ex.status}")
            if (ex.status == 401 || ex.status == 403) Result.failure() else Result.retry()
        } catch (ex: Exception) {
            Log.w("ClemSync", "sync failed type=${ex.javaClass.simpleName}")
            Result.retry()
        }
    }
}

object SyncScheduler {
    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    fun start(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("sync-periodic", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).setConstraints(network).build())
        signal(context)
    }
    fun signal(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork("sync-now", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(network).build())
    }
    fun stop(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork("sync-now")
        WorkManager.getInstance(context).cancelUniqueWork("sync-periodic")
    }
}
