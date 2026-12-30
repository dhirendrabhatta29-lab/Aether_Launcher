package com.freelauncher.app.ui.components

import android.appwidget.AppWidgetHostView
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
    else -> WidgetM3Palette(
        container = cs.surfaceContainerHigh,
        onContainer = cs.onSurface,
        onContainerVariant = cs.onSurfaceVariant,
        accent = cs.primary
    )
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
    val effectiveRadius = if (preset == LiquidGlassPreset.M3_EXPRESSIVE && cornerRadius >= 20.dp) 28.dp else cornerRadius
    val shape = remember(effectiveRadius) { RoundedCornerShape(effectiveRadius) }

    when (style) {
        DesignElementStyle.GLASSMORPHISM -> {
            if (preset == LiquidGlassPreset.M3_EXPRESSIVE) {
                val cs = MaterialTheme.colorScheme
                val isDark = cs.background.luminance() < 0.5f
                val m3 = LocalWidgetM3Palette.current ?: remember(cs, isDark) {
                    resolveWidgetM3Palette("", cs, isDark)
                }
                val m3Border = remember(cs, isDark) {
                    cs.outlineVariant.copy(alpha = if (isDark) 0.24f else 0.35f)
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
                return
            }
            val baseSurface = MaterialTheme.colorScheme.surfaceVariant
            val fillBrush = remember(preset, baseSurface, accentColor, tokens) {
                when (preset) {
                    LiquidGlassPreset.OPAQUE -> Brush.verticalGradient(
                        colors = listOf(
                            tokens.glassFillTop,
                            tokens.glassFillBottom
                        )
                    )
                    LiquidGlassPreset.SMOKE -> Brush.linearGradient(
                        colors = listOf(
                            tokens.glassFillTop,
                            tokens.glassFillBottom,
                            accentColor.copy(alpha = 0.14f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(850f, 950f)
                    )
                    LiquidGlassPreset.CRYSTAL -> Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.24f),
                            baseSurface.copy(alpha = 0.18f),
                            accentColor.copy(alpha = 0.20f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(900f, 900f)
                    )
                    else -> Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (preset.fillAlpha * 0.56f).coerceIn(0.05f, 0.42f)),
                            baseSurface.copy(alpha = (preset.fillAlpha * 1.18f).coerceIn(0.10f, 0.84f)),
                            accentColor.copy(alpha = (preset.tintStrength * 0.45f).coerceIn(0.03f, 0.26f))
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(900f, 900f)
                    )
                }
            }
            val rimBrush = remember(preset, accentColor, tokens) {
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = preset.borderAlpha.coerceIn(0.10f, 0.80f)),
                        accentColor.copy(alpha = (preset.borderAlpha * 0.62f).coerceIn(0.06f, 0.52f)),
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
                        width = if (preset == LiquidGlassPreset.CRYSTAL || preset == LiquidGlassPreset.LIQUID) 1.15.dp else 0.9.dp,
                        brush = rimBrush,
                        shape = shape
                    )
                    .drawWithContent {
                        drawContent()
                        val cr = cornerRadius.toPx()
                        if (preset.specularIntensity > 0.02f) {
                            // Top caustic highlight sheen
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = preset.specularIntensity * 0.34f),
                                        Color.Transparent
                                    ),
                                    startY = 0f,
                                    endY = size.height * 0.40f
                                ),
                                cornerRadius = CornerRadius(cr, cr)
                            )
                            // Diagonal inner specular rim
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = preset.specularIntensity * 0.48f),
                                        Color.Transparent,
                                        accentColor.copy(alpha = preset.specularIntensity * 0.26f)
                                    )
                                ),
                                cornerRadius = CornerRadius(cr, cr),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                        if (preset.innerShadowAlpha > 0.05f) {
                            // Subtle bottom inner depth shadow
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = preset.innerShadowAlpha * 0.35f)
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

        DesignElementStyle.MATERIAL_3 -> {
            Surface(
                modifier = modifier,
                shape = RoundedCornerShape(cornerRadius + 4.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.84f),
                tonalElevation = 8.dp,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.32f))
            ) {
                Box(content = content)
            }
        }

        DesignElementStyle.MINIMAL_FLAT -> {
            Surface(
                modifier = modifier,
                shape = RoundedCornerShape(16.dp),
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
