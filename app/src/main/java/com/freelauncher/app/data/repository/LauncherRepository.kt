package com.freelauncher.app.data.repository

import android.content.Context
import com.freelauncher.app.data.db.*
import com.freelauncher.app.data.models.*
import com.freelauncher.app.data.service.AetherBackupManager
import com.freelauncher.app.data.service.BackupFeedEntry
import com.freelauncher.app.data.service.CustomAppIconOverride
import com.freelauncher.app.data.service.IconPackManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

class LauncherRepository(
    private val context: Context,
    database: LauncherDatabase = LauncherDatabase.getDatabase(context),
    private val appManager: AppManager = AppManager(context),
    private val rssParser: RssParser = RssParser()
) {
    private val noteDao = database.noteDao()
    private val calendarDao = database.calendarDao()
    private val rssDao = database.rssDao()
    private val focusDao = database.focusDao()
    private val settingDao = database.settingDao()
    private val customWallpaperDao = database.customWallpaperDao()

    val allNotes: Flow<List<NoteEntity>> = noteDao.getAllNotes()
    val allEvents: Flow<List<CalendarEventEntity>> = calendarDao.getAllEvents()
    val allFeeds: Flow<List<RssFeedEntity>> = rssDao.getAllFeeds()
    val allArticles: Flow<List<RssArticleEntity>> = rssDao.getAllArticles().map { list ->
        deduplicateArticles(list)
    }
    val allSettings: Flow<Map<String, String>> = settingDao.getAllSettings().map { list ->
        list.associate { it.key to it.value }
    }
    val allFocusSessions: Flow<List<FocusSessionEntity>> = focusDao.getAllSessions()
    val allCustomWallpapers: Flow<List<CustomWallpaperEntity>> = customWallpaperDao.getAllCustomWallpapers()

    fun getDefaultCategories(): List<AppCategoryInfo> = listOf(
        AppCategoryInfo("COMMUNICATION", "COMMUNICATION", isCustom = false, isHidden = false, order = 0),
        AppCategoryInfo("SOCIAL", "SOCIAL", isCustom = false, isHidden = false, order = 1),
        AppCategoryInfo("PRODUCTIVITY", "PRODUCTIVITY", isCustom = false, isHidden = false, order = 2),
        AppCategoryInfo("WORK", "WORK", isCustom = false, isHidden = false, order = 3),
        AppCategoryInfo("FINANCE", "FINANCE", isCustom = false, isHidden = false, order = 4),
        AppCategoryInfo("SHOPPING", "SHOPPING", isCustom = false, isHidden = false, order = 5),
        AppCategoryInfo("MEDIA", "MEDIA", isCustom = false, isHidden = false, order = 6),
        AppCategoryInfo("PHOTOGRAPHY", "PHOTOGRAPHY", isCustom = false, isHidden = false, order = 7),
        AppCategoryInfo("TRAVEL", "TRAVEL", isCustom = false, isHidden = false, order = 8),
        AppCategoryInfo("FOOD", "FOOD", isCustom = false, isHidden = false, order = 9),
        AppCategoryInfo("UTILITIES", "UTILITIES", isCustom = false, isHidden = false, order = 10),
        AppCategoryInfo("TOOLS", "TOOLS", isCustom = false, isHidden = false, order = 11),
        AppCategoryInfo("NEWS", "NEWS", isCustom = false, isHidden = false, order = 12),
        AppCategoryInfo("GAMES", "GAMES", isCustom = false, isHidden = false, order = 13),
        AppCategoryInfo("HEALTH_FITNESS", "HEALTH & FITNESS", isCustom = false, isHidden = false, order = 14),
        AppCategoryInfo("EDUCATION", "EDUCATION", isCustom = false, isHidden = false, order = 15),
        AppCategoryInfo("ENTERTAINMENT", "ENTERTAINMENT", isCustom = false, isHidden = false, order = 16),
        AppCategoryInfo("SYSTEM", "SYSTEM", isCustom = false, isHidden = false, order = 17)
    )

    suspend fun getUserCategories(): List<AppCategoryInfo> = withContext(Dispatchers.IO) {
        val raw = settingDao.getSettingValue("user_categories_v2")
        if (raw.isNullOrBlank()) {
            val defaults = getDefaultCategories()
            saveUserCategories(defaults)
            defaults
        } else {
            try {
                val array = JSONArray(raw)
                val list = mutableListOf<AppCategoryInfo>()
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    list.add(
                        AppCategoryInfo(
                            id = obj.getString("id"),
                            title = obj.getString("title"),
                            isCustom = obj.optBoolean("isCustom", false),
                            isHidden = obj.optBoolean("isHidden", false),
                            order = obj.optInt("order", i)
                        )
                    )
                }
                
                // Migration check: if user only has 4 default categories, update to new defaults
                if (list.size == 4 && list.all { !it.isCustom && it.id in listOf("COMMUNICATION", "MEDIA", "WORK", "TOOLS") }) {
                    val defaults = getDefaultCategories()
                    saveUserCategories(defaults)
                    return@withContext defaults
                }
                
                if (list.isEmpty()) getDefaultCategories() else list.sortedBy { it.order }
            } catch (_: Exception) {
                getDefaultCategories()
            }
        }
    }

    suspend fun saveUserCategories(categories: List<AppCategoryInfo>) = withContext(Dispatchers.IO) {
        val array = JSONArray()
        categories.forEachIndexed { index, cat ->
            val obj = JSONObject()
            obj.put("id", cat.id)
            obj.put("title", cat.title)
            obj.put("isCustom", cat.isCustom)
            obj.put("isHidden", cat.isHidden)
            obj.put("order", index)
            array.put(obj)
        }
        settingDao.setSetting(LauncherSettingEntity("user_categories_v2", array.toString()))
    }

    suspend fun addCustomCategory(title: String): AppCategoryInfo = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim().uppercase(Locale.ROOT)
        val current = getUserCategories().toMutableList()
        val newId = "CAT_" + UUID.randomUUID().toString().take(8).uppercase(Locale.ROOT)
        val newCat = AppCategoryInfo(
            id = newId,
            title = cleanTitle,
            isCustom = true,
            isHidden = false,
            order = current.size
        )
        current.add(newCat)
        saveUserCategories(current)
        newCat
    }

    suspend fun renameCategory(categoryId: String, newTitle: String) = withContext(Dispatchers.IO) {
        val cleanTitle = newTitle.trim().uppercase(Locale.ROOT)
        if (cleanTitle.isBlank()) return@withContext
        val current = getUserCategories().map {
            if (it.id == categoryId) it.copy(title = cleanTitle) else it
        }
        saveUserCategories(current)
    }

    suspend fun deleteCategory(categoryId: String) = withContext(Dispatchers.IO) {
        val current = getUserCategories().filter { it.id != categoryId }
        val reIndexed = current.mapIndexed { idx, item -> item.copy(order = idx) }
        saveUserCategories(reIndexed)

        // Re-route any app overrides that pointed to this deleted category to TOOLS
        val overrides = getAppCategoryOverrides().toMutableMap()
        var changed = false
        overrides.forEach { (pkg, catId) ->
            if (catId == categoryId) {
                overrides[pkg] = "TOOLS"
                changed = true
            }
        }
        if (changed) {
            saveAppCategoryOverrides(overrides)
        }
    }

    suspend fun toggleCategoryVisibility(categoryId: String) = withContext(Dispatchers.IO) {
        val current = getUserCategories().map {
            if (it.id == categoryId) it.copy(isHidden = !it.isHidden) else it
        }
        saveUserCategories(current)
    }

    suspend fun reorderCategories(reorderedIds: List<String>) = withContext(Dispatchers.IO) {
        val currentMap = getUserCategories().associateBy { it.id }
        val reordered = mutableListOf<AppCategoryInfo>()
        reorderedIds.forEachIndexed { index, id ->
            currentMap[id]?.let {
                reordered.add(it.copy(order = index))
            }
        }
        // Append any categories that weren't in reorderedIds
        currentMap.values.filter { it.id !in reorderedIds }.forEach {
            reordered.add(it.copy(order = reordered.size))
        }
        saveUserCategories(reordered)
    }

    suspend fun resetCategoriesToDefault() = withContext(Dispatchers.IO) {
        val defaults = getDefaultCategories()
        saveUserCategories(defaults)
        settingDao.setSetting(LauncherSettingEntity("app_category_overrides", "{}"))
    }

    suspend fun getAppCategoryOverrides(): Map<String, String> = withContext(Dispatchers.IO) {
        val raw = settingDao.getSettingValue("app_category_overrides")
        if (raw.isNullOrBlank()) return@withContext emptyMap()
        try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                map[key] = obj.getString(key)
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun saveAppCategoryOverrides(overrides: Map<String, String>) = withContext(Dispatchers.IO) {
        val obj = JSONObject()
        overrides.forEach { (pkg, catId) ->
            obj.put(pkg, catId)
        }
        settingDao.setSetting(LauncherSettingEntity("app_category_overrides", obj.toString()))
    }

    suspend fun setAppCategory(packageName: String, categoryId: String) = withContext(Dispatchers.IO) {
        val current = getAppCategoryOverrides().toMutableMap()
        current[packageName] = categoryId
        saveAppCategoryOverrides(current)
    }

    suspend fun getInstalledApps(forceRefresh: Boolean = false): List<AppItem> {
        val pinned = getPinnedIds()
        val rawApps = appManager.getInstalledApps(pinned, forceRefresh)
        val categories = getUserCategories()
        val categoryMap = categories.associateBy { it.id }
        val overrides = getAppCategoryOverrides()

        return rawApps.map { app ->
            val overriddenCatId = overrides[app.packageName]
            if (overriddenCatId != null && categoryMap.containsKey(overriddenCatId)) {
                val catInfo = categoryMap[overriddenCatId]!!
                app.copy(
                    categoryId = catInfo.id,
                    categoryTitle = catInfo.title,
                    category = AppCategory.fromId(catInfo.id)
                )
            } else {
                // If default category was renamed or exists
                val matchedInfo = categoryMap[app.categoryId] ?: categoryMap.values.firstOrNull { it.id == app.category.name }
                if (matchedInfo != null) {
                    app.copy(
                        categoryId = matchedInfo.id,
                        categoryTitle = matchedInfo.title
                    )
                } else {
                    app
                }
            }
        }
    }

    suspend fun getPinnedIds(): List<String> = withContext(Dispatchers.IO) {
        val raw = settingDao.getSettingValue("pinned_apps")
        if (raw == null) {
            // First-time: Start with 0 pinned apps as requested
            val defaults = emptyList<String>()
            settingDao.setSetting(LauncherSettingEntity("pinned_apps", ""))
            defaults
        } else if (raw.isBlank()) {
            // User explicitly unpinned all apps -> empty list
            emptyList()
        } else {
            raw.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(6)
        }
    }

    suspend fun pinApp(appId: String): Boolean = withContext(Dispatchers.IO) {
        val installedApps = appManager.getInstalledApps(emptyList())
        val installedIds = installedApps.map { it.id }.toSet()

        // Filter out ghost or uninstalled IDs so they never lock out real slots
        val current = getPinnedIds()
            .filter { id -> installedIds.isEmpty() || installedIds.contains(id) }
            .toMutableList()

        if (current.contains(appId)) return@withContext false

        if (current.size >= 6) {
            // Replace the 6th slot when all 6 slots are actively filled
            current[5] = appId
        } else {
            current.add(appId)
        }
        val limited = current.take(6)
        settingDao.setSetting(LauncherSettingEntity("pinned_apps", limited.joinToString(",")))
        true
    }

    suspend fun getIconDisplayMode(): IconDisplayMode = withContext(Dispatchers.IO) {
        val raw = settingDao.getSettingValue("icon_display_mode")
        if (raw != null) IconDisplayMode.fromName(raw) else IconDisplayMode.TEXT_ONLY
    }

    suspend fun saveIconDisplayMode(mode: IconDisplayMode) = withContext(Dispatchers.IO) {
        settingDao.setSetting(LauncherSettingEntity("icon_display_mode", mode.name))
    }

    suspend fun getAppDrawerStyle(): AppDrawerStyle = withContext(Dispatchers.IO) {
        val raw = settingDao.getSettingValue("app_drawer_style")
        if (raw != null) AppDrawerStyle.fromName(raw) else AppDrawerStyle.NEO_MINIMAL
    }

    suspend fun saveAppDrawerStyle(style: AppDrawerStyle) = withContext(Dispatchers.IO) {
        settingDao.setSetting(LauncherSettingEntity("app_drawer_style", style.name))
    }

    suspend fun getDisableSixAppsView(): Boolean = withContext(Dispatchers.IO) {
        val raw = settingDao.getSettingValue("disable_six_apps_view")
        raw?.toBooleanStrictOrNull() ?: false
    }

    suspend fun saveDisableSixAppsView(disabled: Boolean) = withContext(Dispatchers.IO) {
        settingDao.setSetting(LauncherSettingEntity("disable_six_apps_view", disabled.toString()))
    }

    suspend fun getHomeCustomShortcut(): String = withContext(Dispatchers.IO) {
        settingDao.getSettingValue("home_custom_shortcut") ?: "music"
    }

    suspend fun saveHomeCustomShortcut(shortcut: String) = withContext(Dispatchers.IO) {
        settingDao.setSetting(LauncherSettingEntity("home_custom_shortcut", shortcut))
    }

    suspend fun getSixAppsAlignment(): SixAppsAlignment = withContext(Dispatchers.IO) {
        val raw = settingDao.getSettingValue("six_apps_alignment")
        if (raw != null) SixAppsAlignment.fromName(raw) else SixAppsAlignment.LEFT
    }

    suspend fun saveSixAppsAlignment(alignment: SixAppsAlignment) = withContext(Dispatchers.IO) {
        settingDao.setSetting(LauncherSettingEntity("six_apps_alignment", alignment.name))
    }

    suspend fun getAllAppsAlignment(): AllAppsAlignment = withContext(Dispatchers.IO) {
        val raw = settingDao.getSettingValue("all_apps_alignment")
        if (raw != null) AllAppsAlignment.fromName(raw) else AllAppsAlignment.LEFT
    }

    suspend fun saveAllAppsAlignment(alignment: AllAppsAlignment) = withContext(Dispatchers.IO) {
        settingDao.setSetting(LauncherSettingEntity("all_apps_alignment", alignment.name))
    }

    suspend fun getHideEverythingOnHome(): Boolean = withContext(Dispatchers.IO) {
        settingDao.getSettingValue("hide_everything_on_home") == "true"
    }

    suspend fun saveHideEverythingOnHome(hide: Boolean) = withContext(Dispatchers.IO) {
        settingDao.setSetting(LauncherSettingEntity("hide_everything_on_home", hide.toString()))
    }

    suspend fun getSelectedIconPack(): String = withContext(Dispatchers.IO) {
        settingDao.getSettingValue("selected_icon_pack_package") ?: ""
    }

    suspend fun saveSelectedIconPack(pkgName: String) = withContext(Dispatchers.IO) {
        settingDao.setSetting(LauncherSettingEntity("selected_icon_pack_package", pkgName))
    }

    suspend fun getMinimalIconPackConfig(): MinimalIconPackConfig = withContext(Dispatchers.IO) {
        val raw = settingDao.getSettingValue("minimal_icon_pack_config")
        if (!raw.isNullOrBlank()) {
            try {
                val obj = JSONObject(raw)
                MinimalIconPackConfig(
                    shape = IconShape.valueOf(obj.optString("shape", "SQUIRCLE")),
                    containerStyle = IconContainerStyle.valueOf(obj.optString("containerStyle", "SOLID")),
                    colorTheme = IconColorTheme.valueOf(obj.optString("colorTheme", "MONOCHROME_WHITE")),
                    customColorHex = obj.optString("customColorHex", "#E2D3FA"),
                    strokeWidthDp = obj.optDouble("strokeWidthDp", 1.5).toFloat(),
                    useMonogramGlyph = obj.optBoolean("useMonogramGlyph", true)
                )
            } catch (_: Exception) {
                MinimalIconPackConfig()
            }
        } else {
            MinimalIconPackConfig()
        }
    }

    suspend fun saveMinimalIconPackConfig(config: MinimalIconPackConfig) = withContext(Dispatchers.IO) {
        val obj = JSONObject().apply {
            put("shape", config.shape.name)
            put("containerStyle", config.containerStyle.name)
            put("colorTheme", config.colorTheme.name)
            put("customColorHex", config.customColorHex)
            put("strokeWidthDp", config.strokeWidthDp)
            put("useMonogramGlyph", config.useMonogramGlyph)
        }
        settingDao.setSetting(LauncherSettingEntity("minimal_icon_pack_config", obj.toString()))
    }

    suspend fun unpinApp(appId: String): Boolean = withContext(Dispatchers.IO) {
        val current = getPinnedIds().toMutableList()
        if (!current.contains(appId)) return@withContext false
        current.remove(appId)
        // Store the exact remaining pinned list without auto-filling or adding any other apps
        settingDao.setSetting(LauncherSettingEntity("pinned_apps", current.joinToString(",")))
        true
    }

    suspend fun setPinnedIds(ids: List<String>) = withContext(Dispatchers.IO) {
        val limited = ids.take(6)
        settingDao.setSetting(LauncherSettingEntity("pinned_apps", limited.joinToString(",")))
    }

    // RSS / News
    suspend fun syncRssFeeds(): Int = withContext(Dispatchers.IO) {
        val feeds = rssDao.getEnabledFeedsList()
        if (feeds.isEmpty()) {
            rssDao.clearAllArticles()
            return@withContext 0
        }
        var newArticlesCount = 0
        val allFetched = mutableListOf<RssArticleEntity>()
        for (feed in feeds) {
            val articles = rssParser.fetchFeedArticles(feed)
            allFetched.addAll(articles)
        }
        if (allFetched.isNotEmpty()) {
            // Deduplicate fetched news articles by normalized link and normalized title
            val distinctArticles = deduplicateArticles(allFetched)
            rssDao.clearAllArticles()
            rssDao.insertArticles(distinctArticles)
            newArticlesCount = distinctArticles.size
        }
        newArticlesCount
    }

    private fun deduplicateArticles(articles: List<RssArticleEntity>): List<RssArticleEntity> {
        val seenKeys = mutableSetOf<String>()
        val result = mutableListOf<RssArticleEntity>()
        for (article in articles) {
            val cleanLink = article.link.trim().lowercase().removeSuffix("/")
            val cleanTitle = article.title.lowercase()
                .replace("[^a-z0-9]".toRegex(), "")
                .take(40)
            val key = if (cleanLink.isNotBlank()) cleanLink else cleanTitle
            if (key.isNotBlank() && !seenKeys.contains(key) && !seenKeys.contains(cleanTitle)) {
                seenKeys.add(key)
                seenKeys.add(cleanTitle)
                result.add(article)
            }
        }
        return result
    }

    suspend fun addFeed(title: String, url: String) = withContext(Dispatchers.IO) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isNotBlank()) {
            val normalizedUrl = if (trimmedUrl.contains("://")) trimmedUrl else "https://$trimmedUrl"
            val cleanTitle = if (title.isNotBlank()) title.trim() else "News"
            val feedId = rssDao.insertFeed(
                RssFeedEntity(
                    title = cleanTitle,
                    url = normalizedUrl,
                    isEnabled = true,
                    category = "News"
                )
            )
            // Fetch immediately
            val articles = rssParser.fetchFeedArticles(
                RssFeedEntity(id = feedId, title = cleanTitle, url = normalizedUrl, category = "News")
            )
            if (articles.isNotEmpty()) {
                val deduped = deduplicateArticles(articles)
                rssDao.insertArticles(deduped)
            }
        }
    }

    suspend fun updateFeed(id: Long, title: String, url: String) = withContext(Dispatchers.IO) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isNotBlank()) {
            val normalizedUrl = if (trimmedUrl.contains("://")) trimmedUrl else "https://$trimmedUrl"
            val cleanTitle = if (title.isNotBlank()) title.trim() else "News"
            rssDao.updateFeed(
                RssFeedEntity(
                    id = id,
                    title = cleanTitle,
                    url = normalizedUrl,
                    isEnabled = true,
                    category = "News"
                )
            )
            syncRssFeeds()
        }
    }

    suspend fun toggleFeed(feed: RssFeedEntity) = withContext(Dispatchers.IO) {
        rssDao.updateFeed(feed.copy(isEnabled = !feed.isEnabled))
    }

    suspend fun deleteFeed(feedId: Long) = withContext(Dispatchers.IO) {
        rssDao.deleteArticlesForFeed(feedId)
        rssDao.deleteFeed(feedId)
    }

    // Settings
    suspend fun updateSetting(key: String, value: String) = withContext(Dispatchers.IO) {
        settingDao.setSetting(LauncherSettingEntity(key, value))
    }

    // Custom Wallpapers
    suspend fun saveCustomWallpaper(name: String, colors: List<Long>, isDark: Boolean) = withContext(Dispatchers.IO) {
        customWallpaperDao.insertCustomWallpaper(
            CustomWallpaperEntity(
                name = name,
                colors = colors,
                isDark = isDark
            )
        )
    }

    suspend fun deleteCustomWallpaper(id: Long) = withContext(Dispatchers.IO) {
        customWallpaperDao.deleteCustomWallpaperById(id)
    }

    suspend fun insertQuickNote(content: String) = withContext(Dispatchers.IO) {
        if (content.isNotBlank()) {
            noteDao.insertNote(NoteEntity(content = content.trim(), isPinned = true))
        }
    }

    fun getDefaultLauncherPages(): List<LauncherPageConfig> = listOf(
        LauncherPageConfig("TIME_AWAY", "Time Away", "Phone-free stats & digital wellbeing", isEnabled = true, order = 0),
        LauncherPageConfig("HOME", "Home", "Clock, greeting & scribble canvas", isEnabled = true, order = 1),
        LauncherPageConfig("WIDGETS", "Widgets", "Glass-UI styled widgets & media dashboard", isEnabled = true, order = 2),
        LauncherPageConfig("RSS_FEED", "News Feed", "Curated RSS headlines & reader", isEnabled = true, order = 3),
        LauncherPageConfig("ALL_APPS", "All Apps & Finder", "App drawer & OneUI global search", isEnabled = true, order = 4)
    )

    suspend fun getLauncherPages(): List<LauncherPageConfig> = withContext(Dispatchers.IO) {
        val raw = settingDao.getSettingValue("launcher_pages_config_v1")
        if (raw.isNullOrBlank()) {
            val defaults = getDefaultLauncherPages()
            saveLauncherPages(defaults)
            defaults
        } else {
            try {
                val arr = JSONArray(raw)
                val list = mutableListOf<LauncherPageConfig>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    list.add(
                        LauncherPageConfig(
                            screenName = obj.getString("screenName"),
                            title = obj.getString("title"),
                            subtitle = obj.optString("subtitle", ""),
                            isEnabled = obj.optBoolean("isEnabled", true),
                            order = obj.optInt("order", i)
                        )
                    )
                }
                val defaults = getDefaultLauncherPages()
                val existingNames = list.map { it.screenName }.toSet()
                for (def in defaults) {
                    if (def.screenName !in existingNames) {
                        list.add(def.copy(order = list.size))
                    }
                }
                list.sortedBy { it.order }
            } catch (_: Exception) {
                getDefaultLauncherPages()
            }
        }
    }

    suspend fun saveLauncherPages(pages: List<LauncherPageConfig>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        pages.sortedBy { it.order }.forEachIndexed { idx, pg ->
            val obj = JSONObject().apply {
                put("screenName", pg.screenName)
                put("title", pg.title)
                put("subtitle", pg.subtitle)
                put("isEnabled", if (pg.screenName == "HOME") true else pg.isEnabled)
                put("order", idx)
            }
            arr.put(obj)
        }
        settingDao.setSetting(LauncherSettingEntity("launcher_pages_config_v1", arr.toString()))
    }

    suspend fun getBoundWidgets(): List<BoundWidgetItem> = withContext(Dispatchers.IO) {
        val raw = settingDao.getSettingValue("bound_widgets_v1")
        if (raw.isNullOrBlank()) return@withContext emptyList()
        try {
            val arr = JSONArray(raw)
            val list = mutableListOf<BoundWidgetItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    BoundWidgetItem(
                        appWidgetId = obj.getInt("appWidgetId"),
                        providerPackage = obj.optString("providerPackage", ""),
                        providerClass = obj.optString("providerClass", ""),
                        label = obj.optString("label", "Widget"),
                        heightDp = obj.optInt("heightDp", 180),
                        glassPresetId = obj.optString("glassPresetId", "liquid"),
                        forceLiquidGlass = obj.optBoolean("forceLiquidGlass", true)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveBoundWidgets(widgets: List<BoundWidgetItem>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        widgets.forEach { w ->
            val obj = JSONObject().apply {
                put("appWidgetId", w.appWidgetId)
                put("providerPackage", w.providerPackage)
                put("providerClass", w.providerClass)
                put("label", w.label)
                put("heightDp", w.heightDp)
                put("glassPresetId", w.glassPresetId)
                put("forceLiquidGlass", w.forceLiquidGlass)
            }
            arr.put(obj)
        }
        settingDao.setSetting(LauncherSettingEntity("bound_widgets_v1", arr.toString()))
    }

    suspend fun getCustomAppIcons(): Map<String, CustomAppIconOverride> = withContext(Dispatchers.IO) {
        IconPackManager.deserializeCustomOverrides(settingDao.getSettingValue("custom_app_icons_json"))
    }

    suspend fun saveCustomAppIcons(overrides: Map<String, CustomAppIconOverride>) = withContext(Dispatchers.IO) {
        settingDao.setSetting(
            LauncherSettingEntity("custom_app_icons_json", IconPackManager.serializeCustomOverrides(overrides))
        )
    }

    suspend fun getFolderAppOrders(): Map<String, List<String>> = withContext(Dispatchers.IO) {
        deserializeFolderOrders(settingDao.getSettingValue("folder_app_orders_json"))
    }

    suspend fun saveFolderAppOrders(orders: Map<String, List<String>>) = withContext(Dispatchers.IO) {
        settingDao.setSetting(
            LauncherSettingEntity("folder_app_orders_json", serializeFolderOrders(orders))
        )
    }

    suspend fun getAllSettingsSnapshot(): Map<String, String> = withContext(Dispatchers.IO) {
        settingDao.getAllSettingsOnce().associate { it.key to it.value }
    }

    suspend fun getAllFeedsSnapshot(): List<RssFeedEntity> = withContext(Dispatchers.IO) {
        rssDao.getAllFeeds().first()
    }

    suspend fun applyBackupSettings(settings: Map<String, String>): Int = withContext(Dispatchers.IO) {
        val entities = settings.entries
            .filter { (key, _) -> key !in AetherBackupManager.EXCLUDED_SETTING_KEYS }
            .map { (key, value) -> LauncherSettingEntity(key, value) }
        if (entities.isNotEmpty()) {
            settingDao.setSettings(entities)
        }
        entities.size
    }

    suspend fun restoreBackupFeeds(feeds: List<BackupFeedEntry>): Int = withContext(Dispatchers.IO) {
        if (feeds.isEmpty()) return@withContext 0
        val existingUrls = rssDao.getAllFeeds().first().map { it.url.trim().lowercase(Locale.ROOT) }.toMutableSet()
        var added = 0
        for (feed in feeds) {
            val cleanUrl = feed.url.trim()
            if (cleanUrl.isBlank()) continue
            val norm = cleanUrl.lowercase(Locale.ROOT)
            if (norm !in existingUrls) {
                rssDao.insertFeed(
                    RssFeedEntity(
                        title = feed.title.ifBlank { cleanUrl },
                        url = cleanUrl,
                        category = feed.category.ifBlank { "News" },
                        isEnabled = feed.isEnabled
                    )
                )
                existingUrls.add(norm)
                added++
            }
        }
        added
    }

    companion object {
        fun applyFolderOrder(apps: List<AppItem>, savedOrder: List<String>?): List<AppItem> {
            if (savedOrder.isNullOrEmpty()) {
                return apps.sortedBy { it.label.lowercase(Locale.ROOT) }
            }
            val indexMap = HashMap<String, Int>(savedOrder.size * 2)
            savedOrder.forEachIndexed { idx, key ->
                if (!indexMap.containsKey(key)) {
                    indexMap[key] = idx
                }
            }
            return apps.sortedWith(
                compareBy<AppItem>(
                    { indexMap[it.id] ?: indexMap[it.packageName] ?: Int.MAX_VALUE },
                    { it.label.lowercase(Locale.ROOT) }
                )
            )
        }

        fun serializeFolderOrders(orders: Map<String, List<String>>): String {
            if (orders.isEmpty()) return "{}"
            fun esc(s: String): String = s.replace("\\", "\\\\").replace("\"", "\\\"")
            return orders.entries
                .filter { it.value.isNotEmpty() }
                .joinToString(",", prefix = "{", postfix = "}") { (catId, ids) ->
                    val arrJson = ids.joinToString(",", prefix = "[", postfix = "]") { "\"${esc(it)}\"" }
                    "\"${esc(catId)}\":$arrJson"
                }
        }

        fun deserializeFolderOrders(raw: String?): Map<String, List<String>> {
            if (raw.isNullOrBlank()) return emptyMap()
            val entryRegex = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"\\s*:\\s*\\[(.*?)\\]", RegexOption.DOT_MATCHES_ALL)
            val strRegex = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"")
            val result = linkedMapOf<String, List<String>>()
            for (m in entryRegex.findAll(raw)) {
                val catId = m.groupValues[1]
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")
                    .trim()
                if (catId.isBlank()) continue
                val items = strRegex.findAll(m.groupValues[2])
                    .map {
                        it.groupValues[1]
                            .replace("\\\"", "\"")
                            .replace("\\\\", "\\")
                            .trim()
                    }
                    .filter { it.isNotBlank() }
                    .toList()
                if (items.isNotEmpty()) {
                    result[catId] = items
                }
            }
            return result
        }
    }
}
