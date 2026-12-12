package com.example.android_client.patterns

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.android_client.apps.TrackedApp
import java.time.Instant
import java.util.UUID

/**
 * One detected moment of compulsive-looking use. Every feature reads these; only detection writes them.
 *
 * Severity is internal: never show it to the user as a score or a percentage.
 */
@Entity(
    tableName = "pattern_events",
    foreignKeys = [ForeignKey(
        entity = TrackedApp::class, parentColumns = ["id"], childColumns = ["appId"],
    )],
    indices = [Index("occurredAt"), Index("appId")],
)
data class PatternEvent(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val appId: String,
    val patternCode: String,
    val occurredAt: Instant,
    val severity: Int,
    /** Which version of the rule fired, so old events keep their meaning when a rule changes. */
    val ruleVersion: String,
    /** Small JSON object of counts and durations. Never page content or journal text. */
    val evidence: String = "{}",
) {
    init {
        require(severity in 1..3) { "Severity must be 1, 2 or 3" }
        require(patternCode.isNotBlank()) { "Pattern code is required" }
    }
}
