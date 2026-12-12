package com.example.android_client.patterns

import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface PatternEventRepository {
    /** Newest first. Includes [from], excludes [until]. */
    fun observeBetween(from: Instant, until: Instant): Flow<List<PatternEvent>>

    /** The event's app must already be saved. Returns true only for a new event; duplicate IDs keep the first one. */
    suspend fun record(event: PatternEvent): Boolean
    suspend fun find(id: String): PatternEvent?
}

class RoomPatternEventRepository(private val dao: PatternEventDao) : PatternEventRepository {
    override fun observeBetween(from: Instant, until: Instant) = dao.observeBetween(from, until)

    override suspend fun record(event: PatternEvent) = dao.insert(event) != -1L
    override suspend fun find(id: String) = dao.find(id)
}
