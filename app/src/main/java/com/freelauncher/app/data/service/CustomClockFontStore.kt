package com.freelauncher.app.data.service

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class CustomClockFont(
    val id: String,
    val name: String,
    val filePath: String
)

/**
 * Stores user-imported .ttf/.otf font files for the Home Screen clock as persistent selectable clocks.
 */
object CustomClockFontStore {
    private const val PREFS_NAME = "aether_clock_fonts_v1"
    private const val KEY_FONTS_JSON = "custom_clock_fonts_json"
    private const val KEY_SELECTED_ID = "selected_custom_clock_font_id"

    private val _fonts = MutableStateFlow<List<CustomClockFont>>(emptyList())
    val fonts: StateFlow<List<CustomClockFont>> = _fonts.asStateFlow()

    private val _selectedFontId = MutableStateFlow<String?>(null)
    val selectedFontId: StateFlow<String?> = _selectedFontId.asStateFlow()

    @Volatile
    private var loaded = false

    private val fontCache = ConcurrentHashMap<String, FontFamily>()

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_FONTS_JSON, "[]") ?: "[]"
            val parsed = mutableListOf<CustomClockFont>()
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val name = obj.optString("name")
                    val path = obj.optString("filePath")
                    if (id.isNotBlank() && path.isNotBlank() && File(path).exists()) {
                        parsed.add(CustomClockFont(id = id, name = name.ifBlank { "Custom Clock" }, filePath = path))
                    }
                }
            } catch (_: Exception) {}
            _fonts.value = parsed
            val sel = prefs.getString(KEY_SELECTED_ID, null)?.takeIf { id -> parsed.any { it.id == id } }
            _selectedFontId.value = sel
            loaded = true
        }
    }

    fun observeFonts(context: Context): StateFlow<List<CustomClockFont>> {
        ensureLoaded(context)
        return fonts
    }

    fun observeSelectedFontId(context: Context): StateFlow<String?> {
        ensureLoaded(context)
        return selectedFontId
    }

    fun loadFontFamily(filePath: String?): FontFamily? {
        if (filePath.isNullOrBlank()) return null
        fontCache[filePath]?.let { return it }
        return try {
            val file = File(filePath)
            if (!file.exists()) return null
            val tf = Typeface.createFromFile(file)
            FontFamily(tf).also { fontCache[filePath] = it }
        } catch (_: Exception) {
            null
        }
    }

    fun importFont(context: Context, uri: Uri): CustomClockFont? {
        ensureLoaded(context)
        val appCtx = context.applicationContext
        val displayName = resolveDisplayName(appCtx, uri)
        val ext = displayName.substringAfterLast('.', "ttf").lowercase().let {
            if (it in setOf("ttf", "otf", "woff", "woff2")) it else "ttf"
        }
        val cleanName = displayName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifBlank { "Custom Font" }
        val id = "clk_${System.currentTimeMillis()}"
        val dir = File(appCtx.filesDir, "clock_fonts").apply { mkdirs() }
        val dest = File(dir, "$id.$ext")
        return try {
            appCtx.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            // Verify Android can parse this font before saving
            val tf = Typeface.createFromFile(dest)
            fontCache[dest.absolutePath] = FontFamily(tf)

            val item = CustomClockFont(id = id, name = cleanName, filePath = dest.absolutePath)
            val updated = _fonts.value + item
            _fonts.value = updated
            _selectedFontId.value = id
            persist(appCtx, updated, id)
            item
        } catch (_: Exception) {
            dest.delete()
            null
        }
    }

    fun selectFont(context: Context, id: String?) {
        ensureLoaded(context)
        val valid = id?.takeIf { target -> _fonts.value.any { it.id == target } }
        _selectedFontId.value = valid
        persist(context.applicationContext, _fonts.value, valid)
    }

    fun deleteFont(context: Context, id: String) {
        ensureLoaded(context)
        val appCtx = context.applicationContext
        val target = _fonts.value.find { it.id == id }
        if (target != null) {
            try { File(target.filePath).delete() } catch (_: Exception) {}
            fontCache.remove(target.filePath)
        }
        val updated = _fonts.value.filterNot { it.id == id }
        val nextSel = if (_selectedFontId.value == id) null else _selectedFontId.value
        _fonts.value = updated
        _selectedFontId.value = nextSel
        persist(appCtx, updated, nextSel)
    }

    private fun persist(context: Context, list: List<CustomClockFont>, selectedId: String?) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("filePath", item.filePath)
            })
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FONTS_JSON, arr.toString())
            .putString(KEY_SELECTED_ID, selectedId)
            .apply()
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        var name: String? = null
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = cursor.getString(idx)
                }
            }
        } catch (_: Exception) {}
        return name?.takeIf { it.isNotBlank() } ?: (uri.lastPathSegment ?: "clock_font.ttf")
    }
}
