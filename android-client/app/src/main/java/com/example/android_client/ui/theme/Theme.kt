package com.example.android_client.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Extra semantic colors that Material 3's ColorScheme has no dedicated slot for. */
@Immutable
data class ClemExtendedColors(
    val warningContainer: Color,
    val onWarningContainer: Color,
)

private val ClemLightExtendedColors = ClemExtendedColors(
    warningContainer = WarningContainer,
    onWarningContainer = BrownText,
)

private val ClemDarkExtendedColors = ClemExtendedColors(
    warningContainer = DarkWarningContainer,
    onWarningContainer = DarkOnWarningContainer,
)

private val LocalClemExtendedColors = staticCompositionLocalOf { ClemLightExtendedColors }

// Every role we can show is set here. A role left out falls back to Material's default purple.
private val ClemLightColors = lightColorScheme(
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

private val ClemDarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    inversePrimary = Clementine,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkBackground,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkSecondaryText,
    surfaceTint = DarkPrimary,
    inverseSurface = DarkText,
    inverseOnSurface = DarkBackground,
    surfaceBright = DarkSurfaceHighest,
    surfaceDim = DarkBackground,
    surfaceContainerLowest = DarkSurfaceLowest,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)

private val ClemShapes = Shapes(
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

internal fun clemColorScheme(darkTheme: Boolean): ColorScheme =
    if (darkTheme) ClemDarkColors else ClemLightColors

internal fun clemExtendedColors(darkTheme: Boolean): ClemExtendedColors =
    if (darkTheme) ClemDarkExtendedColors else ClemLightExtendedColors

object ClemTheme {
    val colors: ClemExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalClemExtendedColors.current
}

/** Defaults to light mode; users can switch to dark mode from Settings. */
@Composable
fun ClemTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalClemExtendedColors provides clemExtendedColors(darkTheme)) {
        MaterialTheme(
            colorScheme = clemColorScheme(darkTheme),
            shapes = ClemShapes,
            typography = Typography,
            content = content,
        )
    }
}
