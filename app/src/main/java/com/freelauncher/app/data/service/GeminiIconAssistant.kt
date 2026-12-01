package com.freelauncher.app.data.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import com.freelauncher.app.data.models.AppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class AiIconStyleRecipe(
    val packageName: String,
    val shape: String = "squircle", // "circle", "squircle", "rounded"
    val bgHex: String = "#1E293B",
    val bgEndHex: String = "#0F172A",
    val fgHex: String = "#E2E8F0",
    val borderHex: String = "#64748B",
    val monogram: String = "",
    val tintOriginalForeground: Boolean = true
)

data class IconPackStyleAnalysis(
    val dominantShape: String,
    val bgPrimaryHex: String,
    val bgSecondaryHex: String,
    val fgHex: String,
    val borderHex: String,
    val summary: String,
    val themedCount: Int,
    val unthemedApps: List<AppItem>
)

/**
 * Gemini-powered Icon Pack Assistant that inspects the active third-party icon pack's colors
 * and geometry, detects unthemed apps, synthesizes cohesive matching icon style recipes via Gemini
 * (with a deterministic local palette fallback), and renders cached BitmapDrawables.
 */
object GeminiIconAssistant {

    fun serializeRecipes(recipes: Map<String, AiIconStyleRecipe>): String {
        val arr = JSONArray()
        recipes.values.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("packageName", r.packageName)
                    put("shape", r.shape)
                    put("bgHex", r.bgHex)
                    put("bgEndHex", r.bgEndHex)
                    put("fgHex", r.fgHex)
                    put("borderHex", r.borderHex)
                    put("monogram", r.monogram)
                    put("tintOriginalForeground", r.tintOriginalForeground)
                }
            )
        }
        return arr.toString()
    }

    fun deserializeRecipes(raw: String?): Map<String, AiIconStyleRecipe> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val arr = JSONArray(raw)
            val map = linkedMapOf<String, AiIconStyleRecipe>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val pkg = o.optString("packageName").trim()
                if (pkg.isBlank()) continue
                map[pkg] = AiIconStyleRecipe(
                    packageName = pkg,
                    shape = o.optString("shape", "squircle"),
                    bgHex = o.optString("bgHex", "#1E293B"),
                    bgEndHex = o.optString("bgEndHex", "#0F172A"),
                    fgHex = o.optString("fgHex", "#E2E8F0"),
                    borderHex = o.optString("borderHex", "#64748B"),
                    monogram = o.optString("monogram", ""),
                    tintOriginalForeground = o.optBoolean("tintOriginalForeground", true)
                )
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun analyzeActiveIconPack(
        iconPackManager: IconPackManager,
        packPackage: String,
        installedApps: List<AppItem>
    ): IconPackStyleAnalysis = withContext(Dispatchers.Default) {
        val themed = mutableListOf<AppItem>()
        val unthemed = mutableListOf<AppItem>()
        for (app in installedApps) {
            if (packPackage.isNotBlank() && iconPackManager.isAppThemedInPack(app.packageName, packPackage)) {
                themed.add(app)
            } else {
                unthemed.add(app)
            }
        }

        // Sample up to 8 themed icons to extract average surface & accent colors
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var fgR = 0L
        var fgG = 0L
        var fgB = 0L
        var bgSamples = 0
        var fgSamples = 0
        var edgeTransparentCount = 0

        for (app in themed.take(8)) {
            val d = iconPackManager.getIconForApp(app.packageName, app.activityName, packPackage) ?: continue
            val bmp = drawableToSmallBitmap(d, 24) ?: continue
            // Sample corners vs center to detect shape & foreground/background tones
            val corner = bmp.getPixel(1, 1)
            if (Color.alpha(corner) < 40) edgeTransparentCount++

            for (y in 2 until 22 step 3) {
                for (x in 2 until 22 step 3) {
                    val px = bmp.getPixel(x, y)
                    val a = Color.alpha(px)
                    if (a < 100) continue
                    val lum = (0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px))
                    if (lum > 140f) {
                        fgR += Color.red(px); fgG += Color.green(px); fgB += Color.blue(px); fgSamples++
                    } else {
                        rSum += Color.red(px); gSum += Color.green(px); bSum += Color.blue(px); bgSamples++
                    }
                }
            }
        }

        val bgPrimary = if (bgSamples > 0) {
            Color.rgb((rSum / bgSamples).toInt().coerceIn(14, 210), (gSum / bgSamples).toInt().coerceIn(14, 210), (bSum / bgSamples).toInt().coerceIn(18, 225))
        } else Color.rgb(26, 34, 50)

        val fgColor = if (fgSamples > 0) {
            Color.rgb((fgR / fgSamples).toInt().coerceIn(155, 255), (fgG / fgSamples).toInt().coerceIn(155, 255), (fgB / fgSamples).toInt().coerceIn(155, 255))
        } else Color.rgb(232, 240, 254)

        val bgDark = Color.rgb(
            (Color.red(bgPrimary) * 0.72f).toInt().coerceAtLeast(8),
            (Color.green(bgPrimary) * 0.72f).toInt().coerceAtLeast(10),
            (Color.blue(bgPrimary) * 0.78f).toInt().coerceAtLeast(14)
        )
        val borderColor = Color.rgb(
            ((Color.red(fgColor) + Color.red(bgPrimary)) / 2).coerceIn(80, 235),
            ((Color.green(fgColor) + Color.green(bgPrimary)) / 2).coerceIn(80, 235),
            ((Color.blue(fgColor) + Color.blue(bgPrimary)) / 2).coerceIn(90, 245)
        )
        val shape = if (edgeTransparentCount >= 3) "circle" else "squircle"
        val bgHex = toHex(bgPrimary)
        val bgEndHex = toHex(bgDark)
        val fgHex = toHex(fgColor)
        val borderHex = toHex(borderColor)

        val summary = "Shape=$shape, Fill=$bgHex->$bgEndHex, Foreground=$fgHex, Rim=$borderHex (${themed.size}/${installedApps.size} themed natively)"
        IconPackStyleAnalysis(
            dominantShape = shape,
            bgPrimaryHex = bgHex,
            bgSecondaryHex = bgEndHex,
            fgHex = fgHex,
            borderHex = borderHex,
            summary = summary,
            themedCount = themed.size,
            unthemedApps = unthemed
        )
    }

    suspend fun generateMatchingIconsForUnthemed(
        apiKey: String,
        packName: String,
        analysis: IconPackStyleAnalysis
    ): Map<String, AiIconStyleRecipe> = withContext(Dispatchers.IO) {
        val targets = analysis.unthemedApps.take(40)
        if (targets.isEmpty()) return@withContext emptyMap()

        if (apiKey.isNotBlank()) {
            try {
                val appListDesc = targets.joinToString("\n") { "${it.packageName} | ${it.label}" }
                val prompt = """
                    You are an Android Icon Pack Designer matching unthemed apps to the active icon pack "$packName".
                    Sampled style profile: ${analysis.summary}
                    For each unthemed app below, produce a cohesive style JSON object with:
                    - "packageName": exact package string
                    - "shape": "${analysis.dominantShape}"
                    - "bgHex": "#RRGGBB" harmonizing closely with ${analysis.bgPrimaryHex}
                    - "bgEndHex": "#RRGGBB" subtle darker shade harmonizing with ${analysis.bgSecondaryHex}
                    - "fgHex": "#RRGGBB" crisp foreground tint harmonizing with ${analysis.fgHex}
                    - "borderHex": "#RRGGBB" subtle rim harmonizing with ${analysis.borderHex}
                    - "monogram": 1-2 uppercase letters fallback
                    - "tintOriginalForeground": true
                    Return ONLY a JSON array of objects, zero markdown.
                    Apps:
                    $appListDesc
                """.trimIndent()

                val rawJson = requestGeminiText(apiKey, prompt)
                if (!rawJson.isNullOrBlank()) {
                    val cleaned = rawJson.trim()
                        .removePrefix("```json")
                        .removePrefix("```")
                        .removeSuffix("```")
                        .trim()
                    val parsed = deserializeRecipes(cleaned)
                    if (parsed.isNotEmpty()) {
                        // Fill any missed targets cleanly with deterministic match
                        val merged = linkedMapOf<String, AiIconStyleRecipe>()
                        for (app in targets) {
                            merged[app.packageName] = parsed[app.packageName]
                                ?: deterministicRecipe(app, analysis)
                        }
                        return@withContext merged
                    }
                }
            } catch (_: Exception) {
                // Fall back to deterministic palette recipe below
            }
        }

        targets.associate { app -> app.packageName to deterministicRecipe(app, analysis) }
    }

    private fun deterministicRecipe(app: AppItem, analysis: IconPackStyleAnalysis): AiIconStyleRecipe {
        val monogram = app.label.trim().split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.take(1).uppercase(Locale.ROOT) }
            .ifBlank { app.label.take(2).uppercase(Locale.ROOT) }
        return AiIconStyleRecipe(
            packageName = app.packageName,
            shape = analysis.dominantShape,
            bgHex = analysis.bgPrimaryHex,
            bgEndHex = analysis.bgSecondaryHex,
            fgHex = analysis.fgHex,
            borderHex = analysis.borderHex,
            monogram = monogram,
            tintOriginalForeground = true
        )
    }

    fun renderAiStyledIconDrawable(
        context: Context,
        recipe: AiIconStyleRecipe,
        originalDrawable: Drawable?
    ): Drawable {
        val size = 192
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgStart = parseHex(recipe.bgHex, Color.rgb(28, 36, 54))
        val bgEnd = parseHex(recipe.bgEndHex, Color.rgb(15, 20, 32))
        val fgColor = parseHex(recipe.fgHex, Color.rgb(232, 240, 254))
        val borderColor = parseHex(recipe.borderHex, Color.rgb(120, 145, 190))

        val rect = RectF(6f, 6f, size - 6f, size - 6f)
        val radius = when (recipe.shape.lowercase(Locale.ROOT)) {
            "circle" -> size / 2f
            "rounded" -> 34f
            else -> 48f
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), bgStart, bgEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.2f
            color = Color.argb(145, Color.red(borderColor), Color.green(borderColor), Color.blue(borderColor))
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        if (originalDrawable != null) {
            val fgSize = (size * 0.56f).toInt()
            val pad = (size - fgSize) / 2
            val fgBmp = drawableToSmallBitmap(originalDrawable, fgSize)
            if (fgBmp != null) {
                val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    if (recipe.tintOriginalForeground) {
                        colorFilter = PorterDuffColorFilter(fgColor, PorterDuff.Mode.SRC_ATOP)
                    }
                }
                canvas.drawBitmap(fgBmp, pad.toFloat(), pad.toFloat(), fgPaint)
                return BitmapDrawable(context.resources, bmp)
            }
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            textSize = 64f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val y = size / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(recipe.monogram.ifBlank { "A" }, size / 2f, y, textPaint)
        return BitmapDrawable(context.resources, bmp)
    }

    private fun drawableToSmallBitmap(drawable: Drawable, targetPx: Int): Bitmap? {
        return try {
            val bmp = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, targetPx, targetPx)
            drawable.draw(canvas)
            bmp
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseHex(hex: String, fallback: Int): Int = try {
        Color.parseColor(if (hex.startsWith("#")) hex else "#$hex")
    } catch (_: Exception) {
        fallback
    }

    private fun toHex(color: Int): String = String.format(Locale.US, "#%06X", 0xFFFFFF and color)

    private fun requestGeminiText(apiKey: String, prompt: String): String? {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=${apiKey.trim()}")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            connectTimeout = 10000
            readTimeout = 15000
            doOutput = true
        }
        val body = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(
                    JSONObject().put("text", prompt)
                ))
            ))
        }.toString()
        OutputStreamWriter(conn.outputStream).use { it.write(body) }
        if (conn.responseCode !in 200..299) return null
        val resp = conn.inputStream.bufferedReader().readText()
        val json = JSONObject(resp)
        return json.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?.optJSONObject(0)
            ?.optString("text")
    }
}
