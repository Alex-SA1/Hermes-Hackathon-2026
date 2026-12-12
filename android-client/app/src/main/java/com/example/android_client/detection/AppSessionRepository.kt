package com.example.android_client.detection

import java.time.Instant

interface AppSessionRepository {
    /** Oldest first. */
    suspend fun all(): List<AppSession>
    suspend fun latest(): AppSession?

    /** Saving a visit again, with the same app and start, updates when it ended. */
    suspend fun save(sessions: List<AppSession>)
    suspend fun forgetBefore(cutoff: Instant)
}

class RoomAppSessionRepository(private val dao: AppSessionDao) : AppSessionRepository {
    override suspend fun all() = dao.all()
    override suspend fun latest() = dao.latest()
    override suspend fun save(sessions: List<AppSession>) = dao.upsert(sessions)
    override suspend fun forgetBefore(cutoff: Instant) = dao.deleteEndedBefore(cutoff)
}
