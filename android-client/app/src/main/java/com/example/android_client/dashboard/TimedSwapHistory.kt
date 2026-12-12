package com.example.android_client.dashboard

import kotlinx.coroutines.flow.first
import java.time.Instant

/** A read model other features can use without depending on progress-action persistence details. */
data class TimedSwapRecord(val id: String, val activity: String, val minutes: Int, val occurredAt: Instant)
data class TimedSwapPage(val records: List<TimedSwapRecord>, val total: Int)

class TimedSwapHistory(private val actions: ProgressActionRepository) {
    suspend fun recent(limit: Int): TimedSwapPage {
        require(limit in 1..100)
        val swaps = actions.observeAll().first().filter { it.type == ProgressActionType.HABIT_SWAP }
            .sortedByDescending { it.occurredAt }
        return TimedSwapPage(swaps.take(limit).map { action ->
            TimedSwapRecord(action.id, requireNotNull(action.activity), requireNotNull(action.minutes), action.occurredAt)
        }, swaps.size)
    }
}
