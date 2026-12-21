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
 * Virtual SDF bleed distances (in dp) extending the optical rectangle past screen edges so
 * rim highlight, bevel refraction, chromatic dispersion, and mirror fold are rendered strictly
 * along open visible edges (e.g., RIGHT edge only for Drawer, TOP edge only for Keyboard).
 */
@Immutable
data class GlassEdgeBleed(
    val leftDp: Float = 0f,
    val topDp: Float = 0f,
    val rightDp: Float = 0f,
    val bottomDp: Float = 0f,
) {
    val hasBleed: Boolean get() = leftDp > 0f || topDp > 0f || rightDp > 0f || bottomDp > 0f

    companion object {
        val None = GlassEdgeBleed()
        /** Drawer bleeds off-screen on left, top & bottom — optical rim strictly along RIGHT edge. */
        val DrawerRightOnly = GlassEdgeBleed(leftDp = 120f, topDp = 120f, rightDp = 0f, bottomDp = 120f)
        /** Keyboard bleeds off-screen on left, right & bottom — optical rim strictly along TOP edge. */
        val KeyboardTopOnly = GlassEdgeBleed(leftDp = 120f, topDp = 0f, rightDp = 120f, bottomDp = 120f)
    }
}

/**
 * Complete set of 17 physically grounded Liquid Glass optical parameters calibrated for v0.1.12.1.
 *
 * Note on [dispersion]: the reference slider spans `0.0..0.15`, displayed as `0%..100%`
 * via `(dispersion / 0.15f * 100f)`. Thus `59%` dispersion equals `0.59f * 0.15f = 0.0885f`.
 */
@Immutable
data class LiquidGlassParams(
    // 1. Blur & rim clarity — calibrated v0.1.12.1 defaults (Blur 2.0 dp, Edge Clarity 0%)
    val blurRadiusDp: Float = 2.0f,
    val rimCrispness: Float = 0.0f,

    // 2. Peripheral Snell refraction & RGB chromatic dispersion
    val refractionStrength: Float = 0.28f,
    val bevelWidthDp: Float = 4.0f,
    val ior: Float = 1.01f,
    val dispersion: Float = 0.0885f,

    // 3. Symmetrical mirror reflection across rim axis (Mirror 77%, Axis Depth 9.3 dp)
    val mirrorStrength: Float = 0.77f,
    val mirrorAxisDp: Float = 9.3f,
    val showMirrorAxisOverlay: Boolean = false,

    // 4. Directional cut lighting (118°), full edge highlight & shadow, thin 0.60 dp rim, 45% Fresnel
    val lightAngleDeg: Float = 118f,
    val highlightIntensity: Float = 1.0f,
    val highlightWidthDp: Float = 0.60f,
    val shadowIntensity: Float = 1.0f,
    val fresnelIntensity: Float = 0.45f,

    // 5. Glass material tone & geometry (Tint 18%, Saturation 160%, Pill)
    val tintAlpha: Float = 0.18f,
    val saturationBoost: Float = 1.60f,
    val darkGlass: Boolean = false,
    val cornerRadiusDp: Float = 28f,
    val shapeKind: GlassShapeKind = GlassShapeKind.PILL,
    /** Optional Material 3 surface/palette tint so Mint, Blue, Warm Sand & Dynamic Color stay vibrant under glass. */
    val customTintColor: Color? = null,
    /** Optional virtual SDF bleed off screen edges so rim renders only on open sides. */
    val edgeBleed: GlassEdgeBleed = GlassEdgeBleed.None,
) {
    /**
     * Normalized 2D screen-space unit vector pointing TOWARD the light source.
     * 0° = right (+x), 90° = top (-y), 118° = upper-left (-0.469, -0.883).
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
        edgeBleed = GlassEdgeBleed(
            leftDp = edgeBleed.leftDp.coerceIn(0f, 240f),
            topDp = edgeBleed.topDp.coerceIn(0f, 240f),
            rightDp = edgeBleed.rightDp.coerceIn(0f, 240f),
            bottomDp = edgeBleed.bottomDp.coerceIn(0f, 240f),
        ),
    )
}

/**
 * Exact v0.1.12.1 calibrated Liquid Glass presets:
 * - Blur 2.0 dp (user slider 0..12 dp), Edge Clarity 0%, Refraction 28%, Bevel 4 dp,
 *   IOR 1.01, Dispersion 59% (0.0885), Mirror 77% (user slider 0..100%), Axis Depth 9.3 dp,
 *   Debug Axis OFF, Light 118°, Edge Highlight 100%, Rim Thickness 0.60 dp,
 *   Backside Shadow 100%, Fresnel 45%, Glass Tint 18%, Backdrop Saturation 160%.
 * - Seamless edge-bleed presets for Drawer (rim RIGHT only) and Keyboard (rim TOP only).
 */
object LiquidGlassPresets {
    /** Upper bound of the reference dispersion slider (`0%..100%` maps to `0f..0.15f`). */
    const val DISPERSION_MAX: Float = 0.15f

    /** Default Gaussian blur radius (dp) — user adjustable from 0.0 dp to 12.0 dp. */
    const val DEFAULT_BLUR_RADIUS_DP: Float = 2.0f
    const val MIN_BLUR_RADIUS_DP: Float = 0.0f
    const val MAX_BLUR_RADIUS_DP: Float = 12.0f

    /** Shared blur alias kept in sync with [DEFAULT_BLUR_RADIUS_DP]. */
    const val SHARED_BLUR_RADIUS_DP: Float = DEFAULT_BLUR_RADIUS_DP

    /** Default mirror reflection strength (77%) — user adjustable from 0% to 100%. */
    const val DEFAULT_MIRROR_STRENGTH: Float = 0.77f

    /** 59% on the reference dispersion scale (`0.59 * 0.15 = 0.0885`) for crisp RGB prism rim. */
    const val CALIBRATED_DISPERSION: Float = 0.59f * DISPERSION_MAX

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

    /** Floating top bar (`FloatingTopBar`) — exact 17-parameter v0.1.12.1 optical spec. */
    fun floatingTopBar(
        dark: Boolean = true,
        tintColor: Color? = null,
        blurRadiusDp: Float = DEFAULT_BLUR_RADIUS_DP,
        mirrorStrength: Float = DEFAULT_MIRROR_STRENGTH,
    ): LiquidGlassParams = LiquidGlassParams(
        blurRadiusDp = blurRadiusDp.coerceIn(MIN_BLUR_RADIUS_DP, MAX_BLUR_RADIUS_DP),
        rimCrispness = 0.0f,
        refractionStrength = 0.28f,
        bevelWidthDp = 4.0f,
        ior = 1.01f,
        dispersion = CALIBRATED_DISPERSION,
        mirrorStrength = mirrorStrength.coerceIn(0f, 1f),
        mirrorAxisDp = 9.3f,
        showMirrorAxisOverlay = false,
        lightAngleDeg = 118f,
        highlightIntensity = 1.0f,
        highlightWidthDp = 0.60f,
        shadowIntensity = 1.0f,
        fresnelIntensity = 0.45f,
        tintAlpha = 0.18f,
        saturationBoost = 1.60f,
        darkGlass = dark,
        cornerRadiusDp = 30f,
        shapeKind = GlassShapeKind.PILL,
        customTintColor = tintColor,
        edgeBleed = GlassEdgeBleed.None,
    )

    /** Settings Navigation Drawer — edge-to-edge glass bleeding off left/top/bottom; rim strictly on RIGHT. */
    fun drawerPanel(
        dark: Boolean,
        tintColor: Color? = null,
        blurRadiusDp: Float = DEFAULT_BLUR_RADIUS_DP,
        mirrorStrength: Float = DEFAULT_MIRROR_STRENGTH,
    ): LiquidGlassParams = floatingTopBar(
        dark = dark,
        tintColor = tintColor,
        blurRadiusDp = blurRadiusDp,
        mirrorStrength = mirrorStrength,
    ).copy(
        cornerRadiusDp = 28f,
        shapeKind = GlassShapeKind.ROUNDED_CARD,
        edgeBleed = GlassEdgeBleed.DrawerRightOnly,
    )

    /** Unified single-surface keyboard dock — edge-to-edge bleeding off left/right/bottom; rim strictly on TOP. */
    fun keyboardDock(
        dark: Boolean,
        tintColor: Color? = null,
        blurRadiusDp: Float = DEFAULT_BLUR_RADIUS_DP,
        mirrorStrength: Float = DEFAULT_MIRROR_STRENGTH,
    ): LiquidGlassParams = floatingTopBar(
        dark = dark,
        tintColor = tintColor,
        blurRadiusDp = blurRadiusDp,
        mirrorStrength = mirrorStrength,
    ).copy(
        cornerRadiusDp = 28f,
        shapeKind = GlassShapeKind.ROUNDED_CARD,
        edgeBleed = GlassEdgeBleed.KeyboardTopOnly,
    )

    /** Compact floating pills: MathCAD `Note / Vars` ribbon, context menus, selection bars. */
    fun floatingPill(
        dark: Boolean,
        tintColor: Color? = null,
        blurRadiusDp: Float = DEFAULT_BLUR_RADIUS_DP,
        mirrorStrength: Float = DEFAULT_MIRROR_STRENGTH,
    ): LiquidGlassParams = floatingTopBar(
        dark = dark,
        tintColor = tintColor,
        blurRadiusDp = blurRadiusDp,
        mirrorStrength = mirrorStrength,
    ).copy(
        cornerRadiusDp = 24f,
        shapeKind = GlassShapeKind.PILL,
    )

    /** Retained key optical preset aligned with the v0.1.12.1 calibrated defaults. */
    fun keyboardKey(dark: Boolean, tintColor: Color? = null): LiquidGlassParams = floatingTopBar(dark, tintColor).copy(
        highlightWidthDp = 0.60f,
        highlightIntensity = 0.65f,
        darkGlass = dark,
        cornerRadiusDp = 14f,
        shapeKind = GlassShapeKind.ROUNDED_CARD,
    )
}
