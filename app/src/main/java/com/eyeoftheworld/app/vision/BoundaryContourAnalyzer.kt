package com.eyeoftheworld.app.vision

import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class BoundaryAnalysisResult(
    val refinedBounds: RectF,
    val contourPoints: List<PointF>,
    val edgeClarityPercent: Int
)

/**
 * Fast on-device Sobel gradient edge detector and per-object boundary contour extractor.
 * Snaps loose detection boxes closer to high-gradient object edges and builds a 16-sector
 * radial silhouette polygon around each subject.
 */
object BoundaryContourAnalyzer {

    data class EdgeMap(
        val width: Int,
        val height: Int,
        val magnitudes: FloatArray,
        val threshold: Float
    )

    fun computeEdgeMap(bitmap: Bitmap, targetMaxDim: Int = 144): EdgeMap {
        val srcW = bitmap.width.coerceAtLeast(1)
        val srcH = bitmap.height.coerceAtLeast(1)
        val scale = targetMaxDim.toFloat() / max(srcW, srcH)
        val w = (srcW * scale).roundToInt().coerceIn(24, targetMaxDim)
        val h = (srcH * scale).roundToInt().coerceIn(24, targetMaxDim)

        val scaled = if (srcW == w && srcH == h) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, w, h, true)
        }

        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        if (scaled !== bitmap) {
            scaled.recycle()
        }

        val luma = FloatArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            luma[i] = 0.299f * r + 0.587f * g + 0.114f * b
        }

        val mag = FloatArray(w * h)
        var sum = 0.0
        var sumSq = 0.0
        var count = 0

        for (y in 1 until h - 1) {
            val row = y * w
            val prevRow = (y - 1) * w
            val nextRow = (y + 1) * w
            for (x in 1 until w - 1) {
                val gx = -luma[prevRow + x - 1] + luma[prevRow + x + 1] -
                    2f * luma[row + x - 1] + 2f * luma[row + x + 1] -
                    luma[nextRow + x - 1] + luma[nextRow + x + 1]

                val gy = -luma[prevRow + x - 1] - 2f * luma[prevRow + x] - luma[prevRow + x + 1] +
                    luma[nextRow + x - 1] + 2f * luma[nextRow + x] + luma[nextRow + x + 1]

                val g = abs(gx) + abs(gy)
                mag[row + x] = g
                sum += g
                sumSq += g * g
                count++
            }
        }

        val mean = if (count > 0) (sum / count).toFloat() else 0f
        val variance = if (count > 0) max(0.0, (sumSq / count) - mean * mean).toFloat() else 0f
        val stdDev = sqrt(variance)
        val threshold = (mean + 0.8f * stdDev).coerceIn(38f, 155f)

        return EdgeMap(width = w, height = h, magnitudes = mag, threshold = threshold)
    }

    fun extractEdgeField(edgeMap: EdgeMap, maxPoints: Int = 1800): EdgeField {
        val w = edgeMap.width
        val h = edgeMap.height
        val mag = edgeMap.magnitudes
        val thresh = edgeMap.threshold

        val candidates = ArrayList<Float>(1024)
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                if (mag[row + x] >= thresh) {
                    candidates.add(x.toFloat() / w)
                    candidates.add(y.toFloat() / h)
                }
            }
        }

        val pointCount = candidates.size / 2
        if (pointCount <= maxPoints) {
            return EdgeField(w, h, candidates.toFloatArray())
        }

        val stride = (pointCount.toFloat() / maxPoints).coerceAtLeast(1f)
        val sampled = FloatArray(maxPoints * 2)
        var outIdx = 0
        var idx = 0f
        while (outIdx < sampled.size && idx.toInt() < pointCount) {
            val srcIdx = idx.toInt() * 2
            sampled[outIdx++] = candidates[srcIdx]
            sampled[outIdx++] = candidates[srcIdx + 1]
            idx += stride
        }
        return EdgeField(w, h, sampled)
    }

    fun refineAndExtractContour(
        edgeMap: EdgeMap,
        boundsInView: RectF,
        viewWidth: Float,
        viewHeight: Float,
        enableRefinement: Boolean = true
    ): BoundaryAnalysisResult {
        if (viewWidth <= 1f || viewHeight <= 1f || boundsInView.width() <= 4f || boundsInView.height() <= 4f) {
            return BoundaryAnalysisResult(boundsInView, emptyList(), 0)
        }

        val w = edgeMap.width
        val h = edgeMap.height
        val mag = edgeMap.magnitudes
        val thresh = edgeMap.threshold

        val x0 = ((boundsInView.left / viewWidth) * w).roundToInt().coerceIn(1, w - 2)
        val x1 = ((boundsInView.right / viewWidth) * w).roundToInt().coerceIn(x0 + 1, w - 1)
        val y0 = ((boundsInView.top / viewHeight) * h).roundToInt().coerceIn(1, h - 2)
        val y1 = ((boundsInView.bottom / viewHeight) * h).roundToInt().coerceIn(y0 + 1, h - 1)

        val boxW = (x1 - x0).coerceAtLeast(2)
        val boxH = (y1 - y0).coerceAtLeast(2)

        // 1. Tighten loose margins inward onto strong edge rows/cols (capped to max 16% trim per side)
        var tightX0 = x0
        var tightX1 = x1
        var tightY0 = y0
        var tightY1 = y1

        var totalEdgeEnergy = 0f
        var strongEdgePixels = 0
        val totalPixels = boxW * boxH

        val colEnergy = FloatArray(boxW)
        val rowEnergy = FloatArray(boxH)

        for (y in y0 until y1) {
            val rowOffset = y * w
            for (x in x0 until x1) {
                val e = mag[rowOffset + x]
                totalEdgeEnergy += e
                if (e >= thresh * 0.75f) {
                    strongEdgePixels++
                }
                colEnergy[x - x0] += e
                rowEnergy[y - y0] += e
            }
        }

        if (enableRefinement && boxW >= 8 && boxH >= 8) {
            val colThresh = thresh * boxH * 0.18f
            val rowThresh = thresh * boxW * 0.18f
            val maxTrimX = (boxW * 0.16f).toInt()
            val maxTrimY = (boxH * 0.16f).toInt()

            var lTrim = 0
            while (lTrim < maxTrimX && colEnergy[lTrim] < colThresh) lTrim++
            var rTrim = 0
            while (rTrim < maxTrimX && colEnergy[boxW - 1 - rTrim] < colThresh) rTrim++
            var tTrim = 0
            while (tTrim < maxTrimY && rowEnergy[tTrim] < rowThresh) tTrim++
            var bTrim = 0
            while (bTrim < maxTrimY && rowEnergy[boxH - 1 - bTrim] < rowThresh) bTrim++

            if (boxW - lTrim - rTrim >= 4) {
                tightX0 += lTrim
                tightX1 -= rTrim
            }
            if (boxH - tTrim - bTrim >= 4) {
                tightY0 += tTrim
                tightY1 -= bTrim
            }
        }

        val refinedBounds = RectF(
            (tightX0.toFloat() / w) * viewWidth,
            (tightY0.toFloat() / h) * viewHeight,
            (tightX1.toFloat() / w) * viewWidth,
            (tightY1.toFloat() / h) * viewHeight
        )

        // 2. Radial 16-sector boundary silhouette extraction from center
        val sectors = 16
        val cx = (tightX0 + tightX1) * 0.5f
        val cy = (tightY0 + tightY1) * 0.5f
        val rx = max(2f, (tightX1 - tightX0) * 0.5f)
        val ry = max(2f, (tightY1 - tightY0) * 0.5f)

        val sectorRadii = FloatArray(sectors) { 0.88f }
        for (s in 0 until sectors) {
            val angle = (2.0 * Math.PI * s / sectors)
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()

            var bestFraction = 0.88f
            // Scan from outer boundary inward to catch the outermost crisp edge of the object
            for (step in 10 downTo 4) {
                val frac = step / 10f
                val px = (cx + cosA * rx * frac).roundToInt().coerceIn(1, w - 2)
                val py = (cy + sinA * ry * frac).roundToInt().coerceIn(1, h - 2)
                if (mag[py * w + px] >= thresh * 0.7f) {
                    bestFraction = frac
                    break
                }
            }
            sectorRadii[s] = bestFraction
        }

        // Smooth circular contour radii
        val contour = ArrayList<PointF>(sectors)
        val viewCx = refinedBounds.centerX()
        val viewCy = refinedBounds.centerY()
        val viewRx = refinedBounds.width() * 0.5f
        val viewRy = refinedBounds.height() * 0.5f

        for (s in 0 until sectors) {
            val prev = sectorRadii[(s - 1 + sectors) % sectors]
            val curr = sectorRadii[s]
            val next = sectorRadii[(s + 1) % sectors]
            val smoothFrac = prev * 0.25f + curr * 0.5f + next * 0.25f

            val angle = (2.0 * Math.PI * s / sectors)
            val vx = viewCx + cos(angle).toFloat() * viewRx * smoothFrac
            val vy = viewCy + sin(angle).toFloat() * viewRy * smoothFrac
            contour.add(PointF(vx, vy))
        }

        val edgeDensity = if (totalPixels > 0) strongEdgePixels.toFloat() / totalPixels else 0f
        val clarity = ((edgeDensity * 280f) + (totalEdgeEnergy / max(1, totalPixels) / 2.2f))
            .roundToInt()
            .coerceIn(18, 99)

        return BoundaryAnalysisResult(
            refinedBounds = refinedBounds,
            contourPoints = contour,
            edgeClarityPercent = clarity
        )
    }
}
