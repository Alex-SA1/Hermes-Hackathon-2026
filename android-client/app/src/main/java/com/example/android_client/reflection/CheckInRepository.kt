package com.example.android_client.reflection

import kotlinx.coroutines.flow.Flow

interface CheckInRepository {
    /** Newest first, private ones included. Anything shared must filter on `isPrivate`. */
    fun observeAll(): Flow<List<CheckIn>>
    suspend fun save(checkIn: CheckIn)
    suspend fun createIfAbsent(checkIn: CheckIn)
    suspend fun delete(id: String)
}

class RoomCheckInRepository(private val dao: CheckInDao) : CheckInRepository {
    override fun observeAll() = dao.observeAll()
    override suspend fun save(checkIn: CheckIn) = dao.upsert(checkIn)
    override suspend fun createIfAbsent(checkIn: CheckIn) { dao.insertIfAbsent(checkIn) }
    override suspend fun delete(id: String) = dao.delete(id)
}
