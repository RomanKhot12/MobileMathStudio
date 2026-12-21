package com.example.mobilemathstudio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Grid4x4
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Grid4x4
import androidx.compose.material.icons.rounded.TextFields
import com.example.mobilemathstudio.ui.theme.PixelExpressiveIconButton
import com.example.mobilemathstudio.ui.theme.PixelExpressiveMenuPill
import com.example.mobilemathstudio.ui.theme.PixelExpressiveSwitch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mobilemathstudio.R
import com.example.mobilemathstudio.math.worksheet.WorksheetEngine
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

/**
 * Compact right-aligned worksheet pill rendered ONLY when Experimental MathCAD mode is enabled.
 * Keeps strictly Note and Vars so the canvas stays uncluttered.
 */
@Composable
fun MathCadWorksheetRibbon(
    definitions: List<WorksheetEngine.Definition>,
    onAddNote: () -> Unit,
    onJumpToCell: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pixel = true
    val dark = LocalIsDarkTheme.current
    val glassEnabled = com.example.mobilemathstudio.ui.theme.LocalLiquidGlassEnabled.current
    val backdropState = com.example.mobilemathstudio.ui.theme.LocalLiquidGlassBackdrop.current
    val accent = LocalAccentColor.current
    val scheme = MaterialTheme.colorScheme
    var showVarsDialog by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(28.dp)
    val blurDp = com.example.mobilemathstudio.ui.theme.LocalLiquidGlassBlurDp.current
    val mirrorStrength = com.example.mobilemathstudio.ui.theme.LocalLiquidGlassMirrorStrength.current
    val pillTint = remember(scheme.surfaceContainerHigh, scheme.primary, dark) {
        com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.themeTint(
            scheme.surfaceContainerHigh,
            scheme.primary,
            dark,
        )
    }
    val pillParams = remember(dark, pillTint, blurDp, mirrorStrength) {
        com.example.mobilemathstudio.ui.glass.LiquidGlassPresets.floatingPill(
            dark = dark,
            tintColor = pillTint,
            blurRadiusDp = blurDp,
            mirrorStrength = mirrorStrength,
        )
    }

    val ribbonRow: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RibbonChip(
                label = stringResource(R.string.mathcad_note),
                icon = Icons.Rounded.TextFields,
                active = false,
                pixel = pixel,
                dark = dark,
                accent = accent,
                onClick = onAddNote,
            )
            RibbonChip(
                label = stringResource(R.string.mathcad_vars, definitions.size),
                active = definitions.isNotEmpty(),
                pixel = pixel,
                dark = dark,
                accent = accent,
                onClick = { showVarsDialog = true },
            )
        }
    }

    if (glassEnabled && backdropState != null) {
        com.example.mobilemathstudio.ui.glass.LiquidGlassSurface(
            backdropState = backdropState,
            params = pillParams,
            drawOuterShadow = true,
            modifier = modifier,
        ) {
            ribbonRow()
        }
    } else {
        Box(
            modifier = modifier
                .clip(shape)
                .background(scheme.surfaceContainerHigh),
        ) {
            ribbonRow()
        }
    }

    if (showVarsDialog) {
        AlertDialog(
            onDismissRequest = { showVarsDialog = false },
            title = { Text(stringResource(R.string.mathcad_vars_title)) },
            text = {
                if (definitions.isEmpty()) {
                    Text(
                        text = stringResource(R.string.mathcad_vars_empty),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        definitions.forEach { def ->
                            val scopeLabel = when (val sc = def.scope) {
                                WorksheetEngine.DefinitionScope.Global ->
                                    stringResource(R.string.mathcad_scope_global)
                                is WorksheetEngine.DefinitionScope.Group ->
                                    stringResource(R.string.mathcad_scope_group, sc.index)
                                WorksheetEngine.DefinitionScope.Local ->
                                    stringResource(R.string.mathcad_scope_local)
                            }
                            val warnColor = if (pixel) scheme.error else Color(0xFFFFB74D)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            def.isOverridden && pixel -> scheme.errorContainer.copy(alpha = 0.45f)
                                            def.isOverridden -> Color(0xFFFFB74D).copy(alpha = 0.14f)
                                            pixel -> scheme.surfaceContainerHighest
                                            else -> accent.copy(alpha = 0.12f)
                                        },
                                    )
                                    .clickable {
                                        showVarsDialog = false
                                        onJumpToCell(def.cellId)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f, fill = false),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (def.isOverridden) {
                                        Icon(
                                            imageVector = Icons.Outlined.WarningAmber,
                                            contentDescription = stringResource(R.string.mathcad_scope_overridden),
                                            tint = warnColor,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = def.exactDisplay,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(
                                            alpha = if (def.isOverridden) 0.62f else 1f,
                                        ),
                                    )
                                }
                                Row(
                                    modifier = Modifier.padding(start = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (def.isOverridden) {
                                        Text(
                                            text = stringResource(R.string.mathcad_scope_overridden),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = warnColor,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(warnColor.copy(alpha = 0.16f))
                                                .padding(horizontal = 7.dp, vertical = 3.dp),
                                        )
                                    }
                                    Text(
                                        text = scopeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (pixel) scheme.primary else accent,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                if (pixel) scheme.primaryContainer.copy(alpha = 0.65f)
                                                else accent.copy(alpha = 0.16f),
                                            )
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVarsDialog = false }) {
                    Text(stringResource(R.string.long_number_close))
                }
            },
        )
    }
}

@Composable
private fun RibbonChip(
    label: String,
    icon: ImageVector? = null,
    active: Boolean,
    pixel: Boolean,
    dark: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val bg = when {
        active && pixel -> scheme.primaryContainer
        active -> accent.copy(alpha = 0.24f)
        pixel -> scheme.surfaceContainerLowest
        dark -> Color.White.copy(alpha = 0.08f)
        else -> Color.White.copy(alpha = 0.72f)
    }
    val fg = when {
        active && pixel -> scheme.onPrimaryContainer
        active -> if (dark) Color.White else accent
        pixel -> scheme.onSurface
        dark -> WinTextPrimary
        else -> WinLightTextPrimary
    }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = if (label.isEmpty()) 8.dp else 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
        }
        if (label.isNotEmpty()) {
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}

@Composable
fun NoteCellBody(
    text: String,
    isHeading: Boolean,
    color: Color,
    accent: Color,
) {
    Row(
        modifier = Modifier
            .widthIn(min = 80.dp, max = 320.dp)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 3.dp, height = if (isHeading) 22.dp else 16.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = if (isHeading) 0.9f else 0.55f)),
        )
        Text(
            text = text.ifBlank { stringResource(R.string.mathcad_note_default) },
            color = color,
            fontSize = if (isHeading) 19.sp else 14.sp,
            fontWeight = if (isHeading) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
fun NoteEditDialog(
    initialText: String,
    initialHeading: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Boolean) -> Unit,
) {
    var text by remember { mutableStateOf(initialText) }
    var heading by remember { mutableStateOf(initialHeading) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.mathcad_note_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.mathcad_note_placeholder)) },
                    minLines = 1,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.mathcad_note_heading_toggle),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    val pixel = LocalDesignStyle.current == DesignStyle.GooglePixel
                    if (pixel) {
                        PixelExpressiveSwitch(checked = heading, onCheckedChange = { heading = it })
                    } else {
                        Switch(checked = heading, onCheckedChange = { heading = it })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text.trim(), heading) },
                enabled = text.isNotBlank(),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun NoteContextMenu(
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalIsDarkTheme.current
    val pixel = LocalDesignStyle.current == DesignStyle.GooglePixel
    val scheme = MaterialTheme.colorScheme
    if (pixel) {
        PixelExpressiveMenuPill(modifier = modifier) {
            PixelExpressiveIconButton(
                icon = Icons.Rounded.Edit,
                contentDescription = stringResource(R.string.mathcad_edit_note),
                tint = scheme.onSurface,
                onClick = onEdit,
                size = 38.dp,
                iconSize = 19.dp,
            )
            PixelExpressiveIconButton(
                icon = Icons.Rounded.Delete,
                contentDescription = stringResource(R.string.mathcad_delete_note),
                tint = scheme.error,
                onClick = onDelete,
                size = 38.dp,
                iconSize = 19.dp,
            )
        }
        return
    }
    val bg = if (pixel) scheme.surfaceContainerHigh else if (dark) Color(0xF01C1C1E) else WinLightCardTop.copy(alpha = 0.97f)
    val border = if (dark) Color.White.copy(alpha = 0.12f) else WinLightTextPrimary.copy(alpha = 0.14f)
    val tint = if (pixel) scheme.onSurface else if (dark) WinTextPrimary else WinLightTextPrimary
    val danger = if (pixel) scheme.error else if (dark) WinDanger else WinLightDanger
    val shape = RoundedCornerShape(if (pixel) 24.dp else 12.dp)
    val pop = remember { androidx.compose.animation.core.Animatable(if (pixel) 0.92f else 1f) }
    val motionOn = LocalAnimationsEnabled.current
    LaunchedEffect(pixel, motionOn) {
        if (pixel) pop.animateTo(1f, PixelMotion.spatial(motionOn))
    }
    Row(
        modifier = modifier
            .then(if (pixel) Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value } else Modifier)
            .background(bg, shape)
            .then(if (pixel) Modifier else Modifier.border(1.dp, border, shape))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .pressableScale(onClick = onEdit),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Edit,
                contentDescription = stringResource(R.string.mathcad_edit_note),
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
                contentDescription = stringResource(R.string.mathcad_delete_note),
                tint = danger,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
