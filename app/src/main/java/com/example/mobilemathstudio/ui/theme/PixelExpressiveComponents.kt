package com.example.mobilemathstudio.ui.theme

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Reusable Google Material Design 3 Expressive component kit for the Pixel preset.
 * Strictly isolated to `DesignStyle.GooglePixel` — never touches Liquid Glass.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun pixelCookie6Shape(): Shape = MaterialShapes.Cookie6Sided.toShape()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun pixelCookie9Shape(): Shape = MaterialShapes.Cookie9Sided.toShape()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun pixelClover4Shape(): Shape = MaterialShapes.Clover4Leaf.toShape()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun pixelSunnyShape(): Shape = MaterialShapes.Sunny.toShape()

/**
 * Native Material 3 Expressive connected button group using [ToggleButton] and
 * [ButtonGroupDefaults] connected corner-morphing shapes.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> PixelConnectedButtonGroup(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val view = LocalView.current
    val colors = ToggleButtonDefaults.tonalToggleButtonColors(
        containerColor = scheme.surfaceContainerHighest,
        contentColor = scheme.onSurface,
        checkedContainerColor = scheme.primary,
        checkedContentColor = scheme.onPrimary,
    )
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, (value, label) ->
            val checked = value == selected
            val shapes = when {
                options.size == 1 -> ToggleButtonDefaults.shapes()
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = checked,
                onCheckedChange = {
                    if (!checked) {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSelect(value)
                    }
                },
                shapes = shapes,
                colors = colors,
                contentPadding = if (compact) {
                    PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                } else {
                    PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                },
                modifier = if (compact) {
                    Modifier.heightIn(min = 34.dp)
                } else {
                    Modifier.weight(1f).heightIn(min = 40.dp)
                },
            ) {
                Text(
                    text = label,
                    style = if (checked) {
                        MaterialTheme.typography.labelLargeEmphasized
                    } else {
                        MaterialTheme.typography.labelLarge
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Material 3 Expressive Switch with a crisp Rounded check icon inside the thumb when on.
 */
@Composable
fun PixelExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = scheme.onPrimary,
            checkedTrackColor = scheme.primary,
            checkedIconColor = scheme.primary,
            uncheckedThumbColor = scheme.outline,
            uncheckedTrackColor = scheme.surfaceContainerHighest,
            uncheckedBorderColor = scheme.outline,
        ),
        thumbContent = if (checked) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}

/**
 * Official Material 3 Expressive morphing polygon loading indicator.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PixelLoadingIndicator(
    color: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier,
) {
    LoadingIndicator(
        color = color,
        modifier = modifier.size(size),
    )
}

/**
 * Shape-morphing tonal icon button (Circle -> 10.dp rounded square on press) with
 * Material 3 Expressive spatial spring physics on `graphicsLayer`.
 */
@Composable
fun PixelExpressiveIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    containerColor: Color = Color.Transparent,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    restCorner: Dp = 20.dp,
    pressedCorner: Dp = 10.dp,
    modifier: Modifier = Modifier,
) {
    val animations = LocalAnimationsEnabled.current
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) pressedCorner else restCorner,
        animationSpec = PixelMotion.fastSpatial(animations),
        label = "pixel-icon-corner",
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = PixelMotion.fastSpatial(animations),
        label = "pixel-icon-scale",
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(corner))
            .background(containerColor)
            .semantics {
                this.contentDescription = contentDescription
                this.role = Role.Button
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Unified Material 3 Expressive floating context menu capsule:
 * pure tonal `surfaceContainerHighest` elevation (no shadows, no borders, no glass),
 * `28.dp` capsule corners, and spatial spring entrance via `graphicsLayer`.
 */
@Composable
fun PixelExpressiveMenuPill(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val motionOn = LocalAnimationsEnabled.current
    val pop = remember { Animatable(if (motionOn) 0.88f else 1f) }
    LaunchedEffect(motionOn) {
        if (motionOn) {
            pop.animateTo(1f, PixelMotion.spatial(true))
        } else {
            pop.snapTo(1f)
        }
    }
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
                alpha = ((pop.value - 0.88f) / 0.12f).coerceIn(0f, 1f)
            }
            .clip(shape)
            .background(scheme.surfaceContainerHighest)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
