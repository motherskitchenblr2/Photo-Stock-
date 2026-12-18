package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.R
import com.example.engine.DocumentCompositor
import com.example.model.Adjustment
import com.example.model.BitDepth
import com.example.model.BlendMode
import com.example.model.ColorMode
import com.example.model.CurvePoint
import com.example.model.DropShadowEffect
import com.example.model.ExportFormat
import com.example.model.FillSpec
import com.example.model.GradientStyle
import com.example.model.LabelColor
import com.example.model.Layer
import com.example.model.LayerContent
import com.example.model.LayerEffects
import com.example.model.LayerMask
import com.example.model.Locks
import com.example.model.PhotoDocument
import com.example.model.ShapeKind
import com.example.model.ShapeSpec
import com.example.model.TextAlignment
import com.example.model.TextSpec
import com.example.model.TypeFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class SavedProjectSummary(
    val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val layerCount: Int,
    val updatedAtMs: Long,
    val thumbnailPath: String?
)

class ProjectRepository(private val context: Context) {

    private val projectsDir: File
        get() = File(context.filesDir, "projects").apply { mkdirs() }

    fun createBlankDocument(
        name: String,
        width: Int,
        height: Int,
        colorMode: ColorMode = ColorMode.RGB,
        bitDepth: BitDepth = BitDepth.Bits8,
        backgroundFillArgb: Int? = 0xFFFFFFFF.toInt()
    ): PhotoDocument {
        val layers = mutableListOf<Layer>()
        if (backgroundFillArgb != null) {
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(backgroundFillArgb)
            layers.add(
                Layer(
                    name = "Background",
                    locks = Locks(transparency = true, position = true),
                    content = LayerContent.Raster(bmp)
                )
            )
        } else {
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            layers.add(
                Layer(
                    name = "Layer 1",
                    content = LayerContent.Raster(bmp)
                )
            )
        }
        return PhotoDocument(
            name = name,
            width = width,
            height = height,
            colorMode = colorMode,
            bitDepth = bitDepth,
            layers = layers
        )
    }

    suspend fun createSampleWaveDocument(): PhotoDocument = withContext(Dispatchers.IO) {
        val decoded = decodeSampledDrawable(R.drawable.img_sample_botanical_1797601512144, 960)
        val w = decoded.width
        val h = decoded.height

        val baseLayer = Layer(
            name = "Woodblock Wave",
            locks = Locks(position = true),
            content = LayerContent.Raster(decoded)
        )

        val curvesLayer = Layer(
            name = "Curves (Warm Contrast)",
            opacity = 0.85f,
            labelColor = LabelColor.Orange,
            content = LayerContent.AdjustmentLayer(
                Adjustment.Curves(
                    points = listOf(
                        CurvePoint(0f, 0.02f),
                        CurvePoint(0.28f, 0.22f),
                        CurvePoint(0.72f, 0.82f),
                        CurvePoint(1f, 0.98f)
                    )
                )
            )
        )

        val badgeShape = Layer(
            name = "Frame Accent",
            blendMode = BlendMode.Screen,
            opacity = 0.35f,
            labelColor = LabelColor.Blue,
            effects = LayerEffects(
                dropShadow = DropShadowEffect(enabled = true, opacity = 0.5f, distance = 8f, blurRadius = 12f)
            ),
            content = LayerContent.ShapeLayer(
                ShapeSpec(
                    kind = ShapeKind.Rectangle,
                    left = w * 0.06f,
                    top = h * 0.78f,
                    right = w * 0.94f,
                    bottom = h * 0.92f,
                    fillArgb = 0xFF0F172A.toInt(),
                    fillEnabled = true,
                    strokeArgb = 0xFFE2E8F0.toInt(),
                    strokeWidth = 3f,
                    cornerRadius = 18f
                )
            )
        )

        val titleLayer = Layer(
            name = "Title Caption",
            labelColor = LabelColor.Violet,
            effects = LayerEffects(
                dropShadow = DropShadowEffect(enabled = true, opacity = 0.7f, distance = 4f, blurRadius = 8f)
            ),
            content = LayerContent.TextLayer(
                TextSpec(
                    text = "THE GREAT WAVE",
                    fontFamily = TypeFontFamily.Inter,
                    sizePt = max(24f, w * 0.042f),
                    colorArgb = 0xFFF8FAFC.toInt(),
                    alignment = TextAlignment.Center,
                    bold = true,
                    x = w * 0.5f,
                    y = h * 0.85f,
                    tracking = 120f
                )
            )
        )

        PhotoDocument(
            name = "Great Wave Studio.pcraft",
            width = w,
            height = h,
            layers = listOf(baseLayer, curvesLayer, badgeShape, titleLayer),
            activeLayerId = titleLayer.id
        )
    }

    suspend fun createSampleAlpineDocument(): PhotoDocument = withContext(Dispatchers.IO) {
        val decoded = decodeSampledDrawable(R.drawable.img_sample_alpine_1797601511058, 1080)
        val w = decoded.width
        val h = decoded.height

        val baseLayer = Layer(
            name = "Alpine Peaks",
            content = LayerContent.Raster(decoded)
        )

        val vibranceLayer = Layer(
            name = "Vibrance +25",
            labelColor = LabelColor.Green,
            content = LayerContent.AdjustmentLayer(
                Adjustment.Vibrance(vibrance = 28f, saturation = 8f)
            )
        )

        val gradFill = Layer(
            name = "Sky Gradient Overlay",
            blendMode = BlendMode.SoftLight,
            opacity = 0.30f,
            labelColor = LabelColor.Blue,
            content = LayerContent.FillLayer(
                FillSpec.Gradient(
                    startArgb = 0xFF1D4ED8.toInt(),
                    endArgb = 0xFFF59E0B.toInt(),
                    style = GradientStyle.Linear,
                    angleDeg = 135f
                )
            )
        )

        val caption = Layer(
            name = "ALPINE DAWN",
            effects = LayerEffects(
                dropShadow = DropShadowEffect(enabled = true, opacity = 0.65f, distance = 6f, blurRadius = 10f)
            ),
            content = LayerContent.TextLayer(
                TextSpec(
                    text = "ALPINE DAWN",
                    fontFamily = TypeFontFamily.Inter,
                    sizePt = max(24f, w * 0.048f),
                    colorArgb = 0xFFFFFFFF.toInt(),
                    alignment = TextAlignment.Left,
                    bold = true,
                    x = w * 0.08f,
                    y = h * 0.14f,
                    tracking = 160f
                )
            )
        )

        PhotoDocument(
            name = "Alpine Dawn.pcraft",
            width = w,
            height = h,
            layers = listOf(baseLayer, vibranceLayer, gradFill, caption),
            activeLayerId = caption.id
        )
    }

    suspend fun loadDocumentFromUri(uri: Uri): PhotoDocument? = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri) ?: return@withContext null
        val raw = stream.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
        val maxDim = 1440
        val bmp = if (max(raw.width, raw.height) > maxDim) {
            val scale = maxDim.toFloat() / max(raw.width, raw.height).toFloat()
            val scaled = Bitmap.createScaledBitmap(
                raw,
                max(1, (raw.width * scale).roundToInt()),
                max(1, (raw.height * scale).roundToInt()),
                true
            )
            if (scaled !== raw) raw.recycle()
            scaled
        } else {
            raw.copy(Bitmap.Config.ARGB_8888, true).also {
                if (it !== raw) raw.recycle()
            }
        }
        val layer = Layer(name = "Background", content = LayerContent.Raster(bmp))
        PhotoDocument(
            name = "Imported Photo.pcraft",
            width = bmp.width,
            height = bmp.height,
            layers = listOf(layer),
            activeLayerId = layer.id
        )
    }

    suspend fun saveProject(doc: PhotoDocument, compositePreview: Bitmap? = null): SavedProjectSummary =
        withContext(Dispatchers.IO) {
            val dir = File(projectsDir, doc.id).apply { mkdirs() }
            val layersArr = JSONArray()
            for ((idx, layer) in doc.layers.withIndex()) {
                val obj = JSONObject()
                obj.put("id", layer.id)
                obj.put("name", layer.name)
                obj.put("visible", layer.visible)
                obj.put("blendMode", layer.blendMode.name)
                obj.put("opacity", layer.opacity.toDouble())
                obj.put("fillOpacity", layer.fillOpacity.toDouble())
                obj.put("offsetX", layer.offsetX.toDouble())
                obj.put("offsetY", layer.offsetY.toDouble())
                obj.put("scaleX", layer.scaleX.toDouble())
                obj.put("scaleY", layer.scaleY.toDouble())
                obj.put("rotationDeg", layer.rotationDeg.toDouble())
                obj.put("labelColor", layer.labelColor.name)
                obj.put("clipped", layer.clipped)

                layer.mask?.let { mask ->
                    val maskFile = File(dir, "mask_$idx.png")
                    FileOutputStream(maskFile).use { mask.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    obj.put("maskFile", maskFile.name)
                    obj.put("maskEnabled", mask.enabled)
                    obj.put("maskDensity", mask.density.toDouble())
                }

                when (val c = layer.content) {
                    is LayerContent.Raster -> {
                        val file = File(dir, "layer_$idx.png")
                        FileOutputStream(file).use { c.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        obj.put("kind", "raster")
                        obj.put("file", file.name)
                    }
                    is LayerContent.TextLayer -> {
                        obj.put("kind", "text")
                        obj.put("text", c.spec.text)
                        obj.put("fontFamily", c.spec.fontFamily.name)
                        obj.put("sizePt", c.spec.sizePt.toDouble())
                        obj.put("colorArgb", c.spec.colorArgb)
                        obj.put("alignment", c.spec.alignment.name)
                        obj.put("bold", c.spec.bold)
                        obj.put("italic", c.spec.italic)
                        obj.put("x", c.spec.x.toDouble())
                        obj.put("y", c.spec.y.toDouble())
                        obj.put("tracking", c.spec.tracking.toDouble())
                    }
                    is LayerContent.ShapeLayer -> {
                        obj.put("kind", "shape")
                        obj.put("shapeKind", c.spec.kind.name)
                        obj.put("left", c.spec.left.toDouble())
                        obj.put("top", c.spec.top.toDouble())
                        obj.put("right", c.spec.right.toDouble())
                        obj.put("bottom", c.spec.bottom.toDouble())
                        obj.put("fillArgb", c.spec.fillArgb)
                        obj.put("fillEnabled", c.spec.fillEnabled)
                        obj.put("strokeArgb", c.spec.strokeArgb)
                        obj.put("strokeWidth", c.spec.strokeWidth.toDouble())
                        obj.put("cornerRadius", c.spec.cornerRadius.toDouble())
                    }
                    is LayerContent.FillLayer -> {
                        obj.put("kind", "fill")
                        when (val f = c.fill) {
                            is FillSpec.Solid -> {
                                obj.put("fillType", "solid")
                                obj.put("argb", f.argb)
                            }
                            is FillSpec.Gradient -> {
                                obj.put("fillType", "gradient")
                                obj.put("startArgb", f.startArgb)
                                obj.put("endArgb", f.endArgb)
                                obj.put("style", f.style.name)
                                obj.put("angleDeg", f.angleDeg.toDouble())
                                obj.put("reverse", f.reverse)
                            }
                        }
                    }
                    is LayerContent.AdjustmentLayer -> {
                        obj.put("kind", "adjustment")
                        obj.put("adjJson", encodeAdjustment(c.adjustment))
                    }
                }
                layersArr.put(obj)
            }

            val thumbFile = File(dir, "thumb.jpg")
            val thumbBmp = compositePreview ?: DocumentCompositor.render(doc, maxDimension = 320).bitmap
            val scaledThumb = Bitmap.createScaledBitmap(
                thumbBmp,
                max(1, (thumbBmp.width * (240f / max(thumbBmp.width, thumbBmp.height))).roundToInt()),
                max(1, (thumbBmp.height * (240f / max(thumbBmp.width, thumbBmp.height))).roundToInt()),
                true
            )
            FileOutputStream(thumbFile).use { scaledThumb.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            if (scaledThumb !== thumbBmp) scaledThumb.recycle()
            if (compositePreview == null) thumbBmp.recycle()

            val now = System.currentTimeMillis()
            val manifest = JSONObject().apply {
                put("id", doc.id)
                put("name", doc.name)
                put("width", doc.width)
                put("height", doc.height)
                put("dpi", doc.dpi)
                put("colorMode", doc.colorMode.name)
                put("bitDepth", doc.bitDepth.name)
                put("updatedAtMs", now)
                put("layers", layersArr)
            }
            File(dir, "manifest.json").writeText(manifest.toString())

            SavedProjectSummary(
                id = doc.id,
                name = doc.name,
                width = doc.width,
                height = doc.height,
                layerCount = doc.layers.size,
                updatedAtMs = now,
                thumbnailPath = thumbFile.absolutePath
            )
        }

    suspend fun listSavedProjects(): List<SavedProjectSummary> = withContext(Dispatchers.IO) {
        val dirs = projectsDir.listFiles()?.filter { it.isDirectory } ?: return@withContext emptyList()
        dirs.mapNotNull { dir ->
            val mf = File(dir, "manifest.json")
            if (!mf.exists()) return@mapNotNull null
            runCatching {
                val json = JSONObject(mf.readText())
                val thumb = File(dir, "thumb.jpg").takeIf { it.exists() }?.absolutePath
                SavedProjectSummary(
                    id = json.getString("id"),
                    name = json.getString("name"),
                    width = json.getInt("width"),
                    height = json.getInt("height"),
                    layerCount = json.getJSONArray("layers").length(),
                    updatedAtMs = json.optLong("updatedAtMs", mf.lastModified()),
                    thumbnailPath = thumb
                )
            }.getOrNull()
        }.sortedByDescending { it.updatedAtMs }
    }

    suspend fun loadSavedProject(projectId: String): PhotoDocument? = withContext(Dispatchers.IO) {
        val dir = File(projectsDir, projectId)
        val mf = File(dir, "manifest.json")
        if (!mf.exists()) return@withContext null
        runCatching {
            val json = JSONObject(mf.readText())
            val w = json.getInt("width")
            val h = json.getInt("height")
            val layersArr = json.getJSONArray("layers")
            val layers = mutableListOf<Layer>()
            for (i in 0 until layersArr.length()) {
                val obj = layersArr.getJSONObject(i)
                val kind = obj.getString("kind")
                val content: LayerContent? = when (kind) {
                    "raster" -> {
                        val file = File(dir, obj.getString("file"))
                        BitmapFactory.decodeFile(file.absolutePath)?.let { LayerContent.Raster(it) }
                    }
                    "text" -> LayerContent.TextLayer(
                        TextSpec(
                            text = obj.optString("text", "Text"),
                            fontFamily = runCatching { TypeFontFamily.valueOf(obj.optString("fontFamily")) }.getOrDefault(TypeFontFamily.Inter),
                            sizePt = obj.optDouble("sizePt", 36.0).toFloat(),
                            colorArgb = obj.optInt("colorArgb", 0xFFFFFFFF.toInt()),
                            alignment = runCatching { TextAlignment.valueOf(obj.optString("alignment")) }.getOrDefault(TextAlignment.Center),
                            bold = obj.optBoolean("bold", true),
                            italic = obj.optBoolean("italic", false),
                            x = obj.optDouble("x", w * 0.5).toFloat(),
                            y = obj.optDouble("y", h * 0.5).toFloat(),
                            tracking = obj.optDouble("tracking", 0.0).toFloat()
                        )
                    )
                    "shape" -> LayerContent.ShapeLayer(
                        ShapeSpec(
                            kind = runCatching { ShapeKind.valueOf(obj.optString("shapeKind")) }.getOrDefault(ShapeKind.Rectangle),
                            left = obj.optDouble("left", 100.0).toFloat(),
                            top = obj.optDouble("top", 100.0).toFloat(),
                            right = obj.optDouble("right", 300.0).toFloat(),
                            bottom = obj.optDouble("bottom", 300.0).toFloat(),
                            fillArgb = obj.optInt("fillArgb", 0xFF2F7BF5.toInt()),
                            fillEnabled = obj.optBoolean("fillEnabled", true),
                            strokeArgb = obj.optInt("strokeArgb", 0xFFFFFFFF.toInt()),
                            strokeWidth = obj.optDouble("strokeWidth", 4.0).toFloat(),
                            cornerRadius = obj.optDouble("cornerRadius", 16.0).toFloat()
                        )
                    )
                    "fill" -> {
                        if (obj.optString("fillType") == "solid") {
                            LayerContent.FillLayer(FillSpec.Solid(obj.optInt("argb", 0xFF2F7BF5.toInt())))
                        } else {
                            LayerContent.FillLayer(
                                FillSpec.Gradient(
                                    startArgb = obj.optInt("startArgb", 0xFF2F7BF5.toInt()),
                                    endArgb = obj.optInt("endArgb", 0xFF38BDF8.toInt()),
                                    style = runCatching { GradientStyle.valueOf(obj.optString("style")) }.getOrDefault(GradientStyle.Linear),
                                    angleDeg = obj.optDouble("angleDeg", 90.0).toFloat(),
                                    reverse = obj.optBoolean("reverse", false)
                                )
                            )
                        }
                    }
                    "adjustment" -> decodeAdjustment(obj.optJSONObject("adjJson"))?.let { LayerContent.AdjustmentLayer(it) }
                    else -> null
                }
                if (content != null) {
                    val mask = obj.optString("maskFile").takeIf { it.isNotEmpty() }?.let { mfName ->
                        BitmapFactory.decodeFile(File(dir, mfName).absolutePath)?.let { mb ->
                            LayerMask(
                                bitmap = mb,
                                enabled = obj.optBoolean("maskEnabled", true),
                                density = obj.optDouble("maskDensity", 1.0).toFloat()
                            )
                        }
                    }
                    layers.add(
                        Layer(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            name = obj.optString("name", "Layer"),
                            visible = obj.optBoolean("visible", true),
                            blendMode = runCatching { BlendMode.valueOf(obj.optString("blendMode")) }.getOrDefault(BlendMode.Normal),
                            opacity = obj.optDouble("opacity", 1.0).toFloat(),
                            fillOpacity = obj.optDouble("fillOpacity", 1.0).toFloat(),
                            clipped = obj.optBoolean("clipped", false),
                            offsetX = obj.optDouble("offsetX", 0.0).toFloat(),
                            offsetY = obj.optDouble("offsetY", 0.0).toFloat(),
                            scaleX = obj.optDouble("scaleX", 1.0).toFloat(),
                            scaleY = obj.optDouble("scaleY", 1.0).toFloat(),
                            rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat(),
                            labelColor = runCatching { LabelColor.valueOf(obj.optString("labelColor")) }.getOrDefault(LabelColor.None),
                            mask = mask,
                            content = content
                        )
                    )
                }
            }
            PhotoDocument(
                id = json.getString("id"),
                name = json.getString("name"),
                width = w,
                height = h,
                dpi = json.optInt("dpi", 300),
                colorMode = runCatching { ColorMode.valueOf(json.optString("colorMode")) }.getOrDefault(ColorMode.RGB),
                bitDepth = runCatching { BitDepth.valueOf(json.optString("bitDepth")) }.getOrDefault(BitDepth.Bits8),
                layers = layers
            )
        }.getOrNull()
    }

    suspend fun deleteSavedProject(projectId: String) = withContext(Dispatchers.IO) {
        File(projectsDir, projectId).deleteRecursively()
    }

    fun estimateExportSizeBytes(bitmap: Bitmap, format: ExportFormat, quality: Int, scale: Float): Long {
        val w = max(1, (bitmap.width * scale).roundToInt())
        val h = max(1, (bitmap.height * scale).roundToInt())
        val scaled = if (w == bitmap.width && h == bitmap.height) bitmap else Bitmap.createScaledBitmap(bitmap, w, h, true)
        val baos = ByteArrayOutputStream()
        val compressFmt = when (format) {
            ExportFormat.PNG -> Bitmap.CompressFormat.PNG
            ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
            ExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
        }
        scaled.compress(compressFmt, quality.coerceIn(10, 100), baos)
        if (scaled !== bitmap) scaled.recycle()
        return baos.size().toLong()
    }

    suspend fun exportToGalleryAndShareIntent(
        bitmap: Bitmap,
        docName: String,
        format: ExportFormat,
        quality: Int,
        scale: Float,
        saveToGallery: Boolean
    ): Pair<Boolean, Intent?> = withContext(Dispatchers.IO) {
        val w = max(1, (bitmap.width * scale).roundToInt())
        val h = max(1, (bitmap.height * scale).roundToInt())
        val scaled = if (w == bitmap.width && h == bitmap.height) bitmap else Bitmap.createScaledBitmap(bitmap, w, h, true)
        val compressFmt = when (format) {
            ExportFormat.PNG -> Bitmap.CompressFormat.PNG
            ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
            ExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
        }

        val cleanBase = docName.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "photocraft_export" }
        val fileName = "${cleanBase}_${System.currentTimeMillis()}.${format.ext}"

        var galleryOk = true
        if (saveToGallery) {
            galleryOk = runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PhotoCraft")
                    }
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        scaled.compress(compressFmt, quality.coerceIn(10, 100), out)
                    }
                    true
                } else false
            }.getOrDefault(false)
        }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val cacheFile = File(exportDir, fileName)
        FileOutputStream(cacheFile).use { out ->
            scaled.compress(compressFmt, quality.coerceIn(10, 100), out)
        }
        if (scaled !== bitmap) scaled.recycle()

        val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cacheFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        Pair(galleryOk, Intent.createChooser(shareIntent, "Export $fileName"))
    }

    private fun decodeSampledDrawable(resId: Int, maxDim: Int): Bitmap {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, opts)
        var sample = 1
        while (max(opts.outWidth, opts.outHeight) / sample > maxDim * 2) {
            sample *= 2
        }
        val decOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = BitmapFactory.decodeResource(context.resources, resId, decOpts)
        if (max(bmp.width, bmp.height) > maxDim) {
            val scale = maxDim.toFloat() / max(bmp.width, bmp.height).toFloat()
            val scaled = Bitmap.createScaledBitmap(
                bmp,
                max(1, (bmp.width * scale).roundToInt()),
                max(1, (bmp.height * scale).roundToInt()),
                true
            )
            if (scaled !== bmp) bmp.recycle()
            return scaled
        }
        return bmp
    }

    private fun encodeAdjustment(adj: Adjustment): JSONObject = JSONObject().apply {
        when (adj) {
            is Adjustment.BrightnessContrast -> {
                put("type", "bc"); put("b", adj.brightness); put("c", adj.contrast)
            }
            is Adjustment.Levels -> {
                put("type", "levels"); put("ib", adj.inBlack); put("iw", adj.inWhite); put("g", adj.gamma); put("ob", adj.outBlack); put("ow", adj.outWhite)
            }
            is Adjustment.Curves -> {
                put("type", "curves")
                val arr = JSONArray()
                adj.points.forEach { p -> arr.put(JSONArray().put(p.input).put(p.output)) }
                put("pts", arr)
            }
            is Adjustment.Exposure -> {
                put("type", "exposure"); put("e", adj.exposure); put("o", adj.offset); put("g", adj.gamma)
            }
            is Adjustment.Vibrance -> {
                put("type", "vibrance"); put("v", adj.vibrance); put("s", adj.saturation)
            }
            is Adjustment.HueSaturation -> {
                put("type", "hs"); put("h", adj.hue); put("s", adj.saturation); put("l", adj.lightness); put("col", adj.colorize)
            }
            is Adjustment.ColorBalance -> {
                put("type", "cb"); put("cr", adj.cyanRed); put("mg", adj.magentaGreen); put("yb", adj.yellowBlue); put("pl", adj.preserveLuminosity)
            }
            is Adjustment.BlackWhite -> {
                put("type", "bw"); adj.tintArgb?.let { put("tint", it) }
            }
            is Adjustment.PhotoFilter -> {
                put("type", "pf"); put("col", adj.colorArgb); put("d", adj.density); put("pl", adj.preserveLuminosity)
            }
            is Adjustment.Invert -> put("type", "invert")
            is Adjustment.Posterize -> { put("type", "posterize"); put("lv", adj.levels) }
            is Adjustment.Threshold -> { put("type", "threshold"); put("lv", adj.level) }
        }
    }

    private fun decodeAdjustment(obj: JSONObject?): Adjustment? {
        obj ?: return null
        return when (obj.optString("type")) {
            "bc" -> Adjustment.BrightnessContrast(obj.optDouble("b").toFloat(), obj.optDouble("c").toFloat())
            "levels" -> Adjustment.Levels(
                obj.optDouble("ib", 0.0).toFloat(),
                obj.optDouble("iw", 1.0).toFloat(),
                obj.optDouble("g", 1.0).toFloat(),
                obj.optDouble("ob", 0.0).toFloat(),
                obj.optDouble("ow", 1.0).toFloat()
            )
            "curves" -> {
                val arr = obj.optJSONArray("pts")
                val pts = mutableListOf<CurvePoint>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val p = arr.getJSONArray(i)
                        pts.add(CurvePoint(p.getDouble(0).toFloat(), p.getDouble(1).toFloat()))
                    }
                }
                Adjustment.Curves(pts.ifEmpty { listOf(CurvePoint(0f, 0f), CurvePoint(1f, 1f)) })
            }
            "exposure" -> Adjustment.Exposure(obj.optDouble("e").toFloat(), obj.optDouble("o").toFloat(), obj.optDouble("g", 1.0).toFloat())
            "vibrance" -> Adjustment.Vibrance(obj.optDouble("v").toFloat(), obj.optDouble("s").toFloat())
            "hs" -> Adjustment.HueSaturation(obj.optDouble("h").toFloat(), obj.optDouble("s").toFloat(), obj.optDouble("l").toFloat(), obj.optBoolean("col"))
            "cb" -> Adjustment.ColorBalance(obj.optDouble("cr").toFloat(), obj.optDouble("mg").toFloat(), obj.optDouble("yb").toFloat(), obj.optBoolean("pl", true))
            "bw" -> Adjustment.BlackWhite(tintArgb = if (obj.has("tint")) obj.getInt("tint") else null)
            "pf" -> Adjustment.PhotoFilter(obj.optInt("col", 0xFFEC8A00.toInt()), obj.optDouble("d", 0.25).toFloat(), obj.optBoolean("pl", true))
            "invert" -> Adjustment.Invert
            "posterize" -> Adjustment.Posterize(obj.optInt("lv", 4))
            "threshold" -> Adjustment.Threshold(obj.optDouble("lv", 0.5).toFloat())
            else -> null
        }
    }
}
