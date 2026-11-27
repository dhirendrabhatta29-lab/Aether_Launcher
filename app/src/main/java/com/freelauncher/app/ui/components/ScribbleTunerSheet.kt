package com.freelauncher.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.freelauncher.app.ui.util.ScribbleBrushType
import com.freelauncher.app.ui.util.ScribblePoint
import com.freelauncher.app.ui.util.ScribbleStroke
import com.freelauncher.app.ui.util.ScribbleTunerConfig
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun ScribbleTunerSheet(
    config: ScribbleTunerConfig,
    scribbleSpeedMs: Int,
    onConfigChanged: (ScribbleTunerConfig) -> Unit,
    onScribbleSpeedChanged: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    // Generate a default calligraphic S-wave preview stroke if user hasn't drawn on the pad yet
    var previewStrokes by remember {
        mutableStateOf(
            listOf(
                ScribbleStroke(
                    points = (0..28).map { idx ->
                        val t = idx / 28f
                        ScribblePoint(
                            x = 70f + t * 540f,
                            y = 135f + sin(t * Math.PI * 2.1).toFloat() * 55f,
                            timestamp = idx * 14L,
                            pressure = 0.4f + sin(t * Math.PI).toFloat() * 0.55f
                        )
                    }
                )
            )
        )
    }
    var activeStroke by remember { mutableStateOf<ScribbleStroke?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Draw,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column {
                            Text(
                                text = "Apple Pencil Scribble Tuner",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Brush strokes, pressure taper, streamline & magic swipe filter",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Scribble Tuner",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Interactive Apple Pencil Test Pad
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                            RoundedCornerShape(22.dp)
                        )
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    val pts = mutableListOf(
                                        ScribblePoint(
                                            x = down.position.x,
                                            y = down.position.y,
                                            pressure = down.pressure.coerceIn(0.2f, 1.4f)
                                        )
                                    )
                                    activeStroke = ScribbleStroke(pts.toList())
                                    val pid = down.id
                                    while (true) {
                                        val ev = awaitPointerEvent(pass = PointerEventPass.Initial)
                                        val ch = ev.changes.find { it.id == pid } ?: break
                                        if (ch.pressed) {
                                            val last = pts.last()
                                            if (hypot(ch.position.x - last.x, ch.position.y - last.y) > 3f) {
                                                ch.consume()
                                                pts.add(
                                                    ScribblePoint(
                                                        x = ch.position.x,
                                                        y = ch.position.y,
                                                        pressure = ch.pressure.coerceIn(0.2f, 1.4f)
                                                    )
                                                )
                                                activeStroke = ScribbleStroke(pts.toList())
                                            }
                                        } else {
                                            break
                                        }
                                    }
                                    if (pts.size > 1) {
                                        previewStrokes = (previewStrokes + ScribbleStroke(pts.toList())).takeLast(4)
                                    }
                                    activeStroke = null
                                }
                            }
                        }
                        .testTag("scribble_tuner_test_pad"),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ScribbleCanvas(
                            strokes = previewStrokes,
                            currentStroke = activeStroke,
                            strokeColor = MaterialTheme.colorScheme.primary,
                            strokeWidth = config.baseSizeDp.dp,
                            tunerConfig = config
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopStart)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "LIVE SCRIBBLE PAD • DRAW HERE TO TEST",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                            )
                            TextButton(
                                onClick = { previewStrokes = emptyList() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(26.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Clear Pad", fontSize = 11.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    // 1. Brush Type Selector
                    item(key = "brush_types") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Brush,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "APPLE PENCIL BRUSH ENGINE",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.2.sp
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(ScribbleBrushType.entries, key = { it.id }) { brush ->
                                        val selected = config.brushType == brush
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onConfigChanged(config.copy(brushType = brush)) },
                                            label = {
                                                Text(
                                                    text = brush.displayName,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            leadingIcon = if (selected) {
                                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = config.brushType.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }

                    // 2. Magic Swipe Filter (Item 4: Suppress ugly lines when just swiping)
                    item(key = "smart_swipe_filter") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onConfigChanged(config.copy(smartSwipeFilter = !config.smartSwipeFilter))
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Magic Swipe Filter (Suppress Swipe Lines)",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Intelligently detects fast navigation swipes and suppresses ink trails so swiping never draws ugly accidental lines",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Switch(
                                    checked = config.smartSwipeFilter,
                                    onCheckedChange = {
                                        onConfigChanged(config.copy(smartSwipeFilter = it))
                                    }
                                )
                            }
                        }
                    }

                    // 3. Stroke Size, Streamline, Taper, Glow Sliders
                    item(key = "stroke_parameters") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Brush Size
                                TunerSliderRow(
                                    title = "Brush Tip Size",
                                    valueText = "${String.format(java.util.Locale.US, "%.1f", config.baseSizeDp)} dp",
                                    subtitle = "Base thickness of the ink stroke",
                                    value = config.baseSizeDp,
                                    valueRange = 2.0f..14.0f,
                                    onValueChange = { onConfigChanged(config.copy(baseSizeDp = it)) }
                                )

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                                // Streamline Stabilization
                                TunerSliderRow(
                                    title = "Apple Pencil Streamline",
                                    valueText = "${(config.streamlineSmoothing * 100).toInt()}%",
                                    subtitle = "Motion stabilization for effortless calligraphic curves",
                                    value = config.streamlineSmoothing,
                                    valueRange = 0f..0.95f,
                                    onValueChange = { onConfigChanged(config.copy(streamlineSmoothing = it)) }
                                )

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                                // Velocity & Tip Taper
                                TunerSliderRow(
                                    title = "Dynamic Velocity & Tip Taper",
                                    valueText = "${(config.taperStrength * 100).toInt()}%",
                                    subtitle = "Thins stroke naturally during fast movement and sharpens tips",
                                    value = config.taperStrength,
                                    valueRange = 0f..1f,
                                    onValueChange = { onConfigChanged(config.copy(taperStrength = it)) }
                                )

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                                // Liquid Bloom / Glow Intensity
                                TunerSliderRow(
                                    title = "Ink Aura & Liquid Glow",
                                    valueText = "${(config.glowIntensity * 100).toInt()}%",
                                    subtitle = "Soft outer halo around strokes",
                                    value = config.glowIntensity,
                                    valueRange = 0f..1f,
                                    onValueChange = { onConfigChanged(config.copy(glowIntensity = it)) }
                                )

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                                // Recognition Delay / Multi-stroke Timeout
                                TunerSliderRow(
                                    title = "Multi-Stroke Recognition Window",
                                    valueText = "$scribbleSpeedMs ms",
                                    subtitle = "Time window to finish multi-stroke letters like X, H, T, K",
                                    value = scribbleSpeedMs.toFloat().coerceIn(200f, 900f),
                                    valueRange = 200f..900f,
                                    onValueChange = { onScribbleSpeedChanged(it.toInt()) }
                                )

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                                // Comet Tail Fade toggle
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onConfigChanged(config.copy(fadeOutTail = !config.fadeOutTail))
                                        },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Comet Tail Ink Fade",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium)
                                        )
                                        Text(
                                            text = "Gradually tapers opacity along the tail of the stroke",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Switch(
                                        checked = config.fadeOutTail,
                                        onCheckedChange = { onConfigChanged(config.copy(fadeOutTail = it)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TunerSliderRow(
    title: String,
    valueText: String,
    subtitle: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange
        )
    }
}
