package com.example.mobilemathstudio.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Material Design 3 Expressive typography for the Google Pixel preset.
 *
 * Defines both the 15 baseline styles and all 15 `*Emphasized` styles from
 * `androidx.compose.material3.Typography` (`material3:1.5.0-alpha14`):
 * bolder emphasized headlines/titles/labels, tighter negative tracking on
 * display scales, and tabular figures (`tnum`) so numeric outputs never jitter.
 */
private val PixelSans = FontFamily.SansSerif
private const val TABULAR = "tnum"

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val PixelTypography = Typography(
    displayLarge = pixel(57.sp, 64.sp, FontWeight.Medium, (-0.25).sp),
    displayMedium = pixel(45.sp, 52.sp, FontWeight.Medium, (-0.15).sp),
    displaySmall = pixel(36.sp, 44.sp, FontWeight.Medium, 0.sp),
    headlineLarge = pixel(32.sp, 40.sp, FontWeight.Medium, (-0.1).sp),
    headlineMedium = pixel(28.sp, 36.sp, FontWeight.Medium, 0.sp),
    headlineSmall = pixel(24.sp, 32.sp, FontWeight.SemiBold, 0.sp),
    titleLarge = pixel(22.sp, 28.sp, FontWeight.Medium, 0.sp),
    titleMedium = pixel(16.sp, 24.sp, FontWeight.SemiBold, 0.1.sp),
    titleSmall = pixel(14.sp, 20.sp, FontWeight.SemiBold, 0.1.sp),
    bodyLarge = pixel(16.sp, 24.sp, FontWeight.Normal, 0.25.sp),
    bodyMedium = pixel(14.sp, 20.sp, FontWeight.Normal, 0.2.sp),
    bodySmall = pixel(12.sp, 16.sp, FontWeight.Normal, 0.35.sp),
    labelLarge = pixel(14.sp, 20.sp, FontWeight.SemiBold, 0.1.sp),
    labelMedium = pixel(12.sp, 16.sp, FontWeight.Medium, 0.4.sp),
    labelSmall = pixel(11.sp, 16.sp, FontWeight.Medium, 0.4.sp),
    // Material 3 Expressive emphasized scale
    displayLargeEmphasized = pixel(57.sp, 64.sp, FontWeight.Bold, (-0.35).sp),
    displayMediumEmphasized = pixel(45.sp, 52.sp, FontWeight.Bold, (-0.25).sp),
    displaySmallEmphasized = pixel(36.sp, 44.sp, FontWeight.Bold, (-0.15).sp),
    headlineLargeEmphasized = pixel(32.sp, 40.sp, FontWeight.Bold, (-0.15).sp),
    headlineMediumEmphasized = pixel(28.sp, 36.sp, FontWeight.Bold, (-0.1).sp),
    headlineSmallEmphasized = pixel(24.sp, 32.sp, FontWeight.Bold, (-0.05).sp),
    titleLargeEmphasized = pixel(22.sp, 28.sp, FontWeight.Bold, 0.sp),
    titleMediumEmphasized = pixel(16.sp, 24.sp, FontWeight.Bold, 0.05.sp),
    titleSmallEmphasized = pixel(14.sp, 20.sp, FontWeight.Bold, 0.05.sp),
    bodyLargeEmphasized = pixel(16.sp, 24.sp, FontWeight.Medium, 0.2.sp),
    bodyMediumEmphasized = pixel(14.sp, 20.sp, FontWeight.Medium, 0.15.sp),
    bodySmallEmphasized = pixel(12.sp, 16.sp, FontWeight.Medium, 0.3.sp),
    labelLargeEmphasized = pixel(14.sp, 20.sp, FontWeight.Bold, 0.05.sp),
    labelMediumEmphasized = pixel(12.sp, 16.sp, FontWeight.Bold, 0.3.sp),
    labelSmallEmphasized = pixel(11.sp, 16.sp, FontWeight.Bold, 0.3.sp),
)

private fun pixel(
    size: TextUnit,
    line: TextUnit,
    weight: FontWeight,
    tracking: TextUnit,
) = TextStyle(
    fontFamily = PixelSans,
    fontWeight = weight,
    fontSize = size,
    lineHeight = line,
    letterSpacing = tracking,
    fontFeatureSettings = TABULAR,
)
