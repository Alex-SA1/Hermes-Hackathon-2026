package com.example.android_client.reflection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.android_client.R

/** A check-in that is about no app at all. */
@Composable
internal fun HowAreYouDialog(onSave: (Mood) -> Unit, onDismiss: () -> Unit) {
    var mood by rememberSaveable { mutableStateOf<Mood?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        iconContentColor = MaterialTheme.colorScheme.primary,
        icon = { Icon(painterResource(R.drawable.ic_waving_hand), contentDescription = null) },
        title = { Text("Hey, how are you, really?", textAlign = TextAlign.Center) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    "Not about any app. Just checking in. Your answers help me learn what helps you.",
                    Modifier, textAlign = TextAlign.Center,
                )
                MoodPicker(mood) { mood = it }
            }
        },
        confirmButton = { TextButton(enabled = mood != null, onClick = { mood?.let(onSave) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}
