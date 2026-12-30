package com.freelauncher.app.data.service

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class HtmlWidgetItem(
    val id: String,
    val name: String,
    val htmlCode: String,
    val showInSelector: Boolean = true,
    val launchAppPackage: String = "",
    val defaultColSpan: Int = 100,
    val defaultRowSpan: Int = 34,
    val updatedAtMs: Long = System.currentTimeMillis()
)

object HtmlWidgetStore {
    private const val PREFS_NAME = "aether_html_widgets_v1"
    private const val KEY_WIDGETS_JSON = "widgets_json"
    private const val KEY_SEEDED = "seeded_v1"
    private const val KEY_CUSTOM_FONT_PATH = "custom_font_path"
    private const val KEY_CUSTOM_FONT_NAME = "custom_font_name"

    private val _widgets = MutableStateFlow<List<HtmlWidgetItem>>(emptyList())
    val widgets: StateFlow<List<HtmlWidgetItem>> = _widgets.asStateFlow()

    private val _customFontPath = MutableStateFlow("")
    val customFontPath: StateFlow<String> = _customFontPath.asStateFlow()

    private val _customFontName = MutableStateFlow("")
    val customFontName: StateFlow<String> = _customFontName.asStateFlow()

    @Volatile
    private var loaded = false

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (loaded) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_WIDGETS_JSON, null)
        val seeded = prefs.getBoolean(KEY_SEEDED, false)
        val list = if (!raw.isNullOrBlank()) {
            parseFromJson(raw)
        } else if (!seeded) {
            val defaults = defaultTemplates()
            prefs.edit()
                .putBoolean(KEY_SEEDED, true)
                .putString(KEY_WIDGETS_JSON, serializeToJson(defaults))
                .apply()
            defaults
        } else {
            emptyList()
        }
        _widgets.value = list
        val savedFont = prefs.getString(KEY_CUSTOM_FONT_PATH, "").orEmpty()
        if (savedFont.isNotBlank() && File(savedFont).exists()) {
            _customFontPath.value = savedFont
            _customFontName.value = prefs.getString(KEY_CUSTOM_FONT_NAME, File(savedFont).name).orEmpty()
        } else {
            _customFontPath.value = ""
            _customFontName.value = ""
        }
        loaded = true
    }

    fun setCustomFont(context: Context, uri: Uri): Boolean {
        ensureLoaded(context)
        return try {
            var displayName = "Custom Font"
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) displayName = cursor.getString(idx) ?: displayName
                }
            }
            val ext = displayName.substringAfterLast('.', "ttf").lowercase().takeIf { it in setOf("ttf", "otf", "woff2", "woff") } ?: "ttf"
            val dir = File(context.filesDir, "html_widget_fonts").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val dest = File(dir, "custom_font.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return false
            if (dest.length() == 0L) return false
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putString(KEY_CUSTOM_FONT_PATH, dest.absolutePath)
                .putString(KEY_CUSTOM_FONT_NAME, displayName)
                .apply()
            _customFontPath.value = dest.absolutePath
            _customFontName.value = displayName
            true
        } catch (_: Exception) {
            false
        }
    }

    fun clearCustomFont(context: Context) {
        ensureLoaded(context)
        val dir = File(context.filesDir, "html_widget_fonts")
        dir.listFiles()?.forEach { it.delete() }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_CUSTOM_FONT_PATH)
            .remove(KEY_CUSTOM_FONT_NAME)
            .apply()
        _customFontPath.value = ""
        _customFontName.value = ""
    }

    fun upsert(context: Context, item: HtmlWidgetItem) {
        ensureLoaded(context)
        val cleanId = item.id.ifBlank { "hw_${UUID.randomUUID().toString().take(8)}" }
        val updated = item.copy(
            id = cleanId,
            name = item.name.trim().ifBlank { "HTML Widget" },
            updatedAtMs = System.currentTimeMillis()
        )
        val current = _widgets.value.toMutableList()
        val idx = current.indexOfFirst { it.id == cleanId }
        if (idx >= 0) {
            current[idx] = updated
        } else {
            current.add(0, updated)
        }
        persist(context, current)
    }

    fun delete(context: Context, id: String) {
        ensureLoaded(context)
        val next = _widgets.value.filterNot { it.id == id }
        persist(context, next)
    }

    fun setShowInSelector(context: Context, id: String, show: Boolean) {
        ensureLoaded(context)
        val next = _widgets.value.map {
            if (it.id == id) it.copy(showInSelector = show, updatedAtMs = System.currentTimeMillis()) else it
        }
        persist(context, next)
    }

    fun setLaunchApp(context: Context, id: String, packageName: String) {
        ensureLoaded(context)
        val next = _widgets.value.map {
            if (it.id == id) it.copy(launchAppPackage = packageName.trim(), updatedAtMs = System.currentTimeMillis()) else it
        }
        persist(context, next)
    }

    fun findById(id: String): HtmlWidgetItem? = _widgets.value.firstOrNull { it.id == id }

    private fun persist(context: Context, list: List<HtmlWidgetItem>) {
        _widgets.value = list
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_SEEDED, true)
            .putString(KEY_WIDGETS_JSON, serializeToJson(list))
            .apply()
    }

    internal fun serializeToJson(list: List<HtmlWidgetItem>): String {
        val arr = JSONArray()
        for (item in list) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("htmlCode", item.htmlCode)
                put("showInSelector", item.showInSelector)
                put("launchAppPackage", item.launchAppPackage)
                put("defaultColSpan", item.defaultColSpan)
                put("defaultRowSpan", item.defaultRowSpan)
                put("updatedAtMs", item.updatedAtMs)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    internal fun parseFromJson(raw: String): List<HtmlWidgetItem> {
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isBlank()) continue
                    add(
                        HtmlWidgetItem(
                            id = id,
                            name = obj.optString("name", "HTML Widget"),
                            htmlCode = obj.optString("htmlCode", ""),
                            showInSelector = obj.optBoolean("showInSelector", true),
                            launchAppPackage = obj.optString("launchAppPackage", ""),
                            defaultColSpan = obj.optInt("defaultColSpan", 100).coerceIn(20, 100),
                            defaultRowSpan = obj.optInt("defaultRowSpan", 34).coerceIn(14, 100),
                            updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun stripMarkdownFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        if (firstNewline < 0) return trimmed
        val body = trimmed.substring(firstNewline + 1)
        val lastFence = body.lastIndexOf("```")
        return if (lastFence >= 0) body.substring(0, lastFence).trim() else body.trim()
    }

    fun buildRenderedDocument(
        htmlCode: String,
        cssVars: Map<String, String>,
        widgetJson: String,
        isDark: Boolean,
        hasCustomFont: Boolean = false
    ): String {
        val varsCss = cssVars.entries.joinToString("\n") { (k, v) -> "  $k: $v;" }
        val colorScheme = if (isDark) "dark" else "light"
        val trimmed = stripMarkdownFences(htmlCode)
        val isFullDoc = trimmed.contains("<html", ignoreCase = true) || trimmed.contains("<!doctype", ignoreCase = true)
        val customFontCss = if (hasCustomFont) {
            """
              @font-face {
                font-family: "AetherCustomFont";
                src: url("https://localhost/fonts/custom-font");
                font-weight: 100 900;
                font-display: swap;
              }
            """.trimIndent()
        } else ""
        val defaultFontFamily = if (hasCustomFont) {
            "\"AetherCustomFont\", \"Google Sans Flex\", \"Google Sans Rounded\", -apple-system, BlinkMacSystemFont, \"Roboto\", sans-serif"
        } else {
            "\"Google Sans Flex\", \"Google Sans Rounded\", -apple-system, BlinkMacSystemFont, \"Roboto\", sans-serif"
        }
        val baseBodyCss = if (isFullDoc) {
            """
              html, body {
                margin: 0;
                padding: 0;
                width: 100%;
                min-height: 100%;
                font-family: $defaultFontFamily;
                -webkit-tap-highlight-color: transparent;
              }
            """.trimIndent()
        } else {
            """
              html, body {
                margin: 0;
                padding: 0;
                width: 100%;
                height: 100%;
                background: transparent !important;
                overflow: hidden;
                box-sizing: border-box;
                font-family: $defaultFontFamily;
                -webkit-tap-highlight-color: transparent;
                user-select: none;
              }
            """.trimIndent()
        }
        val injectedHead = """
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            <meta name="color-scheme" content="$colorScheme">
            <style id="aether-ginko-vars">
              @font-face {
                font-family: "Google Sans Flex";
                src: url("https://localhost/fonts/google-sans-flex.woff2") format("woff2");
                font-weight: 100 900;
                font-display: swap;
              }
              @font-face {
                font-family: "Google Sans Rounded";
                src: url("https://localhost/fonts/google-sans-flex.woff2") format("woff2");
                font-weight: 100 900;
                font-display: swap;
              }
              @font-face {
                font-family: "Google Sans";
                src: url("https://localhost/fonts/google-sans-flex.woff2") format("woff2");
                font-weight: 100 900;
                font-display: swap;
              }
              $customFontCss
              :root {
            $varsCss
                color-scheme: $colorScheme;
              }
              $baseBodyCss
              ${if (hasCustomFont) "body, body * { font-family: \"AetherCustomFont\", inherit !important; }" else ""}
              *, *::before, *::after {
                box-sizing: border-box;
              }
            </style>
            <script>
              window.widget = $widgetJson;
              window.AetherUpdate = function(next) {
                if (next) window.widget = next;
                var w = window.widget || {};
                document.querySelectorAll('[data-widget-value]').forEach(function(el) {
                  var key = el.getAttribute('data-widget-value');
                  if (key === 'battery' && w.battery) {
                    el.textContent = (w.battery.charging ? '⚡ ' : '') + w.battery.level + '%';
                  } else if (key === 'time') {
                    el.textContent = w.time || '';
                  } else if (key === 'date') {
                    el.textContent = w.date || '';
                  } else if (key === 'bsDate') {
                    el.textContent = w.bsDate || '';
                  } else if (key === 'weather' && w.weather) {
                    el.textContent = w.weather.text || '';
                  }
                });
              };
              document.addEventListener('DOMContentLoaded', function() {
                window.AetherUpdate(window.widget);
                document.querySelectorAll('[data-action]').forEach(function(el) {
                  el.style.cursor = 'pointer';
                  el.addEventListener('click', function(ev) {
                    var action = el.getAttribute('data-action');
                    if (action && window.AetherBridge && window.AetherBridge.onAction) {
                      ev.stopPropagation();
                      window.AetherBridge.onAction(action);
                    }
                  });
                });
              });
            </script>
        """.trimIndent()

        return if (isFullDoc) {
            when {
                trimmed.contains("</head>", ignoreCase = true) ->
                    trimmed.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), "$injectedHead\n</head>")
                trimmed.contains("<body", ignoreCase = true) ->
                    trimmed.replaceFirst(Regex("<body", RegexOption.IGNORE_CASE), "<head>$injectedHead</head>\n<body")
                else ->
                    "<!DOCTYPE html><html><head>$injectedHead</head><body>$trimmed</body></html>"
            }
        } else {
            """
            <!DOCTYPE html>
            <html>
            <head>$injectedHead</head>
            <body>$trimmed</body>
            </html>
            """.trimIndent()
        }
    }

    private fun defaultTemplates(): List<HtmlWidgetItem> = listOf(
        HtmlWidgetItem(
            id = "ginko_clock_battery",
            name = "Minimal Clock & Battery",
            showInSelector = true,
            launchAppPackage = "",
            defaultColSpan = 100,
            defaultRowSpan = 30,
            htmlCode = """
                <div style="height:100%;width:100%;padding:16px 18px;border-radius:var(--sys-widget-radius);background:var(--sys-surface-container-high);color:var(--sys-on-surface);display:flex;align-items:center;justify-content:space-between;border:1px solid var(--sys-outline-variant);">
                  <div>
                    <div data-widget-value="time" style="font-size:34px;font-weight:700;letter-spacing:-1px;line-height:1.05;">--:--</div>
                    <div data-widget-value="date" style="font-size:12px;color:var(--sys-on-surface-variant);margin-top:4px;font-weight:500;">Today</div>
                  </div>
                  <div style="text-align:right;">
                    <div style="display:inline-block;padding:6px 12px;border-radius:999px;background:var(--sys-primary-container);color:var(--sys-on-primary-container);font-size:13px;font-weight:700;">
                      <span data-widget-value="battery">--%</span>
                    </div>
                    <div style="font-size:10px;color:var(--sys-on-surface-variant);margin-top:6px;letter-spacing:1px;text-transform:uppercase;">Ginko HTML</div>
                  </div>
                </div>
            """.trimIndent()
        ),
        HtmlWidgetItem(
            id = "ginko_bs_weather",
            name = "Bikram Sambat & Weather",
            showInSelector = true,
            launchAppPackage = "",
            defaultColSpan = 100,
            defaultRowSpan = 30,
            htmlCode = """
                <div style="height:100%;width:100%;padding:16px 18px;border-radius:var(--sys-widget-radius);background:var(--sys-primary-container);color:var(--sys-on-primary-container);display:flex;flex-direction:column;justify-content:space-between;">
                  <div style="display:flex;justify-content:space-between;align-items:center;">
                    <span style="font-size:11px;font-weight:700;letter-spacing:1.2px;text-transform:uppercase;opacity:0.78;">Nepal Calendar</span>
                    <span data-widget-value="weather" style="font-size:12px;font-weight:600;opacity:0.9;">--</span>
                  </div>
                  <div data-widget-value="bsDate" style="font-size:20px;font-weight:700;letter-spacing:-0.3px;">--</div>
                </div>
            """.trimIndent()
        ),
        HtmlWidgetItem(
            id = "ginko_focus_card",
            name = "Daily Focus Card",
            showInSelector = true,
            launchAppPackage = "",
            defaultColSpan = 100,
            defaultRowSpan = 28,
            htmlCode = """
                <div style="height:100%;width:100%;padding:16px 18px;border-radius:var(--sys-widget-radius);background:var(--sys-surface-container);color:var(--sys-on-surface);display:flex;align-items:center;gap:14px;border:1px solid var(--sys-outline-variant);">
                  <div style="width:10px;height:10px;border-radius:50%;background:var(--sys-primary);flex-shrink:0;"></div>
                  <div style="min-width:0;">
                    <div style="font-size:15px;font-weight:700;">Stay intentional today</div>
                    <div style="font-size:12px;color:var(--sys-on-surface-variant);margin-top:2px;">Tap to open your assigned app or edit HTML in Settings</div>
                  </div>
                </div>
            """.trimIndent()
        )
    )
}
