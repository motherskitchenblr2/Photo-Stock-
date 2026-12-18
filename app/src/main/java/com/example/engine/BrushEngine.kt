package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.model.BrushSettings
import com.example.model.SelectionRegion
import com.example.model.SelectionShape
import com.example.model.SymmetryMode
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object BrushEngine {

    fun drawStrokeSegment(
        target: Bitmap,
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        colorArgb: Int,
        settings: BrushSettings,
        isEraser: Boolean,
        lockTransparency: Boolean = false,
        selection: SelectionRegion? = null
    ) {
        val canvas = Canvas(target)
        val clipPath = selection?.let { buildSelectionPath(it) }
        if (clipPath != null) {
            canvas.save()
            canvas.clipPath(clipPath)
        }

        val points = symmetryPoints(fromX, fromY, toX, toY, target.width.toFloat(), target.height.toFloat(), settings.symmetry)
        val radius = max(1f, settings.size * 0.5f)
        val spacing = max(1f, radius * 0.25f)
        val alphaInt = ((settings.opacity * settings.flow).coerceIn(0.02f, 1f) * 255f).roundToInt()

        for ((sx, sy, ex, ey) in points) {
            val dist = hypot(ex - sx, ey - sy)
            val steps = max(1, (dist / spacing).roundToInt())
            for (i in 0..steps) {
                val t = if (steps == 0) 0f else i.toFloat() / steps
                val px = sx + (ex - sx) * t
                val py = sy + (ey - sy) * t
                stampDab(canvas, px, py, radius, settings.hardness, colorArgb, alphaInt, isEraser, lockTransparency)
            }
        }

        if (clipPath != null) {
            canvas.restore()
        }
    }

    private fun stampDab(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        hardness: Float,
        colorArgb: Int,
        alphaInt: Int,
        isEraser: Boolean,
        lockTransparency: Boolean
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (isEraser) {
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            paint.color = 0xFF000000.toInt()
        } else {
            if (lockTransparency) {
                paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            }
            paint.color = colorArgb
        }
        paint.alpha = alphaInt

        val h = hardness.coerceIn(0.05f, 1f)
        if (h < 0.96f && radius > 2f) {
            val baseColor = if (isEraser) 0x00000000 else (colorArgb and 0x00FFFFFF)
            val centerColor = (alphaInt shl 24) or baseColor
            val edgeColor = baseColor
            paint.shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(centerColor, centerColor, edgeColor),
                floatArrayOf(0f, h * 0.85f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, radius, paint)
    }

    private data class Seg(val x0: Float, val y0: Float, val x1: Float, val y1: Float)

    private fun symmetryPoints(
        x0: Float, y0: Float, x1: Float, y1: Float,
        w: Float, h: Float, mode: SymmetryMode
    ): List<Seg> = when (mode) {
        SymmetryMode.None -> listOf(Seg(x0, y0, x1, y1))
        SymmetryMode.Vertical -> listOf(
            Seg(x0, y0, x1, y1),
            Seg(w - x0, y0, w - x1, y1)
        )
        SymmetryMode.Horizontal -> listOf(
            Seg(x0, y0, x1, y1),
            Seg(x0, h - y0, x1, h - y1)
        )
        SymmetryMode.Dual -> listOf(
            Seg(x0, y0, x1, y1),
            Seg(w - x0, y0, w - x1, y1),
            Seg(x0, h - y0, x1, h - y1),
            Seg(w - x0, h - y0, w - x1, h - y1)
        )
        SymmetryMode.Radial4 -> {
            val cx = w * 0.5f
            val cy = h * 0.5f
            val dx0 = x0 - cx; val dy0 = y0 - cy
            val dx1 = x1 - cx; val dy1 = y1 - cy
            listOf(
                Seg(cx + dx0, cy + dy0, cx + dx1, cy + dy1),
                Seg(cx - dy0, cy + dx0, cx - dy1, cy + dx1),
                Seg(cx - dx0, cy - dy0, cx - dx1, cy - dy1),
                Seg(cx + dy0, cy - dx0, cx + dy1, cy - dx1)
            )
        }
    }

    fun floodFill(
        bitmap: Bitmap,
        startX: Int,
        startY: Int,
        fillArgb: Int,
        tolerance: Int = 32,
        selection: SelectionRegion? = null
    ) {
        val w = bitmap.width
        val h = bitmap.height
        if (startX !in 0 until w || startY !in 0 until h) return
        if (selection != null && !ImageFilters.isPointInSelection(startX.toFloat(), startY.toFloat(), selection)) return

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val target = pixels[startY * w + startX]
        if (target == fillArgb) return

        val ta = (target ushr 24) and 0xFF
        val tr = (target ushr 16) and 0xFF
        val tg = (target ushr 8) and 0xFF
        val tb = target and 0xFF

        fun matches(px: Int): Boolean {
            val a = (px ushr 24) and 0xFF
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            return abs(a - ta) <= tolerance &&
                abs(r - tr) <= tolerance &&
                abs(g - tg) <= tolerance &&
                abs(b - tb) <= tolerance
        }

        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>()
        val startIdx = startY * w + startX
        queue.add(startIdx)
        visited[startIdx] = true

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            val x = idx % w
            val y = idx / w
            if (selection != null && !ImageFilters.isPointInSelection(x.toFloat(), y.toFloat(), selection)) {
                continue
            }
            pixels[idx] = fillArgb

            if (x > 0) {
                val n = idx - 1
                if (!visited[n] && matches(pixels[n])) { visited[n] = true; queue.add(n) }
            }
            if (x < w - 1) {
                val n = idx + 1
                if (!visited[n] && matches(pixels[n])) { visited[n] = true; queue.add(n) }
            }
            if (y > 0) {
                val n = idx - w
                if (!visited[n] && matches(pixels[n])) { visited[n] = true; queue.add(n) }
            }
            if (y < h - 1) {
                val n = idx + w
                if (!visited[n] && matches(pixels[n])) { visited[n] = true; queue.add(n) }
            }
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    fun buildSelectionPath(sel: SelectionRegion): Path = Path().apply {
        when (sel.shape) {
            SelectionShape.Rectangle -> addRect(
                sel.normalizedLeft, sel.normalizedTop,
                sel.normalizedRight, sel.normalizedBottom,
                Path.Direction.CW
            )
            SelectionShape.Ellipse -> addOval(
                sel.normalizedLeft, sel.normalizedTop,
                sel.normalizedRight, sel.normalizedBottom,
                Path.Direction.CW
            )
            SelectionShape.Lasso -> {
                if (sel.lassoPoints.size >= 3) {
                    moveTo(sel.lassoPoints.first().first, sel.lassoPoints.first().second)
                    for (i in 1 until sel.lassoPoints.size) {
                        lineTo(sel.lassoPoints[i].first, sel.lassoPoints[i].second)
                    }
                    close()
                }
            }
        }
    }
}
