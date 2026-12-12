package com.example.android_client.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.example.android_client.R
import com.example.android_client.ui.components.ClemScreen

/** Each feature adds its own row here when it has something to set. */
@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenAccount: () -> Unit) {
    ClemScreen(title = "Settings", onBack = onBack) {
        Surface(
            onClick = onOpenAccount,
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        ) {
            ListItem(
                headlineContent = { Text("Account and devices") },
                supportingContent = { Text("Sign out, or remove a device") },
                trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            )
        }
    }
}
