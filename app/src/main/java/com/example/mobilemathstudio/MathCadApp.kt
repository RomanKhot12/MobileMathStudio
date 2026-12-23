package com.example.mobilemathstudio

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.mobilemathstudio.math.CasWorker
import com.example.mobilemathstudio.ocr.DownloadProgress
import com.example.mobilemathstudio.ocr.OcrSyncResult
import com.example.mobilemathstudio.ocr.InstallProgress
import com.example.mobilemathstudio.ocr.OcrEngine
import com.example.mobilemathstudio.ocr.OcrModelManager
import com.example.mobilemathstudio.ocr.OcrResult
import com.example.mobilemathstudio.performance.GlassQuality
import com.example.mobilemathstudio.performance.rememberPerformanceMonitor
import com.example.mobilemathstudio.performance.rememberPerformanceSnapshot
import com.example.mobilemathstudio.persistence.AppStore
import com.example.mobilemathstudio.persistence.PersistedCanvas
import com.example.mobilemathstudio.ui.canvas.TypeCanvasState
import com.example.mobilemathstudio.ui.components.CanvasImageStorage
import com.example.mobilemathstudio.ui.components.FloatingTopBar
import com.example.mobilemathstudio.ui.components.LatexImportDialog
import com.example.mobilemathstudio.ui.components.MathCadWorksheetRibbon
import com.example.mobilemathstudio.ui.components.NoteEditDialog
import com.example.mobilemathstudio.ui.export.ExportScreen
import com.example.mobilemathstudio.ui.glass.liquidGlassBackdropSource
import com.example.mobilemathstudio.ui.glass.rememberLiquidGlassBackdropState
import com.example.mobilemathstudio.ui.keyboard.KeyAction
import com.example.mobilemathstudio.ui.keyboard.MathKeyboard
import com.example.mobilemathstudio.ui.ocr.FormulaCropScreen
import com.example.mobilemathstudio.ui.ocr.FormulaOcrResultScreen
import com.example.mobilemathstudio.ui.ocr.OcrInstallDialog
import com.example.mobilemathstudio.ui.ocr.decodeOcrBitmap
import com.example.mobilemathstudio.ui.onboarding.OnboardingOverlay
import com.example.mobilemathstudio.ui.screens.CanvasItem
import com.example.mobilemathstudio.ui.screens.CanvasManagerContent
import com.example.mobilemathstudio.ui.screens.SettingsPanel
import com.example.mobilemathstudio.ui.screens.TypeModeWorkspace
import com.example.mobilemathstudio.ui.theme.LocalIsDarkTheme
import com.example.mobilemathstudio.ui.theme.MathCadTheme
import com.example.mobilemathstudio.ui.theme.WinBlack
import com.example.mobilemathstudio.ui.theme.WinCanvas
import com.example.mobilemathstudio.ui.theme.WinDanger
import com.example.mobilemathstudio.ui.theme.WinLightCanvas
import com.example.mobilemathstudio.ui.theme.WinLightDanger
import com.example.mobilemathstudio.ui.theme.WinLightTextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MathCadApp() {
    val context = LocalContext.current
    val store = remember { AppStore(context) }
    val initial = remember { store.load() }

    var settings by remember { mutableStateOf(initial.settings) }
    var canvases by remember {
        mutableStateOf(
            pinnedFirst(
                initial.canvases.map { it.item }.ifEmpty {
                    listOf(
                        CanvasItem("default", context.getString(R.string.canvas_default_name), "Just now"),
                    )
                },
            ),
        )
    }
    var activeCanvasId by remember { mutableStateOf(initial.activeCanvasId) }
    var showCanvasSheet by remember { mutableStateOf(false) }
    var showLatexImport by remember { mutableStateOf(false) }
    val ocrManager = remember { OcrModelManager(context) }
    var ocrEngine by remember { mutableStateOf<OcrEngine?>(null) }
    var ocrInstalled by remember { mutableStateOf(ocrManager.isInstalled()) }
    var ocrSizeLabel by remember { mutableStateOf(formatOcrSize(ocrManager.unpackedBytes())) }
    var ocrVersion by remember { mutableStateOf(ocrManager.installedVersion()) }
    var ocrSyncMessage by remember { mutableStateOf<String?>(null) }
    var showOcrInstall by remember { mutableStateOf(false) }
    var ocrInstallBusy by remember { mutableStateOf(false) }
    var ocrInstallProgress by remember { mutableStateOf<InstallProgress?>(null) }
    var ocrDownloadProgress by remember { mutableStateOf<DownloadProgress?>(null) }
    var ocrDownloadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var ocrInstallError by remember { mutableStateOf<String?>(null) }
    var ocrBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var ocrRecognizing by remember { mutableStateOf(false) }
    var ocrCropError by remember { mutableStateOf<String?>(null) }
    var ocrResult by remember { mutableStateOf<OcrResult?>(null) }
    var showNewNoteDialog by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var onboardingDone by remember { mutableStateOf(initial.onboardingDone) }

    val typeCanvas = remember { TypeCanvasState() }
    val canvasCache = remember {
        mutableStateMapOf<String, PersistedCanvas>().also { map ->
            initial.canvases.forEach { map[it.item.id] = it }
        }
    }
    var restored by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!restored) {
            val snap = canvasCache[activeCanvasId] ?: canvasCache.values.firstOrNull()
            if (snap != null) {
                typeCanvas.restore(snap.cells, Offset(snap.panX, snap.panY), snap.zoom, snap.wires)
            }
            restored = true
        }
    }

    LaunchedEffect(Unit) {
        // Let the first frames and the restore settle before loading Symja.
        withFrameNanos { }
        delay(1200)
        CasWorker.warmUpInBackground()
    }

    val performanceMonitor = rememberPerformanceMonitor()
    val performance = rememberPerformanceSnapshot(settings.performanceMode, performanceMonitor)
    typeCanvas.animationsEnabled =
        !settings.liquidGlassEnabled || performance.animationsEnabled
    val drawerState = rememberDrawerState(initialValue = androidx.compose.material3.DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val lifecycleOwner = LocalLifecycleOwner.current

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { pickedUri ->
        if (pickedUri != null) {
            scope.launch {
                val imported = CanvasImageStorage.importPickedImage(context, pickedUri)
                if (imported != null) {
                    typeCanvas.createImageCell(uri = imported.first, aspectRatio = imported.second)
                }
            }
        }
    }
    val launchImagePicker: () -> Unit = {
        CrashGuard.run {
            imagePicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }
    }

    fun refreshOcrStatus() {
        ocrInstalled = ocrManager.isInstalled()
        ocrSizeLabel = formatOcrSize(ocrManager.unpackedBytes())
        ocrVersion = ocrManager.installedVersion()
    }

    val ocrZipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { pickedUri ->
        if (pickedUri == null) return@rememberLauncherForActivityResult
        ocrInstallBusy = true
        ocrInstallError = null
        scope.launch {
            val installed = ocrManager.installFromUri(pickedUri) { phase ->
                scope.launch { ocrInstallProgress = phase }
            }
            ocrInstallBusy = false
            ocrInstallProgress = null
            installed.fold(
                onSuccess = {
                    ocrEngine?.close()
                    ocrEngine = null
                    refreshOcrStatus()
                    showOcrInstall = false
                },
                onFailure = { error ->
                    ocrInstallError = error.message ?: error.toString()
                    showOcrInstall = true
                },
            )
        }
    }
    val launchOcrZipPicker: () -> Unit = {
        CrashGuard.run {
            ocrZipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
        }
    }

    val ocrImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { pickedUri ->
        if (pickedUri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = withContext(Dispatchers.IO) { decodeOcrBitmap(context, pickedUri) }
            if (decoded == null) {
                ocrCropError = context.getString(R.string.ocr_error_image)
            } else {
                ocrBitmap?.recycle()
                ocrBitmap = decoded
                ocrCropError = null
                ocrResult = null
            }
        }
    }
    val launchOcrFlow: () -> Unit = {
        if (!ocrManager.isInstalled()) {
            ocrInstallError = null
            showOcrInstall = true
        } else {
            CrashGuard.run {
                ocrImagePicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            }
        }
    }

    val latestOcrEngine = rememberUpdatedState(ocrEngine)
    val latestOcrBitmap = rememberUpdatedState(ocrBitmap)
    DisposableEffect(Unit) {
        onDispose {
            latestOcrEngine.value?.close()
            latestOcrBitmap.value?.recycle()
        }
    }

    typeCanvas.mathCadMode = settings.experimentalMathCad
    typeCanvas.snapToGrid = settings.experimentalMathCad && settings.mathCadSnapGrid

    fun cacheActive() {
        val meta = canvases.firstOrNull { it.id == activeCanvasId }
            ?: CanvasItem(activeCanvasId, context.getString(R.string.canvas_default_name), "Just now")
        canvasCache[activeCanvasId] = PersistedCanvas(
            item = meta.copy(updatedLabel = "Just now"),
            cells = typeCanvas.snapshotCells(),
            panX = typeCanvas.pan.x,
            panY = typeCanvas.pan.y,
            zoom = typeCanvas.zoom,
            wires = typeCanvas.wires,
        )
    }

    fun persistNow() {
        CrashGuard.run {
            cacheActive()
            store.save(
                settings = settings,
                activeCanvasId = activeCanvasId,
                // The `canvases` list owns name/pin/order; the cache only owns content.
                canvases = canvases.map { item ->
                    canvasCache[item.id]?.copy(item = item)
                        ?: PersistedCanvas(item = item, cells = emptyList())
                },
                onboardingDone = onboardingDone,
            )
        }
    }

    LaunchedEffect(
        settings, activeCanvasId, typeCanvas.cells, typeCanvas.wires, typeCanvas.pan,
        typeCanvas.zoom, onboardingDone, canvases,
    ) {
        if (!restored) return@LaunchedEffect
        delay(700)
        persistNow()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_PAUSE) {
                persistNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            persistNow()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(typeCanvas.isKeyboardVisible, typeCanvas.cells) {
        if (typeCanvas.isKeyboardVisible) performanceMonitor.notifyInteraction()
    }

    BackHandler(
        enabled = drawerState.isOpen || typeCanvas.hasFocus ||
            typeCanvas.menuCellId != null || typeCanvas.cells.any { it.systemMenuOpen } ||
            typeCanvas.selection != null ||
            !onboardingDone,
    ) {
        when {
            !onboardingDone -> {
                onboardingDone = true
                store.markOnboardingDone()
            }
            drawerState.isOpen -> scope.launch { drawerState.close() }
            typeCanvas.selection != null -> typeCanvas.clearSelection()
            typeCanvas.menuCellId != null -> typeCanvas.dismissMenu()
            typeCanvas.cells.any { it.systemMenuOpen } -> typeCanvas.dismissAllSystemMenus()
            typeCanvas.hasFocus -> typeCanvas.clearFocus()
        }
    }

    MathCadTheme(
        themeMode = settings.themeMode,
        accentColor = settings.accentColor,
        performance = performance,
        answerLayout = settings.answerLayout,
        setLayout = settings.setLayout,
        decimalPlaces = settings.decimalPlaces,
        language = settings.language,
        liquidGlassEnabled = settings.liquidGlassEnabled,
        liquidGlassBlurDp = settings.liquidGlassBlurDp,
        liquidGlassMirrorStrength = settings.liquidGlassMirrorStrength,
        pixelPalette = settings.pixelPalette,
    ) {
        val canvasBg = androidx.compose.material3.MaterialTheme.colorScheme.surface
        val backdropState = rememberLiquidGlassBackdropState(opaqueGroundColor = canvasBg)
        // Live glass surfaces (top bar, drawer, keyboard dock, pills) refract pan, zoom & editing.
        backdropState.redrawObserver = {
            @Suppress("UNUSED_EXPRESSION")
            typeCanvas.pan
            @Suppress("UNUSED_EXPRESSION")
            typeCanvas.zoom
            @Suppress("UNUSED_EXPRESSION")
            typeCanvas.cells
        }
        val captureBackdrop = settings.liquidGlassEnabled && performance.glassQuality != GlassQuality.Scrim

        androidx.compose.runtime.CompositionLocalProvider(
            com.example.mobilemathstudio.ui.theme.LocalLiquidGlassBackdrop provides backdropState,
        ) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = drawerState.isOpen,
            scrimColor = if (settings.liquidGlassEnabled) {
                Color.Black.copy(alpha = 0.22f)
            } else {
                androidx.compose.material3.DrawerDefaults.scrimColor
            },
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = Color.Transparent,
                    drawerContentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                    windowInsets = androidx.compose.foundation.layout.WindowInsets(0),
                ) {
                    SettingsPanel(
                        settings = settings,
                        performance = performance,
                        onSettingsChange = { settings = it },
                        backdropState = backdropState,
                        ocrInstalled = ocrInstalled,
                        ocrSizeLabel = ocrSizeLabel,
                        ocrBusy = ocrInstallBusy,
                        ocrVersion = ocrVersion,
                        ocrSyncMessage = ocrSyncMessage,
                        ocrDownloadPercent = (ocrDownloadProgress as? DownloadProgress.Downloading)?.percent,
                        ocrDownloadLabel = (ocrDownloadProgress as? DownloadProgress.Downloading)?.let { progress ->
                            context.getString(
                                R.string.ocr_progress_download,
                                progress.percent,
                                progress.copied / (1024.0 * 1024.0),
                                if (progress.total > 0L) progress.total / (1024.0 * 1024.0) else 22.06,
                            )
                        },
                        onSyncOcr = {
                            ocrInstallBusy = true
                            ocrSyncMessage = null
                            ocrDownloadJob = scope.launch {
                                val synced = ocrManager.syncFromGithub { phase ->
                                    scope.launch { ocrDownloadProgress = phase }
                                }
                                ocrInstallBusy = false
                                ocrDownloadProgress = null
                                synced.fold(
                                    onSuccess = { result ->
                                        when (result) {
                                            is OcrSyncResult.UpToDate -> {
                                                ocrSyncMessage = context.getString(
                                                    R.string.settings_ocr_latest,
                                                    result.version,
                                                )
                                            }
                                            is OcrSyncResult.Updated -> {
                                                ocrEngine?.close()
                                                ocrEngine = null
                                                refreshOcrStatus()
                                                ocrSyncMessage = context.getString(
                                                    R.string.settings_ocr_updated,
                                                    result.version,
                                                )
                                            }
                                        }
                                    },
                                    onFailure = { error ->
                                        ocrSyncMessage = error.message
                                            ?: context.getString(R.string.settings_ocr_sync_failed)
                                    },
                                )
                            }
                        },
                        onCancelOcr = {
                            ocrManager.cancelDownload()
                            ocrDownloadJob?.cancel()
                        },
                        onInstallOcr = {
                            ocrInstallError = null
                            showOcrInstall = true
                        },
                        onDownloadOcr = {
                            ocrInstallError = null
                            showOcrInstall = true
                        },
                        onDeleteOcr = {
                            scope.launch {
                                ocrEngine?.close()
                                ocrEngine = null
                                ocrManager.deleteModel()
                                refreshOcrStatus()
                            }
                        },
                    )
                }
            },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(canvasBg),
            ) {
                val density = LocalDensity.current
                val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                var topBarHeightDp by remember { mutableStateOf(76.dp) }
                var keyboardHeightDp by remember { mutableStateOf(340.dp) }
                val topBarInsetDp = (topBarHeightDp - statusTopDp).coerceAtLeast(72.dp).value
                // The keyboard slides on its own layer. The canvas inset snaps once,
                // so a hide/show does not remeasure every formula on every frame.
                val bottomInsetDp = if (typeCanvas.isKeyboardVisible) keyboardHeightDp else 0.dp

                // Live workspace captured as the shared Liquid Glass backdrop (skipped in Scrim).
                // The outer Box spans the full screen so FloatingTopBar and MathKeyboard share
                // one unified backdrop coordinate space, while the inner Box keeps cards clipped
                // cleanly below the system status bar.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(canvasBg)
                        .liquidGlassBackdropSource(
                            state = backdropState,
                            captureEnabled = captureBackdrop,
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .clipToBounds(),
                    ) {
                        TypeModeWorkspace(
                            state = typeCanvas,
                            bottomInsetDp = bottomInsetDp.value,
                            topInsetDp = topBarInsetDp,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            val height = with(density) { coords.size.height.toDp() }
                            if (height > 40.dp) topBarHeightDp = height
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    FloatingTopBar(
                        backdropState = backdropState,
                        settingsOpen = drawerState.isOpen,
                        onOpenSettings = { scope.launch { drawerState.open() } },
                        onOpenCanvasManager = { showCanvasSheet = true },
                        onImportLatex = { showLatexImport = true },
                        onInsertImage = launchImagePicker,
                        onRecognizeFormula = launchOcrFlow,
                        onExport = {
                            typeCanvas.clearFocus()
                            showExport = true
                        },
                    )
                    if (settings.experimentalMathCad) {
                        val sheetDefinitions = remember(typeCanvas.cells, typeCanvas.wires) {
                            com.example.mobilemathstudio.math.worksheet.WorksheetEngine.collectSheetDefinitions(
                                cells = typeCanvas.cells
                                    .filter { it.kind == com.example.mobilemathstudio.ui.canvas.CellKind.Formula }
                                    .map { c ->
                                        com.example.mobilemathstudio.math.worksheet.WorksheetEngine.CellInput(
                                            id = c.id,
                                            x = c.position.x,
                                            y = c.position.y,
                                            text = c.document.toLinear().trim(),
                                            cachedExact = c.resultExact,
                                        )
                                    },
                                wires = typeCanvas.wires,
                            )
                        }
                        MathCadWorksheetRibbon(
                            definitions = sheetDefinitions,
                            onAddNote = { showNewNoteDialog = true },
                            onJumpToCell = { cellId -> typeCanvas.focus(cellId) },
                            modifier = Modifier
                                .align(Alignment.End)
                                .padding(end = 16.dp, top = 2.dp),
                        )
                    }
                }

                typeCanvas.numberDomain = settings.numberDomain
                val latestSettings = rememberUpdatedState(settings)
                val clearCanvasRequest = rememberUpdatedState<() -> Unit>({ showClearConfirm = true })
                val onKeyboardAction = remember(typeCanvas, scope, performanceMonitor) {
                    { action: com.example.mobilemathstudio.ui.keyboard.KeyAction ->
                        performanceMonitor.notifyInteraction()
                        when (action) {
                            is com.example.mobilemathstudio.ui.keyboard.KeyAction.Insert ->
                                typeCanvas.insert(action.token, action.cursorBack)
                            is com.example.mobilemathstudio.ui.keyboard.KeyAction.InsertExponent ->
                                typeCanvas.insertExponent(action.token)
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.InsertFraction ->
                                typeCanvas.insertFraction()
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.InsertPower ->
                                typeCanvas.insertPower()
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.InsertSubscript ->
                                typeCanvas.insertSubscript()
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.InsertSqrt ->
                                typeCanvas.insertSqrt()
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.InsertNthRoot ->
                                typeCanvas.insertNthRoot()
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.InsertSystem ->
                                scope.launch { typeCanvas.createOrWrapSystem() }.let { }
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.ConfirmSlot ->
                                typeCanvas.confirmNestedSlot()
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.Backspace ->
                                typeCanvas.backspace()
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.ClearAll ->
                                typeCanvas.clearAll()
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.ClearCanvas ->
                                clearCanvasRequest.value()
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.Undo ->
                                typeCanvas.undo()
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.Redo ->
                                typeCanvas.redo()
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.CursorLeft ->
                                typeCanvas.moveCursor(-1)
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.CursorRight ->
                                typeCanvas.moveCursor(1)
                            com.example.mobilemathstudio.ui.keyboard.KeyAction.Submit ->
                                scope.launch { typeCanvas.submitFocused() }.let { }
                            else -> Unit
                        }
                    }
                }
                val onNumberDomain = remember {
                    { domain: com.example.mobilemathstudio.settings.NumberDomain ->
                        typeCanvas.numberDomain = domain
                        settings = latestSettings.value.copy(numberDomain = domain)
                    }
                }
                val onCollapseKeyboard = remember(typeCanvas) { { typeCanvas.collapseKeyboard() } }
                MathKeyboard(
                    visible = typeCanvas.isKeyboardVisible,
                    numberDomain = settings.numberDomain,
                    onNumberDomain = onNumberDomain,
                    showPageButtons = settings.showKeyboardPageKeys,
                    mathCadMode = settings.experimentalMathCad,
                    nestedSlot = typeCanvas.isInNestedSlot,
                    canUndo = typeCanvas.canUndo,
                    canRedo = typeCanvas.canRedo,
                    onCollapse = onCollapseKeyboard,
                    backdropState = backdropState,
                    onAction = onKeyboardAction,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onGloballyPositioned { coords ->
                            val height = with(density) { coords.size.height.toDp() }
                            if (height > 80.dp) keyboardHeightDp = height
                        },
                )

                if (showClearConfirm) {
                    AlertDialog(
                        onDismissRequest = { showClearConfirm = false },
                        title = { Text(stringResource(R.string.clear_canvas_title)) },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    showClearConfirm = false
                                    typeCanvas.clearCanvas()
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.clear_canvas_confirm),
                                    color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showClearConfirm = false }) {
                                Text(stringResource(R.string.action_cancel))
                            }
                        },
                    )
                }

                if (!onboardingDone) {
                    OnboardingOverlay(
                        onFinished = {
                            onboardingDone = true
                            store.markOnboardingDone()
                        },
                    )
                }
            }
        }

        if (showCanvasSheet) {
            val scheme = androidx.compose.material3.MaterialTheme.colorScheme
            ModalBottomSheet(
                onDismissRequest = { showCanvasSheet = false },
                sheetState = sheetState,
                containerColor = scheme.surfaceContainerLow,
                contentColor = scheme.onSurface,
            ) {
                CanvasManagerContent(
                    canvases = canvases,
                    activeId = activeCanvasId,
                    onSelect = { item ->
                        cacheActive()
                        activeCanvasId = item.id
                        val loaded = canvasCache[item.id]
                        typeCanvas.restore(
                            cells = loaded?.cells.orEmpty(),
                            pan = Offset(loaded?.panX ?: 0f, loaded?.panY ?: 0f),
                            zoom = loaded?.zoom ?: 1f,
                            wires = loaded?.wires.orEmpty(),
                        )
                        showCanvasSheet = false
                    },
                    onCreate = { name ->
                        cacheActive()
                        val item = CanvasItem(
                            id = UUID.randomUUID().toString(),
                            name = name,
                            updatedLabel = "Just now",
                        )
                        canvases = pinnedFirst(listOf(item) + canvases)
                        canvasCache[item.id] = PersistedCanvas(item = item, cells = emptyList())
                        activeCanvasId = item.id
                        typeCanvas.restore(emptyList(), Offset.Zero)
                        showCanvasSheet = false
                    },
                    onRename = { item, name ->
                        if (name.isNotEmpty()) {
                            canvases = canvases.map {
                                if (it.id == item.id) it.copy(name = name) else it
                            }
                        }
                    },
                    onDuplicate = { item ->
                        if (item.id == activeCanvasId) cacheActive()
                        val source = canvasCache[item.id]
                        val copy = CanvasItem(
                            id = UUID.randomUUID().toString(),
                            name = context.getString(R.string.canvas_copy_suffix, item.name),
                            updatedLabel = "Just now",
                        )
                        canvasCache[copy.id] = PersistedCanvas(
                            item = copy,
                            cells = source?.cells.orEmpty().map {
                                it.copy(
                                    id = UUID.randomUUID().toString(),
                                    selected = false,
                                    systemMenuOpen = false,
                                )
                            },
                            panX = source?.panX ?: 0f,
                            panY = source?.panY ?: 0f,
                            zoom = source?.zoom ?: 1f,
                        )
                        canvases = pinnedFirst(
                            canvases.flatMap { if (it.id == item.id) listOf(it, copy) else listOf(it) },
                        )
                    },
                    onTogglePin = { item ->
                        canvases = pinnedFirst(
                            canvases.map { if (it.id == item.id) it.copy(pinned = !it.pinned) else it },
                        )
                    },
                    onDelete = { item ->
                        canvasCache.remove(item.id)
                        val remaining = canvases.filterNot { it.id == item.id }
                        if (remaining.isEmpty()) {
                            val fresh = CanvasItem(
                                id = UUID.randomUUID().toString(),
                                name = context.getString(R.string.canvas_default_name),
                                updatedLabel = "Just now",
                            )
                            canvases = listOf(fresh)
                            canvasCache[fresh.id] = PersistedCanvas(item = fresh, cells = emptyList())
                            activeCanvasId = fresh.id
                            typeCanvas.restore(emptyList(), Offset.Zero)
                        } else {
                            canvases = remaining
                            if (item.id == activeCanvasId) {
                                val next = remaining.first()
                                activeCanvasId = next.id
                                val loaded = canvasCache[next.id]
                                typeCanvas.restore(
                                    cells = loaded?.cells.orEmpty(),
                                    pan = Offset(loaded?.panX ?: 0f, loaded?.panY ?: 0f),
                                    zoom = loaded?.zoom ?: 1f,
                                    wires = loaded?.wires.orEmpty(),
                                )
                            }
                        }
                    },
                    rootModifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (showNewNoteDialog) {
            NoteEditDialog(
                initialText = "",
                initialHeading = false,
                onDismiss = { showNewNoteDialog = false },
                onConfirm = { text, heading ->
                    showNewNoteDialog = false
                    scope.launch { typeCanvas.createNoteCell(text = text, isHeading = heading) }
                },
            )
        }

        if (showLatexImport) {
            LatexImportDialog(
                onDismiss = { showLatexImport = false },
                onImport = { latex ->
                    showLatexImport = false
                    scope.launch { typeCanvas.importLatex(latex) }
                },
            )
        }

        if (showOcrInstall) {
            OcrInstallDialog(
                busy = ocrInstallBusy,
                progress = ocrInstallProgress,
                download = ocrDownloadProgress,
                error = ocrInstallError,
                onDownload = {
                    ocrInstallBusy = true
                    ocrInstallError = null
                    ocrDownloadJob = scope.launch {
                        val installed = ocrManager.downloadAndInstall { phase ->
                            scope.launch { ocrDownloadProgress = phase }
                        }
                        ocrInstallBusy = false
                        ocrDownloadProgress = null
                        installed.fold(
                            onSuccess = {
                                ocrEngine?.close()
                                ocrEngine = null
                                refreshOcrStatus()
                                showOcrInstall = false
                            },
                            onFailure = { error ->
                                ocrInstallError = error.message ?: error.toString()
                                showOcrInstall = true
                            },
                        )
                    }
                },
                onInstall = launchOcrZipPicker,
                onCancelDownload = {
                    ocrManager.cancelDownload()
                    ocrDownloadJob?.cancel()
                },
                onDismiss = { if (!ocrInstallBusy) showOcrInstall = false },
            )
        }

        val cropBitmap = ocrBitmap
        if (cropBitmap != null && ocrResult == null) {
            FormulaCropScreen(
                bitmap = cropBitmap,
                recognizing = ocrRecognizing,
                error = ocrCropError,
                onCancel = {
                    if (!ocrRecognizing) {
                        cropBitmap.recycle()
                        ocrBitmap = null
                        ocrCropError = null
                    }
                },
                onCropTooSmall = { ocrCropError = context.getString(R.string.ocr_error_crop) },
                onRecognize = { cropped ->
                    ocrRecognizing = true
                    ocrCropError = null
                    scope.launch {
                        val engine = ocrEngine ?: OcrEngine(ocrManager.modelDir).also { ocrEngine = it }
                        val recognized = engine.recognize(cropped)
                        cropped.recycle()
                        ocrRecognizing = false
                        recognized.fold(
                            onSuccess = { ocrResult = it },
                            onFailure = { error ->
                                ocrCropError = error.message ?: context.getString(R.string.ocr_error_recognize)
                            },
                        )
                    }
                },
            )
        }

        val recognized = ocrResult
        if (recognized != null) {
            FormulaOcrResultScreen(
                result = recognized,
                onInsert = { latex ->
                    ocrResult = null
                    ocrBitmap?.recycle()
                    ocrBitmap = null
                    scope.launch { typeCanvas.importLatex(latex) }
                },
                onClose = {
                    ocrResult = null
                    ocrBitmap?.recycle()
                    ocrBitmap = null
                },
            )
        }

        if (showExport) {
            ExportScreen(
                cells = typeCanvas.cells,
                sizeOf = { typeCanvas.sizeOf(it) },
                canvasName = canvases.firstOrNull { it.id == activeCanvasId }?.name
                    ?: context.getString(R.string.canvas_default_name),
                wires = typeCanvas.wires,
                onClose = { showExport = false },
            )
        }
        }
    }
}

/** Stable sort keeping pinned canvases on top without reshuffling the rest. */
private fun pinnedFirst(items: List<CanvasItem>): List<CanvasItem> =
    items.sortedByDescending { it.pinned }

private fun formatOcrSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 10.0) "%.0f MB".format(mb) else "%.1f MB".format(mb)
}
