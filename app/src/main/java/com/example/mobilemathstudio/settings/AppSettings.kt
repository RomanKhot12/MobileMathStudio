package com.example.mobilemathstudio.settings

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.mobilemathstudio.performance.PerformanceMode
import com.example.mobilemathstudio.ui.theme.WindowsAccentBlue

enum class AppLanguage { System, English, Russian }

fun AppLanguage.localeTag(): String? = when (this) {
    AppLanguage.System -> null
    AppLanguage.English -> "en"
    AppLanguage.Russian -> "ru"
}

enum class ThemeMode { System, Light, Dark }

/** Visual preset. Liquid Glass is the default and stays independent of Pixel. */
enum class DesignStyle { LiquidGlass, GooglePixel }

/**
 * Pixel color recipes. [System] reads wallpaper dynamic color (Android 12+).
 * The others are static Material You variants: Tonal Spot blue, Expressive,
 * a mint tonal palette, and a warm neutral.
 */
enum class PixelPalette { System, TonalBlue, Expressive, SageMint, WarmSand }

/** Number field for the CAS. Real is the default and must stay the real-only engine. */
enum class NumberDomain { Real, Complex }

enum class HistoryRetention {
    OneHour,
    OneDay,
    TwoDays,
    ThreeDays,
    SevenDays,
    OneWeek,
}

enum class HistoryMode {
    Auto,
    Manual,
    Disabled,
}

@Immutable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val accentColor: Color = WindowsAccentBlue,
    val language: AppLanguage = AppLanguage.System,
    val performanceMode: PerformanceMode = PerformanceMode.Auto,
    val historyRetention: HistoryRetention = HistoryRetention.TwoDays,
    val historyMode: HistoryMode = HistoryMode.Auto,
    val answerLayout: AnswerLayout = AnswerLayout.Column,
    /** Multiline unions are the default so long set answers stay readable in PDF. */
    val setLayout: SetLayout = SetLayout.Multiline,
    /** Digits after the decimal shown by the ≈ toggle. */
    val decimalPlaces: Int = DecimalDisplay.DEFAULT_PLACES,
    /** Master switch for GPU Liquid Glass shaders & hardware backdrop blur over M3 Expressive. */
    val liquidGlassEnabled: Boolean = true,
    /** User-adjustable Liquid Glass backdrop blur radius in dp (`0.0..12.0`, default `2.0`). */
    val liquidGlassBlurDp: Float = com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.DEFAULT_BLUR_RADIUS_DP,
    /** User-adjustable Liquid Glass rim mirror strength (`0.0..1.0`, default `0.77`). */
    val liquidGlassMirrorStrength: Float = com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.DEFAULT_MIRROR_STRENGTH,
    val designStyle: DesignStyle = DesignStyle.GooglePixel,
    val pixelPalette: PixelPalette = PixelPalette.System,
    /** ℝ by default. ℂ is a separate engine branch and never changes the real solver. */
    val numberDomain: NumberDomain = NumberDomain.Real,
    /** Previous/next layout buttons beside the keyboard hide arrow. */
    val showKeyboardPageKeys: Boolean = true,
    /** Opt-in MathCAD worksheet mode (:= / ≡ definitions, units, vectors/matrices, notes). */
    val experimentalMathCad: Boolean = false,
    /** Snap-to-grid alignment for blocks on the worksheet (configured in Settings). */
    val mathCadSnapGrid: Boolean = false,
)
