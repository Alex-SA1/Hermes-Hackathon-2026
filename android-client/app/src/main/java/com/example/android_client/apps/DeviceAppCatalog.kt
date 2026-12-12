package com.example.android_client.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

data class DeviceApp(val app: TrackedApp, val defaultClass: DefaultClass)

fun interface DeviceAppCatalog {
    /** Every launchable app on this phone except ClemenTime itself and the home screen. */
    fun installedApps(): List<DeviceApp>
}

class AndroidDeviceAppCatalog(private val context: Context) : DeviceAppCatalog {
    private val packages = context.packageManager

    override fun installedApps(): List<DeviceApp> {
        val homeScreen = homeScreenPackage()
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = queryLauncherActivities(launcherIntent)
        val seen = HashSet<String>(resolved.size)
        return buildList {
            for (entry in resolved) {
                val info = entry.activityInfo?.applicationInfo ?: continue
                val packageName = info.packageName
                if (packageName == context.packageName || packageName == homeScreen) continue
                if (!seen.add(packageName)) continue
                val label = packages.getApplicationLabel(info).toString().ifBlank { packageName }
                add(
                    DeviceApp(
                        TrackedApp(AppPlatform.ANDROID, packageName, label),
                        defaultClassOf(packageName, info.category),
                    )
                )
            }
        }
    }

    private fun homeScreenPackage(): String? {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packages.resolveActivity(homeIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            packages.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return info?.activityInfo?.packageName
    }

    private fun queryLauncherActivities(intent: Intent) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packages.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packages.queryIntentActivities(intent, 0)
        }
}
