package com.freelauncher.app.ui.components

import android.appwidget.AppWidgetHostView
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import com.freelauncher.app.ui.theme.DesignElementStyle
import com.freelauncher.app.ui.theme.LiquidGlassPreset
import com.freelauncher.app.ui.theme.LocalAetherSurfaceTokens
import com.freelauncher.app.ui.theme.LocalDesignElementStyle
import com.freelauncher.app.ui.theme.LocalLiquidGlassPreset

/**
 * Optical Liquid Glass / Frosted / Crystal / Smoke / Opaque / M3 / Minimal Flat card surface
 * backed by [LocalAetherSurfaceTokens] and cached gradient brushes for high-FPS scrolling.
 */
data class WidgetM3Palette(
    val container: Color,
    val onContainer: Color,
    val onContainerVariant: Color,
    val accent: Color
)

val LocalWidgetAccentOverride = compositionLocalOf<Color?> { null }
val LocalWidgetM3Palette = compositionLocalOf<WidgetM3Palette?> { null }

fun resolveWidgetM3Palette(key: String, cs: ColorScheme, isDark: Boolean): WidgetM3Palette = when (key) {
    "primary" -> WidgetM3Palette(
        container = cs.primaryContainer,
        onContainer = cs.onPrimaryContainer,
        onContainerVariant = cs.onPrimaryContainer.copy(alpha = 0.76f),
        accent = cs.primary
    )
    "secondary" -> WidgetM3Palette(
        container = cs.secondaryContainer,
        onContainer = cs.onSecondaryContainer,
        onContainerVariant = cs.onSecondaryContainer.copy(alpha = 0.76f),
        accent = cs.secondary
    )
    "tertiary" -> WidgetM3Palette(
        container = cs.tertiaryContainer,
        onContainer = cs.onTertiaryContainer,
        onContainerVariant = cs.onTertiaryContainer.copy(alpha = 0.76f),
        accent = cs.tertiary
    )
    "sage" -> {
        val seed = Color(0xFF4ADE80)
        WidgetM3Palette(
            container = if (isDark) lerp(cs.surfaceContainerHigh, seed, 0.14f) else lerp(cs.surfaceContainerHigh, seed, 0.16f),
            onContainer = if (isDark) Color(0xFFE6F4EA) else Color(0xFF0F2918),
            onContainerVariant = if (isDark) Color(0xFFB7D6C1) else Color(0xFF2D5239),
            accent = if (isDark) Color(0xFF86EFAC) else Color(0xFF15803D)
        )
    }
    "ocean" -> {
        val seed = Color(0xFF38BDF8)
        WidgetM3Palette(
            container = if (isDark) lerp(cs.surfaceContainerHigh, seed, 0.14f) else lerp(cs.surfaceContainerHigh, seed, 0.16f),
            onContainer = if (isDark) Color(0xFFE0F2FE) else Color(0xFF0B2538),
            onContainerVariant = if (isDark) Color(0xFFB0D4EA) else Color(0xFF294E66),
            accent = if (isDark) Color(0xFF7DD3FC) else Color(0xFF0369A1)
        )
    }
    "amber" -> {
        val seed = Color(0xFFFBBF24)
        WidgetM3Palette(
            container = if (isDark) lerp(cs.surfaceContainerHigh, seed, 0.13f) else lerp(cs.surfaceContainerHigh, seed, 0.16f),
            onContainer = if (isDark) Color(0xFFFEF3C7) else Color(0xFF2D1E03),
            onContainerVariant = if (isDark) Color(0xFFE5D29A) else Color(0xFF5C4312),
            accent = if (isDark) Color(0xFFFDE68A) else Color(0xFFB45309)
        )
    }
    "rose" -> {
        val seed = Color(0xFFFB7185)
        WidgetM3Palette(
            container = if (isDark) lerp(cs.surfaceContainerHigh, seed, 0.14f) else lerp(cs.surfaceContainerHigh, seed, 0.15f),
            onContainer = if (isDark) Color(0xFFFFE4E6) else Color(0xFF360B14),
            onContainerVariant = if (isDark) Color(0xFFEBC0C5) else Color(0xFF662934),
            accent = if (isDark) Color(0xFFFDA4AF) else Color(0xFFBE123C)
        )
    }
    else -> {
        if (key.startsWith("#")) {
            val seed = try {
                Color(android.graphics.Color.parseColor(key))
            } catch (_: Exception) {
                cs.primary
            }
            val container = if (isDark) {
                lerp(cs.surfaceContainerHigh, seed, 0.22f)
            } else {
                lerp(cs.surfaceContainerHigh, seed, 0.20f)
            }
            val isLightContainer = container.luminance() > 0.45f
            val onContainer = if (isLightContainer) {
                lerp(Color(0xFF141418), seed, 0.18f)
            } else {
                lerp(Color(0xFFF6F6FA), seed, 0.18f)
            }
            val onContainerVariant = onContainer.copy(alpha = 0.74f)
            val accent = if (isDark) {
                lerp(seed, Color.White, 0.35f)
            } else {
                lerp(seed, Color.Black, 0.28f)
            }
            WidgetM3Palette(
                container = container,
                onContainer = onContainer,
                onContainerVariant = onContainerVariant,
                accent = accent
            )
        } else {
            WidgetM3Palette(
                container = cs.surfaceContainerHigh,
                onContainer = cs.onSurface,
                onContainerVariant = cs.onSurfaceVariant,
                accent = cs.primary
            )
        }
    }
}

@Composable
fun M3WidgetColorWheelDialog(
    initialKey: String,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onApply: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f

    val initialHsv = remember(initialKey) {
        val hsv = FloatArray(3)
        val parsed = if (initialKey.startsWith("#")) {
            try {
                android.graphics.Color.parseColor(initialKey)
            } catch (_: Exception) {
                cs.primary.toArgb()
            }
        } else {
            cs.primary.toArgb()
        }
        android.graphics.Color.colorToHSV(parsed, hsv)
        if (hsv[1] < 0.05f) hsv[1] = 0.65f
        if (hsv[2] < 0.2f) hsv[2] = 0.90f
        hsv
    }

    var hue by remember { mutableFloatStateOf(initialHsv[0].coerceIn(0f, 360f)) }
    var sat by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0f, 1f)) }
    var brightness by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0.15f, 1f)) }

    val selectedColor = remember(hue, sat, brightness) {
        Color.hsv(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), brightness.coerceIn(0.15f, 1f))
    }
    val hexCode = remember(selectedColor) {
        String.format("#%06X", selectedColor.toArgb() and 0xFFFFFF)
    }
    val previewPalette = remember(hexCode, cs, isDark) {
        resolveWidgetM3Palette(hexCode, cs, isDark)
    }

    val hueColors = remember {
        listOf(
            Color.Red,
            Color.Yellow,
            Color.Green,
            Color.Cyan,
            Color.Blue,
            Color.Magenta,
            Color.Red
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tile Color",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = cs.surfaceContainerHighest
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(selectedColor)
                                    .border(0.75.dp, cs.outlineVariant, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = hexCode,
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                color = cs.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Interactive 210dp HSV Color Wheel
                Canvas(
                    modifier = Modifier
                        .size(210.dp)
                        .clip(CircleShape)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val radius = minOf(cx, cy).coerceAtLeast(1f)
                                val dx = offset.x - cx
                                val dy = offset.y - cy
                                val dist = sqrt(dx * dx + dy * dy)
                                val angle = (atan2(dy, dx) * 180f / PI.toFloat()).let {
                                    if (it < 0f) it + 360f else it
                                }
                                hue = angle.coerceIn(0f, 360f)
                                sat = (dist / radius).coerceIn(0f, 1f)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val radius = minOf(cx, cy).coerceAtLeast(1f)
                                val dx = change.position.x - cx
                                val dy = change.position.y - cy
                                val dist = sqrt(dx * dx + dy * dy)
                                val angle = (atan2(dy, dx) * 180f / PI.toFloat()).let {
                                    if (it < 0f) it + 360f else it
                                }
                                hue = angle.coerceIn(0f, 360f)
                                sat = (dist / radius).coerceIn(0f, 1f)
                            }
                        }
                ) {
                    val radius = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        brush = Brush.sweepGradient(hueColors, center = center),
                        radius = radius,
                        center = center
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, Color.Transparent),
                            center = center,
                            radius = radius
                        ),
                        radius = radius,
                        center = center
                    )
                    if (brightness < 0.999f) {
                        drawCircle(
                            color = Color.Black.copy(alpha = (1f - brightness).coerceIn(0f, 0.85f)),
                            radius = radius,
                            center = center
                        )
                    }
                    // Selection thumb
                    val angleRad = hue * PI.toFloat() / 180f
                    val thumbDist = sat * radius
                    val thumbOffset = Offset(
                        x = center.x + cos(angleRad) * thumbDist,
                        y = center.y + sin(angleRad) * thumbDist
                    )
                    drawCircle(
                        color = selectedColor,
                        radius = 10.dp.toPx(),
                        center = thumbOffset
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 10.dp.toPx(),
                        center = thumbOffset,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Brightness / Value slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tone",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.width(42.dp)
                    )
                    Slider(
                        value = brightness,
                        onValueChange = { brightness = it.coerceIn(0.15f, 1f) },
                        valueRange = 0.15f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = previewPalette.accent,
                            activeTrackColor = previewPalette.accent,
                            inactiveTrackColor = cs.surfaceContainerHighest
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Live M3 Tonal Tile Preview
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = previewPalette.container,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "M3 Tonal Tile Preview",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = previewPalette.onContainer
                            )
                            Text(
                                text = "Adaptive container & contrast",
                                style = MaterialTheme.typography.bodySmall,
                                color = previewPalette.onContainerVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = previewPalette.accent
                        ) {
                            Text(
                                text = "Accent",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (previewPalette.accent.luminance() > 0.5f) Color(0xFF141418) else Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = {
                        onReset()
                        onDismiss()
                    }) {
                        Text("Reset", color = cs.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onApply(hexCode)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cs.primary,
                            contentColor = cs.onPrimary
                        )
                    ) {
                        Text("Apply")
                    }
                }
            }
        }
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    forceGlass: Boolean = false,
    presetOverride: LiquidGlassPreset? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable BoxScope.() -> Unit
) {
    val resolvedAccent = LocalWidgetAccentOverride.current ?: accentColor
    val style = if (forceGlass) DesignElementStyle.GLASSMORPHISM else LocalDesignElementStyle.current
    val preset = presetOverride ?: LocalLiquidGlassPreset.current
    val tokens = LocalAetherSurfaceTokens.current
    val useM3Expressive = style == DesignElementStyle.MATERIAL_3 ||
        (style == DesignElementStyle.GLASSMORPHISM && preset == LiquidGlassPreset.M3_EXPRESSIVE)
    val effectiveRadius = when {
        useM3Expressive && cornerRadius >= 20.dp -> 28.dp
        style == DesignElementStyle.MINIMAL_FLAT -> cornerRadius.coerceAtMost(16.dp)
        else -> cornerRadius
    }
    val shape = remember(effectiveRadius) { RoundedCornerShape(effectiveRadius) }

    when {
        useM3Expressive -> {
            val cs = MaterialTheme.colorScheme
            val isDark = cs.background.luminance() < 0.5f
            val hasAccentOverride = LocalWidgetAccentOverride.current != null
            val m3 = LocalWidgetM3Palette.current ?: remember(cs, isDark, resolvedAccent, hasAccentOverride) {
                if (hasAccentOverride) {
                    val container = lerp(cs.surfaceContainerHigh, resolvedAccent, if (isDark) 0.20f else 0.18f)
                    val lightContainer = container.luminance() > 0.45f
                    val onC = if (lightContainer) lerp(Color(0xFF141418), resolvedAccent, 0.18f) else lerp(Color(0xFFF6F6FA), resolvedAccent, 0.18f)
                    WidgetM3Palette(
                        container = container,
                        onContainer = onC,
                        onContainerVariant = onC.copy(alpha = 0.74f),
                        accent = resolvedAccent
                    )
                } else {
                    resolveWidgetM3Palette("", cs, isDark)
                }
            }
            val m3Border = remember(cs, isDark) {
                cs.outlineVariant.copy(alpha = if (isDark) 0.24f else 0.36f)
            }
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(color = m3.container, shape = shape)
                    .border(width = 0.75.dp, color = m3Border, shape = shape)
            ) {
                CompositionLocalProvider(LocalContentColor provides m3.onContainer) {
                    content()
                }
            }
        }

        style == DesignElementStyle.GLASSMORPHISM -> {
            val baseSurface = MaterialTheme.colorScheme.surfaceVariant
            val hasAccentOverride = LocalWidgetAccentOverride.current != null
            val fillBrush = remember(preset, baseSurface, resolvedAccent, tokens, hasAccentOverride) {
                val accentTint = if (hasAccentOverride) {
                    resolvedAccent.copy(alpha = (preset.tintStrength * 0.52f).coerceIn(0.06f, 0.28f))
                } else {
                    tokens.glassAccentTint
                }
                when (preset) {
                    LiquidGlassPreset.OPAQUE -> Brush.verticalGradient(
                        colors = listOf(tokens.glassFillTop, tokens.glassFillBottom)
                    )
                    LiquidGlassPreset.SMOKE -> Brush.linearGradient(
                        colors = listOf(tokens.glassFillTop, tokens.glassFillBottom, accentTint),
                        start = Offset(0f, 0f),
                        end = Offset(850f, 950f)
                    )
                    LiquidGlassPreset.CRYSTAL -> Brush.linearGradient(
                        colors = listOf(
                            tokens.glassFillTop,
                            baseSurface.copy(alpha = 0.16f),
                            accentTint
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(900f, 900f)
                    )
                    else -> Brush.linearGradient(
                        colors = listOf(
                            tokens.glassFillTop,
                            tokens.glassFillBottom,
                            accentTint
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(900f, 900f)
                    )
                }
            }
            val rimBrush = remember(preset, resolvedAccent, tokens, hasAccentOverride) {
                val midRim = if (hasAccentOverride) {
                    resolvedAccent.copy(alpha = (preset.borderAlpha * 0.62f).coerceIn(0.06f, 0.52f))
                } else {
                    tokens.rimMid
                }
                Brush.linearGradient(
                    colors = listOf(
                        tokens.rimStart,
                        midRim,
                        Color.White.copy(alpha = (preset.borderAlpha * 0.16f).coerceIn(0.03f, 0.24f)),
                        tokens.rimEnd
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(800f, 800f)
                )
            }

            Box(
                modifier = modifier
                    .clip(shape)
                    .background(brush = fillBrush, shape = shape)
                    .border(
                        width = if (preset == LiquidGlassPreset.CRYSTAL || preset == LiquidGlassPreset.LIQUID) 1.1.dp else 0.85.dp,
                        brush = rimBrush,
                        shape = shape
                    )
                    .drawWithContent {
                        drawContent()
                        val cr = effectiveRadius.toPx()
                        if (preset.specularIntensity > 0.02f) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        tokens.specularColor.copy(alpha = (preset.specularIntensity * 0.34f).coerceIn(0f, 0.30f)),
                                        Color.Transparent
                                    ),
                                    startY = 0f,
                                    endY = size.height * 0.38f
                                ),
                                cornerRadius = CornerRadius(cr, cr)
                            )
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        tokens.specularColor,
                                        Color.Transparent,
                                        resolvedAccent.copy(alpha = preset.specularIntensity * 0.24f)
                                    )
                                ),
                                cornerRadius = CornerRadius(cr, cr),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                        if (preset.innerShadowAlpha > 0.05f) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = preset.innerShadowAlpha * 0.34f)
                                    ),
                                    startY = size.height * 0.68f,
                                    endY = size.height
                                ),
                                cornerRadius = CornerRadius(cr, cr)
                            )
                        }
                    },
                content = content
            )
        }

        else -> {
            Surface(
                modifier = modifier,
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
            ) {
                Box(content = content)
            }
        }
    }
}

/**
 * Recursively transforms any Android AppWidgetHostView hierarchy so that opaque third-party
 * widget defaults adopt Aether's translucent glass surface and crisp legibility.
 */
object LiquidGlassWidgetTransformer {

    fun applyLiquidGlassTransform(hostView: AppWidgetHostView, forceGlass: Boolean = true) {
        hostView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        hostView.clipToOutline = true
        if (!forceGlass) return
        transformViewHierarchy(hostView, depth = 0)
    }

    private fun transformViewHierarchy(view: View, depth: Int) {
        try {
            if (view is ViewGroup) {
                if (depth <= 3) {
                    val bg = view.background
                    if (bg != null) {
                        if (bg is ColorDrawable) {
                            val alpha = android.graphics.Color.alpha(bg.color)
                            if (alpha > 45) {
                                view.setBackgroundColor(android.graphics.Color.argb(26, 255, 255, 255))
                            }
                        } else {
                            bg.alpha = 36
                        }
                    }
                }
                for (i in 0 until view.childCount) {
                    transformViewHierarchy(view.getChildAt(i), depth + 1)
                }
            } else if (view is TextView) {
                view.setTextColor(android.graphics.Color.argb(242, 246, 250, 255))
                view.setShadowLayer(4f, 0f, 1.5f, android.graphics.Color.argb(115, 0, 0, 0))
                val bg = view.background
                if (bg != null && depth <= 2) {
                    bg.alpha = 38
                }
            } else if (view is ImageView) {
                if (depth == 1 && (view.width > 300 || view.layoutParams?.width == ViewGroup.LayoutParams.MATCH_PARENT)) {
                    view.imageAlpha = 72
                }
            }
        } catch (_: Exception) {
        }
    }
}
