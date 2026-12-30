package com.freelauncher.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.ui.util.LauncherHaptics
import kotlin.math.abs
import kotlin.math.exp

/**
 * Shared Niagara-style alphabet scrub rail with Gaussian wave bulge and guaranteed non-sticking bubble.
 * Supports optional tap-to-filter ([onTapLetter]) alongside vertical drag scrubbing ([onScrubLetter]).
 */
@Composable
fun BoxScope.NiagaraAlphabetScrubRail(
    letters: List<Char>,
    activeBubble: Char?,
    selectedFilterLetter: Char? = null,
    onScrubLetter: (Char) -> Unit,
    onTapLetter: ((Char) -> Unit)? = null,
    onBubbleChanged: (Char?) -> Unit
) {
    if (letters.isEmpty()) return
    val context = LocalContext.current
    val density = LocalDensity.current
    var railHeightPx by remember { mutableFloatStateOf(1f) }
    var activeTouchY by remember { mutableStateOf<Float?>(null) }

    val latestScrub by rememberUpdatedState(onScrubLetter)
    val latestTap by rememberUpdatedState(onTapLetter)
    val latestBubble by rememberUpdatedState(onBubbleChanged)

    DisposableEffect(Unit) {
        onDispose {
            activeTouchY = null
            latestBubble(null)
        }
    }

    Box(
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .padding(end = 4.dp, top = 20.dp, bottom = 92.dp)
            .width(68.dp)
            .fillMaxHeight()
            .onSizeChanged { railHeightPx = it.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(letters) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (down.position.x < size.width - 38.dp.toPx()) continue
                        down.consume()
                        val pointerId = down.id
                        val startY = down.position.y
                        var isDragging = false
                        var lastLetter: Char? = null

                        fun letterAt(y: Float): Char {
                            val clampedY = y.coerceIn(0f, railHeightPx)
                            val frac = (clampedY / railHeightPx).coerceIn(0f, 0.9999f)
                            return letters[(frac * letters.size).toInt().coerceIn(0, letters.lastIndex)]
                        }

                        val initialCh = letterAt(startY)
                        try {
                            activeTouchY = startY.coerceIn(0f, railHeightPx)
                            if (latestTap == null) {
                                isDragging = true
                                lastLetter = initialCh
                                latestBubble(initialCh)
                                LauncherHaptics.playTick(context)
                                latestScrub(initialCh)
                            } else {
                                latestBubble(initialCh)
                            }

                            while (true) {
                                val ev = awaitPointerEvent()
                                val chg = ev.changes.find { it.id == pointerId } ?: break
                                if (chg.pressed) {
                                    chg.consume()
                                    val cy = chg.position.y.coerceIn(0f, railHeightPx)
                                    activeTouchY = cy
                                    if (!isDragging && abs(chg.position.y - startY) > 10f) {
                                        isDragging = true
                                    }
                                    if (isDragging) {
                                        val ch = letterAt(cy)
                                        if (ch != lastLetter) {
                                            lastLetter = ch
                                            latestBubble(ch)
                                            LauncherHaptics.playTick(context)
                                            latestScrub(ch)
                                        }
                                    }
                                } else {
                                    if (!isDragging && latestTap != null) {
                                        LauncherHaptics.playClick(context)
                                        latestTap?.invoke(initialCh)
                                    }
                                    break
                                }
                            }
                        } finally {
                            activeTouchY = null
                            latestBubble(null)
                        }
                    }
                }
            },
        contentAlignment = Alignment.CenterEnd
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(end = 6.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.End
        ) {
            val touchY = activeTouchY
            val sigma = (railHeightPx / letters.size.coerceAtLeast(1)) * 2.4f
            letters.forEachIndexed { idx, ch ->
                val itemCenterY = ((idx + 0.5f) / letters.size.coerceAtLeast(1)) * railHeightPx
                val bulge = if (touchY != null && sigma > 1f) {
                    val d = itemCenterY - touchY
                    exp(-(d * d) / (2f * sigma * sigma))
                } else 0f

                val springSpec = spring<Float>(dampingRatio = 0.56f, stiffness = 420f)
                val animatedOffsetX by animateFloatAsState(
                    targetValue = -40f * bulge,
                    animationSpec = springSpec,
                    label = "niagara_swing_$ch"
                )
                val animatedScale by animateFloatAsState(
                    targetValue = 1f + 0.85f * bulge,
                    animationSpec = springSpec,
                    label = "niagara_bulge_$ch"
                )
                val isPeak = activeBubble == ch || selectedFilterLetter == ch
                Text(
                    text = ch.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = if (isPeak || bulge > 0.55f) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isPeak || bulge > 0.45f) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onBackground.copy(alpha = (0.54f + 0.46f * bulge).coerceIn(0.45f, 1f))
                    },
                    modifier = Modifier.graphicsLayer {
                        translationX = animatedOffsetX * density.density
                        scaleX = animatedScale
                        scaleY = animatedScale
                    }
                )
            }
        }
    }

    val bubbleScale by animateFloatAsState(
        targetValue = if (activeBubble != null) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 440f),
        label = "niagara_bubble_scale"
    )
    if (activeBubble != null && bubbleScale > 0.05f) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)),
            modifier = Modifier
                .align(Alignment.Center)
                .size(66.dp)
                .graphicsLayer {
                    scaleX = bubbleScale
                    scaleY = bubbleScale
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = activeBubble.toString(),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    }
}
