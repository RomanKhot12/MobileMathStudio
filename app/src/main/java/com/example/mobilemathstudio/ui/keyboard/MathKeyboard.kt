package com.example.mobilemathstudio.ui.keyboard

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.mobilemathstudio.R
import com.example.mobilemathstudio.performance.Motion
import com.example.mobilemathstudio.ui.components.pressableScale
import com.example.mobilemathstudio.ui.glass.GlassShapeKind
import com.example.mobilemathstudio.ui.glass.KeyboardGlassRegistry
import com.example.mobilemathstudio.ui.glass.LiquidGlassBackdropState
import com.example.mobilemathstudio.ui.glass.LiquidGlassParams
import com.example.mobilemathstudio.ui.glass.LiquidGlassPresets
import com.example.mobilemathstudio.ui.glass.LiquidGlassSurface
import com.example.mobilemathstudio.ui.math.MathKeyGlyph
import com.example.mobilemathstudio.ui.math.MathKeyKind
import com.example.mobilemathstudio.settings.DesignStyle
import com.example.mobilemathstudio.ui.theme.LocalAccentColor
import com.example.mobilemathstudio.ui.theme.LocalAnimationsEnabled
import com.example.mobilemathstudio.ui.theme.LocalDesignStyle
import com.example.mobilemathstudio.ui.theme.LocalIsDarkTheme
import com.example.mobilemathstudio.ui.theme.LocalLiquidGlassEnabled
import com.example.mobilemathstudio.ui.theme.PixelConnectedButtonGroup
import com.example.mobilemathstudio.ui.theme.PixelMotion
import com.example.mobilemathstudio.ui.theme.pixelCookie6Shape
import com.example.mobilemathstudio.ui.theme.pixelKeyFill
import com.example.mobilemathstudio.ui.theme.pixelKeyGroup
import com.example.mobilemathstudio.ui.theme.pixelKeyInk
import com.example.mobilemathstudio.ui.theme.WinLightCardTop
import com.example.mobilemathstudio.ui.theme.WinLightDanger
import com.example.mobilemathstudio.ui.theme.WinLightGridLine
import com.example.mobilemathstudio.ui.theme.WinLightKeyDigit
import com.example.mobilemathstudio.ui.theme.WinLightKeyFunction
import com.example.mobilemathstudio.ui.theme.WinLightKeyUtility
import com.example.mobilemathstudio.ui.theme.WinLightSuccess
import com.example.mobilemathstudio.ui.theme.WinLightTextPrimary
import com.example.mobilemathstudio.ui.theme.WinTextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val KeyHeight = 46.dp
private val KeyRadius = 20.dp
private val KeyGap = 6.dp
private const val HOLD_MS = 280L

/** Tuned for dark keyboard surfaces. */
private val KeySuccessDark = Color(0xFF6CCB5F)
private val KeyDangerDark = Color(0xFFFF6B6B)

/**
 * Floating math keyboard docked at the bottom with a 100% transparent container (`Color.Transparent`):
 * no opaque dark plate sits behind the keys or collapse chevron, so the infinite canvas, formulas,
 * and graphs shine through both the gaps between keys and through the Liquid Glass keys themselves.
 *
 * GPU / 60 FPS architecture (tuned for Mali-G57 / Redmi Note 12S):
 * - Instead of 38×2 = 76 per-key `RenderEffect` passes, ALL floating keys + the collapse chevron
 *   are rendered in ONE batched 2-pass keyboard Liquid Glass engine (`floatingKeyboardLiquidGlass`):
 *   1 single `0.5×` downsampled Gaussian blur + batched Snell/dispersion/mirror pass, plus 1 single
 *   full-res sharp rim/highlight/Fresnel/shadow pass (`0.94 dp` rim, `51%` edge highlight, `15.9 dp`
 *   reflection axis, `59%` RGB dispersion) with transparent `half4(0)` in gaps.
 * - Preserves all 5 functional key group color filters in both dark and light themes.
 * - When Liquid Glass is disabled in Settings (or Power Saver), renders clean floating matte keys
 *   with zero `RenderEffect` and zero offscreen `GraphicsLayer` recording.
 */
@Composable
fun MathKeyboard(
    visible: Boolean,
    onAction: (KeyAction) -> Unit,
    nestedSlot: Boolean = false,
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    onCollapse: (() -> Unit)? = null,
    numberDomain: com.example.mobilemathstudio.settings.NumberDomain =
        com.example.mobilemathstudio.settings.NumberDomain.Real,
    onNumberDomain: (com.example.mobilemathstudio.settings.NumberDomain) -> Unit = {},
    showPageButtons: Boolean = true,
    mathCadMode: Boolean = false,
    backdropState: LiquidGlassBackdropState? = null,
    modifier: Modifier = Modifier,
) {
    var layer by remember { mutableStateOf(KeyboardLayer.Standard) }
    var script by remember { mutableStateOf(LetterScript.Latin) }
    val accent = LocalAccentColor.current
    val dark = LocalIsDarkTheme.current
    val pixel = LocalDesignStyle.current == DesignStyle.GooglePixel
    val glassEnabled = LocalLiquidGlassEnabled.current && !pixel
    val animationsEnabled = LocalAnimationsEnabled.current
    val density = LocalDensity.current
    val screenWidthPx = LocalView.current.resources.displayMetrics.widthPixels.toFloat()
    var heightPx by remember { mutableFloatStateOf(with(density) { 340.dp.toPx() }) }
    var hostCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var overlayCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var flyoutVisual by remember { mutableStateOf<FlyoutVisual?>(null) }
    val scrollState = rememberScrollState()
    val glassRegistry = remember { KeyboardGlassRegistry() }
    val keyOptics = remember(dark) { LiquidGlassPresets.keyboardKey(dark) }

    val hiddenFraction = remember { Animatable(if (visible) 0f else 1f) }
    var present by remember { mutableStateOf(visible) }
    // Opening must keep the keyboard composed before the effect starts,
    // otherwise the slide-in coroutine is cancelled by the early return.
    SideEffect { if (visible) present = true }
    LaunchedEffect(visible, animationsEnabled, pixel) {
        val target = if (visible) 0f else 1f
        if (!animationsEnabled) {
            hiddenFraction.snapTo(target)
            present = visible
            return@LaunchedEffect
        }
        hiddenFraction.animateTo(
            target,
            if (pixel) PixelMotion.spatial(true) else spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
        )
        present = visible
    }
    // `present` changes only when a slide starts or ends. The offset is read
    // inside graphicsLayer, so the canvas is not remeasured on every frame.
    if (!present) return

    fun dispatch(action: KeyAction) {
        when (action) {
            is KeyAction.SwitchLayer -> layer = action.layer
            is KeyAction.SwitchScript -> script = action.script
            else -> onAction(action)
        }
    }

    val dockGlassParams = remember(dark) {
        LiquidGlassParams(
            blurRadiusDp = LiquidGlassPresets.SHARED_BLUR_RADIUS_DP,
            rimCrispness = 0.28f,
            refractionStrength = 0.09f,
            bevelWidthDp = 9f,
            ior = 1.65f,
            dispersion = 0.055f,
            mirrorStrength = 0.45f,
            mirrorAxisDp = 12f,
            lightAngleDeg = 138f,
            highlightIntensity = if (dark) 0.52f else 0.72f,
            highlightWidthDp = 1.6f,
            shadowIntensity = 0.35f,
            fresnelIntensity = 0.42f,
            tintAlpha = if (dark) 0.34f else 0.46f,
            saturationBoost = 1.12f,
            darkGlass = dark,
            cornerRadiusDp = 28f,
            shapeKind = GlassShapeKind.ROUNDED_CARD,
        )
    }
    val dockShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val fallbackGlassDockBg = if (dark) Color(0xD8141822) else Color(0xE8F1F5FB)
    val fallbackGlassDockRim = if (dark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.78f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                hostCoords = coords
                val measured = coords.size.height.toFloat()
                if (measured > 80f) heightPx = measured
            }
            .graphicsLayer { translationY = hiddenFraction.value * heightPx; clip = false }
            .onGloballyPositioned { overlayCoords = it },
    ) {
        val keyboardBody: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Transparent)
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                if (onCollapse != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Transparent)
                            .padding(start = 6.dp, end = 6.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            KeyboardChevron(
                                collapsed = false,
                                onClick = onCollapse,
                                modifier = Modifier.graphicsLayer {
                                    alpha = (1f - hiddenFraction.value).coerceIn(0f, 1f)
                                },
                            )
                            if (showPageButtons) {
                                KeyboardLayouts.pageKeys(layer).forEach { key ->
                                    LayoutPageButton(
                                        spec = key,
                                        pixel = pixel,
                                        onClick = { dispatch(key.action) },
                                    )
                                }
                            }
                        }
                        NumberDomainToggle(
                            domain = numberDomain,
                            pixel = pixel,
                            onSelect = onNumberDomain,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Transparent)
                        .heightIn(max = 380.dp)
                        .verticalScroll(scrollState)
                        // Consume accidental taps inside the gaps between keys without painting any background.
                        .clickable(
                            enabled = visible,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    verticalArrangement = Arrangement.spacedBy(KeyGap),
                ) {
                    val complexNow = numberDomain == com.example.mobilemathstudio.settings.NumberDomain.Complex
                    if (animationsEnabled) {
                        AnimatedContent(
                            targetState = Triple(layer, script, complexNow),
                            transitionSpec = {
                                (fadeIn(PixelMotion.effects(true)) + scaleIn(
                                    initialScale = 0.965f,
                                    animationSpec = PixelMotion.fastSpatial(true),
                                )) togetherWith (fadeOut(PixelMotion.effects(true)) + scaleOut(
                                    targetScale = 0.965f,
                                    animationSpec = PixelMotion.fastSpatial(true),
                                ))
                            },
                            label = "keyboard-layer-switch",
                        ) { (activeLayer, activeScript, activeComplex) ->
                            KeyboardPage(
                                layer = activeLayer,
                                script = activeScript,
                                nestedSlot = nestedSlot,
                                accent = accent,
                                dark = dark,
                                glassLook = glassEnabled,
                                registry = glassRegistry,
                                hostCoords = hostCoords,
                                scrollOffsetPx = scrollState.value,
                                canUndo = canUndo,
                                canRedo = canRedo,
                                screenWidthPx = screenWidthPx,
                                onAction = { dispatch(it) },
                                onFlyout = { flyoutVisual = it },
                                complex = activeComplex,
                                mathCadMode = mathCadMode,
                                overlayCoords = overlayCoords,
                            )
                        }
                    } else {
                        KeyboardPage(
                            layer = layer,
                            script = script,
                            nestedSlot = nestedSlot,
                            accent = accent,
                            dark = dark,
                            glassLook = glassEnabled,
                            registry = glassRegistry,
                            hostCoords = hostCoords,
                            scrollOffsetPx = scrollState.value,
                            canUndo = canUndo,
                            canRedo = canRedo,
                            screenWidthPx = screenWidthPx,
                            onAction = { dispatch(it) },
                            onFlyout = { flyoutVisual = it },
                            complex = complexNow,
                            mathCadMode = mathCadMode,
                            overlayCoords = overlayCoords,
                        )
                    }
                }
            }
        }

        // Single unified keyboard surface:
        // - Google Pixel: clean tonal M3 Expressive surfaceContainerLow dock.
        // - Liquid Glass: ONE unified LiquidGlassSurface panel wrapping lightweight expressive keys
        //   (eliminates 36+ per-key shaders for locked 60/120 FPS).
        when {
            pixel -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(dockShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    keyboardBody()
                }
            }
            glassEnabled && backdropState != null -> {
                LiquidGlassSurface(
                    backdropState = backdropState,
                    params = dockGlassParams,
                    drawOuterShadow = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .clip(dockShape),
                ) {
                    keyboardBody()
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(dockShape)
                        .background(fallbackGlassDockBg)
                        .border(1.dp, fallbackGlassDockRim, dockShape),
                ) {
                    keyboardBody()
                }
            }
        }

        flyoutVisual?.let { visual ->
            val overlay = overlayCoords
            val key = visual.keyCoords
            if (overlay != null && overlay.isAttached && key.isAttached) {
                val place = placeFlyout(overlay, key, visual.options.size, visual.menu, density)
                ComparisonFlyoutRow(
                    options = visual.options,
                    hoveredLabel = visual.hovered,
                    menu = visual.menu,
                    accent = accent,
                    dark = dark,
                    modifier = Modifier
                        .offset { IntOffset(place.origin.x.roundToInt(), place.origin.y.roundToInt()) }
                        .zIndex(24f)
                        .wrapContentWidth(unbounded = true),
                )
            }
        }
    }
}

@Composable
private fun KeyboardPage(
    layer: KeyboardLayer,
    script: LetterScript,
    nestedSlot: Boolean,
    accent: Color,
    dark: Boolean,
    glassLook: Boolean,
    registry: KeyboardGlassRegistry,
    hostCoords: LayoutCoordinates?,
    scrollOffsetPx: Int,
    canUndo: Boolean,
    canRedo: Boolean,
    screenWidthPx: Float,
    onAction: (KeyAction) -> Unit,
    onFlyout: (FlyoutVisual?) -> Unit,
    complex: Boolean = false,
    mathCadMode: Boolean = false,
    overlayCoords: LayoutCoordinates? = null,
) {
    val pixel = LocalDesignStyle.current == DesignStyle.GooglePixel
    val rows = remember(layer, script, complex) {
        when (layer) {
            KeyboardLayer.Standard -> KeyboardLayouts.standard(complex = complex)
            KeyboardLayer.Advanced -> KeyboardLayouts.advanced()
            KeyboardLayer.Letters -> KeyboardLayouts.letters(script)
        }
    }
    val rowGap = when {
        layer == KeyboardLayer.Letters -> 5.dp
        else -> 7.dp
    }
    val verticalGap = 7.dp
    Column(verticalArrangement = Arrangement.spacedBy(verticalGap)) {
                rows.forEachIndexed { rowIndex, row ->
                    val compactKeyHeight = when {
                        layer == KeyboardLayer.Letters && rowIndex == 0 -> 42.dp
                        layer == KeyboardLayer.Letters -> 45.dp
                        else -> 48.dp
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(rowGap),
                    ) {
                        row.forEachIndexed { colIndex, key ->
                            MathKey(
                                slotId = "$layer-$script-r$rowIndex-c$colIndex",
                                spec = key,
                                accent = accent,
                                dark = dark,
                                glassLook = glassLook,
                                registry = registry,
                                hostCoords = hostCoords,
                                scrollOffsetPx = scrollOffsetPx,
                                enabled = keyEnabled(key.action, canUndo, canRedo),
                                screenWidthPx = screenWidthPx,
                                onClick = { onAction(key.action) },
                                onFlyoutPick = { onAction(it.action) },
                                onFlyoutVisual = onFlyout,
                                onLongPress = exponentAction(key)?.let { token ->
                                    { onAction(KeyAction.InsertExponent(token)) }
                                },
                                highlightImaginary = complex && (key.label == "𝑖" || key.label == "i"),
                                overlayCoords = overlayCoords,
                                keyHeight = compactKeyHeight,
                                compactLabel = layer == KeyboardLayer.Letters && rowIndex == 0,
                            )
                        }
                        if (layer == KeyboardLayer.Letters && rowIndex == rows.lastIndex) {
                            if (mathCadMode) {
                                MathKey(
                                    slotId = "$layer-$script-assign",
                                    spec = KeySpec(":=", KeyAction.Insert(":="), weight = 1.1f),
                                    accent = accent,
                                    dark = dark,
                                    glassLook = glassLook,
                                    registry = registry,
                                    hostCoords = hostCoords,
                                    scrollOffsetPx = scrollOffsetPx,
                                    screenWidthPx = screenWidthPx,
                                    onClick = { onAction(KeyAction.Insert(":=")) },
                                    keyHeight = compactKeyHeight,
                                )
                                MathKey(
                                    slotId = "$layer-$script-global-assign",
                                    spec = KeySpec("≡", KeyAction.Insert("≡"), weight = 1.0f),
                                    accent = accent,
                                    dark = dark,
                                    glassLook = glassLook,
                                    registry = registry,
                                    hostCoords = hostCoords,
                                    scrollOffsetPx = scrollOffsetPx,
                                    screenWidthPx = screenWidthPx,
                                    onClick = { onAction(KeyAction.Insert("≡")) },
                                    keyHeight = compactKeyHeight,
                                )
                            }
                            MathKey(
                                slotId = "$layer-$script-subscript",
                                spec = KeySpec(
                                    "𝑥ₙ",
                                    KeyAction.InsertSubscript,
                                    icon = KeyIcon.Subscript,
                                    weight = 1.25f,
                                ),
                                accent = accent,
                                dark = dark,
                                glassLook = glassLook,
                                registry = registry,
                                hostCoords = hostCoords,
                                scrollOffsetPx = scrollOffsetPx,
                                screenWidthPx = screenWidthPx,
                                onClick = { onAction(KeyAction.InsertSubscript) },
                                keyHeight = compactKeyHeight,
                            )
                            MathKey(
                                slotId = "$layer-$script-globe",
                                spec = KeySpec(
                                    "🌐",
                                    KeyAction.SwitchScript(nextScript(script)),
                                    icon = KeyIcon.Globe,
                                    weight = 1.5f,
                                ),
                                accent = accent,
                                dark = dark,
                                glassLook = glassLook,
                                registry = registry,
                                hostCoords = hostCoords,
                                scrollOffsetPx = scrollOffsetPx,
                                screenWidthPx = screenWidthPx,
                                onClick = { onAction(KeyAction.SwitchScript(nextScript(script))) },
                                keyHeight = compactKeyHeight,
                            )
                        }
                    }
                }

                val menuMain = stringResource(R.string.keyboard_layer_main)
                val menuFunctions = stringResource(R.string.keyboard_layer_functions)
                val menuLetters = stringResource(R.string.keyboard_layer_letters)
                val utility = remember(layer, nestedSlot, menuMain, menuFunctions, menuLetters) {
                    KeyboardLayouts.utilityRow(
                        layer,
                        nestedSlot,
                        LayerMenuLabels(menuMain, menuFunctions, menuLetters),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KeyGap),
                ) {
                    utility.forEachIndexed { utilIndex, key ->
                        MathKey(
                            slotId = "$layer-util-$nestedSlot-$utilIndex",
                            spec = key,
                            accent = accent,
                            dark = dark,
                            glassLook = glassLook,
                            registry = registry,
                            hostCoords = hostCoords,
                            scrollOffsetPx = scrollOffsetPx,
                            enabled = keyEnabled(key.action, canUndo, canRedo),
                            screenWidthPx = screenWidthPx,
                            onClick = { onAction(key.action) },
                            onFlyoutPick = { onAction(it.action) },
                            onFlyoutVisual = onFlyout,
                            overlayCoords = overlayCoords,
                        )
                    }
                }
    }
}

private fun exponentAction(spec: KeySpec): String? {
    if (!spec.longPressExponent) return null
    val insert = spec.action as? KeyAction.Insert ?: return null
    return insert.token.takeIf { it.isNotEmpty() }
}

private fun keyEnabled(action: KeyAction, canUndo: Boolean, canRedo: Boolean): Boolean = when (action) {
    KeyAction.Undo -> canUndo
    KeyAction.Redo -> canRedo
    else -> true
}

private fun nextScript(script: LetterScript): LetterScript = when (script) {
    LetterScript.Latin -> LetterScript.Greek
    LetterScript.Greek -> LetterScript.Cyrillic
    LetterScript.Cyrillic -> LetterScript.Latin
}

/** Visual families: the eye finds digits, operators and functions by fill before reading. */
internal enum class KeyRole { Digit, Operator, Template, Function, Utility, Primary, Confirm, Danger }

private val OPERATOR_LABELS = setOf("+", "−", "×", "÷", "=", ":=", "≡", "%", "(", ")", "()", "[", "]")
private val UPRIGHT_SYMBOLS = setOf("π", "Σ")
private val TEMPLATE_ICONS = setOf(KeyIcon.Fraction, KeyIcon.Power, KeyIcon.Subscript, KeyIcon.Sqrt, KeyIcon.NthRoot, KeyIcon.System)

internal fun keyRole(spec: KeySpec): KeyRole = when {
    spec.danger -> KeyRole.Danger
    spec.icon == KeyIcon.Check -> KeyRole.Confirm
    spec.accent -> KeyRole.Primary
    spec.icon in TEMPLATE_ICONS -> KeyRole.Template
    spec.icon != KeyIcon.None -> KeyRole.Utility
    spec.label == "AC" -> KeyRole.Utility
    spec.label in OPERATOR_LABELS -> KeyRole.Operator
    spec.label.all { it.isDigit() || it == '.' || it == ',' } -> KeyRole.Digit
    else -> KeyRole.Function
}

internal data class KeyPalette(
    val fill: Color,
    val fillBottom: Color,
    val rimTop: Color,
    val rimBottom: Color,
    val content: Color,
    val glassTint: Color,
    val glassTintAlpha: Float,
)

/**
 * Darkens user accent slightly when used as foreground text on soft light keycaps so bright
 * accents maintain comfortable reading contrast without glare.
 */
internal fun darkenForLightInk(color: Color): Color {
    val factor = 0.68f
    return Color(
        red = (color.red * factor).coerceIn(0f, 1f),
        green = (color.green * factor).coerceIn(0f, 1f),
        blue = (color.blue * factor).coerceIn(0f, 1f),
        alpha = 1f,
    )
}

private fun blendOpaque(base: Color, tint: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    val inv = 1f - t
    return Color(
        red = (base.red * inv + tint.red * t).coerceIn(0f, 1f),
        green = (base.green * inv + tint.green * t).coerceIn(0f, 1f),
        blue = (base.blue * inv + tint.blue * t).coerceIn(0f, 1f),
        alpha = 1f,
    )
}

/**
 * Resolves both the translucent Liquid Glass color filter (`glassTint` + `glassTintAlpha`) and
 * the flat/scrim fallback palette for each of the 5 functional key groups across Dark and
 * cool slate-blue Light themes.
 */
internal fun keyPalette(
    role: KeyRole,
    accent: Color,
    dark: Boolean,
    glassLook: Boolean,
): KeyPalette {
    val primaryContent = if (accent.luminance() > 0.45f) WinLightTextPrimary else Color(0xFFF4F7FB)
    if (dark) {
        return when (role) {
            KeyRole.Digit -> KeyPalette(
                fill = if (glassLook) Color(0xFF2B303A) else Color(0xFF282B31),
                fillBottom = Color(0xFF1F232B),
                rimTop = Color.White.copy(alpha = 0.24f),
                rimBottom = Color.White.copy(alpha = 0.05f),
                content = WinTextPrimary,
                glassTint = Color(0xFFDDE6F5),
                glassTintAlpha = 0.14f,
            )
            KeyRole.Operator -> KeyPalette(
                fill = blendOpaque(Color(0xFF1C2029), accent, 0.28f),
                fillBottom = blendOpaque(Color(0xFF141821), accent, 0.22f),
                rimTop = accent.copy(alpha = 0.56f),
                rimBottom = accent.copy(alpha = 0.14f),
                content = Color.White,
                glassTint = accent,
                glassTintAlpha = 0.28f,
            )
            KeyRole.Template, KeyRole.Function -> KeyPalette(
                fill = if (glassLook) Color(0xFF1E222A) else Color(0xFF1C1F25),
                fillBottom = Color(0xFF161920),
                rimTop = Color.White.copy(alpha = 0.17f),
                rimBottom = Color.White.copy(alpha = 0.04f),
                content = WinTextPrimary,
                glassTint = Color(0xFF9FB2CC),
                glassTintAlpha = 0.08f,
            )
            KeyRole.Utility -> KeyPalette(
                fill = Color(0xFF14171D),
                fillBottom = Color(0xFF101218),
                rimTop = Color.White.copy(alpha = 0.12f),
                rimBottom = Color.Transparent,
                content = WinTextPrimary.copy(alpha = 0.86f),
                glassTint = Color(0xFF0A0D14),
                glassTintAlpha = 0.44f,
            )
            KeyRole.Primary -> KeyPalette(
                fill = accent,
                fillBottom = blendOpaque(accent, Color.Black, 0.16f),
                rimTop = Color.White.copy(alpha = 0.36f),
                rimBottom = Color.Black.copy(alpha = 0.20f),
                content = primaryContent,
                glassTint = accent,
                glassTintAlpha = 0.74f,
            )
            KeyRole.Confirm -> KeyPalette(
                fill = blendOpaque(Color(0xFF18201B), KeySuccessDark, 0.24f),
                fillBottom = blendOpaque(Color(0xFF121A15), KeySuccessDark, 0.18f),
                rimTop = KeySuccessDark.copy(alpha = 0.54f),
                rimBottom = KeySuccessDark.copy(alpha = 0.12f),
                content = KeySuccessDark,
                glassTint = KeySuccessDark,
                glassTintAlpha = 0.28f,
            )
            KeyRole.Danger -> KeyPalette(
                fill = blendOpaque(Color(0xFF22181A), KeyDangerDark, 0.20f),
                fillBottom = blendOpaque(Color(0xFF1A1214), KeyDangerDark, 0.14f),
                rimTop = KeyDangerDark.copy(alpha = 0.48f),
                rimBottom = KeyDangerDark.copy(alpha = 0.10f),
                content = KeyDangerDark,
                glassTint = KeyDangerDark,
                glassTintAlpha = 0.24f,
            )
        }
    }

    // Calm cool blue-gray light theme (#F2F5F9 digits, #E1E7F0 functions/operators, #CFD7E4 utility, #161B22 ink)
    val lightOperatorInk = darkenForLightInk(accent)
    val lightOperatorFill = blendOpaque(WinLightKeyFunction, accent, 0.16f)
    val lightOperatorGlass = blendOpaque(WinLightKeyFunction, accent, 0.30f)
    return when (role) {
        KeyRole.Digit -> KeyPalette(
            fill = WinLightKeyDigit,
            fillBottom = Color(0xFFE9EEF5),
            rimTop = Color(0xFFF9FBFE),
            rimBottom = WinLightTextPrimary.copy(alpha = 0.14f),
            content = WinLightTextPrimary,
            glassTint = WinLightKeyDigit,
            glassTintAlpha = 0.50f,
        )
        KeyRole.Operator -> KeyPalette(
            fill = lightOperatorFill,
            fillBottom = blendOpaque(Color(0xFFD7DFEC), accent, 0.14f),
            rimTop = accent.copy(alpha = 0.32f),
            rimBottom = accent.copy(alpha = 0.14f),
            content = lightOperatorInk,
            glassTint = lightOperatorGlass,
            glassTintAlpha = 0.46f,
        )
        KeyRole.Template, KeyRole.Function -> KeyPalette(
            fill = WinLightKeyFunction,
            fillBottom = Color(0xFFD7DFEB),
            rimTop = Color(0xFFF4F7FB),
            rimBottom = WinLightTextPrimary.copy(alpha = 0.12f),
            content = WinLightTextPrimary,
            glassTint = WinLightKeyFunction,
            glassTintAlpha = 0.42f,
        )
        KeyRole.Utility -> KeyPalette(
            fill = WinLightKeyUtility,
            fillBottom = Color(0xFFC4CEDD),
            rimTop = Color(0xFFE9EEF6),
            rimBottom = WinLightTextPrimary.copy(alpha = 0.12f),
            content = Color(0xFF2E3746),
            glassTint = WinLightKeyUtility,
            glassTintAlpha = 0.52f,
        )
        KeyRole.Primary -> KeyPalette(
            fill = accent,
            fillBottom = blendOpaque(accent, Color.Black, 0.14f),
            rimTop = Color.White.copy(alpha = 0.34f),
            rimBottom = WinLightTextPrimary.copy(alpha = 0.20f),
            content = primaryContent,
            glassTint = accent,
            glassTintAlpha = 0.80f,
        )
        KeyRole.Confirm -> KeyPalette(
            fill = blendOpaque(WinLightKeyFunction, WinLightSuccess, 0.16f),
            fillBottom = blendOpaque(Color(0xFFD6DFEB), WinLightSuccess, 0.14f),
            rimTop = WinLightSuccess.copy(alpha = 0.34f),
            rimBottom = WinLightSuccess.copy(alpha = 0.14f),
            content = WinLightSuccess,
            glassTint = blendOpaque(WinLightKeyFunction, WinLightSuccess, 0.30f),
            glassTintAlpha = 0.44f,
        )
        KeyRole.Danger -> KeyPalette(
            fill = blendOpaque(WinLightKeyFunction, WinLightDanger, 0.13f),
            fillBottom = blendOpaque(Color(0xFFD6DFEB), WinLightDanger, 0.11f),
            rimTop = WinLightDanger.copy(alpha = 0.32f),
            rimBottom = WinLightDanger.copy(alpha = 0.12f),
            content = WinLightDanger,
            glassTint = blendOpaque(WinLightKeyFunction, WinLightDanger, 0.26f),
            glassTintAlpha = 0.42f,
        )
    }
}

@Composable
private fun RowScope.MathKey(
    slotId: String,
    spec: KeySpec,
    accent: Color,
    dark: Boolean,
    glassLook: Boolean,
    registry: KeyboardGlassRegistry,
    hostCoords: LayoutCoordinates?,
    scrollOffsetPx: Int,
    onClick: () -> Unit,
    enabled: Boolean = true,
    screenWidthPx: Float = 0f,
    onFlyoutPick: (KeySpec) -> Unit = { onClick() },
    onFlyoutVisual: (FlyoutVisual?) -> Unit = {},
    onLongPress: (() -> Unit)? = null,
    highlightImaginary: Boolean = false,
    overlayCoords: LayoutCoordinates? = null,
    keyHeight: androidx.compose.ui.unit.Dp = KeyHeight,
    compactLabel: Boolean = false,
) {
    val keyKind = keyRole(spec)
    val pixel = LocalDesignStyle.current == DesignStyle.GooglePixel
    val scheme = MaterialTheme.colorScheme
    val pixelGroup = pixelKeyGroup(keyKind, spec.label)
    val animationsEnabled = LocalAnimationsEnabled.current
    var pressed by remember { mutableStateOf(false) }
    val basePixelFill = pixelKeyFill(pixelGroup, scheme)
    val pixelFillTarget = if (pixel && pressed) {
        if (pixelGroup == com.example.mobilemathstudio.ui.theme.PixelKeyGroup.Confirm) {
            lerp(basePixelFill, scheme.onPrimary, 0.16f)
        } else {
            lerp(basePixelFill, scheme.primaryContainer, 0.38f)
        }
    } else {
        basePixelFill
    }
    val pixelInkTarget = pixelKeyInk(pixelGroup, scheme)
    val pixelFill by animateColorAsState(
        targetValue = pixelFillTarget,
        animationSpec = PixelMotion.effects(animationsEnabled),
        label = "pixel-key-fill",
    )
    val pixelInk by animateColorAsState(
        targetValue = pixelInkTarget,
        animationSpec = PixelMotion.effects(animationsEnabled),
        label = "pixel-key-ink",
    )
    val colors = remember(keyKind, accent, dark, glassLook) {
        keyPalette(keyKind, accent, dark, glassLook)
    }
    val glassKeyFillTarget = when {
        highlightImaginary -> accent.copy(alpha = if (dark) 0.42f else 0.28f)
        pressed -> lerp(colors.fill, if (dark) Color.White else accent, if (dark) 0.20f else 0.16f)
        else -> colors.fill.copy(alpha = if (dark) 0.56f else 0.72f)
    }
    val glassKeyFill by animateColorAsState(
        targetValue = glassKeyFillTarget,
        animationSpec = PixelMotion.effects(animationsEnabled),
        label = "glass-key-fill",
    )
    val keyFill = when {
        pixel && highlightImaginary -> scheme.primaryContainer
        pixel -> pixelFill
        else -> glassKeyFill
    }
    val keyInk = when {
        pixel && highlightImaginary -> scheme.onPrimaryContainer
        pixel -> pixelInk
        else -> colors.content
    }
    val description = when (spec.icon) {
        KeyIcon.Undo -> stringResource(R.string.cd_undo)
        KeyIcon.Redo -> stringResource(R.string.cd_redo)
        KeyIcon.ClearCanvas -> stringResource(R.string.cd_clear_canvas)
        KeyIcon.Layer -> stringResource(R.string.cd_keyboard_layer)
        KeyIcon.LayerPrev -> stringResource(R.string.cd_keyboard_layer_prev)
        KeyIcon.LayerNext -> stringResource(R.string.cd_keyboard_layer_next)
        else -> spec.label
    }
    val view = LocalView.current
    val density = LocalDensity.current
    val keyScope = rememberCoroutineScope()
    val hasFlyout = spec.flyout.isNotEmpty()
    val currentClick by rememberUpdatedState(onClick)
    val currentLongPress by rememberUpdatedState(onLongPress)
    val currentPick by rememberUpdatedState(onFlyoutPick)
    val currentVisual by rememberUpdatedState(onFlyoutVisual)
    var flyoutOpen by remember { mutableStateOf(false) }
    var keyCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = PixelMotion.fastSpatial(animationsEnabled),
        label = "key-press",
    )
    val keyRestCorner = if (pixelGroup == com.example.mobilemathstudio.ui.theme.PixelKeyGroup.Digit) {
        22.dp
    } else if (
        pixelGroup == com.example.mobilemathstudio.ui.theme.PixelKeyGroup.Confirm ||
        pixelGroup == com.example.mobilemathstudio.ui.theme.PixelKeyGroup.Utility ||
        pixelGroup == com.example.mobilemathstudio.ui.theme.PixelKeyGroup.Danger
    ) {
        28.dp
    } else {
        24.dp
    }
    val keyCorner by animateDpAsState(
        targetValue = if (pressed) 10.dp else keyRestCorner,
        animationSpec = PixelMotion.fastSpatial(animationsEnabled),
        label = "key-corner",
    )
    val useExpressiveAccentShape =
        pixelGroup == com.example.mobilemathstudio.ui.theme.PixelKeyGroup.Confirm && !pressed
    val cookieAccentShape = pixelCookie6Shape()
    val keyShape = if (useExpressiveAccentShape) cookieAccentShape else RoundedCornerShape(keyCorner)

    val menuFlyout = spec.flyoutStyle == FlyoutStyle.Menu

    fun publishFlyout(open: Boolean, hover: String?) {
        val key = keyCoords
        currentVisual(
            if (open && key != null && key.isAttached) FlyoutVisual(spec.flyout, key, hover, menuFlyout) else null,
        )
    }

    fun pickAt(local: Offset): KeySpec? {
        val key = keyCoords
        val overlay = overlayCoords
        if (flyoutOpen && key != null && overlay != null && key.isAttached && overlay.isAttached) {
            val place = placeFlyout(overlay, key, spec.flyout.size, menuFlyout, density)
            val finger = overlay.localPositionOf(key, local)
            spec.flyout.forEachIndexed { index, opt ->
                if (place.cell(index).contains(finger)) return opt
            }
        }
        if (key != null &&
            local.x >= 0f && local.y >= 0f &&
            local.x <= key.size.width && local.y <= key.size.height
        ) {
            return spec
        }
        return null
    }

    Box(
        modifier = Modifier
            .weight(spec.weight)
            .height(keyHeight)
            .zIndex(if (flyoutOpen) 8f else 0f)
            .onGloballyPositioned { coords -> keyCoords = coords }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = description
                if (!enabled) disabled()
                onClick { currentClick(); true }
            }
            .graphicsLayer {
                val squeeze = 0.085f
                val s = if (animationsEnabled) 1f - squeeze * press else 1f
                scaleX = s
                scaleY = s
            }
            .clip(keyShape)
            .background(keyFill)
            .then(
                if (pixel) {
                    Modifier
                } else {
                    Modifier.border(0.75.dp, colors.rimTop.copy(alpha = if (dark) 0.22f else 0.58f), keyShape)
                },
            )
            .pointerInput(spec, enabled, pixel) {
                if (!enabled) return@pointerInput
                val slop = 12.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    pressed = true
                    view.performHapticFeedback(
                        if (pixel) HapticFeedbackConstants.TEXT_HANDLE_MOVE
                        else HapticFeedbackConstants.KEYBOARD_TAP,
                    )
                    var held = false
                    val hold = if (hasFlyout || currentLongPress != null) {
                        keyScope.launch {
                            delay(HOLD_MS)
                            held = true
                            view.performHapticFeedback(
                                if (pixel && menuFlyout) HapticFeedbackConstants.CLOCK_TICK
                                else HapticFeedbackConstants.LONG_PRESS,
                            )
                            if (hasFlyout) {
                                flyoutOpen = true
                                publishFlyout(true, null)
                            }
                        }
                    } else {
                        null
                    }
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            val local = change.position
                            if (held && hasFlyout) publishFlyout(true, pickAt(local)?.label)
                            if (change.changedToUpIgnoreConsumed()) {
                                hold?.cancel()
                                val p = change.position
                                val inside = p.x >= -slop && p.y >= -slop &&
                                    p.x <= size.width + slop && p.y <= size.height + slop
                                when {
                                    held && hasFlyout -> {
                                        val picked = pickAt(local)
                                        if (picked != null && picked !== spec) currentPick(picked)
                                        else if (picked === spec && spec.flyoutCommitsSelf) currentClick()
                                    }
                                    held -> currentLongPress?.invoke()
                                    inside -> currentClick()
                                }
                                break
                            }
                            if (!change.pressed) break
                        }
                    } finally {
                        hold?.cancel()
                        pressed = false
                        if (flyoutOpen) {
                            flyoutOpen = false
                            publishFlyout(false, null)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(modifier = Modifier.alpha(if (enabled) 1f else 0.38f)) {
            KeyContent(spec, keyKind, keyInk, tabular = pixel, compactLabel = compactLabel)
        }
    }
}

@Composable
private fun KeyContent(
    spec: KeySpec,
    role: KeyRole,
    color: Color,
    tabular: Boolean = false,
    compactLabel: Boolean = false,
) {
    when (spec.icon) {
        KeyIcon.None -> {
            val label = spec.label
            val singleLetter = label.codePointCount(0, label.length) == 1 && Character.isLetter(label.codePointAt(0))
            val italicVariable = singleLetter && label !in UPRIGHT_SYMBOLS
            val functionName = role == KeyRole.Function && !singleLetter && label.any { it.isLetter() }
            KeyLabel(
                text = label,
                color = color,
                tabular = tabular,
                size = when {
                    compactLabel -> 17.sp
                    role == KeyRole.Digit -> 22.sp
                    role == KeyRole.Operator -> if (label.length > 1) 18.sp else 22.sp
                    role == KeyRole.Utility -> 15.sp
                    italicVariable -> 21.sp
                    functionName && label.length > 3 -> 14.sp
                    functionName -> 16.sp
                    else -> 19.sp
                },
                weight = when (role) {
                    KeyRole.Digit, KeyRole.Operator -> FontWeight.Normal
                    KeyRole.Utility -> FontWeight.SemiBold
                    else -> FontWeight.Medium
                },
                serif = role == KeyRole.Function,
                italic = italicVariable,
            )
        }
        KeyIcon.Send -> if (tabular) {
            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        } else {
            PaperPlaneIcon(color)
        }
        KeyIcon.Backspace -> if (tabular) {
            Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        } else {
            KeyLabel("⌫", color, 19.sp)
        }
        KeyIcon.ArrowLeft -> if (tabular) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        } else {
            KeyLabel("←", color, 19.sp)
        }
        KeyIcon.ArrowRight -> if (tabular) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        } else {
            KeyLabel("→", color, 19.sp)
        }
        KeyIcon.Layer -> KeyLabel("f/∫", color, 15.sp, serif = true, italic = true)
        KeyIcon.Globe -> if (tabular) {
            Icon(Icons.Rounded.Language, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        } else {
            KeyLabel("🌐", color, 17.sp)
        }
        KeyIcon.Fraction -> MathKeyGlyph(MathKeyKind.Fraction, color)
        KeyIcon.Power -> MathKeyGlyph(MathKeyKind.Power, color)
        KeyIcon.Subscript -> MathKeyGlyph(MathKeyKind.Subscript, color)
        KeyIcon.Sqrt -> MathKeyGlyph(MathKeyKind.Sqrt, color)
        KeyIcon.NthRoot -> MathKeyGlyph(MathKeyKind.NthRoot, color)
        KeyIcon.System -> KeyLabel("{", color, 24.sp, weight = FontWeight.Light)
        KeyIcon.Check -> if (tabular) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        } else {
            KeyLabel("✓", color, 20.sp, weight = FontWeight.Bold)
        }
        KeyIcon.LayerPrev -> LayerStepIcon(forward = false, tint = color)
        KeyIcon.LayerNext -> LayerStepIcon(forward = true, tint = color)
        KeyIcon.Undo -> Icon(
            if (tabular) Icons.AutoMirrored.Rounded.Undo else Icons.Outlined.History,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp),
        )
        KeyIcon.Redo -> Icon(
            if (tabular) Icons.AutoMirrored.Rounded.Redo else Icons.Outlined.Update,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp),
        )
        KeyIcon.ClearCanvas -> Icon(
            if (tabular) Icons.Rounded.DeleteSweep else Icons.Outlined.DeleteSweep,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun KeyLabel(
    text: String,
    color: Color,
    size: TextUnit,
    weight: FontWeight = FontWeight.Medium,
    serif: Boolean = false,
    italic: Boolean = false,
    tabular: Boolean = false,
) {
    Text(
        text = text,
        color = color,
        maxLines = 1,
        softWrap = false,
        style = TextStyle(
            fontSize = size,
            fontWeight = if (tabular && weight.weight < FontWeight.Medium.weight) FontWeight.Medium else weight,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            fontFamily = if (serif && !tabular) FontFamily.Serif else FontFamily.SansSerif,
            fontFeatureSettings = if (tabular) "tnum" else null,
        ),
    )
}

private data class FlyoutVisual(
    val options: List<KeySpec>,
    val keyCoords: LayoutCoordinates,
    val hovered: String?,
    val menu: Boolean,
)

private data class FlyoutPlace(
    val origin: Offset,
    val cellWidth: Float,
    val cellHeight: Float,
    val gap: Float,
    val pad: Float,
    val vertical: Boolean,
) {
    fun cell(index: Int): Rect {
        val x = origin.x + pad + if (vertical) 0f else index * (cellWidth + gap)
        val y = origin.y + pad + if (vertical) index * (cellHeight + gap) else 0f
        return Rect(x, y, x + cellWidth, y + cellHeight)
    }
}

private val FlyoutPad = 4.dp
private val StripCell = 44.dp
private val StripGap = 4.dp
private val MenuWidth = 232.dp
private val MenuRow = 34.dp
private val MenuGap = 2.dp

/**
 * Menu geometry in the overlay's own coordinates — the same space as the
 * flyout's `offset` and as `localPositionOf` of the finger. Hit boxes therefore
 * sit on the pixels that are drawn.
 */
private fun placeFlyout(
    overlay: LayoutCoordinates,
    key: LayoutCoordinates,
    count: Int,
    menu: Boolean,
    density: Density,
): FlyoutPlace {
    val keyOrigin = overlay.localPositionOf(key, Offset.Zero)
    val pad = with(density) { FlyoutPad.toPx() }
    val gap = with(density) { (if (menu) MenuGap else StripGap).toPx() }
    val cellW = with(density) { (if (menu) MenuWidth - FlyoutPad * 2 else StripCell).toPx() }
    val cellH = with(density) { (if (menu) MenuRow else StripCell).toPx() }
    val span = count.coerceAtLeast(1)
    val width = if (menu) {
        with(density) { MenuWidth.toPx() }
    } else {
        pad * 2 + span * cellW + (span - 1) * gap
    }
    val height = if (menu) {
        pad * 2 + span * cellH + (span - 1) * gap
    } else {
        cellH + pad * 2
    }
    val margin = with(density) { 8.dp.toPx() }
    val maxX = (overlay.size.width - width - margin).coerceAtLeast(margin)
    val maxY = (overlay.size.height - height - margin).coerceAtLeast(margin)
    val rawX = if (menu) keyOrigin.x else keyOrigin.x + key.size.width / 2f - width / 2f
    val rawY = keyOrigin.y - height - with(density) { 6.dp.toPx() }
    return FlyoutPlace(
        origin = Offset(rawX.coerceIn(margin, maxX), rawY.coerceIn(margin, maxY)),
        cellWidth = cellW,
        cellHeight = cellH,
        gap = gap,
        pad = pad,
        vertical = menu,
    )
}

@Composable
private fun ComparisonFlyoutRow(
    options: List<KeySpec>,
    hoveredLabel: String?,
    menu: Boolean,
    accent: Color,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val pixel = LocalDesignStyle.current == DesignStyle.GooglePixel
    val scheme = MaterialTheme.colorScheme
    val animations = LocalAnimationsEnabled.current
    val appear = remember { Animatable(if (animations) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!animations) return@LaunchedEffect
        appear.animateTo(
            1f,
            if (pixel) PixelMotion.spatial(true) else Motion.spatial(true),
        )
    }
    val shape = RoundedCornerShape(if (pixel) 28.dp else if (menu) 22.dp else 16.dp)
    val bg = when {
        pixel -> scheme.surfaceContainerHighest
        menu && dark -> Color(0xC8141822)
        menu -> Color(0xE8F7F9FC)
        dark -> Color(0xF51C1C1E)
        else -> WinLightCardTop
    }
    val border = when {
        pixel -> scheme.outlineVariant.copy(alpha = 0.55f)
        menu && dark -> Color.White.copy(alpha = 0.28f)
        menu -> accent.copy(alpha = 0.32f)
        dark -> Color.White.copy(alpha = 0.16f)
        else -> WinLightGridLine
    }
    val idleCellBg = when {
        pixel -> Color.Transparent
        dark -> Color.White.copy(alpha = 0.08f)
        else -> WinLightKeyFunction
    }
    val markedCellBg = when {
        pixel -> scheme.primaryContainer
        dark -> accent.copy(alpha = 0.34f)
        else -> accent.copy(alpha = 0.16f)
    }
    val hotCellBg = when {
        pixel -> scheme.primary
        dark -> accent.copy(alpha = 0.58f)
        else -> accent.copy(alpha = 0.28f)
    }
    val textColor = when {
        pixel -> scheme.onSurface
        dark -> WinTextPrimary
        else -> WinLightTextPrimary
    }

    val body: @Composable () -> Unit = {
        options.forEach { opt ->
            val hot = hoveredLabel == opt.label
            val cell = when {
                hot -> hotCellBg
                opt.marked -> markedCellBg
                else -> idleCellBg
            }
            val ink = when {
                hot && pixel -> scheme.onPrimary
                opt.marked && pixel && !hot -> scheme.onPrimaryContainer
                hot && !dark && !pixel -> darkenForLightInk(accent)
                opt.marked && !dark && !pixel -> darkenForLightInk(accent)
                else -> textColor
            }
            if (menu) {
                LayerMenuRow(opt, cell, ink, pixel)
            } else {
                Box(
                    modifier = Modifier
                        .size(StripCell)
                        .background(cell, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = opt.label,
                        color = ink,
                        fontSize = 22.sp,
                        fontWeight = if (opt.marked) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }

    val frame = modifier
        .graphicsLayer {
            val p = appear.value
            alpha = p.coerceIn(0f, 1f)
            if (pixel) {
                val popScale = 0.86f + 0.14f * p
                scaleX = popScale
                scaleY = popScale
                translationY = (1f - p) * 12f
            }
        }
        .then(if (pixel) Modifier else Modifier.border(1.dp, border, shape))
        .background(bg, shape)
        .padding(FlyoutPad)

    if (menu) {
        Column(
            modifier = frame.width(MenuWidth - FlyoutPad * 2),
            verticalArrangement = Arrangement.spacedBy(MenuGap),
        ) { body() }
    } else {
        Row(
            modifier = frame.wrapContentWidth(unbounded = true),
            horizontalArrangement = Arrangement.spacedBy(StripGap),
            verticalAlignment = Alignment.CenterVertically,
        ) { body() }
    }
}

@Composable
private fun LayerMenuRow(opt: KeySpec, fill: Color, ink: Color, pixel: Boolean) {
    val badge = when ((opt.action as? KeyAction.SwitchLayer)?.layer) {
        KeyboardLayer.Standard -> "123"
        KeyboardLayer.Advanced -> "f(x)"
        KeyboardLayer.Letters -> "ABC"
        null -> ""
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(MenuRow)
            .background(fill, RoundedCornerShape(if (pixel) 16.dp else 14.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = badge,
            color = ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(36.dp),
        )
        Text(
            text = opt.label,
            color = ink,
            fontSize = 14.sp,
            fontWeight = if (opt.marked) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(1f),
        )
        if (opt.marked) {
            if (pixel) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
            } else {
                Text(text = "✓", color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LayerStepIcon(forward: Boolean, tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val stroke = 2.15.dp.toPx()
        val barX = if (forward) size.width * 0.80f else size.width * 0.20f
        drawLine(
            color = tint,
            start = Offset(barX, size.height * 0.20f),
            end = Offset(barX, size.height * 0.80f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        val tipX = if (forward) size.width * 0.58f else size.width * 0.42f
        val tailX = if (forward) size.width * 0.22f else size.width * 0.78f
        val midY = size.height * 0.50f
        drawLine(
            color = tint,
            start = Offset(tailX, size.height * 0.26f),
            end = Offset(tipX, midY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(tailX, size.height * 0.74f),
            end = Offset(tipX, midY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

private fun LayoutCoordinates.screenRect(): Rect {
    val tl = localToScreen(Offset.Zero)
    val br = localToScreen(Offset(size.width.toFloat(), size.height.toFloat()))
    return Rect(tl, br)
}

@Composable
private fun PaperPlaneIcon(tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.08f, size.height * 0.55f)
            lineTo(size.width * 0.92f, size.height * 0.18f)
            lineTo(size.width * 0.42f, size.height * 0.88f)
            lineTo(size.width * 0.38f, size.height * 0.55f)
            close()
        }
        drawPath(path, color = tint)
        drawLine(
            color = tint,
            start = Offset(size.width * 0.38f, size.height * 0.55f),
            end = Offset(size.width * 0.70f, size.height * 0.38f),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun LayoutPageButton(
    spec: KeySpec,
    pixel: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalIsDarkTheme.current
    val view = LocalView.current
    val animations = LocalAnimationsEnabled.current
    var pressed by remember { mutableStateOf(false) }
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = if (pixel) PixelMotion.effects(animations) else Motion.effects(animations, 120),
        label = "page-key-press",
    )
    val corner by animateDpAsState(
        targetValue = if (pressed) 8.dp else 18.dp,
        animationSpec = PixelMotion.spatial(animations),
        label = "page-key-corner",
    )
    val currentClick by rememberUpdatedState(onClick)
    val description = stringResource(
        if (spec.icon == KeyIcon.LayerPrev) R.string.cd_keyboard_layer_prev
        else R.string.cd_keyboard_layer_next,
    )
    val fill = when {
        pixel -> scheme.tertiaryContainer
        dark -> Color.White.copy(alpha = 0.14f)
        else -> Color.White.copy(alpha = 0.72f)
    }
    val ink = when {
        pixel -> scheme.onTertiaryContainer
        dark -> WinTextPrimary
        else -> WinLightTextPrimary
    }
    val glassRim = if (dark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.85f)
    Box(
        modifier = Modifier
            .size(36.dp)
            .semantics { contentDescription = description }
            .graphicsLayer {
                val squeeze = 0.085f
                val scale = 1f - squeeze * press
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(corner))
            .background(fill)
            .then(if (pixel) Modifier else Modifier.border(0.75.dp, glassRim, RoundedCornerShape(corner)))
            .drawBehind {
                if (!pixel && press > 0.01f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.28f * press),
                        cornerRadius = CornerRadius(size.minDimension / 2f, size.minDimension / 2f),
                    )
                }
            }
            .pointerInput(spec.action) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    pressed = true
                    view.performHapticFeedback(
                        if (pixel) HapticFeedbackConstants.CLOCK_TICK
                        else HapticFeedbackConstants.KEYBOARD_TAP,
                    )
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (change.changedToUpIgnoreConsumed()) {
                                currentClick()
                                break
                            }
                            if (!change.pressed) break
                        }
                    } finally {
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (pixel) {
            Icon(
                imageVector = if (spec.icon == KeyIcon.LayerNext) {
                    Icons.AutoMirrored.Rounded.NavigateNext
                } else {
                    Icons.AutoMirrored.Rounded.NavigateBefore
                },
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(22.dp),
            )
        } else {
            LayerStepIcon(forward = spec.icon == KeyIcon.LayerNext, tint = ink)
        }
    }
}

/**
 * Imaginary numbers On / Off toggle (`i (ℂ)`):
 * Off = real numbers only (ℝ); On = real + complex numbers (ℂ).
 */
@Composable
private fun NumberDomainToggle(
    domain: com.example.mobilemathstudio.settings.NumberDomain,
    pixel: Boolean,
    onSelect: (com.example.mobilemathstudio.settings.NumberDomain) -> Unit,
) {
    val enabled = domain == com.example.mobilemathstudio.settings.NumberDomain.Complex
    val dark = LocalIsDarkTheme.current
    val accent = LocalAccentColor.current
    val scheme = MaterialTheme.colorScheme
    val animations = LocalAnimationsEnabled.current
    val view = LocalView.current
    val nextDomain = if (enabled) {
        com.example.mobilemathstudio.settings.NumberDomain.Real
    } else {
        com.example.mobilemathstudio.settings.NumberDomain.Complex
    }
    val cd = stringResource(
        if (enabled) R.string.cd_imaginary_toggle_on else R.string.cd_imaginary_toggle_off,
    )
    val corner by animateDpAsState(
        targetValue = if (enabled) 12.dp else 18.dp,
        animationSpec = PixelMotion.fastSpatial(animations),
        label = "imaginary-toggle-corner",
    )
    val fill by animateColorAsState(
        targetValue = when {
            enabled && pixel -> scheme.primary
            enabled -> accent.copy(alpha = 0.88f)
            pixel -> scheme.surfaceContainerHigh
            dark -> Color.White.copy(alpha = 0.14f)
            else -> Color.White.copy(alpha = 0.72f)
        },
        animationSpec = PixelMotion.effects(animations),
        label = "imaginary-toggle-fill",
    )
    val ink by animateColorAsState(
        targetValue = when {
            enabled && pixel -> scheme.onPrimary
            enabled -> Color.White
            pixel -> scheme.onSurfaceVariant
            dark -> WinTextPrimary
            else -> WinLightTextPrimary
        },
        animationSpec = PixelMotion.effects(animations),
        label = "imaginary-toggle-ink",
    )
    val rim = if (dark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.85f)
    val scale = remember { Animatable(1f) }
    LaunchedEffect(enabled) {
        if (animations) {
            scale.snapTo(0.92f)
            scale.animateTo(1f, PixelMotion.fastSpatial(true))
        }
    }
    Row(
        modifier = Modifier
            .height(36.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(RoundedCornerShape(corner))
            .background(fill)
            .then(if (pixel) Modifier else Modifier.border(0.75.dp, rim, RoundedCornerShape(corner)))
            .semantics {
                contentDescription = cd
                role = Role.Switch
            }
            .clickable {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onSelect(nextDomain)
            }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (enabled) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = stringResource(R.string.imaginary_chip_label),
            color = ink,
            fontSize = 14.sp,
            fontWeight = if (enabled) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
fun KeyboardChevron(
    collapsed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalIsDarkTheme.current
    val pixel = LocalDesignStyle.current == DesignStyle.GooglePixel
    val animations = LocalAnimationsEnabled.current
    val rotation by animateFloatAsState(
        targetValue = if (collapsed) 180f else 0f,
        animationSpec = if (pixel) PixelMotion.spatial(animations) else Motion.spatial(animations),
        label = "keyboard-chevron",
    )
    val description = stringResource(
        if (collapsed) R.string.cd_expand_keyboard else R.string.cd_collapse_keyboard,
    )
    if (pixel) {
        val scheme = MaterialTheme.colorScheme
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val corner by animateDpAsState(
            targetValue = if (pressed) 10.dp else 18.dp,
            animationSpec = PixelMotion.fastSpatial(animations),
            label = "pixel-chevron-corner",
        )
        val scale by animateFloatAsState(
            targetValue = if (pressed) 0.90f else 1f,
            animationSpec = PixelMotion.fastSpatial(animations),
            label = "pixel-chevron-scale",
        )
        Box(
            modifier = modifier
                .size(36.dp)
                .semantics { contentDescription = description }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    rotationZ = rotation
                }
                .clip(RoundedCornerShape(corner))
                .background(scheme.tertiaryContainer)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = scheme.onTertiaryContainer,
                modifier = Modifier.size(22.dp),
            )
        }
        return
    }
    val strokeColor = if (dark) WinTextPrimary else WinLightTextPrimary.copy(alpha = 0.88f)
    val glassBg = if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f)
    val glassRim = if (dark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.85f)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 10.dp else 18.dp,
        animationSpec = PixelMotion.fastSpatial(animations),
        label = "glass-chevron-corner",
    )
    Box(
        modifier = modifier
            .size(36.dp)
            .semantics { contentDescription = description }
            .graphicsLayer { rotationZ = rotation }
            .clip(RoundedCornerShape(corner))
            .background(glassBg)
            .border(0.75.dp, glassRim, RoundedCornerShape(corner))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = strokeColor,
            modifier = Modifier.size(22.dp),
        )
    }
}
