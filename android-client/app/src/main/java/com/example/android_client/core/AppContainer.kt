package com.example.android_client.core

import android.content.Context
import androidx.room.Room
import com.example.android_client.core.database.ClementineDatabase
import java.util.UUID

/** Creates the shared objects once and hands them out. This is our dependency injection. */
class AppContainer(private val context: Context) {
    private val openAccounts = mutableMapOf<UUID, AccountData>()

    /**
     * Each account has its own database file, so two people sharing a phone never see each other's data.
     * A file is opened once and reused: Room only notifies screens about writes made through the same instance.
     */
    @Synchronized
    fun accountData(userId: String): AccountData {
        val id = UUID.fromString(userId)
        return openAccounts.getOrPut(id) {
            AccountData(Room.databaseBuilder(context, ClementineDatabase::class.java, "clementine-$id.db").build())
        }
    }
}
