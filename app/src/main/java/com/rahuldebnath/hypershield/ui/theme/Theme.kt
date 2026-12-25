package com.rahuldebnath.hypershield.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val HyperShieldColorScheme = darkColorScheme(
    primary = HyperCyan,
    onPrimary = TextOnAccent,
    primaryContainer = HyperCyanContainer,
    onPrimaryContainer = HyperCyan,
    secondary = HyperBlue,
    onSecondary = TextPrimary,
    secondaryContainer = HyperEmeraldContainer,
    onSecondaryContainer = HyperEmerald,
    tertiary = HyperAmber,
    onTertiary = Color(0xFF281800),
    tertiaryContainer = HyperAmberContainer,
    onTertiaryContainer = HyperAmber,
    error = HyperRed,
    onError = Color(0xFF2E0407),
    errorContainer = HyperRedContainer,
    onErrorContainer = HyperRed,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBgDeep,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianCardElevated,
    surfaceContainerHighest = Color(0xFF222226),
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderHighlight,
)

val HyperShieldShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun HyperShieldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HyperShieldColorScheme,
        typography = HyperShieldTypography,
        shapes = HyperShieldShapes,
        content = content,
    )
}
