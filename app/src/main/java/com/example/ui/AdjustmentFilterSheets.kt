package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.Adjustment
import com.example.model.CurvePoint
import com.example.model.FilterKind
import com.example.model.HistogramData
import com.example.model.LayerContent
import com.example.ui.theme.LocalStudioTokens
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioSheetsHost(
    uiState: EditorUiState,
    viewModel: EditorViewModel,
    onTriggerPhotoPicker: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    val sheet = uiState.activeSheet
    if (sheet == StudioSheet.None) return

    when (sheet) {
        StudioSheet.NewDocument -> {
            NewDocumentDialog(
                onCreate = { name, w, h, mode, depth, bg ->
                    viewModel.createNewDocument(name, w, h, mode, depth, bg)
                },
                onDismiss = { viewModel.openSheet(StudioSheet.None) }
            )
            return
        }
        StudioSheet.CommandPalette -> {
            CommandPaletteDialog(
                uiState = uiState,
                viewModel = viewModel,
                onTriggerPhotoPicker = onTriggerPhotoPicker
            )
            return
        }
        StudioSheet.ColorPicker -> {
            val initial = uiState.document?.foregroundArgb ?: 0xFF2F7BF5.toInt()
            ColorPickerDialog(
                initialArgb = initial,
                onColorSelected = { argb ->
                    viewModel.setForegroundColor(argb)
                    viewModel.openSheet(StudioSheet.None)
                },
                onDismiss = { viewModel.openSheet(StudioSheet.None) }
            )
            return
        }
        StudioSheet.ExportAs -> {
            ExportAsDialog(uiState = uiState, viewModel = viewModel)
            return
        }
        else -> Unit
    }

    if (uiState.document == null) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = {
            if (uiState.filterPreview != null) {
                viewModel.cancelFilterPreview()
            } else {
                viewModel.openSheet(StudioSheet.None)
            }
        },
        sheetState = sheetState,
        containerColor = tokens.panelSurface,
        contentColor = tokens.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            when (sheet) {
                StudioSheet.Layers -> LayersPanelContent(uiState = uiState, viewModel = viewModel)
                StudioSheet.Adjustments -> AdjustmentsSheetContent(uiState = uiState, viewModel = viewModel)
                StudioSheet.Filters -> FiltersSheetContent(uiState = uiState, viewModel = viewModel)
                StudioSheet.LayerStyle -> LayerStyleSheetContent(uiState = uiState, viewModel = viewModel)
                StudioSheet.History -> HistorySheetContent(uiState = uiState, viewModel = viewModel)
                StudioSheet.TypeEditor -> TypeEditorSheetContent(uiState = uiState, viewModel = viewModel)
                else -> Unit
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdjustmentsSheetContent(
    uiState: EditorUiState,
    viewModel: EditorViewModel
) {
    val tokens = LocalStudioTokens.current
    val doc = uiState.document ?: return
    val active = doc.activeLayer
    val activeAdj = (active?.content as? LayerContent.AdjustmentLayer)?.adjustment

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = tokens.accentCyan)
                Text(
                    text = activeAdj?.label ?: "Adjustments & Histogram",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary
                )
            }
            if (activeAdj != null) {
                TextButton(
                    onClick = { viewModel.openSheet(StudioSheet.None) },
                    modifier = Modifier.testTag("adjustments_done_button")
                ) {
                    Text("Done")
                }
            }
        }

        // Live Histogram / Interactive Curves
        uiState.histogram?.let { hist ->
            if (activeAdj is Adjustment.Curves) {
                CurvesEditorOverHistogram(
                    histogram = hist,
                    curves = activeAdj,
                    onUpdate = { viewModel.updateActiveAdjustment(it) }
                )
            } else {
                LiveHistogramChart(histogram = hist)
            }
        }

        // Parameter Controls for Active Adjustment Layer
        if (activeAdj != null) {
            Surface(
                color = tokens.panelElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, tokens.hairlineBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdjustmentEditorControls(
                        adjustment = activeAdj,
                        onChange = { viewModel.updateActiveAdjustment(it) }
                    )
                }
            }
        }

        Text(
            text = "Add Non-Destructive Adjustment Layer",
            style = MaterialTheme.typography.labelMedium,
            color = tokens.textSecondary
        )

        val quickPresets: List<Pair<String, () -> Adjustment>> = remember {
            listOf(
                "Brightness/Contrast" to { Adjustment.BrightnessContrast(10f, 15f) },
                "Levels" to { Adjustment.Levels() },
                "Curves" to { Adjustment.Curves() },
                "Exposure" to { Adjustment.Exposure(0.35f) },
                "Vibrance" to { Adjustment.Vibrance(30f, 0f) },
                "Hue/Saturation" to { Adjustment.HueSaturation() },
                "Color Balance" to { Adjustment.ColorBalance() },
                "Black & White" to { Adjustment.BlackWhite() },
                "Photo Filter" to { Adjustment.PhotoFilter() },
                "Invert" to { Adjustment.Invert },
                "Posterize" to { Adjustment.Posterize(5) },
                "Threshold" to { Adjustment.Threshold(0.5f) }
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPresets.forEach { (label, factory) ->
                FilterChip(
                    selected = activeAdj?.label == label,
                    onClick = { viewModel.addAdjustmentLayer(factory()) },
                    label = { Text(label, style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("add_adj_${label.lowercase().replace(" ", "_").replace("/", "_")}")
                )
            }
        }
    }
}

@Composable
fun LiveHistogramChart(
    histogram: HistogramData,
    modifier: Modifier = Modifier
) {
    val tokens = LocalStudioTokens.current
    Surface(
        color = tokens.canvasBackdrop,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, tokens.hairlineBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            ) {
                val maxPeak = max(1, histogram.luminance.maxOrNull() ?: 1).toFloat()
                val stepX = size.width / 255f

                // Grid lines
                for (i in 1..3) {
                    val x = size.width * (i / 4f)
                    drawLine(tokens.hairlineBorder.copy(alpha = 0.5f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                }

                fun drawChannel(bins: IntArray, color: Color) {
                    val path = Path()
                    path.moveTo(0f, size.height)
                    for (i in 0..255) {
                        val h = ((bins[i] / maxPeak).coerceIn(0f, 1f)) * size.height
                        path.lineTo(i * stepX, size.height - h)
                    }
                    path.lineTo(size.width, size.height)
                    path.close()
                    drawPath(path, color.copy(alpha = 0.24f))
                    val strokePath = Path()
                    for (i in 0..255) {
                        val h = ((bins[i] / maxPeak).coerceIn(0f, 1f)) * size.height
                        val pt = Offset(i * stepX, size.height - h)
                        if (i == 0) strokePath.moveTo(pt.x, pt.y) else strokePath.lineTo(pt.x, pt.y)
                    }
                    drawPath(strokePath, color.copy(alpha = 0.85f), style = Stroke(width = 1.5f))
                }

                drawChannel(histogram.red, Color(0xFFEF4444))
                drawChannel(histogram.green, Color(0xFF22C55E))
                drawChannel(histogram.blue, Color(0xFF3B82F6))
                drawChannel(histogram.luminance, tokens.textPrimary)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Mean: ${histogram.meanLuminance.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary
                )
                Text(
                    text = "Median: ${histogram.medianLuminance}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary
                )
                Text(
                    text = "StdDev: ${histogram.stdDevLuminance.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary
                )
            }
        }
    }
}

@Composable
private fun CurvesEditorOverHistogram(
    histogram: HistogramData,
    curves: Adjustment.Curves,
    onUpdate: (Adjustment.Curves) -> Unit
) {
    val tokens = LocalStudioTokens.current
    var selectedIdx by remember { mutableIntStateOf(-1) }
    val sortedPoints = remember(curves.points) { curves.points.sortedBy { it.input } }

    Surface(
        color = tokens.canvasBackdrop,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, tokens.hairlineBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tap grid to add point • Drag control points",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                TextButton(
                    onClick = { onUpdate(Adjustment.Curves()) },
                    modifier = Modifier.testTag("curves_reset_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset")
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .pointerInput(sortedPoints) {
                        detectTapGestures { offset ->
                            val xNorm = (offset.x / size.width).coerceIn(0.02f, 0.98f)
                            val yNorm = (1f - offset.y / size.height).coerceIn(0f, 1f)
                            val nearIdx = sortedPoints.indexOfFirst {
                                hypot((it.input * size.width - offset.x).toDouble(), ((1f - it.output) * size.height - offset.y).toDouble()) < 36.0
                            }
                            if (nearIdx >= 0) {
                                selectedIdx = nearIdx
                            } else {
                                val next = (sortedPoints + CurvePoint(xNorm, yNorm)).sortedBy { it.input }
                                onUpdate(curves.copy(points = next))
                            }
                        }
                    }
                    .pointerInput(sortedPoints) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                selectedIdx = sortedPoints.indexOfFirst {
                                    hypot((it.input * size.width - offset.x).toDouble(), ((1f - it.output) * size.height - offset.y).toDouble()) < 48.0
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val idx = selectedIdx
                                if (idx in sortedPoints.indices) {
                                    val xNorm = if (idx == 0) 0f else if (idx == sortedPoints.lastIndex) 1f else {
                                        (change.position.x / size.width).coerceIn(sortedPoints[idx - 1].input + 0.02f, sortedPoints[idx + 1].input - 0.02f)
                                    }
                                    val yNorm = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                                    val updated = sortedPoints.toMutableList()
                                    updated[idx] = CurvePoint(xNorm, yNorm)
                                    onUpdate(curves.copy(points = updated))
                                }
                            },
                            onDragEnd = { selectedIdx = -1 }
                        )
                    }
            ) {
                val maxPeak = max(1, histogram.luminance.maxOrNull() ?: 1).toFloat()
                val stepX = size.width / 255f

                // Histogram backdrop
                val histPath = Path().apply {
                    moveTo(0f, size.height)
                    for (i in 0..255) {
                        val h = (histogram.luminance[i] / maxPeak).coerceIn(0f, 1f) * size.height
                        lineTo(i * stepX, size.height - h)
                    }
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(histPath, tokens.textSecondary.copy(alpha = 0.22f))

                // 4x4 grid + diagonal identity line
                for (i in 1..3) {
                    val gx = size.width * (i / 4f)
                    val gy = size.height * (i / 4f)
                    drawLine(tokens.hairlineBorder, Offset(gx, 0f), Offset(gx, size.height), 1f)
                    drawLine(tokens.hairlineBorder, Offset(0f, gy), Offset(size.width, gy), 1f)
                }
                drawLine(tokens.textSecondary.copy(alpha = 0.35f), Offset(0f, size.height), Offset(size.width, 0f), 1.5f)

                // Spline curve
                val curvePath = Path()
                for (i in 0..64) {
                    val x = i / 64f
                    val y = evalPiecewiseLinearOrSmooth(sortedPoints, x)
                    val px = x * size.width
                    val py = (1f - y) * size.height
                    if (i == 0) curvePath.moveTo(px, py) else curvePath.lineTo(px, py)
                }
                drawPath(curvePath, tokens.accentCyan, style = Stroke(width = 3f, cap = StrokeCap.Round))

                // Points
                sortedPoints.forEachIndexed { i, pt ->
                    val cx = pt.input * size.width
                    val cy = (1f - pt.output) * size.height
                    drawCircle(
                        color = if (i == selectedIdx) tokens.accentBlue else Color.White,
                        radius = 7.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = tokens.canvasBackdrop,
                        radius = 4.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }
            }
        }
    }
}

private fun evalPiecewiseLinearOrSmooth(points: List<CurvePoint>, x: Float): Float {
    if (points.isEmpty()) return x
    if (x <= points.first().input) return points.first().output
    if (x >= points.last().input) return points.last().output
    for (i in 0 until points.lastIndex) {
        val a = points[i]
        val b = points[i + 1]
        if (x in a.input..b.input) {
            val t = ((x - a.input) / (b.input - a.input).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
            val smoothT = t * t * (3f - 2f * t)
            return (a.output + (b.output - a.output) * smoothT).coerceIn(0f, 1f)
        }
    }
    return x
}

@Composable
private fun AdjustmentEditorControls(
    adjustment: Adjustment,
    onChange: (Adjustment) -> Unit
) {
    when (adjustment) {
        is Adjustment.BrightnessContrast -> {
            LabeledSlider("Brightness", adjustment.brightness, -150f..150f, "${adjustment.brightness.roundToInt()}") {
                onChange(adjustment.copy(brightness = it))
            }
            LabeledSlider("Contrast", adjustment.contrast, -50f..100f, "${adjustment.contrast.roundToInt()}") {
                onChange(adjustment.copy(contrast = it))
            }
        }
        is Adjustment.Levels -> {
            LabeledSlider("Black Point", adjustment.inBlack, 0f..0.85f, "${(adjustment.inBlack * 255).roundToInt()}") {
                onChange(adjustment.copy(inBlack = it.coerceAtMost(adjustment.inWhite - 0.05f)))
            }
            LabeledSlider("Gamma", adjustment.gamma, 0.2f..3.0f, String.format("%.2f", adjustment.gamma)) {
                onChange(adjustment.copy(gamma = it))
            }
            LabeledSlider("White Point", adjustment.inWhite, 0.15f..1f, "${(adjustment.inWhite * 255).roundToInt()}") {
                onChange(adjustment.copy(inWhite = it.coerceAtLeast(adjustment.inBlack + 0.05f)))
            }
        }
        is Adjustment.Curves -> {
            Text(
                text = "${adjustment.points.size} control points active",
                style = MaterialTheme.typography.bodySmall,
                color = LocalStudioTokens.current.textSecondary
            )
        }
        is Adjustment.Exposure -> {
            LabeledSlider("Exposure", adjustment.exposure, -4f..4f, String.format("%.2f EV", adjustment.exposure)) {
                onChange(adjustment.copy(exposure = it))
            }
            LabeledSlider("Offset", adjustment.offset, -0.5f..0.5f, String.format("%.2f", adjustment.offset)) {
                onChange(adjustment.copy(offset = it))
            }
            LabeledSlider("Gamma", adjustment.gamma, 0.2f..3.0f, String.format("%.2f", adjustment.gamma)) {
                onChange(adjustment.copy(gamma = it))
            }
        }
        is Adjustment.Vibrance -> {
            LabeledSlider("Vibrance", adjustment.vibrance, -100f..100f, "${adjustment.vibrance.roundToInt()}") {
                onChange(adjustment.copy(vibrance = it))
            }
            LabeledSlider("Saturation", adjustment.saturation, -100f..100f, "${adjustment.saturation.roundToInt()}") {
                onChange(adjustment.copy(saturation = it))
            }
        }
        is Adjustment.HueSaturation -> {
            LabeledSlider("Hue", adjustment.hue, -180f..180f, "${adjustment.hue.roundToInt()}°") {
                onChange(adjustment.copy(hue = it))
            }
            LabeledSlider("Saturation", adjustment.saturation, -100f..100f, "${adjustment.saturation.roundToInt()}") {
                onChange(adjustment.copy(saturation = it))
            }
            LabeledSlider("Lightness", adjustment.lightness, -100f..100f, "${adjustment.lightness.roundToInt()}") {
                onChange(adjustment.copy(lightness = it))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Colorize", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = adjustment.colorize, onCheckedChange = { onChange(adjustment.copy(colorize = it)) })
            }
        }
        is Adjustment.ColorBalance -> {
            LabeledSlider("Cyan ↔ Red", adjustment.cyanRed, -100f..100f, "${adjustment.cyanRed.roundToInt()}") {
                onChange(adjustment.copy(cyanRed = it))
            }
            LabeledSlider("Magenta ↔ Green", adjustment.magentaGreen, -100f..100f, "${adjustment.magentaGreen.roundToInt()}") {
                onChange(adjustment.copy(magentaGreen = it))
            }
            LabeledSlider("Yellow ↔ Blue", adjustment.yellowBlue, -100f..100f, "${adjustment.yellowBlue.roundToInt()}") {
                onChange(adjustment.copy(yellowBlue = it))
            }
        }
        is Adjustment.BlackWhite -> {
            LabeledSlider("Red Weight", adjustment.redWeight, -0.5f..1.5f, String.format("%.2f", adjustment.redWeight)) {
                onChange(adjustment.copy(redWeight = it))
            }
            LabeledSlider("Green Weight", adjustment.greenWeight, -0.5f..1.5f, String.format("%.2f", adjustment.greenWeight)) {
                onChange(adjustment.copy(greenWeight = it))
            }
            LabeledSlider("Blue Weight", adjustment.blueWeight, -0.5f..1.5f, String.format("%.2f", adjustment.blueWeight)) {
                onChange(adjustment.copy(blueWeight = it))
            }
        }
        is Adjustment.PhotoFilter -> {
            val presets = listOf(
                "Warming (85)" to 0xFFEC8A00.toInt(),
                "Cooling (80)" to 0xFF006DFF.toInt(),
                "Sepia" to 0xFFAC7A33.toInt(),
                "Emerald" to 0xFF009B5C.toInt(),
                "Magenta" to 0xFFE31868.toInt()
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (name, argb) ->
                    FilterChip(
                        selected = adjustment.colorArgb == argb,
                        onClick = { onChange(adjustment.copy(colorArgb = argb)) },
                        label = { Text(name, style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = {
                            Box(Modifier.size(12.dp).background(Color(argb), CircleShape))
                        }
                    )
                }
            }
            LabeledSlider("Density", adjustment.density, 0f..1f, "${(adjustment.density * 100).roundToInt()}%") {
                onChange(adjustment.copy(density = it))
            }
        }
        Adjustment.Invert -> {
            Text("Inverts tonal values cleanly across RGB channels.", style = MaterialTheme.typography.bodySmall, color = LocalStudioTokens.current.textSecondary)
        }
        is Adjustment.Posterize -> {
            LabeledSlider("Levels", adjustment.levels.toFloat(), 2f..32f, "${adjustment.levels}") {
                onChange(adjustment.copy(levels = it.roundToInt().coerceIn(2, 32)))
            }
        }
        is Adjustment.Threshold -> {
            LabeledSlider("Threshold", adjustment.level, 0.02f..0.98f, "${(adjustment.level * 255).roundToInt()}") {
                onChange(adjustment.copy(level = it))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FiltersSheetContent(
    uiState: EditorUiState,
    viewModel: EditorViewModel
) {
    val tokens = LocalStudioTokens.current
    val preview = uiState.filterPreview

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = tokens.accentCyan)
                Text(
                    text = preview?.params?.kind?.label ?: "Filter Gallery",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary
                )
            }
            if (preview != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.cancelFilterPreview() },
                        modifier = Modifier.testTag("filter_cancel_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Cancel")
                    }
                    Button(
                        onClick = { viewModel.commitFilterPreview() },
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accentBlue),
                        modifier = Modifier.testTag("filter_apply_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Apply")
                    }
                }
            }
        }

        if (preview != null) {
            val p = preview.params
            Surface(
                color = tokens.panelElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, tokens.hairlineBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (p.kind) {
                        FilterKind.GaussianBlur, FilterKind.BoxBlur -> {
                            LabeledSlider("Radius", p.radius, 1f..48f, "${p.radius.roundToInt()} px") {
                                viewModel.updateFilterPreviewParams(p.copy(radius = it))
                            }
                        }
                        FilterKind.MotionBlur -> {
                            LabeledSlider("Distance", p.radius, 2f..60f, "${p.radius.roundToInt()} px") {
                                viewModel.updateFilterPreviewParams(p.copy(radius = it))
                            }
                            LabeledSlider("Angle", p.angle, 0f..360f, "${p.angle.roundToInt()}°") {
                                viewModel.updateFilterPreviewParams(p.copy(angle = it))
                            }
                        }
                        FilterKind.RadialBlur -> {
                            LabeledSlider("Spin / Zoom", p.amount, 5f..100f, "${p.amount.roundToInt()}%") {
                                viewModel.updateFilterPreviewParams(p.copy(amount = it))
                            }
                        }
                        FilterKind.UnsharpMask -> {
                            LabeledSlider("Amount", p.amount, 10f..250f, "${p.amount.roundToInt()}%") {
                                viewModel.updateFilterPreviewParams(p.copy(amount = it))
                            }
                            LabeledSlider("Radius", p.radius, 1f..20f, "${p.radius.roundToInt()} px") {
                                viewModel.updateFilterPreviewParams(p.copy(radius = it))
                            }
                            LabeledSlider("Threshold", p.threshold, 0f..64f, "${p.threshold.roundToInt()}") {
                                viewModel.updateFilterPreviewParams(p.copy(threshold = it))
                            }
                        }
                        FilterKind.HighPass -> {
                            LabeledSlider("Radius", p.radius, 1f..40f, "${p.radius.roundToInt()} px") {
                                viewModel.updateFilterPreviewParams(p.copy(radius = it))
                            }
                        }
                        FilterKind.Twirl, FilterKind.PinchSpherize -> {
                            LabeledSlider("Strength", p.amount, -100f..100f, "${p.amount.roundToInt()}%") {
                                viewModel.updateFilterPreviewParams(p.copy(amount = it))
                            }
                        }
                        FilterKind.Ripple -> {
                            LabeledSlider("Amplitude", p.radius, 2f..40f, "${p.radius.roundToInt()} px") {
                                viewModel.updateFilterPreviewParams(p.copy(radius = it))
                            }
                            LabeledSlider("Frequency", p.amount, 10f..150f, "${p.amount.roundToInt()}") {
                                viewModel.updateFilterPreviewParams(p.copy(amount = it))
                            }
                        }
                        FilterKind.Mosaic -> {
                            LabeledSlider("Cell Size", p.radius, 2f..48f, "${p.radius.roundToInt()} px") {
                                viewModel.updateFilterPreviewParams(p.copy(radius = it))
                            }
                        }
                        FilterKind.OilPaint -> {
                            LabeledSlider("Brush Size", p.radius, 2f..12f, "${p.radius.roundToInt()} px") {
                                viewModel.updateFilterPreviewParams(p.copy(radius = it))
                            }
                        }
                        FilterKind.Emboss -> {
                            LabeledSlider("Height", p.amount, 10f..200f, "${p.amount.roundToInt()}%") {
                                viewModel.updateFilterPreviewParams(p.copy(amount = it))
                            }
                            LabeledSlider("Angle", p.angle, 0f..360f, "${p.angle.roundToInt()}°") {
                                viewModel.updateFilterPreviewParams(p.copy(angle = it))
                            }
                        }
                        FilterKind.FindEdges, FilterKind.Solarize -> {
                            LabeledSlider("Threshold", p.threshold, 0f..200f, "${p.threshold.roundToInt()}") {
                                viewModel.updateFilterPreviewParams(p.copy(threshold = it))
                            }
                        }
                        FilterKind.AddNoise -> {
                            LabeledSlider("Amount", p.amount, 1f..100f, "${p.amount.roundToInt()}%") {
                                viewModel.updateFilterPreviewParams(p.copy(amount = it))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Monochromatic", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = p.monochromatic,
                                    onCheckedChange = { viewModel.updateFilterPreviewParams(p.copy(monochromatic = it)) }
                                )
                            }
                        }
                    }
                }
            }
        }

        val grouped = remember { FilterKind.entries.groupBy { it.category } }
        grouped.forEach { (category, items) ->
            Text(
                text = category,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items.forEach { kind ->
                    FilterChip(
                        selected = preview?.params?.kind == kind,
                        onClick = { viewModel.startFilterPreview(kind) },
                        label = { Text(kind.label, style = MaterialTheme.typography.bodySmall) },
                        modifier = Modifier.testTag("filter_chip_${kind.name}")
                    )
                }
            }
        }
    }
}

@Composable
fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    readout: String,
    onValueChange: (Float) -> Unit
) {
    val tokens = LocalStudioTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            Text(readout, style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}
