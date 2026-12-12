package com.example.android_client.reflection

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CheckInDao {
    @Query("SELECT * FROM check_ins ORDER BY occurredAt DESC")
    fun observeAll(): Flow<List<CheckIn>>

    @Upsert
    suspend fun upsert(checkIn: CheckIn)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(checkIn: CheckIn): Long

    @Query("DELETE FROM check_ins WHERE id = :id")
    suspend fun delete(id: String)
}
