package com.example.android_client.core.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Version 5 existed with either wake time (main) or relay tables (Chrome branch). */
val BRANCH_SCHEMA_MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(connection: SQLiteConnection) {
        fun hasColumn(table: String, column: String): Boolean =
            connection.prepare("PRAGMA table_info(`$table`)").use { statement ->
                var found = false
                while (statement.step()) if (statement.getText(1) == column) found = true
                found
            }
        if (!hasColumn("user_settings", "wakeTime")) {
            connection.execSQL("ALTER TABLE `user_settings` ADD COLUMN `wakeTime` TEXT DEFAULT NULL")
        }
        if (!hasColumn("journal_entries", "moodCode")) {
            connection.execSQL("ALTER TABLE `journal_entries` ADD COLUMN `moodCode` TEXT DEFAULT NULL")
        }
    }
}
