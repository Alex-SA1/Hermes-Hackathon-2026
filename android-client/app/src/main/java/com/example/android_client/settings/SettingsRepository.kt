package com.example.android_client.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface SettingsRepository {
    /** Empty settings until the user saves some. */
    fun observe(): Flow<UserSettings>
    suspend fun save(settings: UserSettings)
}

class RoomSettingsRepository(private val dao: SettingsDao) : SettingsRepository {
    override fun observe() = dao.observe().map { it ?: UserSettings() }
    override suspend fun save(settings: UserSettings) = dao.upsert(settings)
}
