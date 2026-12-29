@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
package com.pragya.calls

import androidx.compose.material3.Typography
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.*

private fun f(w: Int) = Font(R.font.outfit, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
private val Outfit = FontFamily(f(400), f(500), f(600), f(700))
private val t = Typography()
val PragyaType = Typography(
    displayLarge = t.displayLarge.copy(fontFamily = Outfit),
    displayMedium = t.displayMedium.copy(fontFamily = Outfit),
    displaySmall = t.displaySmall.copy(fontFamily = Outfit),
    headlineLarge = t.headlineLarge.copy(fontFamily = Outfit),
    headlineMedium = t.headlineMedium.copy(fontFamily = Outfit),
    headlineSmall = t.headlineSmall.copy(fontFamily = Outfit),
    titleLarge = t.titleLarge.copy(fontFamily = Outfit),
    titleMedium = t.titleMedium.copy(fontFamily = Outfit),
    titleSmall = t.titleSmall.copy(fontFamily = Outfit),
    bodyLarge = t.bodyLarge.copy(fontFamily = Outfit),
    bodyMedium = t.bodyMedium.copy(fontFamily = Outfit),
    bodySmall = t.bodySmall.copy(fontFamily = Outfit),
    labelLarge = t.labelLarge.copy(fontFamily = Outfit),
    labelMedium = t.labelMedium.copy(fontFamily = Outfit),
    labelSmall = t.labelSmall.copy(fontFamily = Outfit)
)
val AmoledColors = darkColorScheme(
    primary = Color(0xFFB9A8FF), onPrimary = Color(0xFF1B1035),
    primaryContainer = Color(0xFF2E2450), onPrimaryContainer = Color(0xFFEDE7FF),
    secondary = Color(0xFFB9A8FF), secondaryContainer = Color(0xFF2E2450), onSecondaryContainer = Color(0xFFEDE7FF),
    tertiary = Color(0xFFB9A8FF), tertiaryContainer = Color(0xFF26252B), onTertiaryContainer = Color(0xFFECEAF0),
    background = Color.Black, onBackground = Color(0xFFECEAF0),
    surface = Color(0xFF121214), onSurface = Color(0xFFECEAF0),
    surfaceVariant = Color(0xFF1B1B1F), onSurfaceVariant = Color(0xFFA9A8B3),
    outline = Color(0xFF45444D), error = Color(0xFFFFB3BA))

/** Shared design tokens make each interface mode visually distinct on every screen. */
object PragyaThemeTokens {
    val cardRadius: androidx.compose.ui.unit.Dp
        @androidx.compose.runtime.Composable get() = when (ThemePrefs.mode) {
            "nothing" -> 5.dp
            "premium" -> 24.dp
            "frosted" -> 30.dp
            "material" -> 28.dp
            else -> 18.dp
        }
    val buttonRadius: androidx.compose.ui.unit.Dp
        @androidx.compose.runtime.Composable get() = when (ThemePrefs.mode) {
            "nothing" -> 3.dp
            "premium" -> 18.dp
            "frosted" -> 26.dp
            "material" -> 20.dp
            else -> 14.dp
        }
    val screenInset: androidx.compose.ui.unit.Dp
        @androidx.compose.runtime.Composable get() = when (ThemePrefs.mode) {
            "nothing" -> 10.dp
            "premium" -> 18.dp
            "frosted" -> 16.dp
            "material" -> 16.dp
            else -> 14.dp
        }
    val accent: Color
        @androidx.compose.runtime.Composable get() = androidx.compose.material3.MaterialTheme.colorScheme.primary
    val cardShape: androidx.compose.ui.graphics.Shape
        @androidx.compose.runtime.Composable get() = RoundedCornerShape(cardRadius)
    val buttonShape: androidx.compose.ui.graphics.Shape
        @androidx.compose.runtime.Composable get() = RoundedCornerShape(buttonRadius)
}
val PragyaShapes: Shapes
    @androidx.compose.runtime.Composable get() = when (ThemePrefs.mode) {
        "nothing" -> Shapes(RoundedCornerShape(2.dp), RoundedCornerShape(4.dp), RoundedCornerShape(6.dp), RoundedCornerShape(8.dp), RoundedCornerShape(10.dp))
        "premium" -> Shapes(RoundedCornerShape(10.dp), RoundedCornerShape(14.dp), RoundedCornerShape(18.dp), RoundedCornerShape(24.dp), RoundedCornerShape(30.dp))
        "frosted" -> Shapes(RoundedCornerShape(12.dp), RoundedCornerShape(18.dp), RoundedCornerShape(24.dp), RoundedCornerShape(30.dp), RoundedCornerShape(36.dp))
        "material" -> Shapes(RoundedCornerShape(8.dp), RoundedCornerShape(12.dp), RoundedCornerShape(20.dp), RoundedCornerShape(28.dp), RoundedCornerShape(32.dp))
        else -> Shapes(RoundedCornerShape(6.dp), RoundedCornerShape(10.dp), RoundedCornerShape(16.dp), RoundedCornerShape(20.dp), RoundedCornerShape(26.dp))
    }
