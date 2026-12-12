package com.example.android_client.detection

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.example.android_client.apps.AppPlatform
import com.example.android_client.apps.DefaultClass
import com.example.android_client.apps.TrackedApp
import com.example.android_client.apps.defaultClassOf

data class InstalledApp(val app: TrackedApp, val defaultClass: DefaultClass)

fun interface InstalledApps {
    /** Null for anything the user doesn't open on purpose: the home screen, system pieces, ClemenTime itself. */
    fun find(packageName: String): InstalledApp?
}

class AndroidInstalledApps(private val context: Context) : InstalledApps {
    private val packages = context.packageManager
    private val homeScreen = packages
        .resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.packageName

    override fun find(packageName: String): InstalledApp? {
        if (packageName == context.packageName || packageName == homeScreen) return null
        if (packages.getLaunchIntentForPackage(packageName) == null) return null
        val info = try {
            packages.getApplicationInfo(packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }
        return InstalledApp(
            TrackedApp(AppPlatform.ANDROID, packageName, packages.getApplicationLabel(info).toString()),
            defaultClassOf(packageName, info.category),
        )
    }
}
