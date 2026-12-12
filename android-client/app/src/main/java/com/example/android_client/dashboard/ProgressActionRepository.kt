package com.example.android_client.dashboard

import kotlinx.coroutines.flow.Flow

interface ProgressActionRepository {
    fun observeAll(): Flow<List<ProgressAction>>
    suspend fun record(action: ProgressAction)
}

class RoomProgressActionRepository(private val dao: ProgressActionDao) : ProgressActionRepository {
    override fun observeAll() = dao.observeAll()
    override suspend fun record(action: ProgressAction) = dao.insert(action)
}
