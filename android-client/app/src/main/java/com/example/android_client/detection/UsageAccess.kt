package com.example.android_client.detection

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process

/** Whether the user lets us see which apps are used. Only they can turn it on, in Android's settings. */
class UsageAccess(private val context: Context) {
    private val preferences = context.getSharedPreferences("detection", Context.MODE_PRIVATE)

    fun isGranted(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION") // The replacement needs Android 10, and this one still works.
        val mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        // "Default" means the switch was never touched, and then the plain permission decides.
        if (mode == AppOpsManager.MODE_DEFAULT) {
            return context.checkSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** We explain it once by ourselves. After that it waits in Settings. */
    fun shouldIntroduce() = !isGranted() && !preferences.getBoolean(INTRODUCED, false)

    fun markIntroduced() = preferences.edit().putBoolean(INTRODUCED, true).apply()

    private companion object {
        const val INTRODUCED = "usage_access_introduced"
    }
}
