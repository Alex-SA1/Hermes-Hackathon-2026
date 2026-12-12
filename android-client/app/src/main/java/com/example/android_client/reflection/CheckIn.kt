package com.example.android_client.reflection

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.android_client.patterns.PatternEvent
import java.time.Instant
import java.util.UUID

/** An answer to "why are you opening this?" or "how are you feeling?". Can exist without a pattern event. */
@Entity(
    tableName = "check_ins",
    foreignKeys = [ForeignKey(
        entity = PatternEvent::class, parentColumns = ["id"], childColumns = ["patternEventId"],
        onDelete = ForeignKey.SET_NULL,
    )],
    indices = [Index("occurredAt"), Index("patternEventId")],
)
data class CheckIn(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val promptCode: String,
    val patternEventId: String? = null,
    val contextCode: String? = null,
    val moodCode: String? = null,
    val answerText: String? = null,
    val occurredAt: Instant,
    val isPrivate: Boolean = true,
) {
    init {
        require(contextCode != null || moodCode != null || !answerText.isNullOrBlank()) {
            "A check-in needs at least one answer"
        }
    }
}
