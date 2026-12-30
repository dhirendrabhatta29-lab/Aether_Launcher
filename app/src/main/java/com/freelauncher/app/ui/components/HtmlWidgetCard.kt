package com.freelauncher.app.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.util.LruCache
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.freelauncher.app.data.service.HtmlWidgetItem
import com.freelauncher.app.data.service.HtmlWidgetStore
import com.freelauncher.app.ui.theme.LiquidGlassPreset
import com.freelauncher.app.ui.theme.LocalLiquidGlassPreset
import com.freelauncher.app.ui.util.BikramSambatCalendar
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.viewmodel.LauncherUiState
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private object HtmlWidgetSnapshotCache {
    private val cache = LruCache<String, ImageBitmap>(24)
    private val latestById = ConcurrentHashMap<String, ImageBitmap>()

    fun get(key: String): ImageBitmap? = cache.get(key)

    fun getLatest(id: String): ImageBitmap? = latestById[id]

    fun put(id: String, key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
        latestById[id] = bitmap
    }
}

private fun Color.toCssHexOrRgba(): String {
    val argb = this.toArgb()
    val a = (argb ushr 24) and 0xFF
    val r = (argb ushr 16) and 0xFF
    val g = (argb ushr 8) and 0xFF
    val b = argb and 0xFF
    return if (a == 255) {
        String.format(Locale.US, "#%02x%02x%02x", r, g, b)
    } else {
        String.format(Locale.US, "rgba(%d,%d,%d,%.3f)", r, g, b, a / 255f)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlWidgetCard(
    item: HtmlWidgetItem,
    state: LauncherUiState,
    heightDp: Int,
    modifier: Modifier = Modifier,
    isPreview: Boolean = false
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val glassPreset = LocalLiquidGlassPreset.current
    val isM3Expressive = glassPreset == LiquidGlassPreset.M3_EXPRESSIVE

    var minuteTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(item.id, isPreview) {
        if (!isPreview) {
            while (true) {
                delay(60_000L)
                minuteTick++
            }
        }
    }

    val cssVars = remember(cs, isDark, isM3Expressive) {
        val containerHigh = if (isM3Expressive) {
            if (isDark) lerp(Color(0xFF10131A), cs.primary, 0.16f)
            else lerp(cs.surfaceContainerHigh, cs.primary, 0.12f)
        } else {
            cs.surfaceContainerHigh.copy(alpha = 0.88f)
        }
        val outlineVar = if (isM3Expressive) {
            cs.primary.copy(alpha = if (isDark) 0.24f else 0.18f)
        } else {
            cs.outlineVariant.copy(alpha = 0.45f)
        }
        mapOf(
            "--sys-primary" to cs.primary.toCssHexOrRgba(),
            "--sys-on-primary" to cs.onPrimary.toCssHexOrRgba(),
            "--sys-primary-container" to cs.primaryContainer.toCssHexOrRgba(),
            "--sys-on-primary-container" to cs.onPrimaryContainer.toCssHexOrRgba(),
            "--sys-secondary" to cs.secondary.toCssHexOrRgba(),
            "--sys-on-secondary" to cs.onSecondary.toCssHexOrRgba(),
            "--sys-secondary-container" to cs.secondaryContainer.toCssHexOrRgba(),
            "--sys-on-secondary-container" to cs.onSecondaryContainer.toCssHexOrRgba(),
            "--sys-tertiary" to cs.tertiary.toCssHexOrRgba(),
            "--sys-on-tertiary" to cs.onTertiary.toCssHexOrRgba(),
            "--sys-surface" to cs.surface.toCssHexOrRgba(),
            "--sys-on-surface" to cs.onSurface.toCssHexOrRgba(),
            "--sys-surface-variant" to cs.surfaceVariant.toCssHexOrRgba(),
            "--sys-on-surface-variant" to cs.onSurfaceVariant.toCssHexOrRgba(),
            "--sys-surface-container-lowest" to cs.surfaceContainerLowest.toCssHexOrRgba(),
            "--sys-surface-container-low" to cs.surfaceContainerLow.toCssHexOrRgba(),
            "--sys-surface-container" to cs.surfaceContainer.toCssHexOrRgba(),
            "--sys-surface-container-high" to containerHigh.toCssHexOrRgba(),
            "--sys-surface-container-highest" to cs.surfaceContainerHighest.toCssHexOrRgba(),
            "--sys-outline" to cs.outline.toCssHexOrRgba(),
            "--sys-outline-variant" to outlineVar.toCssHexOrRgba(),
            "--sys-on-wallpaper" to "#ffffff",
            "--sys-on-wallpaper-variant" to "rgba(255,255,255,0.72)",
            "--sys-wallpaper-shadow" to "rgba(0,0,0,0.45)",
            "--sys-widget-radius" to if (isM3Expressive) "28px" else "26px",
            "--sys-widget-inner-radius" to "14px"
        )
    }

    val now = remember(item.updatedAtMs, state.batteryLevel, state.weatherText, minuteTick) { Date() }
    val timeStr = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(now) }
    val dateStr = remember(now) { SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now) }
    val bsStr = remember(now) {
        val bs = BikramSambatCalendar.todayBs()
        "${bs.day} ${bs.monthName}, ${bs.year}"
    }

    val widgetJson = remember(isDark, timeStr, dateStr, bsStr, state.batteryLevel, state.isBatteryCharging, state.weatherText, state.temperatureUnit) {
        JSONObject().apply {
            put("dark", isDark)
            put("now", System.currentTimeMillis())
            put("time", timeStr)
            put("date", dateStr)
            put("bsDate", bsStr)
            put("battery", JSONObject().apply {
                put("level", state.batteryLevel)
                put("charging", state.isBatteryCharging)
            })
            put("weather", JSONObject().apply {
                put("text", state.weatherText ?: if (state.temperatureUnit == "C") "22°C Clear" else "72°F Clear")
                put("unit", state.temperatureUnit)
            })
        }.toString()
    }

    val renderedDoc = remember(item.htmlCode, cssVars, widgetJson, isDark) {
        HtmlWidgetStore.buildRenderedDocument(
            htmlCode = item.htmlCode,
            cssVars = cssVars,
            widgetJson = widgetJson,
            isDark = isDark
        )
    }

    val cornerDp = if (isM3Expressive) 28.dp else 26.dp
    val shape = remember(cornerDp) { RoundedCornerShape(cornerDp) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(shape)
            .then(
                if (isM3Expressive) {
                    Modifier
                        .background(
                            if (isDark) lerp(Color(0xFF10131A), cs.primary, 0.16f)
                            else lerp(cs.surfaceContainerHigh, cs.primary, 0.12f),
                            shape
                        )
                        .border(1.dp, cs.primary.copy(alpha = if (isDark) 0.24f else 0.18f), shape)
                } else Modifier
            )
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.roundToPx().coerceAtLeast(1) }
        val heightPx = with(density) { heightDp.dp.roundToPx().coerceAtLeast(1) }
        val cacheKey = remember(item.id, widthPx, heightPx, renderedDoc) {
            "${item.id}:${widthPx}x${heightPx}:${renderedDoc.hashCode()}"
        }

        var snapshot by remember(item.id) { mutableStateOf(HtmlWidgetSnapshotCache.getLatest(item.id)) }
        var needsRender by remember(cacheKey) {
            val cached = HtmlWidgetSnapshotCache.get(cacheKey)
            if (cached != null) {
                snapshot = cached
                mutableStateOf(false)
            } else {
                mutableStateOf(true)
            }
        }

        snapshot?.let { bmp ->
            Image(
                bitmap = bmp,
                contentDescription = item.name,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (needsRender) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (snapshot == null) 1f else 0f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false
                        overScrollMode = View.OVER_SCROLL_NEVER
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadsImagesAutomatically = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                val wv = view ?: return
                                fun capture(attempt: Int) {
                                    if (!needsRender) return
                                    val w = wv.width.takeIf { it > 0 } ?: widthPx
                                    val h = wv.height.takeIf { it > 0 } ?: heightPx
                                    if ((wv.width <= 0 || wv.height <= 0) && attempt < 2) {
                                        wv.postDelayed({ capture(attempt + 1) }, 450L)
                                        return
                                    }
                                    try {
                                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                        val canvas = Canvas(bmp)
                                        wv.draw(canvas)
                                        val img = bmp.asImageBitmap()
                                        HtmlWidgetSnapshotCache.put(item.id, cacheKey, img)
                                        snapshot = img
                                        needsRender = false
                                    } catch (_: Throwable) {
                                        needsRender = false
                                    }
                                }
                                wv.postDelayed({ capture(0) }, 350L)
                            }
                        }
                        addJavascriptInterface(object {
                            @JavascriptInterface
                            fun onAction(action: String?) {
                                val act = action?.trim().orEmpty()
                                if (act.isBlank() || isPreview) return
                                post {
                                    try {
                                        when {
                                            act.startsWith("app:") -> {
                                                val pkg = act.removePrefix("app:").trim()
                                                val launch = ctx.packageManager.getLaunchIntentForPackage(pkg)
                                                if (launch != null) {
                                                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    ctx.startActivity(launch)
                                                }
                                            }
                                            act.startsWith("url:") -> {
                                                val url = act.removePrefix("url:").trim()
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                                ctx.startActivity(intent)
                                            }
                                        }
                                    } catch (_: Exception) {}
                                }
                            }
                        }, "AetherBridge")
                        onResume()
                    }
                },
                update = { webView ->
                    val previous = webView.tag as? String
                    if (previous != renderedDoc) {
                        webView.tag = renderedDoc
                        webView.loadDataWithBaseURL("https://localhost/", renderedDoc, "text/html; charset=utf-8", "UTF-8", null)
                    }
                },
                onRelease = { webView ->
                    webView.stopLoading()
                    webView.destroy()
                }
            )
        }

        if (!isPreview) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (item.launchAppPackage.isNotBlank()) {
                            LauncherHaptics.playClick(context)
                            try {
                                val launch = context.packageManager.getLaunchIntentForPackage(item.launchAppPackage)
                                if (launch != null) {
                                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(launch)
                                }
                            } catch (_: Exception) {}
                        } else {
                            LauncherHaptics.playTick(context)
                            minuteTick++
                        }
                    }
            )
        }
    }
}
