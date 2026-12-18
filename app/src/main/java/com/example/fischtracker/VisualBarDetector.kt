package com.example.fischtracker

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Experimental, color-independent fishing-bar candidate detector. Diagnostic only; never taps. */
object VisualBarDetector {
    data class Result(val found: Boolean, val description: String, val confidence: Int = 0)

    fun detect(bitmap: Bitmap, promptTop: Int? = null): Result {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 200 || h < 200) return Result(false, "Imagen demasiado pequeña para analizar")
        val x0 = (w * 0.06f).toInt()
        val x1 = (w * 0.94f).toInt()
        val y0 = (h * 0.30f).toInt()
        val y1 = min(promptTop ?: (h * 0.88f).toInt(), (h * 0.90f).toInt())
        if (y1 - y0 < 35) return Result(false, "Región de la barra no disponible")

        // Horizontal edge energy: identifies possible upper/lower edges without fixed colors.
        val rows = FloatArray(y1 - y0)
        val stepX = max(1, (x1 - x0) / 420)
        for (y in y0 + 1 until y1 - 1) {
            var score = 0
            var count = 0
            var x = x0
            while (x < x1) {
                score += colorDistance(bitmap.getPixel(x, y - 1), bitmap.getPixel(x, y + 1))
                count++
                x += stepX
            }
            rows[y - y0] = if (count == 0) 0f else score.toFloat() / count
        }

        var top = -1
        var bottom = -1
        var best = 0f
        val minBand = max(8, (h * 0.008f).toInt())
        val maxBand = max(minBand + 1, (h * 0.12f).toInt())
        for (a in 1 until rows.size - minBand) {
            if (rows[a] < 10f) continue
            val end = min(rows.size - 1, a + maxBand)
            for (b in a + minBand..end) {
                val score = rows[a] + rows[b]
                if (score > best) { best = score; top = a; bottom = b }
            }
        }
        if (top < 0 || best < 28f) {
            return Result(false, "No se pudo aislar la barra con confianza")
        }

        val topY = y0 + top
        val bottomY = y0 + bottom
        val bandHeight = bottomY - topY
        if (bandHeight < 4) return Result(false, "Bordes de barra poco claros")

        // Find a narrow vertical high-contrast feature. Hue is deliberately ignored.
        val cols = FloatArray(x1 - x0)
        val stepY = max(1, bandHeight / 24)
        for (x in x0 + 1 until x1 - 1) {
            var score = 0
            var count = 0
            var y = topY
            while (y <= bottomY) {
                val c = bitmap.getPixel(x, y)
                score += max(colorDistance(c, bitmap.getPixel(x - 1, y)), colorDistance(c, bitmap.getPixel(x + 1, y)))
                count++
                y += stepY
            }
            cols[x - x0] = if (count == 0) 0f else score.toFloat() / count
        }
        var markerX = -1
        var markerScore = 0f
        for (i in 1 until cols.size - 1) {
            if (cols[i] > markerScore) { markerScore = cols[i]; markerX = x0 + i }
        }
        val leftPct = (x0 * 100f / w).toInt()
        val rightPct = (x1 * 100f / w).toInt()
        val markerPct = if (markerX >= 0) (markerX * 100f / w).toInt() else -1
        val confidence = (best / 1.2f).toInt().coerceIn(0, 100)
        val markerText = if (markerScore >= 18f) " · marca vertical aprox. $markerPct% X" else " · pez no confirmado"
        return Result(true, "Barra candidata $leftPct–$rightPct% X, altura ${bandHeight}px$markerText", confidence)
    }

    private fun colorDistance(a: Int, b: Int): Int {
        val dr = abs(((a shr 16) and 0xff) - ((b shr 16) and 0xff))
        val dg = abs(((a shr 8) and 0xff) - ((b shr 8) and 0xff))
        val db = abs((a and 0xff) - (b and 0xff))
        return (dr + dg + db) / 3
    }
}
