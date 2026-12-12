package com.example.android_client.apps

import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface AppRepository {
    fun observeAll(): Flow<List<ClassifiedApp>>
    suspend fun findClass(appId: String): AppClass?
    suspend fun save(app: TrackedApp)

    /** Our own guess. Does nothing if the user already picked a class for this app. */
    suspend fun setDefaultClass(appId: String, riskLevel: RiskLevel, categoryCode: String)

    /** The user's choice. Always wins. */
    suspend fun setUserClass(appId: String, riskLevel: RiskLevel, categoryCode: String)

    /** Adds apps installed on this phone with our default guess, keeping any user choices intact. */
    suspend fun syncInstalled(apps: List<DeviceApp>)
}

class RoomAppRepository(private val dao: AppDao) : AppRepository {
    override fun observeAll() = dao.observeAll()
    override suspend fun findClass(appId: String) = dao.findClass(appId)

    override suspend fun save(app: TrackedApp) = dao.upsert(app)

    override suspend fun setDefaultClass(appId: String, riskLevel: RiskLevel, categoryCode: String) =
        dao.upsertClassUnlessUserChose(
            AppClass(appId, riskLevel, categoryCode, ClassificationSource.DEFAULT, Instant.now()))

    override suspend fun setUserClass(appId: String, riskLevel: RiskLevel, categoryCode: String) =
        dao.upsertClass(AppClass(appId, riskLevel, categoryCode, ClassificationSource.USER, Instant.now()))

    override suspend fun syncInstalled(apps: List<DeviceApp>) = dao.syncInstalled(apps, Instant.now())
}
