package com.example.android_client.detection

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
interface AppSessionDao {
    @Query("SELECT * FROM app_sessions ORDER BY startedAt")
    fun observeAll(): Flow<List<AppSession>>

    @Query("SELECT * FROM app_sessions ORDER BY startedAt")
    suspend fun all(): List<AppSession>

    @Query("SELECT * FROM app_sessions ORDER BY startedAt DESC LIMIT 1")
    suspend fun latest(): AppSession?

    @Upsert
    suspend fun upsert(sessions: List<AppSession>)

    @Query("DELETE FROM app_sessions WHERE endedAt < :cutoff")
    suspend fun deleteEndedBefore(cutoff: Instant)
}
