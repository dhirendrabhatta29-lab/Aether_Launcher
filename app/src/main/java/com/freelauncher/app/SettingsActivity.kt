package com.freelauncher.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.freelauncher.app.ui.components.*
import com.freelauncher.app.ui.theme.FreeLauncherTheme
import com.freelauncher.app.ui.viewmodel.LauncherViewModel

/**
 * Dedicated Settings Activity so Aether Settings appears as its own card in Android Recents,
 * allowing seamless switching between Settings, Home, and other apps.
 */
class SettingsActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private val stickyFontPickerLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                try {
                    filesDir.listFiles { _, name -> name.startsWith("sticky_custom_font_") }?.forEach { it.delete() }
                    val destFile = java.io.File(filesDir, "sticky_custom_font_${System.currentTimeMillis()}.ttf")
                    contentResolver.openInputStream(uri)?.use { input ->
                        destFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    viewModel.setStickyNoteFontPath(destFile.absolutePath)
                    android.widget.Toast.makeText(this, "Custom sticky note font applied!", android.widget.Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    android.widget.Toast.makeText(this, "Could not load font file", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)

        setContent {
            val state by viewModel.uiState.collectAsState()

            LaunchedEffect(Unit) {
                com.freelauncher.app.ui.util.LiveBlurEngine.applyWindowLiveBlur(window, 135)
            }

            FreeLauncherTheme(
                themeMode = state.themeMode,
                launcherFont = state.fontFamily,
                designElementStyle = state.designElementStyle,
                liquidGlassPreset = state.liquidGlassPreset,
                accentPreset = state.themeAccentPreset,
                contrastMode = state.themeContrastMode
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val guideBlurDp by androidx.compose.animation.core.animateDpAsState(
                        targetValue = if (state.showOnboardingGuide) 22.dp else 0.dp,
                        animationSpec = androidx.compose.animation.core.tween(220),
                        label = "settings_guide_blur"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (guideBlurDp > 0.5.dp) Modifier.blur(guideBlurDp) else Modifier)
                    ) {
                        SettingsPrimaryContent(state)
                    }
                    SettingsSubOverlays(state)
                }
            }
        }
    }

    @Composable
    private fun SettingsPrimaryContent(state: com.freelauncher.app.ui.viewmodel.LauncherUiState) {
                    SettingsSheet(
                        currentClockStyle = state.clockStyle,
                        currentFont = state.fontFamily,
                        currentTheme = state.themeMode,
                        currentWallpaperId = state.wallpaperId,
                        customWallpaperUri = state.customWallpaperUri,
                        userWallpapers = state.customWallpapers,
                        showGestureHints = state.showGestureHints,
                        showNewsFeed = state.showNewsFeed,
                        showTimeAway = state.showTimeAway,
                        showWeatherBatteryGlance = state.showWeatherBatteryGlance,
                        enableScribbleSearch = state.enableScribbleSearch,
                        scribbleSpeedMs = state.scribbleSpeedMs,
                        enableMindfulPause = state.enableMindfulPause,
                        mindfulPauseDurationSec = state.mindfulPauseDurationSec,
                        onMindfulPauseDurationChanged = { viewModel.setMindfulPauseDurationSec(it) },
                        sixAppsScale = state.sixAppsScale,
                        temperatureUnit = state.temperatureUnit,
                        currentGreeting = state.customGreeting,
                        isBiometricLockEnabled = state.isBiometricLockEnabled,
                        lockMethod = state.lockMethod,
                        customPin = state.customPin,
                        lockedAppPackages = state.lockedAppPackages,
                        onToggleAppLocked = { viewModel.toggleAppLocked(it) },
                        onClockStyleChanged = { viewModel.setClockStyle(it) },
                        onFontChanged = { viewModel.setFontFamily(it) },
                        onThemeChanged = { viewModel.setThemeMode(it) },
                        onOpenWallpaperPicker = { viewModel.setWallpaperPickerVisible(true) },
                        onGestureHintsToggled = { viewModel.setShowGestureHints(it) },
                        onScribbleSearchToggled = { viewModel.setScribbleSearchEnabled(it) },
                        onScribbleSpeedChanged = { viewModel.setScribbleSpeedMs(it) },
                        onMindfulPauseToggled = { viewModel.setMindfulPauseEnabled(it) },
                        onSixAppsScaleChanged = { viewModel.setSixAppsScale(it) },
                        onNewsFeedToggled = { viewModel.setShowNewsFeed(it) },
                        onTimeAwayToggled = { viewModel.setShowTimeAway(it) },
                        onWeatherBatteryGlanceToggled = { viewModel.toggleWeatherBatteryGlance(it) },
                        onTemperatureUnitChanged = { viewModel.setTemperatureUnit(it) },
                        onGreetingChanged = { viewModel.setCustomGreeting(it) },
                        onBiometricLockToggled = { viewModel.setBiometricLockEnabled(it) },
                        onLockMethodChanged = { viewModel.setLockMethod(it) },
                        onOpenSetPinDialog = { viewModel.setSetPinDialogVisible(true) },
                        onOpenCategoryManager = { viewModel.setCategoryManagerSheetVisible(true) },
                        onOpenRssManager = { viewModel.setRssManagerVisible(true) },
                        onOpenOnboardingGuide = { viewModel.setOnboardingGuideVisible(true) },
                        onOpenAboutSheet = { viewModel.setAboutSheetVisible(true) },
                        onOpenBackupSheet = { viewModel.setBackupSheetVisible(true) },
                        enableLandscapeMode = state.enableLandscapeMode,
                        onLandscapeModeToggled = { viewModel.setLandscapeModeEnabled(it) },
                        appDrawerStyle = state.appDrawerStyle,
                        onAppDrawerStyleChanged = { viewModel.setAppDrawerStyle(it) },
                        iconDisplayMode = state.iconDisplayMode,
                        selectedIconPackPackage = state.selectedIconPackPackage,
                        installedIconPacks = state.installedIconPacks,
                        minimalIconPackConfig = state.minimalIconPackConfig,
                        onIconDisplayModeChanged = { viewModel.setIconDisplayMode(it) },
                        onSelectedIconPackChanged = { viewModel.setSelectedIconPack(it) },
                        onOpenMinimalIconPackCreator = { viewModel.setShowMinimalIconPackCreator(true) },
                        hideEverythingOnHome = state.hideEverythingOnHome,
                        onHideEverythingOnHomeToggled = { viewModel.setHideEverythingOnHome(it) },
                        disableSixAppsView = state.disableSixAppsView,
                        onDisableSixAppsViewToggled = { viewModel.setDisableSixAppsView(it) },
                        installedApps = state.installedApps,
                        iconPackManager = viewModel.iconPackManager,
                        designElementStyle = state.designElementStyle,
                        liquidGlassPreset = state.liquidGlassPreset,
                        onDesignElementStyleChanged = { viewModel.setDesignElementStyle(it) },
                        onLiquidGlassPresetChanged = { viewModel.setLiquidGlassPreset(it) },
                        autoShowKeyboardInAllApps = state.autoShowKeyboardInAllApps,
                        onAutoShowKeyboardInAllAppsToggled = { viewModel.setAutoShowKeyboardInAllApps(it) },
                        smartSwipeFilterEnabled = state.scribbleTunerConfig.smartSwipeFilter,
                        onSmartSwipeFilterToggled = {
                            viewModel.updateScribbleTunerConfig(state.scribbleTunerConfig.copy(smartSwipeFilter = it))
                        },
                        onOpenScribbleTuner = { viewModel.setScribbleTunerSheetVisible(true) },
                        onOpenPageManager = { viewModel.setPageManagerSheetVisible(true) },
                        onOpenWidgetsSection = { finish() },
                        onRequestFinderPermissions = {},
                        onRequestRootAccess = {
                            viewModel.requestRootForFinder { granted ->
                                val msg = if (granted) "Root Access (su) Granted for OneUI Finder" else "Root Access Unavailable or Denied"
                                android.widget.Toast.makeText(this@SettingsActivity, msg, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        isRootSearchEnabled = state.isRootSearchEnabled,
                        forceLiquidGlassWidgets = state.forceLiquidGlassWidgets,
                        onForceLiquidGlassWidgetsToggled = { viewModel.setForceLiquidGlassWidgets(it) },
                        finderButtonPlacement = state.finderButtonPlacement,
                        onFinderButtonPlacementChanged = { viewModel.setFinderButtonPlacement(it) },
                        autoRecommendQuickApps = state.autoRecommendQuickApps,
                        onAutoRecommendQuickAppsToggled = { viewModel.setAutoRecommendQuickApps(it) },
                        onApplyMostUsedToQuickAccess = { viewModel.applyMostUsedToQuickAccess() },
                        frostedSectionBackgrounds = state.frostedSectionBackgrounds,
                        onFrostedSectionBackgroundsToggled = { viewModel.setFrostedSectionBackgrounds(it) },
                        frostIntensity = state.frostIntensity,
                        onFrostIntensityChanged = { viewModel.setFrostIntensity(it) },
                        onAddHomeWidget = { finish() },
                        autoLaunchSingleScribbleMatch = state.autoLaunchSingleScribbleMatch,
                        onAutoLaunchSingleScribbleMatchToggled = { viewModel.setAutoLaunchSingleScribbleMatch(it) },
                        enableSplitNotificationSwipe = state.enableSplitNotificationSwipe,
                        onEnableSplitNotificationSwipeToggled = { viewModel.setEnableSplitNotificationSwipe(it) },
                        notificationSplitRatio = state.notificationSplitRatio,
                        onNotificationSplitRatioChanged = { viewModel.setNotificationSplitRatio(it) },
                        scribbleZoneTopRatio = state.scribbleZoneTopRatio,
                        onScribbleZoneTopRatioChanged = { viewModel.setScribbleZoneTopRatio(it) },
                        geminiApiKey = state.geminiApiKey,
                        geminiKeyStatus = state.geminiKeyStatus,
                        onGeminiApiKeyChanged = { viewModel.setGeminiApiKey(it) },
                        onVerifyGeminiKey = { viewModel.verifyCurrentGeminiKey() },
                        enableNiagaraAlphabetSlider = state.enableNiagaraAlphabetSlider,
                        onEnableNiagaraAlphabetSliderToggled = { viewModel.setEnableNiagaraAlphabetSlider(it) },
                        enableRootDoubleTapSleep = state.enableRootDoubleTapSleep,
                        onEnableRootDoubleTapSleepToggled = { viewModel.setEnableRootDoubleTapSleep(it) },
                        showTelemetryHomeWidget = state.showTelemetryHomeWidget,
                        onShowTelemetryHomeWidgetToggled = { viewModel.setShowTelemetryHomeWidget(it) },
                        clockBackgroundStyle = state.clockBackgroundStyle,
                        onClockBackgroundStyleChanged = { viewModel.setClockBackgroundStyle(it) },
                        homeQuickIconsStyle = state.homeQuickIconsStyle,
                        onHomeQuickIconsStyleChanged = { viewModel.setHomeQuickIconsStyle(it) },
                        homeQuickIconsSizeDp = state.homeQuickIconsSizeDp,
                        onHomeQuickIconsSizeDpChanged = { viewModel.setHomeQuickIconsSizeDp(it) },
                        homeQuickIconKeys = state.homeQuickIconKeys,
                        onToggleHomeQuickIcon = { viewModel.toggleHomeQuickIcon(it) },
                        onMoveHomeQuickIcon = { key, delta -> viewModel.moveHomeQuickIcon(key, delta) },
                        showHomeStickyNote = state.showHomeStickyNote,
                        onShowHomeStickyNoteToggled = { viewModel.setShowHomeStickyNote(it) },
                        stickyNoteStyle = state.stickyNoteStyle,
                        onStickyNoteStyleChanged = { viewModel.setStickyNoteStyle(it) },
                        stickyNoteFontPath = state.stickyNoteFontPath,
                        onPickStickyNoteFont = {
                            stickyFontPickerLauncher.launch(
                                arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream", "*/*")
                            )
                        },
                        onResetStickyNoteFont = { viewModel.setStickyNoteFontPath("") },
                        enableLoopingHomeSwipes = state.enableLoopingHomeSwipes,
                        onEnableLoopingHomeSwipesToggled = { viewModel.setEnableLoopingHomeSwipes(it) },
                        pageTransitionPreset = state.pageTransitionPreset,
                        onPageTransitionPresetChanged = { viewModel.setPageTransitionPreset(it) },
                        animSlideEnabled = state.animSlideEnabled,
                        onAnimSlideEnabledToggled = { viewModel.setAnimSlideEnabled(it) },
                        animSlideDurationMs = state.animSlideDurationMs,
                        onAnimSlideDurationMsChanged = { viewModel.setAnimSlideDurationMs(it) },
                        animSlideDistanceFraction = state.animSlideDistanceFraction,
                        onAnimSlideDistanceFractionChanged = { viewModel.setAnimSlideDistanceFraction(it) },
                        animFadeEnabled = state.animFadeEnabled,
                        onAnimFadeEnabledToggled = { viewModel.setAnimFadeEnabled(it) },
                        animFadeDurationMs = state.animFadeDurationMs,
                        onAnimFadeDurationMsChanged = { viewModel.setAnimFadeDurationMs(it) },
                        animScaleEnabled = state.animScaleEnabled,
                        onAnimScaleEnabledToggled = { viewModel.setAnimScaleEnabled(it) },
                        animScaleFactor = state.animScaleFactor,
                        onAnimScaleFactorChanged = { viewModel.setAnimScaleFactor(it) },
                        animUseSpringPhysics = state.animUseSpringPhysics,
                        onAnimUseSpringPhysicsToggled = { viewModel.setAnimUseSpringPhysics(it) },
                        animSpringDamping = state.animSpringDamping,
                        onAnimSpringDampingChanged = { viewModel.setAnimSpringDamping(it) },
                        animSpringStiffness = state.animSpringStiffness,
                        onAnimSpringStiffnessChanged = { viewModel.setAnimSpringStiffness(it) },
                        animWallpaperDurationMs = state.animWallpaperDurationMs,
                        onAnimWallpaperDurationMsChanged = { viewModel.setAnimWallpaperDurationMs(it) },
                        uniformSwipeToHomeAnim = state.uniformSwipeToHomeAnim,
                        onUniformSwipeToHomeAnimToggled = { viewModel.setUniformSwipeToHomeAnim(it) },
                        uniformHomeAnimStyle = state.uniformHomeAnimStyle,
                        onUniformHomeAnimStyleChanged = { viewModel.setUniformHomeAnimStyle(it) },
                        enableSamsungPagerCanvas = state.enableSamsungPagerCanvas,
                        onEnableSamsungPagerCanvasToggled = { viewModel.setEnableSamsungPagerCanvas(it) },
                        onResetAnimationsToDefaults = { viewModel.resetAnimationsToDefaults() },
                        hapticsConfig = state.hapticsConfig,
                        onUpdateHapticsConfig = { viewModel.updateHapticsConfig(it) },
                        onResetHapticsToDefaults = { viewModel.resetHapticsToDefaults() },
                        selectedTelemetryMetrics = state.selectedTelemetryMetrics,
                        onToggleTelemetryMetric = { viewModel.toggleTelemetryMetric(it) },
                        autoLaunchSingleAllAppsMatch = state.autoLaunchSingleAllAppsMatch,
                        onAutoLaunchSingleAllAppsMatchToggled = { viewModel.setAutoLaunchSingleAllAppsMatch(it) },
                        isAiCategorizingApps = state.isAiCategorizingApps,
                        aiCategorizationStatus = state.aiCategorizationStatus,
                        autoAiCategorizeNewApps = state.autoAiCategorizeNewApps,
                        onRunGeminiSmartCategorization = { onlyUncat -> viewModel.runGeminiSmartCategorization(onlyUncat) },
                        onAutoAiCategorizeNewAppsToggled = { viewModel.setAutoAiCategorizeNewApps(it) },
                        geminiGreetingIntervalMin = state.geminiGreetingIntervalMin,
                        isRefreshingGeminiGreeting = state.isRefreshingGeminiGreeting,
                        onGeminiGreetingIntervalChanged = { viewModel.setGeminiGreetingIntervalMin(it) },
                        onRefreshGeminiGreetingNow = { viewModel.refreshGeminiGreeting(force = true) },
                        homeElementsConfig = state.homeElementsConfig,
                        onHomeElementsConfigChanged = { viewModel.updateHomeElementsConfig(it) },
                        pixelDrawerColumns = state.pixelDrawerColumns,
                        onPixelDrawerColumnsChanged = { viewModel.setPixelDrawerColumns(it) },
                        pixelDrawerIconSizeDp = state.pixelDrawerIconSizeDp,
                        onPixelDrawerIconSizeDpChanged = { viewModel.setPixelDrawerIconSizeDp(it) },
                        pixelDrawerForceLabels = state.pixelDrawerForceLabels,
                        onPixelDrawerForceLabelsChanged = { viewModel.setPixelDrawerForceLabels(it) },
                        developerOptionsUnlocked = state.developerOptionsUnlocked,
                        onUnlockDeveloperOptions = { viewModel.unlockDeveloperOptions() },
                        themeAccentPreset = state.themeAccentPreset,
                        onThemeAccentPresetChanged = { viewModel.setThemeAccentPreset(it) },
                        themeContrastMode = state.themeContrastMode,
                        onThemeContrastModeChanged = { viewModel.setThemeContrastMode(it) },
                        finderButtonOffsetYDp = state.finderButtonOffsetYDp,
                        onFinderButtonOffsetYDpChanged = { viewModel.setFinderButtonOffsetYDp(it) },
                        finderButtonOffsetXDp = state.finderButtonOffsetXDp,
                        onFinderButtonOffsetXDpChanged = { viewModel.setFinderButtonOffsetXDp(it) },
                        aiIconRecipesCount = state.aiIconRecipes.size,
                        isAnalyzingAiIcons = state.isAnalyzingAiIcons,
                        aiIconStatus = state.aiIconStatus,
                        onRunGeminiIconAssistant = { viewModel.runGeminiIconPackAssistant() },
                        onClearAiIcons = { viewModel.clearAiIconRecipes() },
                        rssCompactMode = state.rssCompactMode,
                        onRssCompactModeToggled = { viewModel.setRssCompactMode(it) },
                        rssShowThumbnails = state.rssShowThumbnails,
                        onRssShowThumbnailsToggled = { viewModel.setRssShowThumbnails(it) },
                        rssFontScale = state.rssFontScale,
                        onRssFontScaleChanged = { viewModel.setRssFontScale(it) },
                        onManualRefreshRss = { viewModel.syncFeeds() },
                    ) { finish() }
    }

    @Composable
    private fun SettingsSubOverlays(state: com.freelauncher.app.ui.viewmodel.LauncherUiState) {
                    if (state.showBackupSheet) {
                        BackupRestoreSheet(
                            onExportBackupJson = { viewModel.exportBackupJsonAsync() },
                            onImportBackupJson = { json -> viewModel.importBackupJsonAsync(json) },
                            onDismiss = { viewModel.setBackupSheetVisible(false) }
                        )
                    }
                    if (state.showRssManagerDialog) {
                        RssManagerDialog(
                            feeds = state.feeds,
                            onAddFeed = { title, url -> viewModel.addFeed(title, url) },
                            onUpdateFeed = { id, title, url -> viewModel.updateFeed(id, title, url) },
                            onToggleFeed = { viewModel.toggleFeed(it) },
                            onDeleteFeed = { viewModel.deleteFeed(it) },
                            onManualRefresh = { viewModel.syncFeeds() },
                            onDismiss = { viewModel.setRssManagerVisible(false) }
                        )
                    }
                    if (state.showAboutSheet) {
                        AboutSheet(
                            onOpenUrl = { url -> viewModel.openWebUrl(this@SettingsActivity, url) },
                            onDismiss = { viewModel.setAboutSheetVisible(false) }
                        )
                    }
                    if (state.showScribbleTunerSheet) {
                        ScribbleTunerSheet(
                            config = state.scribbleTunerConfig,
                            scribbleSpeedMs = state.scribbleSpeedMs,
                            onConfigChanged = { viewModel.updateScribbleTunerConfig(it) },
                            onScribbleSpeedChanged = { viewModel.setScribbleSpeedMs(it) },
                            onDismiss = { viewModel.setScribbleTunerSheetVisible(false) },
                            scribbleRecognizer = viewModel.scribbleRecognizer,
                            modelStatus = state.scribbleModelStatus,
                            onRetryModelDownload = { viewModel.retryScribbleModelDownload() }
                        )
                    }
                    if (state.showPageManagerSheet) {
                        PageManagerSheet(
                            topPage = state.topPage,
                            bottomPage = state.bottomPage,
                            leftPage = state.leftPage,
                            rightPage = state.rightPage,
                            onApply = { top, left, right, bottom ->
                                viewModel.saveDirectionalPages(top, left, right, bottom)
                                viewModel.setPageManagerSheetVisible(false)
                            },
                            onDismiss = { viewModel.setPageManagerSheetVisible(false) }
                        )
                    }
                    if (state.showWallpaperPicker) {
                        TransparentWallpaperSheet(
                            currentWallpaperId = state.wallpaperId,
                            customWallpaperUri = state.customWallpaperUri,
                            userWallpapers = state.customWallpapers,
                            wallpaperDim = state.wallpaperDim,
                            wallpaperTintColorLong = state.wallpaperTintColorLong,
                            wallpaperTintAlpha = state.wallpaperTintAlpha,
                            onSelectWallpaper = { viewModel.setWallpaper(it) },
                            onSelectCustomWallpaperUri = { viewModel.saveCustomWallpaperFromUri(it) },
                            onRemoveCustomWallpaper = { viewModel.removeCustomWallpaper() },
                            onWallpaperDimChange = { viewModel.setWallpaperDim(it) },
                            onWallpaperTintChange = { c, a -> viewModel.setWallpaperTint(c, a) },
                            onOpenCreator = { viewModel.setAtmosphericCreatorVisible(true) },
                            onDeleteTheme = { viewModel.deleteAtmosphericTheme(it) },
                        ) { viewModel.setWallpaperPickerVisible(false) }
                    }
                    if (state.showCategoryManagerSheet) {
                        CategoryManagerSheet(
                            categories = state.categories,
                            installedApps = state.installedApps,
                            onAddCategory = { viewModel.addCategory(it) },
                            onRenameCategory = { id, title -> viewModel.renameCategory(id, title) },
                            onDeleteCategory = { viewModel.deleteCategory(it) },
                            onToggleCategoryVisibility = { viewModel.toggleCategoryVisibility(it) },
                            onMoveCategoryUp = { viewModel.moveCategoryUp(it) },
                            onMoveCategoryDown = { viewModel.moveCategoryDown(it) },
                            onResetToDefaults = { viewModel.resetCategoriesToDefault() },
                            geminiApiKey = state.geminiApiKey,
                            geminiKeyStatus = state.geminiKeyStatus,
                            isAiCategorizing = state.isAiCategorizingApps,
                            aiCategorizationStatus = state.aiCategorizationStatus,
                            onSaveGeminiApiKey = { viewModel.setGeminiApiKey(it) },
                            onRunAiCategorizeAll = { viewModel.runGeminiSmartCategorization(onlyUncategorized = false) },
                            onRunAiCategorizeUncategorized = { viewModel.runGeminiSmartCategorization(onlyUncategorized = true) },
                            onClearAiStatus = { viewModel.clearAiCategorizationStatus() },
                        ) { viewModel.setCategoryManagerSheetVisible(false) }
                    }
                    if (state.showSetPinDialog) {
                        SetPinDialog(
                            existingPin = state.customPin,
                            onDismiss = { viewModel.setSetPinDialogVisible(false) },
                            onConfirmPin = { viewModel.setCustomPin(it) }
                        )
                    }
                    if (state.showOnboardingGuide) {
                        OnboardingSheet(
                            onSetDefaultLauncher = {
                                try {
                                    startActivity(
                                        Intent(android.provider.Settings.ACTION_HOME_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                } catch (_: Exception) {
                                }
                            },
                            onCompleteOnboarding = { viewModel.setOnboardingGuideVisible(false) },
                            onDismiss = { viewModel.setOnboardingGuideVisible(false) }
                        )
                    }
    }

    companion object {
        fun launch(context: android.content.Context) {
            val intent = Intent(context, SettingsActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
