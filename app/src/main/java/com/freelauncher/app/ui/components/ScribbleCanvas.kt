package com.freelauncher.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
            drawSmoothPencilStroke(
                points = points,
                baseColor = strokeColor,
                baseWidthPx = baseWidthPx,
                config = tunerConfig
            )
        }
    }
}

/**
 * Draws a single continuous smooth Bezier path per stroke so there are zero
 * beaded dots, overlapping caps, or dashed artifacts while ML Kit keeps full raw points.
 */
private fun DrawScope.drawSmoothPencilStroke(
    points: List<ScribblePoint>,
    baseColor: Color,
    baseWidthPx: Float,
    config: ScribbleTunerConfig
) {
    if (points.size < 2) return
    val effectiveColor = baseColor.copy(alpha = (baseColor.alpha * config.opacity).coerceIn(0.15f, 1f))
    val path = createSmoothPath(points)

    when (config.brushType) {
        ScribbleBrushType.WATERCOLOR_GLOW -> {
            drawPath(
                path = path,
                color = effectiveColor.copy(alpha = (0.16f + config.glowIntensity * 0.22f).coerceAtMost(0.55f)),
                style = Stroke(width = baseWidthPx * 2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = effectiveColor.copy(alpha = (0.36f + config.glowIntensity * 0.28f).coerceAtMost(0.82f)),
                style = Stroke(width = baseWidthPx * 1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.88f * config.opacity),
                style = Stroke(width = baseWidthPx * 0.72f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        ScribbleBrushType.MARKER_CHISEL -> {
            if (config.glowIntensity > 0.05f) {
                drawPath(
                    path = path,
                    color = effectiveColor.copy(alpha = effectiveColor.alpha * config.glowIntensity * 0.32f),
                    style = Stroke(width = baseWidthPx * 2.1f, cap = StrokeCap.Square, join = StrokeJoin.Round)
                )
            }
            drawPath(
                path = path,
                color = effectiveColor,
                style = Stroke(width = baseWidthPx * 1.3f, cap = StrokeCap.Square, join = StrokeJoin.Round)
            )
        }

        ScribbleBrushType.GRAPHITE_PENCIL -> {
            drawPath(
                path = path,
                color = effectiveColor.copy(alpha = effectiveColor.alpha * 0.28f),
                style = Stroke(width = baseWidthPx * 1.55f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = effectiveColor.copy(alpha = effectiveColor.alpha * 0.88f),
                style = Stroke(width = baseWidthPx * 0.92f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        ScribbleBrushType.MONOLINE,
        ScribbleBrushType.FOUNTAIN_PEN -> {
            if (config.glowIntensity > 0.05f) {
                drawPath(
                    path = path,
                    color = effectiveColor.copy(alpha = effectiveColor.alpha * config.glowIntensity * 0.38f),
                    style = Stroke(width = baseWidthPx * 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            drawPath(
                path = path,
                color = effectiveColor,
                style = Stroke(width = baseWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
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
    for (i in 1 until points.size) {
        val p = points[i]
        lastX += (p.x - lastX) * alpha
        lastY += (p.y - lastY) * alpha
        result.add(p.copy(x = lastX, y = lastY))
    }
    return result
}

private fun createSmoothPath(points: List<ScribblePoint>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    if (points.size == 1) return path
    if (points.size == 2) {
        path.lineTo(points[1].x, points[1].y)
        return path
    }
    for (i in 1 until points.size - 1) {
        val prev = points[i]
        val next = points[i + 1]
        val midX = (prev.x + next.x) / 2f
        val midY = (prev.y + next.y) / 2f
        path.quadraticTo(prev.x, prev.y, midX, midY)
    }
    val last = points.last()
    path.lineTo(last.x, last.y)
    return path
}
