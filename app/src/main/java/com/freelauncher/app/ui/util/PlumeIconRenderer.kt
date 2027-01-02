package com.freelauncher.app.ui.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.graphics.PathParser
import com.freelauncher.app.data.service.RenderedIconCache
import java.util.concurrent.ConcurrentHashMap

/**
 * Plume-inspired duotone icon renderer:
 * - Bolder double-line contours over Lawnicons vectors
 * - Enclosed interior regions automatically filled with each app's extracted dominant accent color
 */
object PlumeIconRenderer {

    private const val SIZE = 192
    private val accentCache = ConcurrentHashMap<String, Int>()

    fun extractDominantAccent(packageName: String, drawable: Drawable?): Int {
        accentCache[packageName]?.let { return it }
        if (drawable == null) return 0xFF60A5FA.toInt()
        return try {
            val sampleSize = 32
            val bmp = Bitmap.createBitmap(sampleSize, sampleSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
                drawable.background?.let { bg ->
                    bg.setBounds(0, 0, sampleSize, sampleSize)
                    bg.draw(canvas)
                }
                drawable.foreground?.let { fg ->
                    fg.setBounds(0, 0, sampleSize, sampleSize)
                    fg.draw(canvas)
                }
            } else {
                drawable.setBounds(0, 0, sampleSize, sampleSize)
                drawable.draw(canvas)
            }

            val pixels = IntArray(sampleSize * sampleSize)
            bmp.getPixels(pixels, 0, sampleSize, 0, 0, sampleSize, sampleSize)
            bmp.recycle()

            val hsv = FloatArray(3)
            var bestColor = 0xFF60A5FA.toInt()
            var bestScore = -1f
            for (p in pixels) {
                val a = Color.alpha(p)
                if (a < 180) continue
                Color.colorToHSV(p, hsv)
                val sat = hsv[1]
                val valB = hsv[2]
                // Skip near-white, near-black, or muddy grays
                if (sat < 0.22f || valB < 0.20f) continue
                val score = sat * sat * valB
                if (score > bestScore) {
                    bestScore = score
                    hsv[1] = sat.coerceIn(0.45f, 0.88f)
                    hsv[2] = valB.coerceIn(0.55f, 0.94f)
                    bestColor = Color.HSVToColor(255, hsv)
                }
            }
            accentCache[packageName] = bestColor
            bestColor
        } catch (_: Throwable) {
            0xFF60A5FA.toInt()
        }
    }

    fun renderPlumeLawnicon(
        packageName: String,
        iconData: LawniconVectorData,
        outlineColor: Int,
        accentColor: Int
    ): Bitmap? {
        val cacheKey = RenderedIconCache.key(packageName, SIZE, "plume_${outlineColor}_$accentColor")
        RenderedIconCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        return try {
            val parsedPaths = iconData.commands.mapNotNull { cmd ->
                try {
                    PathParser.createPathFromPathData(cmd.d) to cmd
                } catch (_: Throwable) {
                    null
                }
            }
            if (parsedPaths.isEmpty()) return null

            // 1. Rasterize bold strokes onto a mask to detect all enclosed interior spaces
            val maskBmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            val maskCanvas = Canvas(maskBmp)
            val maskStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val maskFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }
            parsedPaths.forEach { (path, cmd) ->
                if (cmd.isFill) {
                    maskCanvas.drawPath(path, maskFillPaint)
                } else {
                    maskStrokePaint.strokeWidth = (cmd.strokeWidth.coerceIn(6f, 18f) * 1.48f).coerceAtMost(24f)
                    maskCanvas.drawPath(path, maskStrokePaint)
                }
            }

            val maskPixels = IntArray(SIZE * SIZE)
            maskBmp.getPixels(maskPixels, 0, SIZE, 0, 0, SIZE, SIZE)
            maskBmp.recycle()

            // Flood-fill from outer border to mark exterior pixels
            val total = SIZE * SIZE
            val isExterior = BooleanArray(total)
            val queue = IntArray(total)
            var head = 0
            var tail = 0

            fun enqueueIfOpen(idx: Int) {
                if (!isExterior[idx] && Color.alpha(maskPixels[idx]) < 96) {
                    isExterior[idx] = true
                    queue[tail++] = idx
                }
            }

            for (x in 0 until SIZE) {
                enqueueIfOpen(x)
                enqueueIfOpen((SIZE - 1) * SIZE + x)
            }
            for (y in 1 until SIZE - 1) {
                enqueueIfOpen(y * SIZE)
                enqueueIfOpen(y * SIZE + (SIZE - 1))
            }

            while (head < tail) {
                val cur = queue[head++]
                val cx = cur % SIZE
                val cy = cur / SIZE
                if (cx > 0) enqueueIfOpen(cur - 1)
                if (cx < SIZE - 1) enqueueIfOpen(cur + 1)
                if (cy > 0) enqueueIfOpen(cur - SIZE)
                if (cy < SIZE - 1) enqueueIfOpen(cur + SIZE)
            }

            // 2. Fill enclosed interior spaces with the app's dominant accent color
            val outBmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            val fillPixels = IntArray(total)
            val ar = Color.red(accentColor)
            val ag = Color.green(accentColor)
            val ab = Color.blue(accentColor)
            val interiorFill = Color.argb(224, ar, ag, ab)
            for (i in 0 until total) {
                if (!isExterior[i] && Color.alpha(maskPixels[i]) < 160) {
                    fillPixels[i] = interiorFill
                }
            }
            outBmp.setPixels(fillPixels, 0, SIZE, 0, 0, SIZE, SIZE)

            // 3. Draw bold outer contour + inner double-line accent highlight on top
            val outCanvas = Canvas(outBmp)
            val fillPathPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = interiorFill
                style = Paint.Style.FILL
            }
            val outerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = outlineColor
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val innerHighlightColor = Color.argb(
                230,
                (ar + (255 - ar) * 0.55f).toInt().coerceIn(0, 255),
                (ag + (255 - ag) * 0.55f).toInt().coerceIn(0, 255),
                (ab + (255 - ab) * 0.55f).toInt().coerceIn(0, 255)
            )
            val innerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = innerHighlightColor
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }

            parsedPaths.forEach { (path, cmd) ->
                if (cmd.isFill) {
                    outCanvas.drawPath(path, fillPathPaint)
                    outerStrokePaint.strokeWidth = 6f
                    outCanvas.drawPath(path, outerStrokePaint)
                } else {
                    val baseW = cmd.strokeWidth.coerceIn(6f, 18f)
                    outerStrokePaint.strokeWidth = (baseW * 1.48f).coerceAtMost(24f)
                    outCanvas.drawPath(path, outerStrokePaint)
                    innerStrokePaint.strokeWidth = (baseW * 0.42f).coerceIn(2.5f, 6.5f)
                    outCanvas.drawPath(path, innerStrokePaint)
                }
            }

            RenderedIconCache.put(cacheKey, outBmp)
            outBmp
        } catch (_: Throwable) {
            null
        }
    }
}
