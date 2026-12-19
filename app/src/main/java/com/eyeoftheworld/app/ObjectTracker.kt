package com.eyeoftheworld.app

import android.graphics.PointF
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min

data class Detection(
    val labelIndex: Int,
    val confidence: Float,
    val bounds: RectF,
    val labelName: String = "",
    val externalId: Int? = null,
    val refinedBounds: RectF = bounds,
    val contour: List<PointF> = emptyList(),
    val edgeClarity: Int = 0
)

data class TrackedDetection(
    val id: Int,
    val labelIndex: Int,
    val confidence: Float,
    val bounds: RectF,
    val labelName: String = "",
    val refinedBounds: RectF = bounds,
    val contour: List<PointF> = emptyList(),
    val velocityX: Float = 0f,
    val velocityY: Float = 0f,
    val dwellFrames: Int = 1,
    val edgeClarity: Int = 0
)

class ObjectTracker(
    private val maxMissedFrames: Int = 5,
    private val minimumIou: Float = 0.25f,
    private val smoothingAlpha: Float = 0.45f
) {
    private data class Track(
        val id: Int,
        val labelIndex: Int,
        var labelName: String,
        var confidence: Float,
        var bounds: RectF,
        var refinedBounds: RectF,
        var contour: List<PointF>,
        var velocityX: Float = 0f,
        var velocityY: Float = 0f,
        var dwellFrames: Int = 1,
        var edgeClarity: Int = 0,
        var externalId: Int? = null,
        var missedFrames: Int = 0
    )

    private val tracks = mutableListOf<Track>()
    private var nextId = 1

    @Synchronized
    fun update(detections: List<Detection>): List<TrackedDetection> {
        tracks.forEach { it.missedFrames++ }

        val candidates = mutableListOf<Triple<Float, Track, Int>>()

        for (track in tracks) {
            detections.forEachIndexed { index, detection ->
                val sameExternal = track.externalId != null && detection.externalId != null &&
                    track.externalId == detection.externalId
                if (!sameExternal && track.labelIndex != detection.labelIndex) return@forEachIndexed

                val overlap = iou(track.bounds, detection.bounds)
                val score = if (sameExternal) max(overlap, minimumIou + 0.35f) else overlap
                if (score >= minimumIou) {
                    candidates.add(Triple(score, track, index))
                }
            }
        }

        candidates.sortByDescending { it.first }

        val matchedTracks = mutableSetOf<Int>()
        val matchedDetections = mutableSetOf<Int>()

        for ((_, track, detectionIndex) in candidates) {
            if (track.id in matchedTracks || detectionIndex in matchedDetections) continue
            val detection = detections[detectionIndex]

            val prevCenterX = track.bounds.centerX()
            val prevCenterY = track.bounds.centerY()
            val nextCenterX = detection.bounds.centerX()
            val nextCenterY = detection.bounds.centerY()

            track.velocityX = track.velocityX * 0.5f + (nextCenterX - prevCenterX) * 0.5f
            track.velocityY = track.velocityY * 0.5f + (nextCenterY - prevCenterY) * 0.5f

            track.bounds = smoothRect(track.bounds, detection.bounds, smoothingAlpha)
            track.refinedBounds = smoothRect(track.refinedBounds, detection.refinedBounds, smoothingAlpha)
            track.contour = detection.contour
            track.confidence = track.confidence * 0.3f + detection.confidence * 0.7f
            if (detection.labelName.isNotBlank()) {
                track.labelName = detection.labelName
            }
            track.edgeClarity = detection.edgeClarity
            track.dwellFrames++
            track.missedFrames = 0

            matchedTracks.add(track.id)
            matchedDetections.add(detectionIndex)
        }

        detections.forEachIndexed { index, detection ->
            if (index !in matchedDetections) {
                tracks.add(
                    Track(
                        id = nextId++,
                        labelIndex = detection.labelIndex,
                        labelName = detection.labelName,
                        confidence = detection.confidence,
                        bounds = RectF(detection.bounds),
                        refinedBounds = RectF(detection.refinedBounds),
                        contour = detection.contour,
                        edgeClarity = detection.edgeClarity,
                        externalId = detection.externalId
                    )
                )
            }
        }

        tracks.removeAll { it.missedFrames > maxMissedFrames }

        return tracks
            .filter { it.missedFrames == 0 }
            .map {
                TrackedDetection(
                    id = it.id,
                    labelIndex = it.labelIndex,
                    confidence = it.confidence,
                    bounds = RectF(it.bounds),
                    labelName = it.labelName,
                    refinedBounds = RectF(it.refinedBounds),
                    contour = it.contour,
                    velocityX = it.velocityX,
                    velocityY = it.velocityY,
                    dwellFrames = it.dwellFrames,
                    edgeClarity = it.edgeClarity
                )
            }
    }

    @Synchronized
    fun reset() {
        tracks.clear()
        nextId = 1
    }

    private fun smoothRect(prev: RectF, next: RectF, alpha: Float): RectF {
        val inv = 1f - alpha
        return RectF(
            prev.left * inv + next.left * alpha,
            prev.top * inv + next.top * alpha,
            prev.right * inv + next.right * alpha,
            prev.bottom * inv + next.bottom * alpha
        )
    }

    private fun iou(a: RectF, b: RectF): Float {
        val intersection = RectF(a)
        if (!intersection.intersect(b)) return 0f

        val intersectionArea =
            max(0f, intersection.width()) *
            max(0f, intersection.height())

        val areaA = max(0f, a.width()) * max(0f, a.height())
        val areaB = max(0f, b.width()) * max(0f, b.height())
        val union = areaA + areaB - intersectionArea

        return if (union > 0f) {
            min(1f, intersectionArea / union)
        } else {
            0f
        }
    }
}
