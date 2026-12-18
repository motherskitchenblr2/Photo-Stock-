package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.ProjectRepository
import com.example.data.SavedProjectSummary
import com.example.engine.BlendMath
import com.example.engine.BrushEngine
import com.example.engine.DocumentCompositor
import com.example.engine.ImageFilters
import com.example.model.Adjustment
import com.example.model.BitDepth
import com.example.model.BlendMode
import com.example.model.BrushSettings
import com.example.model.ColorMode
import com.example.model.EditorTool
import com.example.model.ExportFormat
import com.example.model.FillSpec
import com.example.model.FilterKind
import com.example.model.FilterParams
import com.example.model.GradientStyle
import com.example.model.HistogramData
import com.example.model.HistoryEntry
import com.example.model.LabelColor
import com.example.model.Layer
import com.example.model.LayerContent
import com.example.model.LayerEffects
import com.example.model.LayerMask
import com.example.model.PhotoDocument
import com.example.model.SelectionRegion
import com.example.model.SelectionShape
import com.example.model.ShapeKind
import com.example.model.ShapeSpec
import com.example.model.TextAlignment
import com.example.model.TextSpec
import com.example.model.TypeFontFamily
import com.example.ui.theme.StudioThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class StudioSheet {
    None,
    Layers,
    Adjustments,
    Filters,
    History,
    LayerStyle,
    TypeEditor,
    ColorPicker,
    CommandPalette,
    ExportAs,
    NewDocument
}

data class FilterPreviewState(
    val params: FilterParams,
    val originalLayerBitmap: Bitmap
)

data class EditorUiState(
    val themeMode: StudioThemeMode = StudioThemeMode.DarkPro,
    val document: PhotoDocument? = null,
    val compositeBitmap: Bitmap? = null,
    val histogram: HistogramData? = null,
    val isRendering: Boolean = false,
    val activeTool: EditorTool = EditorTool.Brush,
    val brushSettings: BrushSettings = BrushSettings(),
    val activeShapeKind: ShapeKind = ShapeKind.Rectangle,
    val fillGradientMode: Boolean = false,
    val activeSheet: StudioSheet = StudioSheet.None,
    val editingMask: Boolean = false,
    val history: List<HistoryEntry> = emptyList(),
    val historyIndex: Int = -1,
    val savedProjects: List<SavedProjectSummary> = emptyList(),
    val filterPreview: FilterPreviewState? = null,
    val statusMessage: String? = null,
    val zoomScale: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val cropRect: SelectionRegion? = null,
    val exportEstimateBytes: Long? = null,
    val shareIntent: Intent? = null,
    val eyedropperSampleArgb: Int? = null
) {
    val canUndo: Boolean get() = historyIndex > 0
    val canRedo: Boolean get() = historyIndex in 0 until history.lastIndex
}

class EditorViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = ProjectRepository(application)
    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private val interTypeface: Typeface? = ResourcesCompat.getFont(application, R.font.inter)
    private val monoTypeface: Typeface? = ResourcesCompat.getFont(application, R.font.jetbrains_mono)

    private var renderJob: Job? = null
    private var activeStrokeBitmap: Bitmap? = null
    private var activeStrokeIsMask: Boolean = false
    private var lastStrokePt: Pair<Float, Float>? = null

    init {
        refreshSavedProjects()
    }

    private fun resolveTypeface(family: TypeFontFamily, bold: Boolean, italic: Boolean): Typeface {
        val base = when (family) {
            TypeFontFamily.Inter -> interTypeface ?: Typeface.SANS_SERIF
            TypeFontFamily.Mono -> monoTypeface ?: Typeface.MONOSPACE
            TypeFontFamily.Serif -> Typeface.SERIF
            TypeFontFamily.Sans -> Typeface.SANS_SERIF
        }
        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        return Typeface.create(base, style)
    }

    fun refreshSavedProjects() {
        viewModelScope.launch {
            val list = repo.listSavedProjects()
            _state.update { it.copy(savedProjects = list) }
        }
    }

    fun openSampleWave() {
        viewModelScope.launch {
            _state.update { it.copy(isRendering = true) }
            val doc = repo.createSampleWaveDocument()
            openDocumentInternal(doc, "Open Great Wave Studio")
        }
    }

    fun openSampleAlpine() {
        viewModelScope.launch {
            _state.update { it.copy(isRendering = true) }
            val doc = repo.createSampleAlpineDocument()
            openDocumentInternal(doc, "Open Alpine Dawn")
        }
    }

    fun createNewDocument(
        name: String,
        width: Int,
        height: Int,
        colorMode: ColorMode,
        bitDepth: BitDepth,
        backgroundArgb: Int?
    ) {
        val doc = repo.createBlankDocument(name, width, height, colorMode, bitDepth, backgroundArgb)
        openDocumentInternal(doc, "New Document")
        _state.update { it.copy(activeSheet = StudioSheet.None) }
    }

    fun openPhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(isRendering = true) }
            val doc = repo.loadDocumentFromUri(uri)
            if (doc != null) {
                openDocumentInternal(doc, "Open Photo")
            } else {
                _state.update { it.copy(isRendering = false, statusMessage = "Could not decode image") }
            }
        }
    }

    fun openSavedProject(projectId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isRendering = true) }
            val doc = repo.loadSavedProject(projectId)
            if (doc != null) {
                openDocumentInternal(doc, "Open ${doc.name}")
            } else {
                _state.update { it.copy(isRendering = false, statusMessage = "Could not open saved project") }
            }
        }
    }

    fun deleteSavedProject(projectId: String) {
        viewModelScope.launch {
            repo.deleteSavedProject(projectId)
            refreshSavedProjects()
        }
    }

    fun closeDocumentToHome() {
        saveActiveProjectSilently()
        _state.update {
            it.copy(
                document = null,
                compositeBitmap = null,
                histogram = null,
                history = emptyList(),
                historyIndex = -1,
                activeSheet = StudioSheet.None,
                filterPreview = null
            )
        }
    }

    fun saveActiveProjectSilently() {
        val doc = _state.value.document ?: return
        val bmp = _state.value.compositeBitmap
        viewModelScope.launch {
            repo.saveProject(doc, bmp)
            refreshSavedProjects()
            _state.update { it.copy(statusMessage = "Saved ${doc.name}") }
        }
    }

    private fun openDocumentInternal(doc: PhotoDocument, initialLabel: String) {
        val entry = HistoryEntry(label = initialLabel, document = doc)
        _state.update {
            it.copy(
                document = doc,
                history = listOf(entry),
                historyIndex = 0,
                editingMask = false,
                zoomScale = 1f,
                panX = 0f,
                panY = 0f,
                cropRect = SelectionRegion(SelectionShape.Rectangle, 0f, 0f, doc.width.toFloat(), doc.height.toFloat()),
                activeSheet = StudioSheet.None,
                filterPreview = null
            )
        }
        recomposite(doc, maxPreviewDim = 960)
    }

    private fun commitEdit(label: String, transform: (PhotoDocument) -> PhotoDocument) {
        val current = _state.value.document ?: return
        val updated = transform(current)
        val trimmed = _state.value.history.take(_state.value.historyIndex + 1)
        val newHistory = (trimmed + HistoryEntry(label = label, document = updated)).takeLast(30)
        _state.update {
            it.copy(
                document = updated,
                history = newHistory,
                historyIndex = newHistory.lastIndex
            )
        }
        recomposite(updated, maxPreviewDim = 960)
    }

    private fun updateDocumentViewOnly(transform: (PhotoDocument) -> PhotoDocument) {
        val current = _state.value.document ?: return
        val updated = transform(current)
        _state.update { it.copy(document = updated) }
        recomposite(updated, maxPreviewDim = 960)
    }

    private fun recomposite(doc: PhotoDocument, maxPreviewDim: Int = 960) {
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            _state.update { it.copy(isRendering = true) }
            val result = withContext(Dispatchers.Default) {
                val res = DocumentCompositor.render(doc, maxDimension = maxPreviewDim, typefaceLookup = ::resolveTypeface)
                val hist = BlendMath.computeHistogram(res.pixels)
                res.bitmap to hist
            }
            _state.update {
                it.copy(
                    compositeBitmap = result.first,
                    histogram = result.second,
                    isRendering = false
                )
            }
        }
    }

    fun undo() {
        val idx = _state.value.historyIndex
        if (idx <= 0) return
        val target = _state.value.history[idx - 1]
        _state.update {
            it.copy(
                document = target.document,
                historyIndex = idx - 1,
                statusMessage = "Undo: ${_state.value.history[idx].label}"
            )
        }
        recomposite(target.document)
    }

    fun redo() {
        val idx = _state.value.historyIndex
        if (idx >= _state.value.history.lastIndex) return
        val target = _state.value.history[idx + 1]
        _state.update {
            it.copy(
                document = target.document,
                historyIndex = idx + 1,
                statusMessage = "Redo: ${target.label}"
            )
        }
        recomposite(target.document)
    }

    fun jumpToHistory(index: Int) {
        val hist = _state.value.history
        if (index !in hist.indices) return
        val target = hist[index]
        _state.update {
            it.copy(
                document = target.document,
                historyIndex = index,
                statusMessage = "History: ${target.label}"
            )
        }
        recomposite(target.document)
    }

    // ---- Tools & Canvas Interaction ----

    fun selectTool(tool: EditorTool) {
        val doc = _state.value.document
        _state.update {
            it.copy(
                activeTool = tool,
                cropRect = if (tool == EditorTool.Crop && doc != null) {
                    SelectionRegion(SelectionShape.Rectangle, doc.width * 0.08f, doc.height * 0.08f, doc.width * 0.92f, doc.height * 0.92f)
                } else it.cropRect
            )
        }
    }

    fun updateBrushSettings(settings: BrushSettings) {
        _state.update { it.copy(brushSettings = settings) }
    }

    fun setActiveShapeKind(kind: ShapeKind) {
        _state.update { it.copy(activeShapeKind = kind) }
    }

    fun setFillGradientMode(gradient: Boolean) {
        _state.update { it.copy(fillGradientMode = gradient) }
    }

    fun updateZoomPan(zoom: Float, panX: Float, panY: Float) {
        _state.update {
            it.copy(
                zoomScale = zoom.coerceIn(0.25f, 8f),
                panX = panX,
                panY = panY
            )
        }
    }

    fun resetZoomFit() {
        _state.update { it.copy(zoomScale = 1f, panX = 0f, panY = 0f) }
    }

    fun setForegroundColor(argb: Int) {
        _state.update { st ->
            st.copy(document = st.document?.copy(foregroundArgb = argb))
        }
    }

    fun swapColors() {
        _state.update { st ->
            val d = st.document ?: return@update st
            st.copy(document = d.copy(foregroundArgb = d.backgroundArgb, backgroundArgb = d.foregroundArgb))
        }
    }

    fun sampleEyedropperAt(docX: Float, docY: Float) {
        val bmp = _state.value.compositeBitmap ?: return
        val doc = _state.value.document ?: return
        val px = ((docX / doc.width) * bmp.width).roundToInt().coerceIn(0, bmp.width - 1)
        val py = ((docY / doc.height) * bmp.height).roundToInt().coerceIn(0, bmp.height - 1)
        val color = bmp.getPixel(px, py)
        _state.update {
            it.copy(
                document = it.document?.copy(foregroundArgb = color or (0xFF shl 24)),
                eyedropperSampleArgb = color or (0xFF shl 24),
                statusMessage = String.format("Sampled #%06X", color and 0xFFFFFF)
            )
        }
    }

    // ---- Brush / Eraser Stroke Lifecycle ----

    fun beginStroke(docX: Float, docY: Float) {
        val st = _state.value
        val doc = st.document ?: return
        val layer = doc.activeLayer ?: return

        if (layer.locks.preventsPixelEdit) {
            _state.update { it.copy(statusMessage = "Layer \"${layer.name}\" is locked") }
            return
        }

        val targetMask = st.editingMask && layer.mask != null
        val sourceBmp = when {
            targetMask -> layer.mask!!.bitmap
            layer.content is LayerContent.Raster -> layer.content.bitmap
            else -> {
                _state.update { it.copy(statusMessage = "Select a Pixel layer or Layer Mask to paint") }
                return
            }
        }

        val working = sourceBmp.copy(Bitmap.Config.ARGB_8888, true)
        activeStrokeBitmap = working
        activeStrokeIsMask = targetMask
        lastStrokePt = docX to docY

        val isEraser = st.activeTool == EditorTool.Eraser
        val paintColor = if (targetMask) {
            if (isEraser) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        } else {
            doc.foregroundArgb
        }

        BrushEngine.drawStrokeSegment(
            target = working,
            fromX = docX,
            fromY = docY,
            toX = docX,
            toY = docY,
            colorArgb = paintColor,
            settings = st.brushSettings,
            isEraser = isEraser && !targetMask,
            lockTransparency = layer.locks.transparency && !targetMask,
            selection = if (targetMask) null else doc.selection
        )

        applyLiveStrokeBitmap(layer.id, working, targetMask)
    }

    fun continueStroke(docX: Float, docY: Float) {
        val working = activeStrokeBitmap ?: return
        val prev = lastStrokePt ?: (docX to docY)
        val st = _state.value
        val doc = st.document ?: return
        val layer = doc.activeLayer ?: return
        val isEraser = st.activeTool == EditorTool.Eraser
        val paintColor = if (activeStrokeIsMask) {
            if (isEraser) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        } else {
            doc.foregroundArgb
        }

        BrushEngine.drawStrokeSegment(
            target = working,
            fromX = prev.first,
            fromY = prev.second,
            toX = docX,
            toY = docY,
            colorArgb = paintColor,
            settings = st.brushSettings,
            isEraser = isEraser && !activeStrokeIsMask,
            lockTransparency = layer.locks.transparency && !activeStrokeIsMask,
            selection = if (activeStrokeIsMask) null else doc.selection
        )
        lastStrokePt = docX to docY
        applyLiveStrokeBitmap(layer.id, working, activeStrokeIsMask)
    }

    fun endStroke() {
        val working = activeStrokeBitmap ?: return
        val doc = _state.value.document ?: return
        val layer = doc.activeLayer ?: return
        val label = if (activeStrokeIsMask) "Paint Layer Mask" else if (_state.value.activeTool == EditorTool.Eraser) "Eraser" else "Brush Stroke"
        val finalCopy = working.copy(Bitmap.Config.ARGB_8888, true)
        val isMask = activeStrokeIsMask
        activeStrokeBitmap = null
        lastStrokePt = null

        commitEdit(label) { d ->
            d.copy(
                layers = d.layers.map { l ->
                    if (l.id != layer.id) l
                    else if (isMask && l.mask != null) l.copy(mask = l.mask.copy(bitmap = finalCopy))
                    else l.copy(content = LayerContent.Raster(finalCopy))
                }
            )
        }
    }

    private fun applyLiveStrokeBitmap(layerId: String, working: Bitmap, isMask: Boolean) {
        updateDocumentViewOnly { d ->
            d.copy(
                layers = d.layers.map { l ->
                    if (l.id != layerId) l
                    else if (isMask && l.mask != null) l.copy(mask = l.mask.copy(bitmap = working))
                    else l.copy(content = LayerContent.Raster(working))
                }
            )
        }
    }

    // ---- Move, Fill, Shape, Text, Selection, Crop ----

    fun moveActiveLayerBy(dx: Float, dy: Float, commit: Boolean) {
        val doc = _state.value.document ?: return
        val layer = doc.activeLayer ?: return
        if (layer.locks.preventsMove) {
            if (commit) _state.update { it.copy(statusMessage = "Layer position is locked") }
            return
        }
        val applyMove: (PhotoDocument) -> PhotoDocument = { d ->
            d.copy(
                layers = d.layers.map { l ->
                    if (l.id == layer.id) l.copy(offsetX = l.offsetX + dx, offsetY = l.offsetY + dy) else l
                }
            )
        }
        if (commit) commitEdit("Move Layer", applyMove) else updateDocumentViewOnly(applyMove)
    }

    fun applyFloodFillAt(docX: Float, docY: Float) {
        val doc = _state.value.document ?: return
        val layer = doc.activeLayer ?: return
        if (layer.locks.preventsPixelEdit) {
            _state.update { it.copy(statusMessage = "Layer \"${layer.name}\" is locked") }
            return
        }
        val raster = layer.content as? LayerContent.Raster
        if (raster == null) {
            _state.update { it.copy(statusMessage = "Flood Fill works on Pixel layers") }
            return
        }
        val copy = raster.bitmap.copy(Bitmap.Config.ARGB_8888, true)
        BrushEngine.floodFill(copy, docX.roundToInt(), docY.roundToInt(), doc.foregroundArgb, tolerance = 34, selection = doc.selection)
        commitEdit("Paint Bucket Fill") { d ->
            d.copy(layers = d.layers.map { if (it.id == layer.id) it.copy(content = LayerContent.Raster(copy)) else it })
        }
    }

    fun addGradientFillLayer(angleDeg: Float = 90f) {
        val doc = _state.value.document ?: return
        val layer = Layer(
            name = "Gradient Fill",
            blendMode = BlendMode.Normal,
            opacity = 0.85f,
            content = LayerContent.FillLayer(
                FillSpec.Gradient(
                    startArgb = doc.foregroundArgb,
                    endArgb = doc.backgroundArgb,
                    style = GradientStyle.Linear,
                    angleDeg = angleDeg
                )
            )
        )
        commitEdit("New Gradient Fill") { d ->
            d.copy(layers = d.layers + layer, activeLayerId = layer.id)
        }
    }

    fun addShapeLayer(left: Float, top: Float, right: Float, bottom: Float) {
        val doc = _state.value.document ?: return
        val kind = _state.value.activeShapeKind
        val l = min(left, right)
        val t = min(top, bottom)
        val r = max(left, right).coerceAtLeast(l + 24f)
        val b = max(top, bottom).coerceAtLeast(t + 24f)
        val layer = Layer(
            name = kind.label,
            labelColor = LabelColor.Blue,
            content = LayerContent.ShapeLayer(
                ShapeSpec(
                    kind = kind,
                    left = l,
                    top = t,
                    right = r,
                    bottom = b,
                    fillArgb = doc.foregroundArgb,
                    fillEnabled = true,
                    strokeArgb = doc.backgroundArgb,
                    strokeWidth = 4f
                )
            )
        )
        commitEdit("Draw ${kind.label} Shape") { d ->
            d.copy(layers = d.layers + layer, activeLayerId = layer.id)
        }
    }

    fun placeOrEditTextAt(docX: Float, docY: Float) {
        val doc = _state.value.document ?: return
        val active = doc.activeLayer
        if (active != null && active.content is LayerContent.TextLayer) {
            _state.update { it.copy(activeSheet = StudioSheet.TypeEditor) }
        } else {
            val layer = Layer(
                name = "Type Layer",
                labelColor = LabelColor.Violet,
                content = LayerContent.TextLayer(
                    TextSpec(
                        text = "PHOTOCRAFT",
                        fontFamily = TypeFontFamily.Inter,
                        sizePt = max(24f, doc.width * 0.055f),
                        colorArgb = doc.foregroundArgb,
                        alignment = TextAlignment.Center,
                        bold = true,
                        x = docX,
                        y = docY
                    )
                )
            )
            commitEdit("New Type Layer") { d ->
                d.copy(layers = d.layers + layer, activeLayerId = layer.id)
            }
            _state.update { it.copy(activeSheet = StudioSheet.TypeEditor) }
        }
    }

    fun updateActiveTextLayer(spec: TextSpec) {
        val doc = _state.value.document ?: return
        val active = doc.activeLayer ?: return
        if (active.content !is LayerContent.TextLayer) return
        commitEdit("Edit Type") { d ->
            d.copy(
                layers = d.layers.map {
                    if (it.id == active.id) it.copy(
                        name = spec.text.take(24).ifBlank { "Type Layer" },
                        content = LayerContent.TextLayer(spec)
                    ) else it
                }
            )
        }
    }

    fun setSelection(selection: SelectionRegion?) {
        _state.update { it.copy(document = it.document?.copy(selection = selection)) }
    }

    fun selectAll() {
        val doc = _state.value.document ?: return
        setSelection(SelectionRegion(SelectionShape.Rectangle, 0f, 0f, doc.width.toFloat(), doc.height.toFloat()))
        _state.update { it.copy(statusMessage = "Selected All") }
    }

    fun invertSelection() {
        val doc = _state.value.document ?: return
        val sel = doc.selection ?: return
        setSelection(sel.copy(inverted = !sel.inverted))
        _state.update { it.copy(statusMessage = "Inverted Selection") }
    }

    fun maskFromSelection() {
        val doc = _state.value.document ?: return
        val active = doc.activeLayer ?: return
        val sel = doc.selection ?: return
        val maskBmp = Bitmap.createBitmap(doc.width, doc.height, Bitmap.Config.ARGB_8888)
        val px = IntArray(doc.width * doc.height)
        for (y in 0 until doc.height) {
            for (x in 0 until doc.width) {
                val inside = ImageFilters.isPointInSelection(x.toFloat(), y.toFloat(), sel)
                px[y * doc.width + x] = if (inside) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
            }
        }
        maskBmp.setPixels(px, 0, doc.width, 0, 0, doc.width, doc.height)
        commitEdit("Mask from Selection") { d ->
            d.copy(
                selection = null,
                layers = d.layers.map { if (it.id == active.id) it.copy(mask = LayerMask(maskBmp)) else it }
            )
        }
    }

    fun updateCropRect(rect: SelectionRegion) {
        _state.update { it.copy(cropRect = rect) }
    }

    fun commitCrop() {
        val doc = _state.value.document ?: return
        val crop = _state.value.cropRect ?: return
        val x0 = crop.normalizedLeft.roundToInt().coerceIn(0, doc.width - 16)
        val y0 = crop.normalizedTop.roundToInt().coerceIn(0, doc.height - 16)
        val x1 = crop.normalizedRight.roundToInt().coerceIn(x0 + 16, doc.width)
        val y1 = crop.normalizedBottom.roundToInt().coerceIn(y0 + 16, doc.height)
        val newW = x1 - x0
        val newH = y1 - y0
        if (newW < 16 || newH < 16) return

        commitEdit("Crop Canvas") { d ->
            val newLayers = d.layers.map { l ->
                val newContent = when (val c = l.content) {
                    is LayerContent.Raster -> {
                        val cropped = Bitmap.createBitmap(c.bitmap, x0, y0, min(newW, c.bitmap.width - x0), min(newH, c.bitmap.height - y0))
                        LayerContent.Raster(cropped)
                    }
                    is LayerContent.TextLayer -> LayerContent.TextLayer(c.spec.copy(x = c.spec.x - x0, y = c.spec.y - y0))
                    is LayerContent.ShapeLayer -> LayerContent.ShapeLayer(
                        c.spec.copy(left = c.spec.left - x0, top = c.spec.top - y0, right = c.spec.right - x0, bottom = c.spec.bottom - y0)
                    )
                    else -> c
                }
                val newMask = l.mask?.let { m ->
                    val cm = Bitmap.createBitmap(m.bitmap, x0, y0, min(newW, m.bitmap.width - x0), min(newH, m.bitmap.height - y0))
                    m.copy(bitmap = cm)
                }
                l.copy(content = newContent, mask = newMask)
            }
            d.copy(width = newW, height = newH, layers = newLayers, selection = null)
        }
        _state.update { it.copy(activeTool = EditorTool.Move, statusMessage = "Cropped to ${newW}×${newH}") }
    }

    // ---- Layer CRUD, Adjustments, Masks, Effects ----

    fun selectLayer(layerId: String) {
        _state.update { st ->
            st.copy(document = st.document?.copy(activeLayerId = layerId), editingMask = false)
        }
    }

    fun toggleEditingMask() {
        val active = _state.value.document?.activeLayer ?: return
        if (active.mask == null) return
        _state.update { it.copy(editingMask = !it.editingMask) }
    }

    fun addPixelLayer() {
        val doc = _state.value.document ?: return
        val bmp = Bitmap.createBitmap(doc.width, doc.height, Bitmap.Config.ARGB_8888)
        val layer = Layer(name = "Layer ${doc.layers.size + 1}", content = LayerContent.Raster(bmp))
        commitEdit("New Pixel Layer") { d ->
            d.copy(layers = d.layers + layer, activeLayerId = layer.id)
        }
    }

    fun addAdjustmentLayer(adjustment: Adjustment) {
        val doc = _state.value.document ?: return
        val layer = Layer(
            name = adjustment.label,
            labelColor = LabelColor.Orange,
            content = LayerContent.AdjustmentLayer(adjustment)
        )
        commitEdit("New ${adjustment.label} Layer") { d ->
            d.copy(layers = d.layers + layer, activeLayerId = layer.id)
        }
    }

    fun updateActiveAdjustment(adjustment: Adjustment) {
        val doc = _state.value.document ?: return
        val active = doc.activeLayer ?: return
        if (active.content !is LayerContent.AdjustmentLayer) return
        commitEdit("Edit ${adjustment.label}") { d ->
            d.copy(
                layers = d.layers.map {
                    if (it.id == active.id) it.copy(name = adjustment.label, content = LayerContent.AdjustmentLayer(adjustment)) else it
                }
            )
        }
    }

    fun duplicateActiveLayer() {
        val doc = _state.value.document ?: return
        val active = doc.activeLayer ?: return
        val idx = doc.layers.indexOfFirst { it.id == active.id }
        val newContent = when (val c = active.content) {
            is LayerContent.Raster -> LayerContent.Raster(c.bitmap.copy(Bitmap.Config.ARGB_8888, true))
            else -> c
        }
        val dup = active.copy(
            id = java.util.UUID.randomUUID().toString(),
            name = "${active.name} copy",
            locks = active.locks.copy(all = false, position = false, transparency = false),
            mask = active.mask?.let { it.copy(bitmap = it.bitmap.copy(Bitmap.Config.ARGB_8888, true)) },
            content = newContent
        )
        val mutable = doc.layers.toMutableList()
        mutable.add(idx + 1, dup)
        commitEdit("Duplicate Layer") { d ->
            d.copy(layers = mutable, activeLayerId = dup.id)
        }
    }

    fun deleteActiveLayer() {
        val doc = _state.value.document ?: return
        if (doc.layers.size <= 1) {
            _state.update { it.copy(statusMessage = "Cannot delete the last layer") }
            return
        }
        val active = doc.activeLayer ?: return
        val remaining = doc.layers.filterNot { it.id == active.id }
        commitEdit("Delete Layer") { d ->
            d.copy(layers = remaining, activeLayerId = remaining.lastOrNull()?.id)
        }
    }

    fun moveLayerOrder(layerId: String, moveUp: Boolean) {
        val doc = _state.value.document ?: return
        val idx = doc.layers.indexOfFirst { it.id == layerId }
        if (idx < 0) return
        val targetIdx = if (moveUp) idx + 1 else idx - 1
        if (targetIdx !in doc.layers.indices) return
        val list = doc.layers.toMutableList()
        val item = list.removeAt(idx)
        list.add(targetIdx, item)
        commitEdit("Reorder Layer") { d -> d.copy(layers = list) }
    }

    fun toggleLayerVisibility(layerId: String) {
        commitEdit("Toggle Layer Visibility") { d ->
            d.copy(layers = d.layers.map { if (it.id == layerId) it.copy(visible = !it.visible) else it })
        }
    }

    fun updateLayerBlendAndOpacity(layerId: String, blendMode: BlendMode, opacity: Float, fillOpacity: Float) {
        commitEdit("Layer Blending") { d ->
            d.copy(
                layers = d.layers.map {
                    if (it.id == layerId) it.copy(blendMode = blendMode, opacity = opacity, fillOpacity = fillOpacity) else it
                }
            )
        }
    }

    fun toggleLayerLock(layerId: String, lockPixels: Boolean? = null, lockAlpha: Boolean? = null) {
        commitEdit("Layer Lock") { d ->
            d.copy(
                layers = d.layers.map { l ->
                    if (l.id != layerId) l
                    else l.copy(
                        locks = l.locks.copy(
                            pixels = lockPixels ?: l.locks.pixels,
                            transparency = lockAlpha ?: l.locks.transparency
                        )
                    )
                }
            )
        }
    }

    fun addLayerMask(revealAll: Boolean = true) {
        val doc = _state.value.document ?: return
        val active = doc.activeLayer ?: return
        if (active.mask != null) return
        val bmp = Bitmap.createBitmap(doc.width, doc.height, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(if (revealAll) 0xFFFFFFFF.toInt() else 0xFF000000.toInt())
        commitEdit("Add Layer Mask") { d ->
            d.copy(layers = d.layers.map { if (it.id == active.id) it.copy(mask = LayerMask(bmp)) else it })
        }
        _state.update { it.copy(editingMask = true) }
    }

    fun updateLayerEffects(layerId: String, effects: LayerEffects) {
        commitEdit("Layer Style") { d ->
            d.copy(layers = d.layers.map { if (it.id == layerId) it.copy(effects = effects) else it })
        }
    }

    fun flattenImage() {
        val doc = _state.value.document ?: return
        viewModelScope.launch {
            _state.update { it.copy(isRendering = true) }
            val full = withContext(Dispatchers.Default) {
                DocumentCompositor.render(doc, typefaceLookup = ::resolveTypeface).bitmap
            }
            val flatLayer = Layer(name = "Background", content = LayerContent.Raster(full))
            commitEdit("Flatten Image") { d ->
                d.copy(layers = listOf(flatLayer), activeLayerId = flatLayer.id)
            }
        }
    }

    fun mergeDown() {
        val doc = _state.value.document ?: return
        val active = doc.activeLayer ?: return
        val idx = doc.layers.indexOfFirst { it.id == active.id }
        if (idx <= 0) {
            _state.update { it.copy(statusMessage = "No layer below to merge with") }
            return
        }
        val below = doc.layers[idx - 1]
        viewModelScope.launch {
            val pairDoc = doc.copy(layers = listOf(below, active))
            val merged = withContext(Dispatchers.Default) {
                DocumentCompositor.render(pairDoc, typefaceLookup = ::resolveTypeface).bitmap
            }
            val mergedLayer = Layer(name = below.name, content = LayerContent.Raster(merged))
            val next = doc.layers.toMutableList()
            next[idx - 1] = mergedLayer
            next.removeAt(idx)
            commitEdit("Merge Down") { d ->
                d.copy(layers = next, activeLayerId = mergedLayer.id)
            }
        }
    }

    // ---- Live Filter Preview & Commit ----

    fun startFilterPreview(kind: FilterKind) {
        val doc = _state.value.document ?: return
        val active = doc.activeLayer ?: return
        val raster = active.content as? LayerContent.Raster
        if (raster == null) {
            _state.update { it.copy(statusMessage = "Filters apply to Pixel layers (rasterize or select a pixel layer)") }
            return
        }
        if (active.locks.preventsPixelEdit) {
            _state.update { it.copy(statusMessage = "Layer \"${active.name}\" is locked") }
            return
        }
        val orig = raster.bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val initialParams = FilterParams(kind = kind)
        _state.update {
            it.copy(
                filterPreview = FilterPreviewState(initialParams, orig),
                activeSheet = StudioSheet.Filters
            )
        }
        updateFilterPreviewParams(initialParams)
    }

    fun updateFilterPreviewParams(params: FilterParams) {
        val preview = _state.value.filterPreview ?: return
        val doc = _state.value.document ?: return
        val activeId = doc.activeLayerId ?: return
        _state.update { it.copy(filterPreview = preview.copy(params = params), isRendering = true) }

        viewModelScope.launch {
            val filtered = withContext(Dispatchers.Default) {
                ImageFilters.applyFilter(preview.originalLayerBitmap, params, doc.selection)
            }
            updateDocumentViewOnly { d ->
                d.copy(layers = d.layers.map { if (it.id == activeId) it.copy(content = LayerContent.Raster(filtered)) else it })
            }
        }
    }

    fun commitFilterPreview() {
        val preview = _state.value.filterPreview ?: return
        val doc = _state.value.document ?: return
        val active = doc.activeLayer ?: return
        _state.update { it.copy(filterPreview = null, activeSheet = StudioSheet.None) }
        val currentBmp = (active.content as? LayerContent.Raster)?.bitmap ?: return
        commitEdit("Filter: ${preview.params.kind.label}") { d ->
            d.copy(layers = d.layers.map { if (it.id == active.id) it.copy(content = LayerContent.Raster(currentBmp)) else it })
        }
    }

    fun cancelFilterPreview() {
        val preview = _state.value.filterPreview ?: return
        val doc = _state.value.document ?: return
        val activeId = doc.activeLayerId ?: return
        _state.update { it.copy(filterPreview = null, activeSheet = StudioSheet.None) }
        updateDocumentViewOnly { d ->
            d.copy(
                layers = d.layers.map {
                    if (it.id == activeId) it.copy(content = LayerContent.Raster(preview.originalLayerBitmap)) else it
                }
            )
        }
    }

    // ---- Image Transforms & Modes ----

    fun rotateCanvas90(clockwise: Boolean) {
        val doc = _state.value.document ?: return
        val deg = if (clockwise) 90f else -90f
        commitEdit(if (clockwise) "Rotate 90° CW" else "Rotate 90° CCW") { d ->
            val rotatedLayers = d.layers.map { l ->
                when (val c = l.content) {
                    is LayerContent.Raster -> {
                        val m = Matrix().apply { postRotate(deg) }
                        val rb = Bitmap.createBitmap(c.bitmap, 0, 0, c.bitmap.width, c.bitmap.height, m, true)
                        l.copy(content = LayerContent.Raster(rb))
                    }
                    else -> l
                }
            }
            d.copy(width = d.height, height = d.width, layers = rotatedLayers, selection = null)
        }
    }

    fun flipCanvas(horizontal: Boolean) {
        commitEdit(if (horizontal) "Flip Horizontal" else "Flip Vertical") { d ->
            val flipped = d.layers.map { l ->
                when (val c = l.content) {
                    is LayerContent.Raster -> {
                        val m = Matrix().apply { postScale(if (horizontal) -1f else 1f, if (horizontal) 1f else -1f) }
                        val fb = Bitmap.createBitmap(c.bitmap, 0, 0, c.bitmap.width, c.bitmap.height, m, true)
                        l.copy(content = LayerContent.Raster(fb))
                    }
                    else -> l
                }
            }
            d.copy(layers = flipped)
        }
    }

    fun setColorMode(mode: ColorMode) {
        commitEdit("Color Mode: ${mode.label}") { d -> d.copy(colorMode = mode) }
    }

    fun toggleGrid() {
        _state.update { st -> st.copy(document = st.document?.copy(showGrid = !(st.document.showGrid))) }
    }

    fun toggleRulers() {
        _state.update { st -> st.copy(document = st.document?.copy(showRulers = !(st.document.showRulers))) }
    }

    fun toggleTheme() {
        _state.update {
            it.copy(
                themeMode = if (it.themeMode == StudioThemeMode.DarkPro) StudioThemeMode.StudioLight else StudioThemeMode.DarkPro
            )
        }
    }

    fun fillActiveLayerForeground() {
        val doc = _state.value.document ?: return
        val active = doc.activeLayer ?: return
        val raster = active.content as? LayerContent.Raster ?: return
        val bmp = raster.bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(bmp)
        val paint = Paint().apply { color = doc.foregroundArgb }
        val sel = doc.selection
        if (sel != null) {
            canvas.clipPath(BrushEngine.buildSelectionPath(sel))
        }
        canvas.drawRect(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat(), paint)
        commitEdit("Fill Foreground") { d ->
            d.copy(layers = d.layers.map { if (it.id == active.id) it.copy(content = LayerContent.Raster(bmp)) else it })
        }
    }

    fun clearActiveLayerOrSelection() {
        val doc = _state.value.document ?: return
        val active = doc.activeLayer ?: return
        val raster = active.content as? LayerContent.Raster ?: return
        val bmp = raster.bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val sel = doc.selection
        if (sel != null) {
            val px = IntArray(bmp.width * bmp.height)
            bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
            for (y in 0 until bmp.height) {
                for (x in 0 until bmp.width) {
                    if (ImageFilters.isPointInSelection(x.toFloat(), y.toFloat(), sel)) {
                        px[y * bmp.width + x] = 0
                    }
                }
            }
            bmp.setPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        } else {
            bmp.eraseColor(0)
        }
        commitEdit("Clear") { d ->
            d.copy(layers = d.layers.map { if (it.id == active.id) it.copy(content = LayerContent.Raster(bmp)) else it })
        }
    }

    // ---- Export & Sheets ----

    fun openSheet(sheet: StudioSheet) {
        _state.update { it.copy(activeSheet = sheet) }
    }

    fun estimateExportSize(format: ExportFormat, quality: Int, scale: Float) {
        val bmp = _state.value.compositeBitmap ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val est = repo.estimateExportSizeBytes(bmp, format, quality, scale)
            _state.update { it.copy(exportEstimateBytes = est) }
        }
    }

    fun exportDocument(format: ExportFormat, quality: Int, scale: Float, saveToGallery: Boolean) {
        val doc = _state.value.document ?: return
        viewModelScope.launch {
            _state.update { it.copy(isRendering = true) }
            val fullBmp = withContext(Dispatchers.Default) {
                DocumentCompositor.render(doc, typefaceLookup = ::resolveTypeface).bitmap
            }
            val (galleryOk, shareIntent) = repo.exportToGalleryAndShareIntent(
                bitmap = fullBmp,
                docName = doc.name,
                format = format,
                quality = quality,
                scale = scale,
                saveToGallery = saveToGallery
            )
            fullBmp.recycle()
            _state.update {
                it.copy(
                    isRendering = false,
                    activeSheet = StudioSheet.None,
                    shareIntent = shareIntent,
                    statusMessage = if (galleryOk) "Exported ${format.ext.uppercase()} to Pictures/PhotoCraft" else "Export ready to share"
                )
            }
        }
    }

    fun consumeShareIntent() {
        _state.update { it.copy(shareIntent = null) }
    }

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }

    fun executeCommand(commandId: String, onTriggerPhotoPicker: () -> Unit) {
        _state.update { it.copy(activeSheet = StudioSheet.None) }
        when (commandId) {
            "file.new" -> openSheet(StudioSheet.NewDocument)
            "file.open" -> onTriggerPhotoPicker()
            "file.exportAs" -> openSheet(StudioSheet.ExportAs)
            "file.quickExportPng" -> exportDocument(ExportFormat.PNG, 100, 1f, saveToGallery = true)
            "edit.undo" -> undo()
            "edit.redo" -> redo()
            "edit.fillForeground" -> fillActiveLayerForeground()
            "edit.clear" -> clearActiveLayerOrSelection()
            "image.rotate90CW" -> rotateCanvas90(true)
            "image.rotate90CCW" -> rotateCanvas90(false)
            "image.flipHorizontal" -> flipCanvas(true)
            "image.flipVertical" -> flipCanvas(false)
            "image.mode.rgb" -> setColorMode(ColorMode.RGB)
            "image.mode.grayscale" -> setColorMode(ColorMode.Grayscale)
            "image.mode.cmyk" -> setColorMode(ColorMode.CMYK)
            "layer.new" -> addPixelLayer()
            "layer.duplicate" -> duplicateActiveLayer()
            "layer.delete" -> deleteActiveLayer()
            "layer.mergeDown" -> mergeDown()
            "layer.flatten" -> flattenImage()
            "layer.addMaskReveal" -> addLayerMask(true)
            "layer.newFillLayer.gradient" -> addGradientFillLayer()
            "layer.newTypeLayer" -> {
                val doc = _state.value.document ?: return
                placeOrEditTextAt(doc.width * 0.5f, doc.height * 0.5f)
            }
            "layer.newShapeLayer" -> {
                val doc = _state.value.document ?: return
                addShapeLayer(doc.width * 0.25f, doc.height * 0.25f, doc.width * 0.75f, doc.height * 0.75f)
            }
            "layer.layerStyle" -> openSheet(StudioSheet.LayerStyle)
            "layer.newAdjustmentLayer.brightnessContrast" -> addAdjustmentLayer(Adjustment.BrightnessContrast(12f, 18f))
            "layer.newAdjustmentLayer.levels" -> addAdjustmentLayer(Adjustment.Levels())
            "layer.newAdjustmentLayer.curves" -> addAdjustmentLayer(Adjustment.Curves())
            "layer.newAdjustmentLayer.exposure" -> addAdjustmentLayer(Adjustment.Exposure())
            "layer.newAdjustmentLayer.vibrance" -> addAdjustmentLayer(Adjustment.Vibrance(vibrance = 30f))
            "layer.newAdjustmentLayer.hueSaturation" -> addAdjustmentLayer(Adjustment.HueSaturation())
            "layer.newAdjustmentLayer.colorBalance" -> addAdjustmentLayer(Adjustment.ColorBalance())
            "layer.newAdjustmentLayer.blackWhite" -> addAdjustmentLayer(Adjustment.BlackWhite())
            "layer.newAdjustmentLayer.photoFilter" -> addAdjustmentLayer(Adjustment.PhotoFilter())
            "layer.newAdjustmentLayer.invert" -> addAdjustmentLayer(Adjustment.Invert)
            "layer.newAdjustmentLayer.posterize" -> addAdjustmentLayer(Adjustment.Posterize())
            "layer.newAdjustmentLayer.threshold" -> addAdjustmentLayer(Adjustment.Threshold())
            "filter.blur.gaussianBlur" -> startFilterPreview(FilterKind.GaussianBlur)
            "filter.blur.motionBlur" -> startFilterPreview(FilterKind.MotionBlur)
            "filter.blur.radialBlur" -> startFilterPreview(FilterKind.RadialBlur)
            "filter.sharpen.unsharpMask" -> startFilterPreview(FilterKind.UnsharpMask)
            "filter.distort.twirl" -> startFilterPreview(FilterKind.Twirl)
            "filter.distort.pinch" -> startFilterPreview(FilterKind.PinchSpherize)
            "filter.pixelate.mosaic" -> startFilterPreview(FilterKind.Mosaic)
            "filter.stylize.oilPaint" -> startFilterPreview(FilterKind.OilPaint)
            "filter.stylize.emboss" -> startFilterPreview(FilterKind.Emboss)
            "filter.stylize.findEdges" -> startFilterPreview(FilterKind.FindEdges)
            "filter.noise.addNoise" -> startFilterPreview(FilterKind.AddNoise)
            "select.all" -> selectAll()
            "select.deselect" -> setSelection(null)
            "select.invert" -> invertSelection()
            "select.maskFromSelection" -> maskFromSelection()
            "view.fitOnScreen" -> resetZoomFit()
            "view.toggleGrid" -> toggleGrid()
            "view.toggleRulers" -> toggleRulers()
            "view.toggleTheme" -> toggleTheme()
        }
    }
}
