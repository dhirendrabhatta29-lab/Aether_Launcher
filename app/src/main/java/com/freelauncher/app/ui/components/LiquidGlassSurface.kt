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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    forceGlass: Boolean = false,
    presetOverride: LiquidGlassPreset? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable BoxScope.() -> Unit
) {
    val style = if (forceGlass) DesignElementStyle.GLASSMORPHISM else LocalDesignElementStyle.current
    val preset = presetOverride ?: LocalLiquidGlassPreset.current
    val tokens = LocalAetherSurfaceTokens.current
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }

    when (style) {
        DesignElementStyle.GLASSMORPHISM -> {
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

            // Real AGSL Liquid Glass for LIQUID & CRYSTAL presets (Kyant0 / Glassboard optical shaders),
            // while keeping PLAIN ("Plain Minimal") and other presets cleanly on their original surface path.
            val useOpticalLiquidShader = (preset == LiquidGlassPreset.LIQUID || preset == LiquidGlassPreset.CRYSTAL) &&
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU

            if (useOpticalLiquidShader) {
                val opticalTint = if (preset == LiquidGlassPreset.CRYSTAL) {
                    Color.White.copy(alpha = 0.14f)
                } else {
                    baseSurface.copy(alpha = 0.24f)
                }
                Box(
                    modifier = modifier
                        .liquidGlassOpticalModifier(
                            shape = shape,
                            cornerRadius = cornerRadius,
                            tintColor = opticalTint,
                            dispersionStrength = if (preset == LiquidGlassPreset.CRYSTAL) 0.90f else 0.65f,
                            highlightAlpha = if (preset == LiquidGlassPreset.CRYSTAL) 0.62f else 0.50f,
                            blurDp = if (preset == LiquidGlassPreset.CRYSTAL) 3.dp else 4.dp,
                            refractionDp = 16.dp
                        )
                        .border(
                            width = 0.75.dp,
                            brush = rimBrush,
                            shape = shape
                        ),
                    content = content
                )
            } else {
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(brush = fillBrush, shape = shape)
                    .border(
                        width = 0.9.dp,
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
