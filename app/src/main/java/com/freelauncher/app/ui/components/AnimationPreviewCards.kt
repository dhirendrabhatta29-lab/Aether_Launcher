package com.freelauncher.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Live interactive miniature stage demonstrating the active transition parameters
 * (Samsung Continuous Canvas vs discrete page transitions, curve, slide, fade, scale).
 */
@Composable
fun TransitionMasterPreviewCard(
    enableSamsungPagerCanvas: Boolean,
    preset: String,
    slideEnabled: Boolean,
    slideDurationMs: Int,
    slideDistanceFraction: Float,
    fadeEnabled: Boolean,
    fadeDurationMs: Int,
    scaleEnabled: Boolean,
    scaleFactor: Float,
    useSpringPhysics: Boolean,
    springDamping: Float,
    springStiffness: Float,
    replayTrigger: Int = 0,
    modifier: Modifier = Modifier
) {
    var localReplayTrigger by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(0f) }

    val easing = remember(preset) {
        when (preset) {
            "metro_smooth" -> CubicBezierEasing(0.10f, 0.90f, 0.20f, 1.0f)
            "silky_quart" -> CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
            "linear_glide" -> LinearOutSlowInEasing
            "minimal_fade" -> CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
            else -> CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f)
        }
    }

    LaunchedEffect(
        replayTrigger,
        localReplayTrigger,
        enableSamsungPagerCanvas,
        preset,
        slideEnabled,
        slideDurationMs,
        fadeDurationMs,
        useSpringPhysics,
        springDamping,
        springStiffness
    ) {
        while (true) {
            progress.snapTo(0f)
            delay(320L)
            if (useSpringPhysics) {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = springDamping, stiffness = springStiffness)
                )
            } else {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = slideDurationMs.coerceIn(150, 900), easing = easing)
                )
            }
            delay(650L)
            if (useSpringPhysics) {
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = springDamping, stiffness = springStiffness)
                )
            } else {
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = slideDurationMs.coerceIn(150, 900), easing = easing)
                )
            }
            delay(450L)
        }
    }

    val p = progress.value
    val primary = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    val surfaceVar = MaterialTheme.colorScheme.surfaceVariant

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = surfaceVar.copy(alpha = 0.45f),
        border = androidx.compose.foundation.BorderStroke(1.dp, primary.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable { localReplayTrigger++ }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (enableSamsungPagerCanvas) "LIVE PREVIEW • SAMSUNG CANVAS" else "LIVE PREVIEW • ${preset.uppercase()}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                        color = primary
                    )
                    Text(
                        text = if (enableSamsungPagerCanvas) "Continuous horizontal sheet dragged 1:1" else "Tap anywhere on stage to replay transition",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = "Replay", tint = primary, modifier = Modifier.size(16.dp))
                }
            }

            // Miniature viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(surface.copy(alpha = 0.85f))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
            ) {
                if (enableSamsungPagerCanvas) {
                    // Continuous 3-page canvas gliding as one connected sheet
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val widthPx = with(androidx.compose.ui.platform.LocalDensity.current) { maxWidth.toPx() }
                        Row(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(maxWidth * 2)
                                .graphicsLayer {
                                    translationX = -p * widthPx
                                }
                        ) {
                            MiniPageMock(title = "HOME", subtitle = "Clock & Quick Apps", accent = primary, modifier = Modifier.weight(1f))
                            MiniPageMock(title = "FEEDS", subtitle = "Side Section", accent = MaterialTheme.colorScheme.tertiary, modifier = Modifier.weight(1f))
                        }
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val widthPx = with(androidx.compose.ui.platform.LocalDensity.current) { maxWidth.toPx() }
                        val distPx = widthPx * slideDistanceFraction.coerceIn(0.15f, 1.0f)
                        val isMetro = preset == "metro_smooth"
                        val outSlide = if (slideEnabled) -p * distPx * (if (isMetro) 0.65f else 1f) else 0f
                        val inSlide = if (slideEnabled) (1f - p) * distPx else 0f
                        val fadeRatio = (fadeDurationMs.toFloat() / slideDurationMs.coerceAtLeast(1).toFloat()).coerceIn(0.3f, 1.2f)
                        val outAlpha = if (fadeEnabled) (1f - (p / fadeRatio)).coerceIn(0f, 1f) else 1f
                        val inAlpha = if (fadeEnabled) (p / fadeRatio).coerceIn(if (isMetro) 0.2f else 0f, 1f) else 1f
                        val outScale = if (scaleEnabled) 1f - ((1f - scaleFactor) * p) else 1f
                        val inScale = if (scaleEnabled) scaleFactor + ((1f - scaleFactor) * p) else 1f

                        MiniPageMock(
                            title = "HOME",
                            subtitle = "Outgoing",
                            accent = primary,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = outSlide
                                    alpha = outAlpha
                                    scaleX = outScale
                                    scaleY = outScale
                                }
                        )
                        MiniPageMock(
                            title = "PAGE 2",
                            subtitle = "Incoming",
                            accent = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = inSlide
                                    alpha = inAlpha
                                    scaleX = inScale
                                    scaleY = inScale
                                }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPageMock(
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(0.8.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = accent)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.height(10.dp).weight(1f).clip(CircleShape).background(accent.copy(alpha = 0.35f)))
            Box(Modifier.height(10.dp).width(32.dp).clip(CircleShape).background(accent.copy(alpha = 0.22f)))
        }
        Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.secondary)
    }
}

/**
 * Compact 44dp inline visual badge next to individual animation settings showing what each knob controls.
 */
@Composable
fun MiniSettingVisualDemo(
    type: String,
    preset: String = "metro_smooth",
    slideDistanceFraction: Float = 1.0f,
    scaleFactor: Float = 0.96f,
    useSpringPhysics: Boolean = false,
    modifier: Modifier = Modifier
) {
    val loopProgress = remember { Animatable(0f) }
    LaunchedEffect(type, useSpringPhysics, preset) {
        while (true) {
            loopProgress.snapTo(0f)
            if (useSpringPhysics && type == "curve") {
                loopProgress.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 220f))
            } else {
                loopProgress.animateTo(1f, tween(900))
            }
            delay(500L)
        }
    }
    val p = loopProgress.value
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = modifier
            .width(86.dp)
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
            .border(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
            .padding(5.dp),
        contentAlignment = Alignment.Center
    ) {
        when (type) {
            "canvas" -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.graphicsLayer { translationX = (0.5f - p) * 26f }
                ) {
                    repeat(3) { i ->
                        Box(
                            Modifier
                                .width(20.dp)
                                .height(26.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (i == 1) primary.copy(alpha = 0.65f) else secondary.copy(alpha = 0.35f))
                        )
                    }
                }
            }
            "slide" -> {
                val shift = (p - 0.5f) * 34f * slideDistanceFraction.coerceIn(0.15f, 1.0f)
                Box(
                    Modifier
                        .width(34.dp)
                        .height(22.dp)
                        .graphicsLayer { translationX = shift }
                        .clip(RoundedCornerShape(6.dp))
                        .background(primary.copy(alpha = 0.7f))
                )
            }
            "fade" -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(24.dp)
                            .alpha(1f - p)
                            .clip(CircleShape)
                            .background(secondary.copy(alpha = 0.75f))
                    )
                    Box(
                        Modifier
                            .size(24.dp)
                            .alpha(p)
                            .clip(CircleShape)
                            .background(primary.copy(alpha = 0.85f))
                    )
                }
            }
            "scale" -> {
                val sc = scaleFactor + (1f - scaleFactor) * p
                Box(
                    Modifier
                        .width(38.dp)
                        .height(24.dp)
                        .graphicsLayer { scaleX = sc; scaleY = sc }
                        .clip(RoundedCornerShape(6.dp))
                        .background(primary.copy(alpha = 0.75f))
                )
            }
            "uniform_home" -> {
                val s = 0.7f + 0.3f * p
                Box(
                    Modifier
                        .size(24.dp)
                        .graphicsLayer { scaleX = s; scaleY = s; alpha = 0.3f + 0.7f * p }
                        .clip(RoundedCornerShape(6.dp))
                        .background(primary.copy(alpha = 0.8f))
                )
            }
            else -> { // "curve"
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val easing = when (preset) {
                        "metro_smooth" -> CubicBezierEasing(0.10f, 0.90f, 0.20f, 1.0f)
                        "silky_quart" -> CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
                        "linear_glide" -> LinearOutSlowInEasing
                        else -> CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f)
                    }
                    val path = Path()
                    val steps = 20
                    for (i in 0..steps) {
                        val t = i / steps.toFloat()
                        val yFrac = if (useSpringPhysics) {
                            (1f - kotlin.math.exp(-4.5f * t) * kotlin.math.cos(10f * t)).coerceIn(0f, 1.15f)
                        } else {
                            easing.transform(t)
                        }
                        val x = t * size.width
                        val y = size.height - (yFrac.coerceIn(0f, 1f) * size.height * 0.85f) - size.height * 0.08f
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, color = primary, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
                    drawCircle(color = secondary, radius = 3.dp.toPx(), center = Offset(p * size.width, size.height - easing.transform(p) * size.height * 0.85f - size.height * 0.08f))
                }
            }
        }
    }
}
