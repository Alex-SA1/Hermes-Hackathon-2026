package com.example.android_client.detection

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.android_client.ui.components.ClemScreen

@Composable
fun UsageAccessScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val access = remember { UsageAccess(context) }
    var granted by remember { mutableStateOf(access.isGranted()) }
    // The switch is in Android's settings, so look again whenever the user comes back.
    LifecycleResumeEffect(Unit) {
        granted = access.isGranted()
        if (granted) UsageCollectorService.startIfReady(context)
        onPauseOrDispose { }
    }

    ClemScreen(title = "Usage access", onBack = onBack) {
        Text(
            if (granted) "It's on. I'll start noticing patterns while you use your phone."
            else "To notice patterns, I need to know which apps you open and for how long. Android asks you to switch this on yourself.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(16.dp))
        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
            Text("I only see app names and times, never what's on your screen. It all stays on this phone.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.fillMaxWidth().padding(16.dp))
        }
        Spacer(Modifier.height(24.dp))
        if (granted) {
            Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Done") }
            TextButton(onClick = { context.openUsageAccessSettings() }, modifier = Modifier.fillMaxWidth()) {
                Text("Change in Android settings")
            }
        } else {
            Button(onClick = { context.openUsageAccessSettings() }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Open Android settings")
            }
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Not now") }
        }
    }
}

/** Opens our own switch where Android supports it, otherwise the list of all apps. */
private fun Context.openUsageAccessSettings() {
    try {
        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$packageName")))
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }
}
