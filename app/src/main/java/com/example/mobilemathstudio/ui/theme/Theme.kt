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
val LocalDesignStyle = staticCompositionLocalOf { DesignStyle.LiquidGlass }

/** How multi-variable answers are printed wherever a result is shown. */
val LocalAnswerLayout = staticCompositionLocalOf { AnswerLayout.Column }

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
    accentColor: Color = WindowsAccentBlue,
    performance: PerformanceSnapshot = PerformanceSnapshot(),
    answerLayout: AnswerLayout = AnswerLayout.Column,
    decimalPlaces: Int = DecimalDisplay.DEFAULT_PLACES,
    language: AppLanguage = AppLanguage.System,
    liquidGlassEnabled: Boolean = true,
    designStyle: DesignStyle = DesignStyle.LiquidGlass,
    pixelPalette: PixelPalette = PixelPalette.System,
    content: @Composable () -> Unit,
) {
    if (designStyle == DesignStyle.GooglePixel) {
        PixelTheme(
            themeMode = themeMode,
            performance = performance,
            answerLayout = answerLayout,
            decimalPlaces = decimalPlaces,
            language = language,
            pixelPalette = pixelPalette,
            content = content,
        )
        return
    }
    val darkTheme = resolveDarkTheme(themeMode)
    val colorScheme = if (darkTheme) darkScheme(accentColor) else lightScheme(accentColor)
    val effectiveGlassQuality = if (liquidGlassEnabled) performance.glassQuality else GlassQuality.Scrim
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
        LocalAccentColor provides accentColor,
        LocalAnimationsEnabled provides performance.animationsEnabled,
        LocalAnswerLayout provides answerLayout,
        LocalDecimalPlaces provides DecimalDisplay.clamp(decimalPlaces),
        LocalGlassQuality provides effectiveGlassQuality,
        LocalLiquidGlassEnabled provides liquidGlassEnabled,
        LocalDesignStyle provides DesignStyle.LiquidGlass,
        LocalIsDarkTheme provides darkTheme,
    ) {
        key(language) {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = Typography,
                content = content,
            )
        }
    }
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
 * Shaders stay off for this composition even if the stored Liquid Glass switch is still on,
 * so returning to the standard preset restores glass exactly as it was saved.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PixelTheme(
    themeMode: ThemeMode,
    performance: PerformanceSnapshot,
    answerLayout: AnswerLayout,
    decimalPlaces: Int,
    language: AppLanguage,
    pixelPalette: PixelPalette,
    content: @Composable () -> Unit,
) {
    val darkTheme = resolveDarkTheme(themeMode)
    val context = LocalContext.current
    val pixelAnimations = true
    val colorScheme = rememberFlowingScheme(
        PixelColors.scheme(context, pixelPalette, darkTheme),
        pixelAnimations,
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
        // Pixel preset has zero GPU blur shaders, so expressive springs run cleanly at 60/120 FPS
        // and must not be silently disabled by Liquid Glass's Auto FPS downgrader.
        LocalAnimationsEnabled provides pixelAnimations,
        LocalAnswerLayout provides answerLayout,
        LocalDecimalPlaces provides DecimalDisplay.clamp(decimalPlaces),
        LocalGlassQuality provides GlassQuality.Scrim,
        LocalLiquidGlassEnabled provides false,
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
