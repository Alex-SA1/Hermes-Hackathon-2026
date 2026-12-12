package com.example.android_client.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ClemColors = lightColorScheme(
    primary = Clementine,
    onPrimary = Color.White,
    primaryContainer = PeachSelected,
    background = WarmBackground,
    onBackground = BrownText,
    surface = WarmBackground,
    onSurface = BrownText,
    surfaceContainer = Peach,
    onSurfaceVariant = BrownSecondary,
    outline = WarmOutline,
)

@Composable
fun AndroidclientTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ClemColors,
        typography = Typography,
        content = content
    )
}
