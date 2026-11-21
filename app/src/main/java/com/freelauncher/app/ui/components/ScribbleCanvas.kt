package com.freelauncher.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.freelauncher.app.ui.util.ScribbleBrushType
import com.freelauncher.app.ui.util.ScribblePoint
import com.freelauncher.app.ui.util.ScribbleStroke
import com.freelauncher.app.ui.util.ScribbleTunerConfig
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun ScribbleCanvas(
    strokes: List<ScribbleStroke>,
    currentStroke: ScribbleStroke?,
    modifier: Modifier = Modifier,
    strokeColor: Color = MaterialTheme.colorScheme.primary,
    strokeWidth: Dp = 5.dp,
    tunerConfig: ScribbleTunerConfig = ScribbleTunerConfig(baseSizeDp = strokeWidth.value)
) {
    val allStrokes = if (currentStroke != null) strokes + currentStroke else strokes

    Canvas(modifier = modifier.fillMaxSize()) {
        val baseWidthPx = tunerConfig.baseSizeDp.dp.toPx()

        for (stroke in allStrokes) {
            val rawPoints = stroke.points
            if (rawPoints.size < 2) continue

            val points = streamlinePoints(rawPoints, tunerConfig.streamlineSmoothing)
            drawApplePencilStroke(
                points = points,
                baseColor = strokeColor,
                baseWidthPx = baseWidthPx,
                config = tunerConfig
            )
        }
    }
}

private fun DrawScope.drawApplePencilStroke(
    points: List<ScribblePoint>,
    baseColor: Color,
    baseWidthPx: Float,
    config: ScribbleTunerConfig
) {
    if (points.size < 2) return
    val effectiveColor = baseColor.copy(alpha = (baseColor.alpha * config.opacity).coerceIn(0.1f, 1f))

    when (config.brushType) {
        ScribbleBrushType.MONOLINE -> {
            val path = createSmoothPath(points)
            if (config.glowIntensity > 0.05f) {
                drawPath(
                    path = path,
                    color = effectiveColor.copy(alpha = effectiveColor.alpha * config.glowIntensity * 0.45f),
                    style = Stroke(width = baseWidthPx * 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            drawPath(
                path = path,
                color = effectiveColor,
                style = Stroke(width = baseWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        ScribbleBrushType.WATERCOLOR_GLOW -> {
            val path = createSmoothPath(points)
            // Outer liquid bloom
            drawPath(
                path = path,
                color = effectiveColor.copy(alpha = (0.18f + config.glowIntensity * 0.25f).coerceAtMost(0.6f)),
                style = Stroke(width = baseWidthPx * 3.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // Mid aura
            drawPath(
                path = path,
                color = effectiveColor.copy(alpha = (0.38f + config.glowIntensity * 0.3f).coerceAtMost(0.85f)),
                style = Stroke(width = baseWidthPx * 1.75f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // Bright core
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.88f * config.opacity),
                style = Stroke(width = baseWidthPx * 0.72f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        ScribbleBrushType.GRAPHITE_PENCIL -> {
            val path = createSmoothPath(points)
            // Soft graphite grain underlay
            drawPath(
                path = path,
                color = effectiveColor.copy(alpha = effectiveColor.alpha * 0.35f),
                style = Stroke(
                    width = baseWidthPx * 1.45f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(baseWidthPx * 0.9f, baseWidthPx * 0.35f), 0f)
                )
            )
            // Main textured core with pressure/taper segments
            drawVariableWidthSegments(
                points = points,
                color = effectiveColor.copy(alpha = effectiveColor.alpha * 0.85f),
                baseWidthPx = baseWidthPx,
                taperStrength = config.taperStrength * 0.65f,
                fadeOutTail = config.fadeOutTail,
                isChisel = false
            )
        }

        ScribbleBrushType.MARKER_CHISEL -> {
            if (config.glowIntensity > 0.05f) {
                val path = createSmoothPath(points)
                drawPath(
                    path = path,
                    color = effectiveColor.copy(alpha = effectiveColor.alpha * config.glowIntensity * 0.35f),
                    style = Stroke(width = baseWidthPx * 2.1f, cap = StrokeCap.Square, join = StrokeJoin.Bevel)
                )
            }
            drawVariableWidthSegments(
                points = points,
                color = effectiveColor,
                baseWidthPx = baseWidthPx * 1.35f,
                taperStrength = config.taperStrength * 0.5f,
                fadeOutTail = config.fadeOutTail,
                isChisel = true
            )
        }

        ScribbleBrushType.FOUNTAIN_PEN -> {
            if (config.glowIntensity > 0.05f) {
                val path = createSmoothPath(points)
                drawPath(
                    path = path,
                    color = effectiveColor.copy(alpha = effectiveColor.alpha * config.glowIntensity * 0.38f),
                    style = Stroke(width = baseWidthPx * 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            drawVariableWidthSegments(
                points = points,
                color = effectiveColor,
                baseWidthPx = baseWidthPx,
                taperStrength = config.taperStrength,
                fadeOutTail = config.fadeOutTail,
                isChisel = false
            )
        }
    }
}

private fun DrawScope.drawVariableWidthSegments(
    points: List<ScribblePoint>,
    color: Color,
    baseWidthPx: Float,
    taperStrength: Float,
    fadeOutTail: Boolean,
    isChisel: Boolean
) {
    val total = points.size
    var prevMid = Offset(points.first().x, points.first().y)

    for (i in 1 until total) {
        val p0 = points[i - 1]
        val p1 = points[i]
        val currentMid = if (i < total - 1) {
            Offset((p0.x + p1.x) / 2f, (p0.y + p1.y) / 2f)
        } else {
            Offset(p1.x, p1.y)
        }

        val dx = p1.x - p0.x
        val dy = p1.y - p0.y
        val dist = hypot(dx, dy)
        val dt = (p1.timestamp - p0.timestamp).coerceAtLeast(1L)
        val velocity = (dist / dt).coerceIn(0f, 3.5f) // px/ms

        // Progress along stroke (0.0 at start, 1.0 at tip)
        val progress = i.toFloat() / (total - 1).coerceAtLeast(1)

        // Start & end calligraphic tip taper
        val edgeFactor = when {
            progress < 0.15f -> (progress / 0.15f).coerceIn(0.25f, 1f)
            progress > 0.82f -> ((1f - progress) / 0.18f).coerceIn(0.2f, 1f)
            else -> 1f
        }
        val taperEnvelope = 1f - taperStrength * (1f - edgeFactor)

        // Apple Pencil velocity & pressure modulation (faster -> thinner, higher pressure -> thicker)
        val velocityFactor = 1f - (velocity / 3.5f) * (0.45f * taperStrength)
        val pressureFactor = (0.75f + (p1.pressure.coerceIn(0.2f, 1.2f) * 0.4f))

        // Chisel marker directional thickness based on stroke angle (calligraphic 45-deg nib)
        val chiselFactor = if (isChisel) {
            val angle = atan2(dy, dx)
            val nibAngle = (Math.PI / 4).toFloat()
            0.45f + 0.75f * abs(sin(angle - nibAngle))
        } else 1f

        val segmentWidth = (baseWidthPx * taperEnvelope * velocityFactor * pressureFactor * chiselFactor)
            .coerceIn(1.5f, baseWidthPx * 2.4f)

        val alphaFactor = if (fadeOutTail) {
            (0.35f + 0.65f * progress).coerceIn(0.25f, 1f)
        } else 1f

        val segPath = Path().apply {
            moveTo(prevMid.x, prevMid.y)
            quadraticTo(p0.x, p0.y, currentMid.x, currentMid.y)
        }

        drawPath(
            path = segPath,
            color = color.copy(alpha = (color.alpha * alphaFactor).coerceIn(0.05f, 1f)),
            style = Stroke(
                width = segmentWidth,
                cap = if (isChisel) StrokeCap.Square else StrokeCap.Round,
                join = if (isChisel) StrokeJoin.Bevel else StrokeJoin.Round
            )
        )
        prevMid = currentMid
    }
}

/**
 * Applies Apple Pencil style Exponential Moving Average (Streamline) stabilization to raw touch points.
 */
private fun streamlinePoints(points: List<ScribblePoint>, smoothing: Float): List<ScribblePoint> {
    if (points.size <= 2 || smoothing <= 0.05f) return points
    val alpha = (1f - smoothing.coerceIn(0f, 0.92f) * 0.75f).coerceIn(0.18f, 0.95f)
    val result = ArrayList<ScribblePoint>(points.size)
    var lastX = points.first().x
    var lastY = points.first().y
    result.add(points.first())

    for (i in 1 until points.size - 1) {
        val pt = points[i]
        lastX += alpha * (pt.x - lastX)
        lastY += alpha * (pt.y - lastY)
        result.add(pt.copy(x = lastX, y = lastY))
    }
    result.add(points.last())
    return result
}

/**
 * Creates a smooth quadratic Bezier curve path through points.
 */
private fun createSmoothPath(points: List<ScribblePoint>): Path {
    val path = Path()
    if (points.isEmpty()) return path

    val first = points.first()
    path.moveTo(first.x, first.y)

    if (points.size == 2) {
        path.lineTo(points[1].x, points[1].y)
        return path
    }

    for (i in 1 until points.size - 1) {
        val p1 = points[i]
        val p2 = points[i + 1]
        val midX = (p1.x + p2.x) / 2f
        val midY = (p1.y + p2.y) / 2f
        path.quadraticTo(p1.x, p1.y, midX, midY)
    }

    val last = points.last()
    path.lineTo(last.x, last.y)
    return path
}
