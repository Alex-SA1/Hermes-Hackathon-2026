package com.example.android_client.settings

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingsDao {
    @Query("SELECT * FROM user_settings WHERE id = ${UserSettings.ONLY_ROW}")
    fun observe(): Flow<UserSettings?>

    @Upsert
    suspend fun upsert(settings: UserSettings)
}
