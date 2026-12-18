package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Merge
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.engine.CommandRegistry
import com.example.model.Adjustment
import com.example.model.BitDepth
import com.example.model.BlendMode
import com.example.model.ColorMode
import com.example.model.ExportFormat
import com.example.model.Layer
import com.example.model.LayerContent
import com.example.model.TextAlignment
import com.example.model.TextSpec
import com.example.model.TypeFontFamily
import com.example.ui.theme.LocalStudioTokens
import kotlin.math.roundToInt

private val STUDIO_SWATCHES = listOf(
    0xFFFFFFFF.toInt(),
    0xFF000000.toInt(),
    0xFF2F7BF5.toInt(),
    0xFF38BDF8.toInt(),
    0xFF0E294B.toInt(),
    0xFFEF4444.toInt(),
    0xFFF97316.toInt(),
    0xFFEAB308.toInt(),
    0xFF22C55E.toInt(),
    0xFFA855F7.toInt(),
    0xFFEC4899.toInt(),
    0xFFF8F2E4.toInt()
)

@Composable
fun LayersPanelContent(
    uiState: EditorUiState,
    viewModel: EditorViewModel
) {
    val tokens = LocalStudioTokens.current
    val doc = uiState.document ?: return
    val active = doc.activeLayer
    var showBlendMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header + Add Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Layers (${doc.layers.size})", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { viewModel.addPixelLayer() },
                    modifier = Modifier.testTag("layer_add_pixel")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "New Pixel Layer", tint = tokens.accentCyan)
                }
                IconButton(
                    onClick = { viewModel.openSheet(StudioSheet.Adjustments) },
                    modifier = Modifier.testTag("layer_add_adjustment")
                ) {
                    Icon(Icons.Default.Tune, contentDescription = "New Adjustment Layer", tint = tokens.textPrimary)
                }
                IconButton(
                    onClick = { viewModel.addGradientFillLayer() },
                    modifier = Modifier.testTag("layer_add_gradient")
                ) {
                    Icon(Icons.Default.Gradient, contentDescription = "New Gradient Fill Layer", tint = tokens.textPrimary)
                }
                IconButton(
                    onClick = { viewModel.addLayerMask(true) },
                    modifier = Modifier.testTag("layer_add_mask")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "Add Layer Mask", tint = tokens.textPrimary)
                }
            }
        }

        // Active Layer Blend & Opacity Strip
        if (active != null) {
            Surface(
                color = tokens.panelElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, tokens.hairlineBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            OutlinedButton(
                                onClick = { showBlendMenu = true },
                                modifier = Modifier.testTag("layer_blend_dropdown")
                            ) {
                                Text(active.blendMode.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Default.ExpandMore, contentDescription = "Blend mode", modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(expanded = showBlendMenu, onDismissRequest = { showBlendMenu = false }) {
                                BlendMode.layerModes.forEach { mode ->
                                    DropdownMenuItem(
                                        text = { Text(mode.label) },
                                        onClick = {
                                            showBlendMenu = false
                                            viewModel.updateLayerBlendAndOpacity(active.id, mode, active.opacity, active.fillOpacity)
                                        }
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { viewModel.toggleLayerLock(active.id, lockPixels = !active.locks.pixels) },
                                modifier = Modifier.testTag("layer_lock_pixels")
                            ) {
                                Icon(
                                    imageVector = if (active.locks.pixels) Icons.Default.Lock else Icons.Default.LockOpen,
                                    contentDescription = "Lock Pixels",
                                    tint = if (active.locks.pixels) tokens.warningAmber else tokens.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.duplicateActiveLayer() },
                                modifier = Modifier.testTag("layer_duplicate")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate Layer", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { viewModel.deleteActiveLayer() },
                                modifier = Modifier.testTag("layer_delete")
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Layer", tint = tokens.dangerRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Opacity", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary, modifier = Modifier.width(52.dp))
                        Slider(
                            value = active.opacity,
                            onValueChange = { viewModel.updateLayerBlendAndOpacity(active.id, active.blendMode, it, active.fillOpacity) },
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${(active.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = { viewModel.moveLayerOrder(active.id, moveUp = true) },
                                modifier = Modifier.testTag("layer_move_up")
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("Up", style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(
                                onClick = { viewModel.moveLayerOrder(active.id, moveUp = false) },
                                modifier = Modifier.testTag("layer_move_down")
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("Down", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = { viewModel.openSheet(StudioSheet.LayerStyle) },
                                modifier = Modifier.testTag("layer_fx_button")
                            ) {
                                Text("fx", style = MaterialTheme.typography.labelMedium, color = tokens.accentCyan)
                            }
                            TextButton(
                                onClick = { viewModel.mergeDown() },
                                modifier = Modifier.testTag("layer_merge_down")
                            ) {
                                Icon(Icons.Default.Merge, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("Merge", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        // Layer Stack (top layer displayed first)
        val reversedLayers = remember(doc.layers) { doc.layers.asReversed() }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(reversedLayers, key = { it.id }) { layer ->
                LayerRowCard(
                    layer = layer,
                    isSelected = layer.id == doc.activeLayerId,
                    editingMask = uiState.editingMask && layer.id == doc.activeLayerId,
                    onSelect = { viewModel.selectLayer(layer.id) },
                    onToggleVisible = { viewModel.toggleLayerVisibility(layer.id) },
                    onToggleMaskEdit = {
                        viewModel.selectLayer(layer.id)
                        viewModel.toggleEditingMask()
                    }
                )
            }
        }
    }
}

@Composable
private fun LayerRowCard(
    layer: Layer,
    isSelected: Boolean,
    editingMask: Boolean,
    onSelect: () -> Unit,
    onToggleVisible: () -> Unit,
    onToggleMaskEdit: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    Surface(
        color = if (isSelected) tokens.accentBlue.copy(alpha = 0.18f) else tokens.panelElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (isSelected) tokens.accentBlue else tokens.hairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onSelect)
            .testTag("layer_row_${layer.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onToggleVisible,
                modifier = Modifier.testTag("layer_eye_${layer.id}")
            ) {
                Icon(
                    imageVector = if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = if (layer.visible) "Hide layer" else "Show layer",
                    tint = if (layer.visible) tokens.textPrimary else tokens.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Thumbnail preview
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(tokens.canvasBackdrop)
                    .border(1.dp, tokens.hairlineBorder, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                when (val c = layer.content) {
                    is LayerContent.Raster -> {
                        Image(
                            bitmap = c.bitmap.asImageBitmap(),
                            contentDescription = layer.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    is LayerContent.AdjustmentLayer -> {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = tokens.warningAmber, modifier = Modifier.size(18.dp))
                    }
                    is LayerContent.FillLayer -> {
                        Icon(Icons.Default.Gradient, contentDescription = null, tint = tokens.accentCyan, modifier = Modifier.size(18.dp))
                    }
                    is LayerContent.TextLayer -> {
                        Icon(Icons.Default.TextFields, contentDescription = null, tint = tokens.textPrimary, modifier = Modifier.size(18.dp))
                    }
                    is LayerContent.ShapeLayer -> {
                        Icon(Icons.Default.Category, contentDescription = null, tint = tokens.accentBlue, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Mask thumbnail if present
            if (layer.mask != null) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .border(1.5.dp, if (editingMask) tokens.accentCyan else tokens.hairlineBorder, RoundedCornerShape(4.dp))
                        .clickable(onClick = onToggleMaskEdit)
                ) {
                    Image(
                        bitmap = layer.mask.bitmap.asImageBitmap(),
                        contentDescription = "Layer mask",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = layer.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(layer.content.kindName)
                        if (layer.blendMode != BlendMode.Normal) append(" • ${layer.blendMode.label}")
                        if (layer.effects.hasActiveEffects) append(" • fx")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun LayerStyleSheetContent(
    uiState: EditorUiState,
    viewModel: EditorViewModel
) {
    val tokens = LocalStudioTokens.current
    val active = uiState.document?.activeLayer ?: return
    val fx = active.effects

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Layer Style — ${active.name}", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            Switch(
                checked = fx.masterEnabled,
                onCheckedChange = { viewModel.updateLayerEffects(active.id, fx.copy(masterEnabled = it)) }
            )
        }

        // Drop Shadow
        Surface(color = tokens.panelElevated, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, tokens.hairlineBorder)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Drop Shadow", style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = fx.dropShadow.enabled,
                        onCheckedChange = { viewModel.updateLayerEffects(active.id, fx.copy(dropShadow = fx.dropShadow.copy(enabled = it))) }
                    )
                }
                if (fx.dropShadow.enabled) {
                    LabeledSlider("Opacity", fx.dropShadow.opacity, 0f..1f, "${(fx.dropShadow.opacity * 100).roundToInt()}%") {
                        viewModel.updateLayerEffects(active.id, fx.copy(dropShadow = fx.dropShadow.copy(opacity = it)))
                    }
                    LabeledSlider("Distance", fx.dropShadow.distance, 0f..48f, "${fx.dropShadow.distance.roundToInt()} px") {
                        viewModel.updateLayerEffects(active.id, fx.copy(dropShadow = fx.dropShadow.copy(distance = it)))
                    }
                    LabeledSlider("Blur Size", fx.dropShadow.blurRadius, 1f..48f, "${fx.dropShadow.blurRadius.roundToInt()} px") {
                        viewModel.updateLayerEffects(active.id, fx.copy(dropShadow = fx.dropShadow.copy(blurRadius = it)))
                    }
                }
            }
        }

        // Outer Glow
        Surface(color = tokens.panelElevated, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, tokens.hairlineBorder)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Outer Glow", style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = fx.outerGlow.enabled,
                        onCheckedChange = { viewModel.updateLayerEffects(active.id, fx.copy(outerGlow = fx.outerGlow.copy(enabled = it))) }
                    )
                }
                if (fx.outerGlow.enabled) {
                    LabeledSlider("Opacity", fx.outerGlow.opacity, 0f..1f, "${(fx.outerGlow.opacity * 100).roundToInt()}%") {
                        viewModel.updateLayerEffects(active.id, fx.copy(outerGlow = fx.outerGlow.copy(opacity = it)))
                    }
                    LabeledSlider("Spread Blur", fx.outerGlow.blurRadius, 2f..48f, "${fx.outerGlow.blurRadius.roundToInt()} px") {
                        viewModel.updateLayerEffects(active.id, fx.copy(outerGlow = fx.outerGlow.copy(blurRadius = it)))
                    }
                }
            }
        }

        // Stroke
        Surface(color = tokens.panelElevated, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, tokens.hairlineBorder)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Stroke", style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = fx.stroke.enabled,
                        onCheckedChange = { viewModel.updateLayerEffects(active.id, fx.copy(stroke = fx.stroke.copy(enabled = it))) }
                    )
                }
                if (fx.stroke.enabled) {
                    LabeledSlider("Size", fx.stroke.size, 1f..24f, "${fx.stroke.size.roundToInt()} px") {
                        viewModel.updateLayerEffects(active.id, fx.copy(stroke = fx.stroke.copy(size = it)))
                    }
                }
            }
        }

        // Color Overlay
        Surface(color = tokens.panelElevated, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, tokens.hairlineBorder)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Color Overlay", style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = fx.colorOverlay.enabled,
                        onCheckedChange = { viewModel.updateLayerEffects(active.id, fx.copy(colorOverlay = fx.colorOverlay.copy(enabled = it))) }
                    )
                }
                if (fx.colorOverlay.enabled) {
                    LabeledSlider("Opacity", fx.colorOverlay.opacity, 0f..1f, "${(fx.colorOverlay.opacity * 100).roundToInt()}%") {
                        viewModel.updateLayerEffects(active.id, fx.copy(colorOverlay = fx.colorOverlay.copy(opacity = it)))
                    }
                }
            }
        }
    }
}

@Composable
fun HistorySheetContent(
    uiState: EditorUiState,
    viewModel: EditorViewModel
) {
    val tokens = LocalStudioTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.History, contentDescription = null, tint = tokens.accentCyan)
            Text("History States (${uiState.history.size})", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(uiState.history) { index, entry ->
                val isCurrent = index == uiState.historyIndex
                val isFuture = index > uiState.historyIndex
                Surface(
                    color = if (isCurrent) tokens.accentBlue.copy(alpha = 0.22f) else tokens.panelElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (isCurrent) tokens.accentBlue else tokens.hairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { viewModel.jumpToHistory(index) }
                        .testTag("history_item_$index")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isFuture) tokens.textSecondary else tokens.textPrimary
                        )
                        Text(
                            text = if (isCurrent) "Active" else "#${index + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCurrent) tokens.accentCyan else tokens.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TypeEditorSheetContent(
    uiState: EditorUiState,
    viewModel: EditorViewModel
) {
    val tokens = LocalStudioTokens.current
    val active = uiState.document?.activeLayer
    val spec = (active?.content as? LayerContent.TextLayer)?.spec ?: TextSpec()

    var textValue by remember(active?.id) { mutableStateOf(spec.text) }
    var fontFamily by remember(active?.id) { mutableStateOf(spec.fontFamily) }
    var sizePt by remember(active?.id) { mutableFloatStateOf(spec.sizePt) }
    var bold by remember(active?.id) { mutableStateOf(spec.bold) }
    var italic by remember(active?.id) { mutableStateOf(spec.italic) }
    var alignment by remember(active?.id) { mutableStateOf(spec.alignment) }
    var colorArgb by remember(active?.id) { mutableIntStateOf(spec.colorArgb) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Type Properties", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)

        OutlinedTextField(
            value = textValue,
            onValueChange = { textValue = it },
            label = { Text("Text Content") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("type_text_input")
        )

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TypeFontFamily.entries.forEach { family ->
                FilterChip(
                    selected = fontFamily == family,
                    onClick = { fontFamily = family },
                    label = { Text(family.label, style = MaterialTheme.typography.bodySmall) }
                )
            }
        }

        LabeledSlider("Font Size", sizePt, 14f..180f, "${sizePt.roundToInt()} pt") { sizePt = it }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = bold, onClick = { bold = !bold }, label = { Text("Bold", fontWeight = FontWeight.Bold) })
            FilterChip(selected = italic, onClick = { italic = !italic }, label = { Text("Italic") })
            TextAlignment.entries.forEach { align ->
                FilterChip(
                    selected = alignment == align,
                    onClick = { alignment = align },
                    label = { Text(align.label) }
                )
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            STUDIO_SWATCHES.forEach { argb ->
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(2.dp, if (colorArgb == argb) tokens.accentCyan else tokens.hairlineBorder, CircleShape)
                        .clickable { colorArgb = argb }
                )
            }
        }

        Button(
            onClick = {
                viewModel.updateActiveTextLayer(
                    spec.copy(
                        text = textValue,
                        fontFamily = fontFamily,
                        sizePt = sizePt,
                        bold = bold,
                        italic = italic,
                        alignment = alignment,
                        colorArgb = colorArgb
                    )
                )
                viewModel.openSheet(StudioSheet.None)
            },
            colors = ButtonDefaults.buttonColors(containerColor = tokens.accentBlue),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("type_apply_button")
        ) {
            Text("Apply Type Changes")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerDialog(
    initialArgb: Int,
    onColorSelected: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    val hsv = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialArgb, it) }
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    val previewArgb = remember(hue, sat, value) {
        android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = tokens.panelSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, tokens.hairlineBorder)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Foreground Color", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(String.format("#%06X", previewArgb and 0xFFFFFF), style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(previewArgb))
                                .border(1.dp, tokens.hairlineBorder, RoundedCornerShape(6.dp))
                        )
                    }
                }

                // Hue spectrum bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                            )
                        )
                )

                LabeledSlider("Hue", hue, 0f..360f, "${hue.roundToInt()}°") { hue = it }
                LabeledSlider("Saturation", sat, 0f..1f, "${(sat * 100).roundToInt()}%") { sat = it }
                LabeledSlider("Brightness", value, 0f..1f, "${(value * 100).roundToInt()}%") { value = it }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    STUDIO_SWATCHES.forEach { argb ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(1.5.dp, tokens.hairlineBorder, CircleShape)
                                .clickable {
                                    val arr = FloatArray(3)
                                    android.graphics.Color.colorToHSV(argb, arr)
                                    hue = arr[0]; sat = arr[1]; value = arr[2]
                                }
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onColorSelected(previewArgb) },
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accentBlue),
                        modifier = Modifier.testTag("color_picker_apply")
                    ) {
                        Text("Set Color")
                    }
                }
            }
        }
    }
}

@Composable
fun CommandPaletteDialog(
    uiState: EditorUiState,
    viewModel: EditorViewModel,
    onTriggerPhotoPicker: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        if (query.isBlank()) CommandRegistry.allCommands
        else CommandRegistry.allCommands.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.category.contains(query, ignoreCase = true) ||
                it.id.contains(query, ignoreCase = true)
        }
    }

    Dialog(onDismissRequest = { viewModel.openSheet(StudioSheet.None) }) {
        Surface(
            color = tokens.panelSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, tokens.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(14.dp)
                    .heightIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text("Search commands, filters, layers…") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("command_palette_search")
                )

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { it.id }) { cmd ->
                        Surface(
                            color = tokens.panelElevated,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { viewModel.executeCommand(cmd.id, onTriggerPhotoPicker) }
                                .testTag("cmd_${cmd.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cmd.label, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                                    Text(cmd.category, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                }
                                cmd.shortcut?.let { sc ->
                                    Text(sc, style = MaterialTheme.typography.labelSmall, color = tokens.accentCyan)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExportAsDialog(
    uiState: EditorUiState,
    viewModel: EditorViewModel
) {
    val tokens = LocalStudioTokens.current
    val doc = uiState.document ?: return
    var format by remember { mutableStateOf(ExportFormat.PNG) }
    var quality by remember { mutableIntStateOf(92) }
    var scale by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(format, quality, scale) {
        viewModel.estimateExportSize(format, quality, scale)
    }

    Dialog(onDismissRequest = { viewModel.openSheet(StudioSheet.None) }) {
        Surface(
            color = tokens.panelSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, tokens.hairlineBorder)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Export As", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)

                uiState.compositeBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Export preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(tokens.canvasBackdrop)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = format == fmt,
                            onClick = { format = fmt },
                            label = { Text(fmt.ext.uppercase()) }
                        )
                    }
                }

                if (format != ExportFormat.PNG) {
                    LabeledSlider("Quality", quality.toFloat(), 20f..100f, "$quality%") {
                        quality = it.roundToInt()
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.25f, 0.5f, 1f, 1.5f).forEach { s ->
                        FilterChip(
                            selected = scale == s,
                            onClick = { scale = s },
                            label = { Text("${(s * 100).roundToInt()}%") }
                        )
                    }
                }

                val outW = (doc.width * scale).roundToInt()
                val outH = (doc.height * scale).roundToInt()
                val estText = uiState.exportEstimateBytes?.let { bytes ->
                    if (bytes >= 1024 * 1024) String.format("%.2f MB", bytes / (1024f * 1024f))
                    else "${(bytes / 1024f).roundToInt()} KB"
                } ?: "Calculating…"

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${outW} × ${outH} px", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                    Text("Est. $estText", style = MaterialTheme.typography.labelSmall, color = tokens.accentCyan)
                }

                HorizontalDivider(color = tokens.hairlineBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.exportDocument(format, quality, scale, saveToGallery = false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_share_button")
                    ) {
                        Icon(Icons.Default.IosShare, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share")
                    }
                    Button(
                        onClick = { viewModel.exportDocument(format, quality, scale, saveToGallery = true) },
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accentBlue),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_save_gallery_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewDocumentDialog(
    onCreate: (name: String, width: Int, height: Int, colorMode: ColorMode, bitDepth: BitDepth, bgArgb: Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    var name by remember { mutableStateOf("Untitled Studio") }
    var widthText by remember { mutableStateOf("1080") }
    var heightText by remember { mutableStateOf("1080") }
    var colorMode by remember { mutableStateOf(ColorMode.RGB) }
    var bitDepth by remember { mutableStateOf(BitDepth.Bits8) }
    var bgMode by remember { mutableIntStateOf(0) } // 0=White, 1=Black, 2=Transparent

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = tokens.panelSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, tokens.hairlineBorder)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("New Document", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Document Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { widthText = it.filter(Char::isDigit) },
                        label = { Text("Width (px)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it.filter(Char::isDigit) },
                        label = { Text("Height (px)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(ColorMode.RGB, ColorMode.Grayscale, ColorMode.CMYK).forEach { mode ->
                        FilterChip(
                            selected = colorMode == mode,
                            onClick = { colorMode = mode },
                            label = { Text(mode.label, style = MaterialTheme.typography.bodySmall) }
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BitDepth.entries.forEach { depth ->
                        FilterChip(
                            selected = bitDepth == depth,
                            onClick = { bitDepth = depth },
                            label = { Text(depth.label, style = MaterialTheme.typography.bodySmall) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = bgMode == 0, onClick = { bgMode = 0 }, label = { Text("White") })
                    FilterChip(selected = bgMode == 1, onClick = { bgMode = 1 }, label = { Text("Black") })
                    FilterChip(selected = bgMode == 2, onClick = { bgMode = 2 }, label = { Text("Transparent") })
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val w = (widthText.toIntOrNull() ?: 1080).coerceIn(64, 4096)
                            val h = (heightText.toIntOrNull() ?: 1080).coerceIn(64, 4096)
                            val bgArgb = when (bgMode) {
                                0 -> 0xFFFFFFFF.toInt()
                                1 -> 0xFF141418.toInt()
                                else -> null
                            }
                            onCreate(name.ifBlank { "Untitled Studio" }, w, h, colorMode, bitDepth, bgArgb)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accentBlue),
                        modifier = Modifier.testTag("new_doc_create_button")
                    ) {
                        Text("Create")
                    }
                }
            }
        }
    }
}
