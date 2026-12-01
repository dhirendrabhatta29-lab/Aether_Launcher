package com.freelauncher.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.freelauncher.app.ui.util.ScribbleAnimationStyle
import com.freelauncher.app.ui.util.ScribbleBrushType
import com.freelauncher.app.ui.util.ScribbleColorMode
import com.freelauncher.app.ui.util.ScribblePoint
import com.freelauncher.app.ui.util.ScribbleStroke
import com.freelauncher.app.ui.util.ScribbleTunerConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private data class DissolvingStroke(
    val stroke: ScribbleStroke,
    val startNanos: Long
)

@Composable
fun ScribbleCanvas(
    strokes: List<ScribbleStroke>,
    currentStroke: ScribbleStroke?,
    modifier: Modifier = Modifier,
    strokeColor: Color = MaterialTheme.colorScheme.primary,
    strokeWidth: Dp = 5.dp,
    tunerConfig: ScribbleTunerConfig = ScribbleTunerConfig(baseSizeDp = strokeWidth.value),
    isRecognizing: Boolean = false
) {
    val allStrokes = remember(strokes, currentStroke) {
        if (currentStroke != null) strokes + currentStroke else strokes
    }

    var previousActiveStrokes by remember { mutableStateOf<List<ScribbleStroke>>(emptyList()) }
    var dissolvingStrokes by remember { mutableStateOf<List<DissolvingStroke>>(emptyList()) }
    var frameNanos by remember { mutableLongStateOf(0L) }

    val dissolveDurationNs = remember(tunerConfig.animationStyle) {
        if (tunerConfig.animationStyle == ScribbleAnimationStyle.MINIMAL_SNAP) 0L else 360_000_000L
    }

    LaunchedEffect(allStrokes, dissolveDurationNs) {
        val currentIds = allStrokes.mapTo(HashSet()) { it.id }
        val cleared = previousActiveStrokes.filter { it.id !in currentIds && it.points.size >= 2 }
        if (cleared.isNotEmpty() && dissolveDurationNs > 0L) {
            val now = System.nanoTime()
            dissolvingStrokes = (dissolvingStrokes + cleared.map { DissolvingStroke(it, now) }).takeLast(8)
        } else if (dissolveDurationNs == 0L && dissolvingStrokes.isNotEmpty()) {
            dissolvingStrokes = emptyList()
        }
        previousActiveStrokes = allStrokes
    }

    val needsAnimLoop = currentStroke != null || dissolvingStrokes.isNotEmpty() || isRecognizing
    LaunchedEffect(needsAnimLoop, dissolveDurationNs) {
        if (!needsAnimLoop) {
            frameNanos = 0L
            return@LaunchedEffect
        }
        while (true) {
            withFrameNanos { now ->
                frameNanos = now
                if (dissolvingStrokes.isNotEmpty()) {
                    val sysNow = System.nanoTime()
                    val remaining = dissolvingStrokes.filter { (sysNow - it.startNanos) < dissolveDurationNs }
                    if (remaining.size != dissolvingStrokes.size) {
                        dissolvingStrokes = remaining
                    }
                }
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val baseWidthPx = tunerConfig.baseSizeDp.dp.toPx()
        val animTimeSec = (frameNanos / 1_000_000_000f)
        val palette = resolvePaletteColors(tunerConfig.colorMode, strokeColor)

        for (stroke in allStrokes) {
            val rawPoints = stroke.points
            if (rawPoints.size < 2) continue
            val points = streamlinePoints(rawPoints, tunerConfig.streamlineSmoothing)
            drawStyledStroke(
                points = points,
                palette = palette,
                baseWidthPx = baseWidthPx,
                config = tunerConfig,
                animTimeSec = animTimeSec,
                fadeProgress = 0f,
                isRecognizing = isRecognizing,
                isCurrentLiveStroke = currentStroke?.id == stroke.id
            )
        }

        if (dissolvingStrokes.isNotEmpty() && dissolveDurationNs > 0L) {
            val sysNow = System.nanoTime()
            for (dissolving in dissolvingStrokes) {
                val p = ((sysNow - dissolving.startNanos).toFloat() / dissolveDurationNs.toFloat()).coerceIn(0f, 1f)
                if (p >= 1f || dissolving.stroke.points.size < 2) continue
                val points = streamlinePoints(dissolving.stroke.points, tunerConfig.streamlineSmoothing)
                drawDissolveOverlay(
                    points = points,
                    palette = palette,
                    baseWidthPx = baseWidthPx,
                    config = tunerConfig,
                    animTimeSec = animTimeSec,
                    progress = p
                )
            }
        }
    }
}

private fun resolvePaletteColors(mode: ScribbleColorMode, themePrimary: Color): List<Color> {
    return when (mode) {
        ScribbleColorMode.THEME_PRIMARY -> listOf(themePrimary)
        ScribbleColorMode.PURE_WHITE -> listOf(Color.White)
        ScribbleColorMode.AURORA_GRADIENT -> listOf(Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFFE879F9))
        ScribbleColorMode.SOLAR_GOLD -> listOf(Color(0xFFFDE047), Color(0xFFFB923C), Color(0xFFF43F5E))
        ScribbleColorMode.MINT_CYBER -> listOf(Color(0xFF34D399), Color(0xFF22D3EE), Color(0xFF60A5FA))
    }
}

private fun DrawScope.drawDissolveOverlay(
    points: List<ScribblePoint>,
    palette: List<Color>,
    baseWidthPx: Float,
    config: ScribbleTunerConfig,
    animTimeSec: Float,
    progress: Float
) {
    val remainingAlpha = (1f - progress).coerceIn(0f, 1f)
    val baseColor = palette.first()

    when (config.animationStyle) {
        ScribbleAnimationStyle.RIPPLE_DISSOLVE -> {
            drawStyledStroke(
                points = points,
                palette = palette,
                baseWidthPx = baseWidthPx,
                config = config.copy(opacity = config.opacity * remainingAlpha * 0.7f),
                animTimeSec = animTimeSec,
                fadeProgress = progress,
                isRecognizing = false,
                isCurrentLiveStroke = false
            )
            val cx = points.map { it.x }.average().toFloat()
            val cy = points.map { it.y }.average().toFloat()
            val radius = (24f + progress * 115f) * density
            drawCircle(
                color = baseColor.copy(alpha = 0.42f * remainingAlpha),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = (3.5f - progress * 2f).coerceAtLeast(1f) * density)
            )
            if (progress > 0.2f) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.28f * remainingAlpha),
                    radius = radius * 0.68f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.6f * density)
                )
            }
        }

        ScribbleAnimationStyle.INK_BLOOM -> {
            drawStyledStroke(
                points = points,
                palette = palette,
                baseWidthPx = baseWidthPx * (1f + progress * 0.9f),
                config = config.copy(opacity = config.opacity * remainingAlpha * 0.6f),
                animTimeSec = animTimeSec,
                fadeProgress = progress,
                isRecognizing = false,
                isCurrentLiveStroke = false
            )
            val step = max(1, points.size / 6)
            for (i in points.indices step step) {
                val p = points[i]
                drawCircle(
                    color = palette[i % palette.size].copy(alpha = 0.24f * remainingAlpha),
                    radius = baseWidthPx * (1.2f + progress * 2.8f),
                    center = Offset(p.x, p.y)
                )
            }
        }

        ScribbleAnimationStyle.COMET_SPARK,
        ScribbleAnimationStyle.ELECTRIC_PULSE,
        ScribbleAnimationStyle.AURORA_RIBBON,
        ScribbleAnimationStyle.SMOOTH_FADE -> {
            drawStyledStroke(
                points = points,
                palette = palette,
                baseWidthPx = baseWidthPx,
                config = config.copy(opacity = config.opacity * remainingAlpha),
                animTimeSec = animTimeSec,
                fadeProgress = progress,
                isRecognizing = false,
                isCurrentLiveStroke = false
            )
        }

        ScribbleAnimationStyle.STARBURST_POP -> {
            drawStyledStroke(
                points = points,
                palette = palette,
                baseWidthPx = baseWidthPx * (1f - progress * 0.45f),
                config = config.copy(opacity = config.opacity * remainingAlpha * 0.75f),
                animTimeSec = animTimeSec,
                fadeProgress = progress,
                isRecognizing = false,
                isCurrentLiveStroke = false
            )
            val tip = points.last()
            val rays = 8
            for (r in 0 until rays) {
                val angle = (r.toFloat() / rays) * (2f * PI.toFloat())
                val radius = (12f + progress * 64f) * density
                val rayPos = Offset(tip.x + cos(angle) * radius, tip.y + sin(angle) * radius)
                drawCircle(
                    color = palette[r % palette.size].copy(alpha = 0.8f * remainingAlpha),
                    radius = (3.5f * (1f - progress * 0.6f)) * density,
                    center = rayPos
                )
            }
        }

        ScribbleAnimationStyle.WAVE_ECHO -> {
            drawStyledStroke(
                points = points,
                palette = palette,
                baseWidthPx = baseWidthPx,
                config = config.copy(opacity = config.opacity * remainingAlpha * 0.5f),
                animTimeSec = animTimeSec,
                fadeProgress = progress,
                isRecognizing = false,
                isCurrentLiveStroke = false
            )
            val cx = points.map { it.x }.average().toFloat()
            val cy = points.map { it.y }.average().toFloat()
            for (ring in 0..2) {
                val pRing = (progress + ring * 0.16f).coerceIn(0f, 1f)
                val ringAlpha = ((1f - pRing) * remainingAlpha * 0.5f).coerceIn(0f, 1f)
                drawCircle(
                    color = baseColor.copy(alpha = ringAlpha),
                    radius = (18f + pRing * 125f) * density,
                    center = Offset(cx, cy),
                    style = Stroke(width = (2.2f * (1f - pRing * 0.5f)) * density)
                )
            }
        }

        ScribbleAnimationStyle.MINIMAL_SNAP -> Unit
    }
}

private fun DrawScope.drawStyledStroke(
    points: List<ScribblePoint>,
    palette: List<Color>,
    baseWidthPx: Float,
    config: ScribbleTunerConfig,
    animTimeSec: Float,
    fadeProgress: Float,
    isRecognizing: Boolean,
    isCurrentLiveStroke: Boolean
) {
    if (points.size < 2) return
    val baseColor = palette.first()
    val alphaMul = config.opacity.coerceIn(0.12f, 1f)
    val effectiveColor = baseColor.copy(alpha = (baseColor.alpha * alphaMul).coerceIn(0.1f, 1f))
    val path = createSmoothPath(points)
    val strokeBrush = createStrokeBrush(points, palette, alphaMul, config.fadeOutTail)

    when (config.brushType) {
        ScribbleBrushType.FOUNTAIN_PEN -> {
            if (config.glowIntensity > 0.05f) {
                drawPath(
                    path = path,
                    brush = strokeBrush,
                    alpha = config.glowIntensity * 0.34f,
                    style = Stroke(width = baseWidthPx * 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            // Variable-width velocity + tip tapered segments
            val count = points.size
            for (i in 1 until count) {
                val p0 = points[i - 1]
                val p1 = points[i]
                val t = i.toFloat() / (count - 1).coerceAtLeast(1)
                val segDist = hypot(p1.x - p0.x, p1.y - p0.y)
                val dt = (p1.timestamp - p0.timestamp).coerceAtLeast(1L)
                val speed = (segDist / dt).coerceIn(0f, 3.5f)
                val endTaper = sin(t * PI).toFloat().coerceIn(0.28f, 1.0f)
                val speedFactor = (1.12f - (speed / 3.5f) * 0.48f * config.taperStrength).coerceIn(0.45f, 1.2f)
                val tipFactor = (1f - config.taperStrength * 0.45f) + (endTaper * config.taperStrength * 0.55f)
                val segWidth = (baseWidthPx * speedFactor * tipFactor).coerceIn(baseWidthPx * 0.35f, baseWidthPx * 1.45f)
                val segColor = samplePaletteColor(palette, t).copy(
                    alpha = alphaMul * if (config.fadeOutTail) (0.35f + 0.65f * t) else 1f
                )
                drawLine(
                    color = segColor,
                    start = Offset(p0.x, p0.y),
                    end = Offset(p1.x, p1.y),
                    strokeWidth = segWidth,
                    cap = StrokeCap.Round
                )
            }
        }

        ScribbleBrushType.WATERCOLOR_GLOW -> {
            drawPath(
                path = path,
                brush = strokeBrush,
                alpha = (0.16f + config.glowIntensity * 0.22f).coerceAtMost(0.55f),
                style = Stroke(width = baseWidthPx * 2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                brush = strokeBrush,
                alpha = (0.36f + config.glowIntensity * 0.28f).coerceAtMost(0.82f),
                style = Stroke(width = baseWidthPx * 1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.88f * alphaMul),
                style = Stroke(width = baseWidthPx * 0.72f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        ScribbleBrushType.LASER_SABER -> {
            val pulse = 0.88f + 0.14f * sin(animTimeSec * 14f)
            drawPath(
                path = path,
                brush = strokeBrush,
                alpha = (0.28f + config.glowIntensity * 0.28f) * pulse,
                style = Stroke(width = baseWidthPx * 3.1f * pulse, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                brush = strokeBrush,
                alpha = 0.78f * alphaMul,
                style = Stroke(width = baseWidthPx * 1.45f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.96f * alphaMul),
                style = Stroke(width = baseWidthPx * 0.56f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        ScribbleBrushType.RAINBOW_PRISM -> {
            val prismColors = listOf(
                Color(0xFFFF4D6D),
                Color(0xFFFFB703),
                Color(0xFF06D6A0),
                Color(0xFF38BDF8),
                Color(0xFFA855F7)
            )
            val bounds = computeBounds(points)
            val prismBrush = Brush.linearGradient(
                colors = prismColors,
                start = Offset(bounds[0], bounds[1]),
                end = Offset(max(bounds[2], bounds[0] + 10f), max(bounds[3], bounds[1] + 10f))
            )
            drawPath(
                path = path,
                brush = prismBrush,
                alpha = (0.22f + config.glowIntensity * 0.22f),
                style = Stroke(width = baseWidthPx * 2.3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                brush = prismBrush,
                alpha = alphaMul,
                style = Stroke(width = baseWidthPx * 1.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        ScribbleBrushType.STARDUST_TRAIL -> {
            drawPath(
                path = path,
                brush = strokeBrush,
                alpha = 0.24f + config.glowIntensity * 0.24f,
                style = Stroke(width = baseWidthPx * 2.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                brush = strokeBrush,
                alpha = 0.9f * alphaMul,
                style = Stroke(width = baseWidthPx * 0.85f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val stride = max(2, points.size / 16)
            for (i in points.indices step stride) {
                val p = points[i]
                val seed = (i * 37) % 13
                val twinkle = 0.45f + 0.55f * abs(sin(animTimeSec * 6f + i * 0.9f))
                val driftX = cos(i * 2.3f) * (8f + seed * 1.4f)
                val driftY = sin(i * 1.7f) * (8f + seed * 1.4f)
                val spPos = Offset(p.x + driftX, p.y + driftY)
                val spRadius = (baseWidthPx * 0.36f * twinkle).coerceAtLeast(1.5f)
                val spColor = if (i % 2 == 0) Color.White else samplePaletteColor(palette, i.toFloat() / points.size)
                drawCircle(
                    color = spColor.copy(alpha = 0.85f * twinkle * alphaMul),
                    radius = spRadius,
                    center = spPos
                )
            }
        }

        ScribbleBrushType.MARKER_CHISEL -> {
            if (config.glowIntensity > 0.05f) {
                drawPath(
                    path = path,
                    brush = strokeBrush,
                    alpha = config.glowIntensity * 0.32f,
                    style = Stroke(width = baseWidthPx * 2.1f, cap = StrokeCap.Square, join = StrokeJoin.Round)
                )
            }
            drawPath(
                path = path,
                brush = strokeBrush,
                alpha = alphaMul,
                style = Stroke(width = baseWidthPx * 1.3f, cap = StrokeCap.Square, join = StrokeJoin.Round)
            )
        }

        ScribbleBrushType.GRAPHITE_PENCIL -> {
            drawPath(
                path = path,
                brush = strokeBrush,
                alpha = alphaMul * 0.28f,
                style = Stroke(width = baseWidthPx * 1.55f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = effectiveColor.copy(alpha = alphaMul * 0.88f),
                style = Stroke(width = baseWidthPx * 0.92f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        ScribbleBrushType.MONOLINE -> {
            if (config.glowIntensity > 0.05f) {
                drawPath(
                    path = path,
                    brush = strokeBrush,
                    alpha = config.glowIntensity * 0.38f,
                    style = Stroke(width = baseWidthPx * 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            drawPath(
                path = path,
                brush = strokeBrush,
                alpha = alphaMul,
                style = Stroke(width = baseWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        ScribbleBrushType.CALLIGRAPHY_RIBBON -> {
            if (config.glowIntensity > 0.05f) {
                drawPath(
                    path = path,
                    brush = strokeBrush,
                    alpha = config.glowIntensity * 0.25f,
                    style = Stroke(width = baseWidthPx * 2.1f, cap = StrokeCap.Butt, join = StrokeJoin.Miter)
                )
            }
            val count = points.size
            for (i in 1 until count) {
                val p0 = points[i - 1]
                val p1 = points[i]
                val t = i.toFloat() / (count - 1).coerceAtLeast(1)
                val dx = abs(p1.x - p0.x)
                val dy = abs(p1.y - p0.y)
                val angleBias = (dx / (dx + dy + 0.01f)).coerceIn(0.25f, 1.0f)
                val ribbonW = baseWidthPx * (0.55f + 0.95f * angleBias)
                val segCol = samplePaletteColor(palette, t).copy(
                    alpha = alphaMul * if (config.fadeOutTail) (0.35f + 0.65f * t) else 1f
                )
                drawLine(
                    color = segCol,
                    start = Offset(p0.x, p0.y),
                    end = Offset(p1.x, p1.y),
                    strokeWidth = ribbonW,
                    cap = StrokeCap.Square
                )
            }
        }

        ScribbleBrushType.CHALK_PASTEL -> {
            drawPath(
                path = path,
                brush = strokeBrush,
                alpha = alphaMul * 0.26f,
                style = Stroke(width = baseWidthPx * 1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val step = max(1, points.size / 42)
            for (i in points.indices step step) {
                val p = points[i]
                val jitterX = (((i * 19) % 7) - 3) * (baseWidthPx * 0.14f)
                val jitterY = (((i * 31) % 7) - 3) * (baseWidthPx * 0.14f)
                drawCircle(
                    color = samplePaletteColor(palette, i.toFloat() / points.size).copy(alpha = 0.72f * alphaMul),
                    radius = baseWidthPx * 0.46f,
                    center = Offset(p.x + jitterX, p.y + jitterY)
                )
            }
        }

        ScribbleBrushType.ELECTRIC_FILAMENT -> {
            val pulse = 0.85f + 0.18f * sin(animTimeSec * 18f)
            drawPath(
                path = path,
                brush = strokeBrush,
                alpha = (0.32f + config.glowIntensity * 0.3f) * pulse,
                style = Stroke(width = baseWidthPx * 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.94f * alphaMul),
                style = Stroke(width = baseWidthPx * 0.58f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val nodeStep = max(3, points.size / 8)
            for (i in points.indices step nodeStep) {
                val p = points[i]
                drawCircle(
                    color = Color.White.copy(alpha = 0.7f * alphaMul),
                    radius = (baseWidthPx * 0.38f * pulse).coerceAtLeast(1.5f),
                    center = Offset(p.x, p.y)
                )
            }
        }
    }

    if (config.animationStyle == ScribbleAnimationStyle.AURORA_RIBBON && (isRecognizing || isCurrentLiveStroke) && points.size >= 4) {
        val phase = (animTimeSec * 1.4f) % 1f
        val centerIdx = (phase * (points.size - 1)).toInt().coerceIn(0, points.size - 1)
        val pEnd = points[centerIdx]
        val bandStart = points[max(0, centerIdx - 5)]
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF38BDF8), Color(0xFFA855F7), Color(0xFF34D399)),
                start = Offset(bandStart.x, bandStart.y),
                end = Offset(pEnd.x, pEnd.y)
            ),
            start = Offset(bandStart.x, bandStart.y),
            end = Offset(pEnd.x, pEnd.y),
            strokeWidth = baseWidthPx * 1.6f,
            cap = StrokeCap.Round
        )
    }

    // Gesture Animation overlays (Electric Pulse / Comet & Sparks)
    if (config.animationStyle == ScribbleAnimationStyle.ELECTRIC_PULSE && (isRecognizing || isCurrentLiveStroke) && points.size >= 4) {
        val phase = (animTimeSec * 1.9f) % 1f
        val pulseIdx = (phase * (points.size - 1)).toInt().coerceIn(1, points.size - 1)
        val pStart = points[max(0, pulseIdx - 3)]
        val pEnd = points[pulseIdx]
        drawLine(
            color = Color.White.copy(alpha = 0.92f * alphaMul),
            start = Offset(pStart.x, pStart.y),
            end = Offset(pEnd.x, pEnd.y),
            strokeWidth = baseWidthPx * 1.45f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = baseColor.copy(alpha = 0.45f * alphaMul),
            radius = baseWidthPx * 2.1f,
            center = Offset(pEnd.x, pEnd.y)
        )
    }

    if (config.animationStyle == ScribbleAnimationStyle.COMET_SPARK && isCurrentLiveStroke && points.isNotEmpty() && fadeProgress == 0f) {
        val tip = points.last()
        drawCircle(
            color = baseColor.copy(alpha = 0.38f),
            radius = baseWidthPx * 2.2f,
            center = Offset(tip.x, tip.y)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.92f),
            radius = baseWidthPx * 0.82f,
            center = Offset(tip.x, tip.y)
        )
        val recentStart = max(0, points.size - 8)
        for (idx in recentStart until points.size - 1) {
            val pt = points[idx]
            val sparkR = ((idx - recentStart + 1) / 8f) * baseWidthPx * 0.48f
            val angle = idx * 1.9f + animTimeSec * 4f
            drawCircle(
                color = Color.White.copy(alpha = 0.65f),
                radius = sparkR.coerceAtLeast(1.2f),
                center = Offset(pt.x + cos(angle) * baseWidthPx * 0.9f, pt.y + sin(angle) * baseWidthPx * 0.9f)
            )
        }
    }
}

private fun createStrokeBrush(
    points: List<ScribblePoint>,
    palette: List<Color>,
    alphaMul: Float,
    fadeOutTail: Boolean
): Brush {
    val first = points.first()
    val last = points.last()
    val colors = when {
        palette.size >= 2 -> palette.mapIndexed { idx, col ->
            val tailAlpha = if (fadeOutTail && idx == 0) alphaMul * 0.45f else alphaMul
            col.copy(alpha = tailAlpha)
        }
        fadeOutTail -> listOf(
            palette[0].copy(alpha = alphaMul * 0.36f),
            palette[0].copy(alpha = alphaMul)
        )
        else -> listOf(
            palette[0].copy(alpha = alphaMul),
            palette[0].copy(alpha = alphaMul)
        )
    }
    val endX = if (abs(last.x - first.x) < 2f && abs(last.y - first.y) < 2f) first.x + 8f else last.x
    return Brush.linearGradient(
        colors = colors,
        start = Offset(first.x, first.y),
        end = Offset(endX, last.y)
    )
}

private fun samplePaletteColor(palette: List<Color>, t: Float): Color {
    if (palette.size == 1) return palette[0]
    val scaled = t.coerceIn(0f, 1f) * (palette.size - 1)
    val idx = scaled.toInt().coerceIn(0, palette.size - 2)
    val frac = scaled - idx
    val a = palette[idx]
    val b = palette[idx + 1]
    return Color(
        red = a.red + (b.red - a.red) * frac,
        green = a.green + (b.green - a.green) * frac,
        blue = a.blue + (b.blue - a.blue) * frac,
        alpha = a.alpha + (b.alpha - a.alpha) * frac
    )
}

private fun computeBounds(points: List<ScribblePoint>): FloatArray {
    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    points.forEach { p ->
        minX = min(minX, p.x)
        minY = min(minY, p.y)
        maxX = max(maxX, p.x)
        maxY = max(maxY, p.y)
    }
    return floatArrayOf(minX, minY, maxX, maxY)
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
