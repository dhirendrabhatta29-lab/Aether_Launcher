package com.freelauncher.app.ui.viewmodel

import android.app.Application
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import androidx.compose.ui.graphics.toArgb
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.freelauncher.app.data.db.*
import com.freelauncher.app.data.models.*
import com.freelauncher.app.data.repository.LauncherRepository
import com.freelauncher.app.data.service.*
import com.freelauncher.app.ui.components.ClockStyle
import com.freelauncher.app.ui.components.TimeCardHorizontalAlign
import com.freelauncher.app.ui.components.TimeCardVerticalAlign
import com.freelauncher.app.ui.theme.DesignElementStyle
import com.freelauncher.app.ui.theme.LauncherFont
import com.freelauncher.app.ui.theme.LauncherThemeMode
import com.freelauncher.app.ui.theme.LauncherWallpaper
import com.freelauncher.app.ui.theme.LiquidGlassPreset
import com.freelauncher.app.ui.util.ScribbleBrushType
import com.freelauncher.app.ui.util.ScribbleTunerConfig
import com.freelauncher.app.ui.util.SecurityHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

enum class LauncherScreen {
    HOME,
    SIX_APPS,
    ALL_APPS,
    FINDER,
    RSS_FEED,
    TIME_AWAY,
    WIDGETS,
    PAGE_3
}

enum class SwipeDirection {
    UP,
    DOWN,
    LEFT,
    RIGHT
}

data class LauncherUiState(
    val currentScreen: LauncherScreen = LauncherScreen.HOME,
    val clockStyle: ClockStyle = ClockStyle.LARGE_DIGITAL,
    val timeCardVAlign: TimeCardVerticalAlign = TimeCardVerticalAlign.CENTER,
    val timeCardHAlign: TimeCardHorizontalAlign = TimeCardHorizontalAlign.CENTER,
    val timeCardOffsetX: Float = 0f,
    val timeCardOffsetY: Float = 0f,
    val timeCardScale: Float = 1.0f,
    val fontFamily: LauncherFont = LauncherFont.MONOSPACE,
    val themeMode: LauncherThemeMode = LauncherThemeMode.OLED_BLACK,
    val wallpaperId: String = "system_wallpaper",
    val customWallpaperUri: String? = null,
    val wallpaperDim: Float = 0.25f,
    val showMonograms: Boolean = false,
    val customGreeting: String = "auto",
    val installedApps: List<AppItem> = emptyList(),
    val pinnedApps: List<AppItem> = emptyList(),
    val categories: List<AppCategoryInfo> = emptyList(),
    val categorizedApps: Map<AppCategory, List<AppItem>> = emptyMap(),
    val notes: List<NoteEntity> = emptyList(),
    val events: List<CalendarEventEntity> = emptyList(),
    val feeds: List<RssFeedEntity> = emptyList(),
    val articles: List<RssArticleEntity> = emptyList(),
    val isSyncingRss: Boolean = false,
    val rssSyncMessage: String? = null,
    val focusSessions: List<FocusSessionEntity> = emptyList(),
    val focusTimerSecondsLeft: Int = 0,
    val isFocusTimerRunning: Boolean = false,
    val hasUsagePermission: Boolean = false,
    val weeklyFocusHistory: List<FocusDayUsageData> = emptyList(),
    val timeAwayStats: TimeAwayStats? = null,
    val searchQuery: String = "",
    val finderQuery: String = "",
    val selectedAppForPinning: AppItem? = null,
    val showMultiPinDialog: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val showCategoryManagerSheet: Boolean = false,
    val showAddCategoryDialog: Boolean = false,
    val showRssManagerDialog: Boolean = false,
    val showWallpaperPicker: Boolean = false,
    val showAtmosphericCreator: Boolean = false,
    val customWallpapers: List<LauncherWallpaper> = emptyList(),
    val isClockEditMode: Boolean = false,
    val showGestureHints: Boolean = false,
    val showNewsFeed: Boolean = true,
    val showTimeAway: Boolean = true,
    val isPinnedOnlyLocked: Boolean = false,
    val pinnedLockFeedbackMessage: String? = null,
    val isBiometricLockEnabled: Boolean = false,
    val pendingBiometricUnlock: Boolean = false,
    val biometricAuthTrigger: Long = 0L,
    val lockMethod: String = "pin",
    val customPin: String = "",
    val pinSalt: String = "",
    val pinHash: String = "",
    val pinLockoutSeconds: Int = 0,
    val showSetPinDialog: Boolean = false,
    val showPinUnlockSheet: Boolean = false,
    val isSearchOnlyMode: Boolean = false,
    val showOnboardingGuide: Boolean = false,
    val showRearrangePinnedDialog: Boolean = false,
    val showAboutSheet: Boolean = false,
    val showBackupSheet: Boolean = false,
    val showWeatherBatteryGlance: Boolean = false,
    val temperatureUnit: String = "F",
    val enableSwipeDownSearch: Boolean = false,
    val enableScribbleSearch: Boolean = true,
    val scribbleSpeedMs: Int = 550,
    val enableMindfulPause: Boolean = false,
    val appPendingMindfulPause: AppItem? = null,
    val sixAppsScale: Float = 0.9f,
    val batteryLevel: Int = 100,
    val isBatteryCharging: Boolean = false,
    val weatherText: String? = null,
    val enableLandscapeMode: Boolean = false,
    val iconDisplayMode: IconDisplayMode = IconDisplayMode.TEXT_ONLY,
    val selectedIconPackPackage: String = "",
    val minimalIconPackConfig: MinimalIconPackConfig = MinimalIconPackConfig(),
    val installedIconPacks: List<IconPackInfo> = emptyList(),
    val showMinimalIconPackCreator: Boolean = false,
    val appDrawerStyle: AppDrawerStyle = AppDrawerStyle.NEO_MINIMAL,
    val sixAppsAlignment: SixAppsAlignment = SixAppsAlignment.LEFT,
    val allAppsAlignment: AllAppsAlignment = AllAppsAlignment.LEFT,
    val hideEverythingOnHome: Boolean = false,
    val isScribbleSearchMode: Boolean = false,
    val disableSixAppsView: Boolean = false,
    val homeCustomShortcut: String = "music",
    val showMusicPlayerOverlay: Boolean = false,
    val mediaPlaybackInfo: MediaPlaybackInfo = MediaPlaybackInfo(),
    val wallpaperTintColorLong: Long = 0L,
    val wallpaperTintAlpha: Float = 0.0f,
    val scribbleTunerConfig: ScribbleTunerConfig = ScribbleTunerConfig(),
    val showScribbleTunerSheet: Boolean = false,
    val launcherPages: List<LauncherPageConfig> = emptyList(),
    val showPageManagerSheet: Boolean = false,
    val boundWidgets: List<BoundWidgetItem> = emptyList(),
    val forceLiquidGlassWidgets: Boolean = true,
    val autoShowKeyboardInAllApps: Boolean = false,
    val designElementStyle: DesignElementStyle = DesignElementStyle.GLASSMORPHISM,
    val liquidGlassPreset: LiquidGlassPreset = LiquidGlassPreset.LIQUID,
    val finderSearchBundle: FinderGlobalSearchBundle = FinderGlobalSearchBundle(),
    val finderPermissions: FinderPermissionStatus = FinderPermissionStatus(),
    val isRootSearchEnabled: Boolean = false,
    val mostUsedApps: List<AppItem> = emptyList(),
    val autoRecommendQuickApps: Boolean = false,
    val finderButtonPlacement: String = "bottom_right",
    val topPage: String? = null,
    val leftPage: String? = "SIX_APPS",
    val rightPage: String? = "RSS_FEED",
    val bottomPage: String? = "ALL_APPS",
    val autoLaunchSingleScribbleMatch: Boolean = true,
    val frostedSectionBackgrounds: Boolean = true,
    val homeWidgetIds: Set<Int> = emptySet(),
    val homeWidgetGridSizes: Map<Int, Pair<Int, Int>> = emptyMap(),
    val frostIntensity: Float = 0.65f,
    val scribbleZoneTopRatio: Float = 0.26f,
    val enableNiagaraAlphabetSlider: Boolean = true,
    val enableRootDoubleTapSleep: Boolean = true,
    val showTelemetryHomeWidget: Boolean = false,
    val hideStatusBarClockOnHome: Boolean = false,
    val enableWallpaperZoom: Boolean = true,
    val isWidgetsLayoutLocked: Boolean = false,
    val clockBackgroundStyle: String = "none", // "none", "solid", "material3", "blur", "frosted", "liquid"
    val homeQuickIconsStyle: String = "frosted", // "none", "solid", "material3", "blur", "frosted", "liquid"
    val homeQuickIconsSizeDp: Int = 38,
    val homeQuickIconKeys: List<String> = listOf("music", "phone"),
    val showHomeStickyNote: Boolean = false,
    val homeStickyNoteText: String = "",
    val stickyNoteStyle: String = "liquid", // "liquid", "frosted", "blur", "material3", "solid", "classy"
    val stickyNoteFontPath: String = "",
    val enableLoopingHomeSwipes: Boolean = false,
    val pageTransitionPreset: String = "metro_smooth", // "metro_smooth", "smooth_cubic", "silky_quart", "linear_glide", "minimal_fade", "depth_zoom", "springy"
    val lastSwipeDirection: SwipeDirection = SwipeDirection.LEFT,
    val animSlideEnabled: Boolean = true,
    val animSlideDurationMs: Int = 480,
    val animSlideDistanceFraction: Float = 1.0f,
    val animFadeEnabled: Boolean = true,
    val animFadeDurationMs: Int = 340,
    val animScaleEnabled: Boolean = false,
    val animScaleFactor: Float = 0.96f,
    val animUseSpringPhysics: Boolean = false,
    val animSpringDamping: Float = 0.88f,
    val animSpringStiffness: Float = 170f,
    val animWallpaperDurationMs: Int = 480,
    val uniformSwipeToHomeAnim: Boolean = false,
    val uniformHomeAnimStyle: String = "fade_zoom", // "fade_zoom", "slide_up", "slide_down", "crossfade"
    val enableSamsungPagerCanvas: Boolean = true,
    val hapticsConfig: com.freelauncher.app.ui.util.HapticsConfig = com.freelauncher.app.ui.util.HapticsConfig(),
    val selectedTelemetryMetrics: List<String> = listOf("power", "temp", "ram", "net"),
    val autoLaunchSingleAllAppsMatch: Boolean = false,
    val enableSplitNotificationSwipe: Boolean = true,
    val notificationSplitRatio: Float = 0.5f,
    val geminiApiKey: String = "",
    val geminiKeyStatus: String = "idle", // "idle", "checking", "valid", "invalid"
    val cachedGeminiGreeting: String = "",
    val aiWidgets: List<com.freelauncher.app.data.service.AiWidgetSpec> = emptyList(),
    val showAiWidgetCreator: Boolean = false,
    val isGeneratingAiWidget: Boolean = false,
    val lockedAppPackages: Set<String> = emptySet(),
    val appPendingUnlock: AppItem? = null,
    val mindfulPauseDurationSec: Int = 5,
    val scribbleModelStatus: String = "downloading",
    val isAiCategorizingApps: Boolean = false,
    val aiCategorizationStatus: String? = null,
    val autoAiCategorizeNewApps: Boolean = false,
    val customAppIcons: Map<String, com.freelauncher.app.data.service.CustomAppIconOverride> = emptyMap(),
    val appPendingIconPicker: AppItem? = null,
    val showIconPackSheetFromDrawer: Boolean = false,
    val folderAppOrders: Map<String, List<String>> = emptyMap(),
    val cachedGeminiGreetingTs: Long = 0L,
    val geminiGreetingIntervalMin: Int = 60,
    val isRefreshingGeminiGreeting: Boolean = false,
    val homeElementsConfig: HomeElementsConfig = HomeElementsConfig(),
    val enableUnlockRipple: Boolean = true,
    val unlockRippleSensorY: Float = 0.83f,
    val unlockRippleTriggerCount: Int = 0,
    val themeAccentPreset: com.freelauncher.app.ui.theme.ThemeAccentPreset = com.freelauncher.app.ui.theme.ThemeAccentPreset.DEFAULT,
    val themeContrastMode: com.freelauncher.app.ui.theme.ThemeContrastMode = com.freelauncher.app.ui.theme.ThemeContrastMode.BALANCED,
    val finderButtonOffsetYDp: Int = 44,
    val finderButtonOffsetXDp: Int = 24,
    val unlockRippleStrength: Float = 1.0f,
    val unlockRippleSpeed: Float = 1.0f,
    val aiIconRecipes: Map<String, com.freelauncher.app.data.service.AiIconStyleRecipe> = emptyMap(),
    val isAnalyzingAiIcons: Boolean = false,
    val aiIconStatus: String? = null,
    val rssCompactMode: Boolean = false,
    val rssShowThumbnails: Boolean = true,
    val rssFontScale: Float = 1.0f,
    // v10.1.0 features
    val amoledInBatterySaver: Boolean = true,
    val isPowerSaveMode: Boolean = false,
    val appCustomizations: Map<String, com.freelauncher.app.data.models.AppItemCustomization> = emptyMap(),
    val frozenPackages: Set<String> = emptySet(),
    val contextProfiles: List<com.freelauncher.app.data.models.ContextProfile> = emptyList(),
    val activeContextProfileId: String? = null,
    val finderSearchDelayMs: Int = 0,
    val enableAutoFrameOptimize: Boolean = true
) {
    val hasPinSet: Boolean
        get() = pinHash.isNotBlank()
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = LauncherRepository(application)

    private val fastBootPrefs = application.getSharedPreferences("aether_fast_boot_home", Context.MODE_PRIVATE)
    private val geminiHistoryPrefs = application.getSharedPreferences("aether_gemini_history", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(loadFastBootState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private val launcherAppsService =
        application.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? android.content.pm.LauncherApps
    private val launcherAppsCallback = object : android.content.pm.LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: android.os.UserHandle?) {
            refreshApps(forceRefresh = true)
        }
        override fun onPackageAdded(packageName: String?, user: android.os.UserHandle?) {
            refreshApps(forceRefresh = true)
        }
        override fun onPackageChanged(packageName: String?, user: android.os.UserHandle?) {
            refreshApps(forceRefresh = true)
        }
        override fun onPackagesAvailable(packageNames: Array<out String>?, user: android.os.UserHandle?, replacing: Boolean) {
            refreshApps(forceRefresh = true)
        }
        override fun onPackagesUnavailable(packageNames: Array<out String>?, user: android.os.UserHandle?, replacing: Boolean) {
            refreshApps(forceRefresh = true)
        }
    }

    private fun loadFastBootState(): LauncherUiState {
        return try {
            if (!fastBootPrefs.getBoolean("has_snapshot", false)) return LauncherUiState()
            val quickKeysRaw = fastBootPrefs.getString("home_quick_icon_keys", null)
            val quickKeys = quickKeysRaw?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
                ?: listOf("music", "phone")
            val homeElementsRaw = fastBootPrefs.getString("home_elements_config", null)
            val homeElements = if (!homeElementsRaw.isNullOrBlank()) {
                HomeElementsConfig.deserialize(homeElementsRaw)
            } else HomeElementsConfig()
            val clockStyleId = fastBootPrefs.getString("clock_style", "large_digital") ?: "large_digital"
            val vAlignId = fastBootPrefs.getString("time_card_v_align", "center") ?: "center"
            val hAlignId = fastBootPrefs.getString("time_card_h_align", "center") ?: "center"
            val fontId = fastBootPrefs.getString("font_family", "monospace") ?: "monospace"
            val themeId = fastBootPrefs.getString("theme_style", "oled_black") ?: "oled_black"
            LauncherUiState(
                clockStyle = ClockStyle.entries.find { it.id == clockStyleId } ?: ClockStyle.LARGE_DIGITAL,
                timeCardVAlign = TimeCardVerticalAlign.entries.find { it.id == vAlignId } ?: TimeCardVerticalAlign.CENTER,
                timeCardHAlign = TimeCardHorizontalAlign.entries.find { it.id == hAlignId } ?: TimeCardHorizontalAlign.CENTER,
                timeCardOffsetX = fastBootPrefs.getFloat("time_card_offset_x", 0f),
                timeCardOffsetY = fastBootPrefs.getFloat("time_card_offset_y", 0f),
                timeCardScale = fastBootPrefs.getFloat("time_card_scale", 1.0f),
                fontFamily = LauncherFont.entries.find { it.id == fontId } ?: LauncherFont.MONOSPACE,
                themeMode = LauncherThemeMode.entries.find { it.id == themeId } ?: LauncherThemeMode.OLED_BLACK,
                wallpaperId = fastBootPrefs.getString("wallpaper_id", "system_wallpaper") ?: "system_wallpaper",
                customWallpaperUri = fastBootPrefs.getString("custom_wallpaper_uri", null)?.takeIf { it.isNotBlank() },
                wallpaperDim = fastBootPrefs.getFloat("wallpaper_dim", 0.25f),
                customGreeting = fastBootPrefs.getString("custom_greeting", "auto") ?: "auto",
                cachedGeminiGreeting = fastBootPrefs.getString("cached_gemini_greeting", "") ?: "",
                showOnboardingGuide = !fastBootPrefs.getBoolean("onboarding_completed", false),
                showWeatherBatteryGlance = fastBootPrefs.getBoolean("show_weather_battery_glance", false),
                clockBackgroundStyle = fastBootPrefs.getString("clock_background_style", "none") ?: "none",
                homeQuickIconsStyle = fastBootPrefs.getString("home_quick_icons_style", "frosted") ?: "frosted",
                homeQuickIconsSizeDp = fastBootPrefs.getInt("home_quick_icons_size_dp", 38),
                homeQuickIconKeys = quickKeys,
                showHomeStickyNote = fastBootPrefs.getBoolean("show_home_sticky_note", false),
                homeStickyNoteText = fastBootPrefs.getString("home_sticky_note_text", "") ?: "",
                finderButtonOffsetXDp = fastBootPrefs.getInt("finder_button_offset_x_dp", 24),
                finderButtonOffsetYDp = fastBootPrefs.getInt("finder_button_offset_y_dp", 44),
                homeElementsConfig = homeElements
            )
        } catch (_: Throwable) {
            LauncherUiState()
        }
    }

    private fun persistFastBootState(s: LauncherUiState) {
        try {
            fastBootPrefs.edit()
                .putBoolean("has_snapshot", true)
                .putString("clock_style", s.clockStyle.id)
                .putString("time_card_v_align", s.timeCardVAlign.id)
                .putString("time_card_h_align", s.timeCardHAlign.id)
                .putFloat("time_card_offset_x", s.timeCardOffsetX)
                .putFloat("time_card_offset_y", s.timeCardOffsetY)
                .putFloat("time_card_scale", s.timeCardScale)
                .putString("font_family", s.fontFamily.id)
                .putString("theme_style", s.themeMode.id)
                .putString("wallpaper_id", s.wallpaperId)
                .putString("custom_wallpaper_uri", s.customWallpaperUri ?: "")
                .putFloat("wallpaper_dim", s.wallpaperDim)
                .putString("custom_greeting", s.customGreeting)
                .putString("cached_gemini_greeting", s.cachedGeminiGreeting)
                .putBoolean("onboarding_completed", !s.showOnboardingGuide)
                .putBoolean("show_weather_battery_glance", s.showWeatherBatteryGlance)
                .putString("clock_background_style", s.clockBackgroundStyle)
                .putString("home_quick_icons_style", s.homeQuickIconsStyle)
                .putInt("home_quick_icons_size_dp", s.homeQuickIconsSizeDp)
                .putString("home_quick_icon_keys", s.homeQuickIconKeys.joinToString(","))
                .putBoolean("show_home_sticky_note", s.showHomeStickyNote)
                .putString("home_sticky_note_text", s.homeStickyNoteText)
                .putInt("finder_button_offset_x_dp", s.finderButtonOffsetXDp)
                .putInt("finder_button_offset_y_dp", s.finderButtonOffsetYDp)
                .putString("home_elements_config", HomeElementsConfig.serialize(s.homeElementsConfig))
                .apply()
        } catch (_: Throwable) {}
    }

    private val _scribbleSearchState = MutableStateFlow(com.freelauncher.app.ui.util.ScribbleSearchState())
    val scribbleSearchState: StateFlow<com.freelauncher.app.ui.util.ScribbleSearchState> = _scribbleSearchState.asStateFlow()
    private var scribbleRecognitionJob: Job? = null
    private var weatherJob: Job? = null
    private var lockoutJob: Job? = null
    private var failedPinAttempts = 0
    private var metroMigrationTriggered = false
    private var v710MigrationTriggered = false
    private val autoAiCheckedPackages = mutableSetOf<String>()

    private val _currentTime = MutableStateFlow(Date())
    val currentTime: StateFlow<Date> = _currentTime.asStateFlow()

    private val weatherService = WeatherService(application)
    val iconPackManager = IconPackManager(application)
    val mediaSessionManager = NomaMediaSessionManager(application)
    val scribbleRecognizer = com.freelauncher.app.data.service.ScribbleRecognizer(application)

    init {
        try {
            launcherAppsService?.registerCallback(launcherAppsCallback)
        } catch (_: Throwable) {}
        startTimeTicker()
        observeMediaSession()
        observeScribbleModelStatus()
        loadSettings()
        observeDatabase()
        refreshApps()
        syncFeeds()
        refreshDigitalWellbeingStats()
        startBatteryAndWeatherMonitoring()
        startGeminiGreetingAutoRefresh()
    }

    private fun startGeminiGreetingAutoRefresh() {
        viewModelScope.launch {
            while (isActive) {
                delay(300_000L)
                val s = _uiState.value
                if (s.customGreeting == "gemini_ai" && s.geminiApiKey.isNotBlank()) {
                    refreshGeminiGreeting(force = false)
                }
            }
        }
    }

    private fun observeScribbleModelStatus() {
        viewModelScope.launch {
            scribbleRecognizer.modelStatus.collect { status ->
                _uiState.update { it.copy(scribbleModelStatus = status) }
            }
        }
    }

    private fun observeMediaSession() {
        viewModelScope.launch {
            mediaSessionManager.playbackInfo.collect { info ->
                _uiState.update { it.copy(mediaPlaybackInfo = info) }
            }
        }
    }

    private fun startTimeTicker() {
        viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                val now = System.currentTimeMillis()
                _currentTime.value = Date(now)
                // #14: Minute-only updates for clocks that do not display seconds
                val styleId = _uiState.value.clockStyle.id
                val needsSeconds = styleId.contains("second", ignoreCase = true) ||
                    styleId == "minimal_analog" ||
                    styleId == "orbital_analog"
                val waitMs = if (needsSeconds) {
                    (1000L - (now % 1000L)).coerceIn(250L, 1000L)
                } else {
                    (60_000L - (now % 60_000L)).coerceIn(1000L, 60_000L)
                }
                delay(waitMs.milliseconds)
            }
        }
    }

    private fun loadSettings() {
        viewModelScope.launch {
            repository.allSettings.collect { settingsMap ->
                val clockStyleId = settingsMap["clock_style"] ?: "large_digital"
                val vAlignId = settingsMap["time_card_v_align"] ?: "center"
                val hAlignId = settingsMap["time_card_h_align"] ?: "center"
                val offsetX = settingsMap["time_card_offset_x"]?.toFloatOrNull() ?: 0f
                val offsetY = settingsMap["time_card_offset_y"]?.toFloatOrNull() ?: 0f
                val cardScale = settingsMap["time_card_scale"]?.toFloatOrNull() ?: 1.0f
                val fontId = settingsMap["font_family"] ?: "monospace"
                val themeId = settingsMap["theme_style"] ?: "oled_black"
                val rawWallpaperId = settingsMap["wallpaper_id"]
                val wallpaperId = if (rawWallpaperId == null || rawWallpaperId == "cyber_noir" || rawWallpaperId == "paper_craft_sunset") "system_wallpaper" else rawWallpaperId
                val customWallpaperUri = settingsMap["custom_wallpaper_uri"]?.takeIf { it.isNotBlank() }
                val wallpaperDim = settingsMap["wallpaper_dim"]?.toFloatOrNull() ?: 0.25f
                val showMonograms = settingsMap["show_monograms"] == "true"
                val greeting = settingsMap["custom_greeting"] ?: "auto"
                val biometricLock = settingsMap["biometric_lock_enabled"] == "true"
                val gestureHints = settingsMap["show_gesture_hints"] == "true"
                val showNewsFeed = settingsMap["show_news_feed"] != "false"
                val showTimeAway = settingsMap["show_time_away"] != "false"
                val onboardingCompleted = settingsMap["onboarding_completed"] == "true"
                val showWeatherGlance = settingsMap["show_weather_battery_glance"] == "true"
                val tempUnit = settingsMap["temperature_unit"] ?: "F"
                val enableSwipeDownSearch = settingsMap["enable_swipe_down_search"] == "true"
                val enableScribbleSearch = settingsMap["enable_scribble_search"] != "false"
                val scribbleSpeedMs = settingsMap["scribble_speed_ms"]?.toIntOrNull()?.coerceIn(200, 1200) ?: 550
                val enableMindfulPause = settingsMap["enable_mindful_pause"] == "true"
                val sixAppsScale = settingsMap["six_apps_scale"]?.toFloatOrNull() ?: 0.9f
                val lockMethod = settingsMap["lock_method"] ?: "pin"
                
                var pinSalt = settingsMap["pin_salt"] ?: ""
                var pinHash = settingsMap["pin_hash"] ?: ""
                val legacyPin = settingsMap["custom_launcher_pin"] ?: ""

                if (pinHash.isBlank() && legacyPin.isNotBlank()) {
                    val (mSalt, mHash) = SecurityHelper.createPinHashPair(legacyPin)
                    pinSalt = mSalt
                    pinHash = mHash
                    viewModelScope.launch {
                        repository.updateSetting("pin_salt", mSalt)
                        repository.updateSetting("pin_hash", mHash)
                        repository.updateSetting("custom_launcher_pin", "")
                    }
                }

                val enableLandscapeMode = settingsMap["enable_landscape_mode"] == "true"

                val iconDisplayMode = repository.getIconDisplayMode()
                val selectedIconPackPackage = repository.getSelectedIconPack()
                val minimalIconPackConfig = repository.getMinimalIconPackConfig()
                val installedIconPacks = withContext(Dispatchers.IO) { iconPackManager.getInstalledIconPacks() }
                val appDrawerStyle = repository.getAppDrawerStyle()
                val sixAppsAlignment = repository.getSixAppsAlignment()
                val allAppsAlignment = repository.getAllAppsAlignment()
                val hideEverythingOnHome = repository.getHideEverythingOnHome()

                val disableSixAppsView = repository.getDisableSixAppsView() || (settingsMap["disable_six_apps_view"] == "true")
                val homeCustomShortcut = repository.getHomeCustomShortcut()
                val wallpaperTintColorLong = settingsMap["wallpaper_tint_color"]?.toLongOrNull() ?: 0L
                val wallpaperTintAlpha = settingsMap["wallpaper_tint_alpha"]?.toFloatOrNull() ?: 0.0f
                val scribbleBrush = ScribbleBrushType.fromId(settingsMap["scribble_brush_type"] ?: "fountain_pen")
                val scribbleSize = settingsMap["scribble_base_size_dp"]?.toFloatOrNull() ?: 5.5f
                val scribbleStreamline = settingsMap["scribble_streamline"]?.toFloatOrNull() ?: 0.65f
                val scribbleTaper = settingsMap["scribble_taper"]?.toFloatOrNull() ?: 0.70f
                val scribbleGlow = settingsMap["scribble_glow"]?.toFloatOrNull() ?: 0.35f
                val scribbleFadeTail = settingsMap["scribble_fade_tail"] != "false"
                val scribbleSmartFilter = settingsMap["scribble_smart_swipe_filter"] != "false"
                val scribbleAnimStyle = com.freelauncher.app.ui.util.ScribbleAnimationStyle.fromId(
                    settingsMap["scribble_anim_style"] ?: "comet_spark"
                )
                val scribbleColorMode = com.freelauncher.app.ui.util.ScribbleColorMode.fromId(
                    settingsMap["scribble_color_mode"] ?: "theme_primary"
                )
                val scribbleTunerConfig = ScribbleTunerConfig(
                    brushType = scribbleBrush,
                    baseSizeDp = scribbleSize,
                    streamlineSmoothing = scribbleStreamline,
                    taperStrength = scribbleTaper,
                    glowIntensity = scribbleGlow,
                    fadeOutTail = scribbleFadeTail,
                    smartSwipeFilter = scribbleSmartFilter,
                    animationStyle = scribbleAnimStyle,
                    colorMode = scribbleColorMode
                )
                val launcherPages = repository.getLauncherPages()
                val boundWidgets = repository.getBoundWidgets()
                val forceLiquidGlassWidgets = settingsMap["force_liquid_glass_widgets"] != "false"
                val autoShowKeyboardInAllApps = settingsMap["auto_show_keyboard_all_apps"] == "true"
                val designElementStyle = DesignElementStyle.fromId(settingsMap["design_element_style"] ?: "glassmorphism")
                val liquidGlassPreset = LiquidGlassPreset.fromId(settingsMap["liquid_glass_preset"] ?: "liquid")
                val isRootSearchEnabled = settingsMap["root_search_enabled"] == "true"
                val finderPermissions = UniversalSearchManager.checkFinderPermissions(getApplication())
                val autoRecommendQuickApps = settingsMap["auto_recommend_quick_apps"] == "true"
                val finderButtonPlacement = settingsMap["finder_button_placement"] ?: "bottom_right"
                val topPage = if (settingsMap.containsKey("page_slot_top")) settingsMap["page_slot_top"]?.takeIf { it.isNotBlank() } else null
                val leftPage = if (settingsMap.containsKey("page_slot_left")) settingsMap["page_slot_left"]?.takeIf { it.isNotBlank() } else "SIX_APPS"
                val rightPage = if (settingsMap.containsKey("page_slot_right")) settingsMap["page_slot_right"]?.takeIf { it.isNotBlank() } else "RSS_FEED"
                val bottomPage = if (settingsMap.containsKey("page_slot_bottom")) settingsMap["page_slot_bottom"]?.takeIf { it.isNotBlank() } else "ALL_APPS"
                val autoLaunchSingleScribbleMatch = settingsMap["auto_launch_single_scribble_match"] != "false"
                val frostedSectionBackgrounds = settingsMap["frosted_section_backgrounds"] != "false"
                val homeWidgetIds = settingsMap["home_widget_ids"]
                    ?.split(",")
                    ?.mapNotNull { it.trim().toIntOrNull() }
                    ?.toSet()
                    ?: emptySet()
                val homeWidgetGridSizes = settingsMap["home_widget_grid_sizes"]
                    ?.split(",")
                    ?.mapNotNull { token ->
                        val parts = token.trim().split(":")
                        if (parts.size == 3) {
                            val id = parts[0].toIntOrNull()
                            val c = parts[1].toIntOrNull()?.coerceIn(1, 4)
                            val r = parts[2].toIntOrNull()?.coerceIn(1, 4)
                            if (id != null && c != null && r != null) id to (c to r) else null
                        } else null
                    }
                    ?.toMap()
                    ?: emptyMap()
                val frostIntensity = settingsMap["frost_intensity"]?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.65f
                val scribbleZoneTopRatio = settingsMap["scribble_zone_top_ratio"]?.toFloatOrNull()?.coerceIn(0.15f, 0.75f) ?: 0.26f
                val enableNiagaraAlphabetSlider = settingsMap["enable_niagara_alphabet_slider"] != "false"
                val enableRootDoubleTapSleep = settingsMap["enable_root_double_tap_sleep"] != "false"
                val showTelemetryHomeWidget = settingsMap["show_telemetry_home_widget"] == "true"
                val hideStatusBarClockOnHome = settingsMap["hide_status_bar_clock_on_home"] == "true"
                val enableWallpaperZoom = settingsMap["enable_wallpaper_zoom"] != "false"
                val isWidgetsLayoutLocked = settingsMap["widgets_layout_locked"] == "true"
                val clockBackgroundStyle = settingsMap["clock_background_style"] ?: "none"
                val homeQuickIconsStyle = settingsMap["home_quick_icons_style"] ?: "frosted"
                val homeQuickIconsSizeDp = settingsMap["home_quick_icons_size_dp"]?.toIntOrNull()?.coerceIn(28, 56) ?: 38
                val homeQuickIconKeys = settingsMap["home_quick_icon_keys"]
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    ?.ifEmpty { listOf("music", "phone") }
                    ?: listOf("music", "phone")
                val showHomeStickyNote = settingsMap["show_home_sticky_note"] == "true"
                val homeStickyNoteText = settingsMap["home_sticky_note_text"] ?: ""
                val stickyNoteStyle = settingsMap["sticky_note_style"] ?: "liquid"
                val stickyNoteFontPath = settingsMap["sticky_note_font_path"] ?: ""
                val enableLoopingHomeSwipes = settingsMap["enable_looping_home_swipes"] == "true"
                val needsMetroDefault = settingsMap["metro_default_applied_v78"] != "true"
                if (needsMetroDefault && !metroMigrationTriggered) {
                    metroMigrationTriggered = true
                    viewModelScope.launch {
                        repository.updateSetting("metro_default_applied_v78", "true")
                        repository.updateSetting("page_transition_preset", "metro_smooth")
                        repository.updateSetting("anim_use_spring_physics", "false")
                        repository.updateSetting("anim_slide_enabled", "true")
                        repository.updateSetting("anim_slide_duration_ms", "480")
                        repository.updateSetting("anim_slide_distance_fraction", "1.0")
                        repository.updateSetting("anim_fade_enabled", "true")
                        repository.updateSetting("anim_fade_duration_ms", "340")
                        repository.updateSetting("anim_scale_enabled", "false")
                        repository.updateSetting("anim_wallpaper_duration_ms", "480")
                    }
                }
                val pageTransitionPreset = if (needsMetroDefault) "metro_smooth" else (settingsMap["page_transition_preset"] ?: "metro_smooth")
                val animSlideEnabled = if (needsMetroDefault) true else (settingsMap["anim_slide_enabled"] != "false")
                val animSlideDurationMs = if (needsMetroDefault) 480 else (settingsMap["anim_slide_duration_ms"]?.toIntOrNull()?.coerceIn(150, 900) ?: 480)
                val animSlideDistanceFraction = if (needsMetroDefault) 1.0f else (settingsMap["anim_slide_distance_fraction"]?.toFloatOrNull()?.coerceIn(0.15f, 1.0f) ?: 1.0f)
                val animFadeEnabled = if (needsMetroDefault) true else (settingsMap["anim_fade_enabled"] != "false")
                val animFadeDurationMs = if (needsMetroDefault) 340 else (settingsMap["anim_fade_duration_ms"]?.toIntOrNull()?.coerceIn(100, 800) ?: 340)
                val animScaleEnabled = if (needsMetroDefault) false else (settingsMap["anim_scale_enabled"] == "true")
                val animScaleFactor = settingsMap["anim_scale_factor"]?.toFloatOrNull()?.coerceIn(0.80f, 0.99f) ?: 0.96f
                val animUseSpringPhysics = if (needsMetroDefault) false else (settingsMap["anim_use_spring_physics"] == "true")
                val animSpringDamping = settingsMap["anim_spring_damping"]?.toFloatOrNull()?.coerceIn(0.45f, 1.0f) ?: 0.88f
                val animSpringStiffness = settingsMap["anim_spring_stiffness"]?.toFloatOrNull()?.coerceIn(80f, 600f) ?: 170f
                val animWallpaperDurationMs = if (needsMetroDefault) 480 else (settingsMap["anim_wallpaper_duration_ms"]?.toIntOrNull()?.coerceIn(120, 900) ?: 480)
                val uniformSwipeToHomeAnim = settingsMap["uniform_swipe_to_home_anim"] == "true"
                val uniformHomeAnimStyle = settingsMap["uniform_home_anim_style"] ?: "fade_zoom"
                val needsV710Defaults = settingsMap["v710_defaults_applied"] != "true"
                if (needsV710Defaults && !v710MigrationTriggered) {
                    v710MigrationTriggered = true
                    viewModelScope.launch {
                        repository.updateSetting("v710_defaults_applied", "true")
                        repository.updateSetting("enable_samsung_pager_canvas", "true")
                        repository.updateSetting("haptics_scroll_ticks", "true")
                    }
                }
                val enableSamsungPagerCanvas = if (needsV710Defaults) true else (settingsMap["enable_samsung_pager_canvas"] != "false")
                val buttonClicks = settingsMap["haptics_button_clicks"] != "false"
                val appLaunchH = settingsMap["haptics_app_launch"] != "false"
                val longPressH = settingsMap["haptics_long_press"] != "false"
                val scrollTicksH = if (needsV710Defaults) true else (settingsMap["haptics_scroll_ticks"] != "false")
                val swipeDetentH = settingsMap["haptics_swipe_detent"] == "true"
                val scribbleConfirmH = settingsMap["haptics_scribble_confirm"] != "false"
                val profileH = settingsMap["haptics_profile"] ?: "crisp"
                val intensityH = settingsMap["haptics_intensity"]?.toFloatOrNull()?.coerceIn(0.2f, 1.0f) ?: 0.85f
                val fallbackActions = com.freelauncher.app.ui.util.HapticsConfig.defaultActions(
                    buttonClicks = buttonClicks,
                    appLaunch = appLaunchH,
                    longPress = longPressH,
                    scrollTicks = scrollTicksH,
                    swipeDetent = swipeDetentH,
                    scribbleConfirm = scribbleConfirmH,
                    defaultProfile = profileH,
                    defaultIntensity = intensityH
                )
                val parsedActions = com.freelauncher.app.ui.util.HapticsConfig.parseActionsJson(
                    settingsMap["haptics_actions_json"],
                    fallbackActions
                )
                val hapticsConfig = com.freelauncher.app.ui.util.HapticsConfig(
                    masterEnabled = settingsMap["haptics_master_enabled"] != "false",
                    intensity = intensityH,
                    profile = profileH,
                    buttonClicks = buttonClicks,
                    appLaunch = appLaunchH,
                    longPress = longPressH,
                    scrollTicks = scrollTicksH,
                    swipeDetent = swipeDetentH,
                    scribbleConfirm = scribbleConfirmH,
                    actions = parsedActions
                )
                com.freelauncher.app.ui.util.LauncherHaptics.config = hapticsConfig
                val lockedAppPackages = settingsMap["locked_app_packages"]
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    ?.toSet()
                    ?: emptySet()
                val mindfulPauseDurationSec = settingsMap["mindful_pause_duration_sec"]?.toIntOrNull()?.let {
                    if (it in listOf(5, 10, 15)) it else 5
                } ?: 5
                val selectedTelemetryMetrics = settingsMap["selected_telemetry_metrics"]
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    ?.ifEmpty { listOf("power", "temp", "ram", "net") }
                    ?: listOf("power", "temp", "ram", "net")
                val autoLaunchSingleAllAppsMatch = settingsMap["auto_launch_single_all_apps_match"] == "true"
                val enableSplitNotificationSwipe = settingsMap["enable_split_notification_swipe"] != "false"
                val notificationSplitRatio = settingsMap["notification_split_ratio"]?.toFloatOrNull()?.coerceIn(0.2f, 0.8f) ?: 0.5f
                val geminiApiKey = settingsMap["gemini_api_key"] ?: ""
                val rawCachedGreeting = settingsMap["cached_gemini_greeting"] ?: ""
                val cachedGeminiGreeting = if (rawCachedGreeting.startsWith("AI Error:")) "" else rawCachedGreeting
                val cachedGeminiGreetingTs = settingsMap["cached_gemini_greeting_ts"]?.toLongOrNull() ?: 0L
                val geminiGreetingIntervalMin = settingsMap["gemini_greeting_interval_min"]?.toIntOrNull()?.coerceIn(15, 1440) ?: 60
                val aiWidgets = com.freelauncher.app.data.service.GeminiService.deserializeWidgets(settingsMap["ai_widgets_json"])
                val autoAiCategorizeNewApps = settingsMap["auto_ai_categorize_new_apps"] == "true"
                val customAppIcons = com.freelauncher.app.data.service.IconPackManager.deserializeCustomOverrides(
                    settingsMap["custom_app_icons_json"]
                )
                iconPackManager.setCustomOverrides(customAppIcons)
                val folderAppOrders = com.freelauncher.app.data.repository.LauncherRepository.deserializeFolderOrders(
                    settingsMap["folder_app_orders_json"]
                )
                val homeElementsConfig = HomeElementsConfig.deserialize(settingsMap["home_elements_config"])
                val enableUnlockRipple = settingsMap["enable_unlock_ripple"] != "false"
                val unlockRippleSensorY = settingsMap["unlock_ripple_sensor_y"]?.toFloatOrNull()?.coerceIn(0.68f, 0.94f) ?: 0.83f
                val themeAccentPreset = com.freelauncher.app.ui.theme.ThemeAccentPreset.fromId(
                    settingsMap["theme_accent_preset"] ?: "default"
                )
                val themeContrastMode = com.freelauncher.app.ui.theme.ThemeContrastMode.fromId(
                    settingsMap["theme_contrast_mode"] ?: "balanced"
                )
                val finderButtonOffsetYDp = settingsMap["finder_button_offset_y_dp"]?.toIntOrNull()?.coerceIn(16, 140) ?: 44
                val finderButtonOffsetXDp = settingsMap["finder_button_offset_x_dp"]?.toIntOrNull()?.coerceIn(8, 64) ?: 24
                val unlockRippleStrength = settingsMap["unlock_ripple_strength"]?.toFloatOrNull()?.coerceIn(0.4f, 1.8f) ?: 1.0f
                val unlockRippleSpeed = settingsMap["unlock_ripple_speed"]?.toFloatOrNull()?.coerceIn(0.6f, 1.6f) ?: 1.0f
                val aiIconRecipes = com.freelauncher.app.data.service.GeminiIconAssistant.deserializeRecipes(
                    settingsMap["ai_icon_recipes_json"]
                )
                iconPackManager.setAiIconRecipes(aiIconRecipes)
                val rssCompactMode = settingsMap["rss_compact_mode"] == "true"
                val rssShowThumbnails = settingsMap["rss_show_thumbnails"] != "false"
                val rssFontScale = settingsMap["rss_font_scale"]?.toFloatOrNull()?.coerceIn(0.85f, 1.3f) ?: 1.0f

                _uiState.update { state ->
                    state.copy(
                        clockStyle = ClockStyle.entries.find { it.id == clockStyleId } ?: ClockStyle.LARGE_DIGITAL,
                        timeCardVAlign = TimeCardVerticalAlign.entries.find { it.id == vAlignId } ?: TimeCardVerticalAlign.CENTER,
                        timeCardHAlign = TimeCardHorizontalAlign.entries.find { it.id == hAlignId } ?: TimeCardHorizontalAlign.CENTER,
                        timeCardOffsetX = offsetX,
                        timeCardOffsetY = offsetY,
                        timeCardScale = cardScale.coerceIn(0.5f, 2.0f),
                        fontFamily = LauncherFont.entries.find { it.id == fontId } ?: LauncherFont.MONOSPACE,
                        themeMode = LauncherThemeMode.entries.find { it.id == themeId } ?: LauncherThemeMode.OLED_BLACK,
                        wallpaperId = wallpaperId,
                        customWallpaperUri = customWallpaperUri,
                        wallpaperDim = wallpaperDim,
                        showMonograms = showMonograms,
                        customGreeting = greeting,
                        isBiometricLockEnabled = biometricLock,
                        lockMethod = lockMethod,
                        customPin = legacyPin,
                        pinSalt = pinSalt,
                        pinHash = pinHash,
                        showGestureHints = gestureHints,
                        showNewsFeed = showNewsFeed,
                        showTimeAway = showTimeAway,
                        showOnboardingGuide = !onboardingCompleted,
                        showWeatherBatteryGlance = showWeatherGlance,
                        temperatureUnit = tempUnit,
                        enableSwipeDownSearch = enableSwipeDownSearch,
                        enableScribbleSearch = enableScribbleSearch,
                        scribbleSpeedMs = scribbleSpeedMs,
                        enableMindfulPause = enableMindfulPause,
                        sixAppsScale = sixAppsScale.coerceIn(0.6f, 1.8f),
                        enableLandscapeMode = enableLandscapeMode,
                        iconDisplayMode = iconDisplayMode,
                        selectedIconPackPackage = selectedIconPackPackage,
                        minimalIconPackConfig = minimalIconPackConfig,
                        installedIconPacks = installedIconPacks,
                        appDrawerStyle = appDrawerStyle,
                        sixAppsAlignment = sixAppsAlignment,
                        allAppsAlignment = allAppsAlignment,
                        disableSixAppsView = disableSixAppsView,
                        hideEverythingOnHome = hideEverythingOnHome,
                        homeCustomShortcut = homeCustomShortcut,
                        wallpaperTintColorLong = wallpaperTintColorLong,
                        wallpaperTintAlpha = wallpaperTintAlpha,
                        scribbleTunerConfig = scribbleTunerConfig,
                        launcherPages = launcherPages,
                        boundWidgets = boundWidgets,
                        forceLiquidGlassWidgets = forceLiquidGlassWidgets,
                        autoShowKeyboardInAllApps = autoShowKeyboardInAllApps,
                        designElementStyle = designElementStyle,
                        liquidGlassPreset = liquidGlassPreset,
                        isRootSearchEnabled = isRootSearchEnabled,
                        finderPermissions = finderPermissions,
                        autoRecommendQuickApps = autoRecommendQuickApps,
                        finderButtonPlacement = finderButtonPlacement,
                        topPage = topPage,
                        leftPage = leftPage,
                        rightPage = rightPage,
                        bottomPage = bottomPage,
                        autoLaunchSingleScribbleMatch = autoLaunchSingleScribbleMatch,
                        frostedSectionBackgrounds = frostedSectionBackgrounds,
                        homeWidgetIds = homeWidgetIds,
                        homeWidgetGridSizes = homeWidgetGridSizes,
                        frostIntensity = frostIntensity,
                        scribbleZoneTopRatio = scribbleZoneTopRatio,
                        enableNiagaraAlphabetSlider = enableNiagaraAlphabetSlider,
                        enableRootDoubleTapSleep = enableRootDoubleTapSleep,
                        showTelemetryHomeWidget = showTelemetryHomeWidget,
                        hideStatusBarClockOnHome = hideStatusBarClockOnHome,
                        enableWallpaperZoom = enableWallpaperZoom,
                        isWidgetsLayoutLocked = isWidgetsLayoutLocked,
                        amoledInBatterySaver = settingsMap["amoled_in_battery_saver"]?.toBooleanStrictOrNull() ?: true,
                        appCustomizations = com.freelauncher.app.data.models.AppItemCustomization.deserializeMap(settingsMap["app_customizations_json"]),
                        contextProfiles = com.freelauncher.app.data.models.ContextProfile.deserializeList(settingsMap["context_profiles_json"]),
                        finderSearchDelayMs = settingsMap["finder_search_delay_ms"]?.toIntOrNull()?.coerceIn(0, 500) ?: 0,
                        enableAutoFrameOptimize = settingsMap["auto_frame_optimize"]?.toBooleanStrictOrNull() ?: true,
                        clockBackgroundStyle = clockBackgroundStyle,
                        homeQuickIconsStyle = homeQuickIconsStyle,
                        homeQuickIconsSizeDp = homeQuickIconsSizeDp,
                        homeQuickIconKeys = homeQuickIconKeys,
                        showHomeStickyNote = showHomeStickyNote,
                        homeStickyNoteText = homeStickyNoteText,
                        stickyNoteStyle = stickyNoteStyle,
                        stickyNoteFontPath = stickyNoteFontPath,
                        enableLoopingHomeSwipes = enableLoopingHomeSwipes,
                        pageTransitionPreset = pageTransitionPreset,
                        animSlideEnabled = animSlideEnabled,
                        animSlideDurationMs = animSlideDurationMs,
                        animSlideDistanceFraction = animSlideDistanceFraction,
                        animFadeEnabled = animFadeEnabled,
                        animFadeDurationMs = animFadeDurationMs,
                        animScaleEnabled = animScaleEnabled,
                        animScaleFactor = animScaleFactor,
                        animUseSpringPhysics = animUseSpringPhysics,
                        animSpringDamping = animSpringDamping,
                        animSpringStiffness = animSpringStiffness,
                        animWallpaperDurationMs = animWallpaperDurationMs,
                        uniformSwipeToHomeAnim = uniformSwipeToHomeAnim,
                        uniformHomeAnimStyle = uniformHomeAnimStyle,
                        enableSamsungPagerCanvas = enableSamsungPagerCanvas,
                        hapticsConfig = hapticsConfig,
                        selectedTelemetryMetrics = selectedTelemetryMetrics,
                        autoLaunchSingleAllAppsMatch = autoLaunchSingleAllAppsMatch,
                        enableSplitNotificationSwipe = enableSplitNotificationSwipe,
                        notificationSplitRatio = notificationSplitRatio,
                        geminiApiKey = geminiApiKey,
                        cachedGeminiGreeting = cachedGeminiGreeting,
                        cachedGeminiGreetingTs = cachedGeminiGreetingTs,
                        geminiGreetingIntervalMin = geminiGreetingIntervalMin,
                        aiWidgets = aiWidgets,
                        lockedAppPackages = lockedAppPackages,
                        mindfulPauseDurationSec = mindfulPauseDurationSec,
                        autoAiCategorizeNewApps = autoAiCategorizeNewApps,
                        customAppIcons = customAppIcons,
                        folderAppOrders = folderAppOrders,
                        homeElementsConfig = homeElementsConfig,
                        enableUnlockRipple = enableUnlockRipple,
                        unlockRippleSensorY = unlockRippleSensorY,
                        themeAccentPreset = themeAccentPreset,
                        themeContrastMode = themeContrastMode,
                        finderButtonOffsetYDp = finderButtonOffsetYDp,
                        finderButtonOffsetXDp = finderButtonOffsetXDp,
                        unlockRippleStrength = unlockRippleStrength,
                        unlockRippleSpeed = unlockRippleSpeed,
                        aiIconRecipes = aiIconRecipes,
                        rssCompactMode = rssCompactMode,
                        rssShowThumbnails = rssShowThumbnails,
                        rssFontScale = rssFontScale
                    )
                }
                persistFastBootState(_uiState.value)
            }
        }
    }

    fun updateHomeElementsConfig(cfg: HomeElementsConfig) {
        _uiState.update { it.copy(homeElementsConfig = cfg) }
        viewModelScope.launch {
            repository.updateSetting("home_elements_config", HomeElementsConfig.serialize(cfg))
        }
    }

    fun setEnableUnlockRipple(enabled: Boolean) {
        _uiState.update { it.copy(enableUnlockRipple = enabled) }
        viewModelScope.launch {
            repository.updateSetting("enable_unlock_ripple", enabled.toString())
        }
    }

    fun setUnlockRippleSensorY(yFraction: Float) {
        val clamped = yFraction.coerceIn(0.68f, 0.94f)
        _uiState.update { it.copy(unlockRippleSensorY = clamped) }
        viewModelScope.launch {
            repository.updateSetting("unlock_ripple_sensor_y", clamped.toString())
        }
    }

    fun triggerUnlockRipple() {
        _uiState.update { it.copy(unlockRippleTriggerCount = it.unlockRippleTriggerCount + 1) }
    }

    fun setThemeAccentPreset(preset: com.freelauncher.app.ui.theme.ThemeAccentPreset) {
        _uiState.update { it.copy(themeAccentPreset = preset) }
        viewModelScope.launch {
            repository.updateSetting("theme_accent_preset", preset.id)
        }
    }

    fun setThemeContrastMode(mode: com.freelauncher.app.ui.theme.ThemeContrastMode) {
        _uiState.update { it.copy(themeContrastMode = mode) }
        viewModelScope.launch {
            repository.updateSetting("theme_contrast_mode", mode.id)
        }
    }

    fun setFinderButtonOffsetYDp(offsetDp: Int) {
        val clamped = offsetDp.coerceIn(16, 140)
        _uiState.update { it.copy(finderButtonOffsetYDp = clamped) }
        viewModelScope.launch {
            repository.updateSetting("finder_button_offset_y_dp", clamped.toString())
        }
    }

    fun setFinderButtonOffsetXDp(offsetDp: Int) {
        val clamped = offsetDp.coerceIn(8, 64)
        _uiState.update { it.copy(finderButtonOffsetXDp = clamped) }
        viewModelScope.launch {
            repository.updateSetting("finder_button_offset_x_dp", clamped.toString())
        }
    }

    fun setUnlockRippleStrength(strength: Float) {
        val clamped = strength.coerceIn(0.4f, 1.8f)
        _uiState.update { it.copy(unlockRippleStrength = clamped) }
        viewModelScope.launch {
            repository.updateSetting("unlock_ripple_strength", clamped.toString())
        }
    }

    fun setUnlockRippleSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.6f, 1.6f)
        _uiState.update { it.copy(unlockRippleSpeed = clamped) }
        viewModelScope.launch {
            repository.updateSetting("unlock_ripple_speed", clamped.toString())
        }
    }

    fun setRssCompactMode(compact: Boolean) {
        _uiState.update { it.copy(rssCompactMode = compact) }
        viewModelScope.launch {
            repository.updateSetting("rss_compact_mode", compact.toString())
        }
    }

    fun setRssShowThumbnails(show: Boolean) {
        _uiState.update { it.copy(rssShowThumbnails = show) }
        viewModelScope.launch {
            repository.updateSetting("rss_show_thumbnails", show.toString())
        }
    }

    fun setRssFontScale(scale: Float) {
        val clamped = scale.coerceIn(0.85f, 1.3f)
        _uiState.update { it.copy(rssFontScale = clamped) }
        viewModelScope.launch {
            repository.updateSetting("rss_font_scale", clamped.toString())
        }
    }

    fun setLandscapeModeEnabled(enabled: Boolean) {
        _uiState.update { it.copy(enableLandscapeMode = enabled) }
        viewModelScope.launch {
            repository.updateSetting("enable_landscape_mode", enabled.toString())
        }
    }

    fun setHomeCustomShortcut(shortcut: String) {
        _uiState.update { it.copy(homeCustomShortcut = shortcut) }
        viewModelScope.launch {
            repository.saveHomeCustomShortcut(shortcut)
        }
    }

    fun setShowMusicPlayerOverlay(show: Boolean) {
        if (show) {
            mediaSessionManager.updateMediaSession()
        }
        _uiState.update { it.copy(showMusicPlayerOverlay = show) }
    }

    fun toggleMediaPlayPause() {
        mediaSessionManager.togglePlayPause()
    }

    fun skipMediaNext() {
        mediaSessionManager.skipToNext()
    }

    fun skipMediaPrevious() {
        mediaSessionManager.skipToPrevious()
    }

    private fun observeDatabase() {
        viewModelScope.launch {
            repository.allNotes.collect { notes ->
                _uiState.update { it.copy(notes = notes) }
            }
        }

        viewModelScope.launch {
            repository.allEvents.collect { events ->
                _uiState.update { it.copy(events = events) }
            }
        }

        viewModelScope.launch {
            repository.allFeeds.collect { feeds ->
                _uiState.update { it.copy(feeds = feeds) }
            }
        }

        viewModelScope.launch {
            repository.allArticles.collect { articles ->
                val now = System.currentTimeMillis()
                val threeHoursMs = 3L * 60L * 60L * 1000L
                val stopWords = setOf(
                    "this", "that", "with", "from", "have", "will", "been", "were", "their",
                    "about", "after", "into", "over", "under", "says", "said", "amid", "more",
                    "than", "what", "when", "where", "which", "while", "nepal", "news", "today"
                )

                val seenKeys = mutableSetOf<String>()
                val recentArticles = mutableListOf<RssArticleEntity>()
                for (article in articles) {
                    // Only keep news published within the last 3 hours
                    val ageMs = now - article.pubTimeMillis
                    if (ageMs > threeHoursMs) continue

                    val cleanLink = article.link.trim().lowercase().removeSuffix("/")
                    val cleanTitle = article.title.lowercase().replace("[^a-z0-9]".toRegex(), "").take(35)
                    val key = cleanLink.ifBlank { cleanTitle }
                    if (key.isNotBlank() && !seenKeys.contains(key) && !seenKeys.contains(cleanTitle)) {
                        seenKeys.add(key)
                        seenKeys.add(cleanTitle)
                        recentArticles.add(article)
                    }
                }

                // Multi-source consensus ranking: cluster stories reported by multiple distinct sources
                // and float multi-source stories to the top!
                fun extractKeywords(title: String): Set<String> =
                    title.lowercase()
                        .replace("[^a-z0-9\\s]".toRegex(), " ")
                        .split("\\s+".toRegex())
                        .filter { it.length >= 4 && it !in stopWords }
                        .toSet()

                val keywordsByIdx = recentArticles.map { extractKeywords(it.title) }
                val ranked = recentArticles.mapIndexed { idx, article ->
                    val kw = keywordsByIdx[idx]
                    val matchingSources = mutableSetOf(article.sourceName.lowercase().trim())
                    if (kw.size >= 2) {
                        for (otherIdx in recentArticles.indices) {
                            if (otherIdx == idx) continue
                            val other = recentArticles[otherIdx]
                            val otherSrc = other.sourceName.lowercase().trim()
                            if (otherSrc in matchingSources) continue
                            val otherKw = keywordsByIdx[otherIdx]
                            val overlap = kw.intersect(otherKw).size
                            val minSize = minOf(kw.size, otherKw.size).coerceAtLeast(1)
                            if (overlap >= 2 && (overlap.toFloat() / minSize.toFloat()) >= 0.35f) {
                                matchingSources.add(otherSrc)
                            }
                        }
                    }
                    val sourceCount = matchingSources.size
                    val labeledArticle = if (sourceCount >= 2 && !article.sourceName.contains("sources")) {
                        article.copy(sourceName = "🔥 $sourceCount sources • ${article.sourceName}")
                    } else {
                        article
                    }
                    Triple(labeledArticle, sourceCount, article.pubTimeMillis)
                }
                    .sortedWith(compareByDescending<Triple<RssArticleEntity, Int, Long>> { it.second }.thenByDescending { it.third })
                    .map { it.first }

                _uiState.update { it.copy(articles = ranked) }
            }
        }

        viewModelScope.launch {
            repository.allFocusSessions.collect { sessions ->
                _uiState.update { it.copy(focusSessions = sessions) }
                refreshDigitalWellbeingStats()
            }
        }

        viewModelScope.launch {
            repository.allCustomWallpapers.collect { entities ->
                val wallpapers = entities.map { LauncherWallpaper.fromEntity(it) }
                _uiState.update { it.copy(customWallpapers = wallpapers) }
            }
        }
    }

    private data class ProcessedAppsData(
        val updatedApps: List<AppItem>,
        val pinnedList: List<AppItem>,
        val userCategories: List<AppCategoryInfo>,
        val categorizedApps: Map<AppCategory, List<AppItem>>
    )

    fun refreshApps(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val apps = repository.getInstalledApps(forceRefresh)
            val pinnedIds = repository.getPinnedIds()

            val processed = withContext(Dispatchers.Default) {
                val installedIds = apps.asSequence().map { it.id }.toSet()

                val pinnedList = mutableListOf<AppItem>()
                val validPinnedIds = mutableListOf<String>()

                for (id in pinnedIds) {
                    if (pinnedList.size >= 6) break
                    val found = apps.find { it.id == id }
                    if ((found != null) && (!pinnedList.any { it.id == id })) {
                        pinnedList.add(found.copy(isPinned = true, pinIndex = pinnedList.size))
                        validPinnedIds.add(id)
                    }
                }

                if (pinnedIds.isNotEmpty() && (pinnedIds.size != validPinnedIds.size) && installedIds.isNotEmpty()) {
                    repository.setPinnedIds(validPinnedIds)
                }

                val updatedApps = apps.map { app ->
                    val pinIdx = validPinnedIds.indexOf(app.id)
                    if (pinIdx != -1) app.copy(isPinned = true, pinIndex = pinIdx)
                    else app.copy(isPinned = false, pinIndex = -1)
                }

                val userCategories = repository.getUserCategories()
                val categorized = updatedApps.groupBy { it.category }

                ProcessedAppsData(updatedApps, pinnedList, userCategories, categorized)
            }

            _uiState.update {
                it.copy(
                    installedApps = processed.updatedApps,
                    pinnedApps = processed.pinnedList,
                    categories = processed.userCategories,
                    categorizedApps = processed.categorizedApps,
                )
            }

            // Optionally auto-categorize newly discovered uncategorized apps with Gemini
            val currentState = _uiState.value
            if (forceRefresh &&
                currentState.autoAiCategorizeNewApps &&
                currentState.geminiApiKey.isNotBlank() &&
                !currentState.isAiCategorizingApps
            ) {
                val overrides = repository.getAppCategoryOverrides()
                val candidatesForAi = processed.updatedApps.filter { app ->
                    app.packageName !in overrides &&
                        app.packageName !in autoAiCheckedPackages &&
                        (app.categoryId == "TOOLS" || app.categoryId.isBlank())
                }
                if (candidatesForAi.isNotEmpty()) {
                    candidatesForAi.forEach { autoAiCheckedPackages.add(it.packageName) }
                    val res = com.freelauncher.app.data.service.GeminiService.categorizeAppsWithGemini(
                        apiKey = currentState.geminiApiKey,
                        apps = candidatesForAi,
                        categories = processed.userCategories
                    )
                    if (res.assignments.isNotEmpty()) {
                        val merged = overrides.toMutableMap().apply { putAll(res.assignments) }
                        repository.saveAppCategoryOverrides(merged)
                        refreshApps(forceRefresh = false)
                    }
                }
            }
        }
    }

    fun setCategoryManagerSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showCategoryManagerSheet = visible) }
    }

    fun setAddCategoryDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showAddCategoryDialog = visible) }
    }

    fun addCategory(title: String) {
        viewModelScope.launch {
            if (title.isNotBlank()) {
                repository.addCustomCategory(title)
                refreshApps()
            }
        }
    }

    fun renameCategory(categoryId: String, newTitle: String) {
        viewModelScope.launch {
            if (newTitle.isNotBlank()) {
                repository.renameCategory(categoryId, newTitle)
                refreshApps()
            }
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
            refreshApps()
        }
    }

    fun toggleCategoryVisibility(categoryId: String) {
        viewModelScope.launch {
            repository.toggleCategoryVisibility(categoryId)
            refreshApps()
        }
    }

    fun reorderCategories(reorderedIds: List<String>) {
        viewModelScope.launch {
            repository.reorderCategories(reorderedIds)
            refreshApps()
        }
    }

    fun moveCategoryUp(categoryId: String) {
        val current = _uiState.value.categories
        val idx = current.indexOfFirst { it.id == categoryId }
        if (idx > 0) {
            val list = current.toMutableList()
            val item = list.removeAt(idx)
            list.add(idx - 1, item)
            reorderCategories(list.map { it.id })
        }
    }

    fun moveCategoryDown(categoryId: String) {
        val current = _uiState.value.categories
        val idx = current.indexOfFirst { it.id == categoryId }
        if (idx in (0 until (current.size - 1))) {
            val list = current.toMutableList()
            val item = list.removeAt(idx)
            list.add(idx + 1, item)
            reorderCategories(list.map { it.id })
        }
    }

    fun setAppCategory(packageName: String, categoryId: String) {
        viewModelScope.launch {
            repository.setAppCategory(packageName, categoryId)
            refreshApps()
        }
    }

    fun resetCategoriesToDefault() {
        viewModelScope.launch {
            repository.resetCategoriesToDefault()
            refreshApps()
        }
    }

    fun setDisableSixAppsView(disabled: Boolean) {
        _uiState.update { it.copy(disableSixAppsView = disabled) }
        viewModelScope.launch {
            repository.saveDisableSixAppsView(disabled)
        }
    }

    fun navigateTo(screen: LauncherScreen) {
        val targetScreen = if (_uiState.value.disableSixAppsView && screen == LauncherScreen.SIX_APPS) {
            LauncherScreen.ALL_APPS
        } else {
            screen
        }

        if (_uiState.value.isPinnedOnlyLocked && (targetScreen != LauncherScreen.SIX_APPS)) {
            _uiState.update { it.copy(pinnedLockFeedbackMessage = "UltraFocus Mode Locked • Triple-tap to exit") }
            return
        }
        val leavingAllApps = _uiState.value.currentScreen == LauncherScreen.ALL_APPS && targetScreen != LauncherScreen.ALL_APPS
        val leavingFinder = _uiState.value.currentScreen == LauncherScreen.FINDER && targetScreen != LauncherScreen.FINDER
        if (leavingAllApps || leavingFinder) {
            _uiState.update { it.copy(currentScreen = targetScreen) }
            viewModelScope.launch {
                delay(220.milliseconds)
                if (leavingAllApps && _uiState.value.currentScreen != LauncherScreen.ALL_APPS) {
                    _uiState.update {
                        it.copy(
                            isSearchOnlyMode = false,
                            searchQuery = ""
                        )
                    }
                }
                if (leavingFinder && _uiState.value.currentScreen != LauncherScreen.FINDER) {
                    _uiState.update {
                        it.copy(
                            isSearchOnlyMode = false,
                            isScribbleSearchMode = false,
                            finderQuery = "",
                            finderSearchBundle = FinderGlobalSearchBundle()
                        )
                    }
                }
            }
        } else {
            _uiState.update {
                it.copy(
                    currentScreen = targetScreen,
                    isSearchOnlyMode = false,
                    isScribbleSearchMode = if (targetScreen == LauncherScreen.FINDER) it.isScribbleSearchMode else false,
                    searchQuery = if (targetScreen == LauncherScreen.ALL_APPS) it.searchQuery else "",
                    finderQuery = if (targetScreen == LauncherScreen.FINDER) it.finderQuery else "",
                    finderSearchBundle = if (targetScreen == LauncherScreen.FINDER) it.finderSearchBundle else FinderGlobalSearchBundle()
                )
            }
        }
    }

    private var pendingSearchUnlock: Boolean = false
    private var pendingDisableBiometric: Boolean = false
    private var pendingSwitchLockMethod: String? = null

    fun openSearchFromHome() {
        if (_uiState.value.isPinnedOnlyLocked) {
            _uiState.update { it.copy(pinnedLockFeedbackMessage = "UltraFocus Mode Locked • Triple-tap to exit") }
            return
        }
        _uiState.update {
            it.copy(
                isSearchOnlyMode = false,
                isScribbleSearchMode = false,
                finderQuery = "",
                finderSearchBundle = FinderGlobalSearchBundle(),
                currentScreen = LauncherScreen.FINDER,
            )
        }
    }

    fun openSearchWithQuery(query: String) {
        if (_uiState.value.isPinnedOnlyLocked) {
            _uiState.update { it.copy(pinnedLockFeedbackMessage = "UltraFocus Mode Locked • Triple-tap to exit") }
            return
        }
        _uiState.update {
            it.copy(
                isSearchOnlyMode = false,
                isScribbleSearchMode = true,
                finderQuery = query,
                currentScreen = LauncherScreen.FINDER,
            )
        }
        if (query.isNotBlank()) {
            setFinderQuery(query)
        }
    }

    private var finderSearchJob: Job? = null

    fun setFinderQuery(query: String) {
        _uiState.update {
            it.copy(
                finderQuery = query,
                isScribbleSearchMode = if (query.isBlank()) false else it.isScribbleSearchMode,
                finderSearchBundle = if (query.isBlank()) FinderGlobalSearchBundle() else it.finderSearchBundle
            )
        }
        finderSearchJob?.cancel()
        if (query.isNotBlank()) {
            finderSearchJob = viewModelScope.launch {
                delay(90.milliseconds)
                val bundle = UniversalSearchManager.performOneUiFinderSearch(
                    context = getApplication(),
                    query = query,
                    includeRoot = _uiState.value.isRootSearchEnabled
                )
                _uiState.update { it.copy(finderSearchBundle = bundle) }
            }
        }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun openPinDialog(app: AppItem) {
        _uiState.update { it.copy(selectedAppForPinning = app) }
    }

    fun closePinDialog() {
        _uiState.update { it.copy(selectedAppForPinning = null) }
    }

    fun setMultiPinDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showMultiPinDialog = visible) }
    }

    fun setRearrangePinnedDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showRearrangePinnedDialog = visible) }
    }

    fun movePinnedAppUp(appId: String) {
        val currentPinned = _uiState.value.pinnedApps.map { it.id }.toMutableList()
        val idx = currentPinned.indexOf(appId)
        if (idx > 0) {
            val item = currentPinned.removeAt(idx)
            currentPinned.add(idx - 1, item)
            updatePinnedApps(currentPinned)
        }
    }

    fun movePinnedAppDown(appId: String) {
        val currentPinned = _uiState.value.pinnedApps.map { it.id }.toMutableList()
        val idx = currentPinned.indexOf(appId)
        if (idx in 0 until (currentPinned.size - 1)) {
            val item = currentPinned.removeAt(idx)
            currentPinned.add(idx + 1, item)
            updatePinnedApps(currentPinned)
        }
    }

    fun updatePinnedApps(appIds: List<String>) {
        viewModelScope.launch {
            repository.setPinnedIds(appIds)
            refreshApps()
        }
    }

    fun pinApp(app: AppItem) {
        viewModelScope.launch {
            repository.pinApp(app.id)
            refreshApps()
        }
    }

    fun unpinApp(app: AppItem) {
        viewModelScope.launch {
            repository.unpinApp(app.id)
            refreshApps()
        }
    }

    fun launchApp(context: Context, app: AppItem) {
        val activeQuery = _uiState.value.finderQuery.takeIf { it.isNotBlank() }
            ?: _uiState.value.searchQuery.takeIf { it.isNotBlank() }
        if (!activeQuery.isNullOrBlank()) {
            com.freelauncher.app.data.service.SearchLearningStore.recordSelection(
                context = context,
                rawQuery = activeQuery,
                packageName = app.packageName
            )
        }
        if (_uiState.value.isBiometricLockEnabled && app.packageName in _uiState.value.lockedAppPackages) {
            pendingSearchUnlock = false
            pendingDisableBiometric = false
            _uiState.update { it.copy(appPendingUnlock = app) }
            if (_uiState.value.lockMethod == "pin") {
                if (!_uiState.value.hasPinSet) {
                    _uiState.update { it.copy(showSetPinDialog = true) }
                } else {
                    _uiState.update { it.copy(showPinUnlockSheet = true) }
                }
            } else {
                _uiState.update { it.copy(pendingBiometricUnlock = true, biometricAuthTrigger = it.biometricAuthTrigger + 1) }
            }
            return
        }
        if (app.packageName in _uiState.value.frozenPackages) {
            viewModelScope.launch {
                val ok = com.freelauncher.app.ui.util.RootPowerToolkit.unfreezeApp(app.packageName)
                if (ok) {
                    _uiState.update { it.copy(frozenPackages = it.frozenPackages - app.packageName) }
                    launchApp(context, app)
                } else {
                    android.widget.Toast.makeText(
                        context,
                        "Could not unfreeze ${app.label} (root required)",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
            return
        }
        if (_uiState.value.enableMindfulPause && isDistractingApp(app)) {
            _uiState.update { it.copy(appPendingMindfulPause = app) }
            return
        }
        executeAppLaunch(context, app)
    }

    fun toggleAppLocked(packageName: String) {
        val updated = _uiState.value.lockedAppPackages.toMutableSet()
        if (packageName in updated) updated.remove(packageName) else updated.add(packageName)
        val shouldEnableMaster = if (updated.isNotEmpty() && !_uiState.value.isBiometricLockEnabled) true else _uiState.value.isBiometricLockEnabled
        _uiState.update {
            it.copy(
                lockedAppPackages = updated,
                isBiometricLockEnabled = shouldEnableMaster
            )
        }
        viewModelScope.launch {
            repository.updateSetting("locked_app_packages", updated.joinToString(","))
            if (shouldEnableMaster) {
                repository.updateSetting("biometric_lock_enabled", "true")
            }
        }
    }

    fun setMindfulPauseDurationSec(seconds: Int) {
        val valid = if (seconds in listOf(5, 10, 15)) seconds else 5
        _uiState.update { it.copy(mindfulPauseDurationSec = valid) }
        viewModelScope.launch {
            repository.updateSetting("mindful_pause_duration_sec", valid.toString())
        }
    }

    fun confirmMindfulPause(context: Context) {
        val app = _uiState.value.appPendingMindfulPause
        _uiState.update { it.copy(appPendingMindfulPause = null) }
        if (app != null) {
            executeAppLaunch(context, app)
        }
    }

    fun cancelMindfulPause() {
        _uiState.update { it.copy(appPendingMindfulPause = null) }
    }

    private fun isDistractingApp(app: AppItem): Boolean {
        val catId = app.categoryId.uppercase()
        val catName = app.category.name.uppercase()
        val isDistractingCategory = listOf("SOCIAL", "GAMES", "MEDIA", "ENTERTAINMENT", "SHOPPING")
        return isDistractingCategory.contains(catId) || isDistractingCategory.contains(catName)
    }

    private fun executeAppLaunch(context: Context, app: AppItem) {
        try {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? android.content.pm.LauncherApps
            val userManager = context.getSystemService(Context.USER_SERVICE) as? android.os.UserManager

            val launchBundle = try {
                val decorView = (context as? android.app.Activity)?.window?.decorView
                if (decorView != null && decorView.width > 0 && decorView.height > 0) {
                    val cx = decorView.width / 2
                    val cy = decorView.height / 2
                    android.app.ActivityOptions.makeClipRevealAnimation(
                        decorView,
                        cx - 48,
                        cy - 48,
                        96,
                        96
                    ).toBundle()
                } else {
                    null
                }
            } catch (_: Throwable) {
                null
            }

            if (app.isDualApp && launcherApps != null && userManager != null) {
                val targetUser = userManager.getUserForSerialNumber(app.userSerialNumber)
                if (targetUser != null) {
                    val componentName = if (app.activityName.isNotBlank()) {
                        android.content.ComponentName(app.packageName, app.activityName)
                    } else {
                        val activities = launcherApps.getActivityList(app.packageName, targetUser)
                        activities.firstOrNull()?.componentName
                    }
                    if (componentName != null) {
                        launcherApps.startMainActivity(componentName, targetUser, null, launchBundle)
                        return
                    }
                }
            }

            val pm = context.packageManager
            var intent: Intent? = null

            if (app.activityName.isNotBlank()) {
                val explicitIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    setClassName(app.packageName, app.activityName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                }
                if (explicitIntent.resolveActivity(pm) != null) {
                    intent = explicitIntent
                }
            }

            if (intent == null) {
                intent = pm.getLaunchIntentForPackage(app.packageName)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                }
            }

            if (intent != null) {
                com.freelauncher.app.ui.util.LauncherHaptics.playAppLaunch(context)
                if (launchBundle != null) {
                    context.startActivity(intent, launchBundle)
                } else {
                    context.startActivity(intent)
                }
            } else {
                android.widget.Toast.makeText(context, "${app.label} is not installed", android.widget.Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            com.freelauncher.app.ui.util.SafeCrashlytics.logException(e)
            android.widget.Toast.makeText(context, "Could not open ${app.label}", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun setBackupSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showBackupSheet = visible) }
    }

    suspend fun exportBackupJsonAsync(): String {
        val state = _uiState.value
        val settingsSnapshot = repository.getAllSettingsSnapshot()
        val feedsSnapshot = repository.getAllFeedsSnapshot().map {
            com.freelauncher.app.data.service.BackupFeedEntry(
                title = it.title,
                url = it.url,
                category = it.category,
                isEnabled = it.isEnabled
            )
        }
        return com.freelauncher.app.data.service.AetherBackupManager.serializeBackup(
            appVersion = com.freelauncher.app.BuildConfig.VERSION_NAME,
            settings = settingsSnapshot,
            pinnedAppIds = state.pinnedApps.map { it.id },
            feeds = feedsSnapshot,
            wallpaperId = state.wallpaperId,
            themeModeName = state.themeMode.name,
            fontFamilyName = state.fontFamily.name,
            clockStyleName = state.clockStyle.name,
            showMonograms = state.showMonograms,
            sixAppsScale = state.sixAppsScale
        )
    }

    suspend fun importBackupJsonAsync(jsonStr: String): com.freelauncher.app.data.service.BackupRestoreResult {
        val payload = com.freelauncher.app.data.service.AetherBackupManager.parseBackup(jsonStr)
            ?: return com.freelauncher.app.data.service.BackupRestoreResult(
                success = false,
                message = "Invalid or unrecognized Aether backup JSON."
            )

        val restoredSettingsCount = if (payload.settings.isNotEmpty()) {
            repository.applyBackupSettings(payload.settings)
        } else {
            // Legacy v1 compatibility fallback
            payload.legacyWallpaperId?.let { setWallpaper(it) }
            payload.legacyThemeMode?.let { name ->
                com.freelauncher.app.ui.theme.LauncherThemeMode.entries.find {
                    it.name.equals(name, ignoreCase = true) || it.id.equals(name, ignoreCase = true)
                }?.let { setThemeMode(it) }
            }
            payload.legacyFontFamily?.let { name ->
                com.freelauncher.app.ui.theme.LauncherFont.entries.find {
                    it.name.equals(name, ignoreCase = true) || it.id.equals(name, ignoreCase = true)
                }?.let { setFontFamily(it) }
            }
            payload.legacyClockStyle?.let { name ->
                ClockStyle.entries.find {
                    it.name.equals(name, ignoreCase = true) || it.id.equals(name, ignoreCase = true)
                }?.let { setClockStyle(it) }
            }
            payload.legacyShowMonograms?.let { setShowMonograms(it) }
            payload.legacySixAppsScale?.let { setSixAppsScale(it) }
            1
        }

        val installedIds = _uiState.value.installedApps.map { it.id }.toSet()
        val validPinned = payload.pinnedAppIds.filter { installedIds.isEmpty() || it in installedIds }
        if (validPinned.isNotEmpty()) {
            updatePinnedApps(validPinned)
        }

        val restoredFeedsCount = repository.restoreBackupFeeds(payload.feeds)
        refreshApps(forceRefresh = false)

        return com.freelauncher.app.data.service.BackupRestoreResult(
            success = true,
            message = "Restored $restoredSettingsCount settings, ${validPinned.size} pinned apps, and $restoredFeedsCount feeds.",
            restoredSettingsCount = restoredSettingsCount,
            restoredPinnedCount = validPinned.size,
            restoredFeedsCount = restoredFeedsCount
        )
    }

    fun openWebUrl(context: Context, url: String) {
        if (url.isBlank()) return
        try {
            val uri = Uri.parse(url.trim())
            val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT) ?: ""

            val allowedSchemes = setOf("https", "http", "market", "mailto")
            if (scheme !in allowedSchemes) {
                android.util.Log.w("LauncherVM", "Rejected launching URI with untrusted scheme: $scheme")
                return
            }

            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            android.util.Log.w("LauncherVM", "No activity found to handle URI: $url")
            android.widget.Toast.makeText(context, "No app available to handle link", android.widget.Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            android.util.Log.e("LauncherVM", "Error opening web URL: %s", e)
            com.freelauncher.app.ui.util.SafeCrashlytics.logException(e)
        }
    }

    fun openDialerApp(context: Context) {
        try {
            val intent = Intent(Intent.ACTION_DIAL).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
            android.widget.Toast.makeText(context, "Could not open dialer", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun openClockApp(context: Context) {
        val clockIntents = listOf(
            Intent(AlarmClock.ACTION_SHOW_ALARMS),
            Intent(AlarmClock.ACTION_SET_ALARM),
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = android.content.ComponentName("com.google.android.deskclock", "com.android.deskclock.DeskClock")
            },
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = android.content.ComponentName("com.android.deskclock", "com.android.deskclock.DeskClock")
            },
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = android.content.ComponentName("com.sec.android.app.clockpackage", "com.sec.android.app.clockpackage.ClockPackage")
            }
        )

        for (intent in clockIntents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // Try next fallback
            }
        }

        val pm = context.packageManager
        val packages = listOf("com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage", "com.coloros.alarmclock", "com.asus.clock")
        for (pkg in packages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    context.startActivity(launchIntent)
                    return
                } catch (_: Exception) { }
            }
        }

        android.widget.Toast.makeText(context, "Could not open Clock app", android.widget.Toast.LENGTH_SHORT).show()
    }

    fun openCalendarApp(context: Context) {
        val builder = "content://com.android.calendar/time".toUri().buildUpon()
        ContentUris.appendId(builder, System.currentTimeMillis())
        val calendarIntent = Intent(Intent.ACTION_VIEW).apply {
            data = builder.build()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(calendarIntent)
            return
        } catch (_: Exception) {
            val pm = context.packageManager
            val packages = listOf("com.google.android.calendar", "com.android.calendar", "com.samsung.android.calendar")
            for (pkg in packages) {
                val launchIntent = pm.getLaunchIntentForPackage(pkg)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    try {
                        context.startActivity(launchIntent)
                        return
                    } catch (_: Exception) { }
                }
            }
        }

        android.widget.Toast.makeText(context, "Could not open Calendar app", android.widget.Toast.LENGTH_SHORT).show()
    }

    // RSS / News
    fun syncFeeds() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingRss = true, rssSyncMessage = "Fetching latest articles...") }
            val count = repository.syncRssFeeds()
            _uiState.update {
                it.copy(
                    isSyncingRss = false,
                    rssSyncMessage = if (count > 0) "Synced $count articles" else "Up to date",
                )
            }
            delay(3000.milliseconds)
            _uiState.update { it.copy(rssSyncMessage = null) }
        }
    }

    fun addFeed(title: String, url: String) {
        viewModelScope.launch {
            repository.addFeed(title, url)
        }
    }

    fun toggleFeed(feed: RssFeedEntity) {
        viewModelScope.launch {
            repository.toggleFeed(feed)
            syncFeeds()
        }
    }

    fun deleteFeed(feedId: Long) {
        viewModelScope.launch {
            repository.deleteFeed(feedId)
        }
    }

    // Digital Wellbeing & Focus Stats
    fun refreshDigitalWellbeingStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val hasPerm = DigitalWellbeingService.hasUsagePermission(app)
            val stats = DigitalWellbeingService.getWeeklyStats(app, _uiState.value.focusSessions)
            val timeAway = DigitalWellbeingService.getTimeAwayStats(app, _uiState.value.focusSessions)
            val mostUsedPkgs = DigitalWellbeingService.getMostUsedPackageNames(app, limit = 12)
            val installed = _uiState.value.installedApps
            val appByPkg = installed.associateBy { it.packageName }
            val mostUsed = mostUsedPkgs.mapNotNull { appByPkg[it] }
                .ifEmpty { installed.take(8) }
            _uiState.update {
                it.copy(
                    hasUsagePermission = hasPerm,
                    weeklyFocusHistory = stats,
                    timeAwayStats = timeAway,
                    mostUsedApps = mostUsed
                )
            }
            if (_uiState.value.autoRecommendQuickApps && mostUsed.isNotEmpty()) {
                val topSixIds = mostUsed.take(6).map { it.id }
                withContext(Dispatchers.Main) {
                    updatePinnedApps(topSixIds)
                }
            }
        }
    }

    fun openUsageAccessSettings(context: Context) {
        DigitalWellbeingService.openUsageSettings(context)
    }

    // Settings & Time Card Controls
    fun setClockStyle(style: ClockStyle) {
        viewModelScope.launch {
            _uiState.update { it.copy(clockStyle = style) }
            repository.updateSetting("clock_style", style.id)
        }
    }

    fun setTimeCardScale(scale: Float) {
        val clamped = scale.coerceIn(0.5f, 2.0f)
        viewModelScope.launch {
            _uiState.update { it.copy(timeCardScale = clamped) }
            repository.updateSetting("time_card_scale", clamped.toString())
        }
    }

    fun setClockEditMode(enabled: Boolean) {
        _uiState.update { it.copy(isClockEditMode = enabled) }
    }

    fun setFontFamily(font: LauncherFont) {
        viewModelScope.launch {
            _uiState.update { it.copy(fontFamily = font) }
            repository.updateSetting("font_family", font.id)
        }
    }

    fun setThemeMode(mode: LauncherThemeMode) {
        viewModelScope.launch {
            _uiState.update { it.copy(themeMode = mode) }
            repository.updateSetting("theme_style", mode.id)
        }
    }

    fun setShowMonograms(show: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(showMonograms = show) }
            repository.updateSetting("show_monograms", show.toString())
        }
    }

    fun setCustomGreeting(greeting: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(customGreeting = greeting) }
            repository.updateSetting("custom_greeting", greeting)
        }
    }

    fun setSettingsSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = visible) }
    }

    fun setRssManagerVisible(visible: Boolean) {
        _uiState.update { it.copy(showRssManagerDialog = visible) }
    }

    fun setWallpaper(id: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(wallpaperId = id) }
            repository.updateSetting("wallpaper_id", id)
            if (id != "system_wallpaper" && id != "custom_gallery") {
                withContext(Dispatchers.IO) {
                    val wp = _uiState.value.customWallpapers.find { it.id == id }
                        ?: LauncherWallpaper.getById(id)
                    val bmp = if (wp.drawableResId != null) {
                        android.graphics.BitmapFactory.decodeResource(getApplication<Application>().resources, wp.drawableResId)
                    } else {
                        renderGradientWallpaperBitmap(wp.colors)
                    }
                    if (bmp != null) {
                        applySystemHomeAndLockWallpaper(bmp)
                    }
                }
            }
        }
    }

    private fun renderGradientWallpaperBitmap(colors: List<androidx.compose.ui.graphics.Color>): android.graphics.Bitmap {
        val width = 1080
        val height = 2400
        val bmp = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val argbColors = when {
            colors.size >= 2 -> colors.map { it.toArgb() }.toIntArray()
            colors.size == 1 -> intArrayOf(colors[0].toArgb(), colors[0].toArgb())
            else -> intArrayOf(android.graphics.Color.BLACK, android.graphics.Color.BLACK)
        }
        val paint = android.graphics.Paint().apply {
            shader = android.graphics.LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                argbColors, null,
                android.graphics.Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        return bmp
    }

    private suspend fun applySystemHomeAndLockWallpaper(bitmap: android.graphics.Bitmap) {
        try {
            val context = getApplication<Application>()
            val wm = android.app.WallpaperManager.getInstance(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                wm.setBitmap(
                    bitmap,
                    null,
                    true,
                    android.app.WallpaperManager.FLAG_SYSTEM or android.app.WallpaperManager.FLAG_LOCK
                )
            } else {
                wm.setBitmap(bitmap)
            }
            withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(
                    context,
                    "Wallpaper set for Home & Lock screen",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        } catch (e: Exception) {
            com.freelauncher.app.ui.util.SafeCrashlytics.logException(e)
        }
    }

    fun setWallpaperDim(dim: Float) {
        viewModelScope.launch {
            _uiState.update { it.copy(wallpaperDim = dim) }
            repository.updateSetting("wallpaper_dim", dim.toString())
        }
    }

    fun setWallpaperPickerVisible(visible: Boolean) {
        _uiState.update { it.copy(showWallpaperPicker = visible) }
    }

    fun setAtmosphericCreatorVisible(visible: Boolean) {
        _uiState.update { it.copy(showAtmosphericCreator = visible) }
    }

    fun saveAtmosphericTheme(
        name: String,
        colors: List<Long>,
        isDark: Boolean,
        applyAsWallpaper: Boolean = false
    ) {
        viewModelScope.launch {
            val newId = repository.saveCustomWallpaper(name, colors, isDark)
            setAtmosphericCreatorVisible(false)
            setWallpaperPickerVisible(false)
            val accentColor = colors.firstOrNull() ?: 0L
            if (accentColor != 0L) {
                setWallpaperTint(accentColor, 0.24f)
            }
            if (applyAsWallpaper && newId > 0) {
                setWallpaper("custom_theme_$newId")
            }
        }
    }

    fun exitSearchOnlyMode() {
        _uiState.update { it.copy(isSearchOnlyMode = false) }
    }

    fun deleteAtmosphericTheme(id: String) {
        val longId = id.removePrefix("custom_theme_").toLongOrNull()
        if (longId != null) {
            viewModelScope.launch {
                repository.deleteCustomWallpaper(longId)
                if (_uiState.value.wallpaperId == id) {
                    setWallpaper("system_wallpaper")
                }
            }
        }
    }

    fun saveCustomWallpaperFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val context = getApplication<Application>()
                context.filesDir.listFiles { file -> file.name.startsWith("custom_wallpaper_") }?.forEach { it.delete() }

                val fileName = "custom_wallpaper_${System.currentTimeMillis()}.jpg"
                val destinationFile = java.io.File(context.filesDir, fileName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destinationFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                val savedPath = destinationFile.absolutePath
                try {
                    val bmp = android.graphics.BitmapFactory.decodeFile(savedPath)
                    if (bmp != null) {
                        applySystemHomeAndLockWallpaper(bmp)
                    }
                } catch (_: Exception) {}
                withContext(Dispatchers.Main) {
                    _uiState.update {
                        it.copy(
                            wallpaperId = "custom_gallery",
                            customWallpaperUri = savedPath,
                        )
                    }
                }
                repository.updateSetting("wallpaper_id", "custom_gallery")
                repository.updateSetting("custom_wallpaper_uri", savedPath)
            } catch (e: Exception) {
                com.freelauncher.app.ui.util.SafeCrashlytics.logException(e)
            }
        }
    }

    fun removeCustomWallpaper() {
        val currentUri = _uiState.value.customWallpaperUri
        viewModelScope.launch(Dispatchers.IO) {
            if (!currentUri.isNullOrBlank()) {
                try {
                    val file = java.io.File(currentUri)
                    if (file.exists() && file.name.startsWith("custom_wallpaper_")) {
                        file.delete()
                    }
                } catch (_: Exception) {}
            }
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        wallpaperId = "system_wallpaper",
                        customWallpaperUri = null,
                    )
                }
            }
            repository.updateSetting("wallpaper_id", "system_wallpaper")
            repository.updateSetting("custom_wallpaper_uri", "")
        }
    }

    // Biometric / Fingerprint & PIN Lock
    fun setBiometricLockEnabled(enabled: Boolean) {
        if (!enabled && _uiState.value.isBiometricLockEnabled) {
            pendingDisableBiometric = true
            pendingSearchUnlock = false
            if (_uiState.value.lockMethod == "pin") {
                if (!_uiState.value.hasPinSet) {
                    _uiState.update { it.copy(showSetPinDialog = true) }
                } else {
                    _uiState.update { it.copy(showPinUnlockSheet = true) }
                }
            } else {
                _uiState.update { it.copy(pendingBiometricUnlock = true, biometricAuthTrigger = it.biometricAuthTrigger + 1) }
            }
        } else {
            viewModelScope.launch {
                _uiState.update { it.copy(isBiometricLockEnabled = enabled) }
                repository.updateSetting("biometric_lock_enabled", enabled.toString())
            }
        }
    }

    fun setLockMethod(method: String) {
        if (method == "biometric" && _uiState.value.lockMethod == "pin" && _uiState.value.isBiometricLockEnabled && _uiState.value.hasPinSet) {
            pendingSwitchLockMethod = "biometric"
            pendingDisableBiometric = false
            pendingSearchUnlock = false
            _uiState.update { it.copy(showPinUnlockSheet = true) }
        } else {
            _uiState.update { it.copy(lockMethod = method) }
            viewModelScope.launch {
                repository.updateSetting("lock_method", method)
            }
        }
    }

    fun setCustomPin(pin: String) {
        viewModelScope.launch {
            val (salt, hash) = SecurityHelper.createPinHashPair(pin)
            _uiState.update {
                it.copy(
                    customPin = "",
                    pinSalt = salt,
                    pinHash = hash,
                    showSetPinDialog = false
                )
            }
            repository.updateSetting("pin_salt", salt)
            repository.updateSetting("pin_hash", hash)
            repository.updateSetting("custom_launcher_pin", "")
            if (!_uiState.value.isBiometricLockEnabled) {
                setBiometricLockEnabled(true)
            }
        }
    }

    fun verifyEnteredPin(enteredPin: String): Boolean {
        if (_uiState.value.pinLockoutSeconds > 0) return false
        val isCorrect = SecurityHelper.verifyPin(
            enteredPin = enteredPin,
            saltHex = _uiState.value.pinSalt,
            targetHashHex = _uiState.value.pinHash
        )
        if (isCorrect) {
            failedPinAttempts = 0
            return true
        } else {
            failedPinAttempts++
            if (failedPinAttempts >= 5) {
                startPinLockout(30)
            }
            return false
        }
    }

    private fun startPinLockout(seconds: Int) {
        lockoutJob?.cancel()
        lockoutJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                _uiState.update { it.copy(pinLockoutSeconds = remaining) }
                delay(1000.milliseconds)
                remaining--
            }
            _uiState.update { it.copy(pinLockoutSeconds = 0) }
            failedPinAttempts = 0
        }
    }

    fun onBiometricUnavailableFallback() {
        if (_uiState.value.hasPinSet) {
            _uiState.update { it.copy(pendingBiometricUnlock = false, showPinUnlockSheet = true) }
        } else {
            _uiState.update { it.copy(pendingBiometricUnlock = false) }
        }
    }

    fun setSetPinDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showSetPinDialog = visible) }
    }

    fun setPinUnlockSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showPinUnlockSheet = visible) }
    }

    fun onBiometricPromptHandled() {
        pendingSearchUnlock = false
        pendingDisableBiometric = false
        pendingSwitchLockMethod = null
        _uiState.update { it.copy(pendingBiometricUnlock = false, showPinUnlockSheet = false, appPendingUnlock = null) }
    }

    fun setOnboardingGuideVisible(visible: Boolean) {
        _uiState.update { it.copy(showOnboardingGuide = visible) }
    }

    fun completeOnboarding() {
        _uiState.update { it.copy(showOnboardingGuide = false) }
        viewModelScope.launch {
            repository.updateSetting("onboarding_completed", "true")
        }
    }

    fun openDefaultLauncherChooser(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? android.app.role.RoleManager
                if (roleManager != null && roleManager.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME) && !roleManager.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) {
                    val intent = roleManager.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME)
                    if (context is android.app.Activity) {
                        context.startActivityForResult(intent, 1001)
                        return
                    }
                }
            }
            val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val fallbackIntent = Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
            } catch (_: Exception) {}
        }
    }

    fun requestAccessToAllApps() {
        _uiState.update {
            it.copy(
                currentScreen = LauncherScreen.ALL_APPS,
                searchQuery = "",
                isSearchOnlyMode = false,
                isScribbleSearchMode = false
            )
        }
    }

    fun unlockAllApps(context: Context = getApplication()) {
        if (pendingSwitchLockMethod != null) {
            val targetMethod = pendingSwitchLockMethod!!
            pendingSwitchLockMethod = null
            pendingDisableBiometric = false
            pendingSearchUnlock = false
            _uiState.update {
                it.copy(
                    pendingBiometricUnlock = false,
                    showPinUnlockSheet = false,
                    appPendingUnlock = null,
                    lockMethod = targetMethod,
                )
            }
            viewModelScope.launch {
                repository.updateSetting("lock_method", targetMethod)
            }
        } else if (pendingDisableBiometric) {
            pendingDisableBiometric = false
            pendingSearchUnlock = false
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        pendingBiometricUnlock = false,
                        showPinUnlockSheet = false,
                        appPendingUnlock = null,
                        isBiometricLockEnabled = false,
                    )
                }
                repository.updateSetting("biometric_lock_enabled", "false")
            }
        } else {
            val lockedTargetApp = _uiState.value.appPendingUnlock
            pendingSearchUnlock = false
            _uiState.update {
                it.copy(
                    pendingBiometricUnlock = false,
                    showPinUnlockSheet = false,
                    appPendingUnlock = null
                )
            }
            if (lockedTargetApp != null) {
                if (_uiState.value.enableMindfulPause && isDistractingApp(lockedTargetApp)) {
                    _uiState.update { it.copy(appPendingMindfulPause = lockedTargetApp) }
                } else {
                    executeAppLaunch(context, lockedTargetApp)
                }
            }
        }
    }

    fun setTimeCardOffset(x: Float, y: Float) {
        _uiState.update { it.copy(timeCardOffsetX = x, timeCardOffsetY = y) }
        viewModelScope.launch {
            repository.updateSetting("time_card_offset_x", x.toString())
            repository.updateSetting("time_card_offset_y", y.toString())
        }
    }

    fun resetTimeCardOffset() {
        setTimeCardOffset(0f, 0f)
    }

    fun setShowGestureHints(show: Boolean) {
        _uiState.update { it.copy(showGestureHints = show) }
        viewModelScope.launch {
            repository.updateSetting("show_gesture_hints", show.toString())
        }
    }

    fun setShowNewsFeed(show: Boolean) {
        _uiState.update { it.copy(showNewsFeed = show) }
        viewModelScope.launch {
            repository.updateSetting("show_news_feed", show.toString())
        }
    }

    fun setShowTimeAway(show: Boolean) {
        _uiState.update { it.copy(showTimeAway = show) }
        viewModelScope.launch {
            repository.updateSetting("show_time_away", show.toString())
        }
    }

    fun setHideEverythingOnHome(hide: Boolean) {
        _uiState.update { it.copy(hideEverythingOnHome = hide) }
        viewModelScope.launch {
            repository.saveHideEverythingOnHome(hide)
        }
    }

    fun setSwipeDownSearchEnabled(enabled: Boolean) {
        _uiState.update { it.copy(enableSwipeDownSearch = enabled) }
        viewModelScope.launch {
            repository.updateSetting("enable_swipe_down_search", enabled.toString())
        }
    }

    fun setScribbleSearchEnabled(enabled: Boolean) {
        _uiState.update { it.copy(enableScribbleSearch = enabled) }
        viewModelScope.launch {
            repository.updateSetting("enable_scribble_search", enabled.toString())
        }
        if (!enabled) {
            clearScribbleSearch()
        }
    }

    fun setScribbleSpeedMs(speedMs: Int) {
        val clamped = speedMs.coerceIn(200, 1200)
        _uiState.update { it.copy(scribbleSpeedMs = clamped) }
        viewModelScope.launch {
            repository.updateSetting("scribble_speed_ms", clamped.toString())
        }
    }

    fun onScribbleTouchDown() {
        if (_scribbleSearchState.value.strokes.isNotEmpty()) {
            scribbleRecognitionJob?.cancel()
        }
    }

    fun onScribbleStrokeStarted(point: com.freelauncher.app.ui.util.ScribblePoint) {
        scribbleRecognitionJob?.cancel()
        _scribbleSearchState.update { state ->
            state.copy(
                currentStroke = com.freelauncher.app.ui.util.ScribbleStroke(listOf(point)),
                isRecognizing = false
            )
        }
    }

    fun onScribbleStrokeUpdated(point: com.freelauncher.app.ui.util.ScribblePoint) {
        _scribbleSearchState.update { state ->
            val curr = state.currentStroke
            if (curr != null) {
                state.copy(currentStroke = com.freelauncher.app.ui.util.ScribbleStroke(curr.points + point))
            } else {
                state.copy(currentStroke = com.freelauncher.app.ui.util.ScribbleStroke(listOf(point)))
            }
        }
    }

    fun onScribbleStrokeCompleted(
        points: List<com.freelauncher.app.ui.util.ScribblePoint>,
        action: com.freelauncher.app.ui.util.GesturalAction,
        recognizer: com.freelauncher.app.data.service.ScribbleRecognizer = scribbleRecognizer
    ) {
        _scribbleSearchState.update { it.copy(currentStroke = null) }

        when (action) {
            com.freelauncher.app.ui.util.GesturalAction.SWIPE_LEFT -> {
                onBackspaceScribble()
            }
            com.freelauncher.app.ui.util.GesturalAction.HANDWRITING_STROKE -> {
                val newStroke = com.freelauncher.app.ui.util.ScribbleStroke(points)
                val currentStrokes = _scribbleSearchState.value.strokes
                val updatedStrokes = currentStrokes + newStroke
                val nextRequestId = _scribbleSearchState.value.requestId + 1
                _scribbleSearchState.update {
                    it.copy(
                        strokes = updatedStrokes,
                        requestId = nextRequestId,
                        isRecognizing = true
                    )
                }

                scribbleRecognitionJob?.cancel()
                scribbleRecognitionJob = viewModelScope.launch {
                    val baseDelayMs = _uiState.value.scribbleSpeedMs
                    // Give multi-stroke letters (H, E, F, A, T, X, K) + words slightly extra breathing room
                    val settleMs = if (updatedStrokes.size >= 2) (baseDelayMs + 65).coerceAtMost(baseDelayMs + 100) else baseDelayMs
                    delay(settleMs.milliseconds)
                    val curExistingQuery = _scribbleSearchState.value.recognizedQuery
                    val activeRec = this@LauncherViewModel.scribbleRecognizer
                    val output = activeRec.recognizeStrokesDetailed(
                        strokes = updatedStrokes
                    )
                    if (_scribbleSearchState.value.requestId == nextRequestId) {
                        _scribbleSearchState.update { it.copy(isRecognizing = false) }
                        if (output.candidates.isNotEmpty()) {
                            val topCandidates = com.freelauncher.app.data.service.ScribbleRecognizer.resolveCandidates(
                                candidates = output.candidates,
                                isMultiStroke = updatedStrokes.size > 1,
                                installedApps = _uiState.value.installedApps,
                                existingQuery = curExistingQuery,
                                limit = 5
                            )
                            val resolvedCandidate = topCandidates.firstOrNull().orEmpty()
                            if (resolvedCandidate.isNotBlank()) {
                                com.freelauncher.app.ui.util.LauncherHaptics.playScribbleConfirm(getApplication())
                                val currQuery = _scribbleSearchState.value.recognizedQuery
                                val nextQuery = if (currQuery.isNotEmpty()) {
                                    // Try appending each top candidate to currQuery; prefer strongest combined app match
                                    val bestCombined = topCandidates
                                        .map { cand ->
                                            val combined = currQuery + cand
                                            val topScore = com.freelauncher.app.data.service.InstalledAppMatcher.matchAppsWithHighlight(
                                                installedApps = _uiState.value.installedApps,
                                                query = combined,
                                                limit = 1,
                                                isScribbleSearch = true
                                            ).firstOrNull()?.score ?: -1
                                            combined to topScore
                                        }
                                        .filter { it.second > 0 }
                                        .maxByOrNull { it.second }
                                    when {
                                        bestCombined != null -> bestCombined.first
                                        resolvedCandidate.length >= 2 -> resolvedCandidate
                                        else -> currQuery + resolvedCandidate
                                    }
                                } else {
                                    resolvedCandidate
                                }
                                _scribbleSearchState.update {
                                    it.copy(
                                        candidateSuggestions = topCandidates,
                                        lastRecognitionSource = output.source
                                    )
                                }
                                updateScribbleQuery(nextQuery)
                            } else {
                                _scribbleSearchState.update { it.copy(strokes = emptyList(), currentStroke = null) }
                            }
                        } else {
                            _scribbleSearchState.update { it.copy(strokes = emptyList(), currentStroke = null) }
                        }
                    }
                }
            }
            else -> { /* Tap or linear navigation swipe */ }
        }
    }

    fun replaceLastScribbleCandidate(candidate: String) {
        val clean = candidate.trim()
        if (clean.isBlank()) return
        val curr = _scribbleSearchState.value.recognizedQuery
        val next = if (curr.length <= 1 || clean.length > 1) {
            clean
        } else {
            curr.dropLast(1) + clean
        }
        val preserved = _scribbleSearchState.value.candidateSuggestions
        val source = _scribbleSearchState.value.lastRecognitionSource
        updateScribbleQuery(next)
        _scribbleSearchState.update {
            it.copy(candidateSuggestions = preserved, lastRecognitionSource = source)
        }
    }

    fun retryScribbleModelDownload() {
        scribbleRecognizer.retryModelDownload()
    }

    fun onBackspaceScribble() {
        val currQuery = _scribbleSearchState.value.recognizedQuery
        if (currQuery.isNotEmpty()) {
            val updatedQuery = currQuery.dropLast(1)
            updateScribbleQuery(updatedQuery)
        } else {
            clearScribbleSearch()
        }
    }

    fun updateScribbleQuery(query: String) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            clearScribbleSearch()
            return
        }
        val appContext = getApplication<Application>()
        val learnedBoosts = com.freelauncher.app.data.service.SearchLearningStore.getBoostsForQuery(
            appContext,
            cleanQuery
        )
        val matchingApps = com.freelauncher.app.data.service.InstalledAppMatcher.matchAppsWithHighlight(
            installedApps = _uiState.value.installedApps,
            query = cleanQuery,
            isScribbleSearch = true,
            learnedBoosts = learnedBoosts
        )
        _scribbleSearchState.update {
            it.copy(
                recognizedQuery = cleanQuery,
                matchingApps = matchingApps,
                strokes = emptyList(),
                currentStroke = null
            )
        }
        if (_uiState.value.autoLaunchSingleScribbleMatch && matchingApps.isNotEmpty()) {
            val top = matchingApps.first().app
            val second = matchingApps.getOrNull(1)?.app
            val normQ = cleanQuery.lowercase(java.util.Locale.ROOT)
            val topLearned = learnedBoosts[top.packageName] ?: 0
            val secondLearned = if (second != null) learnedBoosts[second.packageName] ?: 0 else 0
            val topExactLabel = top.label.trim().lowercase(java.util.Locale.ROOT) == normQ
            val secondExactLabel = second?.label?.trim()?.lowercase(java.util.Locale.ROOT) == normQ

            val shouldAutoLaunch = when {
                matchingApps.size == 1 -> true
                cleanQuery.length >= 3 && topLearned >= 2 && topLearned >= secondLearned * 2 -> true
                cleanQuery.length >= 4 && topExactLabel && !secondExactLabel && secondLearned <= topLearned -> true
                else -> false
            }
            if (shouldAutoLaunch) {
                com.freelauncher.app.data.service.SearchLearningStore.recordSelection(
                    appContext,
                    cleanQuery,
                    top.packageName
                )
                clearScribbleSearch()
                launchApp(appContext, top)
            }
        }
    }

    fun clearScribbleSearch() {
        scribbleRecognitionJob?.cancel()
        _scribbleSearchState.update {
            com.freelauncher.app.ui.util.ScribbleSearchState()
        }
    }

    fun setMindfulPauseEnabled(enabled: Boolean) {
        _uiState.update { it.copy(enableMindfulPause = enabled) }
        viewModelScope.launch {
            repository.updateSetting("enable_mindful_pause", enabled.toString())
        }
    }

    fun setSixAppsScale(scale: Float) {
        val clampedScale = scale.coerceIn(0.6f, 1.8f)
        _uiState.update { it.copy(sixAppsScale = clampedScale) }
        viewModelScope.launch {
            repository.updateSetting("six_apps_scale", clampedScale.toString())
        }
    }

    fun setAboutSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showAboutSheet = visible) }
    }

    fun setIconDisplayMode(mode: IconDisplayMode) {
        _uiState.update { it.copy(iconDisplayMode = mode) }
        viewModelScope.launch {
            repository.saveIconDisplayMode(mode)
        }
    }

    fun setAppDrawerStyle(style: AppDrawerStyle) {
        _uiState.update { it.copy(appDrawerStyle = style) }
        viewModelScope.launch {
            repository.saveAppDrawerStyle(style)
        }
    }

    fun setSixAppsAlignment(alignment: SixAppsAlignment) {
        _uiState.update { it.copy(sixAppsAlignment = alignment) }
        viewModelScope.launch {
            repository.saveSixAppsAlignment(alignment)
        }
    }

    fun setAllAppsAlignment(alignment: AllAppsAlignment) {
        _uiState.update { it.copy(allAppsAlignment = alignment) }
        viewModelScope.launch {
            repository.saveAllAppsAlignment(alignment)
        }
    }

    fun setSelectedIconPack(packageName: String) {
        _uiState.update { it.copy(selectedIconPackPackage = packageName) }
        viewModelScope.launch {
            repository.saveSelectedIconPack(packageName)
        }
    }

    fun saveMinimalIconPackConfig(config: MinimalIconPackConfig) {
        _uiState.update { it.copy(minimalIconPackConfig = config, showMinimalIconPackCreator = false) }
        viewModelScope.launch {
            repository.saveMinimalIconPackConfig(config)
        }
    }

    fun setShowMinimalIconPackCreator(show: Boolean) {
        _uiState.update { it.copy(showMinimalIconPackCreator = show) }
    }

    private fun startBatteryAndWeatherMonitoring() {
        try {
            val filter = android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val app = getApplication<Application>()
            val receiver = object : android.content.BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    intent?.let { updateBatteryState(it) }
                }
            }
            val batteryStatus: Intent? = androidx.core.content.ContextCompat.registerReceiver(
                app,
                receiver,
                filter,
                androidx.core.content.ContextCompat.RECEIVER_EXPORTED
            )
            batteryStatus?.let { updateBatteryState(it) }
        } catch (e: Exception) {
            com.freelauncher.app.ui.util.SafeCrashlytics.logException(e)
        }

        updateWeatherMonitoringState()
    }

    private fun updateWeatherMonitoringState() {
        weatherJob?.cancel()
        if (_uiState.value.showWeatherBatteryGlance) {
            weatherJob = viewModelScope.launch {
                while (isActive) {
                    refreshWeather()
                    delay(1800000.milliseconds)
                }
            }
        }
    }

    private fun updateBatteryState(intent: Intent) {
        val level = intent.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1)
        val status = intent.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
                status == android.os.BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else 100
        _uiState.update { it.copy(batteryLevel = pct, isBatteryCharging = isCharging) }
    }

    fun refreshWeather() {
        viewModelScope.launch {
            val weather = weatherService.fetchCurrentWeather()
            if (weather != null) {
                val tempStr = if (_uiState.value.temperatureUnit == "C") {
                    "${weather.tempC.roundToInt()}°C"
                } else {
                    "${weather.tempF.roundToInt()}°F"
                }
                _uiState.update { it.copy(weatherText = "$tempStr ${weather.condition}") }
            }
        }
    }

    fun toggleWeatherBatteryGlance(enabled: Boolean) {
        _uiState.update { it.copy(showWeatherBatteryGlance = enabled) }
        viewModelScope.launch {
            repository.updateSetting("show_weather_battery_glance", enabled.toString())
        }
        updateWeatherMonitoringState()
    }

    fun setTemperatureUnit(unit: String) {
        _uiState.update { it.copy(temperatureUnit = unit) }
        viewModelScope.launch {
            repository.updateSetting("temperature_unit", unit)
        }
        refreshWeather()
    }

    fun togglePinnedOnlyLocked(): Boolean {
        val newStatus = !_uiState.value.isPinnedOnlyLocked
        _uiState.update {
            it.copy(
                isPinnedOnlyLocked = newStatus,
                currentScreen = if (newStatus) LauncherScreen.SIX_APPS else it.currentScreen,
                pinnedLockFeedbackMessage = if (newStatus) "UltraFocus Mode Locked • Triple-tap to exit" else "UltraFocus Mode Unlocked",
            )
        }
        return newStatus
    }

    fun clearPinnedLockFeedback() {
        _uiState.update { it.copy(pinnedLockFeedbackMessage = null) }
    }

    fun setWallpaperTint(colorLong: Long, alpha: Float) {
        val clampedAlpha = alpha.coerceIn(0f, 0.85f)
        _uiState.update { it.copy(wallpaperTintColorLong = colorLong, wallpaperTintAlpha = clampedAlpha) }
        viewModelScope.launch {
            repository.updateSetting("wallpaper_tint_color", colorLong.toString())
            repository.updateSetting("wallpaper_tint_alpha", clampedAlpha.toString())
        }
    }

    fun setScribbleTunerSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showScribbleTunerSheet = visible) }
    }

    fun updateScribbleTunerConfig(config: ScribbleTunerConfig) {
        _uiState.update { it.copy(scribbleTunerConfig = config) }
        viewModelScope.launch {
            repository.updateSetting("scribble_brush_type", config.brushType.id)
            repository.updateSetting("scribble_base_size_dp", config.baseSizeDp.toString())
            repository.updateSetting("scribble_streamline", config.streamlineSmoothing.toString())
            repository.updateSetting("scribble_taper", config.taperStrength.toString())
            repository.updateSetting("scribble_glow", config.glowIntensity.toString())
            repository.updateSetting("scribble_fade_tail", config.fadeOutTail.toString())
            repository.updateSetting("scribble_smart_swipe_filter", config.smartSwipeFilter.toString())
            repository.updateSetting("scribble_anim_style", config.animationStyle.id)
            repository.updateSetting("scribble_color_mode", config.colorMode.id)
        }
    }

    fun setPageManagerSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showPageManagerSheet = visible) }
    }

    fun movePageUp(screenName: String) {
        val current = _uiState.value.launcherPages.sortedBy { it.order }.toMutableList()
        val idx = current.indexOfFirst { it.screenName == screenName }
        if (idx > 0) {
            val item = current.removeAt(idx)
            current.add(idx - 1, item)
            val reindexed = current.mapIndexed { i, pg -> pg.copy(order = i) }
            _uiState.update { it.copy(launcherPages = reindexed) }
            viewModelScope.launch { repository.saveLauncherPages(reindexed) }
        }
    }

    fun movePageDown(screenName: String) {
        val current = _uiState.value.launcherPages.sortedBy { it.order }.toMutableList()
        val idx = current.indexOfFirst { it.screenName == screenName }
        if (idx in 0 until (current.size - 1)) {
            val item = current.removeAt(idx)
            current.add(idx + 1, item)
            val reindexed = current.mapIndexed { i, pg -> pg.copy(order = i) }
            _uiState.update { it.copy(launcherPages = reindexed) }
            viewModelScope.launch { repository.saveLauncherPages(reindexed) }
        }
    }

    fun togglePageEnabled(screenName: String) {
        if (screenName == "HOME") return
        val updated = _uiState.value.launcherPages.map {
            if (it.screenName == screenName) it.copy(isEnabled = !it.isEnabled) else it
        }
        _uiState.update { it.copy(launcherPages = updated) }
        viewModelScope.launch { repository.saveLauncherPages(updated) }
    }

    fun resetLauncherPagesToDefault() {
        val defaults = repository.getDefaultLauncherPages()
        _uiState.update { it.copy(launcherPages = defaults) }
        viewModelScope.launch { repository.saveLauncherPages(defaults) }
    }

    fun navigateAdjacentPage(direction: Int) {
        // direction: -1 for left page (swipe right), +1 for right page (swipe left)
        val activePages = _uiState.value.launcherPages
            .ifEmpty { repository.getDefaultLauncherPages() }
            .filter { it.isEnabled }
            .sortedBy { it.order }

        val currentName = _uiState.value.currentScreen.name
        val currentIdx = activePages.indexOfFirst { it.screenName == currentName }
        if (currentIdx == -1) {
            navigateTo(LauncherScreen.HOME)
            return
        }
        val targetIdx = currentIdx + direction
        if (targetIdx in activePages.indices) {
            val targetName = activePages[targetIdx].screenName
            val targetScreen = try {
                LauncherScreen.valueOf(targetName)
            } catch (_: Exception) {
                LauncherScreen.HOME
            }
            if (targetScreen == LauncherScreen.ALL_APPS) {
                requestAccessToAllApps()
            } else {
                navigateTo(targetScreen)
            }
        }
    }

    fun addBoundWidget(item: BoundWidgetItem) {
        val updated = _uiState.value.boundWidgets.filter { it.appWidgetId != item.appWidgetId } + item
        _uiState.update { it.copy(boundWidgets = updated) }
        viewModelScope.launch { repository.saveBoundWidgets(updated) }
    }

    fun removeBoundWidget(appWidgetId: Int) {
        val updated = _uiState.value.boundWidgets.filter { it.appWidgetId != appWidgetId }
        _uiState.update { it.copy(boundWidgets = updated) }
        viewModelScope.launch { repository.saveBoundWidgets(updated) }
    }

    fun updateBoundWidgetHeight(appWidgetId: Int, heightDp: Int) {
        val updated = _uiState.value.boundWidgets.map {
            if (it.appWidgetId == appWidgetId) it.copy(heightDp = heightDp) else it
        }
        _uiState.update { it.copy(boundWidgets = updated) }
        viewModelScope.launch { repository.saveBoundWidgets(updated) }
    }

    fun setForceLiquidGlassWidgets(force: Boolean) {
        _uiState.update { it.copy(forceLiquidGlassWidgets = force) }
        viewModelScope.launch { repository.updateSetting("force_liquid_glass_widgets", force.toString()) }
    }

    fun addQuickNote(content: String) {
        viewModelScope.launch {
            repository.insertQuickNote(content)
        }
    }

    fun setAutoShowKeyboardInAllApps(enabled: Boolean) {
        _uiState.update { it.copy(autoShowKeyboardInAllApps = enabled) }
        viewModelScope.launch { repository.updateSetting("auto_show_keyboard_all_apps", enabled.toString()) }
    }

    fun setDesignElementStyle(style: DesignElementStyle) {
        _uiState.update { it.copy(designElementStyle = style) }
        viewModelScope.launch { repository.updateSetting("design_element_style", style.id) }
    }

    fun setLiquidGlassPreset(preset: LiquidGlassPreset) {
        _uiState.update { it.copy(liquidGlassPreset = preset) }
        viewModelScope.launch { repository.updateSetting("liquid_glass_preset", preset.id) }
    }

    fun refreshFinderPermissions() {
        val status = UniversalSearchManager.checkFinderPermissions(getApplication())
        _uiState.update { it.copy(finderPermissions = status) }
    }

    fun requestRootForFinder(onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val granted = UniversalSearchManager.requestRootAccess()
            val status = UniversalSearchManager.checkFinderPermissions(getApplication())
            _uiState.update {
                it.copy(
                    isRootSearchEnabled = granted,
                    finderPermissions = status.copy(hasRootAccess = granted)
                )
            }
            repository.updateSetting("root_search_enabled", granted.toString())
            onResult(granted)
        }
    }

    fun setAutoRecommendQuickApps(enabled: Boolean) {
        _uiState.update { it.copy(autoRecommendQuickApps = enabled) }
        viewModelScope.launch {
            repository.updateSetting("auto_recommend_quick_apps", enabled.toString())
            if (enabled) {
                applyMostUsedToQuickAccess()
            }
        }
    }

    fun applyMostUsedToQuickAccess() {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val mostUsedPkgs = DigitalWellbeingService.getMostUsedPackageNames(app, limit = 12)
            val installed = _uiState.value.installedApps
            val appByPkg = installed.associateBy { it.packageName }
            val recommended = mostUsedPkgs.mapNotNull { appByPkg[it] }
                .ifEmpty { _uiState.value.mostUsedApps }
                .ifEmpty { installed.take(6) }
                .take(6)
            if (recommended.isNotEmpty()) {
                val ids = recommended.map { it.id }
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(mostUsedApps = recommended) }
                    updatePinnedApps(ids)
                }
            }
        }
    }

    fun setFinderButtonPlacement(placement: String) {
        _uiState.update { it.copy(finderButtonPlacement = placement) }
        viewModelScope.launch {
            repository.updateSetting("finder_button_placement", placement)
        }
    }

    fun saveDirectionalPages(top: String?, left: String?, right: String?, bottom: String?) {
        _uiState.update {
            it.copy(
                topPage = top,
                leftPage = left,
                rightPage = right,
                bottomPage = bottom,
                showPageManagerSheet = false
            )
        }
        viewModelScope.launch {
            repository.updateSetting("page_slot_top", top ?: "")
            repository.updateSetting("page_slot_left", left ?: "")
            repository.updateSetting("page_slot_right", right ?: "")
            repository.updateSetting("page_slot_bottom", bottom ?: "")
        }
    }

    fun navigateToPageSlot(slotKey: String?) {
        when (slotKey) {
            "SIX_APPS" -> navigateTo(LauncherScreen.SIX_APPS)
            "ALL_APPS" -> requestAccessToAllApps()
            "SEARCH" -> openSearchFromHome()
            "RSS_FEED" -> navigateTo(LauncherScreen.RSS_FEED)
            "TIME_AWAY" -> navigateTo(LauncherScreen.TIME_AWAY)
            "WIDGETS" -> navigateTo(LauncherScreen.WIDGETS)
            "PAGE_3" -> navigateTo(LauncherScreen.PAGE_3)
            "HOME" -> navigateTo(LauncherScreen.HOME)
            else -> {}
        }
    }

    /**
     * Unified spatial page switcher:
     * - Horizontal ring: [leftPage (if set), HOME, rightPage (if set), PAGE_3 (Time Away)]
     * - When enableLoopingHomeSwipes is ON, swiping LEFT at the rightmost page wraps to the leftmost page,
     *   and swiping RIGHT at the leftmost page wraps to the rightmost page!
     */
    fun handleSwipe(direction: SwipeDirection) {
        val state = _uiState.value
        val currentSlotKey = when (state.currentScreen) {
            LauncherScreen.FINDER -> "SEARCH"
            else -> state.currentScreen.name
        }

        // Handle horizontal ring navigation (LEFT = next page right, RIGHT = previous page left)
        if (direction == SwipeDirection.LEFT || direction == SwipeDirection.RIGHT) {
            val horizontalRing = buildList {
                if (!state.leftPage.isNullOrBlank()) add(state.leftPage)
                add("HOME")
                if (!state.rightPage.isNullOrBlank()) add(state.rightPage)
                add("PAGE_3")
            }.distinct()

            val idx = horizontalRing.indexOfFirst { it == currentSlotKey }
            if (idx != -1) {
                if (direction == SwipeDirection.LEFT) {
                    val nextIdx = if (idx < horizontalRing.lastIndex) idx + 1
                    else if (state.enableLoopingHomeSwipes) 0
                    else -1
                    if (nextIdx != -1) {
                        _uiState.update { it.copy(lastSwipeDirection = direction) }
                        com.freelauncher.app.ui.util.LauncherHaptics.playSwipeDetent(getApplication())
                        navigateToPageSlot(horizontalRing[nextIdx])
                    }
                } else {
                    val prevIdx = if (idx > 0) idx - 1
                    else if (state.enableLoopingHomeSwipes) horizontalRing.lastIndex
                    else -1
                    if (prevIdx != -1) {
                        _uiState.update { it.copy(lastSwipeDirection = direction) }
                        com.freelauncher.app.ui.util.LauncherHaptics.playSwipeDetent(getApplication())
                        navigateToPageSlot(horizontalRing[prevIdx])
                    }
                }
                return
            }
        }

        // Vertical navigation (UP / DOWN)
        if (state.currentScreen == LauncherScreen.HOME) {
            val target = when (direction) {
                SwipeDirection.UP -> state.bottomPage
                SwipeDirection.DOWN -> state.topPage
                else -> null
            }
            if (target != null) {
                _uiState.update { it.copy(lastSwipeDirection = direction) }
                com.freelauncher.app.ui.util.LauncherHaptics.playSwipeDetent(getApplication())
            }
            when (direction) {
                SwipeDirection.UP -> state.bottomPage?.let { navigateToPageSlot(it) }
                SwipeDirection.DOWN -> state.topPage?.let { navigateToPageSlot(it) }
                else -> {}
            }
            return
        }

        val isTop = state.topPage == currentSlotKey
        val isBottom = state.bottomPage == currentSlotKey
        val isLeft = state.leftPage == currentSlotKey
        val isRight = state.rightPage == currentSlotKey

        when (direction) {
            SwipeDirection.UP -> if (isTop) navigateTo(LauncherScreen.HOME)
            SwipeDirection.DOWN -> if (isBottom || (!isTop && !isLeft && !isRight)) navigateTo(LauncherScreen.HOME)
            else -> {}
        }
        val canNavigate = when (direction) {
            SwipeDirection.UP -> state.currentScreen == LauncherScreen.HOME && state.bottomPage != null || isTop
            SwipeDirection.DOWN -> state.currentScreen == LauncherScreen.HOME && state.topPage != null || isBottom || (!isTop && !isLeft && !isRight)
            else -> false
        }
        if (canNavigate) {
            _uiState.update { it.copy(lastSwipeDirection = direction) }
            com.freelauncher.app.ui.util.LauncherHaptics.playSwipeDetent(getApplication())
        }
    }

    fun setAutoLaunchSingleScribbleMatch(enabled: Boolean) {
        _uiState.update { it.copy(autoLaunchSingleScribbleMatch = enabled) }
        viewModelScope.launch { repository.updateSetting("auto_launch_single_scribble_match", enabled.toString()) }
    }

    fun setFrostedSectionBackgrounds(enabled: Boolean) {
        _uiState.update { it.copy(frostedSectionBackgrounds = enabled) }
        viewModelScope.launch { repository.updateSetting("frosted_section_backgrounds", enabled.toString()) }
    }

    fun addWidgetToHome(appWidgetId: Int) {
        val updated = _uiState.value.homeWidgetIds + appWidgetId
        _uiState.update { it.copy(homeWidgetIds = updated) }
        viewModelScope.launch { repository.updateSetting("home_widget_ids", updated.joinToString(",")) }
    }

    fun removeWidgetFromHome(appWidgetId: Int) {
        val updated = _uiState.value.homeWidgetIds - appWidgetId
        _uiState.update { it.copy(homeWidgetIds = updated) }
        viewModelScope.launch { repository.updateSetting("home_widget_ids", updated.joinToString(",")) }
    }

    fun toggleWidgetOnHome(appWidgetId: Int) {
        if (appWidgetId in _uiState.value.homeWidgetIds) removeWidgetFromHome(appWidgetId)
        else addWidgetToHome(appWidgetId)
    }

    fun setEnableSplitNotificationSwipe(enabled: Boolean) {
        _uiState.update { it.copy(enableSplitNotificationSwipe = enabled) }
        viewModelScope.launch { repository.updateSetting("enable_split_notification_swipe", enabled.toString()) }
    }

    fun setNotificationSplitRatio(ratio: Float) {
        val clamped = ratio.coerceIn(0.2f, 0.8f)
        _uiState.update { it.copy(notificationSplitRatio = clamped) }
        viewModelScope.launch { repository.updateSetting("notification_split_ratio", clamped.toString()) }
    }

    fun setFrostIntensity(intensity: Float) {
        val clamped = intensity.coerceIn(0f, 1f)
        _uiState.update { it.copy(frostIntensity = clamped) }
        viewModelScope.launch { repository.updateSetting("frost_intensity", clamped.toString()) }
    }

    fun setScribbleZoneTopRatio(ratio: Float) {
        val clamped = ratio.coerceIn(0.15f, 0.75f)
        _uiState.update { it.copy(scribbleZoneTopRatio = clamped) }
        viewModelScope.launch { repository.updateSetting("scribble_zone_top_ratio", clamped.toString()) }
    }

    fun setEnableNiagaraAlphabetSlider(enabled: Boolean) {
        _uiState.update { it.copy(enableNiagaraAlphabetSlider = enabled) }
        viewModelScope.launch { repository.updateSetting("enable_niagara_alphabet_slider", enabled.toString()) }
    }

    fun setEnableRootDoubleTapSleep(enabled: Boolean) {
        _uiState.update { it.copy(enableRootDoubleTapSleep = enabled) }
        viewModelScope.launch { repository.updateSetting("enable_root_double_tap_sleep", enabled.toString()) }
    }

    fun setShowTelemetryHomeWidget(enabled: Boolean) {
        _uiState.update { it.copy(showTelemetryHomeWidget = enabled) }
        viewModelScope.launch { repository.updateSetting("show_telemetry_home_widget", enabled.toString()) }
    }

    fun setHideStatusBarClockOnHome(enabled: Boolean) {
        _uiState.update { it.copy(hideStatusBarClockOnHome = enabled) }
        viewModelScope.launch { repository.updateSetting("hide_status_bar_clock_on_home", enabled.toString()) }
    }

    fun setEnableWallpaperZoom(enabled: Boolean) {
        _uiState.update { it.copy(enableWallpaperZoom = enabled) }
        viewModelScope.launch { repository.updateSetting("enable_wallpaper_zoom", enabled.toString()) }
    }

    fun setWidgetsLayoutLocked(locked: Boolean) {
        _uiState.update { it.copy(isWidgetsLayoutLocked = locked) }
        viewModelScope.launch { repository.updateSetting("widgets_layout_locked", locked.toString()) }
    }

    fun moveBoundWidget(appWidgetId: Int, delta: Int) {
        val current = _uiState.value.boundWidgets.toMutableList()
        val idx = current.indexOfFirst { it.appWidgetId == appWidgetId }
        val target = idx + delta
        if (idx in current.indices && target in current.indices) {
            val item = current.removeAt(idx)
            current.add(target, item)
            _uiState.update { it.copy(boundWidgets = current) }
            viewModelScope.launch { repository.saveBoundWidgets(current) }
        }
    }

    fun setClockBackgroundStyle(style: String) {
        _uiState.update { it.copy(clockBackgroundStyle = style) }
        viewModelScope.launch { repository.updateSetting("clock_background_style", style) }
    }

    fun setHomeQuickIconsStyle(style: String) {
        _uiState.update { it.copy(homeQuickIconsStyle = style) }
        viewModelScope.launch { repository.updateSetting("home_quick_icons_style", style) }
    }

    fun setHomeQuickIconsSizeDp(sizeDp: Int) {
        val clamped = sizeDp.coerceIn(28, 56)
        _uiState.update { it.copy(homeQuickIconsSizeDp = clamped) }
        viewModelScope.launch { repository.updateSetting("home_quick_icons_size_dp", clamped.toString()) }
    }

    fun toggleHomeQuickIcon(key: String) {
        val current = _uiState.value.homeQuickIconKeys.toMutableList()
        if (key in current) {
            if (current.size > 1) current.remove(key)
        } else {
            current.add(key)
        }
        _uiState.update { it.copy(homeQuickIconKeys = current) }
        viewModelScope.launch { repository.updateSetting("home_quick_icon_keys", current.joinToString(",")) }
    }

    fun moveHomeQuickIcon(key: String, delta: Int) {
        val current = _uiState.value.homeQuickIconKeys.toMutableList()
        val idx = current.indexOf(key)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, current.lastIndex)
        if (target == idx) return
        val item = current.removeAt(idx)
        current.add(target, item)
        _uiState.update { it.copy(homeQuickIconKeys = current) }
        viewModelScope.launch { repository.updateSetting("home_quick_icon_keys", current.joinToString(",")) }
    }

    fun setAmoledInBatterySaver(enabled: Boolean) {
        _uiState.update { it.copy(amoledInBatterySaver = enabled) }
        viewModelScope.launch { repository.updateSetting("amoled_in_battery_saver", enabled.toString()) }
    }

    fun refreshPowerSaveMode(context: Context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        val active = pm?.isPowerSaveMode == true
        if (_uiState.value.isPowerSaveMode != active) {
            _uiState.update { it.copy(isPowerSaveMode = active) }
        }
    }

    fun updateAppCustomization(customization: com.freelauncher.app.data.models.AppItemCustomization) {
        val updated = _uiState.value.appCustomizations.toMutableMap()
        if (customization.customLabel.isBlank() &&
            customization.showInMode == com.freelauncher.app.data.models.ShowInMode.GRID_AND_SEARCH &&
            customization.shutterPackage.isBlank()
        ) {
            updated.remove(customization.packageName)
        } else {
            updated[customization.packageName] = customization
        }
        _uiState.update { it.copy(appCustomizations = updated) }
        val serialized = com.freelauncher.app.data.models.AppItemCustomization.serializeMap(updated)
        viewModelScope.launch { repository.updateSetting("app_customizations_json", serialized) }
    }

    fun refreshFrozenPackages() {
        viewModelScope.launch {
            val disabled = com.freelauncher.app.ui.util.RootPowerToolkit.getDisabledPackages()
            _uiState.update { it.copy(frozenPackages = disabled) }
        }
    }

    fun freezePackage(packageName: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = com.freelauncher.app.ui.util.RootPowerToolkit.freezeApp(packageName)
            if (ok) {
                _uiState.update { it.copy(frozenPackages = it.frozenPackages + packageName) }
            }
            onResult(ok)
        }
    }

    fun unfreezePackage(packageName: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = com.freelauncher.app.ui.util.RootPowerToolkit.unfreezeApp(packageName)
            if (ok) {
                _uiState.update { it.copy(frozenPackages = it.frozenPackages - packageName) }
            }
            onResult(ok)
        }
    }

    fun saveContextProfile(profile: com.freelauncher.app.data.models.ContextProfile) {
        val updated = _uiState.value.contextProfiles.filterNot { it.id == profile.id } + profile
        _uiState.update { it.copy(contextProfiles = updated) }
        val serialized = com.freelauncher.app.data.models.ContextProfile.serializeList(updated)
        viewModelScope.launch { repository.updateSetting("context_profiles_json", serialized) }
    }

    fun deleteContextProfile(id: String) {
        val updated = _uiState.value.contextProfiles.filterNot { it.id == id }
        val activeNext = if (_uiState.value.activeContextProfileId == id) null else _uiState.value.activeContextProfileId
        _uiState.update { it.copy(contextProfiles = updated, activeContextProfileId = activeNext) }
        val serialized = com.freelauncher.app.data.models.ContextProfile.serializeList(updated)
        viewModelScope.launch { repository.updateSetting("context_profiles_json", serialized) }
    }

    fun activateContextProfile(profileId: String?) {
        val profile = profileId?.let { id -> _uiState.value.contextProfiles.firstOrNull { it.id == id } }
        _uiState.update { s ->
            s.copy(
                activeContextProfileId = profile?.id,
                homeQuickIconKeys = if (profile != null && profile.quickIconKeys.isNotEmpty()) {
                    profile.quickIconKeys
                } else {
                    s.homeQuickIconKeys
                }
            )
        }
        if (profile != null && profile.freezePackages.isNotEmpty()) {
            viewModelScope.launch {
                profile.freezePackages.forEach { pkg ->
                    com.freelauncher.app.ui.util.RootPowerToolkit.freezeApp(pkg)
                }
                refreshFrozenPackages()
            }
        }
    }

    fun setFinderSearchDelayMs(delayMs: Int) {
        val clamped = delayMs.coerceIn(0, 500)
        _uiState.update { it.copy(finderSearchDelayMs = clamped) }
        viewModelScope.launch { repository.updateSetting("finder_search_delay_ms", clamped.toString()) }
    }

    fun setAutoFrameOptimize(enabled: Boolean) {
        com.freelauncher.app.ui.util.FrameDropMonitor.autoOptimizeEnabled = enabled
        _uiState.update { it.copy(enableAutoFrameOptimize = enabled) }
        viewModelScope.launch { repository.updateSetting("auto_frame_optimize", enabled.toString()) }
    }

    fun updateHomeWidgetGridSize(appWidgetId: Int, colSpan: Int, rowSpan: Int) {
        val c = colSpan.coerceIn(1, 4)
        val r = rowSpan.coerceIn(1, 4)
        val updated = _uiState.value.homeWidgetGridSizes + (appWidgetId to (c to r))
        _uiState.update { it.copy(homeWidgetGridSizes = updated) }
        val serialized = updated.entries.joinToString(",") { (id, span) -> "$id:${span.first}:${span.second}" }
        viewModelScope.launch { repository.updateSetting("home_widget_grid_sizes", serialized) }
    }

    fun setGeminiApiKey(key: String) {
        val trimmed = key.trim()
        _uiState.update {
            it.copy(
                geminiApiKey = trimmed,
                geminiKeyStatus = if (trimmed.isBlank()) "idle" else "checking"
            )
        }
        viewModelScope.launch {
            repository.updateSetting("gemini_api_key", trimmed)
            if (trimmed.isNotBlank()) {
                val valid = com.freelauncher.app.data.service.GeminiService.verifyApiKey(trimmed)
                _uiState.update { it.copy(geminiKeyStatus = if (valid) "valid" else "invalid") }
                if (valid && _uiState.value.customGreeting == "gemini_ai") {
                    refreshGeminiGreeting(force = true)
                }
            }
        }
    }

    fun verifyCurrentGeminiKey() {
        val key = _uiState.value.geminiApiKey.trim()
        if (key.isBlank()) {
            _uiState.update { it.copy(geminiKeyStatus = "idle") }
            return
        }
        _uiState.update { it.copy(geminiKeyStatus = "checking") }
        viewModelScope.launch {
            val valid = com.freelauncher.app.data.service.GeminiService.verifyApiKey(key)
            _uiState.update { it.copy(geminiKeyStatus = if (valid) "valid" else "invalid") }
        }
    }

    private var lastForcedGreetingRefreshMs = 0L

    fun refreshGeminiGreeting(force: Boolean = false) {
        val currentState = _uiState.value
        val key = currentState.geminiApiKey.trim()
        if (key.isBlank() || currentState.isRefreshingGeminiGreeting) return
        val nowMs = System.currentTimeMillis()
        // QoL: protect API quota from accidental rapid taps on the greeting
        if (force) {
            if (nowMs - lastForcedGreetingRefreshMs < 8_000L) return
            lastForcedGreetingRefreshMs = nowMs
        }
        val shouldRefresh = com.freelauncher.app.data.service.GeminiService.shouldRefreshGeminiGreeting(
            lastUpdatedMs = currentState.cachedGeminiGreetingTs,
            nowMs = nowMs,
            intervalMinutes = currentState.geminiGreetingIntervalMin,
            cachedGreeting = currentState.cachedGeminiGreeting,
            force = force
        )
        if (!shouldRefresh) return

        _uiState.update { it.copy(isRefreshingGeminiGreeting = true) }
        viewModelScope.launch {
            try {
                val historyRaw = geminiHistoryPrefs.getString("recent_greetings", "") ?: ""
                val recentHistory = historyRaw.split("\n").map { it.trim() }.filter { it.isNotBlank() }
                val fresh = com.freelauncher.app.data.service.GeminiService.fetchGeminiLiteraryGreeting(
                    apiKey = key,
                    previousGreeting = currentState.cachedGeminiGreeting,
                    recentHistory = recentHistory
                )
                if (!fresh.isNullOrBlank()) {
                    val savedTs = System.currentTimeMillis()
                    val updatedHistory = (recentHistory + fresh).distinct().takeLast(25)
                    geminiHistoryPrefs.edit().putString("recent_greetings", updatedHistory.joinToString("\n")).apply()
                    _uiState.update {
                        it.copy(
                            cachedGeminiGreeting = fresh,
                            cachedGeminiGreetingTs = savedTs,
                            isRefreshingGeminiGreeting = false
                        )
                    }
                    repository.updateSetting("cached_gemini_greeting", fresh)
                    repository.updateSetting("cached_gemini_greeting_ts", savedTs.toString())
                } else {
                    _uiState.update { it.copy(isRefreshingGeminiGreeting = false) }
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isRefreshingGeminiGreeting = false) }
            }
        }
    }

    fun setGeminiGreetingIntervalMin(minutes: Int) {
        val clamped = minutes.coerceIn(15, 1440)
        _uiState.update { it.copy(geminiGreetingIntervalMin = clamped) }
        viewModelScope.launch {
            repository.updateSetting("gemini_greeting_interval_min", clamped.toString())
        }
        if (_uiState.value.customGreeting == "gemini_ai" && _uiState.value.geminiApiKey.isNotBlank()) {
            refreshGeminiGreeting(force = false)
        }
    }

    fun openAppIconPicker(app: AppItem) {
        _uiState.update { it.copy(appPendingIconPicker = app) }
    }

    fun closeAppIconPicker() {
        _uiState.update { it.copy(appPendingIconPicker = null) }
    }

    fun setShowIconPackSheetFromDrawer(visible: Boolean) {
        _uiState.update { it.copy(showIconPackSheetFromDrawer = visible) }
    }

    fun setCustomAppIcon(packageName: String, iconPackPackage: String, drawableName: String) {
        val updated = _uiState.value.customAppIcons.toMutableMap()
        updated[packageName] = com.freelauncher.app.data.service.CustomAppIconOverride(
            iconPackPackage = iconPackPackage,
            drawableName = drawableName
        )
        iconPackManager.setCustomOverrides(updated)
        _uiState.update { it.copy(customAppIcons = updated, appPendingIconPicker = null) }
        viewModelScope.launch {
            repository.saveCustomAppIcons(updated)
        }
    }

    fun clearCustomAppIcon(packageName: String) {
        val updated = _uiState.value.customAppIcons.toMutableMap()
        updated.remove(packageName)
        iconPackManager.setCustomOverrides(updated)
        _uiState.update { it.copy(customAppIcons = updated, appPendingIconPicker = null) }
        viewModelScope.launch {
            repository.saveCustomAppIcons(updated)
        }
    }

    fun moveAppInCategoryFolder(
        categoryId: String,
        currentOrderedIds: List<String>,
        appId: String,
        delta: Int
    ) {
        val list = currentOrderedIds.toMutableList()
        val idx = list.indexOf(appId)
        if (idx == -1) return
        val targetIdx = (idx + delta).coerceIn(0, list.size - 1)
        if (targetIdx == idx) return
        val item = list.removeAt(idx)
        list.add(targetIdx, item)
        val updatedOrders = _uiState.value.folderAppOrders.toMutableMap()
        updatedOrders[categoryId] = list
        _uiState.update { it.copy(folderAppOrders = updatedOrders) }
        viewModelScope.launch {
            repository.saveFolderAppOrders(updatedOrders)
        }
    }

    fun promoteAppToFirstInFolder(
        categoryId: String,
        currentOrderedIds: List<String>,
        appId: String
    ) {
        val list = currentOrderedIds.toMutableList()
        val idx = list.indexOf(appId)
        if (idx <= 0) return
        val item = list.removeAt(idx)
        list.add(0, item)
        val updatedOrders = _uiState.value.folderAppOrders.toMutableMap()
        updatedOrders[categoryId] = list
        _uiState.update { it.copy(folderAppOrders = updatedOrders) }
        viewModelScope.launch {
            repository.saveFolderAppOrders(updatedOrders)
        }
    }

    fun resetCategoryFolderOrder(categoryId: String) {
        val updatedOrders = _uiState.value.folderAppOrders.toMutableMap()
        if (updatedOrders.remove(categoryId) != null) {
            _uiState.update { it.copy(folderAppOrders = updatedOrders) }
            viewModelScope.launch {
                repository.saveFolderAppOrders(updatedOrders)
            }
        }
    }

    fun setShowAiWidgetCreator(show: Boolean) {
        _uiState.update { it.copy(showAiWidgetCreator = show) }
    }

    fun createAiWidget(prompt: String) {
        createAiWidgetAdvanced(prompt = prompt, preferredType = "auto", pinToHome = true)
    }

    fun createAiWidgetAdvanced(prompt: String, preferredType: String = "auto", pinToHome: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingAiWidget = true) }
            val spec = com.freelauncher.app.data.service.GeminiService.generateAiWidget(
                apiKey = _uiState.value.geminiApiKey,
                userPrompt = prompt,
                preferredType = preferredType,
                pinToHome = pinToHome
            )
            val updated = _uiState.value.aiWidgets + spec
            _uiState.update {
                it.copy(
                    aiWidgets = updated,
                    isGeneratingAiWidget = false,
                    showAiWidgetCreator = false
                )
            }
            repository.updateSetting(
                "ai_widgets_json",
                com.freelauncher.app.data.service.GeminiService.serializeWidgets(updated)
            )
        }
    }

    fun removeAiWidget(id: String) {
        val updated = _uiState.value.aiWidgets.filter { it.id != id }
        _uiState.update { it.copy(aiWidgets = updated) }
        viewModelScope.launch {
            repository.updateSetting(
                "ai_widgets_json",
                com.freelauncher.app.data.service.GeminiService.serializeWidgets(updated)
            )
        }
    }

    fun toggleAiWidgetLocation(id: String) {
        val updated = _uiState.value.aiWidgets.map {
            if (it.id == id) it.copy(pinnedToHome = !it.pinnedToHome) else it
        }
        _uiState.update { it.copy(aiWidgets = updated) }
        viewModelScope.launch {
            repository.updateSetting(
                "ai_widgets_json",
                com.freelauncher.app.data.service.GeminiService.serializeWidgets(updated)
            )
        }
    }

    fun refreshAiWidget(id: String) {
        val target = _uiState.value.aiWidgets.find { it.id == id } ?: return
        viewModelScope.launch {
            val regenerated = com.freelauncher.app.data.service.GeminiService.generateAiWidget(
                apiKey = _uiState.value.geminiApiKey,
                userPrompt = target.title
            ).copy(id = target.id, pinnedToHome = target.pinnedToHome)
            val updated = _uiState.value.aiWidgets.map { if (it.id == id) regenerated else it }
            _uiState.update { it.copy(aiWidgets = updated) }
            repository.updateSetting(
                "ai_widgets_json",
                com.freelauncher.app.data.service.GeminiService.serializeWidgets(updated)
            )
        }
    }

    fun setShowHomeStickyNote(enabled: Boolean) {
        _uiState.update { it.copy(showHomeStickyNote = enabled) }
        viewModelScope.launch { repository.updateSetting("show_home_sticky_note", enabled.toString()) }
    }

    fun setHomeStickyNoteText(text: String) {
        _uiState.update { it.copy(homeStickyNoteText = text) }
        viewModelScope.launch { repository.updateSetting("home_sticky_note_text", text) }
    }

    fun setStickyNoteStyle(style: String) {
        _uiState.update { it.copy(stickyNoteStyle = style) }
        viewModelScope.launch { repository.updateSetting("sticky_note_style", style) }
    }

    fun setStickyNoteFontPath(path: String) {
        _uiState.update { it.copy(stickyNoteFontPath = path) }
        viewModelScope.launch { repository.updateSetting("sticky_note_font_path", path) }
    }

    fun setEnableLoopingHomeSwipes(enabled: Boolean) {
        _uiState.update { it.copy(enableLoopingHomeSwipes = enabled) }
        viewModelScope.launch { repository.updateSetting("enable_looping_home_swipes", enabled.toString()) }
    }

    fun setPageTransitionPreset(preset: String) {
        var springBool = false
        var slideDuration = 480
        var slideDistance = 1.0f
        var fadeDuration = 340
        var scaleEnabled = false
        var scaleValue = 0.96f
        when (preset) {
            "metro_smooth" -> { springBool = false; slideDuration = 480; slideDistance = 1.0f; fadeDuration = 340; scaleEnabled = false; scaleValue = 0.98f }
            "springy" -> { springBool = true; slideDuration = 420; slideDistance = 1.0f; fadeDuration = 340; scaleEnabled = true; scaleValue = 0.96f }
            "silky_quart" -> { springBool = false; slideDuration = 460; slideDistance = 1.0f; fadeDuration = 360; scaleEnabled = false; scaleValue = 0.96f }
            "linear_glide" -> { springBool = false; slideDuration = 480; slideDistance = 1.0f; fadeDuration = 360; scaleEnabled = false; scaleValue = 0.97f }
            "minimal_fade" -> { springBool = false; slideDuration = 440; slideDistance = 0.25f; fadeDuration = 380; scaleEnabled = false; scaleValue = 0.98f }
            "depth_zoom" -> { springBool = false; slideDuration = 520; slideDistance = 1.0f; fadeDuration = 400; scaleEnabled = true; scaleValue = 0.90f }
            else -> { springBool = false; slideDuration = 500; slideDistance = 1.0f; fadeDuration = 380; scaleEnabled = true; scaleValue = 0.96f }
        }
        _uiState.update {
            it.copy(
                pageTransitionPreset = preset,
                animUseSpringPhysics = springBool,
                animSlideDurationMs = slideDuration,
                animSlideDistanceFraction = slideDistance,
                animFadeDurationMs = fadeDuration,
                animScaleEnabled = scaleEnabled,
                animScaleFactor = scaleValue
            )
        }
        viewModelScope.launch {
            repository.updateSetting("page_transition_preset", preset)
            repository.updateSetting("anim_use_spring_physics", springBool.toString())
            repository.updateSetting("anim_slide_duration_ms", slideDuration.toString())
            repository.updateSetting("anim_slide_distance_fraction", slideDistance.toString())
            repository.updateSetting("anim_fade_duration_ms", fadeDuration.toString())
            repository.updateSetting("anim_scale_enabled", scaleEnabled.toString())
            repository.updateSetting("anim_scale_factor", scaleValue.toString())
        }
    }

    fun setAnimSlideEnabled(enabled: Boolean) {
        _uiState.update { it.copy(animSlideEnabled = enabled) }
        viewModelScope.launch { repository.updateSetting("anim_slide_enabled", enabled.toString()) }
    }

    fun setAnimSlideDurationMs(durationMs: Int) {
        val clamped = durationMs.coerceIn(150, 900)
        _uiState.update { it.copy(animSlideDurationMs = clamped) }
        viewModelScope.launch { repository.updateSetting("anim_slide_duration_ms", clamped.toString()) }
    }

    fun setAnimSlideDistanceFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0.15f, 1.0f)
        _uiState.update { it.copy(animSlideDistanceFraction = clamped) }
        viewModelScope.launch { repository.updateSetting("anim_slide_distance_fraction", clamped.toString()) }
    }

    fun setAnimFadeEnabled(enabled: Boolean) {
        _uiState.update { it.copy(animFadeEnabled = enabled) }
        viewModelScope.launch { repository.updateSetting("anim_fade_enabled", enabled.toString()) }
    }

    fun setAnimFadeDurationMs(durationMs: Int) {
        val clamped = durationMs.coerceIn(100, 800)
        _uiState.update { it.copy(animFadeDurationMs = clamped) }
        viewModelScope.launch { repository.updateSetting("anim_fade_duration_ms", clamped.toString()) }
    }

    fun setAnimScaleEnabled(enabled: Boolean) {
        _uiState.update { it.copy(animScaleEnabled = enabled) }
        viewModelScope.launch { repository.updateSetting("anim_scale_enabled", enabled.toString()) }
    }

    fun setAnimScaleFactor(factor: Float) {
        val clamped = factor.coerceIn(0.80f, 0.99f)
        _uiState.update { it.copy(animScaleFactor = clamped) }
        viewModelScope.launch { repository.updateSetting("anim_scale_factor", clamped.toString()) }
    }

    fun setAnimUseSpringPhysics(enabled: Boolean) {
        _uiState.update { it.copy(animUseSpringPhysics = enabled) }
        viewModelScope.launch { repository.updateSetting("anim_use_spring_physics", enabled.toString()) }
    }

    fun setAnimSpringDamping(damping: Float) {
        val clamped = damping.coerceIn(0.45f, 1.0f)
        _uiState.update { it.copy(animSpringDamping = clamped) }
        viewModelScope.launch { repository.updateSetting("anim_spring_damping", clamped.toString()) }
    }

    fun setAnimSpringStiffness(stiffness: Float) {
        val clamped = stiffness.coerceIn(80f, 600f)
        _uiState.update { it.copy(animSpringStiffness = clamped) }
        viewModelScope.launch { repository.updateSetting("anim_spring_stiffness", clamped.toString()) }
    }

    fun setAnimWallpaperDurationMs(durationMs: Int) {
        val clamped = durationMs.coerceIn(120, 900)
        _uiState.update { it.copy(animWallpaperDurationMs = clamped) }
        viewModelScope.launch { repository.updateSetting("anim_wallpaper_duration_ms", clamped.toString()) }
    }

    fun setUniformSwipeToHomeAnim(enabled: Boolean) {
        _uiState.update { it.copy(uniformSwipeToHomeAnim = enabled) }
        viewModelScope.launch { repository.updateSetting("uniform_swipe_to_home_anim", enabled.toString()) }
    }

    fun setUniformHomeAnimStyle(style: String) {
        _uiState.update { it.copy(uniformHomeAnimStyle = style) }
        viewModelScope.launch { repository.updateSetting("uniform_home_anim_style", style) }
    }

    fun setEnableSamsungPagerCanvas(enabled: Boolean) {
        _uiState.update { it.copy(enableSamsungPagerCanvas = enabled) }
        viewModelScope.launch { repository.updateSetting("enable_samsung_pager_canvas", enabled.toString()) }
    }

    fun resetAnimationsToDefaults() {
        _uiState.update {
            it.copy(
                enableSamsungPagerCanvas = true,
                enableLoopingHomeSwipes = false,
                pageTransitionPreset = "metro_smooth",
                animSlideEnabled = true,
                animSlideDurationMs = 480,
                animSlideDistanceFraction = 1.0f,
                animFadeEnabled = true,
                animFadeDurationMs = 340,
                animScaleEnabled = false,
                animScaleFactor = 0.96f,
                animUseSpringPhysics = false,
                animSpringDamping = 0.88f,
                animSpringStiffness = 170f,
                animWallpaperDurationMs = 480,
                uniformSwipeToHomeAnim = false,
                uniformHomeAnimStyle = "fade_zoom"
            )
        }
        viewModelScope.launch {
            repository.updateSetting("enable_samsung_pager_canvas", "true")
            repository.updateSetting("enable_looping_home_swipes", "false")
            repository.updateSetting("page_transition_preset", "metro_smooth")
            repository.updateSetting("anim_slide_enabled", "true")
            repository.updateSetting("anim_slide_duration_ms", "480")
            repository.updateSetting("anim_slide_distance_fraction", "1.0")
            repository.updateSetting("anim_fade_enabled", "true")
            repository.updateSetting("anim_fade_duration_ms", "340")
            repository.updateSetting("anim_scale_enabled", "false")
            repository.updateSetting("anim_scale_factor", "0.96")
            repository.updateSetting("anim_use_spring_physics", "false")
            repository.updateSetting("anim_spring_damping", "0.88")
            repository.updateSetting("anim_spring_stiffness", "170")
            repository.updateSetting("anim_wallpaper_duration_ms", "480")
            repository.updateSetting("uniform_swipe_to_home_anim", "false")
            repository.updateSetting("uniform_home_anim_style", "fade_zoom")
        }
    }

    fun updateHapticsConfig(newConfig: com.freelauncher.app.ui.util.HapticsConfig) {
        val synced = newConfig.copy(
            intensity = newConfig.intensity.coerceIn(0.2f, 1.0f),
            buttonClicks = newConfig.actions["click"]?.enabled ?: newConfig.buttonClicks,
            appLaunch = newConfig.actions["launch"]?.enabled ?: newConfig.appLaunch,
            longPress = newConfig.actions["long_press"]?.enabled ?: newConfig.longPress,
            scrollTicks = newConfig.actions["scroll"]?.enabled ?: newConfig.scrollTicks,
            swipeDetent = newConfig.actions["swipe"]?.enabled ?: newConfig.swipeDetent,
            scribbleConfirm = newConfig.actions["scribble"]?.enabled ?: newConfig.scribbleConfirm
        )
        com.freelauncher.app.ui.util.LauncherHaptics.config = synced
        _uiState.update { it.copy(hapticsConfig = synced) }
        viewModelScope.launch {
            repository.updateSetting("haptics_master_enabled", synced.masterEnabled.toString())
            repository.updateSetting("haptics_intensity", synced.intensity.toString())
            repository.updateSetting("haptics_profile", synced.profile)
            repository.updateSetting("haptics_button_clicks", synced.buttonClicks.toString())
            repository.updateSetting("haptics_app_launch", synced.appLaunch.toString())
            repository.updateSetting("haptics_long_press", synced.longPress.toString())
            repository.updateSetting("haptics_scroll_ticks", synced.scrollTicks.toString())
            repository.updateSetting("haptics_swipe_detent", synced.swipeDetent.toString())
            repository.updateSetting("haptics_scribble_confirm", synced.scribbleConfirm.toString())
            repository.updateSetting("haptics_actions_json", synced.serializeActionsJson())
        }
    }

    fun resetHapticsToDefaults() {
        updateHapticsConfig(com.freelauncher.app.ui.util.HapticsConfig())
    }

    fun toggleTelemetryMetric(metricKey: String) {
        val current = _uiState.value.selectedTelemetryMetrics.toMutableList()
        if (metricKey in current) {
            if (current.size > 1) current.remove(metricKey)
        } else {
            current.add(metricKey)
        }
        _uiState.update { it.copy(selectedTelemetryMetrics = current) }
        viewModelScope.launch { repository.updateSetting("selected_telemetry_metrics", current.joinToString(",")) }
    }

    fun setAutoLaunchSingleAllAppsMatch(enabled: Boolean) {
        _uiState.update { it.copy(autoLaunchSingleAllAppsMatch = enabled) }
        viewModelScope.launch { repository.updateSetting("auto_launch_single_all_apps_match", enabled.toString()) }
    }

    fun setAutoAiCategorizeNewApps(enabled: Boolean) {
        _uiState.update { it.copy(autoAiCategorizeNewApps = enabled) }
        viewModelScope.launch { repository.updateSetting("auto_ai_categorize_new_apps", enabled.toString()) }
    }

    fun clearAiCategorizationStatus() {
        _uiState.update { it.copy(aiCategorizationStatus = null) }
    }

    fun runGeminiSmartCategorization(onlyUncategorized: Boolean = false) {
        val currentState = _uiState.value
        val key = currentState.geminiApiKey.trim()
        if (key.isBlank()) {
            _uiState.update {
                it.copy(aiCategorizationStatus = "Add your Gemini API key first to use AI Smart Categorization")
            }
            return
        }
        if (currentState.isAiCategorizingApps) return

        _uiState.update { it.copy(isAiCategorizingApps = true, aiCategorizationStatus = null) }
        viewModelScope.launch {
            val existingOverrides = repository.getAppCategoryOverrides()
            val allApps = currentState.installedApps
            val targetApps = if (onlyUncategorized) {
                allApps.filter { app ->
                    app.packageName !in existingOverrides &&
                        (app.categoryId == "TOOLS" || app.categoryId.isBlank())
                }
            } else {
                allApps
            }

            if (targetApps.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isAiCategorizingApps = false,
                        aiCategorizationStatus = "All apps are already categorized"
                    )
                }
                return@launch
            }

            val result = com.freelauncher.app.data.service.GeminiService.categorizeAppsWithGemini(
                apiKey = key,
                apps = targetApps,
                categories = currentState.categories
            )

            if (result.assignments.isNotEmpty()) {
                val merged = existingOverrides.toMutableMap().apply { putAll(result.assignments) }
                repository.saveAppCategoryOverrides(merged)
                refreshApps(forceRefresh = false)
                _uiState.update {
                    it.copy(
                        isAiCategorizingApps = false,
                        geminiKeyStatus = "valid",
                        aiCategorizationStatus = "Smart sorted ${result.categorizedCount} apps with Gemini AI"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isAiCategorizingApps = false,
                        aiCategorizationStatus = result.errorMessage ?: "Could not categorize apps. Check API key & internet."
                    )
                }
            }
        }
    }

    fun runGeminiIconPackAssistant() {
        val currentState = _uiState.value
        val key = currentState.geminiApiKey.trim()
        if (key.isBlank()) {
            _uiState.update {
                it.copy(aiIconStatus = "Add your Gemini API key in Settings -> AI & Gemini first")
            }
            return
        }
        if (currentState.isAnalyzingAiIcons) return

        val allApps = currentState.installedApps
        val activePack = currentState.selectedIconPackPackage
        val unthemedApps = allApps.filter { app ->
            app.packageName !in currentState.customAppIcons &&
                !iconPackManager.isAppThemedInPack(app.packageName, activePack)
        }
        if (unthemedApps.isEmpty()) {
            _uiState.update {
                it.copy(aiIconStatus = "All ${allApps.size} icons are already themed!")
            }
            return
        }

        _uiState.update { it.copy(isAnalyzingAiIcons = true, aiIconStatus = "Analyzing icon pack palette...") }
        viewModelScope.launch {
            try {
                val style = com.freelauncher.app.data.service.GeminiIconAssistant.analyzeActiveIconPack(
                    iconPackManager = iconPackManager,
                    packPackage = activePack,
                    installedApps = allApps
                )
                val packLabel = currentState.installedIconPacks.find { it.packageName == activePack }?.name ?: "Active Theme"
                _uiState.update {
                    it.copy(aiIconStatus = "Designing matching icons for ${unthemedApps.size} unthemed apps...")
                }
                val newRecipes = com.freelauncher.app.data.service.GeminiIconAssistant.generateMatchingIconsForUnthemed(
                    apiKey = key,
                    packName = packLabel,
                    analysis = style
                )
                val merged = currentState.aiIconRecipes.toMutableMap().apply {
                    putAll(newRecipes)
                }
                iconPackManager.setAiIconRecipes(merged)
                repository.updateSetting(
                    "ai_icon_recipes_json",
                    com.freelauncher.app.data.service.GeminiIconAssistant.serializeRecipes(merged)
                )
                _uiState.update {
                    it.copy(
                        aiIconRecipes = merged,
                        isAnalyzingAiIcons = false,
                        aiIconStatus = "Styled ${newRecipes.size} unthemed icons to match $packLabel"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isAnalyzingAiIcons = false,
                        aiIconStatus = "Icon Assistant error: ${e.message ?: "Check internet or API key"}"
                    )
                }
            }
        }
    }

    fun clearAiIconRecipes() {
        iconPackManager.setAiIconRecipes(emptyMap())
        _uiState.update {
            it.copy(
                aiIconRecipes = emptyMap(),
                aiIconStatus = "Cleared Gemini-generated icon styles"
            )
        }
        viewModelScope.launch {
            repository.updateSetting("ai_icon_recipes_json", "")
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            launcherAppsService?.unregisterCallback(launcherAppsCallback)
        } catch (_: Throwable) {}
        scribbleRecognizer.close()
        mediaSessionManager.release()
        weatherJob?.cancel()
        lockoutJob?.cancel()
        scribbleRecognitionJob?.cancel()
    }
}
