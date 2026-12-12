package com.example.android_client.reflection

import kotlinx.coroutines.flow.Flow

interface JournalRepository {
    /** Newest day first, private ones included. Anything shared must filter on `isPrivate`. */
    fun observeAll(): Flow<List<JournalEntry>>
    suspend fun save(entry: JournalEntry)
    suspend fun createIfAbsent(entry: JournalEntry)
    suspend fun delete(id: String)
}

class RoomJournalRepository(private val dao: JournalDao) : JournalRepository {
    override fun observeAll() = dao.observeAll()
    override suspend fun save(entry: JournalEntry) = dao.upsert(entry)
    override suspend fun createIfAbsent(entry: JournalEntry) { dao.insertIfAbsent(entry) }
    override suspend fun delete(id: String) = dao.delete(id)
}
