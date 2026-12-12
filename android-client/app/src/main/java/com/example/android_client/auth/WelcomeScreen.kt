package com.example.android_client.auth

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.android_client.ui.theme.AccentOrange
import com.example.android_client.ui.theme.Clementine
import com.example.android_client.ui.theme.Peach

/** Everything before the user is in: loading, the two Google buttons, or what went wrong. */
@Composable
fun WelcomeScreen(
    state: SessionState,
    configured: Boolean,
    onAuthenticate: (GoogleAuthMode) -> Unit,
    onRetryRestore: () -> Unit,
) {
    Scaffold { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(color = Peach, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.size(208.dp)) {
                Box(contentAlignment = Alignment.Center) { ClementineIllustration() }
            }
            Spacer(Modifier.height(32.dp))
            Text("Hey, I'm Clem.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Text(
                "Let's notice your digital habits and make room for what matters to you.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(36.dp))
            when (state) {
                SessionState.SignedOut -> SignInButtons(configured, onAuthenticate)
                is SessionState.Error -> {
                    Text(state.message, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { if (state.retryRestore) onRetryRestore() else onAuthenticate(state.retryMode) },
                        enabled = state.retryRestore || configured,
                        modifier = Modifier.fillMaxWidth()) { Text("Try again") }
                }
                else -> CircularProgressIndicator()
            }
        }
    }
}

@Composable
private fun SignInButtons(configured: Boolean, onAuthenticate: (GoogleAuthMode) -> Unit) {
    if (!configured) {
        Text("Google sign-in needs a Web client ID before you can continue.",
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(16.dp))
    }
    Button(onClick = { onAuthenticate(GoogleAuthMode.REGISTER) }, enabled = configured,
        modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Text("Create account with Google")
    }
    Spacer(Modifier.height(12.dp))
    OutlinedButton(onClick = { onAuthenticate(GoogleAuthMode.LOGIN) }, enabled = configured,
        modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Text("Sign in with Google")
    }
    Spacer(Modifier.height(12.dp))
    Text("One step at a time. No shame, no scores.",
        style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
}

@Composable
private fun ClementineIllustration() {
    Canvas(Modifier.size(130.dp)) {
        drawCircle(Clementine, radius = size.minDimension * 0.39f, center = center.copy(y = center.y + 8.dp.toPx()))
        val leaf = Path().apply {
            moveTo(center.x + 2.dp.toPx(), center.y - 42.dp.toPx())
            quadraticTo(center.x + 44.dp.toPx(), center.y - 72.dp.toPx(), center.x + 47.dp.toPx(), center.y - 38.dp.toPx())
            quadraticTo(center.x + 23.dp.toPx(), center.y - 27.dp.toPx(), center.x + 2.dp.toPx(), center.y - 42.dp.toPx())
            close()
        }
        drawPath(leaf, Color(0xFF548664))
        drawCircle(AccentOrange, radius = 7.dp.toPx(), center = center.copy(x = center.x - 18.dp.toPx(), y = center.y - 2.dp.toPx()))
    }
}
