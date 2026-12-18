package com.example.mobilemathstudio.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import com.example.mobilemathstudio.ui.theme.PixelExpressiveIconButton
import com.example.mobilemathstudio.ui.theme.PixelExpressiveMenuPill
import com.example.mobilemathstudio.ui.theme.PixelLoadingIndicator
import com.example.mobilemathstudio.ui.theme.pixelCookie6Shape
import kotlinx.coroutines.launch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.mobilemathstudio.R
import com.example.mobilemathstudio.settings.DesignStyle
import com.example.mobilemathstudio.ui.theme.LocalAccentColor
import com.example.mobilemathstudio.ui.theme.LocalAnimationsEnabled
import com.example.mobilemathstudio.ui.theme.LocalDesignStyle
import com.example.mobilemathstudio.ui.theme.LocalIsDarkTheme
import com.example.mobilemathstudio.ui.theme.PixelMotion
import com.example.mobilemathstudio.ui.theme.WinDanger
import com.example.mobilemathstudio.ui.theme.WinLightCardTop
import com.example.mobilemathstudio.ui.theme.WinLightDanger
import com.example.mobilemathstudio.ui.theme.WinLightTextPrimary
import com.example.mobilemathstudio.ui.theme.WinTextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Copies picked gallery images into app-private storage so cards remain valid across
 * restarts without relying on temporary Android photo-picker URI grants.
 */
object CanvasImageStorage {
    private const val MAX_DIM = 1280
    private val cache = LruCache<String, ImageBitmap>(16)

    suspend fun importPickedImage(context: Context, sourceUri: Uri): Pair<String, Float>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, "canvas_images").apply { mkdirs() }
                val dest = File(dir, "${UUID.randomUUID()}.img")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: return@runCatching null

                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(dest.absolutePath, opts)
                val ratio = if (opts.outWidth > 0 && opts.outHeight > 0) {
                    (opts.outWidth.toFloat() / opts.outHeight.toFloat()).coerceIn(0.25f, 4f)
                } else {
                    1.333f
                }
                dest.absolutePath to ratio
            }.getOrNull()
        }

    suspend fun loadBitmap(context: Context, pathOrUri: String): ImageBitmap? {
        if (pathOrUri.isBlank()) return null
        synchronized(cache) { cache.get(pathOrUri) }?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val file = File(pathOrUri)
                val bytes = if (file.exists()) {
                    file.readBytes()
                } else {
                    val parsed = Uri.parse(pathOrUri)
                    context.contentResolver.openInputStream(parsed)?.use { it.readBytes() }
                } ?: return@runCatching null

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                val longest = maxOf(bounds.outWidth, bounds.outHeight)
                while (longest / sample > MAX_DIM) sample *= 2

                val decode = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decode) ?: return@runCatching null
                val image = bmp.asImageBitmap()
                synchronized(cache) { cache.put(pathOrUri, image) }
                image
            }.getOrNull()
        }
    }
}

@Composable
fun CanvasImageContent(
    uri: String,
    widthDp: Float,
    aspectRatio: Float,
    showResizeHandle: Boolean,
    onResizeDeltaDp: (Float) -> Unit,
    onResizeHandleBounds: (LayoutCoordinates?) -> Unit = {},
    zoom: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val pixel = LocalDesignStyle.current == DesignStyle.GooglePixel
    val dark = LocalIsDarkTheme.current
    val accent = LocalAccentColor.current
    val scheme = MaterialTheme.colorScheme

    val safeWidth = widthDp.coerceIn(96f, 560f)
    val safeRatio = aspectRatio.coerceIn(0.25f, 4f)
    val heightDp = (safeWidth / safeRatio).coerceIn(64f, 640f)
    val currentZoom by rememberUpdatedState(zoom.coerceAtLeast(0.1f))
    val currentResize by rememberUpdatedState(onResizeDeltaDp)

    var bitmap by remember(uri) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(uri) { mutableStateOf(false) }

    LaunchedEffect(uri) {
        failed = false
        val loaded = CanvasImageStorage.loadBitmap(context, uri)
        bitmap = loaded
        failed = loaded == null
    }

    val shape = RoundedCornerShape(if (pixel) 22.dp else 10.dp)
    val handleBg = if (pixel) scheme.primary else accent
    val handleInk = if (pixel) scheme.onPrimary else Color.White
    val handleShape = if (pixel) pixelCookie6Shape() else CircleShape
    val resizeCd = stringResource(R.string.image_resize_handle)

    Box(
        modifier = modifier
            .size(width = safeWidth.dp, height = heightDp.dp)
            .clip(shape)
            .background(
                if (pixel) scheme.surfaceContainerHigh
                else if (dark) Color.White.copy(alpha = 0.05f)
                else Color.Black.copy(alpha = 0.04f),
            ),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bitmap
        when {
            loaded != null -> {
                Image(
                    bitmap = loaded,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            failed -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp),
                ) {
                    Icon(
                        imageVector = if (pixel) Icons.Rounded.BrokenImage else Icons.Outlined.BrokenImage,
                        contentDescription = null,
                        tint = if (pixel) scheme.onSurfaceVariant else Color.Gray,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.image_load_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (pixel) scheme.onSurfaceVariant else Color.Gray,
                    )
                }
            }
            else -> {
                if (pixel) {
                    PixelLoadingIndicator(color = scheme.primary, size = 28.dp)
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = accent,
                    )
                }
            }
        }

        LaunchedEffect(showResizeHandle) {
            if (!showResizeHandle) onResizeHandleBounds(null)
        }
        if (showResizeHandle) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(if (pixel) 32.dp else 28.dp)
                    .onGloballyPositioned { onResizeHandleBounds(it) }
                    .clip(handleShape)
                    .background(handleBg.copy(alpha = if (pixel) 0.96f else 0.92f))
                    .semantics { contentDescription = resizeCd }
                    .pointerInput(uri) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val dxWorldPx = dragAmount.x / currentZoom
                            val deltaDp = with(density) { dxWorldPx.toDp().value }
                            currentResize(deltaDp)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (pixel) Icons.Rounded.OpenInFull else Icons.Outlined.OpenInFull,
                    contentDescription = null,
                    tint = handleInk,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
fun ImageContextMenu(
    onFullscreen: () -> Unit,
    onResetSize: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalIsDarkTheme.current
    val pixel = LocalDesignStyle.current == DesignStyle.GooglePixel
    val scheme = MaterialTheme.colorScheme
    if (pixel) {
        PixelExpressiveMenuPill(modifier = modifier) {
            PixelExpressiveIconButton(
                icon = Icons.Rounded.Fullscreen,
                contentDescription = stringResource(R.string.image_fullscreen),
                tint = scheme.primary,
                onClick = onFullscreen,
                size = 38.dp,
                iconSize = 20.dp,
            )
            PixelExpressiveIconButton(
                icon = Icons.Rounded.RestartAlt,
                contentDescription = stringResource(R.string.image_reset_size),
                tint = scheme.onSurface,
                onClick = onResetSize,
                size = 38.dp,
                iconSize = 19.dp,
            )
            PixelExpressiveIconButton(
                icon = Icons.Rounded.Delete,
                contentDescription = stringResource(R.string.image_delete),
                tint = scheme.error,
                onClick = onDelete,
                size = 38.dp,
                iconSize = 19.dp,
            )
        }
        return
    }
    val bg = if (dark) Color(0xF01C1C1E) else WinLightCardTop.copy(alpha = 0.97f)
    val border = if (dark) Color.White.copy(alpha = 0.12f) else WinLightTextPrimary.copy(alpha = 0.14f)
    val tint = if (dark) WinTextPrimary else WinLightTextPrimary
    val danger = if (dark) WinDanger else WinLightDanger
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .background(bg, shape)
            .border(1.dp, border, shape)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .pressableScale(onClick = onFullscreen),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Fullscreen,
                contentDescription = stringResource(R.string.image_fullscreen),
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .pressableScale(onClick = onResetSize),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.RestartAlt,
                contentDescription = stringResource(R.string.image_reset_size),
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .pressableScale(onClick = onDelete),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Delete,
                contentDescription = stringResource(R.string.image_delete),
                tint = danger,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * Fullscreen image viewer with smooth pinch-to-zoom, pan, double-tap zoom,
 * tap-outside dismiss, and Material 3 Expressive open/close spring animation on `graphicsLayer`.
 */
@Composable
fun ImageFullscreenOverlay(
    uri: String,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val pixel = LocalDesignStyle.current == DesignStyle.GooglePixel
    val dark = LocalIsDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    val motionOn = LocalAnimationsEnabled.current
    val scope = rememberCoroutineScope()

    var bitmap by remember(uri) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(uri) { mutableStateOf(false) }
    LaunchedEffect(uri) {
        failed = false
        val loaded = CanvasImageStorage.loadBitmap(context, uri)
        bitmap = loaded
        failed = loaded == null
    }

    var scale by remember(uri) { mutableStateOf(1f) }
    var offset by remember(uri) { mutableStateOf(Offset.Zero) }
    var closing by remember { mutableStateOf(false) }
    val progress = remember { Animatable(if (motionOn) 0f else 1f) }

    LaunchedEffect(Unit) {
        if (motionOn) {
            progress.animateTo(1f, PixelMotion.spatial(true))
        } else {
            progress.snapTo(1f)
        }
    }

    fun dismissSmoothly() {
        if (closing) return
        closing = true
        if (!motionOn) {
            onClose()
            return
        }
        scope.launch {
            progress.animateTo(0f, PixelMotion.fastSpatial(true))
            onClose()
        }
    }

    BackHandler(onBack = ::dismissSmoothly)

    val scrimColor = if (pixel) {
        scheme.scrim.copy(alpha = 0.88f * progress.value.coerceIn(0f, 1f))
    } else {
        Color.Black.copy(alpha = 0.86f * progress.value.coerceIn(0f, 1f))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scrimColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (scale <= 1.05f) dismissSmoothly() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bitmap
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 56.dp)
                .graphicsLayer {
                    val p = progress.value
                    val enterScale = 0.86f + 0.14f * p
                    scaleX = enterScale * scale
                    scaleY = enterScale * scale
                    translationX = offset.x
                    translationY = offset.y
                    alpha = p.coerceIn(0f, 1f)
                }
                .pointerInput(uri) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = nextScale
                        offset = if (nextScale <= 1.02f) {
                            Offset.Zero
                        } else {
                            Offset(
                                x = (offset.x + pan.x).coerceIn(-1200f, 1200f),
                                y = (offset.y + pan.y).coerceIn(-1200f, 1200f),
                            )
                        }
                    }
                }
                .pointerInput(uri) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.4f
                            }
                        },
                        onTap = {
                            if (scale <= 1.05f) dismissSmoothly()
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            when {
                loaded != null -> {
                    Image(
                        bitmap = loaded,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(if (pixel) 24.dp else 12.dp)),
                    )
                }
                failed -> {
                    Text(
                        text = stringResource(R.string.image_load_error),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                else -> {
                    if (pixel) {
                        PixelLoadingIndicator(color = scheme.primaryContainer, size = 34.dp)
                    } else {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
            }
        }

        if (pixel) {
            PixelExpressiveIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.image_close),
                tint = scheme.onSurface,
                containerColor = scheme.surfaceContainerHigh,
                onClick = ::dismissSmoothly,
                size = 44.dp,
                iconSize = 22.dp,
                restCorner = 22.dp,
                pressedCorner = 12.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(14.dp)
                    .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) },
            )
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(14.dp)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (dark) Color(0xE61C1C1E) else WinLightCardTop.copy(alpha = 0.94f))
                    .pressableScale(onClick = ::dismissSmoothly),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.image_close),
                    tint = if (dark) WinTextPrimary else WinLightTextPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
