package com.example.android_client.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.example.android_client.R

// One variable font file covers every weight; each entry asks it for a real weight
// instead of letting Android fake bold by smearing the regular one.
@OptIn(ExperimentalTextApi::class)
private fun robotoFlex(weight: FontWeight) = Font(
    resId = R.font.roboto_flex,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private val RobotoFlex = FontFamily(
    robotoFlex(FontWeight.Normal),
    robotoFlex(FontWeight.Medium),
    robotoFlex(FontWeight.SemiBold),
    robotoFlex(FontWeight.Bold),
)
private val base = Typography()

val Typography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = RobotoFlex),
    displayMedium = base.displayMedium.copy(fontFamily = RobotoFlex),
    displaySmall = base.displaySmall.copy(fontFamily = RobotoFlex),
    headlineLarge = base.headlineLarge.copy(fontFamily = RobotoFlex),
    headlineMedium = base.headlineMedium.copy(fontFamily = RobotoFlex),
    headlineSmall = base.headlineSmall.copy(fontFamily = RobotoFlex),
    titleLarge = base.titleLarge.copy(fontFamily = RobotoFlex),
    titleMedium = base.titleMedium.copy(fontFamily = RobotoFlex),
    titleSmall = base.titleSmall.copy(fontFamily = RobotoFlex),
    bodyLarge = base.bodyLarge.copy(fontFamily = RobotoFlex),
    bodyMedium = base.bodyMedium.copy(fontFamily = RobotoFlex),
    bodySmall = base.bodySmall.copy(fontFamily = RobotoFlex),
    labelLarge = base.labelLarge.copy(fontFamily = RobotoFlex),
    labelMedium = base.labelMedium.copy(fontFamily = RobotoFlex),
    labelSmall = base.labelSmall.copy(fontFamily = RobotoFlex),
)
