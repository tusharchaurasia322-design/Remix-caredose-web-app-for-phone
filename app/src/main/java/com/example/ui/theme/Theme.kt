package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.FontSizeOption

private val CareDoseLightColorScheme = lightColorScheme(
    primary = CareTealPrimary,
    onPrimary = Color.White,
    primaryContainer = CareTealContainer,
    onPrimaryContainer = CareTealOnContainer,
    secondary = CareIndigo,
    onSecondary = Color.White,
    secondaryContainer = CareIndigoContainer,
    onSecondaryContainer = Color(0xFF1E1B4B),
    tertiary = CareEmerald,
    onTertiary = Color.White,
    tertiaryContainer = CareEmeraldContainer,
    onTertiaryContainer = Color(0xFF064E3B),
    error = CareRose,
    onError = Color.White,
    errorContainer = CareRoseContainer,
    onErrorContainer = Color(0xFF7F1D1D),
    background = CareLightBackground,
    onBackground = CareLightOnSurface,
    surface = CareLightSurface,
    onSurface = CareLightOnSurface,
    surfaceVariant = CareLightSurfaceVariant,
    onSurfaceVariant = CareLightOnSurfaceVariant,
    outline = CareLightOutline
)

private val CareDoseDarkColorScheme = darkColorScheme(
    primary = CareDarkTealPrimary,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = CareDarkTealContainer,
    onPrimaryContainer = CareTealContainer,
    secondary = Color(0xFFA5B4FC),
    onSecondary = Color(0xFF1E1B4B),
    secondaryContainer = Color(0xFF312E81),
    onSecondaryContainer = CareIndigoContainer,
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF022C22),
    tertiaryContainer = Color(0xFF065F46),
    onTertiaryContainer = CareEmeraldContainer,
    error = HighContrastRed,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = CareRoseContainer,
    background = CareDarkBackground,
    onBackground = Color(0xFFF1F5F9),
    surface = CareDarkSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = CareDarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFE2E8F0),
    outline = Color(0xFF334155)
)

private val HighContrastColorScheme = darkColorScheme(
    primary = HighContrastCyan,
    onPrimary = HighContrastBlack,
    primaryContainer = HighContrastSurfaceElevated,
    onPrimaryContainer = HighContrastCyan,
    secondary = HighContrastWhite,
    onSecondary = HighContrastBlack,
    secondaryContainer = HighContrastSurfaceElevated,
    onSecondaryContainer = HighContrastWhite,
    tertiary = HighContrastGreen,
    onTertiary = HighContrastBlack,
    tertiaryContainer = Color(0xFF052E16),
    onTertiaryContainer = HighContrastGreen,
    error = HighContrastRed,
    onError = HighContrastBlack,
    errorContainer = Color(0xFF3F0D12),
    onErrorContainer = HighContrastRed,
    background = HighContrastBlack,
    onBackground = HighContrastWhite,
    surface = HighContrastSurface,
    onSurface = HighContrastWhite,
    surfaceVariant = HighContrastSurfaceElevated,
    onSurfaceVariant = HighContrastCyanSoft,
    surfaceContainerLowest = HighContrastBlack,
    surfaceContainerLow = HighContrastSurface,
    surfaceContainer = HighContrastSurface,
    surfaceContainerHigh = HighContrastSurfaceElevated,
    surfaceContainerHighest = HighContrastSurfaceHighest,
    inverseSurface = HighContrastCyan,
    inverseOnSurface = HighContrastBlack,
    outline = HighContrastCyan,
    outlineVariant = HighContrastCyanSoft
)

val CareDoseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CareDoseTheme(
    highContrast: Boolean = false,
    fontSizeOption: FontSizeOption = FontSizeOption.NORMAL,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        highContrast -> HighContrastColorScheme
        darkTheme -> CareDoseDarkColorScheme
        else -> CareDoseLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = careDoseTypography(fontSizeOption = fontSizeOption, highContrast = highContrast),
        shapes = CareDoseShapes,
        content = content
    )
}
