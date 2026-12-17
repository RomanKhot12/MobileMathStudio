package com.example.mobilemathstudio.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Pixel / Material 3 Expressive type.
 *
 * Google Sans and Google Sans Flex are not licensed for redistribution here.
 * The system geometric sans is the legal stand-in, with Medium and SemiBold
 * for headlines and results, tighter tracking on display sizes, and tabular
 * figures (`tnum`) so digits do not jump width while a result updates.
 */
private val PixelSans = FontFamily.SansSerif
private const val TABULAR = "tnum"

val PixelTypography = Typography(
    displayLarge = pixel(57.sp, 64.sp, FontWeight.Medium, (-0.25).sp),
    displayMedium = pixel(45.sp, 52.sp, FontWeight.Medium, 0.sp),
    displaySmall = pixel(36.sp, 44.sp, FontWeight.Medium, 0.sp),
    headlineLarge = pixel(32.sp, 40.sp, FontWeight.Medium, 0.sp),
    headlineMedium = pixel(28.sp, 36.sp, FontWeight.Medium, 0.sp),
    headlineSmall = pixel(24.sp, 32.sp, FontWeight.SemiBold, 0.sp),
    titleLarge = pixel(22.sp, 28.sp, FontWeight.Medium, 0.sp),
    titleMedium = pixel(16.sp, 24.sp, FontWeight.SemiBold, 0.1.sp),
    titleSmall = pixel(14.sp, 20.sp, FontWeight.SemiBold, 0.1.sp),
    bodyLarge = pixel(16.sp, 24.sp, FontWeight.Normal, 0.5.sp),
    bodyMedium = pixel(14.sp, 20.sp, FontWeight.Normal, 0.25.sp),
    bodySmall = pixel(12.sp, 16.sp, FontWeight.Normal, 0.4.sp),
    labelLarge = pixel(14.sp, 20.sp, FontWeight.SemiBold, 0.1.sp),
    labelMedium = pixel(12.sp, 16.sp, FontWeight.Medium, 0.5.sp),
    labelSmall = pixel(11.sp, 16.sp, FontWeight.Medium, 0.5.sp),
)

private fun pixel(
    size: androidx.compose.ui.unit.TextUnit,
    line: androidx.compose.ui.unit.TextUnit,
    weight: FontWeight,
    tracking: androidx.compose.ui.unit.TextUnit,
) = TextStyle(
    fontFamily = PixelSans,
    fontWeight = weight,
    fontSize = size,
    lineHeight = line,
    letterSpacing = tracking,
    fontFeatureSettings = TABULAR,
)
