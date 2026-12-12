package com.example.android_client.dashboard

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgressActionDao {
    @Query("SELECT * FROM progress_actions ORDER BY occurredAt DESC")
    fun observeAll(): Flow<List<ProgressAction>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(action: ProgressAction)
}
