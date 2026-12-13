package com.example.android_client.dashboard

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight

/**
 * Unified confirmation dialog shown when tapping "Start" on Today's goal CTA, This week's swap
 * ideas, or any card on Swaps. Logging persists the swap, triggers sync, and closes the app so
 * the user can put the phone down and do the activity.
 */
@Composable
fun StartSwapDialog(
    activity: String,
    minutes: Int,
    saving: Boolean = false,
    onCancel: () -> Unit,
    onLogAndClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!saving) onCancel() },
        title = { Text("Now you know what to do", fontWeight = FontWeight.SemiBold) },
        text = {
            Text(
                text = "Put the phone down and enjoy $minutes min of $activity. " +
                    "Log this swap to save it and close ClemenTime.",
                style = MaterialTheme.typography.bodyLarge,
            )
        },
        confirmButton = {
            Button(enabled = !saving, onClick = onLogAndClose) {
                Text("Log this swap")
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onCancel) {
                Text("Cancel")
            }
        },
    )
}

/** Sends the user to the phone's home screen and finishes ClemenTime cleanly. */
fun closeAppToHome(context: Context) {
    val home = Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_HOME)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(home)
    (context as? Activity)?.finish()
}
