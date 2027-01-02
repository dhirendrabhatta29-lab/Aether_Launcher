package com.freelauncher.app.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.freelauncher.app.data.service.HtmlWidgetItem
import com.freelauncher.app.data.service.HtmlWidgetStore
import com.freelauncher.app.ui.theme.LiquidGlassPreset
import com.freelauncher.app.ui.theme.LocalLiquidGlassPreset
import com.freelauncher.app.ui.util.BikramSambatCalendar
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.viewmodel.LauncherUiState
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

private fun buildLiveWidgetJson(
    isDark: Boolean,
    state: LauncherUiState
): String {
    val now = Date()
    val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
    val dateStr = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now)
    val bs = BikramSambatCalendar.todayBs()
    val bsStr = "${bs.day} ${bs.monthName}, ${bs.year}"
    return JSONObject().apply {
        put("dark", isDark)
        put("now", now.time)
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

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun HtmlWidgetCard(
    item: HtmlWidgetItem,
    state: LauncherUiState,
    heightDp: Int,
    modifier: Modifier = Modifier,
    isPreview: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val glassPreset = LocalLiquidGlassPreset.current
    val isM3Expressive = glassPreset == LiquidGlassPreset.M3_EXPRESSIVE
    val m3Palette = LocalWidgetM3Palette.current ?: remember(cs, isDark) {
        resolveWidgetM3Palette("", cs, isDark)
    }
    val resolvedPrimary = LocalWidgetAccentOverride.current ?: m3Palette.accent
    val customFontPath by HtmlWidgetStore.customFontPath.collectAsState()

    var minuteTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(item.id, isPreview) {
        if (!isPreview) {
            while (true) {
                delay(60_000L)
                minuteTick++
            }
        }
    }

    val cssVars = remember(cs, isDark, isM3Expressive, m3Palette, resolvedPrimary) {
        val containerHigh = if (isM3Expressive) m3Palette.container else cs.surfaceContainerHigh.copy(alpha = 0.88f)
        val onSurf = if (isM3Expressive) m3Palette.onContainer else cs.onSurface
        val onSurfVar = if (isM3Expressive) m3Palette.onContainerVariant else cs.onSurfaceVariant
        val outlineVar = if (isM3Expressive) {
            cs.outlineVariant.copy(alpha = if (isDark) 0.24f else 0.35f)
        } else {
            cs.outlineVariant.copy(alpha = 0.45f)
        }
        mapOf(
            "--sys-primary" to resolvedPrimary.toCssHexOrRgba(),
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
            "--sys-on-surface" to onSurf.toCssHexOrRgba(),
            "--sys-surface-variant" to cs.surfaceVariant.toCssHexOrRgba(),
            "--sys-on-surface-variant" to onSurfVar.toCssHexOrRgba(),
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

    val liveJson = remember(isDark, state.batteryLevel, state.isBatteryCharging, state.weatherText, state.temperatureUnit, minuteTick) {
        buildLiveWidgetJson(isDark, state)
    }

    val docTemplateKey = remember(item.htmlCode, cssVars, isDark, customFontPath) {
        listOf(item.htmlCode, cssVars, isDark, customFontPath)
    }
    val renderedDoc = remember(docTemplateKey) {
        HtmlWidgetStore.buildRenderedDocument(
            htmlCode = item.htmlCode,
            cssVars = cssVars,
            widgetJson = liveJson,
            isDark = isDark,
            hasCustomFont = customFontPath.isNotBlank()
        )
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(lifecycleOwner, webViewRef) {
        val wv = webViewRef
        if (wv == null) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        wv.onResume()
                        wv.resumeTimers()
                        wv.invalidate()
                        wv.evaluateJavascript("window.AetherUpdate && window.AetherUpdate(${buildLiveWidgetJson(isDark, state)});", null)
                    }
                    Lifecycle.Event.ON_PAUSE,
                    Lifecycle.Event.ON_STOP -> {
                        wv.onPause()
                        wv.pauseTimers()
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    LaunchedEffect(liveJson, webViewRef) {
        webViewRef?.evaluateJavascript("window.AetherUpdate && window.AetherUpdate($liveJson);", null)
    }

    val cornerDp = if (isM3Expressive) 28.dp else 26.dp
    val shape = remember(cornerDp) { RoundedCornerShape(cornerDp) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(shape)
            .then(
                if (isM3Expressive) {
                    Modifier
                        .background(m3Palette.container, shape)
                        .border(0.75.dp, cs.outlineVariant.copy(alpha = if (isDark) 0.24f else 0.35f), shape)
                } else Modifier
            )
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                var downX = 0f
                var downY = 0f
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    setLayerType(View.LAYER_TYPE_NONE, null)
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
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val url = request?.url?.toString().orEmpty()
                            val corsHeaders = mapOf("Access-Control-Allow-Origin" to "*")
                            if (url == "https://localhost/fonts/google-sans-flex.woff2") {
                                return try {
                                    WebResourceResponse(
                                        "font/woff2",
                                        null,
                                        200,
                                        "OK",
                                        corsHeaders,
                                        ctx.assets.open("fonts/google-sans-flex.woff2")
                                    )
                                } catch (_: Exception) {
                                    null
                                }
                            }
                            if (url == "https://localhost/fonts/custom-font") {
                                val path = HtmlWidgetStore.customFontPath.value
                                val file = if (path.isNotBlank()) File(path) else null
                                if (file != null && file.exists()) {
                                    val mime = when (file.extension.lowercase()) {
                                        "woff2" -> "font/woff2"
                                        "woff" -> "font/woff"
                                        "otf" -> "font/otf"
                                        else -> "font/ttf"
                                    }
                                    return try {
                                        WebResourceResponse(
                                            mime,
                                            null,
                                            200,
                                            "OK",
                                            corsHeaders,
                                            FileInputStream(file)
                                        )
                                    } catch (_: Exception) {
                                        null
                                    }
                                }
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            view?.evaluateJavascript("window.AetherUpdate && window.AetherUpdate(${buildLiveWidgetJson(isDark, state)});", null)
                        }
                    }
                    setOnTouchListener { v, ev ->
                        when (ev.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                downX = ev.x
                                downY = ev.y
                            }
                            MotionEvent.ACTION_MOVE -> {
                                val dx = kotlin.math.abs(ev.x - downX)
                                val dy = kotlin.math.abs(ev.y - downY)
                                if (dy > 14f || dx > 14f) {
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                            }
                        }
                        false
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
                    resumeTimers()
                    webViewRef = this
                }
            },
            update = { webView ->
                webViewRef = webView
                val previous = webView.tag as? String
                if (previous != renderedDoc) {
                    webView.tag = renderedDoc
                    webView.loadDataWithBaseURL("https://localhost/", renderedDoc, "text/html; charset=utf-8", "UTF-8", null)
                }
            },
            onRelease = { webView ->
                if (webViewRef === webView) webViewRef = null
                webView.stopLoading()
                webView.destroy()
            }
        )

        if (!isPreview && item.launchAppPackage.isNotBlank()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        LauncherHaptics.playClick(context)
                        try {
                            val launch = context.packageManager.getLaunchIntentForPackage(item.launchAppPackage)
                            if (launch != null) {
                                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(launch)
                            }
                        } catch (_: Exception) {}
                    }
            )
        }
    }
}
