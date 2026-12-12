package com.example.android_client.onboarding

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.android_client.detection.UsageAccess

@Composable
fun PermissionsStep(onFinish: () -> Unit) {
    val context = LocalContext.current
    val usageAccess = remember { UsageAccess(context) }
    var usageGranted by remember { mutableStateOf(usageAccess.isGranted()) }
    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var notificationsGranted by remember { mutableStateOf(context.notificationsGranted()) }
    var batteryIgnored by remember { mutableStateOf(context.batteryOptimizationIgnored()) }

    LifecycleResumeEffect(Unit) {
        usageGranted = usageAccess.isGranted()
        overlayGranted = Settings.canDrawOverlays(context)
        notificationsGranted = context.notificationsGranted()
        batteryIgnored = context.batteryOptimizationIgnored()
        onPauseOrDispose { }
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsGranted = context.notificationsGranted()
    }
    val overlaySettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        overlayGranted = Settings.canDrawOverlays(context)
    }
    val batterySettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        batteryIgnored = context.batteryOptimizationIgnored()
    }

    Column {
        Text("A few switches to flip", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Text("Clementine needs these to notice patterns and nudge you in the moment.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        PermissionRow(Icons.Rounded.QueryStats, "Usage access", "See which apps you open and when",
            usageGranted) { context.openUsageAccessSettings() }
        Spacer(Modifier.height(12.dp))
        PermissionRow(Icons.Rounded.Notifications, "Notifications", "Friendly nudges and check-ins",
            notificationsGranted) {
            if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        Spacer(Modifier.height(12.dp))
        PermissionRow(Icons.Rounded.Layers, "Display over other apps", "Show a pause on top of the app",
            overlayGranted) { overlaySettings.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)) }
        Spacer(Modifier.height(12.dp))
        PermissionRow(Icons.Rounded.BatteryStd, "Keep running", "Turn off battery optimisation",
            batteryIgnored) {
            try {
                batterySettings.launch(context.ignoreBatteryOptimizationIntent())
            } catch (_: ActivityNotFoundException) {
                batterySettings.launch(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
        Spacer(Modifier.height(24.dp))
        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(
                    "Our promise: we never sell your data and never show you targeted ads. " +
                        "It stays on your phone, and you decide what, if anything, a therapist sees.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        Spacer(Modifier.height(32.dp))
        Button(onClick = onFinish, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Finish setup") }
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, subtitle: String, granted: Boolean, onRequest: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (granted) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = "On", tint = MaterialTheme.colorScheme.primary)
            } else {
                Button(onClick = onRequest) { Text("Allow") }
            }
        }
    }
}

private fun Context.notificationsGranted(): Boolean =
    Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED

private fun Context.batteryOptimizationIgnored(): Boolean =
    getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

@Suppress("BatteryLife") // Onboarding asks once, plainly, exactly what this permission is for.
private fun Context.ignoreBatteryOptimizationIntent(): Intent =
    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))

private fun Context.openUsageAccessSettings() {
    try {
        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$packageName")))
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }
}
