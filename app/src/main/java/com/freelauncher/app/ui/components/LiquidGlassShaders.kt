/*
 * Liquid Glass AGSL Shaders & Backdrop Refraction Engine
 * Adapted from Kyant0/AndroidLiquidGlass (Apache License 2.0) and Glassboard UI.
 */
package com.freelauncher.app.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.intellij.lang.annotations.Language

val LocalAetherBackdropLayer = compositionLocalOf<GraphicsLayer?> { null }

fun Modifier.recordAetherBackdrop(layer: GraphicsLayer): Modifier = this.drawWithContent {
    layer.record {
        this@drawWithContent.drawContent()
    }
    drawLayer(layer)
}

@Language("AGSL")
private const val ROUNDED_RECT_SDF = """
float radiusAt(float2 centeredCoord, float4 radii) {
    if (centeredCoord.x >= 0.0) {
        if (centeredCoord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (centeredCoord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}
"""

@Language("AGSL")
private const val LIQUID_GLASS_REFRACTION_SHADER = """
uniform shader content;
uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;

$ROUNDED_RECT_SDF

float circleMap(float x) {
    return 1.0 - sqrt(clamp(1.0 - x * x, 0.0, 1.0));
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float d = circleMap(1.0 - (-sd / max(refractionHeight, 1.0))) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 radialDir = length(centeredCoord) > 0.001 ? normalize(centeredCoord) : float2(0.0);
    float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * radialDir);

    float2 refractedCoord = coord + d * grad;
    float dispersionIntensity = chromaticAberration * ((centeredCoord.x * centeredCoord.y) / max(halfSize.x * halfSize.y, 1.0));
    float2 dispersedCoord = d * grad * dispersionIntensity;

    half4 color = half4(0.0);
    half4 red = content.eval(refractedCoord + dispersedCoord);
    color.r += red.r / 3.5;
    color.a += red.a / 7.0;

    half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0));
    color.r += orange.r / 3.5;
    color.g += orange.g / 7.0;
    color.a += orange.a / 7.0;

    half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0));
    color.r += yellow.r / 3.5;
    color.g += yellow.g / 3.5;
    color.a += yellow.a / 7.0;

    half4 green = content.eval(refractedCoord);
    color.g += green.g / 3.5;
    color.a += green.a / 7.0;

    half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0));
    color.g += cyan.g / 3.5;
    color.b += cyan.b / 3.0;
    color.a += cyan.a / 7.0;

    half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0));
    color.b += blue.b / 3.0;
    color.a += blue.a / 7.0;

    half4 purple = content.eval(refractedCoord - dispersedCoord);
    color.r += purple.r / 7.0;
    color.b += purple.b / 3.0;
    color.a += purple.a / 7.0;

    return color;
}
"""

@Language("AGSL")
private const val LIQUID_GLASS_HIGHLIGHT_SHADER = """
uniform float2 size;
uniform float4 cornerRadii;
layout(color) uniform half4 color;
uniform float angle;
uniform float falloff;

$ROUNDED_RECT_SDF

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = coord - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);

    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float2 normal = float2(cos(angle), sin(angle));
    float d = dot(grad, normal);
    float intensity = pow(abs(d), falloff);
    return color * intensity;
}
"""

@Language("AGSL")
private const val LIQUID_GLASS_OPTICAL_SURFACE_SHADER = """
uniform float2 size;
uniform float4 cornerRadii;
layout(color) uniform half4 tintColor;
uniform float rimWidth;
uniform float dispersionStrength;

$ROUNDED_RECT_SDF

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = coord - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);
    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (sd > 0.0) {
        return half4(0.0);
    }

    float edgeDist = -sd;
    float lensBand = clamp(1.0 - edgeDist / max(rimWidth, 1.0), 0.0, 1.0);
    float lensCurve = lensBand * lensBand * (3.0 - 2.0 * lensBand);

    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float2 lightDir = normalize(float2(0.707, 0.707));
    float fresnel = pow(max(dot(grad, lightDir), 0.0), 1.35);
    float backFresnel = pow(max(dot(grad, -lightDir), 0.0), 1.8) * 0.45;

    // Chromatic edge dispersion inside the lens bezel
    float2 normPos = centeredCoord / max(halfSize, float2(1.0));
    float disp = (normPos.x * normPos.y) * dispersionStrength * lensCurve;
    half3 prism = half3(
        clamp(0.5 + disp, 0.0, 1.0),
        0.55,
        clamp(0.5 - disp, 0.0, 1.0)
    );

    half3 base = mix(tintColor.rgb, prism, lensCurve * 0.35);
    float sheenAlpha = tintColor.a + lensCurve * (0.14 + 0.24 * (fresnel + backFresnel));
    return half4(base, clamp(sheenAlpha, 0.0, 0.85));
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildBackdropRefractionEffect(
    width: Float,
    height: Float,
    cornerPx: Float,
    blurPx: Float,
    refractionPx: Float,
    chromaticAberration: Float
): RenderEffect? {
    return try {
        val shader = RuntimeShader(LIQUID_GLASS_REFRACTION_SHADER).apply {
            setFloatUniform("size", width, height)
            setFloatUniform("offset", 0f, 0f)
            val maxR = minOf(cornerPx, minOf(width, height) * 0.5f)
            setFloatUniform("cornerRadii", maxR, maxR, maxR, maxR)
            setFloatUniform("refractionHeight", refractionPx)
            setFloatUniform("refractionAmount", -refractionPx * 1.45f)
            setFloatUniform("depthEffect", 0.38f)
            setFloatUniform("chromaticAberration", chromaticAberration)
        }
        val lensEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
        if (blurPx > 0.5f) {
            val blurEffect = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
            RenderEffect.createChainEffect(lensEffect, blurEffect)
        } else {
            lensEffect
        }
    } catch (_: Throwable) {
        null
    }
}

@Composable
fun Modifier.liquidGlassOpticalModifier(
    shape: Shape,
    cornerRadius: Dp,
    tintColor: Color,
    dispersionStrength: Float = 0.65f,
    highlightAlpha: Float = 0.50f,
    blurDp: Dp = 4.dp,
    refractionDp: Dp = 16.dp
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return this
    }
    val backdropLayer = LocalAetherBackdropLayer.current
    val density = LocalDensity.current
    var rootOffset by remember { mutableStateOf(Offset.Zero) }
    val blurPx = with(density) { blurDp.toPx() }
    val refractionPx = with(density) { refractionDp.toPx() }
    val cornerPx = with(density) { cornerRadius.toPx() }

    return this
        .onGloballyPositioned { coords ->
            rootOffset = coords.positionInRoot()
        }
        .clip(shape)
        .drawWithContent {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val maxR = minOf(cornerPx, minOf(w, h) * 0.5f)

            // 1. Real backdrop lens refraction when a recorded wallpaper layer is active (Glassboard / Kyant0 style)
            if (backdropLayer != null) {
                val effect = buildBackdropRefractionEffect(
                    width = w,
                    height = h,
                    cornerPx = maxR,
                    blurPx = blurPx,
                    refractionPx = refractionPx,
                    chromaticAberration = dispersionStrength
                )
                if (effect != null) {
                    drawContext.canvas.save()
                    val tempLayer = drawContext.graphicsLayer
                    if (tempLayer != null) {
                        tempLayer.renderEffect = effect.asComposeRenderEffect()
                    }
                    drawContext.canvas.translate(-rootOffset.x, -rootOffset.y)
                    drawLayer(backdropLayer)
                    drawContext.canvas.restore()
                }
            }

            // 2. Optical AGSL SDF liquid glass lens surface (works over transparent live wallpapers too!)
            val surfaceDrawn = try {
                val surfaceShader = RuntimeShader(LIQUID_GLASS_OPTICAL_SURFACE_SHADER).apply {
                    setFloatUniform("size", w, h)
                    setFloatUniform("cornerRadii", maxR, maxR, maxR, maxR)
                    setColorUniform("tintColor", tintColor.toArgb())
                    setFloatUniform("rimWidth", refractionPx * 1.15f)
                    setFloatUniform("dispersionStrength", dispersionStrength)
                }
                drawRect(brush = ShaderBrush(surfaceShader))
                true
            } catch (_: Throwable) {
                false
            }
            if (!surfaceDrawn) {
                drawRect(color = tintColor)
            }

            drawContent()

            // 3. 45-degree AGSL Fresnel specular highlight rim (Kyant0 HighlightStyle.Default)
            try {
                val highlightShader = RuntimeShader(LIQUID_GLASS_HIGHLIGHT_SHADER).apply {
                    setFloatUniform("size", w, h)
                    setFloatUniform("cornerRadii", maxR, maxR, maxR, maxR)
                    setColorUniform("color", Color.White.copy(alpha = highlightAlpha).toArgb())
                    setFloatUniform("angle", (45f * Math.PI / 180.0).toFloat())
                    setFloatUniform("falloff", 1.15f)
                }
                drawRect(
                    brush = ShaderBrush(highlightShader),
                    blendMode = BlendMode.Plus
                )
            } catch (_: Throwable) {}
        }
}
