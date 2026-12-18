package com.example.mobilemathstudio.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme

/**
 * Material 3 Expressive motion, Pixel preset.
 *
 * Backed directly by official `androidx.compose.material3.MotionScheme.expressive()`
 * (`material3:1.4.0` from `composeBom = "2026.02.01"`).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object PixelMotion {
    const val SPATIAL_DAMPING = 0.8f
    const val EFFECTS_DAMPING = 1.0f

    val spatialStiffness: Float = Spring.StiffnessMediumLow
    val effectsStiffness: Float = Spring.StiffnessMedium

    val expressiveScheme: MotionScheme = MotionScheme.expressive()

    fun <T> spatial(enabled: Boolean): FiniteAnimationSpec<T> =
        if (enabled) expressiveScheme.defaultSpatialSpec() else snap()

    /** Lively, clearly visible M3 Expressive spring for key morphing, presses, and chips. */
    fun <T> fastSpatial(enabled: Boolean): FiniteAnimationSpec<T> =
        if (enabled) androidx.compose.animation.core.spring(dampingRatio = 0.65f, stiffness = 520f) else snap()

    fun <T> effects(enabled: Boolean): FiniteAnimationSpec<T> =
        if (enabled) expressiveScheme.defaultEffectsSpec() else snap()
}
