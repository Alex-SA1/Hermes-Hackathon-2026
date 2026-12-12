package com.example.android_client.swaps

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "swap_completions")
data class SwapCompletion(
    val swapCode: String,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)

data class SwapCount(val swapCode: String, val completions: Int)

@Dao
interface SwapCompletionDao {
    @Query("SELECT swapCode, COUNT(*) AS completions FROM swap_completions GROUP BY swapCode")
    fun observeCounts(): Flow<List<SwapCount>>

    @Insert
    suspend fun insert(completion: SwapCompletion)
}

class SwapCompletions(private val dao: SwapCompletionDao) {
    fun observeCounts() = dao.observeCounts()

    suspend fun complete(swapCode: String) = dao.insert(SwapCompletion(swapCode))
}
