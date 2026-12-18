package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.EditorTool
import com.example.model.SelectionRegion
import com.example.model.SelectionShape
import com.example.model.SymmetryMode
import com.example.ui.theme.LocalStudioTokens
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun CanvasViewport(
    uiState: EditorUiState,
    onZoomPanChange: (Float, Float, Float) -> Unit,
    onBeginStroke: (Float, Float) -> Unit,
    onContinueStroke: (Float, Float) -> Unit,
    onEndStroke: () -> Unit,
    onMoveLayer: (Float, Float, Boolean) -> Unit,
    onSetSelection: (SelectionRegion?) -> Unit,
    onAddShape: (Float, Float, Float, Float) -> Unit,
    onTapFloodFill: (Float, Float) -> Unit,
    onTapEyedropper: (Float, Float) -> Unit,
    onTapType: (Float, Float) -> Unit,
    onUpdateCrop: (SelectionRegion) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalStudioTokens.current
    val doc = uiState.document ?: return
    val bmp = uiState.compositeBitmap
    val imageBitmap = remember(bmp) { bmp?.asImageBitmap() }

    var viewportSize by remember { mutableStateOf(IntSize(1, 1)) }
    var dragPreviewRect by remember { mutableStateOf<Rect?>(null) }
    var lassoPreviewPts by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    val infiniteTransition = rememberInfiniteTransition(label = "ants")
    val antsPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 20f,
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Restart),
        label = "antsPhase"
    )

    // Compute fitted base rectangle inside viewport
    val baseLayout = remember(viewportSize, doc.width, doc.height) {
        val vw = viewportSize.width.toFloat().coerceAtLeast(1f)
        val vh = viewportSize.height.toFloat().coerceAtLeast(1f)
        val pad = 32f
        val availW = (vw - pad).coerceAtLeast(64f)
        val availH = (vh - pad).coerceAtLeast(64f)
        val fitScale = min(availW / doc.width.toFloat(), availH / doc.height.toFloat())
        val dw = doc.width * fitScale
        val dh = doc.height * fitScale
        val ox = (vw - dw) * 0.5f
        val oy = (vh - dh) * 0.5f
        Triple(fitScale, ox, oy)
    }

    fun screenToDoc(sx: Float, sy: Float): Pair<Float, Float> {
        val (fitScale, ox, oy) = baseLayout
        val vw = viewportSize.width * 0.5f
        val vh = viewportSize.height * 0.5f
        val unzoomedX = (sx - vw - uiState.panX) / uiState.zoomScale + vw
        val unzoomedY = (sy - vh - uiState.panY) / uiState.zoomScale + vh
        val dx = (unzoomedX - ox) / fitScale
        val dy = (unzoomedY - oy) / fitScale
        return dx to dy
    }

    fun docToScreen(dx: Float, dy: Float): Offset {
        val (fitScale, ox, oy) = baseLayout
        val vw = viewportSize.width * 0.5f
        val vh = viewportSize.height * 0.5f
        val baseX = ox + dx * fitScale
        val baseY = oy + dy * fitScale
        val sx = (baseX - vw) * uiState.zoomScale + vw + uiState.panX
        val sy = (baseY - vh) * uiState.zoomScale + vh + uiState.panY
        return Offset(sx, sy)
    }

    Box(
        modifier = modifier
            .background(tokens.canvasBackdrop)
            .onSizeChanged { viewportSize = it }
            .pointerInput(uiState.activeTool, doc.id, doc.width, doc.height, uiState.zoomScale, uiState.panX, uiState.panY) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var multiTouch = false
                    var startDoc = screenToDoc(down.position.x, down.position.y)
                    var prevScreen = down.position
                    var totalMoveDx = 0f
                    var totalMoveDy = 0f

                    val tool = uiState.activeTool
                    when (tool) {
                        EditorTool.Brush, EditorTool.Eraser -> onBeginStroke(startDoc.first, startDoc.second)
                        EditorTool.Lasso -> lassoPreviewPts = listOf(startDoc)
                        EditorTool.Eyedropper -> onTapEyedropper(startDoc.first, startDoc.second)
                        else -> Unit
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (pressed.size >= 2) {
                            if (!multiTouch) {
                                multiTouch = true
                                if (tool == EditorTool.Brush || tool == EditorTool.Eraser) {
                                    onEndStroke()
                                }
                                dragPreviewRect = null
                                lassoPreviewPts = emptyList()
                            }
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val nextZoom = (uiState.zoomScale * zoomChange).coerceIn(0.25f, 8f)
                            onZoomPanChange(nextZoom, uiState.panX + panChange.x, uiState.panY + panChange.y)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                            continue
                        }

                        if (multiTouch) continue
                        val change = pressed.first()
                        val curScreen = change.position
                        val curDoc = screenToDoc(curScreen.x, curScreen.y)

                        when (tool) {
                            EditorTool.ZoomPan -> {
                                val delta = curScreen - prevScreen
                                onZoomPanChange(uiState.zoomScale, uiState.panX + delta.x, uiState.panY + delta.y)
                            }
                            EditorTool.Brush, EditorTool.Eraser -> {
                                onContinueStroke(curDoc.first, curDoc.second)
                            }
                            EditorTool.Eyedropper -> {
                                onTapEyedropper(curDoc.first, curDoc.second)
                            }
                            EditorTool.Move -> {
                                val (fitScale, _, _) = baseLayout
                                val ddx = (curScreen.x - prevScreen.x) / (fitScale * uiState.zoomScale)
                                val ddy = (curScreen.y - prevScreen.y) / (fitScale * uiState.zoomScale)
                                totalMoveDx += ddx
                                totalMoveDy += ddy
                                onMoveLayer(ddx, ddy, false)
                            }
                            EditorTool.MarqueeRect, EditorTool.MarqueeEllipse, EditorTool.Shape, EditorTool.Crop -> {
                                dragPreviewRect = Rect(
                                    min(startDoc.first, curDoc.first),
                                    min(startDoc.second, curDoc.second),
                                    max(startDoc.first, curDoc.first),
                                    max(startDoc.second, curDoc.second)
                                )
                            }
                            EditorTool.Lasso -> {
                                lassoPreviewPts = lassoPreviewPts + curDoc
                            }
                            else -> Unit
                        }
                        prevScreen = curScreen
                        if (change.positionChanged()) change.consume()
                    }

                    if (!multiTouch) {
                        val endDoc = screenToDoc(prevScreen.x, prevScreen.y)
                        when (tool) {
                            EditorTool.Brush, EditorTool.Eraser -> onEndStroke()
                            EditorTool.Move -> if (totalMoveDx != 0f || totalMoveDy != 0f) {
                                onMoveLayer(0f, 0f, true)
                            }
                            EditorTool.MarqueeRect -> {
                                val r = dragPreviewRect
                                if (r != null && r.width > 4f && r.height > 4f) {
                                    onSetSelection(SelectionRegion(SelectionShape.Rectangle, r.left, r.top, r.right, r.bottom))
                                } else {
                                    onSetSelection(null)
                                }
                                dragPreviewRect = null
                            }
                            EditorTool.MarqueeEllipse -> {
                                val r = dragPreviewRect
                                if (r != null && r.width > 4f && r.height > 4f) {
                                    onSetSelection(SelectionRegion(SelectionShape.Ellipse, r.left, r.top, r.right, r.bottom))
                                } else {
                                    onSetSelection(null)
                                }
                                dragPreviewRect = null
                            }
                            EditorTool.Lasso -> {
                                if (lassoPreviewPts.size >= 4) {
                                    val xs = lassoPreviewPts.map { it.first }
                                    val ys = lassoPreviewPts.map { it.second }
                                    onSetSelection(
                                        SelectionRegion(
                                            SelectionShape.Lasso,
                                            xs.min(), ys.min(), xs.max(), ys.max(),
                                            lassoPoints = lassoPreviewPts
                                        )
                                    )
                                } else {
                                    onSetSelection(null)
                                }
                                lassoPreviewPts = emptyList()
                            }
                            EditorTool.Shape -> {
                                val r = dragPreviewRect
                                if (r != null && r.width > 8f && r.height > 8f) {
                                    onAddShape(r.left, r.top, r.right, r.bottom)
                                }
                                dragPreviewRect = null
                            }
                            EditorTool.Crop -> {
                                val r = dragPreviewRect
                                if (r != null && r.width > 16f && r.height > 16f) {
                                    onUpdateCrop(
                                        SelectionRegion(
                                            SelectionShape.Rectangle,
                                            r.left.coerceIn(0f, doc.width.toFloat()),
                                            r.top.coerceIn(0f, doc.height.toFloat()),
                                            r.right.coerceIn(0f, doc.width.toFloat()),
                                            r.bottom.coerceIn(0f, doc.height.toFloat())
                                        )
                                    )
                                }
                                dragPreviewRect = null
                            }
                            EditorTool.FillGradient -> onTapFloodFill(endDoc.first, endDoc.second)
                            EditorTool.Type -> onTapType(endDoc.first, endDoc.second)
                            else -> Unit
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topLeft = docToScreen(0f, 0f)
            val bottomRight = docToScreen(doc.width.toFloat(), doc.height.toFloat())
            val canvasW = (bottomRight.x - topLeft.x).coerceAtLeast(1f)
            val canvasH = (bottomRight.y - topLeft.y).coerceAtLeast(1f)

            // Checkerboard backdrop clipped to document bounds
            val cell = 16f
            val cols = (canvasW / cell).toInt() + 1
            val rows = (canvasH / cell).toInt() + 1
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val x = topLeft.x + c * cell
                    val y = topLeft.y + r * cell
                    val w = min(cell, bottomRight.x - x)
                    val h = min(cell, bottomRight.y - y)
                    if (w > 0f && h > 0f) {
                        drawRect(
                            color = if ((r + c) % 2 == 0) tokens.checkerLight else tokens.checkerDark,
                            topLeft = Offset(x, y),
                            size = Size(w, h)
                        )
                    }
                }
            }

            // Composited Document Image
            if (imageBitmap != null) {
                drawImage(
                    image = imageBitmap,
                    dstOffset = IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()),
                    dstSize = IntSize(canvasW.roundToInt(), canvasH.roundToInt())
                )
            }

            // Document Border
            drawRect(
                color = tokens.hairlineBorder,
                topLeft = topLeft,
                size = Size(canvasW, canvasH),
                style = Stroke(width = 1.5f)
            )

            // Optional Grid Overlay
            if (doc.showGrid) {
                val step = max(32f, doc.width / 12f)
                var gx = step
                while (gx < doc.width) {
                    val p0 = docToScreen(gx, 0f)
                    val p1 = docToScreen(gx, doc.height.toFloat())
                    drawLine(Color.White.copy(alpha = 0.22f), p0, p1, strokeWidth = 1f)
                    gx += step
                }
                var gy = step
                while (gy < doc.height) {
                    val p0 = docToScreen(0f, gy)
                    val p1 = docToScreen(doc.width.toFloat(), gy)
                    drawLine(Color.White.copy(alpha = 0.22f), p0, p1, strokeWidth = 1f)
                    gy += step
                }
            }

            // Symmetry Axes Overlay
            if ((uiState.activeTool == EditorTool.Brush || uiState.activeTool == EditorTool.Eraser) &&
                uiState.brushSettings.symmetry != SymmetryMode.None
            ) {
                val symColor = tokens.accentCyan.copy(alpha = 0.7f)
                val symDash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                if (uiState.brushSettings.symmetry == SymmetryMode.Vertical ||
                    uiState.brushSettings.symmetry == SymmetryMode.Dual ||
                    uiState.brushSettings.symmetry == SymmetryMode.Radial4
                ) {
                    drawLine(
                        symColor,
                        docToScreen(doc.width * 0.5f, 0f),
                        docToScreen(doc.width * 0.5f, doc.height.toFloat()),
                        strokeWidth = 2f,
                        pathEffect = symDash
                    )
                }
                if (uiState.brushSettings.symmetry == SymmetryMode.Horizontal ||
                    uiState.brushSettings.symmetry == SymmetryMode.Dual ||
                    uiState.brushSettings.symmetry == SymmetryMode.Radial4
                ) {
                    drawLine(
                        symColor,
                        docToScreen(0f, doc.height * 0.5f),
                        docToScreen(doc.width.toFloat(), doc.height * 0.5f),
                        strokeWidth = 2f,
                        pathEffect = symDash
                    )
                }
            }

            // Active Selection Marching Ants
            val sel = doc.selection
            if (sel != null) {
                val dashWhite = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), antsPhase)
                val dashBlack = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), antsPhase + 10f)
                val s0 = docToScreen(sel.normalizedLeft, sel.normalizedTop)
                val s1 = docToScreen(sel.normalizedRight, sel.normalizedBottom)
                when (sel.shape) {
                    SelectionShape.Rectangle -> {
                        drawRect(Color.Black, s0, Size(s1.x - s0.x, s1.y - s0.y), style = Stroke(2.5f, pathEffect = dashBlack))
                        drawRect(Color.White, s0, Size(s1.x - s0.x, s1.y - s0.y), style = Stroke(2.5f, pathEffect = dashWhite))
                    }
                    SelectionShape.Ellipse -> {
                        drawOval(Color.Black, s0, Size(s1.x - s0.x, s1.y - s0.y), style = Stroke(2.5f, pathEffect = dashBlack))
                        drawOval(Color.White, s0, Size(s1.x - s0.x, s1.y - s0.y), style = Stroke(2.5f, pathEffect = dashWhite))
                    }
                    SelectionShape.Lasso -> if (sel.lassoPoints.size >= 3) {
                        val p = Path()
                        val first = docToScreen(sel.lassoPoints.first().first, sel.lassoPoints.first().second)
                        p.moveTo(first.x, first.y)
                        for (i in 1 until sel.lassoPoints.size) {
                            val pt = docToScreen(sel.lassoPoints[i].first, sel.lassoPoints[i].second)
                            p.lineTo(pt.x, pt.y)
                        }
                        p.close()
                        drawPath(p, Color.Black, style = Stroke(2.5f, pathEffect = dashBlack))
                        drawPath(p, Color.White, style = Stroke(2.5f, pathEffect = dashWhite))
                    }
                }
            }

            // Live Drag Preview (Marquee / Shape / Lasso)
            dragPreviewRect?.let { r ->
                val p0 = docToScreen(r.left, r.top)
                val p1 = docToScreen(r.right, r.bottom)
                drawRect(
                    color = tokens.accentBlue,
                    topLeft = p0,
                    size = Size(p1.x - p0.x, p1.y - p0.y),
                    style = Stroke(width = 2.5f)
                )
            }
            if (lassoPreviewPts.size >= 2) {
                val p = Path()
                val f = docToScreen(lassoPreviewPts.first().first, lassoPreviewPts.first().second)
                p.moveTo(f.x, f.y)
                for (i in 1 until lassoPreviewPts.size) {
                    val pt = docToScreen(lassoPreviewPts[i].first, lassoPreviewPts[i].second)
                    p.lineTo(pt.x, pt.y)
                }
                drawPath(p, tokens.accentCyan, style = Stroke(2.5f))
            }

            // Crop Frame Overlay
            if (uiState.activeTool == EditorTool.Crop) {
                uiState.cropRect?.let { crop ->
                    val c0 = docToScreen(crop.normalizedLeft, crop.normalizedTop)
                    val c1 = docToScreen(crop.normalizedRight, crop.normalizedBottom)
                    drawRect(
                        color = tokens.accentCyan,
                        topLeft = c0,
                        size = Size(c1.x - c0.x, c1.y - c0.y),
                        style = Stroke(width = 3f)
                    )
                    // Rule of thirds guides inside crop frame
                    val cw = c1.x - c0.x
                    val ch = c1.y - c0.y
                    for (k in 1..2) {
                        val f = k / 3f
                        drawLine(Color.White.copy(alpha = 0.45f), Offset(c0.x + cw * f, c0.y), Offset(c0.x + cw * f, c1.y), 1f)
                        drawLine(Color.White.copy(alpha = 0.45f), Offset(c0.x, c0.y + ch * f), Offset(c1.x, c0.y + ch * f), 1f)
                    }
                }
            }

            // Optional Rulers Overlay
            if (doc.showRulers) {
                drawRect(tokens.toolbarSurface.copy(alpha = 0.9f), Offset.Zero, Size(size.width, 20f))
                drawRect(tokens.toolbarSurface.copy(alpha = 0.9f), Offset.Zero, Size(20f, size.height))
                var tx = 20f
                while (tx < size.width) {
                    drawLine(tokens.textSecondary.copy(alpha = 0.6f), Offset(tx, 12f), Offset(tx, 20f), 1f)
                    tx += 32f
                }
                var ty = 20f
                while (ty < size.height) {
                    drawLine(tokens.textSecondary.copy(alpha = 0.6f), Offset(12f, ty), Offset(20f, ty), 1f)
                    ty += 32f
                }
            }
        }
    }
}
