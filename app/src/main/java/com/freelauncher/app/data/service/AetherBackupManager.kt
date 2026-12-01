package com.freelauncher.app.data.service

import org.json.JSONArray
import org.json.JSONObject

data class BackupFeedEntry(
    val title: String,
    val url: String,
    val category: String = "News",
    val isEnabled: Boolean = true
)

data class BackupPayload(
    val schemaVersion: Int,
    val settings: Map<String, String>,
    val pinnedAppIds: List<String>,
    val feeds: List<BackupFeedEntry>,
    val legacyWallpaperId: String? = null,
    val legacyThemeMode: String? = null,
    val legacyFontFamily: String? = null,
    val legacyClockStyle: String? = null,
    val legacyShowMonograms: Boolean? = null,
    val legacySixAppsScale: Float? = null
)

data class BackupRestoreResult(
    val success: Boolean,
    val message: String,
    val restoredSettingsCount: Int = 0,
    val restoredPinnedCount: Int = 0,
    val restoredFeedsCount: Int = 0
)

/**
 * Full-launcher JSON backup serializer & parser (schema v2 with v1 backwards compatibility).
 * Excludes security secrets (PIN hash/salt) and device-bound Android AppWidget IDs.
 */
object AetherBackupManager {

    const val SCHEMA_VERSION = 2

    val EXCLUDED_SETTING_KEYS = setOf(
        "pin_hash",
        "pin_salt",
        "custom_pin",
        "bound_widgets_json",
        "bound_widgets_v1"
    )

    fun serializeBackup(
        appVersion: String,
        settings: Map<String, String>,
        pinnedAppIds: List<String>,
        feeds: List<BackupFeedEntry>,
        wallpaperId: String,
        themeModeName: String,
        fontFamilyName: String,
        clockStyleName: String,
        showMonograms: Boolean,
        sixAppsScale: Float
    ): String {
        val settingsObj = JSONObject()
        settings.entries
            .filter { (key, _) -> key !in EXCLUDED_SETTING_KEYS }
            .sortedBy { it.key }
            .forEach { (key, value) ->
                settingsObj.put(key, value)
            }

        val feedsArr = JSONArray()
        feeds.forEach { f ->
            feedsArr.put(
                JSONObject().apply {
                    put("title", f.title)
                    put("url", f.url)
                    put("category", f.category)
                    put("is_enabled", f.isEnabled)
                }
            )
        }

        val root = JSONObject().apply {
            put("schema_version", SCHEMA_VERSION)
            put("app", "Aether Launcher")
            put("app_version", appVersion)
            put("exported_at_ms", System.currentTimeMillis())
            put("settings", settingsObj)
            put("pinned_app_ids", JSONArray(pinnedAppIds))
            put("feeds", feedsArr)
            // Keep top-level v1 compatibility keys as well
            put("wallpaper_id", wallpaperId)
            put("theme_mode", themeModeName)
            put("font_family", fontFamilyName)
            put("clock_style", clockStyleName)
            put("show_monograms", showMonograms)
            put("six_apps_scale", sixAppsScale.toDouble())
        }
        return root.toString(2)
    }

    fun parseBackup(rawJson: String): BackupPayload? {
        return try {
            val cleaned = rawJson
                .removePrefix("\uFEFF")
                .trim()
            if (!cleaned.startsWith("{")) return null

            val root = JSONObject(cleaned)

            // Parse full Room settings map (v2)
            val settingsMap = linkedMapOf<String, String>()
            val settingsObj = root.optJSONObject("settings")
            if (settingsObj != null) {
                val keys = settingsObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key !in EXCLUDED_SETTING_KEYS && !settingsObj.isNull(key)) {
                        settingsMap[key] = settingsObj.optString(key, "")
                    }
                }
            }

            // Parse pinned app IDs
            val pinnedIds = mutableListOf<String>()
            val pinnedArr = root.optJSONArray("pinned_app_ids")
            if (pinnedArr != null) {
                for (i in 0 until pinnedArr.length()) {
                    val id = pinnedArr.optString(i).trim()
                    if (id.isNotBlank()) pinnedIds.add(id)
                }
            }

            // Parse RSS feeds
            val feeds = mutableListOf<BackupFeedEntry>()
            val feedsArr = root.optJSONArray("feeds")
            if (feedsArr != null) {
                for (i in 0 until feedsArr.length()) {
                    val obj = feedsArr.optJSONObject(i) ?: continue
                    val url = obj.optString("url").trim()
                    if (url.isNotBlank()) {
                        feeds.add(
                            BackupFeedEntry(
                                title = obj.optString("title", url),
                                url = url,
                                category = obj.optString("category", "News"),
                                isEnabled = obj.optBoolean("is_enabled", true)
                            )
                        )
                    }
                }
            }

            val legacyWallpaperId = if (root.has("wallpaper_id") && !root.isNull("wallpaper_id")) root.optString("wallpaper_id") else null
            val legacyThemeMode = if (root.has("theme_mode") && !root.isNull("theme_mode")) root.optString("theme_mode") else null
            val legacyFontFamily = if (root.has("font_family") && !root.isNull("font_family")) root.optString("font_family") else null
            val legacyClockStyle = if (root.has("clock_style") && !root.isNull("clock_style")) root.optString("clock_style") else null
            val legacyShowMonograms = if (root.has("show_monograms")) root.optBoolean("show_monograms") else null
            val legacySixAppsScale = if (root.has("six_apps_scale")) root.optDouble("six_apps_scale", Double.NaN).takeIf { !it.isNaN() }?.toFloat() else null

            val hasRecognizedContent = settingsMap.isNotEmpty() ||
                pinnedIds.isNotEmpty() ||
                feeds.isNotEmpty() ||
                legacyWallpaperId != null ||
                legacyThemeMode != null ||
                legacyFontFamily != null ||
                legacyClockStyle != null ||
                legacyShowMonograms != null ||
                legacySixAppsScale != null

            if (!hasRecognizedContent) return null

            BackupPayload(
                schemaVersion = root.optInt("schema_version", 1),
                settings = settingsMap,
                pinnedAppIds = pinnedIds,
                feeds = feeds,
                legacyWallpaperId = legacyWallpaperId,
                legacyThemeMode = legacyThemeMode,
                legacyFontFamily = legacyFontFamily,
                legacyClockStyle = legacyClockStyle,
                legacyShowMonograms = legacyShowMonograms,
                legacySixAppsScale = legacySixAppsScale
            )
        } catch (_: Exception) {
            null
        }
    }
}
