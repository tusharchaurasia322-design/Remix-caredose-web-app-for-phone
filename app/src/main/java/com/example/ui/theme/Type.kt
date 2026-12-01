package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.FontSizeOption

// Declare only Normal weight for single-weight static TTFs so Android/Skia properly synthesizes Bold/ExtraBold
val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal)
)

val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal)
)

fun careDoseTypography(
    fontSizeOption: FontSizeOption,
    highContrast: Boolean = false
): Typography {
    val baseScale = when (fontSizeOption) {
        FontSizeOption.NORMAL -> 1.0f
        FontSizeOption.LARGE -> 1.18f
        FontSizeOption.EXTRA_LARGE -> 1.36f
    }
    val hcBoost = if (highContrast) 1.08f else 1.0f
    val scale = baseScale * hcBoost
    val bodyWeight = if (highContrast) FontWeight.Medium else FontWeight.Normal
    val smallBodyWeight = if (highContrast) FontWeight.SemiBold else FontWeight.Normal
    val headingWeight = if (highContrast) FontWeight.ExtraBold else FontWeight.Bold
    val bodyTracking = if (highContrast) 0.35.sp else 0.1.sp
    val labelTracking = if (highContrast) 0.45.sp else 0.15.sp
    val extraLine = if (highContrast) 2f else 0f

    return Typography(
        displaySmall = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = headingWeight,
            fontSize = (28 * scale).sp,
            lineHeight = (36 * scale + extraLine).sp,
            letterSpacing = (-0.2).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = headingWeight,
            fontSize = (24 * scale).sp,
            lineHeight = (31 * scale + extraLine).sp,
            letterSpacing = (-0.1).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = headingWeight,
            fontSize = (21 * scale).sp,
            lineHeight = (28 * scale + extraLine).sp
        ),
        titleLarge = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = headingWeight,
            fontSize = (19.5f * scale).sp,
            lineHeight = (26 * scale + extraLine).sp
        ),
        titleMedium = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = headingWeight,
            fontSize = (17 * scale).sp,
            lineHeight = (23.5f * scale + extraLine).sp
        ),
        titleSmall = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = headingWeight,
            fontSize = (15 * scale).sp,
            lineHeight = (21 * scale + extraLine).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = bodyWeight,
            fontSize = (16 * scale).sp,
            lineHeight = (24 * scale + extraLine).sp,
            letterSpacing = bodyTracking
        ),
        bodyMedium = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = bodyWeight,
            fontSize = (15 * scale).sp,
            lineHeight = (22 * scale + extraLine).sp,
            letterSpacing = bodyTracking
        ),
        bodySmall = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = smallBodyWeight,
            fontSize = (13.5f * scale).sp,
            lineHeight = (19 * scale + extraLine).sp,
            letterSpacing = bodyTracking
        ),
        labelLarge = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = headingWeight,
            fontSize = (15 * scale).sp,
            lineHeight = (20 * scale + extraLine).sp,
            letterSpacing = labelTracking
        ),
        labelMedium = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = headingWeight,
            fontSize = (13.5f * scale).sp,
            lineHeight = (18 * scale + extraLine).sp,
            letterSpacing = labelTracking
        ),
        labelSmall = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = headingWeight,
            fontSize = (12 * scale).sp,
            lineHeight = (16 * scale + extraLine).sp,
            letterSpacing = labelTracking
        )
    )
}
