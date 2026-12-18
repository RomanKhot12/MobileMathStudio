package com.example.mobilemathstudio.ui.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import com.example.mobilemathstudio.ui.keyboard.KeyRole
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.mobilemathstudio.settings.PixelPalette

/**
 * Static Pixel palettes plus wallpaper dynamic color.
 *
 * Roles follow Material 3: primary / secondary / tertiary for emphasis,
 * and surfaceContainerLowest → Highest for tonal depth. Dark surfaces stay
 * graphite (#131314 family), never pure black.
 */
/** Which Material role paints a keyboard key in the Pixel preset. */
enum class PixelKeyGroup { Digit, Operator, Science, Confirm, Utility, Danger }

internal fun pixelKeyGroup(role: KeyRole, label: String): PixelKeyGroup {
    if (label == "=") return PixelKeyGroup.Confirm
    val singleLetter = label.codePointCount(0, label.length) == 1 &&
        Character.isLetter(label.codePointAt(0)) &&
        label !in setOf("π", "e", "i", "𝑖", "𝑥", "𝑦", "Σ")
    return when {
        role == KeyRole.Danger -> PixelKeyGroup.Danger
        role == KeyRole.Confirm || role == KeyRole.Primary -> PixelKeyGroup.Confirm
        singleLetter || role == KeyRole.Digit -> PixelKeyGroup.Digit
        role == KeyRole.Utility -> PixelKeyGroup.Utility
        role == KeyRole.Template || role == KeyRole.Function -> PixelKeyGroup.Science
        role == KeyRole.Operator -> PixelKeyGroup.Operator
        else -> PixelKeyGroup.Digit
    }
}

fun pixelKeyFill(group: PixelKeyGroup, scheme: ColorScheme): Color = when (group) {
    PixelKeyGroup.Digit -> scheme.surfaceContainerHighest
    PixelKeyGroup.Operator -> scheme.secondaryContainer
    PixelKeyGroup.Science -> scheme.secondaryContainer
    PixelKeyGroup.Confirm -> scheme.primary
    PixelKeyGroup.Utility -> scheme.tertiaryContainer
    PixelKeyGroup.Danger -> scheme.errorContainer
}

fun pixelGraphPalette(scheme: ColorScheme): List<Color> = listOf(
    scheme.primary,
    scheme.tertiary,
    scheme.secondary,
    scheme.error,
    lerp(scheme.primary, scheme.tertiary, 0.45f),
    lerp(scheme.secondary, scheme.primary, 0.4f),
)

/** Grid, axes and plot fill for the Pixel graph canvas. */
data class PixelGraphChrome(
    val background: Color,
    val minorGrid: Color,
    val majorGrid: Color,
    val axis: Color,
    val label: Color,
)

fun pixelGraphChrome(scheme: ColorScheme, dark: Boolean): PixelGraphChrome {
    val grid = scheme.outlineVariant
    return PixelGraphChrome(
        background = PixelColors.insetFill(scheme.primary, dark),
        minorGrid = grid.copy(alpha = if (dark) 0.32f else 0.40f),
        majorGrid = grid.copy(alpha = if (dark) 0.55f else 0.62f),
        axis = scheme.onSurfaceVariant,
        label = scheme.onSurfaceVariant,
    )
}

fun pixelKeyInk(group: PixelKeyGroup, scheme: ColorScheme): Color = when (group) {
    PixelKeyGroup.Digit -> scheme.onSurface
    PixelKeyGroup.Operator -> scheme.onSecondaryContainer
    PixelKeyGroup.Science -> scheme.onSecondaryContainer
    PixelKeyGroup.Confirm -> scheme.onPrimary
    PixelKeyGroup.Utility -> scheme.onTertiaryContainer
    PixelKeyGroup.Danger -> scheme.onErrorContainer
}

object PixelColors {

    fun scheme(context: Context, palette: PixelPalette, dark: Boolean): ColorScheme {
        if (palette == PixelPalette.System) {
            return runCatching {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }.getOrElse { staticScheme(PixelPalette.TonalBlue, dark) }
        }
        return staticScheme(palette, dark)
    }

    fun staticScheme(palette: PixelPalette, dark: Boolean): ColorScheme {
        val seed = seed(palette)
        return if (dark) darkScheme(seed) else lightScheme(seed)
    }

    private data class Seed(
        val primary: Color,
        val onPrimary: Color,
        val primaryContainer: Color,
        val onPrimaryContainer: Color,
        val secondary: Color,
        val onSecondary: Color,
        val secondaryContainer: Color,
        val onSecondaryContainer: Color,
        val tertiary: Color,
        val onTertiary: Color,
        val tertiaryContainer: Color,
        val onTertiaryContainer: Color,
        val tint: Color,
        val hue: Float,
    )

    private fun seed(palette: PixelPalette): Seed = when (palette) {
        PixelPalette.System, PixelPalette.TonalBlue -> Seed(
            primary = Color(0xFF0B57D0),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD3E3FD),
            onPrimaryContainer = Color(0xFF041E49),
            secondary = Color(0xFF545F71),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFD8E3F8),
            onSecondaryContainer = Color(0xFF111C2B),
            tertiary = Color(0xFF6B5778),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFF3DAFF),
            onTertiaryContainer = Color(0xFF251431),
            tint = Color(0xFF0B57D0),
            hue = 217f,
        )
        PixelPalette.Expressive -> Seed(
            primary = Color(0xFFA23A72),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFD8E8),
            onPrimaryContainer = Color(0xFF3E0024),
            secondary = Color(0xFF7A4E6A),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFD8E9),
            onSecondaryContainer = Color(0xFF2E1124),
            tertiary = Color(0xFF006B5F),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFF8FF5E6),
            onTertiaryContainer = Color(0xFF00201C),
            tint = Color(0xFFA23A72),
            hue = 338f,
        )
        PixelPalette.SageMint -> Seed(
            primary = Color(0xFF0F6E56),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFA4F4DE),
            onPrimaryContainer = Color(0xFF002117),
            secondary = Color(0xFF4C635B),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFCEE9DF),
            onSecondaryContainer = Color(0xFF082019),
            tertiary = Color(0xFF3E6373),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFC2E8FB),
            onTertiaryContainer = Color(0xFF001F29),
            tint = Color(0xFF0F6E56),
            hue = 164f,
        )
        PixelPalette.WarmSand -> Seed(
            primary = Color(0xFF8B5000),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFDCBE),
            onPrimaryContainer = Color(0xFF2C1600),
            secondary = Color(0xFF745944),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFDCC2),
            onSecondaryContainer = Color(0xFF2A1707),
            tertiary = Color(0xFF5A6238),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFDEE8B2),
            onTertiaryContainer = Color(0xFF181E00),
            tint = Color(0xFF8B5000),
            hue = 36f,
        )
    }

    private fun lightScheme(seed: Seed): ColorScheme {
        val h = seed.hue
        val ink = tone(h, 0.22f, 0.18f)
        return lightColorScheme(
            primary = seed.primary,
            onPrimary = seed.onPrimary,
            primaryContainer = seed.primaryContainer,
            onPrimaryContainer = seed.onPrimaryContainer,
            secondary = seed.secondary,
            onSecondary = seed.onSecondary,
            secondaryContainer = tone(h, 0.28f, 0.90f),
            onSecondaryContainer = tone(h, 0.30f, 0.16f),
            tertiary = seed.tertiary,
            onTertiary = seed.onTertiary,
            tertiaryContainer = tone(h + 42f, 0.32f, 0.90f),
            onTertiaryContainer = tone(h + 42f, 0.34f, 0.16f),
            background = tone(h, 0.18f, 0.965f),
            onBackground = ink,
            surface = tone(h, 0.16f, 0.955f),
            onSurface = ink,
            surfaceVariant = tone(h, 0.14f, 0.90f),
            onSurfaceVariant = tone(h, 0.18f, 0.32f),
            surfaceContainerLowest = tone(h, 0.10f, 0.985f),
            surfaceContainerLow = tone(h, 0.14f, 0.94f),
            surfaceContainer = tone(h, 0.16f, 0.91f),
            surfaceContainerHigh = tone(h, 0.18f, 0.87f),
            surfaceContainerHighest = tone(h, 0.22f, 0.82f),
            outline = tone(h, 0.12f, 0.48f),
            outlineVariant = tone(h, 0.14f, 0.80f),
        )
    }

    private fun darkScheme(seed: Seed): ColorScheme {
        val h = seed.hue
        val ink = tone(h, 0.10f, 0.92f)
        return darkColorScheme(
            primary = lighten(seed.primary, 0.42f),
            onPrimary = seed.onPrimaryContainer,
            primaryContainer = seed.primary,
            onPrimaryContainer = seed.primaryContainer,
            secondary = lighten(seed.secondary, 0.45f),
            onSecondary = seed.onSecondaryContainer,
            secondaryContainer = tone(h, 0.28f, 0.28f),
            onSecondaryContainer = tone(h, 0.18f, 0.90f),
            tertiary = lighten(seed.tertiary, 0.48f),
            onTertiary = seed.onTertiaryContainer,
            tertiaryContainer = tone(h + 42f, 0.30f, 0.26f),
            onTertiaryContainer = tone(h + 42f, 0.16f, 0.90f),
            background = tone(h, 0.28f, 0.07f),
            onBackground = ink,
            surface = tone(h, 0.26f, 0.09f),
            onSurface = ink,
            surfaceVariant = tone(h, 0.18f, 0.28f),
            onSurfaceVariant = tone(h, 0.12f, 0.78f),
            surfaceContainerLowest = tone(h, 0.22f, 0.055f),
            surfaceContainerLow = tone(h, 0.24f, 0.12f),
            surfaceContainer = tone(h, 0.22f, 0.16f),
            surfaceContainerHigh = tone(h, 0.20f, 0.22f),
            surfaceContainerHighest = tone(h, 0.18f, 0.28f),
            outline = tone(h, 0.10f, 0.62f),
            outlineVariant = tone(h, 0.14f, 0.32f),
        )
    }

    /**
     * Fill inside a formula field and inside the graph plot. Darker than the
     * toolbar, and shifted off the accent: blue schemes lean green, green
     * schemes lean burgundy, the rest lean blue.
     */
    fun insetFill(primary: Color, dark: Boolean): Color {
        val shifted = backgroundHue(hueOf(primary))
        return if (dark) tone(shifted, 0.20f, 0.055f) else tone(shifted, 0.16f, 0.78f)
    }

    private fun hueOf(color: Color): Float {
        val r = color.red
        val g = color.green
        val b = color.blue
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val d = max - min
        if (d < 0.04f) return 222f
        val hue = when (max) {
            r -> ((g - b) / d) % 6f
            g -> (b - r) / d + 2f
            else -> (r - g) / d + 4f
        }
        return ((hue * 60f) % 360f + 360f) % 360f
    }

    private fun backgroundHue(accent: Float): Float = when {
        accent in 190f..260f -> 152f
        accent in 80f..175f -> 348f
        else -> 222f
    }

    /** Hue-locked tone. Chroma stays visible so surfaces are not neutral gray. */
    private fun tone(hue: Float, chroma: Float, lightness: Float): Color {
        val h = ((hue % 360f) + 360f) % 360f
        val s = chroma.coerceIn(0f, 1f)
        val l = lightness.coerceIn(0f, 1f)
        val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
        val hp = h / 60f
        val x = c * (1f - kotlin.math.abs(hp % 2f - 1f))
        val (r1, g1, b1) = when {
            hp < 1f -> Triple(c, x, 0f)
            hp < 2f -> Triple(x, c, 0f)
            hp < 3f -> Triple(0f, c, x)
            hp < 4f -> Triple(0f, x, c)
            hp < 5f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val m = l - c / 2f
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
        )
    }

    private fun tint(base: Color, accent: Color, amount: Float): Color = lerp(base, accent, amount)

    private fun lighten(color: Color, amount: Float): Color = lerp(color, Color.White, amount)

    private fun darken(color: Color, amount: Float): Color = lerp(color, Color.Black, amount)
}
