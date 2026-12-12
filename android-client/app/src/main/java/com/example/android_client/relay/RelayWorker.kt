package com.example.android_client.relay

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.android_client.ClementineApplication
import com.example.android_client.auth.SecureSessionStore
import com.example.android_client.network.ApiException
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** Collects everything waiting for this phone: fetch, decrypt, save to Room, then acknowledge. */
class RelayWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val sessionStore = SecureSessionStore(applicationContext)
        val token = sessionStore.read() ?: return Result.success()
        val userId = sessionStore.readUser()?.id ?: return Result.success()
        val container = (applicationContext as ClementineApplication).container
        val api = RelayApi()
        return try {
            val cipher = EnvelopeCipher(RelayKeyStore(applicationContext).keyFor(userId))
            val incoming = IncomingEnvelopes(cipher, container.accountData(userId))
            do {
                val page = api.waiting(token)
                for (envelope in page.envelopes) {
                    if (sessionStore.read() != token) return Result.success()
                    incoming.apply(envelope)
                    api.acknowledge(token, envelope.id)
                }
            } while (page.hasMore)
            Result.success()
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: ApiException) {
            Log.w("ClemRelay", "relay HTTP failure status=${ex.status}")
            if (ex.status == 401 || ex.status == 403) Result.failure() else Result.retry()
        } catch (ex: Exception) {
            Log.w("ClemRelay", "relay failed type=${ex.javaClass.simpleName}")
            Result.retry()
        }
    }
}

object RelayScheduler {
    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun start(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("relay-periodic", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RelayWorker>(15, TimeUnit.MINUTES).setConstraints(network).build())
        signal(context)
    }

    /** Something may be waiting. Safe to call often. */
    fun signal(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork("relay-now", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<RelayWorker>().setConstraints(network).build())
    }

    fun stop(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork("relay-now")
        WorkManager.getInstance(context).cancelUniqueWork("relay-periodic")
    }
}
