package com.example.android_client.reflection

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.android_client.patterns.PatternEvent
import java.time.Instant
import java.util.UUID

/** What happened right after the check-in, when the moment it answers was actually resolved one way or another. */
object CheckInOutcome {
    const val CLOSED = "CLOSED"
    const val KEPT_GOING = "KEPT_GOING"
    const val FINE = "FINE"

    fun label(code: String?): String? = when (code) {
        CLOSED -> "closed it"
        KEPT_GOING -> "waited, then kept going"
        FINE -> "marked as fine"
        else -> null
    }
}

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
    val outcomeCode: String? = null,
    val occurredAt: Instant,
    val isPrivate: Boolean = true,
) {
    init {
        require(contextCode != null || moodCode != null || !answerText.isNullOrBlank() || outcomeCode != null) {
            "A check-in needs at least one answer"
        }
    }
}
