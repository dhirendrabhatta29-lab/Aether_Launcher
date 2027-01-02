package com.freelauncher.app.ui.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import com.freelauncher.app.data.service.RenderedIconCache
import kotlin.math.sqrt

/**
 * Generates crisp monochrome line-art / contour glyphs from any unthemed app icon
 * so apps missing from Lawnicons actually adopt a drawn-line look instead of plain grayscale.
 */
object LineArtIconGenerator {

    private const val RENDER_SIZE = 112

    fun generateLineArt(
        packageName: String,
        drawable: Drawable,
        tintColor: Int = Color.WHITE
    ): Bitmap? {
        val cacheKey = RenderedIconCache.key(packageName, RENDER_SIZE, "lineart_$tintColor")
        RenderedIconCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        return try {
            // Prefer adaptive foreground layer so background plates don't add clutter
            val targetDrawable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
                drawable.foreground ?: drawable
            } else {
                drawable
            }
            val src = Bitmap.createBitmap(RENDER_SIZE, RENDER_SIZE, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(src)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable && targetDrawable === drawable.foreground) {
                // Adaptive foregrounds are 108dp with 18dp safe inset; zoom slightly to fill glyph frame
                val inset = (RENDER_SIZE * -0.18f).toInt()
                targetDrawable.setBounds(inset, inset, RENDER_SIZE - inset, RENDER_SIZE - inset)
            } else {
                val pad = (RENDER_SIZE * 0.08f).toInt()
                targetDrawable.setBounds(pad, pad, RENDER_SIZE - pad, RENDER_SIZE - pad)
            }
            targetDrawable.draw(canvas)

            val w = src.width
            val h = src.height
            val pixels = IntArray(w * h)
            src.getPixels(pixels, 0, w, 0, 0, w, h)
            src.recycle()

            // Build luminance & alpha arrays
            val lum = FloatArray(w * h)
            val alpha = FloatArray(w * h)
            for (i in pixels.indices) {
                val p = pixels[i]
                val a = Color.alpha(p) / 255f
                alpha[i] = a
                val r = Color.red(p)
                val g = Color.green(p)
                val b = Color.blue(p)
                // Premultiply luminance with alpha so transparent edges stand out cleanly
                lum[i] = (0.299f * r + 0.587f * g + 0.114f * b) * a
            }

            // 3x3 Sobel edge magnitude over both luminance and alpha silhouette
            val mag = FloatArray(w * h)
            var maxMag = 1f
            for (y in 1 until h - 1) {
                for (x in 1 until w - 1) {
                    val idx = y * w + x
                    val lGx = -lum[idx - w - 1] + lum[idx - w + 1] -
                        2f * lum[idx - 1] + 2f * lum[idx + 1] -
                        lum[idx + w - 1] + lum[idx + w + 1]
                    val lGy = -lum[idx - w - 1] - 2f * lum[idx - w] - lum[idx - w + 1] +
                        lum[idx + w - 1] + 2f * lum[idx + w] + lum[idx + w + 1]
                    val lMag = sqrt(lGx * lGx + lGy * lGy)

                    val aGx = (-alpha[idx - w - 1] + alpha[idx - w + 1] -
                        2f * alpha[idx - 1] + 2f * alpha[idx + 1] -
                        alpha[idx + w - 1] + alpha[idx + w + 1]) * 255f
                    val aGy = (-alpha[idx - w - 1] - 2f * alpha[idx - w] - alpha[idx - w + 1] +
                        alpha[idx + w - 1] + 2f * alpha[idx + w] + alpha[idx + w + 1]) * 255f
                    val aMag = sqrt(aGx * aGx + aGy * aGy)

                    val m = maxOf(lMag, aMag * 1.15f)
                    mag[idx] = m
                    if (m > maxMag) maxMag = m
                }
            }

            val tr = Color.red(tintColor)
            val tg = Color.green(tintColor)
            val tb = Color.blue(tintColor)

            // Threshold & smooth alpha into crisp, highly discernable Material You glyphs:
            // combines strong foreground edge contours with a subtle silhouette fill so icons stay readable at 6-7 cols.
            val lowCut = maxMag * 0.11f
            val highCut = maxMag * 0.34f
            val span = (highCut - lowCut).coerceAtLeast(1f)

            val outPixels = IntArray(w * h)
            for (y in 1 until h - 1) {
                for (x in 1 until w - 1) {
                    val idx = y * w + x
                    val localPeak = maxOf(
                        mag[idx],
                        mag[idx - 1] * 0.80f,
                        mag[idx + 1] * 0.80f,
                        mag[idx - w] * 0.80f,
                        mag[idx + w] * 0.80f
                    )
                    val edgeNorm = ((localPeak - lowCut) / span).coerceIn(0f, 1f)
                    val silhouetteFill = if (alpha[idx] > 0.45f) (lum[idx] / 255f).coerceIn(0f, 1f) * 0.24f else 0f
                    val combined = maxOf(edgeNorm, silhouetteFill).coerceIn(0f, 1f)
                    val outAlpha = (combined * 255f).toInt()
                    outPixels[idx] = if (outAlpha > 16) {
                        Color.argb(outAlpha, tr, tg, tb)
                    } else {
                        Color.TRANSPARENT
                    }
                }
            }

            Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888).also { bmp ->
                RenderedIconCache.put(cacheKey, bmp)
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Plume-inspired duotone fallback for unthemed apps: fills the foreground silhouette
     * with the app's dominant accent color and draws bold double-line contours on top.
     */
    fun generatePlumeArt(
        packageName: String,
        drawable: Drawable,
        outlineColor: Int,
        accentColor: Int
    ): Bitmap? {
        val cacheKey = RenderedIconCache.key(packageName, RENDER_SIZE, "plume_fallback_${outlineColor}_$accentColor")
        RenderedIconCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        return try {
            val targetDrawable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
                drawable.foreground ?: drawable
            } else {
                drawable
            }
            val src = Bitmap.createBitmap(RENDER_SIZE, RENDER_SIZE, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(src)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable && targetDrawable === drawable.foreground) {
                val inset = (RENDER_SIZE * -0.18f).toInt()
                targetDrawable.setBounds(inset, inset, RENDER_SIZE - inset, RENDER_SIZE - inset)
            } else {
                val pad = (RENDER_SIZE * 0.08f).toInt()
                targetDrawable.setBounds(pad, pad, RENDER_SIZE - pad, RENDER_SIZE - pad)
            }
            targetDrawable.draw(canvas)

            val w = src.width
            val h = src.height
            val pixels = IntArray(w * h)
            src.getPixels(pixels, 0, w, 0, 0, w, h)
            src.recycle()

            val lum = FloatArray(w * h)
            val alpha = FloatArray(w * h)
            for (i in pixels.indices) {
                val p = pixels[i]
                val a = Color.alpha(p) / 255f
                alpha[i] = a
                lum[i] = (0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)) * a
            }

            val mag = FloatArray(w * h)
            var maxMag = 1f
            for (y in 1 until h - 1) {
                for (x in 1 until w - 1) {
                    val idx = y * w + x
                    val lGx = -lum[idx - w - 1] + lum[idx - w + 1] - 2f * lum[idx - 1] + 2f * lum[idx + 1] - lum[idx + w - 1] + lum[idx + w + 1]
                    val lGy = -lum[idx - w - 1] - 2f * lum[idx - w] - lum[idx - w + 1] + lum[idx + w - 1] + 2f * lum[idx + w] + lum[idx + w + 1]
                    val aGx = (-alpha[idx - w - 1] + alpha[idx - w + 1] - 2f * alpha[idx - 1] + 2f * alpha[idx + 1] - alpha[idx + w - 1] + alpha[idx + w + 1]) * 255f
                    val aGy = (-alpha[idx - w - 1] - 2f * alpha[idx - w] - alpha[idx - w + 1] + alpha[idx + w - 1] + 2f * alpha[idx + w] + alpha[idx + w + 1]) * 255f
                    val m = maxOf(sqrt(lGx * lGx + lGy * lGy), sqrt(aGx * aGx + aGy * aGy) * 1.15f)
                    mag[idx] = m
                    if (m > maxMag) maxMag = m
                }
            }

            val or = Color.red(outlineColor)
            val og = Color.green(outlineColor)
            val ob = Color.blue(outlineColor)
            val ar = Color.red(accentColor)
            val ag = Color.green(accentColor)
            val ab = Color.blue(accentColor)
            val lowCut = maxMag * 0.10f
            val highCut = maxMag * 0.30f
            val span = (highCut - lowCut).coerceAtLeast(1f)

            val outPixels = IntArray(w * h)
            for (y in 1 until h - 1) {
                for (x in 1 until w - 1) {
                    val idx = y * w + x
                    val localPeak = maxOf(
                        mag[idx],
                        mag[idx - 1] * 0.88f,
                        mag[idx + 1] * 0.88f,
                        mag[idx - w] * 0.88f,
                        mag[idx + w] * 0.88f
                    )
                    val edgeNorm = ((localPeak - lowCut) / span).coerceIn(0f, 1f)
                    if (edgeNorm > 0.35f) {
                        val oa = (edgeNorm * 255f).toInt().coerceIn(0, 255)
                        outPixels[idx] = Color.argb(oa, or, og, ob)
                    } else if (alpha[idx] > 0.45f) {
                        outPixels[idx] = Color.argb(215, ar, ag, ab)
                    } else {
                        outPixels[idx] = Color.TRANSPARENT
                    }
                }
            }

            Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888).also { bmp ->
                RenderedIconCache.put(cacheKey, bmp)
            }
        } catch (_: Throwable) {
            null
        }
    }
}
