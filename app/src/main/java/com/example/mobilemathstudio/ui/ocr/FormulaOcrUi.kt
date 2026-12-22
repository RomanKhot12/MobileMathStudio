package com.example.mobilemathstudio.ui.ocr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mobilemathstudio.R
import com.example.mobilemathstudio.math.LatexImporter
import com.example.mobilemathstudio.ocr.DownloadProgress
import com.example.mobilemathstudio.ocr.InstallProgress
import com.example.mobilemathstudio.ocr.NormCrop
import com.example.mobilemathstudio.ocr.OcrResult
import com.example.mobilemathstudio.ocr.rotateCropClockwise
import com.example.mobilemathstudio.ui.math.StructuredMathView
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun OcrInstallDialog(
    busy: Boolean,
    progress: InstallProgress?,
    download: DownloadProgress?,
    error: String?,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onCancelDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.ocr_install_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.ocr_install_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (busy) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text(
                            text = when (download) {
                                is DownloadProgress.Downloading -> stringResource(
                                    R.string.ocr_progress_download,
                                    download.percent,
                                    download.copied / (1024.0 * 1024.0),
                                    if (download.total > 0L) download.total / (1024.0 * 1024.0) else 22.06,
                                )
                                DownloadProgress.Verifying -> stringResource(R.string.ocr_progress_verify)
                                DownloadProgress.Unpacking -> stringResource(R.string.ocr_progress_unpack)
                                null -> stringResource(
                                    when (progress) {
                                        InstallProgress.Verifying -> R.string.ocr_progress_verify
                                        InstallProgress.Unpacking -> R.string.ocr_progress_unpack
                                        else -> R.string.ocr_progress_copy
                                    },
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (!error.isNullOrBlank()) {
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Column {
                TextButton(onClick = onDownload, enabled = !busy) {
                    Text(stringResource(R.string.ocr_download_model))
                }
                TextButton(onClick = onInstall, enabled = !busy) {
                    Text(stringResource(R.string.ocr_install_zip))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = { if (busy && download != null) onCancelDownload() else onDismiss() },
                enabled = !busy || download != null,
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun FormulaCropScreen(
    bitmap: Bitmap,
    recognizing: Boolean,
    error: String?,
    onCancel: () -> Unit,
    onRecognize: (Bitmap) -> Unit,
    onCropTooSmall: () -> Unit = {},
) {
    BackHandler(onBack = onCancel)
    val density = LocalDensity.current
    var image by remember(bitmap) { mutableStateOf(bitmap) }
    var rotating by remember { mutableStateOf(false) }
    var left by remember { mutableFloatStateOf(0.08f) }
    var top by remember { mutableFloatStateOf(0.18f) }
    var right by remember { mutableFloatStateOf(0.92f) }
    var bottom by remember { mutableFloatStateOf(0.82f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val latestImage = rememberUpdatedState(image)
    androidx.compose.runtime.DisposableEffect(bitmap) {
        onDispose {
            val current = latestImage.value
            if (current !== bitmap && !current.isRecycled) current.recycle()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .statusBarsPadding(),
            ) {
                val boxW = constraints.maxWidth.toFloat()
                val boxH = constraints.maxHeight.toFloat()
                val imageRect = remember(boxW, boxH, image.width, image.height) {
                    fitRect(boxW, boxH, image.width.toFloat(), image.height.toFloat())
                }
                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = stringResource(R.string.ocr_crop_image),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                val crop = Rect(
                    left = imageRect.left + left * imageRect.width,
                    top = imageRect.top + top * imageRect.height,
                    right = imageRect.left + right * imageRect.width,
                    bottom = imageRect.top + bottom * imageRect.height,
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dim = Color.Black.copy(alpha = 0.55f)
                    drawRect(dim, topLeft = Offset.Zero, size = Size(size.width, crop.top))
                    drawRect(dim, topLeft = Offset(0f, crop.bottom), size = Size(size.width, size.height - crop.bottom))
                    drawRect(dim, topLeft = Offset(0f, crop.top), size = Size(crop.left, crop.height))
                    drawRect(dim, topLeft = Offset(crop.right, crop.top), size = Size(size.width - crop.right, crop.height))
                    drawRect(
                        color = Color.White,
                        topLeft = Offset(crop.left, crop.top),
                        size = Size(crop.width, crop.height),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
                val handle = 22.dp
                val handlePx = with(density) { handle.toPx() }
                CropHandle(crop.left, crop.top, handle, handlePx) { dx, dy ->
                    left = (left + dx / imageRect.width).coerceIn(0f, right - 0.08f)
                    top = (top + dy / imageRect.height).coerceIn(0f, bottom - 0.08f)
                }
                CropHandle(crop.right, crop.top, handle, handlePx) { dx, dy ->
                    right = (right + dx / imageRect.width).coerceIn(left + 0.08f, 1f)
                    top = (top + dy / imageRect.height).coerceIn(0f, bottom - 0.08f)
                }
                CropHandle(crop.left, crop.bottom, handle, handlePx) { dx, dy ->
                    left = (left + dx / imageRect.width).coerceIn(0f, right - 0.08f)
                    bottom = (bottom + dy / imageRect.height).coerceIn(top + 0.08f, 1f)
                }
                CropHandle(crop.right, crop.bottom, handle, handlePx) { dx, dy ->
                    right = (right + dx / imageRect.width).coerceIn(left + 0.08f, 1f)
                    bottom = (bottom + dy / imageRect.height).coerceIn(top + 0.08f, 1f)
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF121212))
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.ocr_crop_hint),
                    color = Color.White.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (!error.isNullOrBlank()) {
                    Text(text = error, color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodySmall)
                }
                TextButton(
                    onClick = {
                        if (rotating || recognizing) return@TextButton
                        rotating = true
                        val source = image
                        scope.launch {
                            val rotated = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                rotateBitmapClockwise(source)
                            }
                            val next = rotateCropClockwise(NormCrop(left, top, right, bottom))
                            if (image !== bitmap && image !== rotated) image.recycle()
                            image = rotated
                            left = next.left
                            top = next.top
                            right = next.right
                            bottom = next.bottom
                            rotating = false
                        }
                    },
                    enabled = !recognizing && !rotating,
                ) {
                    Text(stringResource(R.string.ocr_rotate), color = Color.White)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(onClick = onCancel, enabled = !recognizing, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.action_cancel), color = Color.White)
                    }
                    Button(
                        onClick = {
                            val cropped = cropBitmap(image, left, top, right, bottom)
                            if (cropped == null) onCropTooSmall() else onRecognize(cropped)
                        },
                        enabled = !recognizing,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (recognizing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text(stringResource(R.string.ocr_recognize))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CropHandle(
    x: Float,
    y: Float,
    handle: androidx.compose.ui.unit.Dp,
    handlePx: Float,
    onDrag: (Float, Float) -> Unit,
) {
    val latestDrag = rememberUpdatedState(onDrag)
    Box(
        modifier = Modifier
            .offset {
                IntOffset((x - handlePx / 2f).roundToInt(), (y - handlePx / 2f).roundToInt())
            }
            .size(handle)
            .clip(CircleShape)
            .background(Color.White)
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    latestDrag.value(drag.x, drag.y)
                }
            },
    )
}

@Composable
fun FormulaOcrResultScreen(
    result: OcrResult,
    onInsert: (String) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    var latex by remember(result.latex) { mutableStateOf(result.latex) }
    var preview by remember { mutableStateOf<LatexImporter.Imported?>(null) }
    androidx.compose.runtime.LaunchedEffect(latex) {
        if (latex.isBlank()) {
            preview = null
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(90)
        preview = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { LatexImporter.import(latex) }.getOrNull()
        }
    }
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = stringResource(R.string.ocr_result_title),
            style = MaterialTheme.typography.headlineSmall,
            color = scheme.onSurface,
        )
        Text(
            text = stringResource(R.string.ocr_elapsed, formatSeconds(result.elapsedMs)),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp, max = 180.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(scheme.surfaceContainerHigh)
                .horizontalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            Column(modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true)) {
                preview?.documents?.forEach { doc ->
                    StructuredMathView(
                        document = doc,
                        focused = false,
                        textColor = scheme.onSurface,
                        fontSize = 22.sp,
                    )
                }
            }
        }
        OutlinedTextField(
            value = latex,
            onValueChange = { latex = it },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            label = { Text(stringResource(R.string.ocr_latex_field)) },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(onClick = onClose) { Text(stringResource(R.string.ocr_close)) }
            TextButton(
                onClick = { copyLatex(context, latex) },
                enabled = latex.isNotBlank(),
            ) { Text(stringResource(R.string.ocr_copy_latex)) }
            Button(
                onClick = { onInsert(latex.trim()) },
                enabled = latex.isNotBlank(),
                modifier = Modifier.weight(1f),
            ) { Text(stringResource(R.string.ocr_insert_canvas)) }
        }
    }
}

fun decodeOcrBitmap(context: Context, uri: Uri, maxDim: Int = 2048): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    val longest = max(bounds.outWidth, bounds.outHeight)
    while (longest / sample > maxDim) sample *= 2
    val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
        BitmapFactory.decodeStream(input, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: return null
    val oriented = applyExif(context, uri, decoded)
    return if (oriented.config == Bitmap.Config.ARGB_8888) {
        oriented
    } else {
        oriented.copy(Bitmap.Config.ARGB_8888, false).also {
            if (it !== oriented) oriented.recycle()
        }
    }
}

private fun applyExif(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
    val rotation = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            when (ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                ExifInterface.ORIENTATION_TRANSPOSE -> 90f
                ExifInterface.ORIENTATION_TRANSVERSE -> 270f
                else -> 0f
            }
        } ?: 0f
    }.getOrDefault(0f)
    if (rotation == 0f) return bitmap
    val matrix = Matrix().apply { postRotate(rotation) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
        if (it !== bitmap) bitmap.recycle()
    }
}

private fun rotateBitmapClockwise(source: Bitmap): Bitmap {
    val matrix = Matrix().apply { postRotate(90f) }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

private fun cropBitmap(source: Bitmap, left: Float, top: Float, right: Float, bottom: Float): Bitmap? {
    val x = (left * source.width).roundToInt().coerceIn(0, source.width - 1)
    val y = (top * source.height).roundToInt().coerceIn(0, source.height - 1)
    val r = (right * source.width).roundToInt().coerceIn(x + 1, source.width)
    val b = (bottom * source.height).roundToInt().coerceIn(y + 1, source.height)
    val w = r - x
    val h = b - y
    if (w < 8 || h < 8) return null
    return Bitmap.createBitmap(source, x, y, w, h)
}

private fun fitRect(boxW: Float, boxH: Float, imageW: Float, imageH: Float): Rect {
    val scale = min(boxW / imageW, boxH / imageH)
    val w = imageW * scale
    val h = imageH * scale
    val left = (boxW - w) / 2f
    val top = (boxH - h) / 2f
    return Rect(left, top, left + w, top + h)
}

private fun formatSeconds(elapsedMs: Long): String {
    val seconds = elapsedMs / 1000.0
    return if (seconds < 10) "%.1f".format(seconds) else "%.0f".format(seconds)
}

private fun copyLatex(context: Context, latex: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("LaTeX", latex))
}
