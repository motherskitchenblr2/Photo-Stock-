package com.example.engine

import com.example.model.Adjustment
import com.example.model.BlendMode
import com.example.model.CurvePoint
import com.example.model.HistogramData
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Clean-room implementation of Photoshop / ISO 32000-2 blend formulas and
 * adjustment LUT/pixel math ported from PhotoCraft's Rust `photocraft-color`
 * and `photocraft-compose` crates.
 */
object BlendMath {

    fun lum(r: Float, g: Float, b: Float): Float = 0.30f * r + 0.59f * g + 0.11f * b

    private fun sat(r: Float, g: Float, b: Float): Float = max(r, max(g, b)) - min(r, min(g, b))

    private fun clipColor(rIn: Float, gIn: Float, bIn: Float): Triple<Float, Float, Float> {
        val l = lum(rIn, gIn, bIn)
        val n = min(rIn, min(gIn, bIn))
        val x = max(rIn, max(gIn, bIn))
        var r = rIn
        var g = gIn
        var b = bIn
        if (n < 0f) {
            val d = l - n
            if (l > 0f && d > 0f) {
                r = l + (r - l) * l / d
                g = l + (g - l) * l / d
                b = l + (b - l) * l / d
            } else {
                r = l; g = l; b = l
            }
        }
        if (x > 1f) {
            val d = x - l
            if (l < 1f && d > 0f) {
                r = l + (r - l) * (1f - l) / d
                g = l + (g - l) * (1f - l) / d
                b = l + (b - l) * (1f - l) / d
            } else {
                r = l; g = l; b = l
            }
        }
        return Triple(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f))
    }

    private fun setLum(r: Float, g: Float, b: Float, l: Float): Triple<Float, Float, Float> {
        val d = l - lum(r, g, b)
        return clipColor(r + d, g + d, b + d)
    }

    private fun setSat(r: Float, g: Float, b: Float, s: Float): Triple<Float, Float, Float> {
        val c = floatArrayOf(r, g, b)
        var iMin = 0
        var iMid = 1
        var iMax = 2
        if (c[iMin] > c[iMid]) { val t = iMin; iMin = iMid; iMid = t }
        if (c[iMid] > c[iMax]) { val t = iMid; iMid = iMax; iMax = t }
        if (c[iMin] > c[iMid]) { val t = iMin; iMin = iMid; iMid = t }

        val out = FloatArray(3)
        if (c[iMax] > c[iMin]) {
            out[iMid] = (c[iMid] - c[iMin]) * s / (c[iMax] - c[iMin])
            out[iMax] = s
        }
        out[iMin] = 0f
        return Triple(out[0], out[1], out[2])
    }

    private fun colorBurn(cb: Float, cs: Float): Float = when {
        cb >= 1f -> 1f
        cs <= 0f -> 0f
        else -> 1f - min(1f, (1f - cb) / cs)
    }

    private fun colorDodge(cb: Float, cs: Float): Float = when {
        cb <= 0f -> 0f
        cs >= 1f -> 1f
        else -> min(1f, cb / (1f - cs))
    }

    private fun hardLight(cb: Float, cs: Float): Float =
        if (cs <= 0.5f) {
            cb * 2f * cs
        } else {
            val s = 2f * cs - 1f
            cb + s - cb * s
        }

    private fun softLightPs(cb: Float, cs: Float): Float =
        if (cs <= 0.5f) {
            2f * cb * cs + cb * cb * (1f - 2f * cs)
        } else {
            2f * cb * (1f - cs) + sqrt(max(0f, cb)) * (2f * cs - 1f)
        }

    private fun vividLightHardMix(cb: Float, cs: Float): Float {
        val edge = 1e-4f
        return if (cs <= 0.5f) {
            when {
                cb >= 1f - edge -> 1f
                cs <= 0f -> 0f
                else -> 1f - min(1f, (1f - cb) / (2f * cs))
            }
        } else {
            when {
                cb <= edge -> 0f
                cs >= 1f -> 1f
                else -> min(1f, cb / (2f * (1f - cs)))
            }
        }
    }

    fun blendChannel(mode: BlendMode, cb: Float, cs: Float): Float = when (mode) {
        BlendMode.Normal, BlendMode.Dissolve, BlendMode.PassThrough -> cs
        BlendMode.Darken -> min(cb, cs)
        BlendMode.Multiply -> cb * cs
        BlendMode.ColorBurn -> colorBurn(cb, cs)
        BlendMode.LinearBurn -> max(0f, cb + cs - 1f)
        BlendMode.Lighten -> max(cb, cs)
        BlendMode.Screen -> cb + cs - cb * cs
        BlendMode.ColorDodge -> colorDodge(cb, cs)
        BlendMode.LinearDodge -> min(1f, cb + cs)
        BlendMode.Overlay -> hardLight(cs, cb)
        BlendMode.SoftLight -> softLightPs(cb, cs)
        BlendMode.HardLight -> hardLight(cb, cs)
        BlendMode.VividLight -> when {
            cs <= 0f -> 0f
            cs >= 1f -> 1f
            cs <= 0.5f -> colorBurn(cb, 2f * cs)
            else -> colorDodge(cb, 2f * (cs - 0.5f))
        }
        BlendMode.LinearLight -> (cb + 2f * cs - 1f).coerceIn(0f, 1f)
        BlendMode.PinLight -> if (cs <= 0.5f) min(cb, 2f * cs) else max(cb, 2f * cs - 1f)
        BlendMode.HardMix -> if (vividLightHardMix(cb, cs) >= 0.5f - 1e-6f) 1f else 0f
        BlendMode.Difference -> abs(cb - cs)
        BlendMode.Exclusion -> cb + cs - 2f * cb * cs
        BlendMode.Subtract -> max(0f, cb - cs)
        BlendMode.Divide -> if (cs <= 0f) (if (cb <= 0f) 0f else 1f) else min(1f, cb / cs)
        else -> cs
    }

    fun blendRgb(
        mode: BlendMode,
        cbR: Float, cbG: Float, cbB: Float,
        csR: Float, csG: Float, csB: Float
    ): Triple<Float, Float, Float> = when (mode) {
        BlendMode.Hue -> {
            val s = setSat(csR, csG, csB, sat(cbR, cbG, cbB))
            setLum(s.first, s.second, s.third, lum(cbR, cbG, cbB))
        }
        BlendMode.Saturation -> {
            val s = setSat(cbR, cbG, cbB, sat(csR, csG, csB))
            setLum(s.first, s.second, s.third, lum(cbR, cbG, cbB))
        }
        BlendMode.ColorMode -> setLum(csR, csG, csB, lum(cbR, cbG, cbB))
        BlendMode.Luminosity -> setLum(cbR, cbG, cbB, lum(csR, csG, csB))
        BlendMode.DarkerColor -> if (lum(csR, csG, csB) < lum(cbR, cbG, cbB)) Triple(csR, csG, csB) else Triple(cbR, cbG, cbB)
        BlendMode.LighterColor -> if (lum(csR, csG, csB) > lum(cbR, cbG, cbB)) Triple(csR, csG, csB) else Triple(cbR, cbG, cbB)
        else -> Triple(
            blendChannel(mode, cbR, csR),
            blendChannel(mode, cbG, csG),
            blendChannel(mode, cbB, csB)
        )
    }

    /**
     * Composite ARGB source over ARGB backdrop buffer in-place.
     */
    fun compositeBuffers(
        backdrop: IntArray,
        source: IntArray,
        mode: BlendMode,
        opacity: Float,
        maskAlpha: FloatArray? = null,
        clipToBackdropAlpha: Boolean = false
    ) {
        val op = opacity.coerceIn(0f, 1f)
        if (op <= 0f) return
        val len = min(backdrop.size, source.size)

        for (i in 0 until len) {
            val sPx = source[i]
            val saRaw = ((sPx ushr 24) and 0xFF) / 255f
            if (saRaw <= 0f) continue
            val mAlpha = maskAlpha?.get(i) ?: 1f
            var as_ = saRaw * op * mAlpha
            if (as_ <= 0f) continue

            val bPx = backdrop[i]
            val ab = ((bPx ushr 24) and 0xFF) / 255f
            if (clipToBackdropAlpha) {
                as_ *= ab
                if (as_ <= 0f) continue
            }

            if (mode == BlendMode.Dissolve) {
                // Deterministic pseudo-random dither based on pixel index
                val hash = ((i * 2654435761L) ushr 16 and 0xFF) / 255f
                if (hash >= as_) continue
                val sr = (sPx ushr 16) and 0xFF
                val sg = (sPx ushr 8) and 0xFF
                val sb = sPx and 0xFF
                backdrop[i] = (0xFF shl 24) or (sr shl 16) or (sg shl 8) or sb
                continue
            }

            val cbR = ((bPx ushr 16) and 0xFF) / 255f
            val cbG = ((bPx ushr 8) and 0xFF) / 255f
            val cbB = (bPx and 0xFF) / 255f

            val csR = ((sPx ushr 16) and 0xFF) / 255f
            val csG = ((sPx ushr 8) and 0xFF) / 255f
            val csB = (sPx and 0xFF) / 255f

            val (bR, bG, bB) = if (mode == BlendMode.Normal) {
                Triple(csR, csG, csB)
            } else {
                blendRgb(mode, cbR, cbG, cbB, csR, csG, csB)
            }

            val ao = as_ + ab * (1f - as_)
            if (ao <= 0f) {
                backdrop[i] = 0
                continue
            }
            val invAo = 1f / ao
            val outR = (((1f - as_) * ab * cbR + (1f - ab) * as_ * csR + as_ * ab * bR) * invAo).coerceIn(0f, 1f)
            val outG = (((1f - as_) * ab * cbG + (1f - ab) * as_ * csG + as_ * ab * bG) * invAo).coerceIn(0f, 1f)
            val outB = (((1f - as_) * ab * cbB + (1f - ab) * as_ * csB + as_ * ab * bB) * invAo).coerceIn(0f, 1f)

            val aI = (ao * 255f + 0.5f).toInt().coerceIn(0, 255)
            val rI = (outR * 255f + 0.5f).toInt().coerceIn(0, 255)
            val gI = (outG * 255f + 0.5f).toInt().coerceIn(0, 255)
            val bI = (outB * 255f + 0.5f).toInt().coerceIn(0, 255)
            backdrop[i] = (aI shl 24) or (rI shl 16) or (gI shl 8) or bI
        }
    }

    fun buildCurveLut(points: List<CurvePoint>): FloatArray {
        val sorted = points.sortedBy { it.input }
        val lut = FloatArray(256)
        if (sorted.size < 2) {
            for (k in 0..255) lut[k] = k / 255f
            return lut
        }
        // Monotone cubic Hermite / smooth piecewise spline
        for (k in 0..255) {
            val x = k / 255f
            lut[k] = when {
                x <= sorted.first().input -> sorted.first().output.coerceIn(0f, 1f)
                x >= sorted.last().input -> sorted.last().output.coerceIn(0f, 1f)
                else -> {
                    var idx = 0
                    while (idx < sorted.size - 2 && sorted[idx + 1].input < x) idx++
                    val p0 = sorted[max(0, idx - 1)]
                    val p1 = sorted[idx]
                    val p2 = sorted[idx + 1]
                    val p3 = sorted[min(sorted.size - 1, idx + 2)]
                    val span = max(1e-5f, p2.input - p1.input)
                    val t = ((x - p1.input) / span).coerceIn(0f, 1f)
                    // Catmull-Rom tension 0.5 clamped to [0, 1]
                    val t2 = t * t
                    val t3 = t2 * t
                    val m1 = if (idx > 0) 0.5f * (p2.output - p0.output) else (p2.output - p1.output)
                    val m2 = if (idx + 2 < sorted.size) 0.5f * (p3.output - p1.output) else (p2.output - p1.output)
                    val h00 = 2f * t3 - 3f * t2 + 1f
                    val h10 = t3 - 2f * t2 + t
                    val h01 = -2f * t3 + 3f * t2
                    val h11 = t3 - t2
                    (h00 * p1.output + h10 * m1 + h01 * p2.output + h11 * m2).coerceIn(0f, 1f)
                }
            }
        }
        return lut
    }

    fun applyAdjustment(
        pixels: IntArray,
        adjustment: Adjustment,
        opacity: Float,
        maskAlpha: FloatArray? = null
    ) {
        val op = opacity.coerceIn(0f, 1f)
        if (op <= 0f) return

        val curveLut = if (adjustment is Adjustment.Curves) buildCurveLut(adjustment.points) else null
        val levelsLut = if (adjustment is Adjustment.Levels) {
            FloatArray(256) { k ->
                val v = k / 255f
                val span = max(1e-4f, adjustment.inWhite - adjustment.inBlack)
                val norm = ((v - adjustment.inBlack) / span).coerceIn(0f, 1f)
                val gam = norm.pow(1f / adjustment.gamma.coerceIn(0.1f, 5f))
                (adjustment.outBlack + gam * (adjustment.outWhite - adjustment.outBlack)).coerceIn(0f, 1f)
            }
        } else null

        for (i in pixels.indices) {
            val px = pixels[i]
            val a = (px ushr 24) and 0xFF
            if (a == 0) continue
            val m = maskAlpha?.get(i) ?: 1f
            val weight = op * m
            if (weight <= 0f) continue

            val r = ((px ushr 16) and 0xFF) / 255f
            val g = ((px ushr 8) and 0xFF) / 255f
            val b = (px and 0xFF) / 255f

            val (nr, ng, nb) = when (adjustment) {
                is Adjustment.Invert -> Triple(1f - r, 1f - g, 1f - b)
                is Adjustment.Threshold -> {
                    val v = if (lum(r, g, b) >= adjustment.level) 1f else 0f
                    Triple(v, v, v)
                }
                is Adjustment.Posterize -> {
                    val lv = max(2, adjustment.levels) - 1f
                    Triple(
                        (r * lv).roundToInt() / lv,
                        (g * lv).roundToInt() / lv,
                        (b * lv).roundToInt() / lv
                    )
                }
                is Adjustment.BrightnessContrast -> {
                    val br = adjustment.brightness / 150f
                    val ct = adjustment.contrast / 100f
                    fun adjustCh(v: Float): Float {
                        val bVal = if (br >= 0f) v + br * (1f - v) * 0.75f else v + br * v * 0.75f
                        val cFactor = if (ct >= 0f) 1f + ct * 2.2f else 1f + ct * 0.85f
                        return ((bVal - 0.5f) * cFactor + 0.5f).coerceIn(0f, 1f)
                    }
                    Triple(adjustCh(r), adjustCh(g), adjustCh(b))
                }
                is Adjustment.Levels -> {
                    val lut = levelsLut!!
                    Triple(
                        lut[(r * 255f).roundToInt().coerceIn(0, 255)],
                        lut[(g * 255f).roundToInt().coerceIn(0, 255)],
                        lut[(b * 255f).roundToInt().coerceIn(0, 255)]
                    )
                }
                is Adjustment.Curves -> {
                    val lut = curveLut!!
                    Triple(
                        lut[(r * 255f).roundToInt().coerceIn(0, 255)],
                        lut[(g * 255f).roundToInt().coerceIn(0, 255)],
                        lut[(b * 255f).roundToInt().coerceIn(0, 255)]
                    )
                }
                is Adjustment.Exposure -> {
                    val mul = 2f.pow(adjustment.exposure)
                    val invG = 1f / adjustment.gamma.coerceIn(0.1f, 4f)
                    fun ex(v: Float): Float {
                        val lin = max(0f, v.pow(2.2f) * mul + adjustment.offset)
                        return lin.pow(invG).pow(1f / 2.2f).coerceIn(0f, 1f)
                    }
                    Triple(ex(r), ex(g), ex(b))
                }
                is Adjustment.Vibrance -> {
                    val vib = adjustment.vibrance / 100f
                    val satAdj = adjustment.saturation / 100f
                    val mx = max(r, max(g, b))
                    val avg = (r + g + b) / 3f
                    val amt = (abs(mx - avg) * 2f)
                    val vibFactor = vib * (1f - amt)
                    val totalSat = (1f + satAdj + vibFactor).coerceIn(0f, 2.5f)
                    val l = lum(r, g, b)
                    Triple(
                        (l + (r - l) * totalSat).coerceIn(0f, 1f),
                        (l + (g - l) * totalSat).coerceIn(0f, 1f),
                        (l + (b - l) * totalSat).coerceIn(0f, 1f)
                    )
                }
                is Adjustment.HueSaturation -> applyHueSat(
                    r, g, b,
                    adjustment.hue,
                    adjustment.saturation / 100f,
                    adjustment.lightness / 100f,
                    adjustment.colorize
                )
                is Adjustment.ColorBalance -> {
                    val cr = adjustment.cyanRed / 200f
                    val mg = adjustment.magentaGreen / 200f
                    val yb = adjustment.yellowBlue / 200f
                    val nr0 = (r + cr).coerceIn(0f, 1f)
                    val ng0 = (g + mg).coerceIn(0f, 1f)
                    val nb0 = (b + yb).coerceIn(0f, 1f)
                    if (adjustment.preserveLuminosity) {
                        setLum(nr0, ng0, nb0, lum(r, g, b))
                    } else {
                        Triple(nr0, ng0, nb0)
                    }
                }
                is Adjustment.BlackWhite -> {
                    val gVal = (0.3f * r + 0.59f * g + 0.11f * b).coerceIn(0f, 1f)
                    val tint = adjustment.tintArgb
                    if (tint != null) {
                        val tr = ((tint ushr 16) and 0xFF) / 255f
                        val tg = ((tint ushr 8) and 0xFF) / 255f
                        val tb = (tint and 0xFF) / 255f
                        setLum(tr, tg, tb, gVal)
                    } else {
                        Triple(gVal, gVal, gVal)
                    }
                }
                is Adjustment.PhotoFilter -> {
                    val fr = ((adjustment.colorArgb ushr 16) and 0xFF) / 255f
                    val fg = ((adjustment.colorArgb ushr 8) and 0xFF) / 255f
                    val fb = (adjustment.colorArgb and 0xFF) / 255f
                    val d = adjustment.density.coerceIn(0f, 1f)
                    val nr0 = r * (1f - d) + (r * fr) * d * 1.15f
                    val ng0 = g * (1f - d) + (g * fg) * d * 1.15f
                    val nb0 = b * (1f - d) + (b * fb) * d * 1.15f
                    if (adjustment.preserveLuminosity) {
                        setLum(nr0.coerceIn(0f, 1f), ng0.coerceIn(0f, 1f), nb0.coerceIn(0f, 1f), lum(r, g, b))
                    } else {
                        Triple(nr0.coerceIn(0f, 1f), ng0.coerceIn(0f, 1f), nb0.coerceIn(0f, 1f))
                    }
                }
            }

            val fr = (r * (1f - weight) + nr * weight).coerceIn(0f, 1f)
            val fg = (g * (1f - weight) + ng * weight).coerceIn(0f, 1f)
            val fb = (b * (1f - weight) + nb * weight).coerceIn(0f, 1f)
            pixels[i] = (a shl 24) or
                ((fr * 255f + 0.5f).toInt().coerceIn(0, 255) shl 16) or
                ((fg * 255f + 0.5f).toInt().coerceIn(0, 255) shl 8) or
                (fb * 255f + 0.5f).toInt().coerceIn(0, 255)
        }
    }

    private fun applyHueSat(
        r: Float, g: Float, b: Float,
        hueShiftDeg: Float, satDelta: Float, lightDelta: Float, colorize: Boolean
    ): Triple<Float, Float, Float> {
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val d = mx - mn
        var l = (mx + mn) * 0.5f
        var s = if (d < 1e-6f) 0f else if (l > 0.5f) d / (2f - mx - mn) else d / (mx + mn)
        var h = when {
            d < 1e-6f -> 0f
            mx == r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
            mx == g -> ((b - r) / d + 2f) * 60f
            else -> ((r - g) / d + 4f) * 60f
        }

        if (colorize) {
            h = ((hueShiftDeg % 360f) + 360f) % 360f
            s = (0.5f + satDelta * 0.5f).coerceIn(0f, 1f)
        } else {
            h = (((h + hueShiftDeg) % 360f) + 360f) % 360f
            s = (s * (1f + satDelta)).coerceIn(0f, 1f)
        }
        l = (l + lightDelta * 0.5f).coerceIn(0f, 1f)

        if (s <= 1e-6f) return Triple(l, l, l)
        val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
        val p = 2f * l - q
        val hk = h / 360f
        fun hue2rgb(tIn: Float): Float {
            var t = tIn
            if (t < 0f) t += 1f
            if (t > 1f) t -= 1f
            return when {
                t < 1f / 6f -> p + (q - p) * 6f * t
                t < 0.5f -> q
                t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
                else -> p
            }
        }
        return Triple(
            hue2rgb(hk + 1f / 3f).coerceIn(0f, 1f),
            hue2rgb(hk).coerceIn(0f, 1f),
            hue2rgb(hk - 1f / 3f).coerceIn(0f, 1f)
        )
    }

    fun computeHistogram(pixels: IntArray): HistogramData {
        val rBins = IntArray(256)
        val gBins = IntArray(256)
        val bBins = IntArray(256)
        val lBins = IntArray(256)
        var count = 0L
        var sumL = 0.0
        var sumL2 = 0.0

        val step = max(1, pixels.size / 65536) // Fast adaptive sampling for real-time UI
        var i = 0
        while (i < pixels.size) {
            val px = pixels[i]
            val a = (px ushr 24) and 0xFF
            if (a > 0) {
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                val l = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
                rBins[r]++
                gBins[g]++
                bBins[b]++
                lBins[l]++
                sumL += l
                sumL2 += l * l.toDouble()
                count++
            }
            i += step
        }

        val mean = if (count > 0) (sumL / count).toFloat() else 0f
        val variance = if (count > 0) max(0.0, sumL2 / count - mean * mean) else 0.0
        val stdDev = sqrt(variance).toFloat()
        var acc = 0L
        var median = 0
        val half = count / 2
        for (bin in 0..255) {
            acc += lBins[bin]
            if (acc >= half) {
                median = bin
                break
            }
        }
        return HistogramData(rBins, gBins, bBins, lBins, mean, stdDev, median)
    }
}
