package com.example.mobilemathstudio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.mobilemathstudio.R
import com.example.mobilemathstudio.ui.glass.LiquidGlassBackdropState
import com.example.mobilemathstudio.ui.glass.LiquidGlassPresets
import com.example.mobilemathstudio.ui.glass.LiquidGlassSurface
import com.example.mobilemathstudio.ui.theme.LocalIsDarkTheme
import com.example.mobilemathstudio.ui.theme.LocalLiquidGlassEnabled
import com.example.mobilemathstudio.ui.theme.WinTextPrimary

/**
 * Floating dark-glass island: Settings · LaTeX import · Export · Canvas manager.
 *
 * Uses `Dark Glass = true` in BOTH dark and light themes so the island carries a refined
 * smoky-dark glass tone with crisp light icons (`#F3F3F3`) over both dark and `#E8ECF2` light
 * canvases. When Liquid Glass is disabled in Settings, renders a fast Compose gradient pill
 * with zero `RuntimeShader` and zero `RenderEffect`.
 */
@Composable
fun FloatingTopBar(
    backdropState: LiquidGlassBackdropState,
    onOpenSettings: () -> Unit,
    onOpenCanvasManager: () -> Unit,
    onImportLatex: () -> Unit,
    onInsertImage: () -> Unit = {},
    onRecognizeFormula: () -> Unit = {},
    onExport: () -> Unit,
    settingsOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    // Unified Material 3 Expressive floating capsule:
    // - Liquid Glass OFF: flat tonal surfaceContainerHigh pill with spatial spring active capsule.
    // - Liquid Glass ON: exact same M3 Expressive geometry, palette tint & springs wrapped in
    //   a single theme-tinted AGSL LiquidGlassSurface with razor-thin peripheral refraction.
    PixelFloatingTopBar(
        backdropState = backdropState,
        settingsOpen = settingsOpen,
        onOpenSettings = onOpenSettings,
        onOpenCanvasManager = onOpenCanvasManager,
        onImportLatex = onImportLatex,
        onInsertImage = onInsertImage,
        onRecognizeFormula = onRecognizeFormula,
        onExport = onExport,
        modifier = modifier,
    )
}

@Composable
private fun TopBarIconsRow(
    iconTint: Color,
    onOpenSettings: () -> Unit,
    onImportLatex: () -> Unit,
    onInsertImage: () -> Unit,
    onRecognizeFormula: () -> Unit,
    onExport: () -> Unit,
    onOpenCanvasManager: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TopBarSlot {
            GlassIconButton(
                icon = Icons.Outlined.Menu,
                contentDescription = stringResource(R.string.cd_settings),
                tint = iconTint,
                onClick = onOpenSettings,
            )
        }
        TopBarSlot {
            GlassIconButton(
                icon = Icons.Outlined.Functions,
                contentDescription = stringResource(R.string.cd_import_latex),
                tint = iconTint,
                onClick = onImportLatex,
            )
        }
        TopBarSlot {
            GlassIconButton(
                icon = Icons.Outlined.AddPhotoAlternate,
                contentDescription = stringResource(R.string.cd_insert_image),
                tint = iconTint,
                onClick = onInsertImage,
            )
        }
        TopBarSlot {
            GlassIconButton(
                icon = Icons.Outlined.DocumentScanner,
                contentDescription = stringResource(R.string.cd_recognize_formula),
                tint = iconTint,
                onClick = onRecognizeFormula,
            )
        }
        TopBarSlot {
            GlassIconButton(
                icon = Icons.Outlined.IosShare,
                contentDescription = stringResource(R.string.cd_export),
                tint = iconTint,
                onClick = onExport,
            )
        }
        TopBarSlot {
            GlassIconButton(
                icon = Icons.Outlined.Dashboard,
                contentDescription = stringResource(R.string.cd_canvas_manager),
                tint = iconTint,
                onClick = onOpenCanvasManager,
            )
        }
    }
}

@Composable
private fun PixelFloatingTopBar(
    backdropState: LiquidGlassBackdropState,
    settingsOpen: Boolean,
    onOpenSettings: () -> Unit,
    onOpenCanvasManager: () -> Unit,
    onImportLatex: () -> Unit,
    onInsertImage: () -> Unit,
    onRecognizeFormula: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
    val dark = LocalIsDarkTheme.current
    val glassEnabled = LocalLiquidGlassEnabled.current
    val view = androidx.compose.ui.platform.LocalView.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val animations = com.example.mobilemathstudio.ui.theme.LocalAnimationsEnabled.current
    var selected by androidx.compose.runtime.mutableIntStateOf(-1)
    androidx.compose.runtime.LaunchedEffect(settingsOpen) {
        if (settingsOpen) selected = 0
    }
    val pillIndex by androidx.compose.animation.core.animateFloatAsState(
        targetValue = selected.coerceAtLeast(0).toFloat(),
        animationSpec = com.example.mobilemathstudio.ui.theme.PixelMotion.spatial(animations),
        label = "pixel-toolbar-pill",
    )
    val actions = listOf(
        Triple(
            if (settingsOpen) Icons.AutoMirrored.Rounded.MenuOpen else Icons.Rounded.Menu,
            stringResource(R.string.cd_settings),
            onOpenSettings,
        ),
        Triple(Icons.Rounded.Functions, stringResource(R.string.cd_import_latex), onImportLatex),
        Triple(Icons.Rounded.AddPhotoAlternate, stringResource(R.string.cd_insert_image), onInsertImage),
        Triple(Icons.Rounded.DocumentScanner, stringResource(R.string.cd_recognize_formula), onRecognizeFormula),
        Triple(Icons.Rounded.IosShare, stringResource(R.string.cd_export), onExport),
        Triple(Icons.Rounded.Dashboard, stringResource(R.string.cd_canvas_manager), onOpenCanvasManager),
    )
    val blurDp = com.example.mobilemathstudio.ui.theme.LocalLiquidGlassBlurDp.current
    val mirrorStrength = com.example.mobilemathstudio.ui.theme.LocalLiquidGlassMirrorStrength.current
    val barTint = remember(scheme.surfaceContainerHigh, scheme.primary, dark) {
        LiquidGlassPresets.themeTint(scheme.surfaceContainerHigh, scheme.primary, dark)
    }
    val glassParams = remember(dark, barTint, blurDp, mirrorStrength) {
        LiquidGlassPresets.floatingTopBar(
            dark = dark,
            tintColor = barTint,
            blurRadiusDp = blurDp,
            mirrorStrength = mirrorStrength,
        )
    }

    val barContent: @Composable () -> Unit = {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
        ) {
            val slotDp = maxWidth / actions.size
            val slotPx = with(density) { slotDp.toPx() }
            if (selected >= 0) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 6.dp, horizontal = 6.dp)
                        .graphicsLayer {
                            translationX = slotPx * pillIndex
                        }
                        .width(slotDp - 12.dp)
                        .height(48.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(
                            if (glassEnabled) scheme.primaryContainer.copy(alpha = 0.78f)
                            else scheme.primaryContainer,
                        ),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(60.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions.forEachIndexed { index, (icon, description, action) ->
                    PixelBarButton(
                        icon = icon,
                        contentDescription = description,
                        selected = selected == index,
                        spin = index == 0,
                        onClick = {
                            view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                            selected = index
                            action()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        if (glassEnabled) {
            LiquidGlassSurface(
                backdropState = backdropState,
                params = glassParams,
                drawOuterShadow = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                barContent()
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(scheme.surfaceContainerHigh),
            ) {
                barContent()
            }
        }
    }
}

@Composable
private fun PixelBarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    selected: Boolean,
    spin: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = com.example.mobilemathstudio.ui.theme.LocalAnimationsEnabled.current
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.90f else if (selected) 1.06f else 1f,
        animationSpec = com.example.mobilemathstudio.ui.theme.PixelMotion.fastSpatial(motion),
        label = "pixel-bar-icon",
    )
    val turn by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (spin && pressed) 14f else 0f,
        animationSpec = com.example.mobilemathstudio.ui.theme.PixelMotion.fastSpatial(motion),
        label = "pixel-bar-spin",
    )
    val tint by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = com.example.mobilemathstudio.ui.theme.PixelMotion.effects(motion),
        label = "pixel-bar-tint",
    )
    val corner by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (pressed) 14.dp else 24.dp,
        animationSpec = com.example.mobilemathstudio.ui.theme.PixelMotion.fastSpatial(motion),
        label = "pixel-bar-corner",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .padding(horizontal = 4.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(corner))
            .background(if (pressed && !selected) scheme.surfaceContainerHighest else Color.Transparent)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = turn
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun RowScope.TopBarSlot(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.weight(1f),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun GlassIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp = 44.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .pressableScale(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}
