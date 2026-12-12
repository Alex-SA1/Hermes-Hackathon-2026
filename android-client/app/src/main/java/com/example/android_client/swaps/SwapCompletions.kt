package com.example.android_client.swaps

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "swap_completions")
data class SwapCompletion(
    val swapCode: String,
    @ColumnInfo(defaultValue = "1") val helped: Boolean = true,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)

data class SwapCount(val swapCode: String, val completions: Int)

data class SwapStat(val swapCode: String, val tried: Int, val helped: Int)

@Dao
interface SwapCompletionDao {
    @Query("SELECT swapCode, COUNT(*) AS completions FROM swap_completions GROUP BY swapCode")
    fun observeCounts(): Flow<List<SwapCount>>

    @Query(
        "SELECT swapCode, COUNT(*) AS tried, " +
            "SUM(CASE WHEN helped != 0 THEN 1 ELSE 0 END) AS helped " +
            "FROM swap_completions GROUP BY swapCode"
    )
    fun observeStats(): Flow<List<SwapStat>>

    @Insert
    suspend fun insert(completion: SwapCompletion)
}

class SwapCompletions(private val dao: SwapCompletionDao) {
    fun observeCounts() = dao.observeCounts()

    fun observeStats() = dao.observeStats()

    suspend fun complete(swapCode: String, helped: Boolean = true) =
        dao.insert(SwapCompletion(swapCode = swapCode, helped = helped))
}
