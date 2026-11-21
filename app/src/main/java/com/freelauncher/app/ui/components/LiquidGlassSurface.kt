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
import com.freelauncher.app.ui.theme.LocalDesignElementStyle
import com.freelauncher.app.ui.theme.LocalLiquidGlassPreset

/**
 * Applies a Liquid Glass / Material 3 / Minimal Flat surface treatment inspired by AurelioMo/glass-ui.
 * Supports Liquid, Frosted, Opaque, and Plain presets with diagonal specular rim lighting,
 * inner refraction glow, and translucent glass fill.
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
    val shape = RoundedCornerShape(cornerRadius)

    when (style) {
        DesignElementStyle.GLASSMORPHISM -> {
            val baseSurface = MaterialTheme.colorScheme.surfaceVariant
            val fillBrush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = (preset.fillAlpha * 0.72f).coerceIn(0.06f, 0.55f)),
                    baseSurface.copy(alpha = (preset.fillAlpha * 1.15f).coerceIn(0.10f, 0.78f)),
                    accentColor.copy(alpha = (preset.fillAlpha * 0.35f).coerceIn(0.04f, 0.28f))
                ),
                start = Offset(0f, 0f),
                end = Offset(900f, 900f)
            )
            val rimBrush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = preset.borderAlpha.coerceIn(0.12f, 0.75f)),
                    accentColor.copy(alpha = (preset.borderAlpha * 0.55f).coerceIn(0.08f, 0.45f)),
                    Color.White.copy(alpha = (preset.borderAlpha * 0.18f).coerceIn(0.04f, 0.25f)),
                    Color.White.copy(alpha = (preset.borderAlpha * 0.48f).coerceIn(0.08f, 0.50f))
                ),
                start = Offset(0f, 0f),
                end = Offset(800f, 800f)
            )

            Box(
                modifier = modifier
                    .clip(shape)
                    .background(brush = fillBrush, shape = shape)
                    .border(width = 1.15.dp, brush = rimBrush, shape = shape)
                    .drawWithContent {
                        drawContent()
                        if (preset.specularIntensity > 0.02f) {
                            // Top-left specular highlight sheen inspired by glass-ui tilt & edge lighting
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = preset.specularIntensity * 0.38f),
                                        Color.Transparent
                                    ),
                                    startY = 0f,
                                    endY = size.height * 0.42f
                                ),
                                cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                            )
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = preset.specularIntensity * 0.55f),
                                        Color.Transparent,
                                        accentColor.copy(alpha = preset.specularIntensity * 0.25f)
                                    )
                                ),
                                cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
                                style = Stroke(width = 1.dp.toPx())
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
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                tonalElevation = 8.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
            ) {
                Box(content = content)
            }
        }

        DesignElementStyle.MINIMAL_FLAT -> {
            Surface(
                modifier = modifier,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Box(content = content)
            }
        }
    }
}

/**
 * Recursively transforms any Android AppWidgetHostView hierarchy so that even opaque third-party
 * widget defaults adopt the translucent Liquid Glass aesthetic (stripping opaque container backgrounds
 * and harmonizing text contrast for legibility over glass).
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
            // Strip opaque backgrounds on root and intermediate container ViewGroups
            if (view is ViewGroup) {
                if (depth <= 3) {
                    val bg = view.background
                    if (bg != null) {
                        if (bg is ColorDrawable) {
                            // Make solid container backgrounds translucent glass
                            val alpha = android.graphics.Color.alpha(bg.color)
                            if (alpha > 45) {
                                view.setBackgroundColor(android.graphics.Color.argb(28, 255, 255, 255))
                            }
                        } else {
                            bg.alpha = 38
                        }
                    }
                }
                for (i in 0 until view.childCount) {
                    transformViewHierarchy(view.getChildAt(i), depth + 1)
                }
            } else if (view is TextView) {
                // Ensure crisp white/luminous typography with subtle drop shadow over liquid glass
                view.setTextColor(android.graphics.Color.argb(242, 245, 250, 255))
                view.setShadowLayer(4f, 0f, 1.5f, android.graphics.Color.argb(110, 0, 0, 0))
                val bg = view.background
                if (bg != null && depth <= 2) {
                    bg.alpha = 40
                }
            } else if (view is ImageView) {
                // If an ImageView is used purely as a full-bleed background plate at depth 1, soften its opacity
                if (depth == 1 && (view.width > 300 || view.layoutParams?.width == ViewGroup.LayoutParams.MATCH_PARENT)) {
                    view.imageAlpha = 75
                }
            }
        } catch (_: Exception) {
            // Ignore any custom remote view reflection restriction
        }
    }
}
