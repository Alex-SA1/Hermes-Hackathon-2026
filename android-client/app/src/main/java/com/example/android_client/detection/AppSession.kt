package com.example.android_client.detection

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import com.example.android_client.apps.TrackedApp
import java.time.Instant

/**
 * One visit to an app, from opening it to leaving it. Only when and how long, never what was on screen.
 *
 * We keep our own copy because Android forgets detailed usage after a few days, and the rules compare
 * today with the user's last two weeks.
 */
@Entity(
    tableName = "app_sessions",
    primaryKeys = ["appId", "startedAt"],
    foreignKeys = [ForeignKey(
        entity = TrackedApp::class, parentColumns = ["id"], childColumns = ["appId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("startedAt")],
)
data class AppSession(
    val appId: String,
    val startedAt: Instant,
    /** For a visit still going on, the last time we looked. */
    val endedAt: Instant,
)
