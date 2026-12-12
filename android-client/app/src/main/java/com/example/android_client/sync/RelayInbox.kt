package com.example.android_client.sync

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import java.time.Instant

/** Durable decrypted inbox. Future features dispatch by payload type from this local-only table. */
@Entity(tableName = "relay_inbox")
data class RelayInbox(
    @PrimaryKey val id: String,
    val senderDeviceId: String,
    val sequence: Long,
    val payload: String,
    val receivedAt: Instant,
)

@Entity(tableName = "relay_cursor")
data class RelayCursor(@PrimaryKey val name: String = "incoming", val sequence: Long)

@Dao
interface RelayInboxDao {
    @Query("SELECT sequence FROM relay_cursor WHERE name = 'incoming'")
    suspend fun cursor(): Long?

    @Query("SELECT * FROM relay_inbox WHERE sequence > :after ORDER BY sequence LIMIT :limit")
    suspend fun pending(after: Long, limit: Int): List<RelayInbox>

    @Query("DELETE FROM relay_inbox WHERE id = :id")
    suspend fun delete(id: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(message: RelayInbox)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCursor(cursor: RelayCursor)

    @Transaction
    suspend fun apply(messages: List<RelayInbox>, nextCursor: Long) {
        messages.forEach { insert(it) }
        saveCursor(RelayCursor(sequence = nextCursor))
    }
}
