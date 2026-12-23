package com.example.mobilemathstudio.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mobilemathstudio.CrashGuard
import com.example.mobilemathstudio.R
import com.example.mobilemathstudio.performance.PerformanceMode
import com.example.mobilemathstudio.performance.PerformanceSnapshot
import com.example.mobilemathstudio.settings.AnswerLayout
import com.example.mobilemathstudio.settings.APP_VERSION_NAME
import com.example.mobilemathstudio.settings.AppLanguage
import com.example.mobilemathstudio.settings.AppSettings
import com.example.mobilemathstudio.settings.DecimalDisplay
import com.example.mobilemathstudio.settings.DesignStyle
import com.example.mobilemathstudio.settings.PixelPalette
import com.example.mobilemathstudio.settings.ThemeMode
import com.example.mobilemathstudio.settings.formatAnswer
import com.example.mobilemathstudio.ui.theme.LocalAnimationsEnabled
import com.example.mobilemathstudio.ui.theme.LocalIsDarkTheme
import com.example.mobilemathstudio.ui.theme.LocalLiquidGlassEnabled
import com.example.mobilemathstudio.ui.theme.PixelColors
import com.example.mobilemathstudio.ui.theme.PixelConnectedButtonGroup
import com.example.mobilemathstudio.ui.theme.PixelExpressiveSwitch
import com.example.mobilemathstudio.ui.theme.PixelMotion
import com.example.mobilemathstudio.ui.theme.pixelCookie6Shape
import com.example.mobilemathstudio.ui.theme.WinLightSurface
import com.example.mobilemathstudio.ui.theme.WinLightSurfaceElevated
import com.example.mobilemathstudio.ui.theme.WinLightTextMuted
import com.example.mobilemathstudio.ui.theme.WinLightTextPrimary
import com.example.mobilemathstudio.ui.theme.WinLightTextSecondary
import com.example.mobilemathstudio.ui.theme.WinSurface
import com.example.mobilemathstudio.ui.theme.WinTextMuted
import com.example.mobilemathstudio.ui.theme.WinTextPrimary
import com.example.mobilemathstudio.ui.theme.WinTextSecondary
import com.example.mobilemathstudio.ui.theme.WindowsAccentBlue

private val AccentPresets = listOf(
    WindowsAccentBlue,
    Color(0xFF00B7C3),
    Color(0xFF8764B8),
    Color(0xFFD13438),
    Color(0xFFFF8C00),
    Color(0xFF107C10),
    Color(0xFFE3008C),
    Color(0xFFF7630C),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsPanel(
    settings: AppSettings,
    performance: PerformanceSnapshot,
    onSettingsChange: (AppSettings) -> Unit,
    backdropState: com.example.mobilemathstudio.ui.glass.LiquidGlassBackdropState? = null,
    ocrInstalled: Boolean = false,
    ocrSizeLabel: String = "",
    ocrBusy: Boolean = false,
    ocrVersion: String? = null,
    ocrSyncMessage: String? = null,
    ocrDownloadPercent: Int? = null,
    ocrDownloadLabel: String? = null,
    onInstallOcr: () -> Unit = {},
    onDownloadOcr: () -> Unit = {},
    onSyncOcr: () -> Unit = {},
    onCancelOcr: () -> Unit = {},
    onDeleteOcr: () -> Unit = {},
    rootModifier: Modifier = Modifier,
) {
    val dark = LocalIsDarkTheme.current
    val pixel = true
    val glassEnabled = settings.liquidGlassEnabled
    val scheme = MaterialTheme.colorScheme
    val surface = scheme.surfaceContainerLow
    val primary = scheme.onSurface
    val secondary = scheme.onSurfaceVariant
    val muted = scheme.onSurfaceVariant
    val divider = if (glassEnabled) {
        if (dark) Color.White.copy(alpha = 0.12f) else scheme.outlineVariant.copy(alpha = 0.55f)
    } else {
        scheme.outlineVariant
    }
    val animations = LocalAnimationsEnabled.current
    val drawerTint = remember(scheme.surfaceContainerLow, scheme.primary, dark) {
        com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.themeTint(
            surfaceContainer = scheme.surfaceContainerLow,
            primary = scheme.primary,
            dark = dark,
        )
    }
    val drawerGlassParams = remember(
        dark,
        drawerTint,
        settings.liquidGlassBlurDp,
        settings.liquidGlassMirrorStrength,
    ) {
        com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.drawerPanel(
            dark = dark,
            tintColor = drawerTint,
            blurRadiusDp = settings.liquidGlassBlurDp,
            mirrorStrength = settings.liquidGlassMirrorStrength,
        )
    }

    val panelBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(320.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = primary,
            )
            Text(
                stringResource(R.string.settings_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
                modifier = Modifier.padding(bottom = 8.dp),
            )

            SectionLabel(stringResource(R.string.settings_appearance), scheme.primary, pixel)
            SettingsSwitchRow(
                title = stringResource(R.string.settings_liquid_glass),
                hint = stringResource(R.string.settings_liquid_glass_hint),
                checked = settings.liquidGlassEnabled,
                dark = dark,
                pixel = pixel,
                primary = primary,
                muted = muted,
                onToggle = { onSettingsChange(settings.copy(liquidGlassEnabled = it)) },
            )
            AnimatedVisibility(
                visible = settings.liquidGlassEnabled,
                enter = expandVertically(animationSpec = PixelMotion.spatial(animations)) +
                    fadeIn(animationSpec = PixelMotion.effects(animations)),
                exit = shrinkVertically(animationSpec = PixelMotion.fastSpatial(animations)) +
                    fadeOut(animationSpec = PixelMotion.effects(animations)),
            ) {
                LiquidGlassSlidersCard(
                    blurDp = settings.liquidGlassBlurDp,
                    mirrorStrength = settings.liquidGlassMirrorStrength,
                    dark = dark,
                    primary = primary,
                    muted = muted,
                    onBlurChange = { value ->
                        val stepped = kotlin.math.round(value * 10f) / 10f
                        onSettingsChange(settings.copy(liquidGlassBlurDp = stepped))
                    },
                    onMirrorChange = { value ->
                        val stepped = kotlin.math.round(value * 100f) / 100f
                        onSettingsChange(settings.copy(liquidGlassMirrorStrength = stepped))
                    },
                    onReset = {
                        onSettingsChange(
                            settings.copy(
                                liquidGlassBlurDp = com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.DEFAULT_BLUR_RADIUS_DP,
                                liquidGlassMirrorStrength = com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.DEFAULT_MIRROR_STRENGTH,
                            ),
                        )
                    },
                )
            }
            Text(stringResource(R.string.settings_pixel_palette), style = MaterialTheme.typography.labelLarge, color = secondary)
            PaletteChips(
                selected = settings.pixelPalette,
                onSelect = { onSettingsChange(settings.copy(pixelPalette = it)) },
            )
            Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.labelLarge, color = secondary)
            ChipRow(
                options = ThemeMode.entries.map { it to themeLabel(it) },
                selected = settings.themeMode,
                onSelect = { onSettingsChange(settings.copy(themeMode = it)) },
                dark = dark,
                pixel = pixel,
            )

            HorizontalDivider(color = divider, modifier = Modifier.padding(vertical = 4.dp))

            SectionLabel(stringResource(R.string.settings_language), scheme.primary, pixel)
            ChipRow(
                options = AppLanguage.entries.map { it to languageLabel(it) },
                selected = settings.language,
                onSelect = { onSettingsChange(settings.copy(language = it)) },
                dark = dark,
                pixel = pixel,
            )

            KeyboardPageKeysRow(
                enabled = settings.showKeyboardPageKeys,
                dark = dark,
                pixel = pixel,
                primary = primary,
                muted = muted,
                onToggle = { onSettingsChange(settings.copy(showKeyboardPageKeys = it)) },
            )

            SectionLabel(stringResource(R.string.settings_answer_layout), scheme.primary, pixel)
            ChipRow(
                options = AnswerLayout.entries.map { it to answerLayoutLabel(it) },
                selected = settings.answerLayout,
                onSelect = { onSettingsChange(settings.copy(answerLayout = it)) },
                dark = dark,
                pixel = pixel,
            )
            Text(
                text = formatAnswer("x = 2\ny = 3", settings.answerLayout),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )

            SectionLabel(stringResource(R.string.settings_set_layout), scheme.primary, pixel)
            ChipRow(
                options = com.example.mobilemathstudio.settings.SetLayout.entries.map { it to setLayoutLabel(it) },
                selected = settings.setLayout,
                onSelect = { onSettingsChange(settings.copy(setLayout = it)) },
                dark = dark,
                pixel = pixel,
            )
            Text(
                text = com.example.mobilemathstudio.settings.formatSets(
                    "{x = 1} ∪ {x = 2}",
                    settings.setLayout,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )

            SectionLabel(stringResource(R.string.settings_decimal_precision), scheme.primary, pixel)
            DecimalPrecisionRow(
                places = DecimalDisplay.clamp(settings.decimalPlaces),
                dark = dark,
                pixel = pixel,
                primary = primary,
                secondary = secondary,
                onSelect = { onSettingsChange(settings.copy(decimalPlaces = it)) },
            )

            SettingsSwitchRow(
                title = stringResource(R.string.settings_imaginary_numbers),
                hint = stringResource(R.string.settings_imaginary_numbers_hint),
                checked = settings.numberDomain == com.example.mobilemathstudio.settings.NumberDomain.Complex,
                dark = dark,
                pixel = pixel,
                primary = primary,
                muted = muted,
                onToggle = { enabled ->
                    onSettingsChange(
                        settings.copy(
                            numberDomain = if (enabled) {
                                com.example.mobilemathstudio.settings.NumberDomain.Complex
                            } else {
                                com.example.mobilemathstudio.settings.NumberDomain.Real
                            },
                        ),
                    )
                },
            )

            HorizontalDivider(color = divider, modifier = Modifier.padding(vertical = 4.dp))

            SectionLabel(stringResource(R.string.settings_experimental), scheme.primary, pixel)
            ExperimentalMathCadRow(
                enabled = settings.experimentalMathCad,
                dark = dark,
                pixel = pixel,
                primary = primary,
                muted = muted,
                onToggle = { onSettingsChange(settings.copy(experimentalMathCad = it)) },
            )
            AnimatedVisibility(
                visible = settings.experimentalMathCad,
                enter = expandVertically(animationSpec = PixelMotion.spatial(animations)) +
                    fadeIn(animationSpec = PixelMotion.effects(animations)),
                exit = shrinkVertically(animationSpec = PixelMotion.fastSpatial(animations)) +
                    fadeOut(animationSpec = PixelMotion.effects(animations)),
            ) {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_mathcad_snap_grid),
                    hint = stringResource(R.string.settings_mathcad_snap_grid_hint),
                    checked = settings.mathCadSnapGrid,
                    dark = dark,
                    pixel = pixel,
                    primary = primary,
                    muted = muted,
                    onToggle = { onSettingsChange(settings.copy(mathCadSnapGrid = it)) },
                )
            }

            HorizontalDivider(color = divider, modifier = Modifier.padding(vertical = 4.dp))

            val showPerformanceModes = settings.liquidGlassEnabled
            SectionLabel(
                stringResource(if (showPerformanceModes) R.string.settings_performance else R.string.settings_fps),
                scheme.primary,
                pixel,
            )
            AnimatedVisibility(
                visible = showPerformanceModes,
                enter = expandVertically(animationSpec = PixelMotion.spatial(animations)) +
                    fadeIn(animationSpec = PixelMotion.effects(animations)),
                exit = shrinkVertically(animationSpec = PixelMotion.fastSpatial(animations)) +
                    fadeOut(animationSpec = PixelMotion.effects(animations)),
            ) {
                ChipRow(
                    options = PerformanceMode.entries.map { it to performanceLabel(it) },
                    selected = settings.performanceMode,
                    onSelect = { onSettingsChange(settings.copy(performanceMode = it)) },
                    dark = dark,
                    pixel = pixel,
                )
            }
            Text(
                text = stringResource(
                    R.string.settings_performance_status,
                    "%.0f".format(performance.fps),
                    performance.effectiveMode.name,
                    if (performance.autoDowngraded) stringResource(R.string.settings_auto_downgraded) else "",
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )

            HorizontalDivider(color = divider, modifier = Modifier.padding(vertical = 4.dp))

            SectionLabel(stringResource(R.string.settings_ocr), scheme.primary, pixel)
            OcrModelStatusRow(
                installed = ocrInstalled,
                sizeLabel = ocrSizeLabel,
                busy = ocrBusy,
                version = ocrVersion,
                syncMessage = ocrSyncMessage,
                downloadPercent = ocrDownloadPercent,
                downloadLabel = ocrDownloadLabel,
                dark = dark,
                pixel = pixel,
                primary = primary,
                muted = muted,
                onInstall = onInstallOcr,
                onDownload = onDownloadOcr,
                onSync = onSyncOcr,
                onCancel = onCancelOcr,
                onDelete = onDeleteOcr,
            )

            HorizontalDivider(color = divider, modifier = Modifier.padding(vertical = 4.dp))

            SectionLabel(stringResource(R.string.settings_support), scheme.primary, pixel)
            Text(
                text = stringResource(R.string.settings_support_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
            SupportEmailRow(
                email = stringResource(R.string.settings_support_email),
                primary = primary,
            )

            HorizontalDivider(color = divider, modifier = Modifier.padding(vertical = 4.dp))
            SectionLabel(stringResource(R.string.settings_about), scheme.primary, pixel)
            Text(
                text = stringResource(R.string.settings_version, APP_VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
        }
    }

    val drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
    if (glassEnabled && backdropState != null) {
        // Edge-to-edge seamless glass sheet: bleeds past left, top & bottom screen edges;
        // optical bevel, refraction, dispersion & mirror render strictly on the RIGHT edge.
        com.example.mobilemathstudio.ui.glass.LiquidGlassSurface(
            backdropState = backdropState,
            params = drawerGlassParams,
            overrideClipShape = drawerShape,
            drawOuterShadow = true,
            modifier = rootModifier.fillMaxHeight(),
        ) {
            panelBody()
        }
    } else {
        Box(
            modifier = rootModifier
                .fillMaxHeight()
                .clip(drawerShape)
                .background(surface),
        ) {
            panelBody()
        }
    }
}

@Composable
private fun LiquidGlassSlidersCard(
    blurDp: Float,
    mirrorStrength: Float,
    dark: Boolean,
    primary: Color,
    muted: Color,
    onBlurChange: (Float) -> Unit,
    onMirrorChange: (Float) -> Unit,
    onReset: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val rowShape = RoundedCornerShape(20.dp)
    val bg = scheme.surfaceContainerHigh.copy(alpha = if (dark) 0.54f else 0.66f)
    val borderColor = if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f)
    val isDefault = kotlin.math.abs(
        blurDp - com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.DEFAULT_BLUR_RADIUS_DP,
    ) < 0.05f && kotlin.math.abs(
        mirrorStrength - com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.DEFAULT_MIRROR_STRENGTH,
    ) < 0.005f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(bg)
            .border(0.7.dp, borderColor, rowShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.settings_glass_tuning),
                style = MaterialTheme.typography.labelLarge,
                color = primary,
            )
            IconButton(
                onClick = onReset,
                enabled = !isDefault,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = stringResource(R.string.settings_glass_reset),
                    tint = if (isDefault) muted.copy(alpha = 0.45f) else scheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // 1. Blur radius (0.0 dp – 12.0 dp, default 2.0 dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.settings_glass_blur),
                style = MaterialTheme.typography.bodySmall,
                color = primary,
            )
            Text(
                text = "%.1f dp".format(blurDp),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
            )
        }
        Slider(
            value = blurDp,
            onValueChange = onBlurChange,
            valueRange = com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.MIN_BLUR_RADIUS_DP..
                com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.MAX_BLUR_RADIUS_DP,
            modifier = Modifier.fillMaxWidth(),
        )

        // 2. Mirror reflection strength (0% – 100%, default 77%)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.settings_glass_mirror),
                style = MaterialTheme.typography.bodySmall,
                color = primary,
            )
            Text(
                text = "${kotlin.math.round(mirrorStrength * 100f).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
            )
        }
        Slider(
            value = mirrorStrength,
            onValueChange = onMirrorChange,
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun OcrModelStatusRow(
    installed: Boolean,
    sizeLabel: String,
    busy: Boolean,
    version: String?,
    syncMessage: String?,
    downloadPercent: Int?,
    downloadLabel: String?,
    dark: Boolean,
    pixel: Boolean,
    primary: Color,
    muted: Color,
    onInstall: () -> Unit,
    onDownload: () -> Unit,
    onSync: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val glass = LocalLiquidGlassEnabled.current
    val bg = when {
        pixel && glass -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (dark) 0.54f else 0.66f)
        pixel -> MaterialTheme.colorScheme.surfaceContainerHigh
        dark -> Color.White.copy(alpha = 0.06f)
        else -> WinLightSurfaceElevated
    }
    val rowShape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(bg)
            .then(
                if (glass) {
                    Modifier.border(
                        0.7.dp,
                        if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f),
                        rowShape,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = if (installed) {
                stringResource(R.string.settings_ocr_installed, sizeLabel.ifBlank { "~30 MB" })
            } else {
                stringResource(R.string.settings_ocr_missing)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = primary,
        )
        if (!version.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.settings_ocr_version, version),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
        }
        Text(
            text = stringResource(R.string.ocr_install_body),
            style = MaterialTheme.typography.bodySmall,
            color = muted,
        )
        if (!syncMessage.isNullOrBlank()) {
            Text(
                text = syncMessage,
                style = MaterialTheme.typography.bodySmall,
                color = primary,
            )
        }
        if (busy && downloadPercent != null) {
            androidx.compose.material3.LinearProgressIndicator(
                progress = { (downloadPercent.coerceIn(0, 100)) / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
            if (!downloadLabel.isNullOrBlank()) {
                Text(text = downloadLabel, style = MaterialTheme.typography.bodySmall, color = muted)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onSync, enabled = !busy) {
                Text(stringResource(R.string.settings_ocr_sync))
            }
            if (busy) {
                TextButton(onClick = onCancel) {
                    Text(stringResource(R.string.action_cancel))
                }
            } else if (installed) {
                TextButton(onClick = { confirmDelete = true }) {
                    Text(stringResource(R.string.settings_ocr_delete))
                }
            } else {
                TextButton(onClick = onDownload) {
                    Text(stringResource(R.string.ocr_download_model))
                }
                TextButton(onClick = onInstall) {
                    Text(stringResource(R.string.ocr_install_zip))
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.settings_ocr_delete_title)) },
            text = { Text(stringResource(R.string.settings_ocr_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.settings_ocr_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun KeyboardPageKeysRow(
    enabled: Boolean,
    dark: Boolean,
    pixel: Boolean,
    primary: Color,
    muted: Color,
    onToggle: (Boolean) -> Unit,
) {
    val glass = LocalLiquidGlassEnabled.current
    val bg = when {
        pixel && glass -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (dark) 0.54f else 0.66f)
        pixel -> MaterialTheme.colorScheme.surfaceContainerHigh
        dark -> Color.White.copy(alpha = 0.06f)
        else -> WinLightSurfaceElevated
    }
    val rowShape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(bg)
            .then(
                if (glass) {
                    Modifier.border(
                        0.7.dp,
                        if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f),
                        rowShape,
                    )
                } else {
                    Modifier
                },
            )
            .clickable { onToggle(!enabled) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.settings_keyboard_page_keys),
                style = MaterialTheme.typography.bodyMedium,
                color = primary,
            )
            Text(
                text = stringResource(R.string.settings_keyboard_page_keys_hint),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
        }
        if (pixel) {
            PixelExpressiveSwitch(
                checked = enabled,
                onCheckedChange = onToggle,
            )
        } else {
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    hint: String,
    checked: Boolean,
    dark: Boolean,
    pixel: Boolean,
    primary: Color,
    muted: Color,
    onToggle: (Boolean) -> Unit,
) {
    val glass = LocalLiquidGlassEnabled.current
    val bg = when {
        pixel && glass -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (dark) 0.54f else 0.66f)
        pixel -> MaterialTheme.colorScheme.surfaceContainerHigh
        dark -> Color.White.copy(alpha = 0.06f)
        else -> WinLightSurfaceElevated
    }
    val rowShape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(bg)
            .then(
                if (glass) {
                    Modifier.border(
                        0.7.dp,
                        if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f),
                        rowShape,
                    )
                } else {
                    Modifier
                },
            )
            .clickable { onToggle(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = primary,
            )
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
        }
        if (pixel) {
            PixelExpressiveSwitch(checked = checked, onCheckedChange = onToggle)
        } else {
            Switch(checked = checked, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun ExperimentalMathCadRow(
    enabled: Boolean,
    dark: Boolean,
    pixel: Boolean,
    primary: Color,
    muted: Color,
    onToggle: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalLiquidGlassEnabled.current
    val baseBg = when {
        pixel && enabled -> scheme.secondaryContainer
        pixel -> scheme.surfaceContainerHigh
        dark -> Color.White.copy(alpha = 0.06f)
        else -> WinLightSurfaceElevated
    }
    val bg = if (glass) baseBg.copy(alpha = if (enabled) 0.78f else if (dark) 0.54f else 0.66f) else baseBg
    val titleColor = if (pixel && enabled) scheme.onSecondaryContainer else primary
    val hintColor = if (pixel && enabled) scheme.onSecondaryContainer.copy(alpha = 0.78f) else muted
    val rowShape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(bg)
            .then(
                if (glass) {
                    Modifier.border(
                        0.7.dp,
                        if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f),
                        rowShape,
                    )
                } else {
                    Modifier
                },
            )
            .clickable { onToggle(!enabled) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.settings_mathcad_mode),
                style = MaterialTheme.typography.bodyMedium,
                color = titleColor,
            )
            Text(
                text = stringResource(R.string.settings_mathcad_hint),
                style = MaterialTheme.typography.bodySmall,
                color = hintColor,
            )
        }
        if (pixel) {
            PixelExpressiveSwitch(
                checked = enabled,
                onCheckedChange = onToggle,
            )
        } else {
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
            )
        }
    }
}

@Composable
private fun LiquidGlassToggleRow(
    enabled: Boolean,
    dark: Boolean,
    primary: Color,
    muted: Color,
    onToggle: (Boolean) -> Unit,
) {
    val bg = if (dark) Color.White.copy(alpha = 0.06f) else WinLightSurfaceElevated
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable { onToggle(!enabled) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.settings_liquid_glass),
                style = MaterialTheme.typography.bodyMedium,
                color = primary,
            )
            Text(
                text = stringResource(R.string.settings_liquid_glass_hint),
                style = MaterialTheme.typography.labelSmall,
                color = muted,
            )
        }
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SectionLabel(text: String, color: Color, pixel: Boolean = false) {
    Text(
        text = text,
        style = if (pixel) MaterialTheme.typography.titleSmallEmphasized else MaterialTheme.typography.labelLarge,
        color = color,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
    )
}

@Composable
private fun <T> ChipRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    dark: Boolean,
    pixel: Boolean = false,
) {
    if (pixel) {
        PixelConnectedButtonGroup(
            options = options,
            selected = selected,
            onSelect = onSelect,
            modifier = Modifier.fillMaxWidth(),
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            val active = value == selected
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    active && pixel -> scheme.onPrimary
                    active -> Color.White
                    pixel -> scheme.onSurface
                    dark -> WinTextSecondary
                    else -> WinLightTextSecondary
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (active && pixel) scheme.primary
                        else if (active) scheme.primary.copy(alpha = 0.88f)
                        else if (pixel) scheme.surfaceContainerHigh
                        else if (dark) Color.White.copy(alpha = 0.06f)
                        else WinLightSurfaceElevated,
                    )
                    .clickable { onSelect(value) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun PaletteChips(
    selected: PixelPalette,
    onSelect: (PixelPalette) -> Unit,
) {
    val dark = LocalIsDarkTheme.current
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PixelPalette.entries.forEach { palette ->
            val color = androidx.compose.runtime.remember(palette, dark) {
                if (palette == PixelPalette.System) {
                    runCatching {
                        val dynamic = if (dark) {
                            androidx.compose.material3.dynamicDarkColorScheme(context)
                        } else {
                            androidx.compose.material3.dynamicLightColorScheme(context)
                        }
                        dynamic.primary
                    }.getOrElse {
                        PixelColors.staticScheme(PixelPalette.TonalBlue, dark).primary
                    }
                } else {
                    PixelColors.staticScheme(palette, dark).primary
                }
            }
            PaletteSwatch(
                color = color,
                selected = palette == selected,
                label = paletteLabel(palette),
                onClick = { onSelect(palette) },
            )
        }
    }
}

@Composable
private fun PaletteSwatch(
    color: Color,
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    val motion = LocalAnimationsEnabled.current
    val cookie = pixelCookie6Shape()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = PixelMotion.spatial(motion),
        label = "palette-scale",
    )
    val check by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = PixelMotion.spatial(motion),
        label = "palette-check",
    )
    val shape = if (selected) cookie else CircleShape
    Box(
        modifier = Modifier
            .size(36.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(color)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer {
                    scaleX = check
                    scaleY = check
                    alpha = check
                },
        )
    }
}

@Composable
private fun designStyleLabel(style: DesignStyle): String = when (style) {
    DesignStyle.LiquidGlass -> stringResource(R.string.design_liquid_glass)
    DesignStyle.GooglePixel -> stringResource(R.string.design_pixel)
}

@Composable
private fun paletteLabel(palette: PixelPalette): String = when (palette) {
    PixelPalette.System -> stringResource(R.string.palette_system)
    PixelPalette.TonalBlue -> stringResource(R.string.palette_tonal_blue)
    PixelPalette.Expressive -> stringResource(R.string.palette_expressive)
    PixelPalette.SageMint -> stringResource(R.string.palette_sage)
    PixelPalette.WarmSand -> stringResource(R.string.palette_sand)
}

@Composable
private fun themeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.System -> stringResource(R.string.theme_system)
    ThemeMode.Light -> stringResource(R.string.theme_light)
    ThemeMode.Dark -> stringResource(R.string.theme_dark)
}

@Composable
private fun languageLabel(language: AppLanguage): String = when (language) {
    AppLanguage.System -> stringResource(R.string.lang_system)
    AppLanguage.English -> stringResource(R.string.lang_en)
    AppLanguage.Russian -> stringResource(R.string.lang_ru)
}

@Composable
private fun answerLayoutLabel(layout: AnswerLayout): String = when (layout) {
    AnswerLayout.Column -> stringResource(R.string.answer_layout_column)
    AnswerLayout.Inline -> stringResource(R.string.answer_layout_inline)
}

@Composable
private fun setLayoutLabel(layout: com.example.mobilemathstudio.settings.SetLayout): String = when (layout) {
    com.example.mobilemathstudio.settings.SetLayout.Inline -> stringResource(R.string.set_layout_inline)
    com.example.mobilemathstudio.settings.SetLayout.Multiline -> stringResource(R.string.set_layout_multiline)
}

@Composable
private fun performanceLabel(mode: PerformanceMode): String = when (mode) {
    PerformanceMode.Auto -> stringResource(R.string.perf_auto)
    PerformanceMode.High -> stringResource(R.string.perf_high)
    PerformanceMode.Balanced -> stringResource(R.string.perf_balanced)
    PerformanceMode.PowerSaver -> stringResource(R.string.perf_saver)
}

@Composable
private fun DecimalPrecisionRow(
    places: Int,
    dark: Boolean,
    pixel: Boolean,
    primary: Color,
    secondary: Color,
    onSelect: (Int) -> Unit,
) {
    // AlertDialog (not DropdownMenu): the settings drawer clips popups, so a
    // dropdown looks like it never opened.
    var precisionMenuOpen by remember { mutableStateOf(false) }
    val chipBg = when {
        pixel -> MaterialTheme.colorScheme.surfaceContainerHigh
        dark -> Color.White.copy(alpha = 0.06f)
        else -> WinLightSurfaceElevated
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(chipBg)
            .clickable { precisionMenuOpen = true }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.settings_decimal_precision_value, places),
            style = MaterialTheme.typography.bodyMedium,
            color = primary,
        )
        if (pixel) {
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = secondary,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Text(
                text = "▾",
                style = MaterialTheme.typography.labelLarge,
                color = secondary,
            )
        }
    }
    if (precisionMenuOpen) {
        AlertDialog(
            onDismissRequest = { precisionMenuOpen = false },
            title = { Text(stringResource(R.string.settings_decimal_precision)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    DecimalDisplay.ALLOWED.forEach { n ->
                        val active = n == places
                        Text(
                            text = stringResource(R.string.settings_decimal_precision_option, n),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (active) MaterialTheme.colorScheme.primary else primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    else Color.Transparent,
                                )
                                .clickable {
                                    onSelect(n)
                                    precisionMenuOpen = false
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { precisionMenuOpen = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SupportEmailRow(email: String, primary: Color) {
    val context = LocalContext.current
    Text(
        text = email,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable {
                CrashGuard.run {
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("mailto:$email")
                    }
                    context.startActivity(intent)
                }
            }
            .padding(vertical = 8.dp),
    )
}
