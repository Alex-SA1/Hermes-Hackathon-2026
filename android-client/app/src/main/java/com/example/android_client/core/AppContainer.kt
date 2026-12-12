package com.example.android_client.core

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.android_client.core.database.ClementineDatabase
import com.example.android_client.demo.DemoMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/** Creates the shared objects once and hands them out. This is our dependency injection. */
class AppContainer(private val context: Context) {
    private val openAccounts = mutableMapOf<UUID, AccountData>()

    val demoMode by lazy { DemoMode(context, openDatabase("clementine-demo.db")) }

    /**
     * The user's real data. Anything that records real behavior writes here, even in demo mode.
     *
     * Each account has its own database file, so two people sharing a phone never see each other's data.
     * A file is opened once and reused: Room only notifies screens about writes made through the same instance.
     */
    @Synchronized
    fun accountData(userId: String): AccountData {
        val id = UUID.fromString(userId)
        return openAccounts.getOrPut(id) { AccountData(openDatabase("clementine-$id.db")) }
    }

    /** What screens should show: the sample data while demo mode is on, the real data otherwise. */
    fun visibleData(userId: String): Flow<AccountData> =
        demoMode.enabled.map { demo -> if (demo) demoMode.data else accountData(userId) }

    private fun openDatabase(name: String) =
        Room.databaseBuilder(context, ClementineDatabase::class.java, name)
            .addMigrations(MIGRATION_1_2).build()

    private companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_settings ADD COLUMN goalActivity TEXT")
                db.execSQL("ALTER TABLE user_settings ADD COLUMN goalSessionMinutes INTEGER")
                db.execSQL("CREATE TABLE IF NOT EXISTS progress_actions (id TEXT NOT NULL PRIMARY KEY, type TEXT NOT NULL, occurredAt INTEGER NOT NULL, patternEventId TEXT, activity TEXT, minutes INTEGER, FOREIGN KEY(patternEventId) REFERENCES pattern_events(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_progress_actions_occurredAt ON progress_actions(occurredAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_progress_actions_patternEventId ON progress_actions(patternEventId)")
            }
        }
    }
}
