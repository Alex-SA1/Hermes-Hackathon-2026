package com.example.android_client.reflection

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** A reflection for a given day. Private unless the user says otherwise. */
@Entity(tableName = "journal_entries", indices = [Index("entryDate")])
data class JournalEntry(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val entryDate: LocalDate,
    val title: String? = null,
    val body: String,
    val moodCode: String? = null,
    val isPrivate: Boolean = true,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    init {
        require(body.isNotBlank()) { "A journal entry needs some text" }
    }
}
