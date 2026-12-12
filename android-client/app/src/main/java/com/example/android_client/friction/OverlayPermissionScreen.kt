package com.example.android_client.friction

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.android_client.ui.components.ClemScreen

@Composable
fun OverlayPermissionScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var allowed by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    val overlaySettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        allowed = Settings.canDrawOverlays(context)
        if (allowed) InterventionService.startIfReady(context)
    }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                allowed = Settings.canDrawOverlays(context)
                if (allowed) InterventionService.startIfReady(context)
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    ClemScreen(title = "Pause over apps", onBack = onBack) {
        Text(
            "Allow ClemenTime to show a pause above apps when it notices a repeated pattern. " +
                "You can turn this off in Android settings at any time.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(if (allowed) "Permission is on" else "Permission is off",
            style = MaterialTheme.typography.titleMedium)
        if (!allowed) {
            Button(onClick = {
                overlaySettings.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            }, modifier = Modifier.fillMaxWidth()) { Text("Open Android permission settings") }
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Text("Allow notifications too if you want heads-up warnings.",
                style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { notifications.launch(Manifest.permission.POST_NOTIFICATIONS) },
                modifier = Modifier.fillMaxWidth()) { Text("Allow warning notifications") }
        }
    }
}
