package com.example.mobilemathstudio.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.mobilemathstudio.settings.APP_VERSION_NAME
import com.example.mobilemathstudio.settings.AppSettings
import com.example.mobilemathstudio.settings.DesignStyle
import com.example.mobilemathstudio.settings.PixelPalette
import com.example.mobilemathstudio.ui.keyboard.KeyRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelThemeTest {

    @Test
    fun versionIs01121AndUnifiedExpressiveWithLiquidGlassStaysTheDefault() {
        assertEquals("0.1.12.1", APP_VERSION_NAME)
        val fresh = AppSettings()
        assertEquals(DesignStyle.GooglePixel, fresh.designStyle)
        assertEquals(PixelPalette.System, fresh.pixelPalette)
        assertTrue(fresh.liquidGlassEnabled)
        assertEquals(2.0f, fresh.liquidGlassBlurDp, 1e-4f)
        assertEquals(0.77f, fresh.liquidGlassMirrorStrength, 1e-4f)
    }

    @Test
    fun togglingLiquidGlassPreservesPaletteSelection() {
        val withGlass = AppSettings(
            pixelPalette = PixelPalette.SageMint,
            liquidGlassEnabled = true,
        )
        assertEquals(PixelPalette.SageMint, withGlass.pixelPalette)
        assertTrue(withGlass.liquidGlassEnabled)
        val flat = withGlass.copy(liquidGlassEnabled = false)
        assertEquals(PixelPalette.SageMint, flat.pixelPalette)
        assertEquals(false, flat.liquidGlassEnabled)
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
    @Test
    fun pixelSpringsMatchExpressiveSpatialAndEffects() {
        assertEquals(0.8f, PixelMotion.SPATIAL_DAMPING)
        assertEquals(1.0f, PixelMotion.EFFECTS_DAMPING)
        assertTrue(PixelMotion.spatialStiffness < PixelMotion.effectsStiffness)
        assertTrue(PixelMotion.spatial<Float>(enabled = true) != PixelMotion.spatial<Float>(enabled = false))
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
    @Test
    fun pixelTypeUsesTabularFiguresAndTighterDisplayTracking() {
        val display = PixelTypography.displayLarge
        val body = PixelTypography.bodyLarge
        assertEquals("tnum", display.fontFeatureSettings)
        assertEquals("tnum", PixelTypography.labelLarge.fontFeatureSettings)
        assertTrue(display.letterSpacing.value < 0f)
        assertTrue(display.fontWeight!!.weight > body.fontWeight!!.weight)
        // M3 Expressive emphasized scale carries bolder weight than baseline
        assertTrue(PixelTypography.headlineSmallEmphasized.fontWeight!!.weight > PixelTypography.headlineSmall.fontWeight!!.weight)
        assertTrue(PixelTypography.titleLargeEmphasized.fontWeight!!.weight > PixelTypography.titleLarge.fontWeight!!.weight)
        assertTrue(PixelTypography.labelLargeEmphasized.fontWeight!!.weight > PixelTypography.labelLarge.fontWeight!!.weight)
    }

    @Test
    fun darkPixelSurfacesAreGraphiteAndStepped() {
        PixelPalette.entries.filter { it != PixelPalette.System }.forEach { palette ->
            val dark = PixelColors.staticScheme(palette, dark = true)
            assertTrue(dark.surface.luminance() > 0.003f)
            assertTrue(dark.surface.luminance() < 0.2f)
            assertNotEquals(Color.Black, dark.surface)
            assertTrue(dark.surfaceContainerLowest.luminance() <= dark.surface.luminance() + 0.02f)
            assertTrue(dark.surface.luminance() <= dark.surfaceContainerHigh.luminance() + 0.01f)
            assertTrue(dark.surfaceContainerHigh.luminance() <= dark.surfaceContainerHighest.luminance() + 0.01f)
        }
    }

    @Test
    fun pixelKeyGroupsUseDistinctMaterialRoles() {
        val scheme = PixelColors.staticScheme(PixelPalette.TonalBlue, dark = false)
        val digit = pixelKeyFill(pixelKeyGroup(KeyRole.Digit, "7"), scheme)
        val letter = pixelKeyFill(pixelKeyGroup(KeyRole.Function, "a"), scheme)
        val operator = pixelKeyFill(pixelKeyGroup(KeyRole.Operator, "+"), scheme)
        val science = pixelKeyFill(pixelKeyGroup(KeyRole.Function, "sin"), scheme)
        val utility = pixelKeyFill(pixelKeyGroup(KeyRole.Utility, "AC"), scheme)
        val equalsKey = pixelKeyFill(pixelKeyGroup(KeyRole.Operator, "="), scheme)
        val confirm = pixelKeyFill(pixelKeyGroup(KeyRole.Confirm, "✓"), scheme)
        assertEquals(scheme.surfaceContainerHighest, digit)
        assertEquals(scheme.surfaceContainerHighest, letter)
        assertEquals(scheme.secondaryContainer, operator)
        assertEquals(scheme.secondaryContainer, science)
        assertEquals(scheme.tertiaryContainer, utility)
        assertEquals(scheme.primary, equalsKey)
        assertEquals(scheme.primary, confirm)
        assertNotEquals(digit, operator)
        assertNotEquals(operator, utility)
        assertNotEquals(utility, confirm)
        assertEquals(scheme.onPrimary, pixelKeyInk(PixelKeyGroup.Confirm, scheme))
        assertEquals(scheme.onTertiaryContainer, pixelKeyInk(PixelKeyGroup.Utility, scheme))
    }

    @Test
    fun pixelGraphChromeFollowsTheActiveScheme() {
        val light = PixelColors.staticScheme(PixelPalette.SageMint, dark = false)
        val lightChrome = pixelGraphChrome(light, dark = false)
        assertEquals(PixelColors.insetFill(light.primary, dark = false), lightChrome.background)
        assertEquals(light.onSurfaceVariant, lightChrome.axis)
        assertTrue(lightChrome.background.luminance() < light.surface.luminance())

        val dark = PixelColors.staticScheme(PixelPalette.SageMint, dark = true)
        val darkChrome = pixelGraphChrome(dark, dark = true)
        assertEquals(PixelColors.insetFill(dark.primary, dark = true), darkChrome.background)
        assertTrue(darkChrome.background.luminance() < lightChrome.background.luminance())

        val series = pixelGraphPalette(light)
        assertEquals(light.primary, series[0])
        assertEquals(light.tertiary, series[1])
        assertEquals(light.secondary, series[2])
        assertTrue(series.distinct().size >= 4)
    }

    @Test
    fun insetFillsLeanAwayFromTheAccentAndStayDarkerThanTheCanvas() {
        val sage = PixelColors.staticScheme(PixelPalette.SageMint, dark = true)
        val sageInset = PixelColors.insetFill(sage.primary, dark = true)
        assertTrue(sageInset.red > sageInset.green)
        assertTrue(sageInset.luminance() < sage.surface.luminance())

        val blue = PixelColors.staticScheme(PixelPalette.TonalBlue, dark = true)
        val blueInset = PixelColors.insetFill(blue.primary, dark = true)
        assertTrue(blueInset.green > blueInset.blue)
        assertTrue(blueInset.green > blueInset.red)

        val sand = PixelColors.staticScheme(PixelPalette.WarmSand, dark = false)
        val sandInset = PixelColors.insetFill(sand.primary, dark = false)
        assertTrue(sandInset.blue > sandInset.red)
        assertTrue(sandInset.luminance() < sand.surface.luminance())
    }
}
