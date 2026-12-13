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
import com.example.android_client.demo.AccountDemoDao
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
import com.example.android_client.swaps.SwapCompletion
import com.example.android_client.swaps.SwapCompletionDao
import com.example.android_client.sync.RelayCursor
import com.example.android_client.sync.RelayInbox
import com.example.android_client.sync.RelayInboxDao

/**
 * The only copy of the user's data. Changing a table means raising [version] and writing a migration:
 * never use a destructive migration here, it would erase the user's history.
 */
@Database(
    entities = [
        TrackedApp::class, AppClass::class, PatternEvent::class,
        CheckIn::class, JournalEntry::class, UserSettings::class, AppSession::class,
        SwapCompletion::class, ProgressAction::class,
        RelayInbox::class, RelayCursor::class,
    ],
    version = 9,
    // 2 adds app sessions; 3 adds swap completions; 4 adds progress actions and goals; 5 adds wake time;
    // 6 adds a journal entry mood; 7 adds swap helpfulness and replaced-app link; 8 adds a check-in outcome;
    // 9 adds encrypted relay inbox and cursor tables.
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8),
        AutoMigration(from = 8, to = 9),
    ],
)
@TypeConverters(Converters::class)
abstract class ClemenTimeDatabase : RoomDatabase() {
    abstract fun apps(): AppDao
    abstract fun patternEvents(): PatternEventDao
    abstract fun checkIns(): CheckInDao
    abstract fun journal(): JournalDao
    abstract fun settings(): SettingsDao
    abstract fun progressActions(): ProgressActionDao
    abstract fun appSessions(): AppSessionDao
    abstract fun swapCompletions(): SwapCompletionDao
    abstract fun relayInbox(): RelayInboxDao
    abstract fun accountDemo(): AccountDemoDao
}
