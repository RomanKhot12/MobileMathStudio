package com.example.mobilemathstudio.ui.theme

import android.app.Activity
import android.content.res.Configuration
import android.os.LocaleList
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.mobilemathstudio.performance.GlassQuality
import com.example.mobilemathstudio.performance.LocalGlassQuality
import com.example.mobilemathstudio.performance.PerformanceSnapshot
import com.example.mobilemathstudio.settings.AnswerLayout
import com.example.mobilemathstudio.settings.AppLanguage
import com.example.mobilemathstudio.settings.DecimalDisplay
import com.example.mobilemathstudio.settings.DesignStyle
import com.example.mobilemathstudio.settings.PixelPalette
import com.example.mobilemathstudio.settings.ThemeMode
import com.example.mobilemathstudio.settings.localeTag
import java.util.Locale

val LocalAccentColor = staticCompositionLocalOf { WindowsAccentBlue }
val LocalAnimationsEnabled = staticCompositionLocalOf { true }
val LocalIsDarkTheme = staticCompositionLocalOf { true }
val LocalLiquidGlassEnabled = staticCompositionLocalOf { true }
/** Dynamic (non-static) locals so dragging Blur/Mirror sliders recomposes ONLY glass surfaces, never the canvas! */
val LocalLiquidGlassBlurDp = compositionLocalOf {
    com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.DEFAULT_BLUR_RADIUS_DP
}
val LocalLiquidGlassMirrorStrength = compositionLocalOf {
    com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.DEFAULT_MIRROR_STRENGTH
}
/** Shared live canvas backdrop for any floating M3 Expressive Liquid Glass surface (top bar, drawer, dock, pills). */
val LocalLiquidGlassBackdrop = staticCompositionLocalOf<com.example.mobilemathstudio.ui.glass.LiquidGlassBackdropState?> { null }
/** Unified design system is Material 3 Expressive (`GooglePixel`) everywhere since v0.1.12. */
val LocalDesignStyle = staticCompositionLocalOf { DesignStyle.GooglePixel }

/** How multi-variable answers are printed wherever a result is shown. */
val LocalAnswerLayout = staticCompositionLocalOf { AnswerLayout.Column }

/** How unions and intersections are printed on the canvas and in export. */
val LocalSetLayout = staticCompositionLocalOf { com.example.mobilemathstudio.settings.SetLayout.Multiline }

/** Digits after the decimal used by the ≈ answer toggle. */
val LocalDecimalPlaces = staticCompositionLocalOf { DecimalDisplay.DEFAULT_PLACES }

private fun darkScheme(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = accent.copy(alpha = 0.22f),
    onPrimaryContainer = Color.White,
    secondary = WinTextSecondary,
    onSecondary = WinBlack,
    background = WinBlack,
    onBackground = WinTextPrimary,
    surface = WinSurface,
    onSurface = WinTextPrimary,
    surfaceVariant = WinSurfaceElevated,
    onSurfaceVariant = WinTextSecondary,
    outline = WinBorderSubtle,
    error = WinDanger,
    onError = Color.White,
)

private fun lightScheme(accent: Color) = lightColorScheme(
    primary = accent,
    onPrimary = Color(0xFFF4F7FB),
    primaryContainer = accent.copy(alpha = 0.14f),
    onPrimaryContainer = WinLightTextPrimary,
    secondary = WinLightTextSecondary,
    onSecondary = WinLightSurface,
    background = WinLightCanvas,
    onBackground = WinLightTextPrimary,
    surface = WinLightSurface,
    onSurface = WinLightTextPrimary,
    surfaceVariant = WinLightSurfaceElevated,
    onSurfaceVariant = WinLightTextSecondary,
    surfaceContainerLowest = WinLightCardTop,
    surfaceContainerLow = WinLightSurface,
    surfaceContainer = WinLightCanvas,
    surfaceContainerHigh = WinLightKeyFunction,
    surfaceContainerHighest = WinLightSurfaceElevated,
    outline = WinLightKeyBorder,
    error = WinLightDanger,
    onError = Color(0xFFF4F7FB),
)

@Composable
fun resolveDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.Dark -> true
    ThemeMode.Light -> false
    ThemeMode.System -> isSystemInDarkTheme()
}

@Composable
fun MathCadTheme(
    themeMode: ThemeMode = ThemeMode.System,
    @Suppress("UNUSED_PARAMETER") accentColor: Color = WindowsAccentBlue,
    performance: PerformanceSnapshot = PerformanceSnapshot(),
    answerLayout: AnswerLayout = AnswerLayout.Column,
    setLayout: com.example.mobilemathstudio.settings.SetLayout = com.example.mobilemathstudio.settings.SetLayout.Multiline,
    decimalPlaces: Int = DecimalDisplay.DEFAULT_PLACES,
    language: AppLanguage = AppLanguage.System,
    liquidGlassEnabled: Boolean = true,
    liquidGlassBlurDp: Float = com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.DEFAULT_BLUR_RADIUS_DP,
    liquidGlassMirrorStrength: Float = com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.DEFAULT_MIRROR_STRENGTH,
    @Suppress("UNUSED_PARAMETER") designStyle: DesignStyle = DesignStyle.GooglePixel,
    pixelPalette: PixelPalette = PixelPalette.System,
    content: @Composable () -> Unit,
) {
    // Unified Material 3 Expressive design system (`MaterialExpressiveTheme` + `MotionScheme.expressive()`)
    // with optional AGSL Liquid Glass overlay controlled strictly by `liquidGlassEnabled`.
    PixelTheme(
        themeMode = themeMode,
        performance = performance,
        answerLayout = answerLayout,
        setLayout = setLayout,
        decimalPlaces = decimalPlaces,
        language = language,
        liquidGlassEnabled = liquidGlassEnabled,
        liquidGlassBlurDp = liquidGlassBlurDp,
        liquidGlassMirrorStrength = liquidGlassMirrorStrength,
        pixelPalette = pixelPalette,
        content = content,
    )
}

private val PixelExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * Official Material 3 Expressive theme (`MaterialExpressiveTheme` + `MotionScheme.expressive()`).
 * When [liquidGlassEnabled] is true, floating surfaces overlay theme-tinted AGSL Liquid Glass
 * while preserving 100% of M3 Expressive shapes, palette colors, and expressive spring physics.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PixelTheme(
    themeMode: ThemeMode,
    performance: PerformanceSnapshot,
    answerLayout: AnswerLayout,
    setLayout: com.example.mobilemathstudio.settings.SetLayout,
    decimalPlaces: Int,
    language: AppLanguage,
    liquidGlassEnabled: Boolean,
    liquidGlassBlurDp: Float,
    liquidGlassMirrorStrength: Float,
    pixelPalette: PixelPalette,
    content: @Composable () -> Unit,
) {
    val darkTheme = resolveDarkTheme(themeMode)
    val context = LocalContext.current
    val animations = if (liquidGlassEnabled) performance.animationsEnabled else true
    val effectiveGlassQuality = if (liquidGlassEnabled) performance.glassQuality else GlassQuality.Scrim
    val colorScheme = rememberFlowingScheme(
        PixelColors.scheme(context, pixelPalette, darkTheme),
        animations,
    )
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    val localizedContext = rememberLocalizedContext(language)
    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration,
        LocalResources provides localizedContext.resources,
        LocalAccentColor provides colorScheme.primary,
        LocalAnimationsEnabled provides animations,
        LocalAnswerLayout provides answerLayout,
        LocalSetLayout provides setLayout,
        LocalDecimalPlaces provides DecimalDisplay.clamp(decimalPlaces),
        LocalGlassQuality provides effectiveGlassQuality,
        LocalLiquidGlassEnabled provides liquidGlassEnabled,
        LocalLiquidGlassBlurDp provides liquidGlassBlurDp,
        LocalLiquidGlassMirrorStrength provides liquidGlassMirrorStrength,
        LocalDesignStyle provides DesignStyle.GooglePixel,
        LocalIsDarkTheme provides darkTheme,
    ) {
        key(language, pixelPalette, darkTheme) {
            MaterialExpressiveTheme(
                colorScheme = colorScheme,
                motionScheme = PixelMotion.expressiveScheme,
                shapes = PixelExpressiveShapes,
                typography = PixelTypography,
                content = content,
            )
        }
    }
}

@Composable
private fun rememberFlowingScheme(
    target: androidx.compose.material3.ColorScheme,
    enabled: Boolean,
): androidx.compose.material3.ColorScheme {
    return target.copy(
        primary = flow(target.primary, enabled, "primary"),
        primaryContainer = flow(target.primaryContainer, enabled, "primaryContainer"),
        secondary = flow(target.secondary, enabled, "secondary"),
        secondaryContainer = flow(target.secondaryContainer, enabled, "secondaryContainer"),
        tertiary = flow(target.tertiary, enabled, "tertiary"),
        tertiaryContainer = flow(target.tertiaryContainer, enabled, "tertiaryContainer"),
        background = flow(target.background, enabled, "background"),
        surface = flow(target.surface, enabled, "surface"),
        surfaceContainerLowest = flow(target.surfaceContainerLowest, enabled, "lowest"),
        surfaceContainerLow = flow(target.surfaceContainerLow, enabled, "low"),
        surfaceContainer = flow(target.surfaceContainer, enabled, "container"),
        surfaceContainerHigh = flow(target.surfaceContainerHigh, enabled, "high"),
        surfaceContainerHighest = flow(target.surfaceContainerHighest, enabled, "highest"),
        onSurface = flow(target.onSurface, enabled, "onSurface"),
    )
}

@Composable
private fun flow(color: Color, enabled: Boolean, label: String): Color {
    val animated by animateColorAsState(
        targetValue = color,
        animationSpec = PixelMotion.effects(enabled),
        label = label,
    )
    return animated
}

@Composable
private fun rememberLocalizedContext(language: AppLanguage): android.content.Context {
    val base = LocalContext.current
    val systemConfig = LocalConfiguration.current
    return remember(language, systemConfig) {
        val tag = language.localeTag() ?: return@remember base
        val locale = Locale.forLanguageTag(tag)
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocales(LocaleList(locale))
        base.createConfigurationContext(cfg)
    }
}

/** @deprecated Prefer [MathCadTheme]. Kept so old previews don't break. */
@Composable
fun MobileMathStudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    MathCadTheme(
        themeMode = if (darkTheme) ThemeMode.Dark else ThemeMode.Light,
        content = content,
    )
}
