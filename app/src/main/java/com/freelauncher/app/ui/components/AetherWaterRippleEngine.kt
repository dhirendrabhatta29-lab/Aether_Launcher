package com.freelauncher.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.Half
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.android.awaitFrame
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-performance AGSL RuntimeShader + damped 2D water-wave field integrated directly from
 * the lockscreen-ripple-extract reference (`WaterRippleShader` / `WaterSurface`).
 *
 * Uses Compose `RenderEffect.createRuntimeShaderEffect(shader, "backdrop")` on API 33+ so the
 * actual live Home Screen wallpaper, widgets, clock, and icons refract cleanly at 120Hz with
 * zero background allocations or idle frame cost once finished.
 */
object AetherWaterRippleShader {
    const val SOURCE = """
        uniform shader backdrop;
        uniform shader field;
        uniform float progress;
        uniform float refraction;
        uniform float2 resolution;

        float2 inside(float2 q) {
            return clamp(q, float2(0.5), resolution - 0.5);
        }

        float3 matcap(float3 n) {
            float up = clamp(-n.y * 0.5 + 0.5, 0.0, 1.0);
            float3 sky = mix(float3(0.16, 0.17, 0.2), float3(0.82, 0.88, 0.96), smoothstep(0.15, 0.95, up));
            float edge = smoothstep(0.55, 0.98, length(n.xy));
            float3 rim = float3(0.98, 0.8, 0.52);
            float side = clamp(n.x * 0.5 + 0.5, 0.0, 1.0);
            float3 ground = mix(float3(0.4, 0.38, 0.32), float3(0.5, 0.45, 0.36), side);
            float3 body = mix(ground, sky, smoothstep(0.3, 0.7, up));
            return mix(body, rim, edge * 0.7);
        }

        half4 main(float2 p) {
            float4 f = float4(field.eval(p));
            float2 g = f.rg;
            float slope = length(g);
            float3 n = normalize(float3(-g * 1.35 * 6.0, 1.0));

            float3 ray = refract(float3(0.0, 0.0, -1.0), n, 1.0 / 1.5);
            float2 offset = ray.xy * refraction;

            float4 captureRgba = backdrop.eval(p);
            float4 midSample = backdrop.eval(inside(p + offset));
            float baseAlpha = max(captureRgba.a, midSample.a);
            float fade = progress < 0.7 ? 1.0 : clamp((1.0 - progress) / 0.3, 0.0, 1.0);

            float3 light = normalize(float3(-0.42, -0.7, 0.58));
            float3 mirrored = reflect(-light, n);
            float glint = pow(max(mirrored.z, 0.0), 380.0);
            float coverage = smoothstep(0.012, 0.09, slope * 3.0);

            // Preserve transparency over transparent pixels so live/system wallpaper never turns black
            if (baseAlpha < 0.02) {
                float rimGlow = clamp((glint * 0.85 + slope * 0.22) * coverage * fade, 0.0, 0.45);
                return half4(half3(rimGlow * 0.9, rimGlow * 0.95, rimGlow), half(rimGlow));
            }

            float3 capture = captureRgba.rgb;
            float3 bent = float3(
                backdrop.eval(inside(p + offset * 1.02)).r,
                midSample.g,
                backdrop.eval(inside(p + offset * 0.98)).b
            );

            float shoulder = clamp(dot(n.xy, -light.xy) * 2.5, -1.0, 1.0) * 0.26;
            float3 color = bent * (1.0 + shoulder);

            float fresnel = 0.02 + 0.98 * pow(1.0 - clamp(n.z, 0.0, 1.0), 5.0);
            color = mix(color, mix(bent, matcap(n), 0.55), clamp(fresnel * 0.6, 0.0, 1.0));
            color += float3(glint * baseAlpha);
            color = clamp(color, 0.0, 1.0);

            float3 target = mix(capture, color, coverage);
            return half4(half3(mix(capture, target, fade)), half(baseAlpha));
        }
    """
}

@RequiresApi(Build.VERSION_CODES.O)
internal class AetherWaveField {
    var bitmap: Bitmap? = null
        private set
    var cellPx = 1f
        private set

    private var visibleCols = 0
    private var visibleRows = 0
    private var cols = 0
    private var rows = 0
    private var height = FloatArray(0)
    private var velocity = FloatArray(0)
    private var scratch = FloatArray(0)
    private var band = FloatArray(0)
    private var rowsUp = FloatArray(0)
    private var fine = FloatArray(0)
    private var fineCols = 0
    private var fineRows = 0
    private var pixels: ShortBuffer? = null
    private var bytes: ByteBuffer? = null
    private var pendingTicks = 0f

    fun reset(widthPx: Int, heightPx: Int) {
        val long = max(widthPx, heightPx).toFloat().coerceAtLeast(1f)
        val short = minOf(widthPx, heightPx).toFloat().coerceAtLeast(1f)
        val longCells = LONG_CELLS
        val shortCells = odd((longCells - 1) * short / long + 1f)
        val portrait = heightPx >= widthPx
        val newCols = if (portrait) shortCells else longCells
        val newRows = if (portrait) longCells else shortCells
        cellPx = long / (longCells - 1)
        if (newCols != visibleCols || newRows != visibleRows || bitmap == null || bitmap?.isRecycled == true) {
            visibleCols = newCols
            visibleRows = newRows
            cols = visibleCols + PADDING * 2
            rows = visibleRows + PADDING * 2
            height = FloatArray(cols * rows)
            velocity = FloatArray(cols * rows)
            scratch = FloatArray(cols * rows)
            band = FloatArray(cols * rows)
            fineCols = visibleCols * 2 - 1
            fineRows = visibleRows * 2 - 1
            rowsUp = FloatArray(rows * fineCols)
            fine = FloatArray(fineCols * fineRows)
            bytes = ByteBuffer.allocateDirect(fineCols * fineRows * 4 * 2).order(ByteOrder.nativeOrder())
            pixels = bytes?.asShortBuffer()
            bitmap?.recycle()
            bitmap = Bitmap.createBitmap(fineCols, fineRows, Bitmap.Config.RGBA_F16)
            buildBand()
        } else {
            height.fill(0f)
            velocity.fill(0f)
        }
        pendingTicks = 0f
    }

    fun impulse(xPx: Float, yPx: Float) {
        val cx = xPx / cellPx + PADDING
        val cy = yPx / cellPx + PADDING
        val reach = IMPULSE_RADIUS * TROUGH_END
        val minX = (cx - reach).toInt().coerceAtLeast(1)
        val maxX = (cx + reach).toInt().coerceAtMost(cols - 2)
        val minY = (cy - reach).toInt().coerceAtLeast(1)
        val maxY = (cy + reach).toInt().coerceAtMost(rows - 2)
        for (y in minY..maxY) {
            for (x in minX..maxX) {
                val dx = x - cx
                val dy = y - cy
                val d = sqrt(dx * dx + dy * dy) / IMPULSE_RADIUS
                velocity[y * cols + x] += IMPULSE_AMPLITUDE * profile(d)
            }
        }
    }

    fun advance(seconds: Float, rate: Float) {
        val dt = if (seconds > MAX_GAP_S) FALLBACK_STEP_S else seconds.coerceAtLeast(0f)
        pendingTicks += dt * TICKS_PER_SECOND * rate
        var ticks = pendingTicks.toInt().coerceAtMost(MAX_TICKS_PER_FRAME)
        pendingTicks -= ticks
        if (pendingTicks > 1f) pendingTicks = 0f
        while (ticks-- > 0) tick()
    }

    fun upload() {
        val target = bitmap ?: return
        if (target.isRecycled) return
        val buffer = pixels ?: return
        upsample()
        buffer.position(0)
        for (y in 0 until fineRows) {
            val up = if (y > 0) y - 1 else y
            val down = if (y < fineRows - 1) y + 1 else y
            for (x in 0 until fineCols) {
                val left = if (x > 0) x - 1 else x
                val right = if (x < fineCols - 1) x + 1 else x
                val gx = (fine[y * fineCols + right] - fine[y * fineCols + left]) / (right - left).coerceAtLeast(1)
                val gy = (fine[down * fineCols + x] - fine[up * fineCols + x]) / (down - up).coerceAtLeast(1)
                buffer.put(Half.toHalf(gx))
                buffer.put(Half.toHalf(gy))
                buffer.put(Half.toHalf(fine[y * fineCols + x]))
                buffer.put(ONE_HALF)
            }
        }
        buffer.position(0)
        val raw = bytes ?: return
        raw.position(0)
        target.copyPixelsFromBuffer(raw)
    }

    fun fieldMatrix(out: Matrix) {
        val half = cellPx / 2f
        out.setScale(half, half)
        out.preTranslate(-0.5f, -0.5f)
    }

    fun release() {
        bitmap?.recycle()
        bitmap = null
    }

    private fun tick() {
        val h = height
        val v = velocity
        for (y in 0 until rows) {
            h[y * cols] = h[y * cols + 1]
            h[y * cols + cols - 1] = h[y * cols + cols - 2]
        }
        for (x in 0 until cols) {
            h[x] = h[cols + x]
            h[(rows - 1) * cols + x] = h[(rows - 2) * cols + x]
        }
        for (y in 1 until rows - 1) {
            var i = y * cols + 1
            for (x in 1 until cols - 1) {
                val edges = h[i - 1] + h[i + 1] + h[i - cols] + h[i + cols]
                val corners = h[i - cols - 1] + h[i - cols + 1] + h[i + cols - 1] + h[i + cols + 1]
                val laplacian = (4f * edges + corners - 20f * h[i]) / 6f
                v[i] = (v[i] + laplacian * WAVE_GAIN) * DAMPING * band[i]
                i++
            }
        }
        for (i in h.indices) h[i] = ((h[i] + v[i]) * band[i]).coerceIn(-HEIGHT_LIMIT, HEIGHT_LIMIT)
        val s = scratch
        for (y in 1 until rows - 1) {
            var i = y * cols + 1
            for (x in 1 until cols - 1) {
                val average = (h[i - 1] + h[i + 1] + h[i - cols] + h[i + cols]) * 0.25f
                s[i] = h[i] + (average - h[i]) * DIFFUSION
                i++
            }
        }
        for (y in 1 until rows - 1) {
            System.arraycopy(s, y * cols + 1, h, y * cols + 1, cols - 2)
        }
    }

    private fun upsample() {
        val h = height
        for (y in 0 until rows) {
            for (fx in 0 until fineCols) {
                val sx = fx * 0.5f + PADDING
                val i = sx.toInt()
                val t = sx - i
                val base = y * cols
                rowsUp[y * fineCols + fx] = catmullRom(
                    h[base + (i - 1).coerceAtLeast(0)],
                    h[base + i],
                    h[base + (i + 1).coerceAtMost(cols - 1)],
                    h[base + (i + 2).coerceAtMost(cols - 1)],
                    t
                )
            }
        }
        for (fy in 0 until fineRows) {
            val sy = fy * 0.5f + PADDING
            val j = sy.toInt()
            val t = sy - j
            val r0 = (j - 1).coerceAtLeast(0) * fineCols
            val r1 = j * fineCols
            val r2 = (j + 1).coerceAtMost(rows - 1) * fineCols
            val r3 = (j + 2).coerceAtMost(rows - 1) * fineCols
            for (fx in 0 until fineCols) {
                fine[fy * fineCols + fx] = catmullRom(rowsUp[r0 + fx], rowsUp[r1 + fx], rowsUp[r2 + fx], rowsUp[r3 + fx], t) / HEIGHT_LIMIT
            }
        }
    }

    private fun buildBand() {
        for (y in 0 until rows) {
            for (x in 0 until cols) {
                val outX = maxOf(PADDING - x, x - (cols - 1 - PADDING), 0)
                val outY = maxOf(PADDING - y, y - (rows - 1 - PADDING), 0)
                val depth = maxOf(outX, outY) / PADDING.toFloat()
                band[y * cols + x] = 1f - BAND_DAMPING * depth * depth
            }
        }
    }

    private fun profile(d: Float): Float = when {
        d < 1f -> 0.5f + 0.5f * cos(PI.toFloat() * d)
        d < TROUGH_END -> {
            val s = sin(PI.toFloat() * (d - 1f) / (TROUGH_END - 1f))
            -TROUGH_DEPTH * s * s
        }
        else -> 0f
    }

    private fun catmullRom(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
        val t2 = t * t
        val t3 = t2 * t
        return 0.5f * (2f * p1 + (p2 - p0) * t + (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 + (3f * p1 - p0 - 3f * p2 + p3) * t3)
    }

    private fun odd(value: Float): Int {
        val rounded = value.roundToInt().coerceAtLeast(3)
        return if (rounded % 2 == 0) rounded + 1 else rounded
    }

    companion object {
        private val ONE_HALF: Short = Half.toHalf(1f)
        private const val LONG_CELLS = 73
        private const val PADDING = 7
        private const val WAVE_GAIN = 0.5f
        private const val DAMPING = 0.994f
        private const val BAND_DAMPING = 0.35f
        private const val DIFFUSION = 0.1f
        private const val HEIGHT_LIMIT = 100f
        private const val IMPULSE_RADIUS = 6.2f
        private const val TROUGH_END = 1.8f
        private const val TROUGH_DEPTH = 0.22f
        private const val IMPULSE_AMPLITUDE = 42f
        private const val TICKS_PER_SECOND = 240f
        private const val MAX_GAP_S = 0.036f
        private const val FALLBACK_STEP_S = 1f / 60f
        private const val MAX_TICKS_PER_FRAME = 14
    }
}

/**
 * Applies the AGSL water-wave refraction unlock ripple directly to the composable tree on API 33+.
 * Releases wave buffers immediately on finish so idle memory & GPU overhead stay zero.
 */
fun Modifier.aetherUnlockRippleEffect(
    triggerCount: Int,
    enabled: Boolean,
    sensorYFraction: Float = 0.83f,
    strength: Float = 1.0f,
    speed: Float = 1.0f
): Modifier = composed {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return@composed this
    }

    var size by remember { mutableStateOf(IntSize.Zero) }
    val latestSize by rememberUpdatedState(size)
    var lastHandledTrigger by remember { mutableIntStateOf(triggerCount) }
    var activeEffect by remember { mutableStateOf<androidx.compose.ui.graphics.RenderEffect?>(null) }
    val density = LocalDensity.current.density

    LaunchedEffect(triggerCount) {
        if (!enabled || triggerCount <= 0 || triggerCount <= lastHandledTrigger) {
            lastHandledTrigger = triggerCount
            activeEffect = null
            return@LaunchedEffect
        }
        lastHandledTrigger = triggerCount
        var currentSize = latestSize
        if (currentSize.width <= 0 || currentSize.height <= 0) {
            awaitFrame()
            currentSize = latestSize
        }
        if (currentSize.width <= 0 || currentSize.height <= 0) {
            activeEffect = null
            return@LaunchedEffect
        }
        activeEffect = null
        val field = AetherWaveField()
        val matrix = Matrix()
        try {
            val shader = createRuntimeShaderSafe() ?: return@LaunchedEffect
            field.reset(currentSize.width, currentSize.height)
            field.impulse(currentSize.width * 0.5f, currentSize.height * sensorYFraction.coerceIn(0.62f, 0.95f))
            field.upload()

            val bmp = field.bitmap ?: return@LaunchedEffect
            field.fieldMatrix(matrix)
            val fieldShader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLinearFilterIfSupported()
                setLocalMatrix(matrix)
            }
            shader.setInputShader("field", fieldShader)
            val refractionPx = 68f * density * strength.coerceIn(0.4f, 1.8f)
            val durationMs = (880f / speed.coerceIn(0.6f, 1.6f)).coerceIn(450f, 1400f)

            val startNs = awaitFrame()
            var lastNs = startNs
            while (true) {
                val nowNs = awaitFrame()
                val elapsedMs = (nowNs - startNs) / 1_000_000f
                val progress = (elapsedMs / durationMs).coerceIn(0f, 1f)
                if (progress >= 1f) break

                field.advance((nowNs - lastNs) / 1_000_000_000f, (800f / durationMs) * speed.coerceIn(0.6f, 1.6f))
                field.upload()
                lastNs = nowNs

                shader.setFloatUniform("progress", progress)
                shader.setFloatUniform("refraction", refractionPx)
                shader.setFloatUniform("resolution", currentSize.width.toFloat(), currentSize.height.toFloat())
                activeEffect = createShaderRenderEffectSafe(shader)
            }
        } catch (_: Throwable) {
            // Safely degrade without crashing on OEMs without RuntimeShader support
        } finally {
            activeEffect = null
            field.release()
        }
    }

    this
        .onSizeChanged { size = it }
        .graphicsLayer {
            renderEffect = activeEffect
        }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createRuntimeShaderSafe(): RuntimeShader? = try {
    RuntimeShader(AetherWaterRippleShader.SOURCE)
} catch (_: Throwable) {
    null
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun BitmapShader.setLinearFilterIfSupported() {
    filterMode = BitmapShader.FILTER_MODE_LINEAR
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createShaderRenderEffectSafe(shader: RuntimeShader): androidx.compose.ui.graphics.RenderEffect? = try {
    RenderEffect.createRuntimeShaderEffect(shader, "backdrop").asComposeRenderEffect()
} catch (_: Throwable) {
    null
}
