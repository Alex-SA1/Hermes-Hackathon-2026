package com.example.android_client.core.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Version 3 also shipped in builds that already contained the goal columns. Keep either layout. */
val DASHBOARD_MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(connection: SQLiteConnection) {
        val columns = mutableSetOf<String>()
        connection.prepare("PRAGMA table_info(`user_settings`)").use { statement ->
            while (statement.step()) columns.add(statement.getText(1))
        }
        if ("goalActivity" !in columns) {
            connection.execSQL("ALTER TABLE `user_settings` ADD COLUMN `goalActivity` TEXT DEFAULT NULL")
        }
        if ("goalSessionMinutes" !in columns) {
            connection.execSQL("ALTER TABLE `user_settings` ADD COLUMN `goalSessionMinutes` INTEGER DEFAULT NULL")
        }
        // Early version 3 builds used the version number before swap history was added.
        connection.execSQL("CREATE TABLE IF NOT EXISTS `swap_completions` (`swapCode` TEXT NOT NULL, `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `progress_actions` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `occurredAt` INTEGER NOT NULL, `patternEventId` TEXT, `activity` TEXT, `minutes` INTEGER, PRIMARY KEY(`id`), FOREIGN KEY(`patternEventId`) REFERENCES `pattern_events`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_progress_actions_occurredAt` ON `progress_actions` (`occurredAt`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_progress_actions_patternEventId` ON `progress_actions` (`patternEventId`)")
    }
}
