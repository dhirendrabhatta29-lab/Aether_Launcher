package com.freelauncher.app.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import coil.compose.AsyncImage
import com.freelauncher.app.BuildConfig
import com.freelauncher.app.ui.theme.DesignElementStyle
import com.freelauncher.app.ui.theme.LauncherFont
import com.freelauncher.app.ui.theme.LauncherThemeMode
import com.freelauncher.app.ui.theme.LiquidGlassPreset
import com.freelauncher.app.ui.util.LauncherHaptics
import java.io.File
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    currentClockStyle: ClockStyle,
    currentFont: LauncherFont,
    currentTheme: LauncherThemeMode,
    currentWallpaperId: String = "oled_void",
    customWallpaperUri: String? = null,
    userWallpapers: List<com.freelauncher.app.ui.theme.LauncherWallpaper> = emptyList(),
    showGestureHints: Boolean = false,
    showNewsFeed: Boolean = true,
    showTimeAway: Boolean = true,
    showWeatherBatteryGlance: Boolean = false,
    sixAppsScale: Float = 0.9f,
    temperatureUnit: String = "F",
    currentGreeting: String,
    isBiometricLockEnabled: Boolean = false,
    lockMethod: String = "pin",
    customPin: String = "",
    lockedAppPackages: Set<String> = emptySet(),
    onToggleAppLocked: (String) -> Unit = {},
    onClockStyleChanged: (ClockStyle) -> Unit,
    onFontChanged: (LauncherFont) -> Unit,
    onThemeChanged: (LauncherThemeMode) -> Unit,
    onOpenWallpaperPicker: () -> Unit = {},
    onGestureHintsToggled: (Boolean) -> Unit = {},
    onSixAppsScaleChanged: (Float) -> Unit = {},
    onNewsFeedToggled: (Boolean) -> Unit = {},
    onTimeAwayToggled: (Boolean) -> Unit = {},
    enableScribbleSearch: Boolean = true,
    onScribbleSearchToggled: (Boolean) -> Unit = {},
    scribbleSpeedMs: Int = 480,
    onScribbleSpeedChanged: (Int) -> Unit = {},
    enableMindfulPause: Boolean = false,
    onMindfulPauseToggled: (Boolean) -> Unit = {},
    mindfulPauseDurationSec: Int = 5,
    onMindfulPauseDurationChanged: (Int) -> Unit = {},
    onWeatherBatteryGlanceToggled: (Boolean) -> Unit = {},
    onTemperatureUnitChanged: (String) -> Unit = {},
    onGreetingChanged: (String) -> Unit,
    onBiometricLockToggled: (Boolean) -> Unit = {},
    onLockMethodChanged: (String) -> Unit = {},
    onOpenSetPinDialog: () -> Unit = {},
    onOpenCategoryManager: () -> Unit = {},
    onOpenRssManager: () -> Unit,
    onOpenOnboardingGuide: () -> Unit = {},
    onOpenAboutSheet: () -> Unit = {},
    onOpenBackupSheet: () -> Unit = {},
    enableLandscapeMode: Boolean = false,
    onLandscapeModeToggled: (Boolean) -> Unit = {},
    appDrawerStyle: com.freelauncher.app.data.models.AppDrawerStyle = com.freelauncher.app.data.models.AppDrawerStyle.NEO_MINIMAL,
    onAppDrawerStyleChanged: (com.freelauncher.app.data.models.AppDrawerStyle) -> Unit = {},
    iconDisplayMode: com.freelauncher.app.data.models.IconDisplayMode = com.freelauncher.app.data.models.IconDisplayMode.TEXT_ONLY,
    selectedIconPackPackage: String = "",
    installedIconPacks: List<com.freelauncher.app.data.service.IconPackInfo> = emptyList(),
    minimalIconPackConfig: com.freelauncher.app.data.models.MinimalIconPackConfig = com.freelauncher.app.data.models.MinimalIconPackConfig(),
    onIconDisplayModeChanged: (com.freelauncher.app.data.models.IconDisplayMode) -> Unit = {},
    onSelectedIconPackChanged: (String) -> Unit = {},
    onOpenMinimalIconPackCreator: () -> Unit = {},
    hideEverythingOnHome: Boolean = false,
    onHideEverythingOnHomeToggled: (Boolean) -> Unit = {},
    disableSixAppsView: Boolean = false,
    onDisableSixAppsViewToggled: (Boolean) -> Unit = {},
    installedApps: List<com.freelauncher.app.data.models.AppItem> = emptyList(),
    iconPackManager: com.freelauncher.app.data.service.IconPackManager? = null,
    designElementStyle: DesignElementStyle = DesignElementStyle.GLASSMORPHISM,
    liquidGlassPreset: LiquidGlassPreset = LiquidGlassPreset.LIQUID,
    onDesignElementStyleChanged: (DesignElementStyle) -> Unit = {},
    onLiquidGlassPresetChanged: (LiquidGlassPreset) -> Unit = {},
    autoShowKeyboardInAllApps: Boolean = false,
    onAutoShowKeyboardInAllAppsToggled: (Boolean) -> Unit = {},
    smartSwipeFilterEnabled: Boolean = true,
    onSmartSwipeFilterToggled: (Boolean) -> Unit = {},
    onOpenScribbleTuner: () -> Unit = {},
    onOpenPageManager: () -> Unit = {},
    onOpenWidgetsSection: () -> Unit = {},
    onRequestFinderPermissions: () -> Unit = {},
    onRequestRootAccess: () -> Unit = {},
    isRootSearchEnabled: Boolean = false,
    forceLiquidGlassWidgets: Boolean = true,
    onForceLiquidGlassWidgetsToggled: (Boolean) -> Unit = {},
    finderButtonPlacement: String = "bottom_right",
    onFinderButtonPlacementChanged: (String) -> Unit = {},
    autoRecommendQuickApps: Boolean = false,
    onAutoRecommendQuickAppsToggled: (Boolean) -> Unit = {},
    onApplyMostUsedToQuickAccess: () -> Unit = {},
    frostedSectionBackgrounds: Boolean = true,
    onFrostedSectionBackgroundsToggled: (Boolean) -> Unit = {},
    frostIntensity: Float = 0.65f,
    onFrostIntensityChanged: (Float) -> Unit = {},
    onAddHomeWidget: () -> Unit = {},
    autoLaunchSingleScribbleMatch: Boolean = true,
    onAutoLaunchSingleScribbleMatchToggled: (Boolean) -> Unit = {},
    enableSplitNotificationSwipe: Boolean = true,
    onEnableSplitNotificationSwipeToggled: (Boolean) -> Unit = {},
    notificationSplitRatio: Float = 0.5f,
    onNotificationSplitRatioChanged: (Float) -> Unit = {},
    scribbleZoneTopRatio: Float = 0.38f,
    onScribbleZoneTopRatioChanged: (Float) -> Unit = {},
    geminiApiKey: String = "",
    geminiKeyStatus: String = "idle",
    onGeminiApiKeyChanged: (String) -> Unit = {},
    onVerifyGeminiKey: () -> Unit = {},
    enableNiagaraAlphabetSlider: Boolean = true,
    onEnableNiagaraAlphabetSliderToggled: (Boolean) -> Unit = {},
    enableRootDoubleTapSleep: Boolean = true,
    onEnableRootDoubleTapSleepToggled: (Boolean) -> Unit = {},
    showTelemetryHomeWidget: Boolean = false,
    onShowTelemetryHomeWidgetToggled: (Boolean) -> Unit = {},
    clockBackgroundStyle: String = "none",
    onClockBackgroundStyleChanged: (String) -> Unit = {},
    homeQuickIconsStyle: String = "frosted",
    onHomeQuickIconsStyleChanged: (String) -> Unit = {},
    homeQuickIconsSizeDp: Int = 38,
    onHomeQuickIconsSizeDpChanged: (Int) -> Unit = {},
    homeQuickIconKeys: List<String> = listOf("music", "phone"),
    onToggleHomeQuickIcon: (String) -> Unit = {},
    onMoveHomeQuickIcon: (String, Int) -> Unit = { _, _ -> },
    showHomeStickyNote: Boolean = false,
    onShowHomeStickyNoteToggled: (Boolean) -> Unit = {},
    stickyNoteStyle: String = "classy",
    onStickyNoteStyleChanged: (String) -> Unit = {},
    stickyNoteFontPath: String = "",
    onPickStickyNoteFont: () -> Unit = {},
    onResetStickyNoteFont: () -> Unit = {},
    enableLoopingHomeSwipes: Boolean = false,
    onEnableLoopingHomeSwipesToggled: (Boolean) -> Unit = {},
    pageTransitionPreset: String = "metro_smooth",
    onPageTransitionPresetChanged: (String) -> Unit = {},
    animSlideEnabled: Boolean = true,
    onAnimSlideEnabledToggled: (Boolean) -> Unit = {},
    animSlideDurationMs: Int = 480,
    onAnimSlideDurationMsChanged: (Int) -> Unit = {},
    animSlideDistanceFraction: Float = 1.0f,
    onAnimSlideDistanceFractionChanged: (Float) -> Unit = {},
    animFadeEnabled: Boolean = true,
    onAnimFadeEnabledToggled: (Boolean) -> Unit = {},
    animFadeDurationMs: Int = 340,
    onAnimFadeDurationMsChanged: (Int) -> Unit = {},
    animScaleEnabled: Boolean = false,
    onAnimScaleEnabledToggled: (Boolean) -> Unit = {},
    animScaleFactor: Float = 0.96f,
    onAnimScaleFactorChanged: (Float) -> Unit = {},
    animUseSpringPhysics: Boolean = false,
    onAnimUseSpringPhysicsToggled: (Boolean) -> Unit = {},
    animSpringDamping: Float = 0.88f,
    onAnimSpringDampingChanged: (Float) -> Unit = {},
    animSpringStiffness: Float = 170f,
    onAnimSpringStiffnessChanged: (Float) -> Unit = {},
    animWallpaperDurationMs: Int = 440,
    onAnimWallpaperDurationMsChanged: (Int) -> Unit = {},
    uniformSwipeToHomeAnim: Boolean = false,
    onUniformSwipeToHomeAnimToggled: (Boolean) -> Unit = {},
    uniformHomeAnimStyle: String = "fade_zoom",
    onUniformHomeAnimStyleChanged: (String) -> Unit = {},
    enableSamsungPagerCanvas: Boolean = true,
    onEnableSamsungPagerCanvasToggled: (Boolean) -> Unit = {},
    onResetAnimationsToDefaults: () -> Unit = {},
    hapticsConfig: com.freelauncher.app.ui.util.HapticsConfig = com.freelauncher.app.ui.util.HapticsConfig(),
    onUpdateHapticsConfig: (com.freelauncher.app.ui.util.HapticsConfig) -> Unit = {},
    onResetHapticsToDefaults: () -> Unit = {},
    selectedTelemetryMetrics: List<String> = listOf("power", "temp", "ram", "net"),
    onToggleTelemetryMetric: (String) -> Unit = {},
    autoLaunchSingleAllAppsMatch: Boolean = false,
    onAutoLaunchSingleAllAppsMatchToggled: (Boolean) -> Unit = {},
    isAiCategorizingApps: Boolean = false,
    aiCategorizationStatus: String? = null,
    autoAiCategorizeNewApps: Boolean = false,
    onRunGeminiSmartCategorization: (onlyUncategorized: Boolean) -> Unit = {},
    onAutoAiCategorizeNewAppsToggled: (Boolean) -> Unit = {},
    geminiGreetingIntervalMin: Int = 60,
    isRefreshingGeminiGreeting: Boolean = false,
    onGeminiGreetingIntervalChanged: (Int) -> Unit = {},
    onRefreshGeminiGreetingNow: () -> Unit = {},
    homeElementsConfig: com.freelauncher.app.data.models.HomeElementsConfig = com.freelauncher.app.data.models.HomeElementsConfig(),
    onHomeElementsConfigChanged: (com.freelauncher.app.data.models.HomeElementsConfig) -> Unit = {},
    pixelDrawerColumns: Int = 5,
    onPixelDrawerColumnsChanged: (Int) -> Unit = {},
    pixelDrawerIconSizeDp: Int = 52,
    onPixelDrawerIconSizeDpChanged: (Int) -> Unit = {},
    pixelDrawerForceLabels: Boolean = false,
    onPixelDrawerForceLabelsChanged: (Boolean) -> Unit = {},
    developerOptionsUnlocked: Boolean = false,
    onUnlockDeveloperOptions: () -> Unit = {},
    themeAccentPreset: com.freelauncher.app.ui.theme.ThemeAccentPreset = com.freelauncher.app.ui.theme.ThemeAccentPreset.DEFAULT,
    onThemeAccentPresetChanged: (com.freelauncher.app.ui.theme.ThemeAccentPreset) -> Unit = {},
    themeContrastMode: com.freelauncher.app.ui.theme.ThemeContrastMode = com.freelauncher.app.ui.theme.ThemeContrastMode.BALANCED,
    onThemeContrastModeChanged: (com.freelauncher.app.ui.theme.ThemeContrastMode) -> Unit = {},
    finderButtonOffsetYDp: Int = 44,
    onFinderButtonOffsetYDpChanged: (Int) -> Unit = {},
    finderButtonOffsetXDp: Int = 24,
    onFinderButtonOffsetXDpChanged: (Int) -> Unit = {},
    aiIconRecipesCount: Int = 0,
    isAnalyzingAiIcons: Boolean = false,
    aiIconStatus: String? = null,
    onRunGeminiIconAssistant: () -> Unit = {},
    onClearAiIcons: () -> Unit = {},
    rssCompactMode: Boolean = false,
    onRssCompactModeToggled: (Boolean) -> Unit = {},
    rssShowThumbnails: Boolean = true,
    onRssShowThumbnailsToggled: (Boolean) -> Unit = {},
    rssFontScale: Float = 1.0f,
    onRssFontScaleChanged: (Float) -> Unit = {},
    onManualRefreshRss: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var iosFolderScale by remember(context) {
        mutableFloatStateOf(context.getSharedPreferences("ios_drawer", android.content.Context.MODE_PRIVATE).getFloat("folder_scale", 1f).coerceIn(0.8f, 1.3f))
    }
    val previewTime = remember { Date() }
    val pageListStates = remember { mutableStateMapOf<String, androidx.compose.foundation.lazy.LazyListState>() }
    var showIconPackSheet by remember { mutableStateOf(false) }
    var selectedCategory by rememberSaveable { mutableStateOf("index") }
    var selectedSubMenu by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    fun openUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    LaunchedEffect(selectedCategory) {
        selectedSubMenu = null
    }

    // Predictive Back Gesture Physics inside Settings:
    // - On a sub-menu: shows a live preview of the Settings Index underneath as the sub-menu shrinks away
    // - On Settings index: shrinks Settings away to reveal the live Home Screen underneath!
    var subBackProgress by remember { mutableFloatStateOf(0f) }
    var subBackEdge by remember { mutableIntStateOf(0) }
    var rootBackProgress by remember { mutableFloatStateOf(0f) }
    var rootBackEdge by remember { mutableIntStateOf(0) }

    androidx.activity.compose.PredictiveBackHandler(enabled = selectedCategory != "index") { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                subBackProgress = backEvent.progress.coerceIn(0f, 1f)
                subBackEdge = backEvent.swipeEdge
            }
            subBackProgress = 0f
            if (selectedSubMenu != null) {
                selectedSubMenu = null
            } else {
                selectedCategory = "index"
            }
        } catch (_: kotlinx.coroutines.CancellationException) {
            subBackProgress = 0f
        }
    }

    androidx.activity.compose.PredictiveBackHandler(enabled = selectedCategory == "index") { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                rootBackProgress = backEvent.progress.coerceIn(0f, 1f)
                rootBackEdge = backEvent.swipeEdge
            }
            rootBackProgress = 0f
            onDismiss()
        } catch (_: kotlinx.coroutines.CancellationException) {
            rootBackProgress = 0f
        }
    }

    val categoryMeta = remember {
        mapOf(
            "personalization" to ("Themes & Visuals" to "Palettes, Liquid Glass, wallpaper & fonts"),
            "layout" to ("Home Screen" to "Clock style, spacing, greetings, weather & battery"),
            "widgets" to ("Widgets & Glass" to "Grid presets, telemetry, Sticky Notes & Gemini AI"),
            "html_widgets" to ("HTML Widgets" to "Ginko HTML/CSS/JS widgets, visibility & tap apps"),
            "developer" to ("Developer Options" to "Motion engine, haptics & drawer overrides"),
            "animations" to ("Motion & Transitions" to "Samsung canvas, Windows Metro & response curves"),
            "app_screen_styles" to ("App Drawer" to "Neo Minimal, iOS Library, Pixel Grid & search"),
            "apps" to ("Apps & Icons" to "Icon packs, categories, Quick Access & Finder"),
            "gestures" to ("Gestures & Ink" to "Navigation map, split shade & scribble"),
            "haptics" to ("Haptics & Tactile" to "Per-action vibration profiles & intensity"),
            "focus" to ("Focus & Security" to "Per-app lock, PIN, biometrics & mindful pause"),
            "feeds" to ("News & Reader" to "RSS sources & native article view"),
            "backup" to ("Backup & Restore" to "Export & import launcher configuration JSON"),
            "about" to ("About Aether" to "Build info, source repository & credits")
        )
    }
    val subMenuMeta = remember {
        mapOf(
            "layout_clock" to ("Clock Style & Surface" to "Clock typography, glass surface & presets"),
            "layout_elements" to ("Home Elements & Free Grid" to "Clock, BS Date, Weather, Actions & Greeting"),
            "layout_quick_actions" to ("Quick Action Shortcuts" to "Pin built-in tools & installed apps"),
            "layout_greetings" to ("Greetings & Quotes" to "Dynamic, Literary & Gemini AI greetings"),
            "layout_finder_pill" to ("Finder Search Pill" to "Home pill placement & margin offsets"),
            "layout_display" to ("Display, Pages & Interaction" to "Wallpaper zoom, sleep & page arrangement"),
            "anim_canvas" to ("Continuous Canvas" to "OneUI horizontal strip & looping swipes"),
            "anim_curves" to ("Transition Curves" to "Windows Metro & spring response presets"),
            "anim_layers" to ("Motion Layers & Reset" to "Slide, fade, scale & spring physics"),
            "apps_icons" to ("App Icons & Packs" to "Icon display modes, packs & drawer behavior"),
            "apps_quick" to ("Quick Access & Scale" to "Most-used recommendations & 6-apps slot size"),
            "apps_finder" to ("OneUI Finder & Root" to "Global search permissions & root shell access")
        )
    }
    Box(modifier = Modifier.fillMaxSize()) {
        val activeProgress = if (selectedCategory == "index") rootBackProgress else subBackProgress
        val activeEdge = if (selectedCategory == "index") rootBackEdge else subBackEdge
        val cs = MaterialTheme.colorScheme
        val isDarkSurface = cs.background.luminance() < 0.5f
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (activeProgress > 0.001f) {
                        val s = 1f - (activeProgress * 0.14f)
                        scaleX = s
                        scaleY = s
                        val dir = if (activeEdge == 0) 1f else -1f
                        translationX = dir * activeProgress * 92f
                        alpha = 1f - (activeProgress * 0.18f)
                        shape = RoundedCornerShape((activeProgress * 32f).dp)
                        clip = true
                    }
                },
            color = if (isDarkSurface) Color(0xF5050608) else cs.surface.copy(alpha = 0.96f),
            contentColor = cs.onBackground
        ) {
            AnimatedContent(
                targetState = selectedCategory to selectedSubMenu,
                transitionSpec = {
                    val fromDepth = when {
                        initialState.first == "index" -> 0
                        initialState.second == null -> 1
                        else -> 2
                    }
                    val toDepth = when {
                        targetState.first == "index" -> 0
                        targetState.second == null -> 1
                        else -> 2
                    }
                    val forward = toDepth >= fromDepth
                    val navEasing = androidx.compose.animation.core.CubicBezierEasing(0.20f, 0.0f, 0.0f, 1.0f)
                    if (forward) {
                        (androidx.compose.animation.slideInHorizontally(tween(240, easing = navEasing)) { (it * 0.14f).toInt() } +
                            fadeIn(tween(200, easing = navEasing))) togetherWith
                            (androidx.compose.animation.slideOutHorizontally(tween(220, easing = navEasing)) { -(it * 0.06f).toInt() } +
                                fadeOut(tween(170, easing = navEasing)))
                    } else {
                        (androidx.compose.animation.slideInHorizontally(tween(240, easing = navEasing)) { -(it * 0.10f).toInt() } +
                            fadeIn(tween(200, easing = navEasing))) togetherWith
                            (androidx.compose.animation.slideOutHorizontally(tween(220, easing = navEasing)) { (it * 0.12f).toInt() } +
                                fadeOut(tween(170, easing = navEasing)))
                    }
                },
                label = "orion_settings_page_transition"
            ) { (activeCat, activeSub) ->
            val activeOrionStyle = remember(activeCat) { orionCategoryStyleFor(activeCat) }
            val activeTitle = subMenuMeta[activeSub]?.first ?: categoryMeta[activeCat]?.first ?: "Settings"
            val activeSubtitle = subMenuMeta[activeSub]?.second ?: categoryMeta[activeCat]?.second ?: "Tune your launcher"
            val pageListState = pageListStates.getOrPut("$activeCat/${activeSub ?: ""}") {
                androidx.compose.foundation.lazy.LazyListState()
            }
            CompositionLocalProvider(LocalOrionAccent provides activeOrionStyle.color) {
            LazyColumn(
                state = pageListState,
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding(),
                contentPadding = PaddingValues(
                    top = if (activeCat == "index") 14.dp else 0.dp,
                    bottom = 52.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Orion-Store Adaptive Header (Hub title vs Edge-to-Edge Subpage Tinted Hero)
                item(key = "metro_header") {
                    if (activeCat == "index") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(start = 20.dp, end = 18.dp, top = 4.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            var devTapCount by remember { mutableIntStateOf(0) }
                            var lastDevTapMs by remember { mutableLongStateOf(0L) }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        val now = System.currentTimeMillis()
                                        if (developerOptionsUnlocked) {
                                            LauncherHaptics.playClick(context)
                                            selectedCategory = "developer"
                                        } else {
                                            devTapCount = if (now - lastDevTapMs <= 1800L) devTapCount + 1 else 1
                                            lastDevTapMs = now
                                            val remaining = (5 - devTapCount).coerceAtLeast(0)
                                            if (remaining == 0) {
                                                devTapCount = 0
                                                LauncherHaptics.playClick(context)
                                                onUnlockDeveloperOptions()
                                                android.widget.Toast.makeText(context, "Developer Options unlocked", android.widget.Toast.LENGTH_SHORT).show()
                                                selectedCategory = "developer"
                                            } else if (devTapCount >= 2) {
                                                android.widget.Toast.makeText(context, "$remaining more tap(s) for Developer Options", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                            ) {
                                Text(
                                    text = "Settings",
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontSize = 34.sp,
                                        fontWeight = FontWeight.Normal,
                                        letterSpacing = (-0.6).sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Aether Launcher v${BuildConfig.VERSION_NAME} · ${installedApps.size} apps",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                onClick = {
                                    LauncherHaptics.playTick(context)
                                    onDismiss()
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("close_settings_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close Settings",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        OrionPageHero(
                            style = activeOrionStyle,
                            title = activeTitle,
                            subtitle = activeSubtitle,
                            parentBreadcrumb = if (activeSub != null) categoryMeta[activeCat]?.first else null,
                            onBack = {
                                if (activeSub != null) {
                                    selectedSubMenu = null
                                } else {
                                    selectedCategory = "index"
                                }
                            },
                            onClose = onDismiss
                        )
                    }
                }

                // -------------------------------------------------------------
                // HOMEPAGE INDEX PAGE (REVAMPED BENTO + DEEP SEARCH + SECTIONS)
                // -------------------------------------------------------------
                if (activeCat == "index") {
                    // Search Bar (searches both categories and individual settings!)
                    item(key = "search_settings_bar") {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = if (isDarkSurface) Color(0xFF12141A) else cs.surfaceContainerHigh,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search Settings",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 15.sp
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    decorationBox = { inner ->
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "Search settings, clocks, gestures, locks...",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f)
                                            )
                                        }
                                        inner()
                                    }
                                )
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear",
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Orion-Store Quick Toggles (2-column morphing pills)
                    if (searchQuery.isBlank()) {
                        item(key = "orion_quick_toggles") {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OrionSectionLabel(title = "Quick toggles")
                                val quickRows = listOf(
                                    listOf(
                                        Triple("Scribble", Icons.Outlined.Draw, enableScribbleSearch) to { onScribbleSearchToggled(!enableScribbleSearch) },
                                        Triple("BS Date", Icons.Outlined.CalendarMonth, homeElementsConfig.useBikramSambatDate) to {
                                            onHomeElementsConfigChanged(homeElementsConfig.copy(useBikramSambatDate = !homeElementsConfig.useBikramSambatDate))
                                        }
                                    ),
                                    listOf(
                                        Triple("Free Grid", Icons.Outlined.GridView, homeElementsConfig.freeGridEnabled) to {
                                            onHomeElementsConfigChanged(homeElementsConfig.copy(freeGridEnabled = !homeElementsConfig.freeGridEnabled))
                                        },
                                        Triple("Sticky Note", Icons.Outlined.StickyNote2, showHomeStickyNote) to {
                                            onShowHomeStickyNoteToggled(!showHomeStickyNote)
                                        }
                                    ),
                                    listOf(
                                        Triple("News Feed", Icons.Outlined.Newspaper, showNewsFeed) to {
                                            onNewsFeedToggled(!showNewsFeed)
                                        },
                                        Triple("Double-Tap", Icons.Outlined.Bedtime, enableRootDoubleTapSleep) to {
                                            onEnableRootDoubleTapSleepToggled(!enableRootDoubleTapSleep)
                                        }
                                    )
                                )
                                quickRows.forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        row.forEach { (meta, action) ->
                                            val (label, icon, checked) = meta
                                            val stateText = if (label == "Double-Tap") {
                                                if (checked) "Sleep on" else "Off"
                                            } else null
                                            OrionQuickTile(
                                                icon = icon,
                                                label = label,
                                                checked = checked,
                                                stateLabel = stateText,
                                                modifier = Modifier.weight(1f),
                                                onClick = action
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "settings_metro_categories") {
                        data class SettingsNavItem(
                            val key: String,
                            val title: String,
                            val description: String,
                            val icon: ImageVector,
                            val tint: Color,
                            val statusChip: String? = null
                        )
                        data class DeepSettingShortcut(
                            val title: String,
                            val categoryKey: String,
                            val categoryLabel: String,
                            val keywords: String
                        )

                        LaunchedEffect(Unit) {
                            com.freelauncher.app.data.service.HtmlWidgetStore.ensureLoaded(context)
                        }
                        val allHtmlWidgets by com.freelauncher.app.data.service.HtmlWidgetStore.widgets.collectAsState()
                        val visibleHtmlCount = allHtmlWidgets.count { it.showInSelector }

                        val deepShortcuts = remember {
                            listOf(
                                DeepSettingShortcut("HTML Widgets (Ginko) — Custom HTML/CSS/JS", "html_widgets", "HTML Widgets", "html ginko custom widget css js webview tap app"),
                                DeepSettingShortcut("Color Theme (Catppuccin, Nord, OLED)", "personalization", "Themes & Visuals", "theme dark oled catppuccin nord pastel"),
                                DeepSettingShortcut("Wallpaper, Dim & Tint", "personalization", "Themes & Visuals", "wallpaper lockscreen dim blur tint background"),
                                DeepSettingShortcut("Design Elements & Liquid Glass", "personalization", "Themes & Visuals", "liquid glass blur frost material"),
                                DeepSettingShortcut("System Font & Typography", "personalization", "Themes & Visuals", "font typography mono serif"),
                                DeepSettingShortcut("Home Clock Styles (XOS 3D Bubble, Swiss...)", "layout", "Home Screen", "clock style xos kwgt bubble swiss flip analog"),
                                DeepSettingShortcut("Independent Home Elements & Spacing", "layout", "Home Screen", "home elements clock date weather battery quick actions spacing greeting"),
                                DeepSettingShortcut("Contextual & Gemini AI Greetings", "layout", "Home Screen", "greeting gemini literary interval auto update"),
                                DeepSettingShortcut("Widgets Grid, Glass, Telemetry & Sticky Note", "widgets", "Widgets & Glass", "widgets calendar weather battery telemetry sticky note grid glass"),
                                DeepSettingShortcut("Gemini API Key & Smart Features", "widgets", "Widgets & Glass", "gemini api key ai"),
                                DeepSettingShortcut("Pixel Drawer Grid & Icon Size (3–7 cols)", "app_screen_styles", "App Screen Styles", "pixel drawer columns grid icon size labels"),
                                DeepSettingShortcut("Samsung OneUI Canvas & Metro Swipes", "animations", "Motion & Transitions", "samsung canvas windows metro animations transitions loop spring"),
                                DeepSettingShortcut("Uniform Swipe-to-Home Animation", "animations", "Motion & Transitions", "uniform swipe home zoom"),
                                DeepSettingShortcut("App Drawer Style (iOS Library / Pixel / Neo)", "app_screen_styles", "App Drawer", "app screen drawer ios pixel neo minimal alphabet"),
                                DeepSettingShortcut("Icon Pack, Icon Style & Drawer Search", "apps", "Apps & Icons", "icon pack monogram custom icon auto launch"),
                                DeepSettingShortcut("Edit App Categories & AI Categorize", "apps", "Apps & Icons", "category folder smart categorize"),
                                DeepSettingShortcut("Quick Access (6 Pinned Apps)", "apps", "Apps & Icons", "quick access pinned scale most used"),
                                DeepSettingShortcut("Finder Index Permissions & Root (su)", "apps", "Apps & Icons", "finder contacts calendar files root su"),
                                DeepSettingShortcut("Scribble to Search & Apple Pencil Tuner", "gestures", "Gestures & Ink", "scribble draw ink pencil brush animation speed"),
                                DeepSettingShortcut("Split Notification Shade & Spatial Pages", "gestures", "Gestures & Ink", "split notification control shade page manager swipe"),
                                DeepSettingShortcut("Master & Per-Action Haptics Engine", "haptics", "Haptics & Tactile", "haptic vibration tactile strength click scroll"),
                                DeepSettingShortcut("RSS News Feeds & Reader", "feeds", "News & Reader", "rss news feed article"),
                                DeepSettingShortcut("App Lock, PIN, Biometrics & Mindful Pause", "focus", "Focus & Security", "lock app pin biometric mindful breathing pause time away"),
                                DeepSettingShortcut("Export / Import Backup JSON", "backup", "Backup & Restore", "backup export import restore json"),
                                DeepSettingShortcut("Gesture Guide & Onboarding", "onboarding", "System", "onboarding guide tutorial welcome"),
                                DeepSettingShortcut("Version, Source Repo & Updates", "about", "About Aether", "about version github updates")
                            )
                        }

                        val groups = listOf(
                            "LOOK & FEEL" to listOf(
                                SettingsNavItem("personalization", "Themes & Visuals", "Themes, wallpaper, Liquid Glass & typography", Icons.Outlined.Palette, Color(0xFF7C3AED), currentTheme.displayName),
                                SettingsNavItem("layout", "Home Screen", "Clock, quick actions, glance & search pill", Icons.Outlined.Schedule, Color(0xFF0EA5E9), currentClockStyle.displayName),
                                SettingsNavItem("html_widgets", "HTML Widgets", "Ginko custom HTML/CSS/JS widgets & tap apps", Icons.Outlined.Code, Color(0xFF06B6D4), "$visibleHtmlCount active"),
                                SettingsNavItem("widgets", "Widgets & Glass", "100×100 widget grid, Sticky Notes, telemetry & AI", Icons.Outlined.Widgets, Color(0xFF3B82F6), "100×100 Grid")
                            ),
                            "APPS & DRAWER" to listOf(
                                SettingsNavItem("app_screen_styles", "App Screen Styles", "Neo Minimal, iOS Library, Pixel Grid (3–7 cols) & search bar", Icons.Outlined.ViewModule, Color(0xFF10B981), appDrawerStyle.displayName),
                                SettingsNavItem("apps", "Apps, Icons & Finder", "Themed icons, packs, Quick Access & search", Icons.Outlined.Apps, Color(0xFF3B82F6), if (selectedIconPackPackage.isNotBlank()) "Pack Active" else null),
                                SettingsNavItem("power_suite", "Performance & Power Suite", "Frame monitor, ART optimizer, Smart Freeze & link router", Icons.Outlined.Bolt, Color(0xFF06B6D4))
                            ),
                            "INTERACTION" to listOf(
                                SettingsNavItem("gestures", "Gestures & Scribble", "Spatial page manager, split shade & ink tuner", Icons.Outlined.TouchApp, Color(0xFFF59E0B), if (enableScribbleSearch) "Scribble On" else null)
                            ),
                            "WELLBEING & CONTENT" to listOf(
                                SettingsNavItem("focus", "Focus & Security", "Per-app lock, PIN, biometrics & mindful breathing", Icons.Outlined.Lock, Color(0xFFEF4444), if (lockedAppPackages.isNotEmpty()) "${lockedAppPackages.size} locked" else null),
                                SettingsNavItem("feeds", "News Feeds & Reader", "RSS feeds & distraction-free reader", Icons.Outlined.Newspaper, Color(0xFF14B8A6), if (showNewsFeed) "Enabled" else "Hidden")
                            ),
                            "SYSTEM & DATA" to buildList {
                                add(SettingsNavItem("backup", "Backup & Restore", "Export or import launcher configuration JSON", Icons.Outlined.Backup, Color(0xFF6366F1)))
                                add(SettingsNavItem("onboarding", "Gesture Guide", "Spatial navigation walkthrough & tips", Icons.Outlined.Explore, Color(0xFF8B5CF6)))
                                if (developerOptionsUnlocked) {
                                    add(SettingsNavItem("developer", "Developer Options", "Motion curves, haptic motor & drawer overrides", Icons.Outlined.Code, Color(0xFF06B6D4)))
                                }
                                add(SettingsNavItem("about", "About Aether", "Version ${BuildConfig.VERSION_NAME}, repo & credits", Icons.Outlined.Info, Color(0xFF64748B)))
                            }
                        )

                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            if (searchQuery.isNotBlank()) {
                                val matchingDeep = deepShortcuts.filter {
                                    it.title.contains(searchQuery, ignoreCase = true) ||
                                        it.keywords.contains(searchQuery, ignoreCase = true) ||
                                        it.categoryLabel.contains(searchQuery, ignoreCase = true)
                                }
                                if (matchingDeep.isNotEmpty()) {
                                    OrionSection(title = "Matching Settings (${matchingDeep.size})") {
                                        matchingDeep.forEach { shortcut ->
                                            val catStyle = orionCategoryStyleFor(shortcut.categoryKey)
                                            OrionActionRow(
                                                icon = catStyle.icon,
                                                title = shortcut.title,
                                                subtitle = "in ${shortcut.categoryLabel}",
                                                tint = catStyle.color,
                                                onClick = {
                                                    if (shortcut.categoryKey == "onboarding") {
                                                        onOpenOnboardingGuide()
                                                    } else {
                                                        selectedCategory = shortcut.categoryKey
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            if (searchQuery.isBlank()) {
                                OrionSectionLabel(title = "Everything else")
                                val cs = MaterialTheme.colorScheme
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    // Hero card: Home Screen
                                    OrionBentoCard(
                                        title = "Home Screen",
                                        description = "Clock, quick actions, glance & search pill",
                                        icon = Icons.Outlined.Schedule,
                                        accentColor = Color(0xFF3B82F6),
                                        lobes = 9,
                                        badge = currentClockStyle.displayName,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(146.dp)
                                            .testTag("settings_category_layout"),
                                        footerContent = {
                                            Text(
                                                text = "${homeQuickIconKeys.size} quick actions · ${if (homeElementsConfig.freeGridEnabled) "Free Grid" else "Preset"}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = LocalContentColor.current.copy(alpha = 0.82f)
                                            )
                                        },
                                        onClick = { selectedCategory = "layout" }
                                    )

                                    // Asymmetric row: Tall Themes & Visuals + Stacked HTML Widgets / Widgets & Glass
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(264.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OrionBentoCard(
                                            title = "Look & feel",
                                            description = "Theme, font & glass",
                                            icon = Icons.Outlined.Palette,
                                            accentColor = Color(0xFFA855F7),
                                            lobes = 8,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .testTag("settings_category_personalization"),
                                            footerContent = {
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy((-7).dp)) {
                                                        listOf(cs.primary, cs.secondary, cs.tertiary).forEach { swatch ->
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(26.dp)
                                                                    .clip(CircleShape)
                                                                    .background(cs.surface)
                                                                    .padding(2.dp)
                                                                    .clip(CircleShape)
                                                                    .background(swatch)
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = "${currentFont.displayName} · ${currentTheme.displayName}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = LocalContentColor.current.copy(alpha = 0.82f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            },
                                            onClick = { selectedCategory = "personalization" }
                                        )
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OrionBentoCard(
                                                title = "HTML Widgets",
                                                description = null,
                                                icon = Icons.Outlined.Code,
                                                accentColor = Color(0xFF06B6D4),
                                                lobes = 6,
                                                compact = true,
                                                badge = "$visibleHtmlCount",
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .weight(1f)
                                                    .testTag("settings_category_html_widgets"),
                                                onClick = { selectedCategory = "html_widgets" }
                                            )
                                            OrionBentoCard(
                                                title = "Widgets",
                                                description = null,
                                                icon = Icons.Outlined.Widgets,
                                                accentColor = Color(0xFFF97316),
                                                lobes = 10,
                                                compact = true,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .weight(1f)
                                                    .testTag("settings_category_widgets"),
                                                onClick = { selectedCategory = "widgets" }
                                            )
                                        }
                                    }

                                    // 2-col row: App Drawer + Apps & Icons
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(132.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OrionBentoCard(
                                            title = "App Drawer",
                                            description = null,
                                            icon = Icons.Outlined.ViewModule,
                                            accentColor = Color(0xFF10B981),
                                            lobes = 4,
                                            compact = true,
                                            badge = when (appDrawerStyle) {
                                                com.freelauncher.app.data.models.AppDrawerStyle.IOS_LIBRARY -> "iOS"
                                                com.freelauncher.app.data.models.AppDrawerStyle.PIXEL_DRAWER -> "Pixel"
                                                com.freelauncher.app.data.models.AppDrawerStyle.CLASSIC -> "Classic"
                                                else -> "Neo"
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .testTag("settings_category_app_screen_styles"),
                                            onClick = { selectedCategory = "app_screen_styles" }
                                        )
                                        OrionBentoCard(
                                            title = "Apps & Icons",
                                            description = null,
                                            icon = Icons.Outlined.Apps,
                                            accentColor = Color(0xFF6366F1),
                                            lobes = 6,
                                            compact = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .testTag("settings_category_apps"),
                                            onClick = { selectedCategory = "apps" }
                                        )
                                    }

                                    // Full-width: Gestures & Scribble
                                    OrionBentoCard(
                                        title = "Gestures & Scribble",
                                        description = "Spatial page manager, split shade & ink tuner",
                                        icon = Icons.Outlined.TouchApp,
                                        accentColor = Color(0xFFF59E0B),
                                        lobes = 8,
                                        badge = if (enableScribbleSearch) "Scribble On" else null,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(132.dp)
                                            .testTag("settings_category_gestures"),
                                        onClick = { selectedCategory = "gestures" }
                                    )

                                    // 2-col row: Focus & Security + News & Reader
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(130.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OrionBentoCard(
                                            title = "Security",
                                            description = null,
                                            icon = Icons.Outlined.Lock,
                                            accentColor = Color(0xFFEC4899),
                                            lobes = 9,
                                            compact = true,
                                            badge = if (lockedAppPackages.isNotEmpty()) "${lockedAppPackages.size}" else null,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .testTag("settings_category_focus"),
                                            onClick = { selectedCategory = "focus" }
                                        )
                                        OrionBentoCard(
                                            title = "News",
                                            description = null,
                                            icon = Icons.Outlined.Newspaper,
                                            accentColor = Color(0xFF14B8A6),
                                            lobes = 5,
                                            compact = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .testTag("settings_category_feeds"),
                                            onClick = { selectedCategory = "feeds" }
                                        )
                                    }

                                    // 2-col row: Power Suite + Backup & Restore
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(126.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OrionBentoCard(
                                            title = "Power Suite",
                                            description = null,
                                            icon = Icons.Outlined.Bolt,
                                            accentColor = Color(0xFF0EA5E9),
                                            lobes = 7,
                                            compact = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .testTag("settings_category_power_suite"),
                                            onClick = { selectedCategory = "power_suite" }
                                        )
                                        OrionBentoCard(
                                            title = "Backup",
                                            description = null,
                                            icon = Icons.Outlined.Backup,
                                            accentColor = Color(0xFFD946EF),
                                            lobes = 6,
                                            compact = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .testTag("settings_category_backup"),
                                            onClick = { selectedCategory = "backup" }
                                        )
                                    }

                                    // 2-col row: Gesture Guide + About
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(118.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OrionBentoCard(
                                            title = "Guide",
                                            description = null,
                                            icon = Icons.Outlined.Explore,
                                            accentColor = Color(0xFF8B5CF6),
                                            lobes = 4,
                                            compact = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                            onClick = { onOpenOnboardingGuide() }
                                        )
                                        OrionBentoCard(
                                            title = "About",
                                            description = null,
                                            icon = Icons.Outlined.Info,
                                            accentColor = Color(0xFF64748B),
                                            lobes = 8,
                                            compact = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .testTag("settings_category_about"),
                                            onClick = { selectedCategory = "about" }
                                        )
                                    }

                                    if (developerOptionsUnlocked) {
                                        OrionBentoCard(
                                            title = "Developer Options",
                                            description = "Motion curves, haptic motor & drawer overrides",
                                            icon = Icons.Outlined.Code,
                                            accentColor = Color(0xFFEAB308),
                                            lobes = 10,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(112.dp)
                                                .testTag("settings_category_developer"),
                                            onClick = { selectedCategory = "developer" }
                                        )
                                    }
                                }
                            } else {
                                var anyGroupMatched = false
                                groups.forEach { (sectionTitle, itemsInGroup) ->
                                    val filtered = itemsInGroup.filter {
                                        it.title.contains(searchQuery, ignoreCase = true) ||
                                            it.description.contains(searchQuery, ignoreCase = true) ||
                                            (it.statusChip?.contains(searchQuery, ignoreCase = true) == true)
                                    }

                                    if (filtered.isNotEmpty()) {
                                        anyGroupMatched = true
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            MetroSectionHeader(title = sectionTitle)
                                            MaterialYouCard {
                                                Column {
                                                    filtered.forEachIndexed { idx, item ->
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clickable {
                                                                    LauncherHaptics.playClick(context)
                                                                    if (item.key == "onboarding") {
                                                                        onOpenOnboardingGuide()
                                                                    } else {
                                                                        selectedCategory = item.key
                                                                    }
                                                                }
                                                                .padding(horizontal = 14.dp, vertical = 13.dp)
                                                                .testTag("settings_category_${item.key}"),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(38.dp)
                                                                    .clip(OrionScallopShape(6))
                                                                    .background(item.tint.copy(alpha = 0.16f)),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    imageVector = item.icon,
                                                                    contentDescription = null,
                                                                    tint = item.tint,
                                                                    modifier = Modifier.size(19.dp)
                                                                )
                                                            }
                                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                Text(
                                                                    text = item.title,
                                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                                                                    color = MaterialTheme.colorScheme.onSurface,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Text(
                                                                    text = item.description,
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = MaterialTheme.colorScheme.secondary,
                                                                    maxLines = 2,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                            if (!item.statusChip.isNullOrBlank()) {
                                                                Surface(
                                                                    shape = RoundedCornerShape(8.dp),
                                                                    color = item.tint.copy(alpha = 0.12f),
                                                                    modifier = Modifier.widthIn(max = 108.dp)
                                                                ) {
                                                                    Text(
                                                                        text = item.statusChip,
                                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium, fontSize = 10.sp),
                                                                        color = item.tint,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                                    )
                                                                }
                                                            }
                                                            Icon(
                                                                imageVector = Icons.Outlined.ChevronRight,
                                                                contentDescription = "Open ${item.title}",
                                                                tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                        if (idx < filtered.lastIndex) {
                                                            OrionDivider()
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (!anyGroupMatched && deepShortcuts.none {
                                        it.title.contains(searchQuery, ignoreCase = true) ||
                                            it.keywords.contains(searchQuery, ignoreCase = true) ||
                                            it.categoryLabel.contains(searchQuery, ignoreCase = true)
                                    }) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "No settings match \"$searchQuery\"",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // -------------------------------------------------------------
                // 1. PERSONALIZATION SUB-PAGE
                // -------------------------------------------------------------
                if (activeCat == "personalization") {
                    item(key = "page_personalization") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            ThemesStudioPanel(
                                currentTheme = currentTheme,
                                accentPreset = themeAccentPreset,
                                contrastMode = themeContrastMode,
                                designElementStyle = designElementStyle,
                                liquidGlassPreset = liquidGlassPreset,
                                onThemeChanged = onThemeChanged,
                                onAccentPresetChanged = onThemeAccentPresetChanged,
                                onContrastModeChanged = onThemeContrastModeChanged,
                                onDesignElementStyleChanged = onDesignElementStyleChanged,
                                onLiquidGlassPresetChanged = onLiquidGlassPresetChanged
                            )

                            // Section: Wallpaper Selector
                            MetroSectionHeader(title = "WALLPAPER & BACKGROUND")
                            MaterialYouCard {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val currentWp = remember(currentWallpaperId, userWallpapers) {
                                        userWallpapers.find { it.id == currentWallpaperId }
                                            ?: com.freelauncher.app.ui.theme.LauncherWallpaper.getById(currentWallpaperId)
                                    }

                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                                RoundedCornerShape(14.dp)
                                            )
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onOpenWallpaperPicker()
                                            }
                                            .testTag("settings_open_wallpaper_picker"),
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(width = 46.dp, height = 46.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .border(
                                                            1.dp,
                                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                                            RoundedCornerShape(10.dp)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (currentWallpaperId == "custom_gallery" && !customWallpaperUri.isNullOrBlank()) {
                                                        AsyncImage(
                                                            model = File(customWallpaperUri),
                                                            contentDescription = "Custom Wallpaper",
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .background(currentWp.brush)
                                                        )
                                                    }
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = if (currentWallpaperId == "custom_gallery" && !customWallpaperUri.isNullOrBlank()) "Custom Phone Wallpaper" else currentWp.name,
                                                        style = MaterialTheme.typography.titleMedium.copy(
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = if (currentWallpaperId == "custom_gallery" && !customWallpaperUri.isNullOrBlank()) "Personal photo from device gallery" else currentWp.subtitle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.secondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }

                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                                contentDescription = "Open Wallpaper Picker",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Section: Typography
                            MetroSectionHeader(title = "SYSTEM TYPOGRAPHY & FONT")
                            MaterialYouCard {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        LauncherFont.entries.forEach { font ->
                                            val isSelected = font == currentFont
                                            OrionChoiceSlot(
                                                selected = isSelected,
                                                onClick = { onFontChanged(font) },
                                                label = {
                                                    Text(
                                                        text = font.displayName,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                        )
                                                    )
                                                },
                                                leadingIcon = if (isSelected) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                } else null,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // -------------------------------------------------------------
                // 2. HOME SCREEN SUB-PAGE (INDEPENDENT ELEMENT CONTROLS & CLOCK)
                // -------------------------------------------------------------
                if (activeCat == "layout") {
                    item(key = "page_home_screen_${selectedSubMenu ?: "root"}") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (activeSub == null) {
                                OrionSection(title = "Home Screen Studio") {
                                    OrionActionRow(
                                        icon = Icons.Outlined.Schedule,
                                        title = "Clock & Free Grid",
                                        subtitle = "${currentClockStyle.displayName} • ${if (homeElementsConfig.freeGridEnabled) "Free Grid" else "Classic Stack"} • ${if (homeElementsConfig.useBikramSambatDate) "BS Date" else "AD Date"}",
                                        tint = Color(0xFF0EA5E9),
                                        onClick = { selectedSubMenu = "layout_clock" }
                                    )
                                    OrionActionRow(
                                        icon = Icons.Outlined.DashboardCustomize,
                                        title = "Elements & Positioning",
                                        subtitle = "Scale, spacing & independent coordinates",
                                        tint = Color(0xFF8B5CF6),
                                        onClick = { selectedSubMenu = "layout_elements" }
                                    )
                                    OrionActionRow(
                                        icon = Icons.Outlined.Bolt,
                                        title = "Quick Actions",
                                        subtitle = "${homeQuickIconKeys.size} shortcuts • Reorder & icon picker",
                                        tint = Color(0xFF10B981),
                                        onClick = { selectedSubMenu = "layout_quick_actions" }
                                    )
                                    OrionActionRow(
                                        icon = Icons.Outlined.AutoAwesome,
                                        title = "Greetings & Quotes",
                                        subtitle = when (currentGreeting) {
                                            "auto" -> "Dynamic (Time-based)"
                                            "literary" -> "Literary & Writers"
                                            "gemini_ai" -> "Gemini AI Literary"
                                            else -> currentGreeting
                                        },
                                        tint = Color(0xFFF59E0B),
                                        onClick = { selectedSubMenu = "layout_greetings" }
                                    )
                                    OrionActionRow(
                                        icon = Icons.Outlined.Search,
                                        title = "Search Pill & Canvas",
                                        subtitle = "${(homeElementsConfig.finderPillScale * 100).toInt()}% pill • Pages & double-tap sleep",
                                        tint = Color(0xFF3B82F6),
                                        onClick = { selectedSubMenu = "layout_finder_pill" }
                                    )
                                    OrionActionRow(
                                        icon = Icons.Outlined.Tune,
                                        title = "Pages & Interaction",
                                        subtitle = "Wallpaper zoom, double-tap sleep & page order",
                                        tint = Color(0xFFEC4899),
                                        onClick = { selectedSubMenu = "layout_display" }
                                    )
                                }
                            } else {
                            if (activeSub == "layout_clock") {
                            val customClockFonts by com.freelauncher.app.data.service.CustomClockFontStore.observeFonts(context).collectAsState()
                            val selectedCustomFontId by com.freelauncher.app.data.service.CustomClockFontStore.observeSelectedFontId(context).collectAsState()
                            val clockFontPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                                contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
                            ) { uri ->
                                if (uri != null) {
                                    com.freelauncher.app.data.service.CustomClockFontStore.importFont(context, uri)
                                }
                            }
                            MetroSectionHeader(title = "CLOCK STYLE & SURFACE")
                            MaterialYouCard {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    ) {
                                        items(ClockStyle.CURATED_STYLES, key = { it.id }) { style ->
                                            val isSelected = selectedCustomFontId == null && style == currentClockStyle
                                            ClockStyleCard(
                                                style = style,
                                                isSelected = isSelected,
                                                previewTime = previewTime,
                                                onClick = {
                                                    com.freelauncher.app.data.service.CustomClockFontStore.selectFont(context, null)
                                                    onClockStyleChanged(style)
                                                }
                                            )
                                        }
                                    }

                                    OrionDivider()

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Custom TTF / OTF Clocks",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Import any font file to match your lock screen clock",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        OrionTonalButton(
                                            onClick = {
                                                LauncherHaptics.playClick(context)
                                                clockFontPickerLauncher.launch(
                                                    arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream", "*/*")
                                                )
                                            }
                                        ) {
                                            Text("Import TTF")
                                        }
                                    }

                                    if (customClockFonts.isNotEmpty()) {
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            items(customClockFonts, key = { it.id }) { fontItem ->
                                                val isFontSelected = selectedCustomFontId == fontItem.id
                                                val loadedFamily = remember(fontItem.filePath) {
                                                    com.freelauncher.app.data.service.CustomClockFontStore.loadFontFamily(fontItem.filePath)
                                                }
                                                Surface(
                                                    onClick = {
                                                        LauncherHaptics.playClick(context)
                                                        com.freelauncher.app.data.service.CustomClockFontStore.selectFont(context, fontItem.id)
                                                    },
                                                    shape = RoundedCornerShape(18.dp),
                                                    color = if (isFontSelected) {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                                    },
                                                    border = androidx.compose.foundation.BorderStroke(
                                                        width = if (isFontSelected) 1.5.dp else 0.75.dp,
                                                        color = if (isFontSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.30f)
                                                    ),
                                                    modifier = Modifier.widthIn(min = 128.dp, max = 160.dp)
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(12.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Text(
                                                            text = "10:42",
                                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                                fontFamily = loadedFamily ?: androidx.compose.ui.text.font.FontFamily.Default,
                                                                fontSize = 26.sp
                                                            ),
                                                            color = if (isFontSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Text(
                                                                text = fontItem.name,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f, fill = false)
                                                            )
                                                            IconButton(
                                                                onClick = {
                                                                    LauncherHaptics.playTick(context)
                                                                    com.freelauncher.app.data.service.CustomClockFontStore.deleteFont(context, fontItem.id)
                                                                },
                                                                modifier = Modifier.size(20.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Close,
                                                                    contentDescription = "Delete Font",
                                                                    tint = MaterialTheme.colorScheme.secondary,
                                                                    modifier = Modifier.size(13.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    OrionDivider()

                                    Text("Clock Background Style", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                    @OptIn(ExperimentalLayoutApi::class)
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("none" to "None", "solid" to "Solid", "material3" to "Material 3", "blur" to "Blur", "frosted" to "Frosted", "liquid" to "Liquid").forEach { (key, label) ->
                                            OrionChoiceSlot(
                                                selected = clockBackgroundStyle == key,
                                                onClick = {
                                                    LauncherHaptics.playClick(context)
                                                    onClockBackgroundStyleChanged(key)
                                                },
                                                label = { Text(label) }
                                            )
                                        }
                                    }
                                }
                            }
                            }

                            if (activeSub == "layout_elements") {
                            MetroSectionHeader(title = "INDEPENDENT ELEMENT CUSTOMIZER")
                            HomeElementsIndependentCustomizer(
                                config = homeElementsConfig,
                                onConfigChanged = onHomeElementsConfigChanged,
                                showWeatherBatteryGlance = showWeatherBatteryGlance,
                                onWeatherBatteryGlanceToggled = onWeatherBatteryGlanceToggled,
                                temperatureUnit = temperatureUnit,
                                onTemperatureUnitChanged = onTemperatureUnitChanged,
                                homeQuickIconsStyle = homeQuickIconsStyle,
                                onHomeQuickIconsStyleChanged = onHomeQuickIconsStyleChanged,
                                homeQuickIconsSizeDp = homeQuickIconsSizeDp,
                                onHomeQuickIconsSizeDpChanged = onHomeQuickIconsSizeDpChanged
                            )
                            }

                            if (activeSub == "layout_quick_actions") {
                            MetroSectionHeader(title = "QUICK ACTION SHORTCUTS (${homeQuickIconKeys.size})")
                            MaterialYouCard {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Text(
                                        text = "SYSTEM SHORTCUTS",
                                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp, fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    @OptIn(ExperimentalLayoutApi::class)
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(
                                            "music" to Icons.Outlined.MusicNote,
                                            "phone" to Icons.Outlined.Phone,
                                            "camera" to Icons.Outlined.PhotoCamera,
                                            "messages" to Icons.Outlined.Sms,
                                            "calendar" to Icons.Outlined.CalendarToday,
                                            "torch" to Icons.Outlined.FlashlightOn,
                                            "settings" to Icons.Outlined.Settings
                                        ).forEach { (key, iconVec) ->
                                            val active = key in homeQuickIconKeys
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                                border = if (active) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        LauncherHaptics.playClick(context)
                                                        onToggleHomeQuickIcon(key)
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = iconVec,
                                                        contentDescription = key,
                                                        tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (homeQuickIconKeys.isNotEmpty()) {
                                        Text(
                                            text = "ORDER ON HOME (TAP ◀ ▶ TO REARRANGE)",
                                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp, fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        @OptIn(ExperimentalLayoutApi::class)
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            homeQuickIconKeys.forEachIndexed { idx, key ->
                                                val appItem = if (key.startsWith("app:")) {
                                                    val pkg = key.removePrefix("app:")
                                                    installedApps.find { it.packageName == pkg }
                                                } else null
                                                val builtInIcon = when (key) {
                                                    "music" -> Icons.Outlined.MusicNote
                                                    "phone" -> Icons.Outlined.Phone
                                                    "camera" -> Icons.Outlined.PhotoCamera
                                                    "messages" -> Icons.Outlined.Sms
                                                    "calendar" -> Icons.Outlined.CalendarToday
                                                    "torch" -> Icons.Outlined.FlashlightOn
                                                    "settings" -> Icons.Outlined.Settings
                                                    else -> Icons.Outlined.Apps
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(22.dp)
                                                                .clip(CircleShape)
                                                                .clickable(enabled = idx > 0) {
                                                                    LauncherHaptics.playTick(context)
                                                                    onMoveHomeQuickIcon(key, -1)
                                                                },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = "◀",
                                                                fontSize = 10.sp,
                                                                color = if (idx > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                                                            )
                                                        }
                                                        if (appItem != null) {
                                                            AppIcon(
                                                                app = appItem,
                                                                mode = com.freelauncher.app.data.models.IconDisplayMode.ORIGINAL,
                                                                iconPackManager = iconPackManager,
                                                                size = 30.dp
                                                            )
                                                        } else {
                                                            Icon(
                                                                imageVector = builtInIcon,
                                                                contentDescription = key,
                                                                tint = MaterialTheme.colorScheme.onSurface,
                                                                modifier = Modifier.size(24.dp)
                                                            )
                                                        }
                                                        Box(
                                                            modifier = Modifier
                                                                .size(22.dp)
                                                                .clip(CircleShape)
                                                                .clickable(enabled = idx < homeQuickIconKeys.lastIndex) {
                                                                    LauncherHaptics.playTick(context)
                                                                    onMoveHomeQuickIcon(key, 1)
                                                                },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = "▶",
                                                                fontSize = 10.sp,
                                                                color = if (idx < homeQuickIconKeys.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                                                            )
                                                        }
                                                        if (homeQuickIconKeys.size > 1) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(20.dp)
                                                                    .clip(CircleShape)
                                                                    .clickable {
                                                                        LauncherHaptics.playClick(context)
                                                                        onToggleHomeQuickIcon(key)
                                                                    },
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Close,
                                                                    contentDescription = "Remove",
                                                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                                                    modifier = Modifier.size(13.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    var showQuickIconAppPicker by remember { mutableStateOf(false) }
                                    OutlinedButton(
                                        onClick = { showQuickIconAppPicker = true },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Add / Select Apps")
                                    }

                                    if (showQuickIconAppPicker) {
                                        var appQuery by remember { mutableStateOf("") }
                                        var filterMode by remember { mutableStateOf("all") }
                                        val selectedCustomCount = homeQuickIconKeys.count { it.startsWith("app:") }
                                        val filteredApps = remember(installedApps, appQuery, filterMode, homeQuickIconKeys) {
                                            installedApps.filter { app ->
                                                val matchesQuery = appQuery.isBlank() ||
                                                    app.label.contains(appQuery, ignoreCase = true) ||
                                                    app.packageName.contains(appQuery, ignoreCase = true)
                                                val matchesFilter = filterMode == "all" || ("app:${app.packageName}" in homeQuickIconKeys)
                                                matchesQuery && matchesFilter
                                            }
                                        }
                                        val appRows = remember(filteredApps) { filteredApps.chunked(4) }
                                        AlertDialog(
                                            onDismissRequest = { showQuickIconAppPicker = false },
                                            title = {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("Quick Action Apps")
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.primaryContainer
                                                    ) {
                                                        Text(
                                                            text = "$selectedCustomCount pinned",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                            },
                                            text = {
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    OutlinedTextField(
                                                        value = appQuery,
                                                        onValueChange = { appQuery = it },
                                                        placeholder = { Text("Search apps...") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        OrionChoiceSlot(
                                                            selected = filterMode == "all",
                                                            onClick = { filterMode = "all" },
                                                            label = { Text("All (${installedApps.size})", fontSize = 11.sp) }
                                                        )
                                                        OrionChoiceSlot(
                                                            selected = filterMode == "selected",
                                                            onClick = { filterMode = "selected" },
                                                            label = { Text("Selected ($selectedCustomCount)", fontSize = 11.sp) }
                                                        )
                                                    }
                                                    LazyColumn(
                                                        modifier = Modifier.heightIn(max = 320.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        items(appRows, key = { row -> row.joinToString(",") { it.packageName } }) { rowApps ->
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                            ) {
                                                                rowApps.forEach { app ->
                                                                    val appKey = "app:${app.packageName}"
                                                                    val selected = appKey in homeQuickIconKeys
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .weight(1f)
                                                                            .aspectRatio(1f)
                                                                            .clip(RoundedCornerShape(14.dp))
                                                                            .background(
                                                                                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                                                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                                                            )
                                                                            .border(
                                                                                width = if (selected) 2.dp else 0.5.dp,
                                                                                color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.10f),
                                                                                shape = RoundedCornerShape(14.dp)
                                                                            )
                                                                            .clickable {
                                                                                LauncherHaptics.playClick(context)
                                                                                onToggleHomeQuickIcon(appKey)
                                                                            },
                                                                        contentAlignment = Alignment.Center
                                                                    ) {
                                                                        AppIcon(
                                                                            app = app,
                                                                            mode = com.freelauncher.app.data.models.IconDisplayMode.ORIGINAL,
                                                                            iconPackManager = iconPackManager,
                                                                            size = 42.dp
                                                                        )
                                                                        if (selected) {
                                                                            Surface(
                                                                                shape = CircleShape,
                                                                                color = MaterialTheme.colorScheme.primary,
                                                                                modifier = Modifier
                                                                                    .align(Alignment.TopEnd)
                                                                                    .padding(4.dp)
                                                                                    .size(16.dp)
                                                                            ) {
                                                                                Box(contentAlignment = Alignment.Center) {
                                                                                    Icon(
                                                                                        Icons.Default.Check,
                                                                                        contentDescription = null,
                                                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                                                        modifier = Modifier.size(11.dp)
                                                                                    )
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                                repeat(4 - rowApps.size) {
                                                                    Spacer(modifier = Modifier.weight(1f))
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                            dismissButton = {
                                                if (selectedCustomCount > 0) {
                                                    TextButton(onClick = {
                                                        homeQuickIconKeys.filter { it.startsWith("app:") }.forEach { onToggleHomeQuickIcon(it) }
                                                    }) {
                                                        Text("Clear Apps", color = MaterialTheme.colorScheme.error)
                                                    }
                                                }
                                            },
                                            confirmButton = {
                                                TextButton(onClick = { showQuickIconAppPicker = false }) { Text("Done") }
                                            }
                                        )
                                    }
                                }
                            }
                            }

                            if (activeSub == "layout_greetings") {
                            MetroSectionHeader(title = "CONTEXTUAL & GEMINI GREETING")
                            MaterialYouCard {
                                Column {
                                    val greetings = listOf(
                                        "auto" to ("Dynamic (Time-based)" to "Adapts naturally to morning, afternoon & night"),
                                        "literary" to ("Literary & Writers" to "Classic quotes from authors & poets"),
                                        "gemini_ai" to ("Gemini AI Literary" to "Fresh AI-crafted reflections on demand"),
                                        "Less phone. More freedom." to ("Less phone. More freedom." to "Minimalist digital wellbeing mantra"),
                                        "Stay present" to ("Stay present" to "Short mindful reminder"),
                                        "Hi there" to ("Hi there" to "Simple friendly greeting"),
                                        "What's new?" to ("What's new?" to "Clean daily check-in")
                                    )
                                    greetings.forEachIndexed { idx, (value, meta) ->
                                        val isSelected = currentGreeting == value
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    LauncherHaptics.playClick(context)
                                                    onGreetingChanged(value)
                                                }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = meta.first,
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                                    ),
                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = meta.second,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.secondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        if (idx < greetings.lastIndex) {
                                            OrionDivider()
                                        }
                                    }

                                    if (currentGreeting == "gemini_ai") {
                                        OrionDivider()
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "AUTO-UPDATE INTERVAL",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 0.8.sp
                                                ),
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            val intervals = listOf(15 to "15m", 30 to "30m", 60 to "1h", 180 to "3h", 360 to "6h", 1440 to "24h")
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                intervals.forEach { (mins, label) ->
                                                    val active = geminiGreetingIntervalMin == mins
                                                    Surface(
                                                        onClick = {
                                                            LauncherHaptics.playClick(context)
                                                            onGeminiGreetingIntervalChanged(mins)
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                        contentColor = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.weight(1f).height(34.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                                        }
                                                    }
                                                }
                                            }
                                            FilledTonalButton(
                                                onClick = {
                                                    LauncherHaptics.playClick(context)
                                                    onRefreshGeminiGreetingNow()
                                                },
                                                enabled = !isRefreshingGeminiGreeting && geminiApiKey.isNotBlank(),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                if (isRefreshingGeminiGreeting) {
                                                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text("Fetching fresh Gemini greeting...")
                                                } else {
                                                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Refresh Greeting Now")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            }

                            if (activeSub == "layout_finder_pill") {
                            MetroSectionHeader(title = "HOME FINDER PILL PLACEMENT")
                            MaterialYouCard {
                                var showPillOffsets by remember { mutableStateOf(false) }
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "Choose where the Search pill sits on your Home screen",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    val placements = listOf(
                                        "bottom_left" to "Left",
                                        "bottom_center" to "Center",
                                        "bottom_right" to "Right"
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        placements.forEach { (key, label) ->
                                            val isSelected = finderButtonPlacement == key
                                            Surface(
                                                onClick = {
                                                    LauncherHaptics.playClick(context)
                                                    onFinderButtonPlacementChanged(key)
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f).height(38.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Hide Pill Background (Text Only)",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                            )
                                            Text(
                                                text = "Remove pill & icon, keep only 'Search' text",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        OrionSwitch(
                                            checked = homeElementsConfig.finderPillHideBackground,
                                            onCheckedChange = { checked ->
                                                LauncherHaptics.playTick(context)
                                                onHomeElementsConfigChanged(
                                                    homeElementsConfig.copy(finderPillHideBackground = checked)
                                                )
                                            }
                                        )
                                    }

                                    TextButton(
                                        onClick = {
                                            LauncherHaptics.playTick(context)
                                            showPillOffsets = !showPillOffsets
                                        },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text(if (showPillOffsets) "Hide Pill Position Sliders" else "Adjust Pill Position", fontSize = 12.sp)
                                    }
                                    if (showPillOffsets) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Height From Bottom",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            Text(
                                                text = "${finderButtonOffsetYDp} dp",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Slider(
                                            colors = orionSliderColors(),
                                            value = finderButtonOffsetYDp.toFloat(),
                                            onValueChange = { onFinderButtonOffsetYDpChanged(it.toInt()) },
                                            valueRange = 16f..140f
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Side Margin Offset",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            Text(
                                                text = "${finderButtonOffsetXDp} dp",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Slider(
                                            colors = orionSliderColors(),
                                            value = finderButtonOffsetXDp.toFloat(),
                                            onValueChange = { onFinderButtonOffsetXDpChanged(it.toInt()) },
                                            valueRange = 8f..64f
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Finder Pill Size",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            Text(
                                                text = "${(homeElementsConfig.finderPillScale * 100).toInt()}%",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Slider(
                                            colors = orionSliderColors(),
                                            value = homeElementsConfig.finderPillScale,
                                            onValueChange = { onHomeElementsConfigChanged(homeElementsConfig.copy(finderPillScale = it)) },
                                            valueRange = 0.75f..1.40f
                                        )
                                    }
                                }
                            }

                            MetroSectionHeader(title = "SEARCH BAR BLUR & STYLE (FINDER + ALL APPS)")
                            SearchBarBlurSettingsCard(context = context)
                            }

                            if (activeSub == "layout_display") {
                            MetroSectionHeader(title = "DISPLAY, PAGES & INTERACTION")
                            MaterialYouCard {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            LauncherHaptics.playClick(context)
                                            onHideEverythingOnHomeToggled(!hideEverythingOnHome)
                                        }.padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Hide Everything on Home", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Hide clock, date, and elements for a pure clean canvas", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(checked = hideEverythingOnHome, onCheckedChange = onHideEverythingOnHomeToggled)
                                    }

                                    OrionDivider()

                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            LauncherHaptics.playClick(context)
                                            onEnableRootDoubleTapSleepToggled(!enableRootDoubleTapSleep)
                                        }.padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Root Double-Tap to Sleep", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Double-tap empty Home space for biometric-safe sleep", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(checked = enableRootDoubleTapSleep, onCheckedChange = onEnableRootDoubleTapSleepToggled)
                                    }

                                    OrionDivider()

                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            LauncherHaptics.playClick(context)
                                            onLandscapeModeToggled(!enableLandscapeMode)
                                        }.padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Force Landscape Mode", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Force sensor landscape or follow system rotation", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(checked = enableLandscapeMode, onCheckedChange = onLandscapeModeToggled)
                                    }

                                    OrionDivider()

                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            LauncherHaptics.playClick(context)
                                            onOpenPageManager()
                                        }.padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Pages & Section Arrangement", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                            Text("Reorder Home, Widgets, All Apps, News Feed & Time Away", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        Icon(Icons.Outlined.ViewCarousel, contentDescription = "Arrange Pages", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                            }
                            }
                        }
                    }
                }

                // -------------------------------------------------------------
                // 2B. DEDICATED WIDGETS & GLASS SUB-PAGE
                // -------------------------------------------------------------
                if (activeCat == "widgets") {
                    item(key = "page_widgets_glass") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        SettingsWidgetsSubPage(
                            forceLiquidGlassWidgets = forceLiquidGlassWidgets,
                            onForceLiquidGlassWidgetsToggled = onForceLiquidGlassWidgetsToggled,
                            liquidGlassPreset = liquidGlassPreset,
                            onLiquidGlassPresetChanged = onLiquidGlassPresetChanged,
                            frostedSectionBackgrounds = frostedSectionBackgrounds,
                            onFrostedSectionBackgroundsToggled = onFrostedSectionBackgroundsToggled,
                            frostIntensity = frostIntensity,
                            onFrostIntensityChanged = onFrostIntensityChanged,
                            onAddHomeWidget = onAddHomeWidget,
                            onOpenWidgetsSection = onOpenWidgetsSection,
                            showTelemetryHomeWidget = showTelemetryHomeWidget,
                            onShowTelemetryHomeWidgetToggled = onShowTelemetryHomeWidgetToggled,
                            selectedTelemetryMetrics = selectedTelemetryMetrics,
                            onToggleTelemetryMetric = onToggleTelemetryMetric,
                            showHomeStickyNote = showHomeStickyNote,
                            onShowHomeStickyNoteToggled = onShowHomeStickyNoteToggled,
                            homeElementsConfig = homeElementsConfig,
                            onHomeElementsConfigChanged = onHomeElementsConfigChanged,
                            stickyNoteStyle = stickyNoteStyle,
                            onStickyNoteStyleChanged = onStickyNoteStyleChanged,
                            stickyNoteFontPath = stickyNoteFontPath,
                            onPickStickyNoteFont = onPickStickyNoteFont,
                            onResetStickyNoteFont = onResetStickyNoteFont,
                            geminiApiKey = geminiApiKey,
                            geminiKeyStatus = geminiKeyStatus,
                            onGeminiApiKeyChanged = onGeminiApiKeyChanged,
                            onVerifyGeminiKey = onVerifyGeminiKey,
                            isAiCategorizingApps = isAiCategorizingApps,
                            aiCategorizationStatus = aiCategorizationStatus,
                            onRunGeminiSmartCategorization = onRunGeminiSmartCategorization,
                            onDismiss = onDismiss
                        )
                        }
                    }
                }

                // -------------------------------------------------------------
                // 2C. GINKO HTML WIDGETS SUB-PAGE
                // -------------------------------------------------------------
                if (activeCat == "html_widgets") {
                    item(key = "page_html_widgets") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            HtmlWidgetsSettingsContent(installedApps = installedApps)
                        }
                    }
                }

                // -------------------------------------------------------------
                // DEDICATED ANIMATIONS & TRANSITIONS SUB-PAGE (WITH LIVE VISUALS)
                // -------------------------------------------------------------
                if (activeCat == "animations") {
                    item(key = "page_animations_transitions_${selectedSubMenu ?: "root"}") {
                        var animReplayKey by remember { mutableIntStateOf(0) }
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            TransitionMasterPreviewCard(
                                enableSamsungPagerCanvas = enableSamsungPagerCanvas,
                                preset = pageTransitionPreset,
                                slideEnabled = animSlideEnabled,
                                slideDurationMs = animSlideDurationMs,
                                slideDistanceFraction = animSlideDistanceFraction,
                                fadeEnabled = animFadeEnabled,
                                fadeDurationMs = animFadeDurationMs,
                                scaleEnabled = animScaleEnabled,
                                scaleFactor = animScaleFactor,
                                useSpringPhysics = animUseSpringPhysics,
                                springDamping = animSpringDamping,
                                springStiffness = animSpringStiffness,
                                replayTrigger = animReplayKey
                            )

                            if (activeSub == null) {
                                OrionSection(title = "Motion & Transitions") {
                                    OrionActionRow(
                                        icon = Icons.Outlined.ViewCarousel,
                                        title = "Continuous Canvas",
                                        subtitle = if (enableSamsungPagerCanvas) "1:1 Horizontal Strip Active" else "Disabled",
                                        tint = Color(0xFF8B5CF6),
                                        onClick = { selectedSubMenu = "anim_canvas" }
                                    )
                                    OrionActionRow(
                                        icon = Icons.Outlined.Timeline,
                                        title = "Transition Curves",
                                        subtitle = pageTransitionPreset.replace('_', ' ').replaceFirstChar { it.uppercase() },
                                        tint = Color(0xFF10B981),
                                        onClick = { selectedSubMenu = "anim_curves" }
                                    )
                                    OrionActionRow(
                                        icon = Icons.Outlined.Tune,
                                        title = "Motion Layers & Reset",
                                        subtitle = "Slide, fade, scale & spring physics",
                                        tint = Color(0xFFF59E0B),
                                        onClick = { selectedSubMenu = "anim_layers" }
                                    )
                                }
                            } else {
                            if (activeSub == "anim_canvas") {
                            MetroSectionHeader(title = "SAMSUNG ONEUI CONTINUOUS CANVAS")
                            MaterialYouCard {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onEnableSamsungPagerCanvasToggled(!enableSamsungPagerCanvas)
                                                animReplayKey++
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MiniSettingVisualDemo(type = "canvas", modifier = Modifier.padding(end = 12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Continuous Horizontal Canvas", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Drag across Home & side pages 1:1 like one wide tablet sheet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(checked = enableSamsungPagerCanvas, onCheckedChange = {
                                            onEnableSamsungPagerCanvasToggled(it)
                                            animReplayKey++
                                        })
                                    }

                                    OrionDivider()

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onEnableLoopingHomeSwipesToggled(!enableLoopingHomeSwipes)
                                                animReplayKey++
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Looping Home Screen Swipes", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Continuously wrap Page 3 → Page 1 → Home → Feeds → Page 3", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(checked = enableLoopingHomeSwipes, onCheckedChange = {
                                            onEnableLoopingHomeSwipesToggled(it)
                                            animReplayKey++
                                        })
                                    }
                                }
                            }

                            }

                            if (activeSub == "anim_curves") {
                            MetroSectionHeader(title = "TRANSITION PRESETS & RESPONSE CURVE")
                            MaterialYouCard {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Easing Curve Profile", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Choose Windows Metro flat glide or classic curves", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        MiniSettingVisualDemo(
                                            type = "curve",
                                            preset = pageTransitionPreset,
                                            useSpringPhysics = animUseSpringPhysics
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(
                                            "metro_smooth" to "Windows Metro",
                                            "smooth_cubic" to "Smooth ExpoOut",
                                            "silky_quart" to "Silky Quart",
                                            "linear_glide" to "Linear Glide",
                                            "minimal_fade" to "Minimal Glide",
                                            "depth_zoom" to "Depth Zoom",
                                            "springy" to "Springy"
                                        ).forEach { (pKey, pLabel) ->
                                            OrionChoiceSlot(
                                                selected = pageTransitionPreset == pKey,
                                                onClick = {
                                                    LauncherHaptics.playClick(context)
                                                    onPageTransitionPresetChanged(pKey)
                                                    animReplayKey++
                                                },
                                                label = { Text(pLabel) }
                                            )
                                        }
                                    }
                                }
                            }

                            }

                            if (activeSub == "anim_layers") {
                            MetroSectionHeader(title = "INDIVIDUAL MOTION LAYERS")
                            MaterialYouCard {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    // Uniform Swipe-to-Home
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onUniformSwipeToHomeAnimToggled(!uniformSwipeToHomeAnim)
                                                animReplayKey++
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MiniSettingVisualDemo(type = "uniform_home", modifier = Modifier.padding(end = 12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Uniform Swipe-to-Home", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                                            Text("One identical return animation from any side page", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(checked = uniformSwipeToHomeAnim, onCheckedChange = {
                                            onUniformSwipeToHomeAnimToggled(it)
                                            animReplayKey++
                                        })
                                    }
                                    if (uniformSwipeToHomeAnim) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(
                                                "fade_zoom" to "Center Zoom",
                                                "slide_up" to "Slide Up",
                                                "slide_down" to "Slide Down",
                                                "crossfade" to "Pure Crossfade"
                                            ).forEach { (uKey, uLabel) ->
                                                OrionChoiceSlot(
                                                    selected = uniformHomeAnimStyle == uKey,
                                                    onClick = {
                                                        LauncherHaptics.playClick(context)
                                                        onUniformHomeAnimStyleChanged(uKey)
                                                        animReplayKey++
                                                    },
                                                    label = { Text(uLabel) }
                                                )
                                            }
                                        }
                                    }

                                    OrionDivider()

                                    // Directional Slide
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onAnimSlideEnabledToggled(!animSlideEnabled)
                                                animReplayKey++
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MiniSettingVisualDemo(type = "slide", slideDistanceFraction = animSlideDistanceFraction, modifier = Modifier.padding(end = 12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Directional Slide", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                                            Text("Slide screens horizontally/vertically across edges", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(checked = animSlideEnabled, onCheckedChange = {
                                            onAnimSlideEnabledToggled(it)
                                            animReplayKey++
                                        })
                                    }
                                    if (animSlideEnabled) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Slide Duration", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                            Text("${animSlideDurationMs}ms", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Slider(
                                            colors = orionSliderColors(),
                                            value = animSlideDurationMs.toFloat(),
                                            onValueChange = { onAnimSlideDurationMsChanged(it.toInt()) },
                                            onValueChangeFinished = { animReplayKey++ },
                                            valueRange = 150f..900f
                                        )
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Slide Travel Distance", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                            Text("${(animSlideDistanceFraction * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Slider(
                                            colors = orionSliderColors(),
                                            value = animSlideDistanceFraction,
                                            onValueChange = onAnimSlideDistanceFractionChanged,
                                            onValueChangeFinished = { animReplayKey++ },
                                            valueRange = 0.15f..1.0f
                                        )
                                    }

                                    OrionDivider()

                                    // Fade Blend
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onAnimFadeEnabledToggled(!animFadeEnabled)
                                                animReplayKey++
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MiniSettingVisualDemo(type = "fade", modifier = Modifier.padding(end = 12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Fade / Opacity Blend", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                                            Text("Crossfade incoming and outgoing screens", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(checked = animFadeEnabled, onCheckedChange = {
                                            onAnimFadeEnabledToggled(it)
                                            animReplayKey++
                                        })
                                    }
                                    if (animFadeEnabled) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Fade Duration", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                            Text("${animFadeDurationMs}ms", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Slider(
                                            colors = orionSliderColors(),
                                            value = animFadeDurationMs.toFloat(),
                                            onValueChange = { onAnimFadeDurationMsChanged(it.toInt()) },
                                            onValueChangeFinished = { animReplayKey++ },
                                            valueRange = 100f..800f
                                        )
                                    }

                                    OrionDivider()

                                    // Scale Depth
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onAnimScaleEnabledToggled(!animScaleEnabled)
                                                animReplayKey++
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MiniSettingVisualDemo(type = "scale", scaleFactor = animScaleFactor, modifier = Modifier.padding(end = 12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Scale / Zoom Depth", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                                            Text("Subtle depth zoom while entering & exiting pages", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(checked = animScaleEnabled, onCheckedChange = {
                                            onAnimScaleEnabledToggled(it)
                                            animReplayKey++
                                        })
                                    }
                                    if (animScaleEnabled) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Starting Scale Factor", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                            Text("${(animScaleFactor * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Slider(
                                            colors = orionSliderColors(),
                                            value = animScaleFactor,
                                            onValueChange = onAnimScaleFactorChanged,
                                            onValueChangeFinished = { animReplayKey++ },
                                            valueRange = 0.80f..0.99f
                                        )
                                    }

                                    OrionDivider()

                                    // Spring Physics
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onAnimUseSpringPhysicsToggled(!animUseSpringPhysics)
                                                animReplayKey++
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MiniSettingVisualDemo(type = "curve", preset = pageTransitionPreset, useSpringPhysics = animUseSpringPhysics, modifier = Modifier.padding(end = 12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Spring Physics Engine", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                                            Text("Timed curves (OFF) vs physics spring bounce (ON)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(checked = animUseSpringPhysics, onCheckedChange = {
                                            onAnimUseSpringPhysicsToggled(it)
                                            animReplayKey++
                                        })
                                    }
                                    if (animUseSpringPhysics) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Damping (1.00 = zero bounce)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                            Text(String.format(Locale.US, "%.2f", animSpringDamping), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Slider(
                                            colors = orionSliderColors(),
                                            value = animSpringDamping,
                                            onValueChange = onAnimSpringDampingChanged,
                                            onValueChangeFinished = { animReplayKey++ },
                                            valueRange = 0.45f..1.0f
                                        )
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Stiffness (Speed)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                            Text("${animSpringStiffness.toInt()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Slider(
                                            colors = orionSliderColors(),
                                            value = animSpringStiffness,
                                            onValueChange = onAnimSpringStiffnessChanged,
                                            onValueChangeFinished = { animReplayKey++ },
                                            valueRange = 80f..600f
                                        )
                                    }

                                    OrionDivider()

                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Wallpaper Blur & Zoom Speed", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                        Text("${animWallpaperDurationMs}ms", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Slider(
                                        colors = orionSliderColors(),
                                        value = animWallpaperDurationMs.toFloat(),
                                        onValueChange = { onAnimWallpaperDurationMsChanged(it.toInt()) },
                                        valueRange = 120f..900f
                                    )
                                }
                            }

                            MetroSectionHeader(title = "RESET TO DEFAULTS")
                            MaterialYouCard {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Restores Samsung Continuous Canvas & Windows Metro smooth defaults",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            LauncherHaptics.playClick(context)
                                            onResetAnimationsToDefaults()
                                            android.widget.Toast.makeText(
                                                context,
                                                "Animations reset to Samsung Canvas defaults",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Reset Animations & Transitions to Default",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                }
                            }
                            }
                            }
                        }
                    }
                }

                // -------------------------------------------------------------
                // DEDICATED HAPTICS & TACTILE ENGINE SUB-PAGE (PER-ACTION CUSTOMIZABLE)
                // -------------------------------------------------------------
                if (activeCat == "haptics") {
                    item(key = "page_haptics_engine") {
                        var expandedActionKey by remember { mutableStateOf<String?>("click") }
                        var hapticPulseKey by remember { mutableIntStateOf(0) }
                        var activeHapticLabel by remember { mutableStateOf("Tap any control below to preview wave") }
                        var activeHapticStyle by remember { mutableStateOf(hapticsConfig.configFor("click").style) }
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            HapticsLiveWaveformCard(
                                pulseKey = hapticPulseKey,
                                activeActionLabel = activeHapticLabel,
                                activeStyle = activeHapticStyle,
                                masterEnabled = hapticsConfig.masterEnabled,
                                intensity = hapticsConfig.intensity
                            )

                            MetroSectionHeader(title = "MASTER TACTILE ENGINE")
                            MaterialYouCard {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val next = hapticsConfig.copy(masterEnabled = !hapticsConfig.masterEnabled)
                                                onUpdateHapticsConfig(next)
                                                activeHapticLabel = if (next.masterEnabled) "Master tactile engine enabled" else "Master tactile muted"
                                                activeHapticStyle = next.configFor("click").style
                                                hapticPulseKey++
                                                if (next.masterEnabled) LauncherHaptics.playPreview(context, "click", next)
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Rich Tactile Feedback", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Hardware vibration compositions across launcher interactions", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = hapticsConfig.masterEnabled,
                                            onCheckedChange = { enabled ->
                                                val next = hapticsConfig.copy(masterEnabled = enabled)
                                                onUpdateHapticsConfig(next)
                                                activeHapticLabel = if (enabled) "Master tactile engine enabled" else "Master tactile muted"
                                                activeHapticStyle = next.configFor("click").style
                                                hapticPulseKey++
                                                if (enabled) LauncherHaptics.playPreview(context, "click", next)
                                            }
                                        )
                                    }

                                    OrionDivider()

                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Master Vibration Strength", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                        Text("${(hapticsConfig.intensity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Slider(
                                        colors = orionSliderColors(),
                                        value = hapticsConfig.intensity,
                                        onValueChange = { onUpdateHapticsConfig(hapticsConfig.copy(intensity = it)) },
                                        onValueChangeFinished = {
                                            activeHapticLabel = "Master strength ${(hapticsConfig.intensity * 100).toInt()}%"
                                            activeHapticStyle = hapticsConfig.configFor(expandedActionKey ?: "click").style
                                            hapticPulseKey++
                                            LauncherHaptics.playPreview(context, "click", hapticsConfig)
                                        },
                                        valueRange = 0.2f..1.0f
                                    )
                                }
                            }

                            MetroSectionHeader(title = "PER-ACTION CUSTOMIZER (TAP TO TUNE STYLE & STRENGTH)")
                            MaterialYouCard {
                                Column {
                                    val actionSpecs = listOf(
                                        Triple("click", "Buttons & UI Chips", "Settings switches, quick icons & menus"),
                                        Triple("launch", "App Launch Confirm", "Rising confirmation feel when opening an app"),
                                        Triple("long_press", "Long-Press Detent", "Firm pulse when pinning or opening menus"),
                                        Triple("scroll", "List, Feed & Alphabet Scroll", "Tactile ticks while scrolling News, Finder & All Apps"),
                                        Triple("swipe", "Page Swipe Detent", "Detent pulse when switching spatial pages"),
                                        Triple("scribble", "Scribble Ink Confirm", "Crisp confirmation when handwritten letter matches")
                                    )
                                    actionSpecs.forEachIndexed { idx, (actionKey, title, subtitle) ->
                                        val actionCfg = hapticsConfig.configFor(actionKey)
                                        val isExpanded = expandedActionKey == actionKey
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        LauncherHaptics.playTick(context)
                                                        expandedActionKey = if (isExpanded) null else actionKey
                                                        activeHapticLabel = "$title • ${actionCfg.style.replace("_", " ")}"
                                                        activeHapticStyle = actionCfg.style
                                                        hapticPulseKey++
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                                    Text(
                                                        text = "$subtitle • ${actionCfg.style.replace("_", " ")} (${(actionCfg.intensity * 100).toInt()}%)",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        activeHapticLabel = "Testing $title (${actionCfg.style.replace("_", " ")})"
                                                        activeHapticStyle = actionCfg.style
                                                        hapticPulseKey++
                                                        LauncherHaptics.playActionPreview(context, actionCfg, hapticsConfig.intensity)
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                    modifier = Modifier.height(30.dp)
                                                ) { Text("Test", fontSize = 11.sp) }
                                                OrionSwitch(
                                                    checked = actionCfg.enabled,
                                                    onCheckedChange = { enabled ->
                                                        val updatedMap = hapticsConfig.actions.toMutableMap().apply {
                                                            put(actionKey, actionCfg.copy(enabled = enabled))
                                                        }
                                                        val next = hapticsConfig.copy(actions = updatedMap)
                                                        onUpdateHapticsConfig(next)
                                                        activeHapticLabel = "$title ${if (enabled) "enabled" else "muted"}"
                                                        activeHapticStyle = actionCfg.style
                                                        hapticPulseKey++
                                                        if (enabled) LauncherHaptics.playActionPreview(context, actionCfg.copy(enabled = true), next.intensity)
                                                    }
                                                )
                                            }

                                            if (isExpanded) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
                                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text("Action Style", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        com.freelauncher.app.ui.util.HapticsConfig.ALL_STYLES.forEach { (styleId, styleLabel) ->
                                                            OrionChoiceSlot(
                                                                selected = actionCfg.style == styleId,
                                                                onClick = {
                                                                    val updatedAction = actionCfg.copy(style = styleId)
                                                                    val updatedMap = hapticsConfig.actions.toMutableMap().apply { put(actionKey, updatedAction) }
                                                                    val next = hapticsConfig.copy(actions = updatedMap)
                                                                    onUpdateHapticsConfig(next)
                                                                    activeHapticLabel = "$title • $styleLabel"
                                                                    activeHapticStyle = styleId
                                                                    hapticPulseKey++
                                                                    LauncherHaptics.playActionPreview(context, updatedAction, next.intensity)
                                                                },
                                                                label = { Text(styleLabel, fontSize = 11.sp) }
                                                            )
                                                        }
                                                    }
                                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                        Text("Action Strength", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                                        Text("${(actionCfg.intensity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                    }
                                                    Slider(
                                                        colors = orionSliderColors(),
                                                        value = actionCfg.intensity,
                                                        onValueChange = { v ->
                                                            val updatedAction = actionCfg.copy(intensity = v)
                                                            val updatedMap = hapticsConfig.actions.toMutableMap().apply { put(actionKey, updatedAction) }
                                                            onUpdateHapticsConfig(hapticsConfig.copy(actions = updatedMap))
                                                        },
                                                        onValueChangeFinished = {
                                                            val latestCfg = hapticsConfig.configFor(actionKey)
                                                            activeHapticLabel = "$title (${(latestCfg.intensity * 100).toInt()}%)"
                                                            activeHapticStyle = latestCfg.style
                                                            hapticPulseKey++
                                                            LauncherHaptics.playActionPreview(context, latestCfg, hapticsConfig.intensity)
                                                        },
                                                        valueRange = 0.2f..1.0f
                                                    )
                                                }
                                            }

                                            if (idx < actionSpecs.lastIndex) {
                                                OrionDivider()
                                            }
                                        }
                                    }
                                }
                            }

                            FilledTonalButton(
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    onResetHapticsToDefaults()
                                    activeHapticLabel = "Reset all channels to defaults"
                                    activeHapticStyle = com.freelauncher.app.ui.util.HapticsConfig().configFor("click").style
                                    hapticPulseKey++
                                    android.widget.Toast.makeText(context, "Haptics reset to defaults", android.widget.Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Reset Haptics to Default")
                            }
                        }
                    }
                }

                // -------------------------------------------------------------
                // APP SCREEN STYLES SUB-PAGE (iOS App Library / Pixel Grid / Neo Minimal)
                // -------------------------------------------------------------
                if (activeCat == "app_screen_styles") {
                    item(key = "page_app_screen_styles") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            MetroSectionHeader(title = "CHOOSE APP SCREEN LAYOUT STYLE")
                            MaterialYouCard {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    com.freelauncher.app.data.models.AppDrawerStyle.entries.forEach { drawerOpt ->
                                        val isSelected = appDrawerStyle == drawerOpt
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
                                                    LauncherHaptics.playClick(context)
                                                    onAppDrawerStyleChanged(drawerOpt)
                                                },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = drawerOpt.displayName,
                                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = drawerOpt.subtitle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = (if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.78f)
                                                    )
                                                }
                                                if (isSelected) {
                                                    Icon(Icons.Default.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            MetroSectionHeader(title = "PIXEL DRAWER GRID & ICONS")
                            MaterialYouCard {
                                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Items Per Row", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                        Text("$pixelDrawerColumns columns", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        (3..7).forEach { cols ->
                                            OrionChoiceSlot(
                                                selected = pixelDrawerColumns == cols,
                                                onClick = {
                                                    LauncherHaptics.playClick(context)
                                                    onPixelDrawerColumnsChanged(cols)
                                                },
                                                label = { Text("$cols", fontSize = 11.sp) }
                                            )
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Icon Size", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                        Text("${pixelDrawerIconSizeDp}dp", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Slider(
                                        colors = orionSliderColors(),
                                        value = pixelDrawerIconSizeDp.toFloat(),
                                        onValueChange = { onPixelDrawerIconSizeDpChanged(it.toInt()) },
                                        valueRange = 32f..64f
                                    )
                                    if (pixelDrawerColumns >= 6 && !pixelDrawerForceLabels) {
                                        Text(
                                            text = "App names auto-hide at 6–7 columns to prevent overlap (override in Developer Options).",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }

                            MetroSectionHeader(title = "IOS FOLDER SIZE")
                            MaterialYouCard {
                                val iosPrefs = remember(context) {
                                    context.getSharedPreferences("ios_drawer", android.content.Context.MODE_PRIVATE)
                                }
                                var customFolderSizeEnabled by remember {
                                    mutableStateOf(iosPrefs.getBoolean("custom_folder_size_enabled", false))
                                }
                                var defaultGridCols by remember {
                                    mutableIntStateOf(iosPrefs.getInt("folder_cols", 3).coerceIn(2, 4))
                                }
                                var defaultGridRows by remember {
                                    mutableIntStateOf(iosPrefs.getInt("folder_rows", 2).coerceIn(1, 4))
                                }
                                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                val next = !customFolderSizeEnabled
                                                customFolderSizeEnabled = next
                                                iosPrefs.edit().putBoolean("custom_folder_size_enabled", next).apply()
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Custom Folder Grid & Size", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                                            Text("Change folder grid (2×2, 3×3, 4×3...) globally or per-folder", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        OrionSwitch(
                                            checked = customFolderSizeEnabled,
                                            onCheckedChange = { next ->
                                                customFolderSizeEnabled = next
                                                iosPrefs.edit().putBoolean("custom_folder_size_enabled", next).apply()
                                            }
                                        )
                                    }
                                    if (customFolderSizeEnabled) {
                                        Text("Default folder grid: ${defaultGridCols}×${defaultGridRows}", style = MaterialTheme.typography.bodyMedium)
                                        @OptIn(ExperimentalLayoutApi::class)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            listOf(2 to 2, 3 to 2, 2 to 3, 3 to 3, 4 to 2, 4 to 3).forEach { (cols, rows) ->
                                                val selected = defaultGridCols == cols && defaultGridRows == rows
                                                OrionChoiceSlot(
                                                    selected = selected,
                                                    onClick = {
                                                        LauncherHaptics.playClick(context)
                                                        defaultGridCols = cols
                                                        defaultGridRows = rows
                                                        iosPrefs.edit().putInt("folder_cols", cols).putInt("folder_rows", rows).apply()
                                                    },
                                                    label = { Text("${cols}×${rows}") },
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                            }
                                        }
                                        Text("Folder icon scale: ${(iosFolderScale * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
                                        Slider(
                                            colors = orionSliderColors(),
                                            value = iosFolderScale,
                                            onValueChange = { value ->
                                                iosFolderScale = value
                                                iosPrefs.edit().putFloat("folder_scale", value).apply()
                                            },
                                            valueRange = 0.8f..1.3f
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                LauncherHaptics.playClick(context)
                                                val editor = iosPrefs.edit()
                                                    .putFloat("folder_scale", 1f)
                                                    .putInt("folder_cols", 3)
                                                    .putInt("folder_rows", 2)
                                                iosPrefs.all.keys
                                                    .filter {
                                                        it.startsWith("folder_scale_") ||
                                                            it.startsWith("folder_wide_") ||
                                                            it.startsWith("folder_cols_") ||
                                                            it.startsWith("folder_rows_")
                                                    }
                                                    .forEach { editor.remove(it) }
                                                editor.apply()
                                                iosFolderScale = 1f
                                                defaultGridCols = 3
                                                defaultGridRows = 2
                                                android.widget.Toast.makeText(context, "All folder grids reset to 3×2", android.widget.Toast.LENGTH_SHORT).show()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Reset All Folder Grids")
                                        }
                                    }
                                }
                            }

                            MetroSectionHeader(title = "ICON PACK INTEGRATION & SEARCH BEHAVIOR")
                            MaterialYouCard {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                showIconPackSheet = true
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Active Icon Style (Tandem with Layout)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                            Text("${iconDisplayMode.label} • Applies cleanly to iOS folders, Pixel grid & Minimal list", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Icon Packs", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    }

                                    OrionDivider()

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onAutoShowKeyboardInAllAppsToggled(!autoShowKeyboardInAllApps)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Auto-Expand Bottom-Right Search", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Automatically expand the search pill and pop up keyboard on open", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = autoShowKeyboardInAllApps,
                                            onCheckedChange = {
                                                LauncherHaptics.playClick(context)
                                                onAutoShowKeyboardInAllAppsToggled(it)
                                            }
                                        )
                                    }

                                    OrionDivider()

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onAutoLaunchSingleAllAppsMatchToggled(!autoLaunchSingleAllAppsMatch)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Auto-Open Single Fuzzy Match", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Launch automatically when only 1 app remains in search", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = autoLaunchSingleAllAppsMatch,
                                            onCheckedChange = {
                                                LauncherHaptics.playClick(context)
                                                onAutoLaunchSingleAllAppsMatchToggled(it)
                                            }
                                        )
                                    }
                                }
                            }

                            MetroSectionHeader(title = "SEARCH BAR BLUR & STYLE (FINDER + ALL APPS)")
                            SearchBarBlurSettingsCard(context = context)
                        }
                    }
                }

                // -------------------------------------------------------------
                // 3. APPS & ICONS SUB-PAGE
                // -------------------------------------------------------------
                if (activeCat == "apps") {
                    item(key = "page_apps_icons_${selectedSubMenu ?: "root"}") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (activeSub == null) {
                                OrionSection(title = "Apps, Icons & Finder") {
                                    OrionActionRow(
                                        icon = Icons.Outlined.Palette,
                                        title = "App Icons & Categories",
                                        subtitle = "${iconDisplayMode.label} • Drawer search & category manager",
                                        tint = Color(0xFF7C3AED),
                                        onClick = { selectedSubMenu = "apps_icons" }
                                    )
                                    OrionActionRow(
                                        icon = Icons.Outlined.Apps,
                                        title = "Quick Access & Scale",
                                        subtitle = if (autoRecommendQuickApps) "Auto-recommending most used" else "Manual Quick Access",
                                        tint = Color(0xFF10B981),
                                        onClick = { selectedSubMenu = "apps_quick" }
                                    )
                                    OrionActionRow(
                                        icon = Icons.Outlined.Security,
                                        title = "OneUI Finder & Root",
                                        subtitle = if (isRootSearchEnabled) "Root shell search active" else "Global permissions & root search",
                                        tint = Color(0xFF3B82F6),
                                        onClick = { selectedSubMenu = "apps_finder" }
                                    )
                                }
                            } else {
                            if (activeSub == "apps_icons") {
                            MetroSectionHeader(title = "APP ICONS & THIRD-PARTY PACKS")
                            MaterialYouCard {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                showIconPackSheet = true
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("App Icons & Icon Packs", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                            Text(iconDisplayMode.label + " • " + iconDisplayMode.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Open Icon Pack Settings", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    }

                                    OrionDivider()

                                    // Auto Keyboard Popup in All Apps
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onAutoShowKeyboardInAllAppsToggled(!autoShowKeyboardInAllApps)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Auto Keyboard Popup in All Apps", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Automatically focus search & pop up the keyboard when opening the App Drawer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = autoShowKeyboardInAllApps,
                                            onCheckedChange = {
                                                LauncherHaptics.playClick(context)
                                                onAutoShowKeyboardInAllAppsToggled(it)
                                            }
                                        )
                                    }

                                    OrionDivider()

                                    // Niagara-Style Right-Side Alphabet Slider
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onEnableNiagaraAlphabetSliderToggled(!enableNiagaraAlphabetSlider)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Niagara Alphabet Quick-Scroll Slider", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Show A–Z quick-scroll rail on the right edge of All Apps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = enableNiagaraAlphabetSlider,
                                            onCheckedChange = {
                                                LauncherHaptics.playClick(context)
                                                onEnableNiagaraAlphabetSliderToggled(it)
                                            }
                                        )
                                    }

                                    OrionDivider()

                                    // Gemini AI Smart Categorization
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !isAiCategorizingApps) {
                                                LauncherHaptics.playClick(context)
                                                onRunGeminiSmartCategorization(false)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("✨ Gemini AI Smart Categorization", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                            val aiSub = when {
                                                isAiCategorizingApps -> "Sorting installed apps with Gemini..."
                                                !aiCategorizationStatus.isNullOrBlank() -> aiCategorizationStatus
                                                geminiApiKey.isBlank() -> "Add Gemini API key in Home & AI settings to enable"
                                                else -> "Automatically organize all apps into smart categories"
                                            }
                                            Text(aiSub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        if (isAiCategorizingApps) {
                                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(Icons.Outlined.AutoAwesome, contentDescription = "Run AI Categorization", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                                        }
                                    }

                                    OrionDivider()

                                    // Auto-Categorize Newly Installed Apps
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onAutoAiCategorizeNewAppsToggled(!autoAiCategorizeNewApps)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Auto-Categorize New Apps", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Automatically sort newly installed apps using Gemini API", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = autoAiCategorizeNewApps,
                                            onCheckedChange = {
                                                LauncherHaptics.playClick(context)
                                                onAutoAiCategorizeNewAppsToggled(it)
                                            }
                                        )
                                    }

                                    OrionDivider()

                                    MetroActionRowItem(
                                        icon = Icons.Outlined.Category,
                                        title = "Edit App Categories",
                                        subtitle = "Create, rename, reorder & assign apps to categories",
                                        onClick = {
                                            onOpenCategoryManager()
                                        }
                                    )
                                }
                            }

                            }

                            if (activeSub == "apps_quick") {
                            MetroSectionHeader(title = "QUICK ACCESS RECOMMENDATIONS")
                            MaterialYouCard {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onAutoRecommendQuickAppsToggled(!autoRecommendQuickApps)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Auto-Recommend Most Used Apps", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Automatically populate Quick Access (6 Apps) with your most used apps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = autoRecommendQuickApps,
                                            onCheckedChange = {
                                                LauncherHaptics.playClick(context)
                                                onAutoRecommendQuickAppsToggled(it)
                                            }
                                        )
                                    }
                                    OrionDivider()
                                    MetroActionRowItem(
                                        icon = Icons.Outlined.AutoAwesome,
                                        title = "Fill Quick Access with Most Used Now",
                                        subtitle = "Set the top 6 most-used apps right away",
                                        onClick = {
                                            onApplyMostUsedToQuickAccess()
                                            android.widget.Toast.makeText(context, "Quick Access updated from most-used apps", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            }

                            }

                            if (activeSub == "apps_finder") {
                            MetroSectionHeader(title = "ONEUI FINDER • GLOBAL SEARCH & ROOT ACCESS")
                            MaterialYouCard {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onRequestFinderPermissions()
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Grant OneUI Finder Global Permissions", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                            Text("Allow contacts, calendar, all files & usage stats for deep global search", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        Icon(Icons.Outlined.Security, contentDescription = "Grant Permissions", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    }

                                    OrionDivider()

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onRequestRootAccess()
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Root Shell Global Search (su)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text(
                                                text = if (isRootSearchEnabled) "Root access granted • Deep package & system search active" else "Tap to request Superuser (su) permission for system-wide root search",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        OrionSwitch(
                                            checked = isRootSearchEnabled,
                                            onCheckedChange = {
                                                LauncherHaptics.playClick(context)
                                                onRequestRootAccess()
                                            }
                                        )
                                    }
                                }
                            }

                            }

                            if (activeSub == "apps_quick") {
                            MetroSectionHeader(title = "QUICK ACCESS SLOTS SCALE")
                            MaterialYouCard {
                                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Quick Access (6 Apps View) Size", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                        Text("${(sixAppsScale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Slider(
                                        colors = orionSliderColors(),
                                        value = sixAppsScale,
                                        onValueChange = { onSixAppsScaleChanged(it) },
                                        valueRange = 0.6f..1.8f,
                                        steps = 11
                                    )
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(0.8f, 0.9f, 1.0f, 1.2f, 1.4f).forEach { preset ->
                                            val isSelected = (sixAppsScale * 100).toInt() == (preset * 100).toInt()
                                            Surface(
                                                onClick = {
                                                    LauncherHaptics.playTick(context)
                                                    onSixAppsScaleChanged(preset)
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f).height(34.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "${(preset * 100).toInt()}%",
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            }
                            }
                        }
                    }
                }

                if (activeCat == "power_suite") {
                    item(key = "page_power_suite") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            SettingsPowerSuiteCard(
                                installedPackageNames = installedApps.map { it.packageName }
                            )
                        }
                    }
                }

                // -------------------------------------------------------------
                // 4. GESTURES SUB-PAGE
                // -------------------------------------------------------------
                if (activeCat == "gestures") {
                    item(key = "page_gestures") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            MetroSectionHeader(title = "SYSTEM & SCREEN GESTURES")
                            MaterialYouCard {
                                Column {
                                    // Upper-Screen Split Notification / Control Centre Swipe
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onEnableSplitNotificationSwipeToggled(!enableSplitNotificationSwipe)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Split Notification & Control Centre", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Swipe down above mid-screen: left opens Notifications, right opens Control Centre", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = enableSplitNotificationSwipe,
                                            onCheckedChange = {
                                                LauncherHaptics.playClick(context)
                                                onEnableSplitNotificationSwipeToggled(it)
                                            }
                                        )
                                    }

                                    if (enableSplitNotificationSwipe) {
                                        val leftPct = (notificationSplitRatio * 100).toInt()
                                        val rightPct = 100 - leftPct
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("Notifications ($leftPct%)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                Text("Control Centre ($rightPct%)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                            }
                                            Slider(
                                                colors = orionSliderColors(),
                                                value = notificationSplitRatio,
                                                onValueChange = onNotificationSplitRatioChanged,
                                                valueRange = 0.2f..0.8f
                                            )
                                        }
                                    }

                                    OrionDivider()

                                    // Vertical Scribble / Notification Zone Boundary Slider
                                    val topZonePct = (scribbleZoneTopRatio * 100).toInt()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("No-Scribble Top Zone (Panel Swipe)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium))
                                            Text("Top $topZonePct%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Text(
                                            text = "Above this line, gesture typing is ignored so Notification / Control Centre swipes feel instant",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        Slider(
                                            colors = orionSliderColors(),
                                            value = scribbleZoneTopRatio,
                                            onValueChange = onScribbleZoneTopRatioChanged,
                                            valueRange = 0.15f..0.75f
                                        )
                                    }

                                    OrionDivider()

                                    // Auto-Launch Single Scribble Match
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onAutoLaunchSingleScribbleMatchToggled(!autoLaunchSingleScribbleMatch)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Auto-Launch Sole Gesture Match", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Open the app immediately when only 1 match remains in gesture search", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = autoLaunchSingleScribbleMatch,
                                            onCheckedChange = {
                                                LauncherHaptics.playClick(context)
                                                onAutoLaunchSingleScribbleMatchToggled(it)
                                            }
                                        )
                                    }

                                    OrionDivider()

                                    // Scribble to Search
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onScribbleSearchToggled(!enableScribbleSearch)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Scribble to Search", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Draw letters or app names on home screen to search", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = enableScribbleSearch,
                                            onCheckedChange = { isChecked ->
                                                LauncherHaptics.playClick(context)
                                                onScribbleSearchToggled(isChecked)
                                            }
                                        )
                                    }

                                    if (enableScribbleSearch) {
                                        OrionDivider()
                                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Scribble Speed / Timeout",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium)
                                                )
                                                Text(
                                                    text = "$scribbleSpeedMs ms",
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "Delay window to finish multi-letter words or multi-stroke letters (200 ms = fast, 1200 ms = relaxed word writing)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Slider(
                                                colors = orionSliderColors(),
                                                value = scribbleSpeedMs.toFloat().coerceIn(200f, 1200f),
                                                onValueChange = { onScribbleSpeedChanged(it.toInt()) },
                                                valueRange = 200f..1200f,
                                                steps = 19,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }

                                        OrionDivider()

                                        // Magic Swipe Filter (Item 4: No ugly lines when just swiping)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    LauncherHaptics.playClick(context)
                                                    onSmartSwipeFilterToggled(!smartSwipeFilterEnabled)
                                                }
                                                .padding(16.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Magic Swipe Filter (No Ugly Swipe Lines)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                                Text("Suppresses ink trails during fast navigation swipes so swiping never leaves stray lines", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                            }
                                            OrionSwitch(
                                                checked = smartSwipeFilterEnabled,
                                                onCheckedChange = {
                                                    LauncherHaptics.playClick(context)
                                                    onSmartSwipeFilterToggled(it)
                                                }
                                            )
                                        }

                                        OrionDivider()

                                        // Apple Pencil Scribble Animation Tuner (Item 2)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    LauncherHaptics.playClick(context)
                                                    onOpenScribbleTuner()
                                                }
                                                .padding(16.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Apple Pencil Scribble Animation Tuner", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                                Text("Customize brush stroke types, tip sizes, pressure taper, streamline & liquid glow", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                            }
                                            Icon(Icons.Outlined.Draw, contentDescription = "Open Scribble Tuner", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                                        }

                                        OrionDivider()

                                        val petPrefs = remember(context) { context.getSharedPreferences("aether_widgets_prefs", android.content.Context.MODE_PRIVATE) }
                                        var petEnabled by remember { mutableStateOf(petPrefs.getBoolean("aether_pet_enabled", false)) }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    val next = !petEnabled
                                                    petEnabled = next
                                                    petPrefs.edit().putBoolean("aether_pet_enabled", next).apply()
                                                    LauncherHaptics.playClick(context)
                                                }
                                                .padding(16.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Aether Instant Command Pet", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                                Text("Floating draggable orb on Home for instant (<50ms) app, toggle & call commands", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                            }
                                            OrionSwitch(
                                                checked = petEnabled,
                                                onCheckedChange = { next ->
                                                    petEnabled = next
                                                    petPrefs.edit().putBoolean("aether_pet_enabled", next).apply()
                                                    LauncherHaptics.playClick(context)
                                                }
                                            )
                                        }
                                        if (petEnabled) {
                                            var petType by remember { mutableStateOf(petPrefs.getString("aether_pet_character", "pixel_muse") ?: "pixel_muse") }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState())
                                                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                listOf(
                                                    "pixel_muse" to "Pixel Muse",
                                                    "neko" to "Neko Cat",
                                                    "mochi_fox" to "Mochi Fox",
                                                    "astro_bot" to "Astro Bot"
                                                ).forEach { (id, label) ->
                                                    OrionChoiceSlot(
                                                        selected = petType == id,
                                                        onClick = {
                                                            LauncherHaptics.playClick(context)
                                                            petType = id
                                                            petPrefs.edit().putString("aether_pet_character", id).apply()
                                                        },
                                                        label = { Text(label, fontSize = 11.sp) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // -------------------------------------------------------------
                // 5. FOCUS & PRIVACY SUB-PAGE
                // -------------------------------------------------------------
                if (activeCat == "focus") {
                    item(key = "page_focus_privacy") {
                        var showLockedAppsPicker by remember { mutableStateOf(false) }
                        var lockedSearchQuery by remember { mutableStateOf("") }
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            MetroSectionHeader(title = "INDIVIDUAL APP LOCK & SECURITY")
                            MaterialYouCard {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onBiometricLockToggled(!isBiometricLockEnabled)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Individual App Lock", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Require PIN/Biometrics only when launching selected locked apps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = isBiometricLockEnabled,
                                            onCheckedChange = {
                                                LauncherHaptics.playClick(context)
                                                onBiometricLockToggled(it)
                                            }
                                        )
                                    }

                                    if (isBiometricLockEnabled) {
                                        OrionDivider()
                                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text("Lock Method Preference", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OrionChoiceSlot(
                                                    selected = lockMethod == "pin",
                                                    onClick = {
                                                        LauncherHaptics.playClick(context)
                                                        onLockMethodChanged("pin")
                                                    },
                                                    label = { Text("Custom 4-Digit PIN", style = MaterialTheme.typography.labelSmall) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                OrionChoiceSlot(
                                                    selected = lockMethod == "biometric",
                                                    onClick = {
                                                        LauncherHaptics.playClick(context)
                                                        onLockMethodChanged("biometric")
                                                    },
                                                    label = { Text("System Biometrics", style = MaterialTheme.typography.labelSmall) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            if (lockMethod == "pin") {
                                                Button(
                                                    onClick = {
                                                        LauncherHaptics.playClick(context)
                                                        onOpenSetPinDialog()
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.fillMaxWidth().height(42.dp)
                                                ) {
                                                    Icon(Icons.Outlined.Pin, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(if (customPin.isBlank()) "Set 4-Digit Secret PIN" else "Change 4-Digit PIN (PIN Set)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    LauncherHaptics.playClick(context)
                                                    showLockedAppsPicker = true
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Choose Locked Apps (${lockedAppPackages.size} locked)")
                                            }
                                        }
                                    }

                                    OrionDivider()

                                    // Mindful Pause
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onMindfulPauseToggled(!enableMindfulPause)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Mindful Pause for Distracting Apps", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Shows breathing guide & soothing audio before launching distracting apps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = enableMindfulPause,
                                            onCheckedChange = {
                                                LauncherHaptics.playClick(context)
                                                onMindfulPauseToggled(it)
                                            }
                                        )
                                    }

                                    if (enableMindfulPause) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text("Pause Duration", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf(5, 10, 15).forEach { sec ->
                                                    OrionChoiceSlot(
                                                        selected = mindfulPauseDurationSec == sec,
                                                        onClick = {
                                                            LauncherHaptics.playClick(context)
                                                            onMindfulPauseDurationChanged(sec)
                                                        },
                                                        label = { Text("${sec}s", fontWeight = FontWeight.SemiBold) },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (showLockedAppsPicker) {
                            val filteredLockApps = remember(installedApps, lockedSearchQuery) {
                                if (lockedSearchQuery.isBlank()) installedApps
                                else installedApps.filter { it.label.contains(lockedSearchQuery, ignoreCase = true) }
                            }
                            AlertDialog(
                                onDismissRequest = { showLockedAppsPicker = false },
                                title = { Text("Choose Locked Apps") },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = lockedSearchQuery,
                                            onValueChange = { lockedSearchQuery = it },
                                            placeholder = { Text("Filter apps...") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                                            items(filteredLockApps, key = { it.packageName }) { app ->
                                                val isLocked = app.packageName in lockedAppPackages
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            LauncherHaptics.playClick(context)
                                                            onToggleAppLocked(app.packageName)
                                                        }
                                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(app.label, style = MaterialTheme.typography.bodyMedium)
                                                    Checkbox(
                                                        checked = isLocked,
                                                        onCheckedChange = {
                                                            LauncherHaptics.playClick(context)
                                                            onToggleAppLocked(app.packageName)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = { showLockedAppsPicker = false }) { Text("Done") }
                                }
                            )
                        }
                    }
                }

                // -------------------------------------------------------------
                // 6. FEEDS & CONTENT SUB-PAGE
                // -------------------------------------------------------------
                if (activeCat == "feeds") {
                    item(key = "page_feeds_content") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            MetroSectionHeader(title = "NEWS FEEDS & RSS INTEGRATION")
                            MaterialYouCard {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onNewsFeedToggled(!showNewsFeed)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Enable News Feed", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text(if (showNewsFeed) "Swipe left on home to view RSS news" else "News feed disabled for maximum minimalism", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = showNewsFeed,
                                            onCheckedChange = {
                                                LauncherHaptics.playClick(context)
                                                onNewsFeedToggled(it)
                                            }
                                        )
                                    }

                                    if (showNewsFeed) {
                                        OrionDivider()
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenRssManager() }
                                                .padding(16.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("RSS News Feeds Manager", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                                Text("Add, remove, or customize your RSS news feeds", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                            }
                                            Icon(Icons.Outlined.ChevronRight, contentDescription = "Open Feeds Manager", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
                                        }
                                    }

                                    OrionDivider()

                                    // Time Away
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                onTimeAwayToggled(!showTimeAway)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Time Away Screen", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text(if (showTimeAway) "Digital wellbeing & screen-free metrics page active" else "Time Away screen hidden from swipe ring", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = showTimeAway,
                                            onCheckedChange = {
                                                LauncherHaptics.playClick(context)
                                                onTimeAwayToggled(it)
                                            }
                                        )
                                    }
                                }
                            }

                            if (showNewsFeed) {
                                MetroSectionHeader(title = "READER DISPLAY & SYNC")
                                MaterialYouCard {
                                    Column {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    LauncherHaptics.playClick(context)
                                                    onRssCompactModeToggled(!rssCompactMode)
                                                }
                                                .padding(16.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Compact Headlines", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                                Text("Minimalist text-only headline list without snippet cards", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                            }
                                            OrionSwitch(
                                                checked = rssCompactMode,
                                                onCheckedChange = {
                                                    LauncherHaptics.playClick(context)
                                                    onRssCompactModeToggled(it)
                                                }
                                            )
                                        }

                                        OrionDivider()

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    LauncherHaptics.playClick(context)
                                                    onRssShowThumbnailsToggled(!rssShowThumbnails)
                                                }
                                                .padding(16.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Article Cover Thumbnails", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                                Text("Show lead images inside the full news feed view", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                            }
                                            OrionSwitch(
                                                checked = rssShowThumbnails,
                                                onCheckedChange = {
                                                    LauncherHaptics.playClick(context)
                                                    onRssShowThumbnailsToggled(it)
                                                }
                                            )
                                        }

                                        OrionDivider()

                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Reader Text Size", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                                Text("${(rssFontScale * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                            }
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf(0.88f to "Compact", 1.0f to "Standard", 1.18f to "Large").forEach { (scale, label) ->
                                                    val selected = kotlin.math.abs(rssFontScale - scale) < 0.04f
                                                    OrionChoiceSlot(
                                                        selected = selected,
                                                        onClick = {
                                                            LauncherHaptics.playTick(context)
                                                            onRssFontScaleChanged(scale)
                                                        },
                                                        label = { Text(label, maxLines = 1, softWrap = false) },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }

                                        OrionDivider()

                                        MetroActionRowItem(
                                            icon = Icons.Outlined.Refresh,
                                            title = "Refresh All Feeds Now",
                                            subtitle = "Sync subscribed RSS sources immediately",
                                            onClick = {
                                                LauncherHaptics.playClick(context)
                                                onManualRefreshRss()
                                                android.widget.Toast.makeText(context, "Refreshing RSS news feeds…", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // -------------------------------------------------------------
                // 7. BACKUP & RESTORE SUB-PAGE
                // -------------------------------------------------------------
                if (activeCat == "backup") {
                    item(key = "page_backup_restore") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            MetroSectionHeader(title = "EXPORT & IMPORT PREFERENCES")
                            MaterialYouCard {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenBackupSheet() }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Backup & Restore Setup", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Export or import launcher settings and layout as JSON", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        Icon(Icons.Outlined.ChevronRight, contentDescription = "Backup and Restore", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
                                    }
                                    OrionDivider()
                                    val lastAutoTs = remember { com.freelauncher.app.data.service.AutoBackupManager.lastBackupTimestamp(context) }
                                    val backupScope = rememberCoroutineScope()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                backupScope.launch {
                                                    val ok = com.freelauncher.app.data.service.AutoBackupManager.restoreLatestBackup(context)
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        if (ok) "Restored latest auto-backup!" else "No local auto-backup found yet",
                                                        android.widget.Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Restore Last Auto-Backup", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text(
                                                if (lastAutoTs > 0L) "Local snapshot available · Tap to restore prefs" else "Automatic local backup runs every 30 minutes",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        Icon(Icons.Outlined.ChevronRight, contentDescription = "Restore Auto-Backup", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // -------------------------------------------------------------
                // 8. ABOUT NOMA SUB-PAGE (DIRECT SHOW DETAILS, CREDITS, DONATIONS & FEEDBACK)
                // -------------------------------------------------------------
                if (activeCat == "developer") {
                    item(key = "page_developer_options") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            MetroSectionHeader(title = "MOTION & TACTILE ENGINE")
                            MaterialYouCard {
                                Column {
                                    SettingsSubMenuRow(
                                        title = "Motion & Transitions",
                                        subtitle = "Continuous canvas, curves & spring physics",
                                        icon = Icons.Outlined.Animation,
                                        tint = Color(0xFF06B6D4),
                                        onClick = {
                                            selectedSubMenu = null
                                            selectedCategory = "animations"
                                        }
                                    )
                                    OrionDivider()
                                    SettingsSubMenuRow(
                                        title = "Haptics & Tactile Engine",
                                        subtitle = if (hapticsConfig.masterEnabled) "Linear motor • ${(hapticsConfig.intensity * 100).toInt()}%" else "Disabled",
                                        icon = Icons.Outlined.Vibration,
                                        tint = Color(0xFFEC4899),
                                        onClick = {
                                            selectedSubMenu = null
                                            selectedCategory = "haptics"
                                        }
                                    )
                                }
                            }

                            MetroSectionHeader(title = "DRAWER OVERRIDES")
                            MaterialYouCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            LauncherHaptics.playClick(context)
                                            onPixelDrawerForceLabelsChanged(!pixelDrawerForceLabels)
                                        }
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Force App Names in Pixel Drawer", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                        Text("Keep app labels visible even at 6–7 columns per row", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                    }
                                    OrionSwitch(checked = pixelDrawerForceLabels, onCheckedChange = onPixelDrawerForceLabelsChanged)
                                }
                            }

                            MetroSectionHeader(title = "WIDGET DECK OVERRIDES")
                            MaterialYouCard {
                                val widgetPrefs = remember(context) {
                                    context.getSharedPreferences("aether_widgets_prefs", android.content.Context.MODE_PRIVATE)
                                }
                                var showStackIndicator by remember {
                                    mutableStateOf(widgetPrefs.getBoolean("dev_show_stack_indicator", false))
                                }
                                var widgetSwipeAnim by remember {
                                    mutableStateOf(widgetPrefs.getString("dev_widget_swipe_anim", "standard") ?: "standard")
                                }
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val next = !showStackIndicator
                                                showStackIndicator = next
                                                widgetPrefs.edit().putBoolean("dev_show_stack_indicator", next).apply()
                                                LauncherHaptics.playClick(context)
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Show Stacked Widget Indicator Dots", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Display page dots below stacked widgets (hidden by default)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        OrionSwitch(
                                            checked = showStackIndicator,
                                            onCheckedChange = { next ->
                                                showStackIndicator = next
                                                widgetPrefs.edit().putBoolean("dev_show_stack_indicator", next).apply()
                                                LauncherHaptics.playClick(context)
                                            }
                                        )
                                    }
                                    OrionDivider()
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Stacked Widget Swipe Style", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                        Text("Experimental 3D transition effects when swiping stacked widgets", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(
                                                "standard" to "Standard",
                                                "book" to "Book",
                                                "cube" to "Cube",
                                                "depth" to "Depth",
                                                "fade" to "Fade"
                                            ).forEach { (key, label) ->
                                                val selected = widgetSwipeAnim == key
                                                OrionChoiceSlot(
                                                    selected = selected,
                                                    onClick = {
                                                        LauncherHaptics.playClick(context)
                                                        widgetSwipeAnim = key
                                                        widgetPrefs.edit().putString("dev_widget_swipe_anim", key).apply()
                                                    },
                                                    label = { Text(label) }
                                                )
                                            }
                                        }
                                    }
                                    OrionDivider()
                                    var showDiagDialog by remember { mutableStateOf(false) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                LauncherHaptics.playClick(context)
                                                showDiagDialog = true
                                            }
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Structured Diagnostics & Startup Log", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                                            Text("Cold start: ${com.freelauncher.app.data.service.AetherDiagnostics.coldStartMs}ms · Tap to inspect ring buffer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        Icon(Icons.Outlined.ChevronRight, contentDescription = "Diagnostics", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    if (showDiagDialog) {
                                        androidx.compose.ui.window.Dialog(onDismissRequest = { showDiagDialog = false }) {
                                            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 6.dp) {
                                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Text("Aether Diagnostics", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                                    Text(
                                                        text = com.freelauncher.app.data.service.AetherDiagnostics.snapshotText(),
                                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 10.sp),
                                                        modifier = Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())
                                                    )
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                                        TextButton(onClick = { showDiagDialog = false }) { Text("Close") }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeCat == "about") {
                    item(key = "page_about_noma") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            MaterialYouCard {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AndroidView(
                                        factory = { ctx ->
                                            android.widget.ImageView(ctx).apply {
                                                setImageDrawable(ctx.packageManager.getApplicationIcon(ctx.packageName))
                                            }
                                        },
                                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                                    )
                                    Text(
                                        text = "Aether Launcher",
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.combinedClickable(
                                            onClick = {},
                                            onLongClick = {
                                                LauncherHaptics.playClick(context)
                                                val newStatus = !disableSixAppsView
                                                onDisableSixAppsViewToggled(newStatus)
                                                val msg = if (newStatus) "Quick Access (6 Apps) Disabled • Direct Home <-> App Drawer" else "Quick Access (6 Apps) Enabled"
                                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                    )
                                    Text(
                                        text = "Version ${BuildConfig.VERSION_NAME} • com.aether.launcher",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "A calm, glassmorphic Android launcher with spatial pages, Scribble Search, RSS news feeds, and usage-aware Quick Access.",
                                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }

                            MetroSectionHeader(title = "REPOSITORY & CREDITS")
                            AppUpdateCard()
                            MaterialYouCard {
                                Column {
                                    MetroActionRowItem(
                                        icon = Icons.Outlined.Code,
                                        title = "Aether Launcher Repository",
                                        subtitle = "github.com/dhirendrabhatta29-lab/Aether_Launcher",
                                        onClick = { openUrl("https://github.com/dhirendrabhatta29-lab/Aether_Launcher") }
                                    )

                                    OrionDivider()

                                    MetroActionRowItem(
                                        icon = Icons.Outlined.Groups,
                                        title = "Upstream NOMA Launcher",
                                        subtitle = "github.com/amalsnair535/noma-Launcher",
                                        onClick = { openUrl("https://github.com/amalsnair535/noma-Launcher") }
                                    )
                                }
                            }

                            // Footer
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Aether Launcher • Crafted by Dhirendra Bhatta",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp
                                    ),
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }

                // Footer
                item(key = "footer") {
                    if (activeCat == "index") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    android.widget.ImageView(ctx).apply {
                                        setImageDrawable(ctx.packageManager.getApplicationIcon(ctx.packageName))
                                    }
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Version ${com.freelauncher.app.BuildConfig.VERSION_NAME} • Minimalist, focused, intelligent",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                            )
                        }
                    } else {
                        OrionPageFooter(style = activeOrionStyle)
                    }
                }
            }
            }
            }
        }
    }

    if (showIconPackSheet) {
        IconPackSheet(
            iconDisplayMode = iconDisplayMode,
            selectedIconPackPackage = selectedIconPackPackage,
            installedIconPacks = installedIconPacks,
            minimalIconPackConfig = minimalIconPackConfig,
            onIconDisplayModeChanged = onIconDisplayModeChanged,
            onSelectedIconPackChanged = onSelectedIconPackChanged,
            onOpenMinimalIconPackCreator = onOpenMinimalIconPackCreator,
            installedApps = installedApps,
            iconPackManager = iconPackManager,
            geminiApiKey = geminiApiKey,
            aiIconRecipesCount = aiIconRecipesCount,
            isAnalyzingAiIcons = isAnalyzingAiIcons,
            aiIconStatus = aiIconStatus,
            onRunGeminiIconAssistant = onRunGeminiIconAssistant,
            onClearAiIcons = onClearAiIcons,
            onDismiss = { showIconPackSheet = false }
        )
    }
}

@Composable
private fun MetroActionRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val accent = LocalOrionAccent.current
    val (badgeBg, badgeFg) = remember(accent, cs, isDark) { orionTonalPair(accent, cs, isDark) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(badgeBg, OrionScallopShape(lobes = 6)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, fontSize = 15.5.sp),
                    color = cs.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
            contentDescription = "Open Link",
            tint = cs.onSurfaceVariant.copy(alpha = 0.72f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SettingsStatusPill(
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.14f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
            color = accent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun SearchBarBlurSettingsCard(context: android.content.Context) {
    val config by com.freelauncher.app.ui.util.SearchBarBlurStore.observe(context).collectAsState()
    MaterialYouCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Live Mini Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(
                        0.9.dp,
                        androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.08f))),
                        RoundedCornerShape(24.dp)
                    )
            ) {
                com.freelauncher.app.ui.util.SearchBarGlassBackdrop(
                    config = config,
                    cornerRadius = 24.dp,
                    modifier = Modifier.matchParentSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Search apps, files, math...",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
            }

            // Preset Chips Header + Reset
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Style Presets",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Surface(
                    onClick = {
                        LauncherHaptics.playClick(context)
                        com.freelauncher.app.ui.util.SearchBarBlurStore.update(context) {
                            com.freelauncher.app.ui.util.SearchBarBlurConfig()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // 3x2 Preset Grid
            val blurPresets = listOf(
                listOf(
                    "frosted" to Triple("Frosted", 85, 0.30f),
                    "liquid" to Triple("Liquid", 110, 0.22f),
                    "prism" to Triple("Prism", 100, 0.26f)
                ),
                listOf(
                    "vapor" to Triple("Vapor", 145, 0.18f),
                    "clear" to Triple("Clear", 48, 0.14f),
                    "dark" to Triple("Dark", 95, 0.52f)
                )
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                blurPresets.forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPresets.forEach { (presetKey, spec) ->
                            val active = config.preset == presetKey
                            Surface(
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    com.freelauncher.app.ui.util.SearchBarBlurStore.update(context) {
                                        it.copy(
                                            preset = presetKey,
                                            blurRadiusPx = spec.second,
                                            tintAlpha = spec.third
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                contentColor = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f).height(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(spec.first, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        LauncherHaptics.playClick(context)
                        com.freelauncher.app.ui.util.SearchBarBlurStore.update(context) {
                            it.copy(blurEnabled = !it.blurEnabled)
                        }
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Independent Search Bar Blur", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                    Text("Real-time frosted blur behind Finder & All Apps search pills", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
                OrionSwitch(
                    checked = config.blurEnabled,
                    onCheckedChange = { enabled ->
                        com.freelauncher.app.ui.util.SearchBarBlurStore.update(context) {
                            it.copy(blurEnabled = enabled)
                        }
                    }
                )
            }

            if (config.blurEnabled) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Blur Intensity", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    Text("${config.blurRadiusPx} px", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    colors = orionSliderColors(),
                    value = config.blurRadiusPx.toFloat(),
                    onValueChange = { v ->
                        com.freelauncher.app.ui.util.SearchBarBlurStore.update(context) {
                            it.copy(blurRadiusPx = v.toInt())
                        }
                    },
                    valueRange = 16f..160f
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Glass Tint Opacity", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                Text("${(config.tintAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                colors = orionSliderColors(),
                value = config.tintAlpha,
                onValueChange = { v ->
                    com.freelauncher.app.ui.util.SearchBarBlurStore.update(context) {
                        it.copy(tintAlpha = v)
                    }
                },
                valueRange = 0.05f..0.75f
            )
        }
    }
}

@Composable
private fun SettingsSubMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                LauncherHaptics.playClick(context)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(tint.copy(alpha = 0.18f), OrionScallopShape(lobes = 6)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, fontSize = 15.5.sp),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = cs.onSurfaceVariant.copy(alpha = 0.72f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun MetroSectionHeader(title: String) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val accent = LocalOrionAccent.current
    val (_, tonalFg) = remember(accent, cs, isDark) { orionTonalPair(accent, cs, isDark) }
    Text(
        text = formatOrionSectionTitle(title),
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.1.sp,
            fontSize = 14.sp
        ),
        color = tonalFg,
        modifier = Modifier.padding(start = 10.dp, top = 6.dp, bottom = 2.dp)
    )
}

@Composable
private fun ClockStyleCard(
    style: ClockStyle,
    isSelected: Boolean,
    previewTime: Date,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val accent = LocalOrionAccent.current
    val (tonalBg, tonalFg) = remember(accent, cs, isDark) { orionTonalPair(accent, cs, isDark) }
    Surface(
        modifier = Modifier
            .width(170.dp)
            .height(132.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = if (isSelected) tonalBg else cs.surfaceContainer.copy(alpha = 0.85f),
        border = androidx.compose.foundation.BorderStroke(
            if (isSelected) 1.5.dp else 1.dp,
            if (isSelected) tonalFg else cs.outline.copy(alpha = 0.18f)
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .requiredSize(280.dp, 200.dp)
                        .scale(0.38f),
                    contentAlignment = Alignment.Center
                ) {
                    val previewTimeFlow = remember(previewTime) { kotlinx.coroutines.flow.MutableStateFlow(previewTime) }
                    MinimalistClock(
                        timeFlow = previewTimeFlow,
                        clockStyle = style
                    )
                }
            }
            Text(
                text = style.displayName,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 10.5.sp
                ),
                color = if (isSelected) tonalFg else cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun MaterialYouCard(
    content: @Composable () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val accent = LocalOrionAccent.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = cs.surfaceContainerHigh.copy(alpha = 0.84f),
        contentColor = cs.onSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.14f))
    ) {
        content()
    }
}
