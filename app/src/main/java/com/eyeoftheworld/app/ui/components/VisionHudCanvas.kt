package com.eyeoftheworld.app.ui.components

import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eyeoftheworld.app.ui.theme.CairoFontFamily
import com.eyeoftheworld.app.ui.theme.CyberEmerald
import com.eyeoftheworld.app.ui.theme.DeepVoid
import com.eyeoftheworld.app.ui.theme.JetBrainsMonoFontFamily
import com.eyeoftheworld.app.ui.theme.NeonCyan
import com.eyeoftheworld.app.ui.theme.SolarAmber
import com.eyeoftheworld.app.ui.theme.categoryAccentColor
import com.eyeoftheworld.app.vision.DetectedTextBlock
import com.eyeoftheworld.app.vision.EdgeField
import com.eyeoftheworld.app.vision.HudMode
import com.eyeoftheworld.app.vision.TrackedObjectUi
import com.eyeoftheworld.app.vision.VisionSettings
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun VisionHudCanvas(
    hudMode: HudMode,
    trackedObjects: List<TrackedObjectUi>,
    textBlocks: List<DetectedTextBlock>,
    edgeField: EdgeField?,
    sourceWidth: Int,
    sourceHeight: Int,
    selectedObjectId: Int?,
    settings: VisionSettings,
    onObjectTapped: (TrackedObjectUi) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val infinite = rememberInfiniteTransition(label = "hud_pulse")
    val scanProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_line"
    )
    val radarSweepDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_sweep"
    )
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bracket_pulse"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(trackedObjects, sourceWidth, sourceHeight) {
                detectTapGestures { tapOffset ->
                    if (trackedObjects.isEmpty() || sourceWidth <= 0 || sourceHeight <= 0) return@detectTapGestures
                    val sx = size.width.toFloat() / sourceWidth
                    val sy = size.height.toFloat() / sourceHeight
                    val hit = trackedObjects.lastOrNull { obj ->
                        val r = obj.refinedBounds
                        tapOffset.x in (r.left * sx - 16f)..(r.right * sx + 16f) &&
                            tapOffset.y in (r.top * sy - 16f)..(r.bottom * sy + 16f)
                    }
                    if (hit != null) {
                        onObjectTapped(hit)
                    }
                }
            }
    ) {
        val sx = size.width / sourceWidth.coerceAtLeast(1)
        val sy = size.height / sourceHeight.coerceAtLeast(1)

        if (settings.showGrid) {
            drawTacticalGrid(scanProgress)
        }

        // 1. Sobel Contour Edge Field in CONTOUR_SCAN mode
        if (hudMode == HudMode.CONTOUR_SCAN && edgeField != null && edgeField.normalizedPoints.size >= 2) {
            val pts = edgeField.normalizedPoints
            val mapped = ArrayList<Offset>(pts.size / 2)
            var i = 0
            while (i + 1 < pts.size) {
                mapped.add(Offset(pts[i] * size.width, pts[i + 1] * size.height))
                i += 2
            }
            drawPoints(
                points = mapped,
                pointMode = PointMode.Points,
                color = NeonCyan.copy(alpha = 0.72f),
                strokeWidth = 3.2f,
                cap = StrokeCap.Round
            )
        }

        // 2. OCR Text Frames
        if (hudMode == HudMode.OCR_TEXT || textBlocks.isNotEmpty()) {
            val alphaBoost = if (hudMode == HudMode.OCR_TEXT) 0.95f else 0.35f
            textBlocks.take(18).forEach { block ->
                val l = block.bounds.left * sx
                val t = block.bounds.top * sy
                val r = block.bounds.right * sx
                val b = block.bounds.bottom * sy
                if (r - l > 6f && b - t > 6f) {
                    drawRoundRect(
                        color = SolarAmber.copy(alpha = 0.16f * alphaBoost),
                        topLeft = Offset(l, t),
                        size = Size(r - l, b - t),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                    drawRoundRect(
                        color = SolarAmber.copy(alpha = alphaBoost),
                        topLeft = Offset(l, t),
                        size = Size(r - l, b - t),
                        cornerRadius = CornerRadius(8f, 8f),
                        style = Stroke(width = 2.2f)
                    )
                    if (hudMode == HudMode.OCR_TEXT) {
                        drawCompactBadge(
                            textMeasurer = textMeasurer,
                            text = block.text.take(26),
                            x = l,
                            y = (t - 26f).coerceAtLeast(8f),
                            accent = SolarAmber
                        )
                    }
                }
            }
        }

        // 3. Tracked Objects + Boundary Contours + Corner Reticles + Velocity Vectors
        trackedObjects.forEach { obj ->
            val accent = categoryAccentColor(obj.categoryKey)
            val isSelected = obj.id == selectedObjectId
            val activeColor = if (isSelected) CyberEmerald else accent

            val box = obj.refinedBounds
            val left = box.left * sx
            val top = box.top * sy
            val right = box.right * sx
            val bottom = box.bottom * sy
            val w = (right - left).coerceAtLeast(12f)
            val h = (bottom - top).coerceAtLeast(12f)

            // Draw smooth radial boundary contour polygon if available
            if (settings.showContours && obj.contourPoints.size >= 6) {
                drawSmoothContourPolygon(
                    points = obj.contourPoints,
                    sx = sx,
                    sy = sy,
                    color = activeColor,
                    isContourMode = hudMode == HudMode.CONTOUR_SCAN,
                    isSelected = isSelected
                )
            }

            // Outer glowing halo + crisp target-lock corner brackets
            drawRoundRect(
                color = activeColor.copy(alpha = if (isSelected) 0.20f else 0.08f),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(14f, 14f)
            )
            drawRoundRect(
                color = activeColor.copy(alpha = 0.28f),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(
                    width = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
            )

            drawCornerBrackets(
                left = left,
                top = top,
                right = right,
                bottom = bottom,
                color = activeColor.copy(alpha = if (isSelected) pulseAlpha else 0.92f),
                strokeWidth = if (isSelected) 6f else 4.2f
            )

            // Center-of-mass reticle
            val cx = (left + right) * 0.5f
            val cy = (top + bottom) * 0.5f
            drawCircle(
                color = activeColor.copy(alpha = 0.7f),
                radius = 5f,
                center = Offset(cx, cy),
                style = Stroke(width = 2f)
            )

            // Velocity motion vector arrow
            if (settings.showVelocityVectors) {
                val speed = hypot(obj.velocityX, obj.velocityY)
                if (speed > 2.2f) {
                    val vx = (obj.velocityX * sx * 4.5f).coerceIn(-120f, 120f)
                    val vy = (obj.velocityY * sy * 4.5f).coerceIn(-120f, 120f)
                    drawVelocityArrow(
                        start = Offset(cx, cy),
                        end = Offset(cx + vx, cy + vy),
                        color = SolarAmber
                    )
                }
            }

            // Label & Boundary Clarity Badge
            val confPct = (obj.confidence * 100f).roundToInt().coerceIn(1, 99)
            val labelText = "#${obj.id} ${obj.labelAr} • ${confPct}% • حدود ${obj.edgeClarityPercent}%"
            drawCompactBadge(
                textMeasurer = textMeasurer,
                text = labelText,
                x = left.coerceIn(12f, (size.width - 260f).coerceAtLeast(12f)),
                y = (top - 36f).coerceAtLeast(16f),
                accent = activeColor
            )
        }

        // 4. Tactical Spatial Radar (full centerpiece in TACTICAL_RADAR mode, or compact corner widget)
        if (hudMode == HudMode.TACTICAL_RADAR) {
            val radarRadius = min(size.width, size.height) * 0.30f
            drawTacticalRadar(
                center = Offset(size.width * 0.5f, size.height * 0.44f),
                radius = radarRadius,
                sweepDeg = radarSweepDeg,
                objects = trackedObjects,
                sourceWidth = sourceWidth,
                sourceHeight = sourceHeight
            )
        } else if (settings.showMiniRadar) {
            val radarRadius = 56.dp.toPx()
            drawTacticalRadar(
                center = Offset(size.width - radarRadius - 18.dp.toPx(), size.height * 0.24f),
                radius = radarRadius,
                sweepDeg = radarSweepDeg,
                objects = trackedObjects,
                sourceWidth = sourceWidth,
                sourceHeight = sourceHeight
            )
        }
    }
}

private fun DrawScope.drawTacticalGrid(scanProgress: Float) {
    val gridColor = NeonCyan.copy(alpha = 0.08f)
    val cols = 6
    val rows = 10
    val stepX = size.width / cols
    val stepY = size.height / rows

    for (c in 1 until cols) {
        drawLine(gridColor, Offset(c * stepX, 0f), Offset(c * stepX, size.height), strokeWidth = 1f)
    }
    for (r in 1 until rows) {
        drawLine(gridColor, Offset(0f, r * stepY), Offset(size.width, r * stepY), strokeWidth = 1f)
    }

    // Center precision crosshair
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val crossLen = 16.dp.toPx()
    drawLine(NeonCyan.copy(alpha = 0.32f), Offset(cx - crossLen, cy), Offset(cx + crossLen, cy), 1.5f)
    drawLine(NeonCyan.copy(alpha = 0.32f), Offset(cx, cy - crossLen), Offset(cx, cy + crossLen), 1.5f)

    // Subtle laser scan line
    val scanY = scanProgress * size.height
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, NeonCyan.copy(alpha = 0.22f), Color.Transparent),
            startY = scanY - 24f,
            endY = scanY + 24f
        ),
        topLeft = Offset(0f, scanY - 24f),
        size = Size(size.width, 48f)
    )
}

private fun DrawScope.drawSmoothContourPolygon(
    points: List<PointF>,
    sx: Float,
    sy: Float,
    color: Color,
    isContourMode: Boolean,
    isSelected: Boolean
) {
    val n = points.size
    if (n < 3) return
    val mapped = points.map { Offset(it.x * sx, it.y * sy) }
    val path = Path()
    val firstMid = Offset(
        (mapped.last().x + mapped.first().x) * 0.5f,
        (mapped.last().y + mapped.first().y) * 0.5f
    )
    path.moveTo(firstMid.x, firstMid.y)
    for (i in mapped.indices) {
        val curr = mapped[i]
        val next = mapped[(i + 1) % n]
        val mid = Offset((curr.x + next.x) * 0.5f, (curr.y + next.y) * 0.5f)
        path.quadraticTo(curr.x, curr.y, mid.x, mid.y)
    }
    path.close()

    drawPath(
        path = path,
        color = color.copy(alpha = if (isContourMode || isSelected) 0.22f else 0.10f)
    )
    drawPath(
        path = path,
        color = color.copy(alpha = if (isContourMode) 0.95f else 0.72f),
        style = Stroke(width = if (isContourMode || isSelected) 4.5f else 3f)
    )
}

private fun DrawScope.drawCornerBrackets(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    color: Color,
    strokeWidth: Float
) {
    val cornerLen = min(right - left, bottom - top).coerceAtLeast(24f) * 0.22f
    val cap = StrokeCap.Round

    // Top-Left
    drawLine(color, Offset(left, top), Offset(left + cornerLen, top), strokeWidth, cap)
    drawLine(color, Offset(left, top), Offset(left, top + cornerLen), strokeWidth, cap)
    // Top-Right
    drawLine(color, Offset(right - cornerLen, top), Offset(right, top), strokeWidth, cap)
    drawLine(color, Offset(right, top), Offset(right, top + cornerLen), strokeWidth, cap)
    // Bottom-Left
    drawLine(color, Offset(left, bottom - cornerLen), Offset(left, bottom), strokeWidth, cap)
    drawLine(color, Offset(left, bottom), Offset(left + cornerLen, bottom), strokeWidth, cap)
    // Bottom-Right
    drawLine(color, Offset(right - cornerLen, bottom), Offset(right, bottom), strokeWidth, cap)
    drawLine(color, Offset(right, bottom - cornerLen), Offset(right, bottom), strokeWidth, cap)
}

private fun DrawScope.drawVelocityArrow(start: Offset, end: Offset, color: Color) {
    drawLine(color, start, end, strokeWidth = 3.5f, cap = StrokeCap.Round)
    val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
    val headLen = 12f
    val a1 = angle + Math.toRadians(150.0)
    val a2 = angle - Math.toRadians(150.0)
    drawLine(
        color,
        end,
        Offset(end.x + (cos(a1) * headLen).toFloat(), end.y + (sin(a1) * headLen).toFloat()),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round
    )
    drawLine(
        color,
        end,
        Offset(end.x + (cos(a2) * headLen).toFloat(), end.y + (sin(a2) * headLen).toFloat()),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawCompactBadge(
    textMeasurer: TextMeasurer,
    text: String,
    x: Float,
    y: Float,
    accent: Color
) {
    val measured = textMeasurer.measure(
        text = text,
        style = TextStyle(
            fontFamily = CairoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            color = Color.White
        )
    )
    val padH = 12f
    val padV = 5f
    val bw = measured.size.width + padH * 2
    val bh = measured.size.height + padV * 2

    drawRoundRect(
        color = DeepVoid.copy(alpha = 0.84f),
        topLeft = Offset(x, y),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(10f, 10f)
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.85f),
        topLeft = Offset(x, y),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = 1.6f)
    )
    drawText(
        textLayoutResult = measured,
        topLeft = Offset(x + padH, y + padV)
    )
}

private fun DrawScope.drawTacticalRadar(
    center: Offset,
    radius: Float,
    sweepDeg: Float,
    objects: List<TrackedObjectUi>,
    sourceWidth: Int,
    sourceHeight: Int
) {
    // Backdrop circle
    drawCircle(
        color = DeepVoid.copy(alpha = 0.72f),
        radius = radius,
        center = center
    )
    // Concentric rings
    listOf(1f, 0.66f, 0.33f).forEach { factor ->
        drawCircle(
            color = NeonCyan.copy(alpha = if (factor == 1f) 0.55f else 0.25f),
            radius = radius * factor,
            center = center,
            style = Stroke(width = if (factor == 1f) 2.2f else 1.2f)
        )
    }
    // Cross axes
    drawLine(NeonCyan.copy(alpha = 0.22f), Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), 1f)
    drawLine(NeonCyan.copy(alpha = 0.22f), Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), 1f)

    // Sweeping radar wedge
    drawArc(
        brush = Brush.sweepGradient(
            colors = listOf(Color.Transparent, CyberEmerald.copy(alpha = 0.36f)),
            center = center
        ),
        startAngle = sweepDeg - 48f,
        sweepAngle = 48f,
        useCenter = true,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2, radius * 2)
    )
    val rad = Math.toRadians(sweepDeg.toDouble())
    drawLine(
        color = CyberEmerald.copy(alpha = 0.85f),
        start = center,
        end = Offset(
            center.x + (cos(rad) * radius).toFloat(),
            center.y + (sin(rad) * radius).toFloat()
        ),
        strokeWidth = 2f
    )

    // Object blips mapped by relative spatial position & proximity
    val sw = sourceWidth.coerceAtLeast(1).toFloat()
    val sh = sourceHeight.coerceAtLeast(1).toFloat()
    objects.forEach { obj ->
        val normX = ((obj.refinedBounds.centerX() / sw) - 0.5f) * 2f
        val normY = ((obj.refinedBounds.centerY() / sh) - 0.5f) * 2f
        val bx = center.x + normX.coerceIn(-0.88f, 0.88f) * radius * 0.88f
        val by = center.y + normY.coerceIn(-0.88f, 0.88f) * radius * 0.88f
        val accent = categoryAccentColor(obj.categoryKey)
        drawCircle(color = accent.copy(alpha = 0.35f), radius = 10f, center = Offset(bx, by))
        drawCircle(color = accent, radius = 4.8f, center = Offset(bx, by))
    }
}
