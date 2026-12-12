package com.example.android_client.sync

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONObject

/** Durable, account-scoped outbox and inbox. Cursor advancement shares a SQLite transaction with applied data. */
class SyncStore(context: Context) : SQLiteOpenHelper(context, "sync.db", null, 1) {
    private val preferences = context.getSharedPreferences("sync_account", Context.MODE_PRIVATE)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE outbox (user_id TEXT NOT NULL, id TEXT NOT NULL, payload TEXT NOT NULL, failed INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(user_id,id))")
        db.execSQL("CREATE TABLE cursors (user_id TEXT PRIMARY KEY, sequence INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE changes (user_id TEXT NOT NULL, sequence INTEGER NOT NULL, resource_type TEXT NOT NULL, resource_id TEXT NOT NULL, operation TEXT NOT NULL, PRIMARY KEY(user_id,sequence))")
        db.execSQL("CREATE TABLE resources (user_id TEXT NOT NULL, resource_type TEXT NOT NULL, resource_id TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(user_id,resource_type,resource_id))")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun activeUser(): String? = preferences.getString("user_id", null)
    fun activate(userId: String) { preferences.edit().putString("user_id", userId).apply() }
    fun deactivate() { preferences.edit().remove("user_id").apply() }

    fun queueEvent(userId: String, event: JSONObject) {
        require(event.has("id"))
        writableDatabase.insertWithOnConflict("outbox", null, ContentValues().apply {
            put("user_id", userId); put("id", event.getString("id")); put("payload", event.toString())
        }, SQLiteDatabase.CONFLICT_IGNORE)
    }
    fun pending(userId: String): List<Pair<String, JSONObject>> {
        val result = mutableListOf<Pair<String, JSONObject>>()
        readableDatabase.query("outbox", arrayOf("id", "payload"), "user_id=? AND failed=0",
            arrayOf(userId), null, null, "rowid", "100").use { rows ->
            while (rows.moveToNext()) result += rows.getString(0) to JSONObject(rows.getString(1))
        }
        return result
    }
    fun uploaded(userId: String, id: String) {
        writableDatabase.delete("outbox", "user_id=? AND id=?", arrayOf(userId, id))
    }
    fun reject(userId: String, id: String) {
        writableDatabase.execSQL("UPDATE outbox SET failed=1 WHERE user_id=? AND id=?", arrayOf(userId, id))
    }
    fun cursor(userId: String): Long {
        readableDatabase.rawQuery("SELECT sequence FROM cursors WHERE user_id=?", arrayOf(userId)).use {
            return if (it.moveToFirst()) it.getLong(0) else 0L
        }
    }
    fun apply(userId: String, changes: List<SyncChange>, resources: Map<String, JSONObject>, nextCursor: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (change in changes) {
                db.insertWithOnConflict("changes", null, ContentValues().apply {
                    put("user_id", userId); put("sequence", change.sequence)
                    put("resource_type", change.resourceType); put("resource_id", change.resourceId)
                    put("operation", change.operation)
                }, SQLiteDatabase.CONFLICT_IGNORE)
                val key = "${change.resourceType}:${change.resourceId}"
                if (change.operation == "DELETE") {
                    db.delete("resources", "user_id=? AND resource_type=? AND resource_id=?",
                        arrayOf(userId, change.resourceType, change.resourceId))
                } else {
                    resources[key]?.let { payload ->
                        db.insertWithOnConflict("resources", null, ContentValues().apply {
                            put("user_id", userId); put("resource_type", change.resourceType)
                            put("resource_id", change.resourceId); put("payload", payload.toString())
                        }, SQLiteDatabase.CONFLICT_REPLACE)
                    }
                }
            }
            db.execSQL("INSERT INTO cursors(user_id,sequence) VALUES (?,?) ON CONFLICT(user_id) DO UPDATE SET sequence=MAX(sequence,excluded.sequence)",
                arrayOf<Any>(userId, nextCursor))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
}

data class SyncChange(val sequence: Long, val resourceType: String, val resourceId: String, val operation: String)
