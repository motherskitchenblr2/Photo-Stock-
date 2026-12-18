package com.example.engine

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.LinearGradient
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import com.example.model.BlendMode
import com.example.model.ColorMode
import com.example.model.FillSpec
import com.example.model.GradientStyle
import com.example.model.Layer
import com.example.model.LayerContent
import com.example.model.LayerEffects
import com.example.model.PhotoDocument
import com.example.model.ShapeKind
import com.example.model.ShapeSpec
import com.example.model.TextAlignment
import com.example.model.TextSpec
import com.example.model.TypeFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object DocumentCompositor {

    data class RenderResult(
        val bitmap: Bitmap,
        val pixels: IntArray
    )

    fun render(
        doc: PhotoDocument,
        maxDimension: Int = Int.MAX_VALUE,
        typefaceLookup: ((TypeFontFamily, Boolean, Boolean) -> Typeface)? = null
    ): RenderResult {
        val scale = if (max(doc.width, doc.height) > maxDimension) {
            maxDimension.toFloat() / max(doc.width, doc.height).toFloat()
        } else {
            1f
        }
        val outW = max(1, (doc.width * scale).roundToInt())
        val outH = max(1, (doc.height * scale).roundToInt())
        val total = outW * outH

        val composite = IntArray(total)
        val layerBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val layerCanvas = Canvas(layerBitmap)
        val layerPixels = IntArray(total)

        for (layer in doc.layers) {
            if (!layer.visible || layer.opacity <= 0f) continue

            val maskAlpha = layer.mask?.takeIf { it.enabled }?.let { mask ->
                extractMaskAlpha(mask.bitmap, outW, outH, mask.density)
            }

            when (val content = layer.content) {
                is LayerContent.AdjustmentLayer -> {
                    BlendMath.applyAdjustment(
                        pixels = composite,
                        adjustment = content.adjustment,
                        opacity = layer.opacity,
                        maskAlpha = maskAlpha
                    )
                }
                else -> {
                    layerBitmap.eraseColor(0)
                    renderLayerContent(
                        canvas = layerCanvas,
                        layer = layer,
                        docWidth = doc.width,
                        docHeight = doc.height,
                        scale = scale,
                        typefaceLookup = typefaceLookup
                    )

                    // Render exterior layer effects (Drop Shadow, Outer Glow) onto composite first
                    if (layer.effects.masterEnabled && (layer.effects.dropShadow.enabled || layer.effects.outerGlow.enabled)) {
                        renderExteriorEffects(
                            composite = composite,
                            layerBitmap = layerBitmap,
                            effects = layer.effects,
                            layerOpacity = layer.opacity,
                            scale = scale,
                            outW = outW,
                            outH = outH
                        )
                    }

                    // Apply interior effects (Color Overlay, Stroke) onto layerBitmap
                    if (layer.effects.masterEnabled && (layer.effects.colorOverlay.enabled || layer.effects.stroke.enabled)) {
                        applyInteriorEffects(
                            layerBitmap = layerBitmap,
                            effects = layer.effects,
                            scale = scale
                        )
                    }

                    layerBitmap.getPixels(layerPixels, 0, outW, 0, 0, outW, outH)
                    val effectiveOpacity = (layer.opacity * layer.fillOpacity).coerceIn(0f, 1f)
                    BlendMath.compositeBuffers(
                        backdrop = composite,
                        source = layerPixels,
                        mode = layer.blendMode,
                        opacity = effectiveOpacity,
                        maskAlpha = maskAlpha,
                        clipToBackdropAlpha = layer.clipped
                    )
                }
            }
        }

        // Apply Document Color Mode Simulation (Grayscale / CMYK gamut / Lab tone)
        when (doc.colorMode) {
            ColorMode.Grayscale -> applyGrayscaleMode(composite)
            ColorMode.CMYK -> applyCmykSimulation(composite)
            else -> Unit
        }

        layerBitmap.recycle()
        val finalBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        finalBitmap.setPixels(composite, 0, outW, 0, 0, outW, outH)
        return RenderResult(finalBitmap, composite)
    }

    private fun renderLayerContent(
        canvas: Canvas,
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        scale: Float,
        typefaceLookup: ((TypeFontFamily, Boolean, Boolean) -> Typeface)?
    ) {
        canvas.save()
        canvas.scale(scale, scale)

        // Apply layer transform around document center
        val cx = docWidth / 2f
        val cy = docHeight / 2f
        canvas.translate(layer.offsetX, layer.offsetY)
        if (layer.rotationDeg != 0f || layer.scaleX != 1f || layer.scaleY != 1f) {
            canvas.translate(cx, cy)
            canvas.rotate(layer.rotationDeg)
            canvas.scale(layer.scaleX, layer.scaleY)
            canvas.translate(-cx, -cy)
        }

        when (val content = layer.content) {
            is LayerContent.Raster -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                val dest = RectF(0f, 0f, docWidth.toFloat(), docHeight.toFloat())
                canvas.drawBitmap(content.bitmap, null, dest, paint)
            }
            is LayerContent.FillLayer -> {
                drawFill(canvas, content.fill, docWidth.toFloat(), docHeight.toFloat())
            }
            is LayerContent.ShapeLayer -> {
                drawShape(canvas, content.spec)
            }
            is LayerContent.TextLayer -> {
                drawText(canvas, content.spec, typefaceLookup)
            }
            is LayerContent.AdjustmentLayer -> Unit
        }
        canvas.restore()
    }

    private fun drawFill(canvas: Canvas, fill: FillSpec, w: Float, h: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (fill) {
            is FillSpec.Solid -> {
                paint.color = fill.argb
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            is FillSpec.Gradient -> {
                val c0 = if (fill.reverse) fill.endArgb else fill.startArgb
                val c1 = if (fill.reverse) fill.startArgb else fill.endArgb
                val cx = w * 0.5f
                val cy = h * 0.5f
                val rad = fill.angleDeg * PI.toFloat() / 180f
                val halfDiag = 0.5f * kotlin.math.hypot(w, h)
                val dx = cos(rad) * halfDiag
                val dy = sin(rad) * halfDiag

                paint.shader = when (fill.style) {
                    GradientStyle.Linear -> LinearGradient(
                        cx - dx, cy - dy, cx + dx, cy + dy,
                        c0, c1, Shader.TileMode.CLAMP
                    )
                    GradientStyle.Radial -> RadialGradient(
                        cx, cy, max(1f, min(w, h) * 0.5f),
                        c0, c1, Shader.TileMode.CLAMP
                    )
                    GradientStyle.Angle -> SweepGradient(cx, cy, intArrayOf(c0, c1, c0), null)
                    GradientStyle.Reflected -> LinearGradient(
                        cx, cy, cx + dx, cy + dy,
                        c0, c1, Shader.TileMode.MIRROR
                    )
                }
                canvas.drawRect(0f, 0f, w, h, paint)
            }
        }
    }

    private fun drawShape(canvas: Canvas, spec: ShapeSpec) {
        val l = min(spec.left, spec.right)
        val t = min(spec.top, spec.bottom)
        val r = max(spec.left, spec.right)
        val b = max(spec.top, spec.bottom)
        val rect = RectF(l, t, r, b)

        val path = Path()
        when (spec.kind) {
            ShapeKind.Rectangle -> path.addRoundRect(rect, spec.cornerRadius, spec.cornerRadius, Path.Direction.CW)
            ShapeKind.Ellipse -> path.addOval(rect, Path.Direction.CW)
            ShapeKind.Triangle -> {
                path.moveTo((l + r) * 0.5f, t)
                path.lineTo(r, b)
                path.lineTo(l, b)
                path.close()
            }
            ShapeKind.Polygon -> {
                val sides = max(3, spec.points)
                val cx = rect.centerX()
                val cy = rect.centerY()
                val rx = rect.width() * 0.5f
                val ry = rect.height() * 0.5f
                for (i in 0 until sides) {
                    val a = -PI / 2.0 + 2.0 * PI * i / sides
                    val px = cx + (rx * cos(a)).toFloat()
                    val py = cy + (ry * sin(a)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
            ShapeKind.Star -> {
                val pts = max(4, spec.points)
                val cx = rect.centerX()
                val cy = rect.centerY()
                val rx = rect.width() * 0.5f
                val ry = rect.height() * 0.5f
                for (i in 0 until pts * 2) {
                    val a = -PI / 2.0 + PI * i / pts
                    val factor = if (i % 2 == 0) 1f else 0.44f
                    val px = cx + (rx * factor * cos(a)).toFloat()
                    val py = cy + (ry * factor * sin(a)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
            ShapeKind.Line -> {
                path.moveTo(spec.left, spec.top)
                path.lineTo(spec.right, spec.bottom)
            }
        }

        if (spec.fillEnabled && spec.kind != ShapeKind.Line) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = spec.fillArgb
            }
            canvas.drawPath(path, fillPaint)
        }
        if (spec.strokeWidth > 0f) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = spec.strokeWidth
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = spec.strokeArgb
            }
            canvas.drawPath(path, strokePaint)
        }
    }

    private fun drawText(
        canvas: Canvas,
        spec: TextSpec,
        typefaceLookup: ((TypeFontFamily, Boolean, Boolean) -> Typeface)?
    ) {
        if (spec.text.isEmpty()) return
        val tf = typefaceLookup?.invoke(spec.fontFamily, spec.bold, spec.italic) ?: run {
            val style = when {
                spec.bold && spec.italic -> Typeface.BOLD_ITALIC
                spec.bold -> Typeface.BOLD
                spec.italic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
            val base = when (spec.fontFamily) {
                TypeFontFamily.Serif -> Typeface.SERIF
                TypeFontFamily.Mono -> Typeface.MONOSPACE
                else -> Typeface.SANS_SERIF
            }
            Typeface.create(base, style)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = spec.colorArgb
            textSize = spec.sizePt * 1.333f
            typeface = tf
            letterSpacing = spec.tracking / 1000f
            textAlign = when (spec.alignment) {
                TextAlignment.Left -> Paint.Align.LEFT
                TextAlignment.Center -> Paint.Align.CENTER
                TextAlignment.Right -> Paint.Align.RIGHT
            }
        }
        val lines = spec.text.split('\n')
        val lineHeight = paint.fontSpacing
        val totalH = lines.size * lineHeight
        var y = spec.y - totalH * 0.5f - paint.ascent()
        for (line in lines) {
            canvas.drawText(line, spec.x, y, paint)
            y += lineHeight
        }
    }

    private fun renderExteriorEffects(
        composite: IntArray,
        layerBitmap: Bitmap,
        effects: LayerEffects,
        layerOpacity: Float,
        scale: Float,
        outW: Int,
        outH: Int
    ) {
        val alphaMask = layerBitmap.extractAlpha()
        val fxBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val fxCanvas = Canvas(fxBitmap)
        val fxPixels = IntArray(outW * outH)

        if (effects.dropShadow.enabled) {
            val ds = effects.dropShadow
            fxBitmap.eraseColor(0)
            val rad = ds.angleDeg * PI.toFloat() / 180f
            val dx = -cos(rad) * ds.distance * scale
            val dy = sin(rad) * ds.distance * scale
            val blur = max(0.5f, ds.blurRadius * scale)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ds.colorArgb
                maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
            }
            fxCanvas.drawBitmap(alphaMask, dx, dy, paint)
            fxBitmap.getPixels(fxPixels, 0, outW, 0, 0, outW, outH)
            BlendMath.compositeBuffers(
                backdrop = composite,
                source = fxPixels,
                mode = BlendMode.Multiply,
                opacity = ds.opacity * layerOpacity
            )
        }

        if (effects.outerGlow.enabled) {
            val og = effects.outerGlow
            fxBitmap.eraseColor(0)
            val blur = max(0.5f, og.blurRadius * scale)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = og.colorArgb
                maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
            }
            fxCanvas.drawBitmap(alphaMask, 0f, 0f, paint)
            fxBitmap.getPixels(fxPixels, 0, outW, 0, 0, outW, outH)
            BlendMath.compositeBuffers(
                backdrop = composite,
                source = fxPixels,
                mode = BlendMode.Screen,
                opacity = og.opacity * layerOpacity
            )
        }

        alphaMask.recycle()
        fxBitmap.recycle()
    }

    private fun applyInteriorEffects(
        layerBitmap: Bitmap,
        effects: LayerEffects,
        scale: Float
    ) {
        val w = layerBitmap.width
        val h = layerBitmap.height
        if (effects.colorOverlay.enabled) {
            val co = effects.colorOverlay
            val px = IntArray(w * h)
            val overlay = IntArray(w * h) { co.colorArgb or (0xFF shl 24) }
            layerBitmap.getPixels(px, 0, w, 0, 0, w, h)
            BlendMath.compositeBuffers(
                backdrop = px,
                source = overlay,
                mode = co.blendMode,
                opacity = co.opacity,
                clipToBackdropAlpha = true
            )
            layerBitmap.setPixels(px, 0, w, 0, 0, w, h)
        }
        if (effects.stroke.enabled) {
            val st = effects.stroke
            val alphaMask = layerBitmap.extractAlpha()
            val strokeBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val strokeCanvas = Canvas(strokeBmp)
            val radius = max(1f, st.size * scale)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.colorArgb
                alpha = (st.opacity.coerceIn(0f, 1f) * 255).roundToInt()
                maskFilter = BlurMaskFilter(radius * 0.35f + 0.5f, BlurMaskFilter.Blur.SOLID)
            }
            // Offset stamps to simulate uniform outline stroke around alpha silhouette
            val steps = 8
            for (i in 0 until steps) {
                val a = 2.0 * PI * i / steps
                strokeCanvas.drawBitmap(
                    alphaMask,
                    (cos(a) * radius).toFloat(),
                    (sin(a) * radius).toFloat(),
                    paint
                )
            }
            strokeCanvas.drawBitmap(layerBitmap, 0f, 0f, null)
            val outPx = IntArray(w * h)
            strokeBmp.getPixels(outPx, 0, w, 0, 0, w, h)
            layerBitmap.setPixels(outPx, 0, w, 0, 0, w, h)
            alphaMask.recycle()
            strokeBmp.recycle()
        }
    }

    private fun extractMaskAlpha(maskBmp: Bitmap, outW: Int, outH: Int, density: Float): FloatArray {
        val scaled = if (maskBmp.width == outW && maskBmp.height == outH) {
            maskBmp
        } else {
            Bitmap.createScaledBitmap(maskBmp, outW, outH, true)
        }
        val px = IntArray(outW * outH)
        scaled.getPixels(px, 0, outW, 0, 0, outW, outH)
        if (scaled !== maskBmp) scaled.recycle()
        val d = density.coerceIn(0f, 1f)
        return FloatArray(px.size) { i ->
            val luma = ((px[i] ushr 16) and 0xFF) / 255f
            1f - d * (1f - luma)
        }
    }

    private fun applyGrayscaleMode(pixels: IntArray) {
        for (i in pixels.indices) {
            val px = pixels[i]
            val a = (px ushr 24) and 0xFF
            if (a == 0) continue
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val gray = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
            pixels[i] = (a shl 24) or (gray shl 16) or (gray shl 8) or gray
        }
    }

    private fun applyCmykSimulation(pixels: IntArray) {
        // Subtle ink-gamut soft compression matching print coated profile
        for (i in pixels.indices) {
            val px = pixels[i]
            val a = (px ushr 24) and 0xFF
            if (a == 0) continue
            val r = ((px ushr 16) and 0xFF) / 255f
            val g = ((px ushr 8) and 0xFF) / 255f
            val b = (px and 0xFF) / 255f
            val k = 1f - max(r, max(g, b))
            val denom = max(1e-4f, 1f - k)
            val c = (1f - r - k) / denom
            val m = (1f - g - k) / denom
            val y = (1f - b - k) / denom
            // Simulated coated ink attenuation on saturated cyan/blue
            val nr = ((1f - min(1f, c * 0.94f + k * 0.04f)) * (1f - k * 0.96f)).coerceIn(0f, 1f)
            val ng = ((1f - min(1f, m * 0.95f + k * 0.03f)) * (1f - k * 0.96f)).coerceIn(0f, 1f)
            val nb = ((1f - min(1f, y * 0.93f + k * 0.04f)) * (1f - k * 0.96f)).coerceIn(0f, 1f)
            pixels[i] = (a shl 24) or
                ((nr * 255f + 0.5f).toInt().coerceIn(0, 255) shl 16) or
                ((ng * 255f + 0.5f).toInt().coerceIn(0, 255) shl 8) or
                (nb * 255f + 0.5f).toInt().coerceIn(0, 255)
        }
    }
}
