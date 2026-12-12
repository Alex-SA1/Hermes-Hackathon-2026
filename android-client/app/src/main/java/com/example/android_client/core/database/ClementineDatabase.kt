package com.example.android_client.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.android_client.apps.AppClass
import com.example.android_client.apps.AppDao
import com.example.android_client.apps.TrackedApp
import com.example.android_client.dashboard.ProgressAction
import com.example.android_client.dashboard.ProgressActionDao
import com.example.android_client.detection.AppSession
import com.example.android_client.detection.AppSessionDao
import com.example.android_client.patterns.PatternEvent
import com.example.android_client.patterns.PatternEventDao
import com.example.android_client.reflection.CheckIn
import com.example.android_client.reflection.CheckInDao
import com.example.android_client.reflection.JournalDao
import com.example.android_client.reflection.JournalEntry
import com.example.android_client.settings.SettingsDao
import com.example.android_client.settings.UserSettings

/**
 * The only copy of the user's data. Changing a table means raising [version] and writing a migration:
 * never use a destructive migration here, it would erase the user's history.
 */
@Database(
    entities = [
        TrackedApp::class, AppClass::class, PatternEvent::class,
        CheckIn::class, JournalEntry::class, UserSettings::class,
        AppSession::class, ProgressAction::class,
    ],
    version = 3,
    // 2 adds app_sessions; 3 adds progress_actions and optional goal columns.
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
@TypeConverters(Converters::class)
abstract class ClementineDatabase : RoomDatabase() {
    abstract fun apps(): AppDao
    abstract fun patternEvents(): PatternEventDao
    abstract fun checkIns(): CheckInDao
    abstract fun journal(): JournalDao
    abstract fun settings(): SettingsDao
    abstract fun progressActions(): ProgressActionDao
    abstract fun appSessions(): AppSessionDao
}
