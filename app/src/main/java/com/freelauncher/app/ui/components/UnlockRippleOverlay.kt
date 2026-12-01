package com.freelauncher.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot

/**
 * Pixel-inspired lockscreen-to-homescreen luminous radial ripple originating at the ultrasonic
 * fingerprint sensor location (calibrated by default for Samsung Galaxy S23 at bottom ~83% Y).
 */
@Composable
fun UnlockRippleOverlay(
    triggerCount: Int,
    enabled: Boolean,
    sensorYFraction: Float = 0.83f,
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    val progress = remember { Animatable(0f) }
    var isPlaying by remember { mutableStateOf(false) }
    var lastHandledTrigger by remember { mutableIntStateOf(triggerCount) }

    LaunchedEffect(triggerCount) {
        if (!enabled || triggerCount <= 0 || triggerCount <= lastHandledTrigger) {
            lastHandledTrigger = triggerCount
            return@LaunchedEffect
        }
        lastHandledTrigger = triggerCount
        isPlaying = true
        progress.snapTo(0f)
        try {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = 980,
                    easing = CubicBezierEasing(0.12f, 0.82f, 0.24f, 1.0f)
                )
            )
        } finally {
            isPlaying = false
        }
    }

    if (!isPlaying) return

    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Canvas(modifier = modifier.fillMaxSize()) {
        val p = progress.value.coerceIn(0f, 1f)
        val origin = Offset(size.width * 0.5f, size.height * sensorYFraction.coerceIn(0.65f, 0.95f))
        val maxRadius = hypot(size.width * 0.6f, origin.y) * 1.08f
        val fade = (1f - p).coerceIn(0f, 1f)

        // Inner soft radial flash bloom right over the fingerprint sensor
        val bloomR = (42.dp.toPx() + maxRadius * 0.55f * p).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.38f * fade * fade),
                    primary.copy(alpha = 0.34f * fade),
                    tertiary.copy(alpha = 0.20f * fade),
                    Color.Transparent
                ),
                center = origin,
                radius = bloomR
            ),
            radius = bloomR,
            center = origin
        )

        // Primary Pixel expanding wavefront
        val wave1R = (28.dp.toPx() + maxRadius * p).coerceAtLeast(1f)
        val wave1Thickness = (56.dp.toPx() * (1f - p * 0.45f)).coerceAtLeast(4f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    primary.copy(alpha = 0.44f * fade),
                    Color.White.copy(alpha = 0.30f * fade),
                    Color.Transparent
                ),
                center = origin,
                radius = wave1R
            ),
            radius = wave1R,
            center = origin,
            style = Stroke(width = wave1Thickness)
        )

        // Trailing secondary crisp chromatic ring
        if (p > 0.08f) {
            val p2 = ((p - 0.08f) / 0.92f).coerceIn(0f, 1f)
            val wave2R = (20.dp.toPx() + maxRadius * 0.88f * p2).coerceAtLeast(1f)
            val fade2 = (1f - p2).coerceIn(0f, 1f)
            drawCircle(
                color = tertiary.copy(alpha = 0.38f * fade2),
                radius = wave2R,
                center = origin,
                style = Stroke(width = (18.dp.toPx() * fade2).coerceAtLeast(2f))
            )
        }

        // A third broad, low-contrast halo gives the unlock bloom a more layered glassy finish.
        if (p > 0.18f) {
            val p3 = ((p - 0.18f) / 0.82f).coerceIn(0f, 1f)
            drawCircle(
                color = primary.copy(alpha = 0.13f * (1f - p3)),
                radius = 12.dp.toPx() + maxRadius * 1.08f * p3,
                center = origin,
                style = Stroke(width = (30.dp.toPx() * (1f - p3)).coerceAtLeast(1f))
            )
        }
    }
}

/**
 * Interactive miniature live preview used inside Settings -> Motion & Transitions so users can
 * calibrate the fingerprint origin height and preview the unlock ripple immediately.
 */
@Composable
fun UnlockRippleMiniPreview(
    sensorYFraction: Float,
    replayKey: Int,
    onTapPreview: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var localReplay by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(replayKey, localReplay, sensorYFraction) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.tween(
                durationMillis = 680,
                easing = CubicBezierEasing(0.12f, 0.82f, 0.24f, 1.0f)
            )
        )
    }

    val primary = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    val tertiary = MaterialTheme.colorScheme.tertiary
    val clampedY = sensorYFraction.coerceIn(0.65f, 0.95f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(surface.copy(alpha = 0.55f))
            .border(1.dp, primary.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .clickable {
                localReplay++
                onTapPreview()
            }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Miniature S23 screen frame
        Box(
            modifier = Modifier
                .size(width = 58.dp, height = 96.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0E1117))
                .border(1.2.dp, primary.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = progress.value
                val origin = Offset(size.width * 0.5f, size.height * clampedY)
                val maxR = hypot(size.width, origin.y) * 1.05f
                val fade = (1f - p).coerceIn(0f, 1f)
                val r1 = (6.dp.toPx() + maxR * p).coerceAtLeast(1f)
                drawCircle(
                    color = primary.copy(alpha = 0.36f * fade),
                    radius = r1,
                    center = origin,
                    style = Stroke(width = (10.dp.toPx() * (1f - p * 0.5f)).coerceAtLeast(1.5f))
                )
                drawCircle(
                    color = tertiary.copy(alpha = 0.25f * fade),
                    radius = (r1 * 0.72f).coerceAtLeast(1f),
                    center = origin,
                    style = Stroke(width = 3.dp.toPx())
                )
                drawCircle(
                    color = primary.copy(alpha = 0.75f),
                    radius = 5.dp.toPx(),
                    center = origin,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
                Text(
                    text = "Galaxy S23 Unlock Ripple",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Radiates from ${(clampedY * 100).toInt()}% height on lockscreen unlock • Tap to replay",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                fontSize = 11.sp
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = primary.copy(alpha = 0.14f)
            ) {
                Text(
                    text = "Tap to Test Ripple",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
