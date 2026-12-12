package com.example.android_client.patterns

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
interface PatternEventDao {
    @Query("SELECT * FROM pattern_events WHERE id = :id")
    suspend fun find(id: String): PatternEvent?
    @Query("SELECT * FROM pattern_events WHERE occurredAt >= :from AND occurredAt < :until ORDER BY occurredAt DESC")
    fun observeBetween(from: Instant, until: Instant): Flow<List<PatternEvent>>

    /** Events never change, so a second insert with the same ID is ignored. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: PatternEvent): Long
}
