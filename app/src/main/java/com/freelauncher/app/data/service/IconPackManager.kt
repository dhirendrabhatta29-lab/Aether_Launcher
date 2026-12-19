package com.freelauncher.app.data.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.util.LruCache
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.xmlpull.v1.XmlPullParser
import java.util.Locale

data class CustomAppIconOverride(
    val iconPackPackage: String,
    val drawableName: String
)

data class IconPackDrawableEntry(
    val drawableName: String,
    val displayLabel: String
)

data class IconPackInfo(
    val packageName: String,
    val name: String,
    val icon: Drawable? = null
)

class IconPackManager(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val iconCache = LruCache<String, Drawable>(512) // Retain enough icons for an entire drawer visit
    private val appFilterCache = java.util.concurrent.ConcurrentHashMap<String, Map<String, String>>()
    private val packDrawablesCache = java.util.concurrent.ConcurrentHashMap<String, List<IconPackDrawableEntry>>()

    private val _customOverrides = MutableStateFlow<Map<String, CustomAppIconOverride>>(emptyMap())
    val customOverrides: StateFlow<Map<String, CustomAppIconOverride>> = _customOverrides.asStateFlow()

    private val _aiIconRecipes = MutableStateFlow<Map<String, AiIconStyleRecipe>>(emptyMap())
    val aiIconRecipes: StateFlow<Map<String, AiIconStyleRecipe>> = _aiIconRecipes.asStateFlow()

    fun setCustomOverrides(overrides: Map<String, CustomAppIconOverride>) {
        if (_customOverrides.value != overrides) {
            _customOverrides.value = overrides
            iconCache.evictAll()
        }
    }

    fun setAiIconRecipes(recipes: Map<String, AiIconStyleRecipe>) {
        if (_aiIconRecipes.value != recipes) {
            _aiIconRecipes.value = recipes
            iconCache.evictAll()
        }
    }

    companion object {
        private val ICON_PACK_ACTIONS = listOf(
            "com.novalauncher.THEME",
            "org.adw.launcher.THEMES",
            "com.gau.go.launcherex.theme",
            "com.dlto.atom.launcher.THEME",
            "com.fede.launcher.THEME_ICONPACK",
            "com.anddoes.launcher.THEME"
        )

        fun serializeCustomOverrides(map: Map<String, CustomAppIconOverride>): String {
            if (map.isEmpty()) return "{}"
            fun esc(s: String): String = s.replace("\\", "\\\\").replace("\"", "\\\"")
            return map.entries.joinToString(",", prefix = "{", postfix = "}") { (pkg, ov) ->
                "\"${esc(pkg)}\":\"${esc(ov.iconPackPackage)}|${esc(ov.drawableName)}\""
            }
        }

        fun deserializeCustomOverrides(raw: String?): Map<String, CustomAppIconOverride> {
            if (raw.isNullOrBlank()) return emptyMap()
            val pairRegex = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
            val result = linkedMapOf<String, CustomAppIconOverride>()
            for (match in pairRegex.findAll(raw)) {
                val pkg = match.groupValues[1]
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")
                    .trim()
                val value = match.groupValues[2]
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")
                val sep = value.indexOf('|')
                if (pkg.isNotBlank() && sep > 0) {
                    val packPkg = value.substring(0, sep).trim()
                    val drawable = value.substring(sep + 1).trim()
                    if (packPkg.isNotBlank() && drawable.isNotBlank()) {
                        result[pkg] = CustomAppIconOverride(packPkg, drawable)
                    }
                }
            }
            return result
        }
    }

    /**
     * Finds all installed third-party icon packs on the device.
     */
    fun getInstalledIconPacks(): List<IconPackInfo> {
        val list = mutableListOf<IconPackInfo>()
        val seenPackages = mutableSetOf<String>()

        for (action in ICON_PACK_ACTIONS) {
            val intent = Intent(action)
            val flags = PackageManager.MATCH_DEFAULT_ONLY
            val resolveInfos: List<ResolveInfo> = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    packageManager.queryIntentActivities(
                        intent,
                        PackageManager.ResolveInfoFlags.of(flags.toLong())
                    )
                } else {
                    packageManager.queryIntentActivities(intent, flags)
                }
            } catch (_: Exception) {
                emptyList()
            }

            for (resolveInfo in resolveInfos) {
                val pkgName = resolveInfo.activityInfo?.packageName ?: continue
                if (seenPackages.contains(pkgName) || pkgName == context.packageName) continue

                seenPackages.add(pkgName)
                val label = try {
                    resolveInfo.loadLabel(packageManager).toString()
                } catch (_: Exception) {
                    pkgName
                }

                val icon = try {
                    resolveInfo.loadIcon(packageManager)
                } catch (_: Exception) {
                    null
                }

                list.add(
                    IconPackInfo(
                        packageName = pkgName,
                        name = label,
                        icon = icon
                    )
                )
            }
        }

        return list.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    fun isAppThemedInPack(appPackageName: String, iconPackPackage: String): Boolean {
        if (appPackageName.isBlank() || iconPackPackage.isBlank()) return false
        val appFilterMap = getOrParseAppFilter(iconPackPackage)
        val drawableName = appFilterMap[appPackageName] ?: appPackageName.replace(".", "_")
        return loadDrawableFromIconPack(iconPackPackage, drawableName) != null ||
            loadDrawableFromIconPack(iconPackPackage, appPackageName) != null
    }

    fun countThemedApps(apps: List<com.freelauncher.app.data.models.AppItem>, iconPackPackage: String): Pair<Int, Int> {
        if (apps.isEmpty() || iconPackPackage.isBlank()) return 0 to apps.size
        val appFilterMap = getOrParseAppFilter(iconPackPackage)
        var themed = 0
        for (app in apps) {
            if (appFilterMap.containsKey(app.packageName)) themed++
        }
        return themed to apps.size
    }

    /**
     * Loads the icon for a specific app from a selected icon pack, applying custom overrides
     * first and Gemini AI-generated cohesive icon recipes for unthemed apps when present.
     */
    fun getIconForApp(appPackageName: String, activityName: String = "", iconPackPackage: String = ""): Drawable? {
        if (appPackageName.isBlank()) return null

        val override = _customOverrides.value[appPackageName]
        if (override != null) {
            val ovKey = "ov:${override.iconPackPackage}:${override.drawableName}:$appPackageName"
            iconCache.get(ovKey)?.let { return it }
            val loaded = loadDrawableFromIconPack(override.iconPackPackage, override.drawableName)
            if (loaded != null) {
                iconCache.put(ovKey, loaded)
                return loaded
            }
        }

        if (iconPackPackage.isBlank()) {
            val aiRecipe = _aiIconRecipes.value[appPackageName]
            if (aiRecipe != null) {
                val aiKey = "ai:$appPackageName:${aiRecipe.bgHex}:${aiRecipe.shape}"
                iconCache.get(aiKey)?.let { return it }
                val orig = getOriginalAppIcon(appPackageName, activityName)
                val rendered = GeminiIconAssistant.renderAiStyledIconDrawable(context, aiRecipe, orig)
                iconCache.put(aiKey, rendered)
                return rendered
            }
            return getOriginalAppIcon(appPackageName, activityName)
        }

        val cacheKey = "$iconPackPackage:$appPackageName:$activityName"
        iconCache.get(cacheKey)?.let { return it }

        val appFilterMap = getOrParseAppFilter(iconPackPackage)
        val drawableName = appFilterMap[appPackageName] ?: appPackageName.replace(".", "_")

        val packDrawable = loadDrawableFromIconPack(iconPackPackage, drawableName)
            ?: loadDrawableFromIconPack(iconPackPackage, appPackageName)

        if (packDrawable != null) {
            iconCache.put(cacheKey, packDrawable)
            return packDrawable
        }

        // Unthemed in this pack: check Gemini Icon Assistant cohesive recipe before raw original fallback
        val aiRecipe = _aiIconRecipes.value[appPackageName]
        if (aiRecipe != null) {
            val orig = getOriginalAppIcon(appPackageName, activityName)
            val rendered = GeminiIconAssistant.renderAiStyledIconDrawable(context, aiRecipe, orig)
            iconCache.put(cacheKey, rendered)
            return rendered
        }

        val fallback = getOriginalAppIcon(appPackageName, activityName)
        if (fallback != null) {
            val isLinePack = iconPackPackage.contains("lawnicons", ignoreCase = true) ||
                iconPackPackage.contains("arcticons", ignoreCase = true) ||
                iconPackPackage.contains("line", ignoreCase = true)
            if (isLinePack) {
                val lineBmp = com.freelauncher.app.ui.util.LineArtIconGenerator.generateLineArt(
                    packageName = appPackageName,
                    drawable = fallback,
                    tintColor = android.graphics.Color.WHITE
                )
                if (lineBmp != null) {
                    val bd = android.graphics.drawable.BitmapDrawable(context.resources, lineBmp)
                    iconCache.put(cacheKey, bd)
                    return bd
                }
            }
            iconCache.put(cacheKey, fallback)
        }
        return fallback
    }

    /**
     * Multi-stage robust lookup for standard Android app icons (Camera, Settings, Chrome, etc.).
     */
    fun getOriginalAppIcon(appPackageName: String, activityName: String = ""): Drawable? {
        if (appPackageName.isBlank()) return null

        val cacheKey = "orig:$appPackageName:$activityName"
        iconCache.get(cacheKey)?.let { return it }

        var icon: Drawable? = null

        // Stage 1: Try ComponentName via PackageManager
        if (activityName.isNotBlank()) {
            try {
                val component = ComponentName(appPackageName, activityName)
                icon = packageManager.getActivityIcon(component)
            } catch (_: Exception) {}
        }

        // Stage 2: Try LauncherApps service (handles Camera, Settings, Work profiles, Dual Apps)
        if (icon == null) {
            try {
                val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
                if (launcherApps != null) {
                    val user = Process.myUserHandle()
                    val activities = launcherApps.getActivityList(appPackageName, user)
                    val matched = if (activityName.isNotBlank()) {
                        activities.find { it.name == activityName } ?: activities.firstOrNull()
                    } else {
                        activities.firstOrNull()
                    }
                    if (matched != null) {
                        icon = matched.getIcon(0)
                    }
                }
            } catch (_: Exception) {}
        }

        // Stage 3: Try ApplicationInfo / getApplicationIcon
        if (icon == null) {
            try {
                icon = packageManager.getApplicationIcon(appPackageName)
            } catch (_: Exception) {}
        }

        // Stage 4: Try launch intent fallback
        if (icon == null) {
            try {
                val intent = packageManager.getLaunchIntentForPackage(appPackageName)
                if (intent != null) {
                    icon = packageManager.getActivityIcon(intent)
                }
            } catch (_: Exception) {}
        }

        if (icon != null) {
            iconCache.put(cacheKey, icon)
        }

        return icon
    }

    fun getCachedOriginalAppIcon(appPackageName: String, activityName: String = ""): Drawable? =
        iconCache.get("orig:$appPackageName:$activityName")

    fun getCachedIconForApp(appPackageName: String, activityName: String = "", iconPackPackage: String = ""): Drawable? {
        val key = if (iconPackPackage.isBlank()) "orig:$appPackageName:$activityName"
        else "$iconPackPackage:$appPackageName:$activityName"
        return iconCache.get(key)
    }

    /**
     * Parses `appfilter.xml` resource inside the icon pack APK.
     */
    private fun getOrParseAppFilter(iconPackPackage: String): Map<String, String> {
        if (appFilterCache.containsKey(iconPackPackage)) {
            return appFilterCache[iconPackPackage] ?: emptyMap()
        }

        val map = mutableMapOf<String, String>()
        try {
            val iconPackRes = packageManager.getResourcesForApplication(iconPackPackage)
            @Suppress("DiscouragedApi")
            val resId = iconPackRes.getIdentifier("appfilter", "xml", iconPackPackage)
            if (resId != 0) {
                val xpp = iconPackRes.getXml(resId)
                var eventType = xpp.eventType
                while (eventType != XmlPullParser.END_DOCUMENT) {
                    if (eventType == XmlPullParser.START_TAG && xpp.name == "item") {
                        val component = xpp.getAttributeValue(null, "component")
                        val drawable = xpp.getAttributeValue(null, "drawable")

                        if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                            val pkg = extractPackageFromComponent(component)
                            if (pkg.isNotBlank()) {
                                map[pkg] = drawable
                            }
                        }
                    }
                    eventType = xpp.next()
                }
            }
        } catch (_: Exception) {
            // Fallback if appfilter cannot be parsed
        }

        appFilterCache[iconPackPackage] = map
        return map
    }

    private fun extractPackageFromComponent(componentStr: String): String {
        val start = componentStr.indexOf('{')
        val end = componentStr.indexOf('/')
        return if (start != -1 && end != -1 && end > start) {
            componentStr.substring(start + 1, end).trim()
        } else if (start != -1) {
            val spaceOrEnd = componentStr.indexOf(' ', start)
            val limit = if (spaceOrEnd != -1) spaceOrEnd else componentStr.length - 1
            componentStr.substring(start + 1, limit).trim()
        } else {
            ""
        }
    }

    fun loadDrawableByName(iconPackPackage: String, drawableName: String): Drawable? {
        if (iconPackPackage.isBlank() || drawableName.isBlank()) return null
        val cacheKey = "byname:$iconPackPackage:$drawableName"
        iconCache.get(cacheKey)?.let { return it }
        val loaded = loadDrawableFromIconPack(iconPackPackage, drawableName)
        if (loaded != null) {
            iconCache.put(cacheKey, loaded)
        }
        return loaded
    }

    fun getCachedDrawableByName(iconPackPackage: String, drawableName: String): Drawable? =
        iconCache.get("byname:$iconPackPackage:$drawableName")

    fun listDrawablesInIconPack(iconPackPackage: String): List<IconPackDrawableEntry> {
        if (iconPackPackage.isBlank()) return emptyList()
        packDrawablesCache[iconPackPackage]?.let { return it }

        val unique = linkedMapOf<String, IconPackDrawableEntry>()
        try {
            val res = packageManager.getResourcesForApplication(iconPackPackage)
            // 1. Parse drawable.xml if provided by the icon pack
            @Suppress("DiscouragedApi")
            val drawableXmlId = res.getIdentifier("drawable", "xml", iconPackPackage)
            if (drawableXmlId != 0) {
                val xpp = res.getXml(drawableXmlId)
                var ev = xpp.eventType
                while (ev != XmlPullParser.END_DOCUMENT) {
                    if (ev == XmlPullParser.START_TAG && xpp.name == "item") {
                        val dName = xpp.getAttributeValue(null, "drawable")?.trim()
                        if (!dName.isNullOrBlank() && !unique.containsKey(dName)) {
                            unique[dName] = IconPackDrawableEntry(dName, formatDrawableLabel(dName))
                        }
                    }
                    ev = xpp.next()
                }
            }
        } catch (_: Exception) {}

        // 2. Also include any entries from appfilter.xml
        getOrParseAppFilter(iconPackPackage).values.forEach { dName ->
            val clean = dName.trim()
            if (clean.isNotBlank() && !unique.containsKey(clean)) {
                unique[clean] = IconPackDrawableEntry(clean, formatDrawableLabel(clean))
            }
        }

        val sorted = unique.values.sortedBy { it.displayLabel.lowercase(Locale.ROOT) }
        packDrawablesCache[iconPackPackage] = sorted
        return sorted
    }

    private fun formatDrawableLabel(drawableName: String): String {
        return drawableName
            .removePrefix("ic_")
            .replace('_', ' ')
            .trim()
            .ifBlank { drawableName }
    }

    private fun loadDrawableFromIconPack(iconPackPackage: String, drawableName: String): Drawable? {
        return try {
            val iconPackRes = packageManager.getResourcesForApplication(iconPackPackage)
            @Suppress("DiscouragedApi")
            val resId = iconPackRes.getIdentifier(drawableName, "drawable", iconPackPackage)
            if (resId != 0) {
                ResourcesCompat.getDrawable(iconPackRes, resId, null)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
