package com.example.android_client.core

import android.content.Context
import androidx.room.Room
import com.example.android_client.apps.AndroidDeviceAppCatalog
import com.example.android_client.apps.DeviceAppCatalog
import com.example.android_client.core.database.ClementineDatabase
import com.example.android_client.core.database.BRANCH_SCHEMA_MIGRATION_5_6
import com.example.android_client.core.database.DASHBOARD_MIGRATION_3_4
import com.example.android_client.demo.DemoMode
import com.example.android_client.ui.theme.ThemePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/** Creates the shared objects once and hands them out. This is our dependency injection. */
class AppContainer(private val context: Context) {
    private val openAccounts = mutableMapOf<UUID, AccountData>()

    val demoMode by lazy { DemoMode(context, openDatabase("clementine-demo.db")) }
    val themePreferences by lazy { ThemePreferences(context) }
    val deviceApps: DeviceAppCatalog by lazy { AndroidDeviceAppCatalog(context) }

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

    /** The small values that go with [visibleData]. */
    fun visiblePreferences(userId: String): Flow<AccountPreferences> =
        demoMode.enabled.map { demo -> if (demo) demoMode.accountPreferences else AccountPreferences(context, userId) }

    private fun openDatabase(name: String) =
        Room.databaseBuilder(context, ClementineDatabase::class.java, name)
            .addMigrations(DASHBOARD_MIGRATION_3_4, BRANCH_SCHEMA_MIGRATION_5_6).build()
}
