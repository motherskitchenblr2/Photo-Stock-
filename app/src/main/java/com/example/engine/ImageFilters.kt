package com.example.engine

import android.graphics.Bitmap
import com.example.model.FilterKind
import com.example.model.FilterParams
import com.example.model.SelectionRegion
import com.example.model.SelectionShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object ImageFilters {

    fun applyFilter(
        source: Bitmap,
        params: FilterParams,
        selection: SelectionRegion? = null
    ): Bitmap {
        val w = source.width
        val h = source.height
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)

        val dst = when (params.kind) {
            FilterKind.GaussianBlur -> gaussianBlur(src, w, h, params.radius, passes = 3)
            FilterKind.BoxBlur -> gaussianBlur(src, w, h, params.radius, passes = 1)
            FilterKind.MotionBlur -> motionBlur(src, w, h, params.angle, params.radius.coerceIn(1f, 80f))
            FilterKind.RadialBlur -> radialBlur(src, w, h, params.amount.coerceIn(1f, 100f))
            FilterKind.UnsharpMask -> unsharpMask(src, w, h, params.amount, params.radius, params.threshold)
            FilterKind.HighPass -> highPass(src, w, h, params.radius)
            FilterKind.Twirl -> twirl(src, w, h, params.angle)
            FilterKind.PinchSpherize -> pinchSpherize(src, w, h, params.amount)
            FilterKind.Ripple -> ripple(src, w, h, params.amount, params.radius)
            FilterKind.Mosaic -> mosaic(src, w, h, max(2, params.radius.roundToInt()))
            FilterKind.OilPaint -> oilPaint(src, w, h, params.radius.roundToInt().coerceIn(1, 6))
            FilterKind.Emboss -> emboss(src, w, h, params.angle, params.amount)
            FilterKind.FindEdges -> findEdges(src, w, h)
            FilterKind.Solarize -> solarize(src, params.threshold / 255f)
            FilterKind.AddNoise -> addNoise(src, params.amount, params.monochromatic)
        }

        if (selection != null) {
            blendWithSelection(src, dst, w, h, selection)
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(dst, 0, w, 0, 0, w, h)
        return out
    }

    private fun blendWithSelection(src: IntArray, dst: IntArray, w: Int, h: Int, sel: SelectionRegion) {
        for (y in 0 until h) {
            for (x in 0 until w) {
                val inside = isPointInSelection(x.toFloat(), y.toFloat(), sel)
                if (!inside) {
                    val idx = y * w + x
                    dst[idx] = src[idx]
                }
            }
        }
    }

    fun isPointInSelection(x: Float, y: Float, sel: SelectionRegion): Boolean {
        val raw = when (sel.shape) {
            SelectionShape.Rectangle -> {
                x >= sel.normalizedLeft && x <= sel.normalizedRight &&
                    y >= sel.normalizedTop && y <= sel.normalizedBottom
            }
            SelectionShape.Ellipse -> {
                val cx = (sel.normalizedLeft + sel.normalizedRight) * 0.5f
                val cy = (sel.normalizedTop + sel.normalizedBottom) * 0.5f
                val rx = max(1f, sel.width * 0.5f)
                val ry = max(1f, sel.height * 0.5f)
                val dx = (x - cx) / rx
                val dy = (y - cy) / ry
                dx * dx + dy * dy <= 1f
            }
            SelectionShape.Lasso -> {
                val pts = sel.lassoPoints
                if (pts.size < 3) {
                    false
                } else {
                    var inside = false
                    var j = pts.size - 1
                    for (i in pts.indices) {
                        val xi = pts[i].first
                        val yi = pts[i].second
                        val xj = pts[j].first
                        val yj = pts[j].second
                        val intersect = ((yi > y) != (yj > y)) &&
                            (x < (xj - xi) * (y - yi) / ((yj - yi).takeIf { abs(it) > 1e-5f } ?: 1e-5f) + xi)
                        if (intersect) inside = !inside
                        j = i
                    }
                    inside
                }
            }
        }
        return if (sel.inverted) !raw else raw
    }

    /**
     * Separable sliding-window box blur (3 passes approximate Gaussian).
     */
    private fun gaussianBlur(src: IntArray, w: Int, h: Int, radiusIn: Float, passes: Int): IntArray {
        val r = radiusIn.roundToInt().coerceIn(0, 120)
        if (r <= 0) return src.copyOf()
        var current = src.copyOf()
        var temp = IntArray(w * h)
        repeat(passes) {
            boxBlurH(current, temp, w, h, r)
            boxBlurV(temp, current, w, h, r)
        }
        return current
    }

    private fun boxBlurH(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val diam = 2 * r + 1
        for (y in 0 until h) {
            val row = y * w
            var sa = 0; var sr = 0; var sg = 0; var sb = 0
            for (k in -r..r) {
                val px = src[row + k.coerceIn(0, w - 1)]
                sa += (px ushr 24) and 0xFF
                sr += (px ushr 16) and 0xFF
                sg += (px ushr 8) and 0xFF
                sb += px and 0xFF
            }
            for (x in 0 until w) {
                dst[row + x] = ((sa / diam) shl 24) or ((sr / diam) shl 16) or ((sg / diam) shl 8) or (sb / diam)
                val addIdx = row + (x + r + 1).coerceIn(0, w - 1)
                val remIdx = row + (x - r).coerceIn(0, w - 1)
                val addPx = src[addIdx]
                val remPx = src[remIdx]
                sa += ((addPx ushr 24) and 0xFF) - ((remPx ushr 24) and 0xFF)
                sr += ((addPx ushr 16) and 0xFF) - ((remPx ushr 16) and 0xFF)
                sg += ((addPx ushr 8) and 0xFF) - ((remPx ushr 8) and 0xFF)
                sb += (addPx and 0xFF) - (remPx and 0xFF)
            }
        }
    }

    private fun boxBlurV(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val diam = 2 * r + 1
        for (x in 0 until w) {
            var sa = 0; var sr = 0; var sg = 0; var sb = 0
            for (k in -r..r) {
                val px = src[k.coerceIn(0, h - 1) * w + x]
                sa += (px ushr 24) and 0xFF
                sr += (px ushr 16) and 0xFF
                sg += (px ushr 8) and 0xFF
                sb += px and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] = ((sa / diam) shl 24) or ((sr / diam) shl 16) or ((sg / diam) shl 8) or (sb / diam)
                val addIdx = (y + r + 1).coerceIn(0, h - 1) * w + x
                val remIdx = (y - r).coerceIn(0, h - 1) * w + x
                val addPx = src[addIdx]
                val remPx = src[remIdx]
                sa += ((addPx ushr 24) and 0xFF) - ((remPx ushr 24) and 0xFF)
                sr += ((addPx ushr 16) and 0xFF) - ((remPx ushr 16) and 0xFF)
                sg += ((addPx ushr 8) and 0xFF) - ((remPx ushr 8) and 0xFF)
                sb += (addPx and 0xFF) - (remPx and 0xFF)
            }
        }
    }

    private fun motionBlur(src: IntArray, w: Int, h: Int, angleDeg: Float, distance: Float): IntArray {
        val rad = angleDeg * PI.toFloat() / 180f
        val dx = cos(rad)
        val dy = sin(rad)
        val samples = max(3, distance.roundToInt())
        val half = samples / 2
        val dst = IntArray(w * h)

        for (y in 0 until h) {
            for (x in 0 until w) {
                var sa = 0; var sr = 0; var sg = 0; var sb = 0
                for (k in -half..half) {
                    val sx = (x + k * dx).roundToInt().coerceIn(0, w - 1)
                    val sy = (y + k * dy).roundToInt().coerceIn(0, h - 1)
                    val px = src[sy * w + sx]
                    sa += (px ushr 24) and 0xFF
                    sr += (px ushr 16) and 0xFF
                    sg += (px ushr 8) and 0xFF
                    sb += px and 0xFF
                }
                val n = 2 * half + 1
                dst[y * w + x] = ((sa / n) shl 24) or ((sr / n) shl 16) or ((sg / n) shl 8) or (sb / n)
            }
        }
        return dst
    }

    private fun radialBlur(src: IntArray, w: Int, h: Int, amount: Float): IntArray {
        val cx = w * 0.5f
        val cy = h * 0.5f
        val strength = (amount / 100f) * 0.32f
        val steps = 11
        val dst = IntArray(w * h)

        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = y - cy
                var sa = 0; var sr = 0; var sg = 0; var sb = 0
                for (i in 0 until steps) {
                    val t = (i / (steps - 1f) - 0.5f) * strength
                    val c = cos(t)
                    val s = sin(t)
                    val sx = (cx + dx * c - dy * s).roundToInt().coerceIn(0, w - 1)
                    val sy = (cy + dx * s + dy * c).roundToInt().coerceIn(0, h - 1)
                    val px = src[sy * w + sx]
                    sa += (px ushr 24) and 0xFF
                    sr += (px ushr 16) and 0xFF
                    sg += (px ushr 8) and 0xFF
                    sb += px and 0xFF
                }
                dst[y * w + x] = ((sa / steps) shl 24) or ((sr / steps) shl 16) or ((sg / steps) shl 8) or (sb / steps)
            }
        }
        return dst
    }

    private fun unsharpMask(src: IntArray, w: Int, h: Int, amountPct: Float, radius: Float, threshold: Float): IntArray {
        val blurred = gaussianBlur(src, w, h, radius.coerceIn(1f, 40f), 2)
        val amt = (amountPct / 100f).coerceIn(0f, 5f)
        val thresh = threshold.roundToInt().coerceIn(0, 255)
        val dst = IntArray(w * h)
        for (i in src.indices) {
            val s = src[i]
            val b = blurred[i]
            val a = (s ushr 24) and 0xFF
            fun sharp(cs: Int, cb: Int): Int {
                val diff = cs - cb
                return if (abs(diff) >= thresh) (cs + (diff * amt).roundToInt()).coerceIn(0, 255) else cs
            }
            val r = sharp((s ushr 16) and 0xFF, (b ushr 16) and 0xFF)
            val g = sharp((s ushr 8) and 0xFF, (b ushr 8) and 0xFF)
            val bl = sharp(s and 0xFF, b and 0xFF)
            dst[i] = (a shl 24) or (r shl 16) or (g shl 8) or bl
        }
        return dst
    }

    private fun highPass(src: IntArray, w: Int, h: Int, radius: Float): IntArray {
        val blurred = gaussianBlur(src, w, h, radius.coerceIn(1f, 60f), 2)
        val dst = IntArray(w * h)
        for (i in src.indices) {
            val s = src[i]
            val b = blurred[i]
            val a = (s ushr 24) and 0xFF
            val r = (128 + ((s ushr 16) and 0xFF) - ((b ushr 16) and 0xFF)).coerceIn(0, 255)
            val g = (128 + ((s ushr 8) and 0xFF) - ((b ushr 8) and 0xFF)).coerceIn(0, 255)
            val bl = (128 + (s and 0xFF) - (b and 0xFF)).coerceIn(0, 255)
            dst[i] = (a shl 24) or (r shl 16) or (g shl 8) or bl
        }
        return dst
    }

    private fun twirl(src: IntArray, w: Int, h: Int, angleDeg: Float): IntArray {
        val cx = w * 0.5f
        val cy = h * 0.5f
        val maxR = min(cx, cy).coerceAtLeast(1f)
        val maxAng = angleDeg * PI.toFloat() / 180f
        val dst = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = y - cy
                val dist = hypot(dx, dy)
                if (dist >= maxR) {
                    dst[y * w + x] = src[y * w + x]
                } else {
                    val theta = atan2(dy, dx) + maxAng * (1f - dist / maxR).pow(1.4f)
                    val sx = (cx + dist * cos(theta)).roundToInt().coerceIn(0, w - 1)
                    val sy = (cy + dist * sin(theta)).roundToInt().coerceIn(0, h - 1)
                    dst[y * w + x] = src[sy * w + sx]
                }
            }
        }
        return dst
    }

    private fun pinchSpherize(src: IntArray, w: Int, h: Int, amountPct: Float): IntArray {
        val cx = w * 0.5f
        val cy = h * 0.5f
        val maxR = min(cx, cy).coerceAtLeast(1f)
        val strength = (amountPct / 100f).coerceIn(-1f, 1f)
        val dst = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = y - cy
                val dist = hypot(dx, dy)
                val norm = dist / maxR
                if (norm >= 1f || dist <= 1e-4f) {
                    dst[y * w + x] = src[y * w + x]
                } else {
                    val scale = if (strength >= 0f) {
                        norm.pow(strength)
                    } else {
                        1f / norm.pow(-strength * 0.65f).coerceAtLeast(0.15f)
                    }
                    val sx = (cx + dx * scale).roundToInt().coerceIn(0, w - 1)
                    val sy = (cy + dy * scale).roundToInt().coerceIn(0, h - 1)
                    dst[y * w + x] = src[sy * w + sx]
                }
            }
        }
        return dst
    }

    private fun ripple(src: IntArray, w: Int, h: Int, amount: Float, wavelength: Float): IntArray {
        val amp = (amount / 10f).coerceIn(-40f, 40f)
        val freq = 2f * PI.toFloat() / max(8f, wavelength * 3f)
        val dst = IntArray(w * h)
        for (y in 0 until h) {
            val ox = amp * sin(y * freq)
            for (x in 0 until w) {
                val oy = amp * sin(x * freq)
                val sx = (x + ox).roundToInt().coerceIn(0, w - 1)
                val sy = (y + oy).roundToInt().coerceIn(0, h - 1)
                dst[y * w + x] = src[sy * w + sx]
            }
        }
        return dst
    }

    private fun mosaic(src: IntArray, w: Int, h: Int, cell: Int): IntArray {
        val dst = IntArray(w * h)
        var y = 0
        while (y < h) {
            val yEnd = min(h, y + cell)
            var x = 0
            while (x < w) {
                val xEnd = min(w, x + cell)
                var sa = 0; var sr = 0; var sg = 0; var sb = 0; var cnt = 0
                for (cy in y until yEnd) {
                    val row = cy * w
                    for (cx in x until xEnd) {
                        val px = src[row + cx]
                        sa += (px ushr 24) and 0xFF
                        sr += (px ushr 16) and 0xFF
                        sg += (px ushr 8) and 0xFF
                        sb += px and 0xFF
                        cnt++
                    }
                }
                val avg = ((sa / cnt) shl 24) or ((sr / cnt) shl 16) or ((sg / cnt) shl 8) or (sb / cnt)
                for (cy in y until yEnd) {
                    val row = cy * w
                    for (cx in x until xEnd) {
                        dst[row + cx] = avg
                    }
                }
                x = xEnd
            }
            y = yEnd
        }
        return dst
    }

    private fun oilPaint(src: IntArray, w: Int, h: Int, radius: Int): IntArray {
        val levels = 20
        val dst = IntArray(w * h)
        val count = IntArray(levels)
        val sumR = IntArray(levels)
        val sumG = IntArray(levels)
        val sumB = IntArray(levels)

        for (y in 0 until h) {
            for (x in 0 until w) {
                count.fill(0)
                sumR.fill(0)
                sumG.fill(0)
                sumB.fill(0)
                val y0 = max(0, y - radius)
                val y1 = min(h - 1, y + radius)
                val x0 = max(0, x - radius)
                val x1 = min(w - 1, x + radius)
                for (ny in y0..y1) {
                    val row = ny * w
                    for (nx in x0..x1) {
                        val px = src[row + nx]
                        val r = (px ushr 16) and 0xFF
                        val g = (px ushr 8) and 0xFF
                        val b = px and 0xFF
                        val bin = (((r + g + b) / 3) * (levels - 1) / 255).coerceIn(0, levels - 1)
                        count[bin]++
                        sumR[bin] += r
                        sumG[bin] += g
                        sumB[bin] += b
                    }
                }
                var bestBin = 0
                var bestCnt = 0
                for (b in 0 until levels) {
                    if (count[b] > bestCnt) {
                        bestCnt = count[b]
                        bestBin = b
                    }
                }
                val a = (src[y * w + x] ushr 24) and 0xFF
                val c = max(1, bestCnt)
                dst[y * w + x] = (a shl 24) or ((sumR[bestBin] / c) shl 16) or ((sumG[bestBin] / c) shl 8) or (sumB[bestBin] / c)
            }
        }
        return dst
    }

    private fun emboss(src: IntArray, w: Int, h: Int, angleDeg: Float, amountPct: Float): IntArray {
        val rad = angleDeg * PI.toFloat() / 180f
        val ox = cos(rad).roundToInt().coerceIn(-1, 1)
        val oy = sin(rad).roundToInt().coerceIn(-1, 1)
        val gain = (amountPct / 100f).coerceIn(0.2f, 4f)
        val dst = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val p1 = src[y * w + x]
                val p2 = src[(y + oy).coerceIn(0, h - 1) * w + (x + ox).coerceIn(0, w - 1)]
                val a = (p1 ushr 24) and 0xFF
                val dr = ((p1 ushr 16) and 0xFF) - ((p2 ushr 16) and 0xFF)
                val dg = ((p1 ushr 8) and 0xFF) - ((p2 ushr 8) and 0xFF)
                val db = (p1 and 0xFF) - (p2 and 0xFF)
                val diff = (0.3f * dr + 0.59f * dg + 0.11f * db) * gain
                val v = (128 + diff.roundToInt()).coerceIn(0, 255)
                dst[y * w + x] = (a shl 24) or (v shl 16) or (v shl 8) or v
            }
        }
        return dst
    }

    private fun findEdges(src: IntArray, w: Int, h: Int): IntArray {
        val dst = IntArray(w * h)
        fun luma(px: Int): Int {
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            return (0.299f * r + 0.587f * g + 0.114f * b).roundToInt()
        }
        for (y in 0 until h) {
            val ym = max(0, y - 1)
            val yp = min(h - 1, y + 1)
            for (x in 0 until w) {
                val xm = max(0, x - 1)
                val xp = min(w - 1, x + 1)
                val tl = luma(src[ym * w + xm])
                val tc = luma(src[ym * w + x])
                val tr = luma(src[ym * w + xp])
                val ml = luma(src[y * w + xm])
                val mr = luma(src[y * w + xp])
                val bl = luma(src[yp * w + xm])
                val bc = luma(src[yp * w + x])
                val br = luma(src[yp * w + xp])

                val gx = -tl - 2 * ml - bl + tr + 2 * mr + br
                val gy = -tl - 2 * tc - tr + bl + 2 * bc + br
                val mag = sqrt((gx * gx + gy * gy).toFloat()).roundToInt().coerceIn(0, 255)
                val inv = 255 - mag
                val a = (src[y * w + x] ushr 24) and 0xFF
                dst[y * w + x] = (a shl 24) or (inv shl 16) or (inv shl 8) or inv
            }
        }
        return dst
    }

    private fun solarize(src: IntArray, thresholdNorm: Float): IntArray {
        val t = (thresholdNorm.coerceIn(0.05f, 0.95f) * 255f).roundToInt()
        return IntArray(src.size) { i ->
            val px = src[i]
            val a = (px ushr 24) and 0xFF
            var r = (px ushr 16) and 0xFF
            var g = (px ushr 8) and 0xFF
            var b = px and 0xFF
            if (r > t) r = 255 - r
            if (g > t) g = 255 - g
            if (b > t) b = 255 - b
            (a shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    private fun addNoise(src: IntArray, amountPct: Float, monochromatic: Boolean): IntArray {
        val rng = Random(42)
        val scale = (amountPct / 100f).coerceIn(0f, 4f) * 90f
        return IntArray(src.size) { i ->
            val px = src[i]
            val a = (px ushr 24) and 0xFF
            if (a == 0) return@IntArray px
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            if (monochromatic) {
                val n = ((rng.nextFloat() * 2f - 1f) * scale).roundToInt()
                (a shl 24) or
                    ((r + n).coerceIn(0, 255) shl 16) or
                    ((g + n).coerceIn(0, 255) shl 8) or
                    (b + n).coerceIn(0, 255)
            } else {
                val nr = ((rng.nextFloat() * 2f - 1f) * scale).roundToInt()
                val ng = ((rng.nextFloat() * 2f - 1f) * scale).roundToInt()
                val nb = ((rng.nextFloat() * 2f - 1f) * scale).roundToInt()
                (a shl 24) or
                    ((r + nr).coerceIn(0, 255) shl 16) or
                    ((g + ng).coerceIn(0, 255) shl 8) or
                    (b + nb).coerceIn(0, 255)
            }
        }
    }
}
