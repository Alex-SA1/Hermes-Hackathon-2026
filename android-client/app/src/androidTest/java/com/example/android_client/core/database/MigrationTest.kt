package com.example.android_client.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.android_client.core.AccountData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalTime

/** This database is the only copy of the user's data, so an update must never lose any. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext

    @After
    fun deleteDatabase() {
        context.deleteDatabase(NAME)
    }

    @Test
    fun updatingFrom1KeepsTheUsersData() = runBlocking {
        createDatabase(version = 1).use {
            it.execSQL("INSERT INTO apps VALUES ('ANDROID:a', 'ANDROID', 'a', 'App')")
            it.execSQL("INSERT INTO user_settings (id, bedtime) VALUES (1, '23:30')")
        }

        // Opening runs the migration, and Room refuses a result that doesn't match the current tables.
        val database = openDatabase()
        try {
            val data = AccountData(database)
            assertEquals(LocalTime.of(23, 30), data.settings.observe().first().bedtime)
            assertEquals("App", data.apps.observeAll().first().single().app.displayName)
            assertTrue(data.appSessions.all().isEmpty())
            assertTrue(data.progressActions.observeAll().first().isEmpty())
        } finally {
            database.close()
        }
    }

    @Test
    fun updatingFrom2KeepsDetectionSessions() = runBlocking {
        createDatabase(version = 2).use {
            it.execSQL("INSERT INTO apps VALUES ('ANDROID:a', 'ANDROID', 'a', 'App')")
            it.execSQL("INSERT INTO app_sessions (appId, startedAt, endedAt) VALUES ('ANDROID:a', 1000, 61000)")
            it.execSQL("INSERT INTO user_settings (id, bedtime) VALUES (1, '23:30')")
        }

        val database = openDatabase()
        try {
            val data = AccountData(database)
            assertEquals(1, data.appSessions.all().size)
            assertEquals(LocalTime.of(23, 30), data.settings.observe().first().bedtime)
            assertTrue(data.progressActions.observeAll().first().isEmpty())
        } finally {
            database.close()
        }
    }

    @Test
    fun updatingFrom2KeepsDetectionHistoryAndAddsSwapCompletions() = runBlocking {
        createDatabase(version = 2).use {
            it.execSQL("INSERT INTO apps VALUES ('ANDROID:a', 'ANDROID', 'a', 'App')")
            it.execSQL("INSERT INTO app_sessions (appId, startedAt, endedAt) VALUES ('ANDROID:a', 1000, 2000)")
        }

        val database = openDatabase()
        try {
            val data = AccountData(database)
            assertEquals(2_000L, data.appSessions.all().single().endedAt.toEpochMilli())
            data.swapCompletions.complete("STRETCH")
            assertEquals(1, data.swapCompletions.observeCounts().first().single().completions)
        } finally {
            database.close()
        }
    }

    @Test
    fun updatingFrom3KeepsSwapCompletionsAndAddsDashboardData() = runBlocking {
        createDatabase(version = 3).use {
            it.execSQL("INSERT INTO swap_completions (swapCode) VALUES ('WALK')")
            it.execSQL("INSERT INTO user_settings (id, bedtime) VALUES (1, '23:30')")
        }

        val database = openDatabase()
        try {
            val data = AccountData(database)
            assertEquals(1, data.swapCompletions.observeCounts().first().single().completions)
            assertEquals(LocalTime.of(23, 30), data.settings.observe().first().bedtime)
            assertTrue(data.progressActions.observeAll().first().isEmpty())
        } finally {
            database.close()
        }
    }

    @Test
    fun updatingFrom3WithExistingGoalColumnsKeepsTheGoal() = runBlocking {
        createDatabase(version = 3).use {
            it.execSQL("ALTER TABLE user_settings ADD COLUMN goalActivity TEXT")
            it.execSQL("ALTER TABLE user_settings ADD COLUMN goalSessionMinutes INTEGER")
            it.execSQL("DROP TABLE swap_completions")
            it.execSQL("INSERT INTO user_settings (id, goalActivity, goalSessionMinutes) VALUES (1, 'guitar', 20)")
        }

        val database = openDatabase()
        try {
            val settings = AccountData(database).settings.observe().first()
            assertEquals("guitar", settings.goalActivity)
            assertEquals(20, settings.goalSessionMinutes)
            assertTrue(AccountData(database).swapCompletions.observeCounts().first().isEmpty())
        } finally {
            database.close()
        }
    }

    @Test
    fun updatingFromMainVersion5KeepsWakeTimeAndAddsRelayTables() = runBlocking {
        createDatabase(version = 5).use {
            it.execSQL("INSERT INTO user_settings (id, wakeTime) VALUES (1, '07:30')")
        }

        val database = openDatabase()
        try {
            assertEquals(LocalTime.of(7, 30), AccountData(database).settings.observe().first().wakeTime)
            assertEquals(null, database.relayInbox().cursor())
        } finally {
            database.close()
        }
    }

    @Test
    fun updatingFromChromeVersion5KeepsRelayCursorAndAddsWakeTime() = runBlocking {
        // The Chrome branch released relay tables as version 5, while main used that version for wake time.
        createDatabase(version = 4).use {
            it.execSQL("CREATE TABLE relay_inbox (id TEXT NOT NULL PRIMARY KEY, senderDeviceId TEXT NOT NULL, sequence INTEGER NOT NULL, payload TEXT NOT NULL, receivedAt INTEGER NOT NULL)")
            it.execSQL("CREATE TABLE relay_cursor (name TEXT NOT NULL PRIMARY KEY, sequence INTEGER NOT NULL)")
            it.execSQL("INSERT INTO relay_cursor VALUES ('incoming', 7)")
            it.execSQL("INSERT INTO user_settings (id, goalActivity, goalSessionMinutes) VALUES (1, 'guitar', 20)")
            it.version = 5
        }

        val database = openDatabase()
        try {
            assertEquals(7L, database.relayInbox().cursor())
            val settings = AccountData(database).settings.observe().first()
            assertEquals("guitar", settings.goalActivity)
            assertEquals(null, settings.wakeTime)
        } finally {
            database.close()
        }
    }

    private fun openDatabase() = Room.databaseBuilder(context, ClemenTimeDatabase::class.java, NAME)
        .addMigrations(DASHBOARD_MIGRATION_3_4, BRANCH_SCHEMA_MIGRATION_5_6).build()

    /** Builds the database as an older version of the app left it, from the schema file we committed. */
    private fun createDatabase(version: Int): SQLiteDatabase {
        context.deleteDatabase(NAME)
        val file = "${ClemenTimeDatabase::class.java.name}/$version.json"
        val schema = JSONObject(instrumentation.context.assets.open(file).bufferedReader().use { it.readText() })
            .getJSONObject("database")
        val database = context.openOrCreateDatabase(NAME, Context.MODE_PRIVATE, null)
        val tables = schema.getJSONArray("entities")
        for (i in 0 until tables.length()) {
            val table = tables.getJSONObject(i)
            val name = table.getString("tableName")
            database.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", name))
            val indices = table.optJSONArray("indices") ?: continue
            for (j in 0 until indices.length()) {
                database.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", name))
            }
        }
        val setup = schema.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) database.execSQL(setup.getString(i))
        database.version = version
        return database
    }

    private companion object {
        const val NAME = "migration-test.db"
    }
}
