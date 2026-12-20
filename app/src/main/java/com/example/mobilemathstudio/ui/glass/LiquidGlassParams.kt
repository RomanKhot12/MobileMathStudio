package com.example.mobilemathstudio.ui.glass

import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.mobilemathstudio.performance.GlassQuality
import kotlin.math.cos
import kotlin.math.sin

/**
 * Geometric shapes supported by the Liquid Glass SDF engine.
 */
enum class GlassShapeKind {
    PILL,
    ROUNDED_CARD,
    OVAL,
    CIRCLE,
}

/**
 * Resolved runtime rendering tier for physical Liquid Glass surfaces.
 *
 * Strict activation contract:
 * - [FULL_AGSL] activates ONLY when [GlassQuality.Full] (maximum quality mode) is active
 *   AND the device runs Android 13+ (API 33+) AND `RuntimeShader` compiled cleanly.
 * - [BLUR_FALLBACK] is used in [GlassQuality.Blur] (Balanced) or when API 33 AGSL is unavailable
 *   on API 31+ devices.
 * - [SCRIM_FALLBACK] is used in [GlassQuality.Scrim] (Power Saver) or on API < 31 devices.
 */
enum class PhysicalGlassTier {
    FULL_AGSL,
    BLUR_FALLBACK,
    SCRIM_FALLBACK,
}

/**
 * Deterministically resolves the rendering tier from app-level [glassQuality], Android [sdkInt],
 * and runtime shader compilation status [shaderAvailable].
 */
fun resolvePhysicalGlassTier(
    glassQuality: GlassQuality,
    sdkInt: Int = Build.VERSION.SDK_INT,
    shaderAvailable: Boolean = true,
): PhysicalGlassTier = when (glassQuality) {
    GlassQuality.Full -> when {
        sdkInt >= Build.VERSION_CODES.TIRAMISU && shaderAvailable -> PhysicalGlassTier.FULL_AGSL
        sdkInt >= Build.VERSION_CODES.S -> PhysicalGlassTier.BLUR_FALLBACK
        else -> PhysicalGlassTier.SCRIM_FALLBACK
    }
    GlassQuality.Blur -> {
        if (sdkInt >= Build.VERSION_CODES.S) PhysicalGlassTier.BLUR_FALLBACK
        else PhysicalGlassTier.SCRIM_FALLBACK
    }
    GlassQuality.Scrim -> PhysicalGlassTier.SCRIM_FALLBACK
}

/**
 * Complete set of 17 physically grounded Liquid Glass optical parameters ported from the
 * reference AGSL prototype (`liquid_glass`).
 *
 * Note on [dispersion]: the reference slider spans `0.0..0.15`, displayed as `0%..100%`
 * via `(dispersion / 0.15f * 100f)`. Thus `59%` dispersion equals `0.59f * 0.15f = 0.0885f`.
 */
@Immutable
data class LiquidGlassParams(
    // 1. Blur & rim clarity — tuned for crystal-clear background legibility (`~3.6 dp` blur, crisp rim)
    val blurRadiusDp: Float = 3.6f,
    val rimCrispness: Float = 0.88f,

    // 2. Peripheral Snell refraction & subtle RGB chromatic dispersion strictly near the outer edge
    val refractionStrength: Float = 0.48f,
    val bevelWidthDp: Float = 6.0f,
    val ior: Float = 1.58f,
    val dispersion: Float = 0.036f,

    // 3. Symmetrical mirror reflection across narrow outer rim axis
    val mirrorStrength: Float = 0.80f,
    val mirrorAxisDp: Float = 4.8f,
    val showMirrorAxisOverlay: Boolean = false,

    // 4. Directional cut lighting, opposite-side shadow, and razor-thin Fresnel hairline
    val lightAngleDeg: Float = 135f,
    val highlightIntensity: Float = 0.84f,
    val highlightWidthDp: Float = 1.20f,
    val shadowIntensity: Float = 0.36f,
    val fresnelIntensity: Float = 0.58f,

    // 5. Glass material tone & geometry (inherits active Material You theme tint when set)
    val tintAlpha: Float = 0.24f,
    val saturationBoost: Float = 1.12f,
    val darkGlass: Boolean = false,
    val cornerRadiusDp: Float = 28f,
    val shapeKind: GlassShapeKind = GlassShapeKind.PILL,
    /** Optional Material 3 surface/palette tint so Mint, Blue, Warm Sand & Dynamic Color stay vibrant under glass. */
    val customTintColor: Color? = null,
) {
    /**
     * Normalized 2D screen-space unit vector pointing TOWARD the light source.
     * 0° = right (+x), 90° = top (-y), 135° = upper-left (-0.707, -0.707).
     */
    fun lightDirectionXY(): Pair<Float, Float> {
        val rad = Math.toRadians(lightAngleDeg.toDouble())
        val lx = cos(rad).toFloat()
        val ly = -sin(rad).toFloat()
        return lx to ly
    }

    fun tintRgb(): Triple<Float, Float, Float> {
        val custom = customTintColor
        if (custom != null) {
            return Triple(custom.red, custom.green, custom.blue)
        }
        return if (darkGlass) {
            Triple(0.08f, 0.10f, 0.15f)
        } else {
            Triple(0.95f, 0.965f, 0.985f)
        }
    }

    fun tintComposeColor(): Color = customTintColor ?: if (darkGlass) {
        Color(0xFF141822)
    } else {
        Color(0xFFF3F6FA)
    }

    fun sanitized(): LiquidGlassParams = copy(
        blurRadiusDp = blurRadiusDp.coerceIn(0f, 36f),
        rimCrispness = rimCrispness.coerceIn(0f, 1f),
        refractionStrength = refractionStrength.coerceIn(0f, 1f),
        bevelWidthDp = bevelWidthDp.coerceIn(3f, 44f),
        ior = ior.coerceIn(1.01f, 2.20f),
        dispersion = dispersion.coerceIn(0f, LiquidGlassPresets.DISPERSION_MAX),
        mirrorStrength = mirrorStrength.coerceIn(0f, 1f),
        mirrorAxisDp = mirrorAxisDp.coerceIn(2f, 24f),
        lightAngleDeg = ((lightAngleDeg % 360f) + 360f) % 360f,
        highlightIntensity = highlightIntensity.coerceIn(0f, 1f),
        highlightWidthDp = highlightWidthDp.coerceIn(0.6f, 6.0f),
        shadowIntensity = shadowIntensity.coerceIn(0f, 1f),
        fresnelIntensity = fresnelIntensity.coerceIn(0f, 1f),
        tintAlpha = tintAlpha.coerceIn(0f, 0.72f),
        saturationBoost = saturationBoost.coerceIn(0.6f, 1.6f),
        cornerRadiusDp = cornerRadiusDp.coerceIn(4f, 64f),
    )
}

/**
 * Crystal-rim Liquid Glass presets calibrated against `C:\CursorProj\liquid_glass` for v0.1.12:
 * - Low blur (`3.4–3.8 dp`) so formulas, grid lines, and graphs remain gently visible behind glass.
 * - Tight peripheral bevel (`5.5–6.5 dp`) and shallow reflection axis (`4.4–5.0 dp`) so refraction
 *   and RGB prism shimmer hug the outer contour without distorting interior text or icons.
 * - Theme-aware tinting from the active Material 3 Expressive palette (Dynamic Color, Tonal Blue,
 *   Expressive, Sage Mint, Warm Sand) with high text/icon contrast in both light and dark themes.
 */
object LiquidGlassPresets {
    /** Upper bound of the reference dispersion slider (`0%..100%` maps to `0f..0.15f`). */
    const val DISPERSION_MAX: Float = 0.15f

    /** Crystal-clear shared Gaussian blur radius (dp) — reduced from 8.4dp to 3.6dp. */
    const val SHARED_BLUR_RADIUS_DP: Float = 3.6f

    /** Refined 24% RGB dispersion along the outer glass edge (`0.24 * 0.15 = 0.036`). */
    const val CALIBRATED_DISPERSION: Float = 0.24f * DISPERSION_MAX

    /** Blends the active Material 3 surface container with a gentle hint of its primary hue. */
    fun themeTint(surfaceContainer: Color, primary: Color, dark: Boolean): Color {
        val primaryWeight = if (dark) 0.10f else 0.07f
        val inv = 1f - primaryWeight
        return Color(
            red = (surfaceContainer.red * inv + primary.red * primaryWeight).coerceIn(0f, 1f),
            green = (surfaceContainer.green * inv + primary.green * primaryWeight).coerceIn(0f, 1f),
            blue = (surfaceContainer.blue * inv + primary.blue * primaryWeight).coerceIn(0f, 1f),
            alpha = 1f,
        )
    }

    /** Floating top bar (`FloatingTopBar`) — M3 Expressive capsule in crystal theme-tinted glass. */
    fun floatingTopBar(
        dark: Boolean = true,
        tintColor: Color? = null,
    ): LiquidGlassParams = LiquidGlassParams(
        blurRadiusDp = SHARED_BLUR_RADIUS_DP,
        rimCrispness = 0.88f,
        refractionStrength = 0.48f,
        bevelWidthDp = 6.0f,
        ior = 1.58f,
        dispersion = CALIBRATED_DISPERSION,
        mirrorStrength = 0.80f,
        mirrorAxisDp = 4.8f,
        showMirrorAxisOverlay = false,
        lightAngleDeg = 135f,
        highlightIntensity = if (dark) 0.82f else 0.90f,
        highlightWidthDp = 1.20f,
        shadowIntensity = if (dark) 0.36f else 0.28f,
        fresnelIntensity = if (dark) 0.56f else 0.62f,
        tintAlpha = if (dark) 0.26f else 0.44f,
        saturationBoost = 1.12f,
        darkGlass = dark,
        cornerRadiusDp = 30f,
        shapeKind = GlassShapeKind.PILL,
        customTintColor = tintColor,
    )

    /** Settings Navigation Drawer — large rounded crystal-glass sheet with sharp edge refraction. */
    fun drawerPanel(
        dark: Boolean,
        tintColor: Color? = null,
    ): LiquidGlassParams = LiquidGlassParams(
        blurRadiusDp = 3.8f,
        rimCrispness = 0.90f,
        refractionStrength = 0.46f,
        bevelWidthDp = 6.5f,
        ior = 1.56f,
        dispersion = 0.032f,
        mirrorStrength = 0.76f,
        mirrorAxisDp = 5.0f,
        showMirrorAxisOverlay = false,
        lightAngleDeg = 135f,
        highlightIntensity = if (dark) 0.78f else 0.88f,
        highlightWidthDp = 1.15f,
        shadowIntensity = if (dark) 0.34f else 0.24f,
        fresnelIntensity = if (dark) 0.54f else 0.58f,
        tintAlpha = if (dark) 0.32f else 0.52f,
        saturationBoost = 1.10f,
        darkGlass = dark,
        cornerRadiusDp = 28f,
        shapeKind = GlassShapeKind.ROUNDED_CARD,
        customTintColor = tintColor,
    )

    /** Unified single-surface keyboard dock panel (1 shader pass total for locked 60 FPS). */
    fun keyboardDock(
        dark: Boolean,
        tintColor: Color? = null,
    ): LiquidGlassParams = LiquidGlassParams(
        blurRadiusDp = 3.8f,
        rimCrispness = 0.88f,
        refractionStrength = 0.42f,
        bevelWidthDp = 6.2f,
        ior = 1.56f,
        dispersion = 0.030f,
        mirrorStrength = 0.70f,
        mirrorAxisDp = 4.8f,
        showMirrorAxisOverlay = false,
        lightAngleDeg = 135f,
        highlightIntensity = if (dark) 0.72f else 0.84f,
        highlightWidthDp = 1.15f,
        shadowIntensity = 0.30f,
        fresnelIntensity = 0.50f,
        tintAlpha = if (dark) 0.34f else 0.50f,
        saturationBoost = 1.10f,
        darkGlass = dark,
        cornerRadiusDp = 28f,
        shapeKind = GlassShapeKind.ROUNDED_CARD,
        customTintColor = tintColor,
    )

    /** Compact floating pills: MathCAD `Note / Vars` ribbon, context menus, selection bars. */
    fun floatingPill(
        dark: Boolean,
        tintColor: Color? = null,
    ): LiquidGlassParams = LiquidGlassParams(
        blurRadiusDp = 3.4f,
        rimCrispness = 0.88f,
        refractionStrength = 0.46f,
        bevelWidthDp = 5.5f,
        ior = 1.58f,
        dispersion = CALIBRATED_DISPERSION,
        mirrorStrength = 0.78f,
        mirrorAxisDp = 4.4f,
        showMirrorAxisOverlay = false,
        lightAngleDeg = 135f,
        highlightIntensity = if (dark) 0.80f else 0.88f,
        highlightWidthDp = 1.10f,
        shadowIntensity = if (dark) 0.34f else 0.24f,
        fresnelIntensity = 0.56f,
        tintAlpha = if (dark) 0.28f else 0.48f,
        saturationBoost = 1.12f,
        darkGlass = dark,
        cornerRadiusDp = 24f,
        shapeKind = GlassShapeKind.PILL,
        customTintColor = tintColor,
    )

    /** Retained key optical preset aligned with the new crystal-rim defaults. */
    fun keyboardKey(dark: Boolean, tintColor: Color? = null): LiquidGlassParams = floatingTopBar(dark, tintColor).copy(
        highlightWidthDp = 0.94f,
        highlightIntensity = 0.51f,
        darkGlass = dark,
        cornerRadiusDp = 14f,
        shapeKind = GlassShapeKind.ROUNDED_CARD,
    )
}
