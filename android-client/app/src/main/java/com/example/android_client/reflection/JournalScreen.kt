package com.example.android_client.reflection

import androidx.compose.runtime.Composable
import com.example.android_client.R
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.EmptyState

@Composable
fun JournalScreen() {
    ClemScreen(title = "Journal") {
        EmptyState(R.drawable.ic_journal, "Your journal is empty",
            "Your check-ins and notes will live here, on this phone.")
    }
}
