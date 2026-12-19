package com.eyeoftheworld.app.vision

import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF

enum class HudMode(val titleAr: String, val subtitleAr: String) {
    NEON_HUD("HUD النيون", "كشف فوري وتتبع ذكي"),
    CONTOUR_SCAN("كشف الحدود", "رسم الحواف والمحيط الهندسي"),
    TACTICAL_RADAR("الرادار التكتيكي", "تتبع مكاني وموجهات حركة"),
    OCR_TEXT("قراءة النصوص", "استخراج النصوص من المشهد")
}

data class EdgeField(
    val width: Int,
    val height: Int,
    /** Normalized [0f..1f] coordinate pairs: x0, y0, x1, y1, ... */
    val normalizedPoints: FloatArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EdgeField) return false
        return width == other.width && height == other.height && normalizedPoints.contentEquals(other.normalizedPoints)
    }

    override fun hashCode(): Int {
        var result = width
        result = 31 * result + height
        result = 31 * result + normalizedPoints.contentHashCode()
        return result
    }
}

data class TrackedObjectUi(
    val id: Int,
    val labelAr: String,
    val labelEn: String,
    val categoryKey: String,
    val confidence: Float,
    val smoothedBounds: RectF,
    val refinedBounds: RectF,
    val contourPoints: List<PointF>,
    val velocityX: Float,
    val velocityY: Float,
    val dwellFrames: Int,
    val edgeClarityPercent: Int
)

data class SceneTag(
    val labelAr: String,
    val labelEn: String,
    val confidence: Float
)

data class DetectedTextBlock(
    val text: String,
    val bounds: RectF
)

data class VisionSettings(
    val confidenceThreshold: Float = 0.35f,
    val edgeRefinementEnabled: Boolean = true,
    val showContours: Boolean = true,
    val showVelocityVectors: Boolean = true,
    val showGrid: Boolean = true,
    val showMiniRadar: Boolean = true,
    val voiceAnnouncements: Boolean = false
)

data class ScanLogEntry(
    val id: Long,
    val timestampMs: Long,
    val objectCount: Int,
    val topLabels: List<String>,
    val summaryText: String,
    val isAiAnalyzed: Boolean,
    val thumbnail: Bitmap? = null
)
