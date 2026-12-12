package com.example.android_client.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Every role we can show is set here. A role left out falls back to Material's default purple.
private val ClemColors = lightColorScheme(
    primary = Clementine,
    onPrimary = Color.White,
    primaryContainer = PeachSelected,
    onPrimaryContainer = BrownText,
    inversePrimary = AccentOrange,
    secondary = BrownSecondary,
    onSecondary = Color.White,
    secondaryContainer = PeachSelected,
    onSecondaryContainer = BrownText,
    tertiary = DeepMint,
    onTertiary = Color.White,
    tertiaryContainer = Mint,
    onTertiaryContainer = BrownText,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorPink,
    onErrorContainer = BrownText,
    background = WarmBackground,
    onBackground = BrownText,
    surface = WarmBackground,
    onSurface = BrownText,
    surfaceVariant = Peach,
    onSurfaceVariant = BrownSecondary,
    surfaceTint = Clementine,
    inverseSurface = BrownText,
    inverseOnSurface = WarmBackground,
    surfaceBright = WarmBackground,
    surfaceDim = ProgressTrack,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = WarmBackground,
    surfaceContainer = Peach,
    surfaceContainerHigh = Peach,
    surfaceContainerHighest = ProgressTrack,
    outline = WarmOutline,
    outlineVariant = ProgressTrack,
)

private val ClemShapes = Shapes(
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Light only: the design guidelines don't define a dark palette yet. */
@Composable
fun ClemTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ClemColors,
        shapes = ClemShapes,
        typography = Typography,
        content = content,
    )
}
