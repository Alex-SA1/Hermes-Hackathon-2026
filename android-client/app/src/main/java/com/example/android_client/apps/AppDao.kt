package com.example.android_client.apps

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
interface AppDao {
    @Transaction
    @Query("SELECT * FROM apps ORDER BY displayName COLLATE NOCASE")
    fun observeAll(): Flow<List<ClassifiedApp>>

    @Upsert
    suspend fun upsert(app: TrackedApp)

    @Upsert
    suspend fun upsertClass(appClass: AppClass)

    @Query("SELECT * FROM app_classes WHERE appId = :appId")
    suspend fun findClass(appId: String): AppClass?

    /** One transaction, so a user's choice can't slip in between the check and the write. */
    @Transaction
    suspend fun upsertClassUnlessUserChose(appClass: AppClass) {
        if (findClass(appClass.appId)?.source != ClassificationSource.USER) upsertClass(appClass)
    }

    /** Saves all discovered device apps in a single transaction without overwriting user choices. */
    @Transaction
    suspend fun syncInstalled(apps: List<DeviceApp>, now: Instant) {
        for (deviceApp in apps) {
            upsert(deviceApp.app)
            upsertClassUnlessUserChose(
                AppClass(
                    appId = deviceApp.app.id,
                    riskLevel = deviceApp.defaultClass.riskLevel,
                    categoryCode = deviceApp.defaultClass.categoryCode,
                    source = ClassificationSource.DEFAULT,
                    updatedAt = now,
                )
            )
        }
    }
}
