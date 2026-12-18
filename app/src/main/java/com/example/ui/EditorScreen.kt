package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ColorMode
import com.example.model.EditorTool
import com.example.model.ShapeKind
import com.example.model.SymmetryMode
import com.example.ui.theme.LocalStudioTokens
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun EditorScreen(
    uiState: EditorUiState,
    viewModel: EditorViewModel,
    onTriggerPhotoPicker: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    val doc = uiState.document ?: return
    var showOverflowMenu by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusMessage) {
        if (uiState.statusMessage != null) {
            delay(2500)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = tokens.canvasBackdrop,
        topBar = {
            Column(modifier = Modifier.background(tokens.toolbarSurface)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.closeDocumentToHome() },
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Home", tint = tokens.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doc.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${doc.width}×${doc.height} • ${(uiState.zoomScale * 100).roundToInt()}% • ${doc.colorMode.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { viewModel.undo() },
                        enabled = uiState.canUndo,
                        modifier = Modifier.testTag("undo_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (uiState.canUndo) tokens.textPrimary else tokens.textSecondary.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = { viewModel.redo() },
                        enabled = uiState.canRedo,
                        modifier = Modifier.testTag("redo_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo",
                            tint = if (uiState.canRedo) tokens.textPrimary else tokens.textSecondary.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = { viewModel.openSheet(StudioSheet.CommandPalette) },
                        modifier = Modifier.testTag("command_palette_button")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Command Palette", tint = tokens.textPrimary)
                    }
                    IconButton(
                        onClick = { viewModel.openSheet(StudioSheet.ExportAs) },
                        modifier = Modifier.testTag("export_button")
                    ) {
                        Icon(Icons.Default.IosShare, contentDescription = "Export As", tint = tokens.accentCyan)
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("more_menu_button")
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Document Menu", tint = tokens.textPrimary)
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Save Project") },
                                leadingIcon = { Icon(Icons.Default.Save, contentDescription = null) },
                                onClick = { showOverflowMenu = false; viewModel.saveActiveProjectSilently() }
                            )
                            DropdownMenuItem(
                                text = { Text(if (doc.showGrid) "Hide Pixel Grid" else "Show Pixel Grid") },
                                leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null) },
                                onClick = { showOverflowMenu = false; viewModel.toggleGrid() }
                            )
                            DropdownMenuItem(
                                text = { Text(if (doc.showRulers) "Hide Rulers" else "Show Rulers") },
                                onClick = { showOverflowMenu = false; viewModel.toggleRulers() }
                            )
                            DropdownMenuItem(
                                text = { Text("Rotate 90° CW") },
                                onClick = { showOverflowMenu = false; viewModel.rotateCanvas90(true) }
                            )
                            DropdownMenuItem(
                                text = { Text("Flip Horizontal") },
                                onClick = { showOverflowMenu = false; viewModel.flipCanvas(true) }
                            )
                            DropdownMenuItem(
                                text = { Text("Fit Canvas on Screen") },
                                onClick = { showOverflowMenu = false; viewModel.resetZoomFit() }
                            )
                            DropdownMenuItem(
                                text = { Text("Soft Proof: ${if (doc.colorMode == ColorMode.CMYK) "Switch to RGB" else "CMYK Gamut"}") },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.setColorMode(if (doc.colorMode == ColorMode.CMYK) ColorMode.RGB else ColorMode.CMYK)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Switch Theme") },
                                onClick = { showOverflowMenu = false; viewModel.toggleTheme() }
                            )
                        }
                    }
                }
                if (uiState.isRendering) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = tokens.accentBlue
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(tokens.hairlineBorder)
                    )
                }
                ToolOptionsBar(uiState = uiState, viewModel = viewModel)
            }
        }
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val isWideTablet = maxWidth >= 840.dp

            if (isWideTablet) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left Vertical Tool Rail on Tablet
                    Surface(
                        color = tokens.toolbarSurface,
                        modifier = Modifier
                            .width(68.dp)
                            .fillMaxHeight()
                    ) {
                        ToolRailVertical(uiState = uiState, viewModel = viewModel)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        CanvasViewport(
                            uiState = uiState,
                            onZoomPanChange = viewModel::updateZoomPan,
                            onBeginStroke = viewModel::beginStroke,
                            onContinueStroke = viewModel::continueStroke,
                            onEndStroke = viewModel::endStroke,
                            onMoveLayer = viewModel::moveActiveLayerBy,
                            onSetSelection = viewModel::setSelection,
                            onAddShape = viewModel::addShapeLayer,
                            onTapFloodFill = viewModel::applyFloodFillAt,
                            onTapEyedropper = viewModel::sampleEyedropperAt,
                            onTapType = viewModel::placeOrEditTextAt,
                            onUpdateCrop = viewModel::updateCropRect,
                            modifier = Modifier.fillMaxSize()
                        )
                        StatusOverlayPill(uiState = uiState, modifier = Modifier.align(Alignment.TopCenter))
                    }
                    // Right Studio Dock on Tablet
                    Surface(
                        color = tokens.panelSurface,
                        border = BorderStroke(1.dp, tokens.hairlineBorder),
                        modifier = Modifier
                            .width(310.dp)
                            .fillMaxHeight()
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            StudioPanelTabsRow(uiState = uiState, viewModel = viewModel)
                            LayersPanelContent(uiState = uiState, viewModel = viewModel)
                        }
                    }
                }
            } else {
                // Compact Phone Layout: Canvas fills center, Tool Strip + Studio Panels at bottom
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        CanvasViewport(
                            uiState = uiState,
                            onZoomPanChange = viewModel::updateZoomPan,
                            onBeginStroke = viewModel::beginStroke,
                            onContinueStroke = viewModel::continueStroke,
                            onEndStroke = viewModel::endStroke,
                            onMoveLayer = viewModel::moveActiveLayerBy,
                            onSetSelection = viewModel::setSelection,
                            onAddShape = viewModel::addShapeLayer,
                            onTapFloodFill = viewModel::applyFloodFillAt,
                            onTapEyedropper = viewModel::sampleEyedropperAt,
                            onTapType = viewModel::placeOrEditTextAt,
                            onUpdateCrop = viewModel::updateCropRect,
                            modifier = Modifier.fillMaxSize()
                        )
                        StatusOverlayPill(uiState = uiState, modifier = Modifier.align(Alignment.TopCenter))

                        // Active Layer / Mask quick chip at bottom-left of canvas
                        doc.activeLayer?.let { active ->
                            Surface(
                                color = tokens.panelSurface.copy(alpha = 0.88f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, tokens.hairlineBorder),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                                    .clickable { viewModel.openSheet(StudioSheet.Layers) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Layers, contentDescription = null, tint = tokens.accentCyan, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = if (uiState.editingMask) "${active.name} [Mask]" else active.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Dock: Tools + Panel Shortcuts
                    Surface(
                        color = tokens.toolbarSurface,
                        border = BorderStroke(1.dp, tokens.hairlineBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Column {
                            ToolStripHorizontal(uiState = uiState, viewModel = viewModel)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(tokens.hairlineBorder)
                            )
                            StudioPanelTabsRow(uiState = uiState, viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }

    // Modal Studio Sheets & Dialogs
    StudioSheetsHost(
        uiState = uiState,
        viewModel = viewModel,
        onTriggerPhotoPicker = onTriggerPhotoPicker
    )
}

@Composable
private fun StatusOverlayPill(uiState: EditorUiState, modifier: Modifier = Modifier) {
    val tokens = LocalStudioTokens.current
    AnimatedVisibility(
        visible = uiState.statusMessage != null,
        modifier = modifier.padding(top = 10.dp)
    ) {
        Surface(
            color = tokens.panelElevated.copy(alpha = 0.94f),
            shape = CircleShape,
            border = BorderStroke(1.dp, tokens.accentBlue.copy(alpha = 0.5f))
        ) {
            Text(
                text = uiState.statusMessage.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = tokens.textPrimary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun ToolOptionsBar(uiState: EditorUiState, viewModel: EditorViewModel) {
    val tokens = LocalStudioTokens.current
    val doc = uiState.document ?: return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(tokens.panelSurface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Foreground / Background color swatch pair
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(doc.foregroundArgb))
                    .clickable { viewModel.openSheet(StudioSheet.ColorPicker) }
                    .testTag("foreground_color_swatch")
            )
            IconButton(
                onClick = { viewModel.swapColors() },
                modifier = Modifier.testTag("swap_colors_button")
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = "Swap Foreground/Background", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
            }
        }

        when (uiState.activeTool) {
            EditorTool.Brush, EditorTool.Eraser -> {
                val bs = uiState.brushSettings
                Text("Size ${bs.size.roundToInt()}px", style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
                Slider(
                    value = bs.size,
                    onValueChange = { viewModel.updateBrushSettings(bs.copy(size = it)) },
                    valueRange = 4f..140f,
                    modifier = Modifier.width(100.dp)
                )
                Text("Hard ${(bs.hardness * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                Slider(
                    value = bs.hardness,
                    onValueChange = { viewModel.updateBrushSettings(bs.copy(hardness = it)) },
                    valueRange = 0.05f..1f,
                    modifier = Modifier.width(80.dp)
                )
                Text("Op ${(bs.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                Slider(
                    value = bs.opacity,
                    onValueChange = { viewModel.updateBrushSettings(bs.copy(opacity = it)) },
                    valueRange = 0.05f..1f,
                    modifier = Modifier.width(80.dp)
                )
                SymmetryMode.entries.forEach { sym ->
                    FilterChip(
                        selected = bs.symmetry == sym,
                        onClick = { viewModel.updateBrushSettings(bs.copy(symmetry = sym)) },
                        label = { Text(sym.label, style = MaterialTheme.typography.bodySmall) }
                    )
                }
            }
            EditorTool.Shape -> {
                ShapeKind.entries.forEach { kind ->
                    FilterChip(
                        selected = uiState.activeShapeKind == kind,
                        onClick = { viewModel.setActiveShapeKind(kind) },
                        label = { Text(kind.label, style = MaterialTheme.typography.bodySmall) }
                    )
                }
            }
            EditorTool.MarqueeRect, EditorTool.MarqueeEllipse, EditorTool.Lasso -> {
                TextButton(onClick = { viewModel.selectAll() }) { Text("Select All") }
                if (doc.selection != null) {
                    TextButton(onClick = { viewModel.invertSelection() }) { Text("Invert") }
                    TextButton(onClick = { viewModel.maskFromSelection() }) { Text("Mask") }
                    TextButton(onClick = { viewModel.setSelection(null) }) { Text("Deselect") }
                } else {
                    Text("Drag on canvas to create selection", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                }
            }
            EditorTool.FillGradient -> {
                TextButton(onClick = { viewModel.addGradientFillLayer(90f) }) {
                    Text("+ Gradient Fill Layer")
                }
                Text("Tap canvas to flood-fill Pixel layer", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            }
            EditorTool.Crop -> {
                Text("Drag frame to crop", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                TextButton(onClick = { viewModel.commitCrop() }) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Apply Crop")
                }
                TextButton(onClick = { viewModel.selectTool(EditorTool.Move) }) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Cancel")
                }
            }
            else -> {
                Text(
                    text = "${uiState.activeTool.label}: ${uiState.activeTool.shortHint}",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
        }
    }
}

private fun toolIcon(tool: EditorTool): ImageVector = when (tool) {
    EditorTool.Move -> Icons.Default.OpenWith
    EditorTool.MarqueeRect -> Icons.Default.SelectAll
    EditorTool.MarqueeEllipse -> Icons.Default.RadioButtonUnchecked
    EditorTool.Lasso -> Icons.Default.Gesture
    EditorTool.Brush -> Icons.Default.Brush
    EditorTool.Eraser -> Icons.Default.CleaningServices
    EditorTool.FillGradient -> Icons.Default.FormatColorFill
    EditorTool.Eyedropper -> Icons.Default.Colorize
    EditorTool.Type -> Icons.Default.TextFields
    EditorTool.Shape -> Icons.Default.Category
    EditorTool.Crop -> Icons.Default.Crop
    EditorTool.ZoomPan -> Icons.Default.PanTool
}

@Composable
private fun ToolStripHorizontal(uiState: EditorUiState, viewModel: EditorViewModel) {
    val tokens = LocalStudioTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EditorTool.entries.forEach { tool ->
            val selected = uiState.activeTool == tool
            Surface(
                color = if (selected) tokens.accentBlue.copy(alpha = 0.22f) else Color.Transparent,
                shape = RoundedCornerShape(8.dp),
                border = if (selected) BorderStroke(1.dp, tokens.accentBlue) else null,
                modifier = Modifier
                    .clickable { viewModel.selectTool(tool) }
                    .testTag("tool_${tool.name}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = toolIcon(tool),
                        contentDescription = tool.label,
                        tint = if (selected) tokens.accentCyan else tokens.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = tool.label.substringBefore(" "),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) tokens.textPrimary else tokens.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolRailVertical(uiState: EditorUiState, viewModel: EditorViewModel) {
    val tokens = LocalStudioTokens.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        EditorTool.entries.forEach { tool ->
            val selected = uiState.activeTool == tool
            IconButton(
                onClick = { viewModel.selectTool(tool) },
                modifier = Modifier
                    .background(
                        if (selected) tokens.accentBlue.copy(alpha = 0.24f) else Color.Transparent,
                        RoundedCornerShape(8.dp)
                    )
                    .testTag("tool_rail_${tool.name}")
            ) {
                Icon(
                    imageVector = toolIcon(tool),
                    contentDescription = tool.label,
                    tint = if (selected) tokens.accentCyan else tokens.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun StudioPanelTabsRow(uiState: EditorUiState, viewModel: EditorViewModel) {
    val tokens = LocalStudioTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        PanelTabButton("Layers", Icons.Default.Layers, uiState.activeSheet == StudioSheet.Layers, "tab_layers") {
            viewModel.openSheet(StudioSheet.Layers)
        }
        PanelTabButton("Adjust", Icons.Default.Tune, uiState.activeSheet == StudioSheet.Adjustments, "tab_adjustments") {
            viewModel.openSheet(StudioSheet.Adjustments)
        }
        PanelTabButton("Filters", Icons.Default.AutoFixHigh, uiState.activeSheet == StudioSheet.Filters, "tab_filters") {
            viewModel.openSheet(StudioSheet.Filters)
        }
        PanelTabButton("Styles", Icons.Default.Deselect, uiState.activeSheet == StudioSheet.LayerStyle, "tab_styles") {
            viewModel.openSheet(StudioSheet.LayerStyle)
        }
        PanelTabButton("History", Icons.Default.History, uiState.activeSheet == StudioSheet.History, "tab_history") {
            viewModel.openSheet(StudioSheet.History)
        }
    }
}

@Composable
private fun PanelTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    Surface(
        color = if (selected) tokens.accentBlue.copy(alpha = 0.2f) else Color.Transparent,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) tokens.accentCyan else tokens.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) tokens.textPrimary else tokens.textSecondary
            )
        }
    }
}
