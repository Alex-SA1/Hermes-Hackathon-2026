package com.example.android_client.settings

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.LocalTime

/** The user's own bedtime and work hours. The table only ever holds one row. */
@Entity(tableName = "user_settings")
data class UserSettings(
    @PrimaryKey val id: Int = ONLY_ROW,
    val bedtime: LocalTime? = null,
    val wakeTime: LocalTime? = null,
    /** Null until the user sets work hours: start, end and days are always set together. */
    @Embedded(prefix = "work_") val work: WorkSchedule? = null,
    val goalActivity: String? = null,
    val goalSessionMinutes: Int? = null,
) {
    init {
        require(id == ONLY_ROW) { "There is only one settings row" }
        require((goalActivity == null && goalSessionMinutes == null) ||
            (!goalActivity.isNullOrBlank() && goalSessionMinutes != null && goalSessionMinutes > 0)) {
            "Set both a goal activity and positive session duration"
        }
    }

    companion object {
        const val ONLY_ROW = 1
    }
}

data class WorkSchedule(val start: LocalTime, val end: LocalTime, val days: Set<DayOfWeek>) {
    init {
        require(days.isNotEmpty()) { "Pick at least one work day" }
    }
}
