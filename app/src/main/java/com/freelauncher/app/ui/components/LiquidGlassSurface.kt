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
import androidx.compose.foundation.clickable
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


/**
 * Material 3 Expressive + Samsung OneUI Hardware Live Blur Capsule.
 * Renders real-time GPU backdrop blur behind floating search bars/pills with an
 * ultra-subtle, non-obtrusive hairline border and M3 Expressive tonal container tint.
 */
@Composable
fun LiveBlurCapsule(
    modifier: Modifier = Modifier,
    blurRadiusPx: Int = 64,
    tonalAlpha: Float = 0.44f,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val tonalBase = MaterialTheme.colorScheme.surfaceContainerHigh
    val accentTint = MaterialTheme.colorScheme.secondaryContainer
    val outlineHairline = MaterialTheme.colorScheme.outlineVariant

    val fillBrush = remember(tonalBase, accentTint, tonalAlpha) {
        Brush.linearGradient(
            colors = listOf(
                tonalBase.copy(alpha = tonalAlpha.coerceIn(0.18f, 0.72f)),
                accentTint.copy(alpha = (tonalAlpha * 0.65f).coerceIn(0.10f, 0.48f))
            ),
            start = Offset(0f, 0f),
            end = Offset(700f, 300f)
        )
    }
    val subtleBorderBrush = remember(outlineHairline) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.22f),
                outlineHairline.copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.08f)
            ),
            start = Offset(0f, 0f),
            end = Offset(600f, 200f)
        )
    }

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(androidx.compose.foundation.shape.CircleShape)
            .then(clickableModifier)
    ) {
        // Hardware OneUI SemBlurInfo backdrop view (no-op on AOSP, falls back to M3 tonal translucency)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { ctx ->
                    View(ctx).apply {
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        addOnLayoutChangeListener { v, left, top, right, bottom, _, _, _, _ ->
                            val h = (bottom - top).toFloat()
                            if (h > 0f && right > left) {
                                applyViewSemBlur(v, blurRadiusPx, h / 2f)
                            }
                        }
                    }
                },
                update = { v ->
                    val h = v.height.toFloat()
                    if (h > 0f) {
                        applyViewSemBlur(v, blurRadiusPx, h / 2f)
                    }
                },
                modifier = Modifier.matchParentSize()
            )
        }

        // M3 Expressive tonal glass tint + non-obtrusive 0.55dp hairline border
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(brush = fillBrush, shape = androidx.compose.foundation.shape.CircleShape)
                .border(
                    width = 0.55.dp,
                    brush = subtleBorderBrush,
                    shape = androidx.compose.foundation.shape.CircleShape
                )
        )

        Box(
            modifier = Modifier.matchParentSize(),
            content = content
        )
    }
}

private fun applyViewSemBlur(view: View, radiusPx: Int, cornerRadiusPx: Float) {
    try {
        val semBlurInfoClass = Class.forName("android.view.SemBlurInfo")
        val builderClass = Class.forName("android.view.SemBlurInfo\$Builder")
        val builder = builderClass.getConstructor(Int::class.javaPrimitiveType).newInstance(0)
        builderClass.getMethod("setRadius", Int::class.javaPrimitiveType).invoke(builder, radiusPx.coerceIn(0, 160))
        try {
            builderClass.getMethod("setBackgroundCornerRadius", Float::class.javaPrimitiveType)
                .invoke(builder, cornerRadiusPx)
        } catch (_: Throwable) {}
        try {
            builderClass.getMethod("setBackgroundColor", Int::class.javaPrimitiveType)
                .invoke(builder, 0x00000000)
        } catch (_: Throwable) {}
        val blurInfo = builderClass.getMethod("build").invoke(builder)
        View::class.java.getMethod("semSetBlurInfo", semBlurInfoClass).invoke(view, blurInfo)
    } catch (_: Throwable) {
    }
}
