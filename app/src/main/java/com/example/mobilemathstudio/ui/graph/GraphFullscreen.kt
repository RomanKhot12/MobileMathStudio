package com.example.mobilemathstudio.ui.graph

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Fullscreen
import com.example.mobilemathstudio.ui.theme.PixelExpressiveIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mobilemathstudio.R
import com.example.mobilemathstudio.math.graph.GraphViewport
import com.example.mobilemathstudio.ui.components.pressableScale
import com.example.mobilemathstudio.ui.math.StructuredMathView
import com.example.mobilemathstudio.ui.theme.LocalIsDarkTheme
import com.example.mobilemathstudio.ui.theme.WinCanvas
import com.example.mobilemathstudio.ui.theme.WinDanger
import com.example.mobilemathstudio.ui.theme.WinLightCanvas
import com.example.mobilemathstudio.ui.theme.WinLightCardTop
import com.example.mobilemathstudio.ui.theme.WinLightDanger
import com.example.mobilemathstudio.ui.theme.WinLightTextPrimary
import com.example.mobilemathstudio.ui.theme.WinTextPrimary

@Composable
fun GraphContextMenu(
    onFullscreen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalIsDarkTheme.current
    val pixel = com.example.mobilemathstudio.ui.theme.LocalDesignStyle.current ==
        com.example.mobilemathstudio.settings.DesignStyle.GooglePixel
    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
    val bg = if (pixel) scheme.surfaceContainerHighest else if (dark) Color(0xF01C1C1E) else WinLightCardTop.copy(alpha = 0.97f)
    val border = if (pixel) scheme.outlineVariant else if (dark) Color.White.copy(alpha = 0.12f) else WinLightTextPrimary.copy(alpha = 0.14f)
    val tint = if (pixel) scheme.onSurface else if (dark) WinTextPrimary else WinLightTextPrimary
    val danger = if (pixel) scheme.error else if (dark) WinDanger else WinLightDanger
    val shape = if (pixel) RoundedCornerShape(28.dp) else RoundedCornerShape(12.dp)
    val pop = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (pixel) 0.90f else 1f) }
    val motionOn = com.example.mobilemathstudio.ui.theme.LocalAnimationsEnabled.current
    androidx.compose.runtime.LaunchedEffect(pixel, motionOn) {
        if (pixel) pop.animateTo(1f, com.example.mobilemathstudio.ui.theme.PixelMotion.spatial(motionOn))
    }
    Column(
        modifier = modifier
            .then(
                if (pixel) Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                else Modifier,
            )
            .widthIn(min = 224.dp)
            .clip(shape)
            .background(bg)
            .then(if (pixel) Modifier else Modifier.border(1.dp, border, shape))
            .padding(vertical = if (pixel) 8.dp else 6.dp, horizontal = if (pixel) 8.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(if (pixel) 4.dp else 0.dp),
    ) {
        GraphMenuRow(
            if (pixel) Icons.Rounded.Fullscreen else Icons.Outlined.Fullscreen,
            stringResource(R.string.graph_fullscreen),
            tint,
            onFullscreen,
            pixel,
        )
        GraphMenuRow(
            if (pixel) Icons.Rounded.Delete else Icons.Outlined.Delete,
            stringResource(R.string.graph_delete_action),
            danger,
            onDelete,
            pixel,
        )
    }
}

@Composable
private fun GraphMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    pixel: Boolean = false,
) {
    val view = androidx.compose.ui.platform.LocalView.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (pixel) {
                    Modifier
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHighest)
                } else {
                    Modifier
                },
            )
            .pressableScale(onClick = {
                if (pixel) view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                onClick()
            })
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(text = label, color = tint, fontSize = 15.sp)
    }
}

/**
 * The same plot, camera and traces as the canvas card, filling the device.
 * Pan and pinch write straight back into the card viewport, so closing keeps the camera.
 */
@Composable
fun GraphFullscreenOverlay(
    traces: List<GraphTrace>,
    viewport: GraphViewport,
    onPan: (dxMath: Double, dyMath: Double) -> Unit,
    onZoom: (factor: Float, pivotX: Double, pivotY: Double) -> Unit,
    onFit: (widthPx: Float, heightPx: Float) -> Unit = { _, _ -> },
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val dark = LocalIsDarkTheme.current
    val pixel = com.example.mobilemathstudio.ui.theme.LocalDesignStyle.current ==
        com.example.mobilemathstudio.settings.DesignStyle.GooglePixel
    val primary = if (pixel) {
        androidx.compose.material3.MaterialTheme.colorScheme.onSurface
    } else if (dark) {
        WinTextPrimary
    } else {
        WinLightTextPrimary
    }
    val canvas = if (pixel) {
        androidx.compose.material3.MaterialTheme.colorScheme.surface
    } else if (dark) {
        WinCanvas
    } else {
        WinLightCanvas
    }
    val motionOn = com.example.mobilemathstudio.ui.theme.LocalAnimationsEnabled.current
    val enter = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (pixel) 0.94f else 1f) }
    androidx.compose.runtime.LaunchedEffect(pixel, motionOn) {
        if (pixel) {
            enter.animateTo(1f, com.example.mobilemathstudio.ui.theme.PixelMotion.spatial(motionOn))
        }
    }
    val liveViewport by rememberUpdatedState(viewport)
    val livePan by rememberUpdatedState(onPan)
    val liveZoom by rememberUpdatedState(onZoom)
    val liveFit by rememberUpdatedState(onFit)
    var plotSize by remember { mutableStateOf(IntSize.Zero) }
    androidx.compose.runtime.LaunchedEffect(plotSize) {
        if (plotSize.width > 1 && plotSize.height > 1) {
            liveFit(plotSize.width.toFloat(), plotSize.height.toFloat())
        }
    }
    val slop = LocalViewConfiguration.current.touchSlop
    val grouped = traces.map { it.label }.filter { it.isNotBlank() }
    val colors = traces.flatMap { trace ->
        trace.label.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.map { trace.color }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (pixel) {
                    Modifier.graphicsLayer {
                        scaleX = enter.value
                        scaleY = enter.value
                    }
                } else {
                    Modifier
                },
            )
            .background(canvas),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { plotSize = it.size }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var pinching = false
                        var dragged = false
                        var pending = Offset.Zero
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break
                            val width = plotSize.width.toFloat()
                            val height = plotSize.height.toFloat()
                            if (width <= 1f || height <= 1f) continue
                            val vp = liveViewport
                            if (pressed.size >= 2) {
                                pinching = true
                                dragged = true
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (zoomChange != 1f) {
                                    val local = event.calculateCentroid(useCurrent = false)
                                    liveZoom(
                                        zoomChange,
                                        vp.xOf(local.x, width),
                                        vp.yOf(local.y, height),
                                    )
                                }
                                if (panChange != Offset.Zero) {
                                    livePan(
                                        -panChange.x / width * vp.xSpan,
                                        panChange.y / height * vp.ySpan,
                                    )
                                }
                            } else if (!pinching) {
                                val delta = pressed.first().positionChange()
                                if (!dragged) {
                                    pending += delta
                                    if (pending.getDistance() > slop) {
                                        dragged = true
                                        livePan(
                                            -pending.x / width * vp.xSpan,
                                            pending.y / height * vp.ySpan,
                                        )
                                    }
                                } else {
                                    livePan(
                                        -delta.x / width * vp.xSpan,
                                        delta.y / height * vp.ySpan,
                                    )
                                }
                            }
                            event.changes.forEach { it.consume() }
                        }
                    }
                },
        ) {
            GraphPlotCanvas(
                expressions = grouped,
                colors = colors,
                viewport = viewport,
                dark = dark,
                pixelChrome = if (pixel) {
                    com.example.mobilemathstudio.ui.theme.pixelGraphChrome(
                        androidx.compose.material3.MaterialTheme.colorScheme,
                        dark,
                    )
                } else {
                    null
                },
            )
        }

        if (pixel) {
            PixelExpressiveIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.graph_close),
                tint = primary,
                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh,
                onClick = onClose,
                size = 44.dp,
                iconSize = 22.dp,
                restCorner = 22.dp,
                pressedCorner = 12.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(10.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (dark) Color(0xE61C1C1E)
                        else WinLightCardTop.copy(alpha = 0.94f),
                    )
                    .pressableScale(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.graph_close),
                    tint = primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        if (traces.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                traces.forEach { trace ->
                    Row(
                        modifier = Modifier
                            .clip(if (pixel) RoundedCornerShape(20.dp) else RoundedCornerShape(8.dp))
                            .background(
                                if (pixel) androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh
                                else trace.color.copy(alpha = if (dark) 0.18f else 0.12f),
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(trace.color, CircleShape),
                        )
                        if (trace.documents.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                trace.documents.forEach { doc ->
                                    StructuredMathView(
                                        document = doc,
                                        focused = false,
                                        textColor = primary,
                                        fontSize = 14.sp,
                                        captureCaretTaps = false,
                                    )
                                }
                            }
                        } else {
                            Text(text = trace.label, color = primary, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}
