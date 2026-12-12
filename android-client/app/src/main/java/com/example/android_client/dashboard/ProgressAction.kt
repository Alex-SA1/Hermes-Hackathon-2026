package com.example.android_client.dashboard

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.android_client.patterns.PatternEvent
import java.time.Instant
import java.util.UUID

/** A deliberate action recorded by the user or a future intervention feature. */
enum class ProgressActionType { URGE_RESISTED, HABIT_SWAP }

@Entity(
    tableName = "progress_actions",
    foreignKeys = [ForeignKey(
        entity = PatternEvent::class, parentColumns = ["id"], childColumns = ["patternEventId"],
        onDelete = ForeignKey.SET_NULL,
    )],
    indices = [Index("occurredAt"), Index("patternEventId")],
)
data class ProgressAction(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val type: ProgressActionType,
    val occurredAt: Instant,
    val patternEventId: String? = null,
    /** A completed alternative activity; this is the only source of the reclaimed-time metric. */
    val activity: String? = null,
    val minutes: Int? = null,
    /** Optional app the user chose this activity instead of (e.g. "TikTok"). */
    val replacedAppName: String? = null,
) {
    init {
        require(type != ProgressActionType.HABIT_SWAP || (!activity.isNullOrBlank() && minutes != null && minutes > 0))
        require(type != ProgressActionType.URGE_RESISTED || (activity == null && minutes == null && replacedAppName == null))
    }
}
