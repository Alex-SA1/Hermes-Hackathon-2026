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
import com.example.android_client.network.ApiException
import java.util.concurrent.TimeUnit

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val store = SyncStore(applicationContext)
        val userId = store.activeUser() ?: return Result.success()
        val token = SecureSessionStore(applicationContext).read() ?: return Result.success()
        val api = SyncApi()
        return try {
            while (true) {
                val batch = store.pending(userId)
                if (batch.isEmpty()) break
                for ((id, event) in batch) {
                    if (store.activeUser() != userId) return Result.success()
                    try {
                        api.upload(token, event)
                        store.uploaded(userId, id)
                    } catch (ex: ApiException) {
                        if (ex.status == 400 || ex.status == 409) {
                            store.reject(userId, id)
                            Log.e("ClemSync", "event rejected id=$id status=${ex.status}")
                        } else throw ex
                    }
                }
            }
            do {
                if (store.activeUser() != userId) return Result.success()
                val page = api.changes(token, store.cursor(userId))
                val resources = mutableMapOf<String, org.json.JSONObject>()
                for (change in page.changes) {
                    if (change.operation == "UPSERT") {
                        api.resource(token, change)?.let { resources["${change.resourceType}:${change.resourceId}"] = it }
                    }
                }
                store.apply(userId, page.changes, resources, page.nextCursor)
            } while (page.hasMore)
            Result.success()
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
