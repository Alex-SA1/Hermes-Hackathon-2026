package com.example.android_client.core.database

import androidx.room.TypeConverter
import com.example.android_client.dashboard.ProgressActionType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** SQLite only stores numbers and text, so dates and times are translated on the way in and out. */
class Converters {
    @TypeConverter fun actionTypeToText(value: ProgressActionType?): String? = value?.name
    @TypeConverter fun textToActionType(value: String?): ProgressActionType? = value?.let(ProgressActionType::valueOf)
    @TypeConverter fun instantToMillis(value: Instant?): Long? = value?.toEpochMilli()
    @TypeConverter fun millisToInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)

    @TypeConverter fun dateToText(value: LocalDate?): String? = value?.toString()
    @TypeConverter fun textToDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @TypeConverter fun timeToText(value: LocalTime?): String? = value?.toString()
    @TypeConverter fun textToTime(value: String?): LocalTime? = value?.let(LocalTime::parse)

    /** One bit per day: Monday is 1, Tuesday 2, up to Sunday 64. */
    @TypeConverter fun daysToMask(days: Set<DayOfWeek>?): Int? =
        days?.fold(0) { mask, day -> mask or day.bit() }
    @TypeConverter fun maskToDays(mask: Int?): Set<DayOfWeek>? =
        mask?.let { DayOfWeek.entries.filterTo(mutableSetOf()) { day -> it and day.bit() != 0 } }

    private fun DayOfWeek.bit() = 1 shl ordinal
}
