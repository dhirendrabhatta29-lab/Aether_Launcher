package com.freelauncher.app

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.freelauncher.app.ui.components.*
import com.freelauncher.app.ui.screens.*
import com.freelauncher.app.ui.theme.FreeLauncherTheme
import com.freelauncher.app.ui.theme.LauncherWallpaper
import com.freelauncher.app.ui.util.BiometricHelper
import com.freelauncher.app.ui.viewmodel.LauncherScreen
import com.freelauncher.app.ui.viewmodel.LauncherViewModel
import java.io.File
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private var appWidgetHost: android.appwidget.AppWidgetHost? = null
    private var appWidgetManager: android.appwidget.AppWidgetManager? = null
    private var pendingWidgetId: Int = -1
    private var pendingWidgetInfo: android.appwidget.AppWidgetProviderInfo? = null

    private val bindWidgetLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val info = pendingWidgetInfo
            val widgetId = pendingWidgetId
            if (result.resultCode == RESULT_OK && info != null && widgetId != -1) {
                val label = info.loadLabel(packageManager)?.toString() ?: info.provider.shortClassName
                viewModel.addBoundWidget(
                    com.freelauncher.app.data.models.BoundWidgetItem(
                        appWidgetId = widgetId,
                        providerPackage = info.provider.packageName,
                        providerClass = info.provider.className,
                        label = label,
                        heightDp = info.minHeight.coerceIn(130, 340)
                    )
                )
                if (pendingWidgetForHome) {
                    viewModel.addWidgetToHome(widgetId)
                }
            } else if (widgetId != -1) {
                appWidgetHost?.deleteAppWidgetId(widgetId)
            }
            pendingWidgetId = -1
            pendingWidgetInfo = null
            pendingWidgetForHome = false
        }

    private var pendingWidgetForHome: Boolean = false
    private var pendingUnlockTimestampMs: Long = 0L

    private val systemWidgetPickLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val widgetId = result.data?.getIntExtra(
                android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID,
                pendingWidgetId
            ) ?: pendingWidgetId
            if (result.resultCode == RESULT_OK && widgetId != -1) {
                val info = appWidgetManager?.getAppWidgetInfo(widgetId)
                if (info != null) {
                    val label = info.loadLabel(packageManager)?.toString() ?: info.provider.shortClassName
                    viewModel.addBoundWidget(
                        com.freelauncher.app.data.models.BoundWidgetItem(
                            appWidgetId = widgetId,
                            providerPackage = info.provider.packageName,
                            providerClass = info.provider.className,
                            label = label,
                            heightDp = info.minHeight.coerceIn(130, 340)
                        )
                    )
                    if (pendingWidgetForHome) {
                        viewModel.addWidgetToHome(widgetId)
                    }
                }
            } else if (widgetId != -1) {
                appWidgetHost?.deleteAppWidgetId(widgetId)
            }
            pendingWidgetId = -1
            pendingWidgetForHome = false
        }

    fun launchHomeWidgetPicker() {
        val host = appWidgetHost ?: return
        val widgetId = host.allocateAppWidgetId()
        pendingWidgetId = widgetId
        pendingWidgetForHome = true
        val pickIntent = android.content.Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
            putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }
        try {
            systemWidgetPickLauncher.launch(pickIntent)
        } catch (_: Exception) {
            host.deleteAppWidgetId(widgetId)
            pendingWidgetId = -1
            pendingWidgetForHome = false
        }
    }

    private val stickyFontPickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                try {
                    val destFile = File(filesDir, "sticky_note_font.ttf")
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

    private val finderPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { _ ->
            viewModel.refreshFinderPermissions()
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R && !android.os.Environment.isExternalStorageManager()) {
                try {
                    val intent = android.content.Intent(
                        android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        android.net.Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } catch (_: Exception) {}
            }
            if (!com.freelauncher.app.data.service.DigitalWellbeingService.hasUsagePermission(applicationContext)) {
                com.freelauncher.app.data.service.DigitalWellbeingService.openUsageSettings(this)
            }
        }

    fun requestAllFinderPermissions() {
        val perms = mutableListOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.READ_MEDIA_IMAGES)
            perms.add(Manifest.permission.READ_MEDIA_VIDEO)
            perms.add(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        finderPermissionLauncher.launch(perms.toTypedArray())
    }

    fun requestBindSystemWidget(providerInfo: android.appwidget.AppWidgetProviderInfo) {
        val host = appWidgetHost ?: return
        val mgr = appWidgetManager ?: return
        val widgetId = host.allocateAppWidgetId()
        val bound = try {
            mgr.bindAppWidgetIdIfAllowed(widgetId, providerInfo.provider)
        } catch (_: Exception) {
            false
        }
        if (bound) {
            val label = providerInfo.loadLabel(packageManager)?.toString() ?: providerInfo.provider.shortClassName
            viewModel.addBoundWidget(
                com.freelauncher.app.data.models.BoundWidgetItem(
                    appWidgetId = widgetId,
                    providerPackage = providerInfo.provider.packageName,
                    providerClass = providerInfo.provider.className,
                    label = label,
                    heightDp = providerInfo.minHeight.coerceIn(130, 340)
                )
            )
        } else {
            pendingWidgetId = widgetId
            pendingWidgetInfo = providerInfo
            val intent = android.content.Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, providerInfo.provider)
            }
            bindWidgetLauncher.launch(intent)
        }
    }

    private val locationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { _ ->
            loadWeather()
        }

    fun requestLocationPermission() {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        )
    }

    private fun loadWeather() {
        lifecycleScope.launch {
            val weatherService = com.freelauncher.app.data.service.WeatherService(applicationContext)
            val weather = weatherService.fetchCurrentWeather()
            if (weather != null) {
                android.util.Log.d("MainActivity", "${weather.tempC}°C - ${weather.condition}")
            } else {
                android.util.Log.d("MainActivity", "Weather unavailable")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val lastCrash = LauncherApplication.getLastCrashTrace(applicationContext)
        if (!lastCrash.isNullOrBlank()) {
            setContent {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = Color(0xFF0A0D12)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .padding(20.dp)
                        ) {
                            Text(
                                text = "Crash Diagnostic Report",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color(0xFFFF6B6B)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        val clipboard = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Crash Trace", lastCrash))
                                        android.widget.Toast.makeText(this@MainActivity, "Copied crash trace", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Text("Copy Trace")
                                }
                                OutlinedButton(
                                    onClick = {
                                        LauncherApplication.clearLastCrashTrace(applicationContext)
                                        recreate()
                                    }
                                ) {
                                    Text("Clear & Launch Normal")
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.fillMaxSize()) {
                                item {
                                    Text(
                                        text = lastCrash,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
            return
        }

        enableEdgeToEdge()
        // Use RGBA_8888 translucent surface + FLAG_SHOW_WALLPAPER so both static and live system
        // wallpapers composite natively behind the launcher with zero smearing or black screen.
        window.setFormat(android.graphics.PixelFormat.TRANSLUCENT)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))

        try {
            appWidgetManager = android.appwidget.AppWidgetManager.getInstance(applicationContext)
            appWidgetHost = android.appwidget.AppWidgetHost(applicationContext, 2048).apply {
                startListening()
            }
        } catch (_: Exception) {}

        // Configure for high refresh rate performance on supported devices
        window.attributes.preferredRefreshRate = 0f // Let the system choose the best rate, typically highest for foreground apps

        // Keep Status Bar persistently visible
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.show(WindowInsetsCompat.Type.statusBars())

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val scribbleState by viewModel.scribbleSearchState.collectAsStateWithLifecycle()
            val context = LocalContext.current

            LaunchedEffect(state.showWeatherBatteryGlance) {
                if (state.showWeatherBatteryGlance) {
                    val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (!hasCoarse && !hasFine) {
                        requestLocationPermission()
                    }
                }
            }

            // Trigger iOS-style Homescreen fly-in ONLY when user unlocks directly into Aether Launcher
            DisposableEffect(Unit) {
                val receiver = object : android.content.BroadcastReceiver() {
                    override fun onReceive(ctx: android.content.Context?, intent: android.content.Intent?) {
                        if (intent?.action == android.content.Intent.ACTION_USER_PRESENT) {
                            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                                pendingUnlockTimestampMs = 0L
                                viewModel.triggerUnlockFlyIn()
                            } else {
                                pendingUnlockTimestampMs = android.os.SystemClock.elapsedRealtime()
                            }
                        }
                    }
                }
                val filter = android.content.IntentFilter(android.content.Intent.ACTION_USER_PRESENT)
                try {
                    androidx.core.content.ContextCompat.registerReceiver(
                        this@MainActivity,
                        receiver,
                        filter,
                        // ACTION_USER_PRESENT is sent by the system process. On newer Android
                        // releases NOT_EXPORTED receivers can miss broadcasts from privileged
                        // system components, which made the unlock animation appear inert.
                        androidx.core.content.ContextCompat.RECEIVER_EXPORTED
                    )
                } catch (_: Throwable) {}
                onDispose {
                    try { unregisterReceiver(receiver) } catch (_: Throwable) {}
                }
            }

            // Force Activity orientation when Landscape Mode setting is toggled
            LaunchedEffect(state.enableLandscapeMode) {
                this@MainActivity.requestedOrientation = if (state.enableLandscapeMode) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_USER
                }
            }

            // Memoized event handlers to prevent unnecessary recompositions of sheets/screens
            val onNavigate = remember { { screen: LauncherScreen ->
                if (screen == LauncherScreen.ALL_APPS) {
                    viewModel.requestAccessToAllApps()
                } else {
                    viewModel.navigateTo(screen)
                }
            } }
            val onOpenSettings = remember { { SettingsActivity.launch(this@MainActivity) } }
            val onClockStyleChanged = remember { { style: ClockStyle -> viewModel.setClockStyle(style) } }
            val onTimeCardOffsetChanged = remember { { x: Float, y: Float -> viewModel.setTimeCardOffset(x, y) } }
            val onResetTimeCardOffset = remember { { viewModel.resetTimeCardOffset() } }
            val onTimeCardScaleChanged = remember { { scale: Float -> viewModel.setTimeCardScale(scale) } }
            val onClockEditModeToggled = remember { { enabled: Boolean -> viewModel.setClockEditMode(enabled) } }
            
            val onLaunchApp = remember { { app: com.freelauncher.app.data.models.AppItem -> viewModel.launchApp(context, app) } }
            val onLongPressApp = remember { { app: com.freelauncher.app.data.models.AppItem -> viewModel.openPinDialog(app) } }
            val onToggleLock = remember { { 
                viewModel.togglePinnedOnlyLocked()
                Unit
            } }
            val onOpenMultiPin = remember { { viewModel.setMultiPinDialogVisible(true) } }
            val onClearLockFeedback = remember { { viewModel.clearPinnedLockFeedback() } }
            
            val onSearchQueryChange = remember { { query: String -> viewModel.setSearchQuery(query) } }
            val onFinderQueryChange = remember { { query: String -> viewModel.setFinderQuery(query) } }
            val onOpenCategoryManager = remember { { viewModel.setCategoryManagerSheetVisible(true) } }
            val onOpenAddCategory = remember { { viewModel.setAddCategoryDialogVisible(true) } }
            
            val onOpenArticle = remember { { url: String -> viewModel.openWebUrl(context, url) } }
            val onManualRefresh = remember { { viewModel.syncFeeds() } }
            val onOpenRssManager = remember { { viewModel.setRssManagerVisible(true) } }

            val onSetAppCategory = remember { { pkg: String, catId: String -> viewModel.setAppCategory(pkg, catId) } }
            val onOpenWallpaperPicker = remember { { viewModel.setWallpaperPickerVisible(true) } }
            val onSelectWallpaper = remember { { id: String -> viewModel.setWallpaper(id) } }
            val saveCustomWallpaper = remember { { uri: android.net.Uri -> viewModel.saveCustomWallpaperFromUri(uri) } }
            val removeCustomWallpaper = remember { { viewModel.removeCustomWallpaper() } }
            val setWallpaperDim = remember { { dim: Float -> viewModel.setWallpaperDim(dim) } }
            val onOpenCreator = remember { { viewModel.setAtmosphericCreatorVisible(true) } }
            val onDeleteTheme = remember { { id: String -> viewModel.deleteAtmosphericTheme(id) } }

            val isSystemWallpaper = state.wallpaperId == "system_wallpaper"
            val isCustomActive = (state.wallpaperId == "custom_gallery") && !state.customWallpaperUri.isNullOrBlank()
            val currentWallpaper = remember(state.wallpaperId, state.customWallpapers) {
                state.customWallpapers.find { it.id == state.wallpaperId }
                    ?: LauncherWallpaper.getById(state.wallpaperId)
            }

            var isHomeMenuBlurActive by remember { mutableStateOf(false) }
            var pagerAwayFromHome by remember { mutableStateOf(false) }
            var pagerHomeProximity by remember { mutableFloatStateOf(if (state.currentScreen == LauncherScreen.HOME) 1f else 0f) }

            var predictiveBackProgress by remember { mutableFloatStateOf(0f) }
            var predictiveBackEdge by remember { mutableIntStateOf(0) }

            fun slotNameToScreen(slotKey: String?): LauncherScreen? = when (slotKey) {
                "SIX_APPS" -> LauncherScreen.SIX_APPS
                "RSS_FEED" -> LauncherScreen.RSS_FEED
                "TIME_AWAY" -> LauncherScreen.TIME_AWAY
                "WIDGETS" -> LauncherScreen.WIDGETS
                "PAGE_3" -> LauncherScreen.PAGE_3
                "HOME" -> LauncherScreen.HOME
                else -> null
            }
            val horizontalRingScreens = remember(state.leftPage, state.rightPage, state.showTimeAway, state.showNewsFeed) {
                buildSet {
                    slotNameToScreen(state.leftPage)?.let { scr ->
                        val allowed = when (scr) {
                            LauncherScreen.TIME_AWAY, LauncherScreen.PAGE_3 -> state.showTimeAway
                            LauncherScreen.RSS_FEED -> state.showNewsFeed
                            else -> true
                        }
                        if (allowed) add(scr)
                    }
                    add(LauncherScreen.HOME)
                    slotNameToScreen(state.rightPage)?.let { scr ->
                        val allowed = when (scr) {
                            LauncherScreen.TIME_AWAY, LauncherScreen.PAGE_3 -> state.showTimeAway
                            LauncherScreen.RSS_FEED -> state.showNewsFeed
                            else -> true
                        }
                        if (allowed) add(scr)
                    }
                    if (state.showTimeAway) add(LauncherScreen.PAGE_3)
                }
            }
            val inContinuousCanvas = state.enableSamsungPagerCanvas && state.currentScreen in horizontalRingScreens

            val isSheetOverlayBlurred = state.showSettingsSheet ||
                state.showOnboardingGuide ||
                state.showBackupSheet ||
                state.showScribbleTunerSheet ||
                state.showPageManagerSheet
            val isOverlayBlurred = isHomeMenuBlurActive || isSheetOverlayBlurred
            val pagerAwayFactor = if (inContinuousCanvas) (1f - pagerHomeProximity).coerceIn(0f, 1f) else 0f
            val shouldBlurBackground = isOverlayBlurred ||
                (state.frostedSectionBackgrounds && (
                    if (inContinuousCanvas) pagerAwayFromHome || pagerAwayFactor > 0.001f
                    else state.currentScreen != LauncherScreen.HOME
                ))
            val baseBlurPx = when {
                isOverlayBlurred -> 135
                shouldBlurBackground && inContinuousCanvas ->
                    (state.frostIntensity * 160f * pagerAwayFactor).toInt().coerceIn(0, 160)
                shouldBlurBackground -> (state.frostIntensity * 160f).toInt().coerceIn(0, 160)
                else -> 0
            }
            val overlayContentBlurDp by androidx.compose.animation.core.animateDpAsState(
                targetValue = if (isSheetOverlayBlurred) 24.dp else 0.dp,
                animationSpec = tween(durationMillis = 220, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                label = "overlay_content_blur"
            )
            val targetBlurPx = (baseBlurPx * (1f - predictiveBackProgress)).toInt().coerceIn(0, 160)
            val wallpaperEasing = if (state.pageTransitionPreset == "metro_smooth") {
                androidx.compose.animation.core.CubicBezierEasing(0.10f, 0.90f, 0.20f, 1.0f)
            } else {
                androidx.compose.animation.core.CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f)
            }
            val composeWallpaperBlurDp by androidx.compose.animation.core.animateDpAsState(
                targetValue = if (targetBlurPx > 0) (targetBlurPx / 2.6f).dp else 0.dp,
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = state.animWallpaperDurationMs,
                    easing = wallpaperEasing
                ),
                label = "wallpaper_live_blur"
            )

            // Cached System Wallpaper bitmap for guaranteed GPU RenderEffect blur on OneUI/Android 12+
            // Tries WallpaperManager first, then falls back to root snapshot (/data/system/users/0/wallpaper_assets/*/thumbnail.jpg).
            var wallpaperReloadTick by remember { mutableIntStateOf(0) }
            var cachedSystemWallpaperBmp by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
            LaunchedEffect(isSystemWallpaper, wallpaperReloadTick) {
                if (!isSystemWallpaper) {
                    cachedSystemWallpaperBmp = null
                    return@LaunchedEffect
                }
                val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val fromRoot = com.freelauncher.app.ui.util.RootPowerToolkit.loadSystemWallpaperViaRoot(context)?.asImageBitmap()
                    if (fromRoot != null) return@withContext fromRoot
                    try {
                        val wm = android.app.WallpaperManager.getInstance(context)
                        val drawable = try { wm.drawable } catch (_: SecurityException) { null }
                            ?: try { wm.peekDrawable() } catch (_: Throwable) { null }
                        drawable?.let { d ->
                            if (d is android.graphics.drawable.BitmapDrawable && d.bitmap != null) {
                                d.bitmap.asImageBitmap()
                            } else {
                                val w = d.intrinsicWidth.coerceIn(64, 720)
                                val h = d.intrinsicHeight.coerceIn(64, 1280)
                                val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
                                val canvas = android.graphics.Canvas(bmp)
                                d.setBounds(0, 0, canvas.width, canvas.height)
                                d.draw(canvas)
                                bmp.asImageBitmap()
                            }
                        }
                    } catch (_: Throwable) { null }
                }
                if (loaded != null) {
                    cachedSystemWallpaperBmp = loaded
                }
            }

            // Smooth Recents/App -> Home transition dissolve:
            // - NEVER snap blur on ON_PAUSE (avoids abrupt blur pop while dragging up from Home to Recents!).
            // - On ON_RESUME, check if system blur is actually enabled (respects Samsung "Reduce transparency and blur"):
            //   * Blur ON  -> smooth optical GPU RenderEffect unblur (28dp -> 0dp) on the newest active wallpaper.
            //   * Blur OFF -> subtle dark scrim settle (no fake bright blurred wallpaper haze!).
            val recentsBlurDissolve = remember { androidx.compose.animation.core.Animatable(0f) }
            var recentsDissolveUseBlur by remember { mutableStateOf(true) }
            val recentsScope = rememberCoroutineScope()
            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            LaunchedEffect(state.unlockFlyInTriggerCount) {
                if (state.unlockFlyInTriggerCount > 0) {
                    recentsBlurDissolve.snapTo(0f)
                }
            }
            DisposableEffect(lifecycleOwner) {
                var armedForReturn = false
                val pm = getSystemService(android.os.PowerManager::class.java)
                fun isSystemBlurEnabled(): Boolean {
                    val reduceGlobal = try {
                        android.provider.Settings.Global.getInt(contentResolver, "accessibility_reduce_transparency", 0)
                    } catch (_: Throwable) { 0 }
                    val reduceSystem = try {
                        android.provider.Settings.System.getInt(contentResolver, "accessibility_reduce_transparency", 0)
                    } catch (_: Throwable) { 0 }
                    if (reduceGlobal != 0 || reduceSystem != 0) return false
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        val wm = getSystemService(android.view.WindowManager::class.java)
                        if (wm != null && !wm.isCrossWindowBlurEnabled) return false
                    }
                    return true
                }
                val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
                        val screenOn = pm?.isInteractive ?: true
                        armedForReturn = screenOn && viewModel.uiState.value.currentScreen == LauncherScreen.HOME
                    } else if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && armedForReturn) {
                        armedForReturn = false
                        if (viewModel.uiState.value.currentScreen == LauncherScreen.HOME) {
                            val blurOn = isSystemBlurEnabled()
                            recentsDissolveUseBlur = blurOn
                            recentsScope.launch {
                                recentsBlurDissolve.snapTo(1f)
                                recentsBlurDissolve.animateTo(
                                    0f,
                                    animationSpec = com.freelauncher.app.ui.util.AetherMotion.enterTween(
                                        if (blurOn) 360 else 240
                                    )
                                )
                            }
                        } else if (recentsBlurDissolve.value > 0.01f) {
                            recentsScope.launch { recentsBlurDissolve.snapTo(0f) }
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
            }

            // Hardware GPU Live Blur for Live Wallpapers + non-Home screens (direct 1:1 finger tracking in continuous canvas!)
            val animatedOverlayBlurPx by androidx.compose.animation.core.animateIntAsState(
                targetValue = targetBlurPx,
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = state.animWallpaperDurationMs,
                    easing = wallpaperEasing
                ),
                label = "window_live_blur_px"
            )
            val smoothAwayFactor = pagerAwayFactor * pagerAwayFactor * (3f - 2f * pagerAwayFactor)
            val baseEffectiveBlurPx = if (inContinuousCanvas && !isOverlayBlurred && state.frostedSectionBackgrounds) {
                (state.frostIntensity * 160f * smoothAwayFactor * (1f - predictiveBackProgress)).toInt().coerceIn(0, 160)
            } else {
                animatedOverlayBlurPx
            }
            val recentsCarryBlurPx = if (state.frostedSectionBackgrounds) (28f * recentsBlurDissolve.value).toInt() else 0
            val effectiveBlurPx = maxOf(baseEffectiveBlurPx, recentsCarryBlurPx)
            val quantizedWindowBlurPx = if (effectiveBlurPx <= 2) 0 else effectiveBlurPx
            LaunchedEffect(quantizedWindowBlurPx) {
                com.freelauncher.app.ui.util.LiveBlurEngine.applyWindowLiveBlur(window, quantizedWindowBlurPx)
            }

            // Live System Wallpaper Zoom-Out Sync (Android 11+ / Galaxy S23)
            val targetWallpaperZoom = if (state.enableWallpaperZoom) {
                val base = if (inContinuousCanvas) 0.55f * pagerAwayFactor
                else if (shouldBlurBackground || state.currentScreen != LauncherScreen.HOME) 0.55f else 0f
                maxOf(base, 0.22f * recentsBlurDissolve.value)
            } else 0f
            val animatedWallpaperZoom by androidx.compose.animation.core.animateFloatAsState(
                targetValue = targetWallpaperZoom,
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = state.animWallpaperDurationMs,
                    easing = wallpaperEasing
                ),
                label = "live_wallpaper_zoom"
            )
            val quantizedWallpaperZoom = (animatedWallpaperZoom * 25f).toInt() / 25f
            LaunchedEffect(quantizedWallpaperZoom) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    try {
                        val token = window.decorView.windowToken
                        if (token != null) {
                            val wm = android.app.WallpaperManager.getInstance(this@MainActivity)
                            val zoomMethod = wm.javaClass.getMethod(
                                "setWallpaperZoomOut",
                                android.os.IBinder::class.java,
                                Float::class.javaPrimitiveType
                            )
                            zoomMethod.invoke(wm, token, quantizedWallpaperZoom.coerceIn(0f, 1f))
                        }
                    } catch (_: Throwable) {}
                }
            }

            // Always keep status bar clock visible (hide-clock toggle removed)

            // Refresh daily Gemini AI literary greeting if enabled
            LaunchedEffect(state.customGreeting, state.geminiApiKey) {
                if (state.customGreeting == "gemini_ai" && state.geminiApiKey.isNotBlank()) {
                    viewModel.refreshGeminiGreeting(force = false)
                }
            }

            // Listen for system wallpaper changes
            DisposableEffect(Unit) {
                @Suppress("DEPRECATION")
                val wallpaperReceiver = object : android.content.BroadcastReceiver() {
                    override fun onReceive(context: android.content.Context?, intent: android.content.Intent?) {
                        if (intent?.action == android.content.Intent.ACTION_WALLPAPER_CHANGED) {
                            wallpaperReloadTick++
                            viewModel.refreshApps()
                        }
                    }
                }
                @Suppress("DEPRECATION")
                val filter = android.content.IntentFilter(android.content.Intent.ACTION_WALLPAPER_CHANGED)
                try {
                    ContextCompat.registerReceiver(
                        this@MainActivity,
                        wallpaperReceiver,
                        filter,
                        ContextCompat.RECEIVER_EXPORTED
                    )
                } catch (_: Exception) {}

                onDispose {
                    try {
                        unregisterReceiver(wallpaperReceiver)
                    } catch (_: Exception) {}
                }
            }

            FreeLauncherTheme(
                themeMode = state.themeMode,
                launcherFont = state.fontFamily,
                designElementStyle = state.designElementStyle,
                liquidGlassPreset = state.liquidGlassPreset,
                accentPreset = state.themeAccentPreset,
                contrastMode = state.themeContrastMode
            ) {
                LaunchedEffect(state.aiIconRecipes) {
                    viewModel.iconPackManager.setAiIconRecipes(state.aiIconRecipes)
                }
                // Outer Fullscreen Canvas: Transparent when showing native System/Live Wallpaper,
                // opaque Black when rendering built-in or custom wallpapers on top.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (isSystemWallpaper) Color.Transparent else Color.Black),
                ) {
                    // Biometric Authentication Handler (Direct System Prompt)
                    LaunchedEffect(state.pendingBiometricUnlock, state.biometricAuthTrigger) {
                        if (state.pendingBiometricUnlock) {
                            if (BiometricHelper.isBiometricAvailable(this@MainActivity)) {
                                BiometricHelper.authenticate(
                                    activity = this@MainActivity,
                                    title = "Authentication Required",
                                    subtitle = "Use fingerprint or screen lock to verify identity",
                                    onSuccess = {
                                        viewModel.unlockAllApps(this@MainActivity)
                                    },
                                    onError = {
                                        viewModel.onBiometricPromptHandled()
                                    }
                                )
                            } else {
                                viewModel.unlockAllApps() // Fallback if suddenly unavailable
                            }
                        }
                    }
                    // Wallpaper Layer (with RenderEffect live blur for custom/built-in wallpapers)
                    val wallpaperBlurModifier = if (!isSystemWallpaper && composeWallpaperBlurDp >= 1.dp) {
                        Modifier.fillMaxSize().blur(composeWallpaperBlurDp)
                    } else {
                        Modifier.fillMaxSize()
                    }
                    if (isSystemWallpaper) {
                        // Native live & static system wallpaper shines directly through on Home.
                        // During Recents/App -> Home handoff, dissolve a GPU RenderEffect blurred layer
                        // so One UI dropping its Recents blur never pops abruptly to sharp!
                        val dissolve = recentsBlurDissolve.value
                        if (dissolve > 0.004f) {
                            val bmp = cachedSystemWallpaperBmp
                            if (recentsDissolveUseBlur && bmp != null) {
                                // Pure optical unblur when system blur is enabled:
                                // focuses 28dp -> ~6dp at full opacity, then crossfades invisibly to live wallpaper.
                                val blurDp = (28f * dissolve).dp
                                val layerAlpha = (dissolve / 0.25f).coerceIn(0f, 1f)
                                androidx.compose.foundation.Image(
                                    bitmap = bmp,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .blur(
                                            radius = blurDp,
                                            edgeTreatment = androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded
                                        )
                                        .graphicsLayer {
                                            val s = 1f + 0.03f * dissolve
                                            scaleX = s
                                            scaleY = s
                                            alpha = layerAlpha
                                        }
                                )
                            } else {
                                // When "Reduce transparency and blur" is ON (or wallpaper bitmap unavailable),
                                // use a clean subtle dark dim settle matching Recents' dark backdrop (zero bright haze).
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = (0.24f * dissolve).coerceIn(0f, 0.24f)))
                                )
                            }
                        }
                    } else if (isCustomActive) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(File(state.customWallpaperUri!!))
                                .memoryCacheKey(state.customWallpaperUri!!)
                                .diskCacheKey(state.customWallpaperUri!!)
                                .build(),
                            contentDescription = "Device Wallpaper",
                            contentScale = ContentScale.Crop,
                            modifier = wallpaperBlurModifier,
                        )
                    } else if (currentWallpaper.drawableResId != null) {
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(currentWallpaper.drawableResId),
                            contentDescription = currentWallpaper.name,
                            contentScale = ContentScale.Crop,
                            modifier = wallpaperBlurModifier
                        )
                    } else {
                        Box(
                            modifier = wallpaperBlurModifier
                                .background(currentWallpaper.brush),
                        )
                    }

                    // Scrim Dim overlay for ultra-crisp readable typography
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = state.wallpaperDim)),
                    )

                    // Color Tint overlay (applicable over System Wallpaper & all backgrounds)
                    if (state.wallpaperTintColorLong != 0L && state.wallpaperTintAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(state.wallpaperTintColorLong.toInt()).copy(alpha = state.wallpaperTintAlpha))
                        )
                    }

                    // Predictive Back Gesture Physics (Android 14/15 live Home Screen preview behind shrinking sub-screen!)
                    androidx.activity.compose.PredictiveBackHandler(
                        enabled = state.currentScreen != LauncherScreen.HOME && !state.showSettingsSheet
                    ) { progressFlow ->
                        try {
                            progressFlow.collect { backEvent ->
                                predictiveBackProgress = backEvent.progress.coerceIn(0f, 1f)
                                predictiveBackEdge = backEvent.swipeEdge
                            }
                            predictiveBackProgress = 0f
                            viewModel.navigateTo(LauncherScreen.HOME)
                        } catch (_: kotlinx.coroutines.CancellationException) {
                            predictiveBackProgress = 0f
                        }
                    }

                    // Live Home Screen Preview Layer underneath when swiping back from non-ring overlay screens (Drawer / Finder)
                    if ((!state.enableSamsungPagerCanvas || state.currentScreen !in horizontalRingScreens) &&
                        state.currentScreen != LauncherScreen.HOME &&
                        predictiveBackProgress > 0.001f
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val previewScale = 0.94f + (0.06f * predictiveBackProgress)
                                    scaleX = previewScale
                                    scaleY = previewScale
                                    alpha = (0.35f + 0.65f * predictiveBackProgress).coerceIn(0f, 1f)
                                }
                        ) {
                            HomeScreen(
                                state = state,
                                currentTimeFlow = viewModel.currentTime,
                                onNavigate = {},
                                onOpenSettings = {},
                                scribbleState = scribbleState,
                                onScribbleStrokeStarted = {},
                                onScribbleStrokeUpdated = {},
                                onScribbleStrokeCompleted = { _, _, _ -> },
                                onClearScribble = {},
                                onBackspaceScribble = {},
                                onLaunchApp = {},
                                onLongPressApp = {},
                                onOpenSearch = {},
                                onOpenDialer = {},
                                onOpenClock = {},
                                onOpenCalendar = {},
                                onOpenMusicPlayer = {},
                                iconPackManager = viewModel.iconPackManager,
                                scribbleRecognizer = viewModel.scribbleRecognizer
                            )
                        }
                    }

                    // Navigation and Screen switcher (Continuous Samsung Horizontal Canvas OR Discrete AnimatedContent)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (overlayContentBlurDp >= 1.dp) Modifier.blur(overlayContentBlurDp)
                                else Modifier
                            )
                    ) {
                    if (state.enableSamsungPagerCanvas) {
                        val isOverlayScreen = state.currentScreen !in horizontalRingScreens
                        var lastOverlayScreen by remember { mutableStateOf(LauncherScreen.ALL_APPS) }
                        if (isOverlayScreen) {
                            lastOverlayScreen = state.currentScreen
                        }
                        val homeEase = remember { androidx.compose.animation.core.CubicBezierEasing(0.16f, 1f, 0.3f, 1f) }
                        val homeLayerAlpha by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (isOverlayScreen) 0f else 1f,
                            animationSpec = tween(durationMillis = 220, easing = homeEase),
                            label = "home_underlay_alpha"
                        )
                        val homeLayerScale by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (isOverlayScreen) 0.95f else 1f,
                            animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = 0.86f,
                                stiffness = 420f
                            ),
                            label = "home_underlay_scale"
                        )
                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = homeLayerAlpha
                                        scaleX = homeLayerScale
                                        scaleY = homeLayerScale
                                    }
                            ) {
                                SamsungContinuousHomePager(
                                    state = state,
                                    isInteractive = !isOverlayScreen,
                                    currentTimeFlow = viewModel.currentTime,
                                    scribbleState = scribbleState,
                                    onNavigate = onNavigate,
                                    onOpenSettings = onOpenSettings,
                                    onScreenSettled = { settled -> viewModel.navigateTo(settled) },
                                    onAwayFromHomeChanged = { away -> pagerAwayFromHome = away },
                                    onHomeProximityChanged = { pagerHomeProximity = it },
                                    onSwipeTopPage = { viewModel.handleSwipe(com.freelauncher.app.ui.viewmodel.SwipeDirection.DOWN) },
                                    onSwipeBottomPage = { viewModel.handleSwipe(com.freelauncher.app.ui.viewmodel.SwipeDirection.UP) },
                                    onScribbleStrokeStarted = { pt -> viewModel.onScribbleStrokeStarted(pt) },
                                    onScribbleStrokeUpdated = { pt -> viewModel.onScribbleStrokeUpdated(pt) },
                                    onScribbleStrokeCompleted = { points, action, recognizer ->
                                        viewModel.onScribbleStrokeCompleted(points, action, recognizer)
                                    },
                                    onClearScribble = { viewModel.clearScribbleSearch() },
                                    onBackspaceScribble = { viewModel.onBackspaceScribble() },
                                    onLaunchApp = onLaunchApp,
                                    onLongPressApp = onLongPressApp,
                                    onOpenSearch = { viewModel.openSearchFromHome() },
                                    onOpenSearchWithQuery = { query -> viewModel.openSearchWithQuery(query) },
                                    onOpenDialer = { viewModel.openDialerApp(context) },
                                    onOpenClock = { viewModel.openClockApp(context) },
                                    onOpenCalendar = { viewModel.openCalendarApp(context) },
                                    onClockStyleChanged = onClockStyleChanged,
                                    onTimeCardOffsetChanged = onTimeCardOffsetChanged,
                                    onResetTimeCardOffset = onResetTimeCardOffset,
                                    onTimeCardScaleChanged = onTimeCardScaleChanged,
                                    onClockEditModeToggled = { onClockEditModeToggled(it) },
                                    onToggleLock = { onToggleLock() },
                                    onOpenMultiPin = onOpenMultiPin,
                                    onOpenRearrangePinned = { viewModel.setRearrangePinnedDialogVisible(true) },
                                    onClearLockFeedback = onClearLockFeedback,
                                    onAutoFillMostUsed = { viewModel.applyMostUsedToQuickAccess() },
                                    onOpenMusicPlayer = { viewModel.setShowMusicPlayerOverlay(true) },
                                    onTogglePlayPause = { viewModel.toggleMediaPlayPause() },
                                    onSkipNext = { viewModel.skipMediaNext() },
                                    onSkipPrevious = { viewModel.skipMediaPrevious() },
                                    onDismissMusicPlayer = { viewModel.setShowMusicPlayerOverlay(false) },
                                    onOpenUsageSettings = { viewModel.openUsageAccessSettings(context) },
                                    onOpenArticle = onOpenArticle,
                                    onManualRefreshRss = onManualRefresh,
                                    onOpenRssManager = onOpenRssManager,
                                    appWidgetManager = appWidgetManager,
                                    appWidgetHost = appWidgetHost,
                                    onAddHomeWidget = { launchHomeWidgetPicker() },
                                    onRemoveHomeWidget = { viewModel.removeWidgetFromHome(it) },
                                    onResizeHomeWidgetGrid = { id, c, r -> viewModel.updateHomeWidgetGridSize(id, c, r) },
                                    onOpenTheming = { viewModel.setWallpaperPickerVisible(true) },
                                    onOpenAiWidgetCreator = { viewModel.setShowAiWidgetCreator(true) },
                                    onRemoveAiWidget = { viewModel.removeAiWidget(it) },
                                    onToggleAiWidgetLocation = { viewModel.toggleAiWidgetLocation(it) },
                                    onRefreshAiWidget = { viewModel.refreshAiWidget(it) },
                                    onUpdateStickyNote = { viewModel.setHomeStickyNoteText(it) },
                                    onHomeMenuBlurChanged = { isHomeMenuBlurActive = it },
                                    onRequestBindSystemWidget = { info -> requestBindSystemWidget(info) },
                                    onTogglePinToHome = { viewModel.toggleWidgetOnHome(it) },
                                    onRemoveBoundWidget = { id ->
                                        appWidgetHost?.deleteAppWidgetId(id)
                                        viewModel.removeBoundWidget(id)
                                    },
                                    onUpdateWidgetHeight = { id, h -> viewModel.updateBoundWidgetHeight(id, h) },
                                    onToggleWidgetsLock = { viewModel.setWidgetsLayoutLocked(it) },
                                    onMoveWidget = { id, delta -> viewModel.moveBoundWidget(id, delta) },
                                    onLiquidGlassPresetChanged = { viewModel.setLiquidGlassPreset(it) },
                                    onToggleForceLiquidGlassAllWidgets = { viewModel.setForceLiquidGlassWidgets(it) },
                                    onAddNote = { viewModel.addQuickNote(it) },
                                    onOpenPageManager = { viewModel.setPageManagerSheetVisible(true) },
                                    iconPackManager = viewModel.iconPackManager,
                                    scribbleRecognizer = viewModel.scribbleRecognizer,
                                    onSelectScribbleCandidate = { viewModel.replaceLastScribbleCandidate(it) },
                                    onScribbleTouchDown = { viewModel.onScribbleTouchDown() },
                                    onRefreshGeminiGreeting = { viewModel.refreshGeminiGreeting(force = true) },
                                    onHomeElementsConfigChanged = { viewModel.updateHomeElementsConfig(it) }
                                )
                            }

                            AnimatedVisibility(
                                visible = isOverlayScreen,
                                enter = slideInVertically(tween(260, easing = homeEase)) { (it * 0.12f).toInt() } +
                                    fadeIn(tween(220, easing = homeEase)),
                                exit = fadeOut(tween(200, easing = homeEase)) +
                                    scaleOut(tween(240, easing = homeEase), targetScale = 0.90f) +
                                    slideOutVertically(tween(240, easing = homeEase)) { -(it * 0.05f).toInt() },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        if (predictiveBackProgress > 0.001f) {
                                            val s = 1f - (predictiveBackProgress * 0.14f)
                                            scaleX = s
                                            scaleY = s
                                            val dir = if (predictiveBackEdge == 0) 1f else -1f
                                            translationX = dir * predictiveBackProgress * 92f
                                            alpha = 1f - (predictiveBackProgress * 0.22f)
                                            shape = androidx.compose.foundation.shape.RoundedCornerShape((predictiveBackProgress * 32f).dp)
                                            clip = true
                                        }
                                    }
                            ) {
                                when (lastOverlayScreen) {
                                    LauncherScreen.ALL_APPS -> AllAppsScreen(
                                        state = state,
                                        onLaunchApp = onLaunchApp,
                                        onLongPressApp = onLongPressApp,
                                        onNavigate = onNavigate,
                                        onSearchQueryChange = onSearchQueryChange,
                                        iconPackManager = viewModel.iconPackManager,
                                        onRequestFinderPermissions = { requestAllFinderPermissions() },
                                        onRequestRootAccess = {
                                            viewModel.requestRootForFinder { granted ->
                                                val msg = if (granted) "Root Access (su) Granted for OneUI Finder" else "Root Access Unavailable or Denied"
                                                android.widget.Toast.makeText(this@MainActivity, msg, android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        onOpenSettings = onOpenSettings,
                                        onExitSearchOnlyMode = { viewModel.exitSearchOnlyMode() },
                                        onOpenCategoryManager = { viewModel.setCategoryManagerSheetVisible(true) },
                                        onOpenIconPackSheet = { viewModel.setShowIconPackSheetFromDrawer(true) },
                                        onMoveAppInFolder = { catId, orderedIds, appId, delta ->
                                            viewModel.moveAppInCategoryFolder(catId, orderedIds, appId, delta)
                                        },
                                        onPromoteAppInFolder = { catId, orderedIds, appId ->
                                            viewModel.promoteAppToFirstInFolder(catId, orderedIds, appId)
                                        },
                                        onResetFolderOrder = { catId ->
                                            viewModel.resetCategoryFolderOrder(catId)
                                        }
                                    )
                                    LauncherScreen.FINDER -> FinderScreen(
                                        state = state,
                                        onLaunchApp = onLaunchApp,
                                        onLongPressApp = onLongPressApp,
                                        onNavigate = onNavigate,
                                        onFinderQueryChange = onFinderQueryChange,
                                        iconPackManager = viewModel.iconPackManager,
                                        onRequestFinderPermissions = { requestAllFinderPermissions() },
                                        onRequestRootAccess = {
                                            viewModel.requestRootForFinder { granted ->
                                                val msg = if (granted) "Root Access (su) Granted for OneUI Finder" else "Root Access Unavailable or Denied"
                                                android.widget.Toast.makeText(this@MainActivity, msg, android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                    LauncherScreen.SIX_APPS -> SixAppsView(
                                        state = state,
                                        currentTimeFlow = viewModel.currentTime,
                                        onLaunchApp = onLaunchApp,
                                        onLongPressApp = onLongPressApp,
                                        onNavigate = onNavigate,
                                        onToggleLock = onToggleLock,
                                        onOpenMultiPin = onOpenMultiPin,
                                        onOpenRearrangePinned = { viewModel.setRearrangePinnedDialogVisible(true) },
                                        onClearLockFeedback = onClearLockFeedback,
                                        onToggleUltraFocus = { onToggleLock() },
                                        onAutoFillMostUsed = { viewModel.applyMostUsedToQuickAccess() },
                                        onSwipeDirection = { viewModel.handleSwipe(it) },
                                        iconPackManager = viewModel.iconPackManager
                                    )
                                    LauncherScreen.RSS_FEED -> RssFeedScreen(
                                        state = state,
                                        onNavigate = onNavigate,
                                        onOpenArticle = onOpenArticle,
                                        onManualRefresh = onManualRefresh,
                                        onOpenAddFeedDialog = onOpenRssManager,
                                        onOpenSettings = onOpenSettings,
                                        onSwipeDirection = { viewModel.handleSwipe(it) }
                                    )
                                    LauncherScreen.TIME_AWAY, LauncherScreen.PAGE_3 -> TimeAwayScreen(
                                        state = state,
                                        onNavigate = onNavigate,
                                        onOpenUsageSettings = { viewModel.openUsageAccessSettings(context) },
                                        onSwipeDirection = { viewModel.handleSwipe(it) }
                                    )
                                    LauncherScreen.WIDGETS -> WidgetsScreen(
                                        state = state,
                                        appWidgetHost = appWidgetHost,
                                        appWidgetManager = appWidgetManager,
                                        onNavigate = onNavigate,
                                        onSwipeDirection = { viewModel.handleSwipe(it) },
                                        onTogglePinToHome = { viewModel.toggleWidgetOnHome(it) },
                                        onRequestBindSystemWidget = { info -> requestBindSystemWidget(info) },
                                        onRemoveBoundWidget = { id ->
                                            appWidgetHost?.deleteAppWidgetId(id)
                                            viewModel.removeBoundWidget(id)
                                        },
                                        onUpdateWidgetHeight = { id, h -> viewModel.updateBoundWidgetHeight(id, h) },
                                        onToggleWidgetsLock = { viewModel.setWidgetsLayoutLocked(it) },
                                        onMoveWidget = { id, delta -> viewModel.moveBoundWidget(id, delta) },
                                        onResizeWidgetGrid = { id, c, r -> viewModel.updateHomeWidgetGridSize(id, c, r) },
                                        onToggleAiWidgetLocation = { viewModel.toggleAiWidgetLocation(it) },
                                        onRefreshAiWidget = { viewModel.refreshAiWidget(it) },
                                        onRemoveAiWidget = { viewModel.removeAiWidget(it) },
                                        onLaunchApp = onLaunchApp,
                                        onUpdateStickyNote = { viewModel.setHomeStickyNoteText(it) },
                                        onLiquidGlassPresetChanged = { viewModel.setLiquidGlassPreset(it) },
                                        onToggleForceLiquidGlassAllWidgets = { viewModel.setForceLiquidGlassWidgets(it) },
                                        onAddNote = { viewModel.addQuickNote(it) },
                                        onTogglePlayPause = { viewModel.toggleMediaPlayPause() },
                                        onSkipNext = { viewModel.skipMediaNext() },
                                        onSkipPrevious = { viewModel.skipMediaPrevious() },
                                        onOpenPageManager = { viewModel.setPageManagerSheetVisible(true) }
                                    )
                                    else -> Unit
                                }
                            }
                        }
                    } else {
                    AnimatedContent(
                        targetState = state.currentScreen,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (predictiveBackProgress > 0.001f) {
                                    val s = 1f - (predictiveBackProgress * 0.14f)
                                    scaleX = s
                                    scaleY = s
                                    val dir = if (predictiveBackEdge == 0) 1f else -1f
                                    translationX = dir * predictiveBackProgress * 92f
                                    alpha = 1f - (predictiveBackProgress * 0.22f)
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape((predictiveBackProgress * 32f).dp)
                                    clip = true
                                }
                            },
                        transitionSpec = {
                            val easingCurve = when (state.pageTransitionPreset) {
                                "metro_smooth" -> androidx.compose.animation.core.CubicBezierEasing(0.10f, 0.90f, 0.20f, 1.0f)
                                "silky_quart" -> androidx.compose.animation.core.CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
                                "linear_glide" -> androidx.compose.animation.core.LinearOutSlowInEasing
                                "minimal_fade" -> androidx.compose.animation.core.CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
                                else -> androidx.compose.animation.core.CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f) // "smooth_cubic" / "depth_zoom"
                            }

                            val offsetAnimSpec: androidx.compose.animation.core.FiniteAnimationSpec<androidx.compose.ui.unit.IntOffset> =
                                if (state.animUseSpringPhysics) {
                                    androidx.compose.animation.core.spring(
                                        dampingRatio = state.animSpringDamping,
                                        stiffness = state.animSpringStiffness
                                    )
                                } else {
                                    tween(durationMillis = state.animSlideDurationMs, easing = easingCurve)
                                }

                            val floatAnimSpec: androidx.compose.animation.core.FiniteAnimationSpec<Float> =
                                if (state.animUseSpringPhysics) {
                                    androidx.compose.animation.core.spring(
                                        dampingRatio = state.animSpringDamping,
                                        stiffness = state.animSpringStiffness
                                    )
                                } else {
                                    tween(durationMillis = state.animSlideDurationMs, easing = easingCurve)
                                }

                            val fadeInPart: EnterTransition = if (state.animFadeEnabled) {
                                fadeIn(tween(durationMillis = state.animFadeDurationMs, easing = easingCurve))
                            } else EnterTransition.None
                            val fadeOutPart: ExitTransition = if (state.animFadeEnabled) {
                                fadeOut(tween(durationMillis = state.animFadeDurationMs, easing = easingCurve))
                            } else ExitTransition.None

                            val zoomIn: EnterTransition = if (state.animScaleEnabled) {
                                scaleIn(floatAnimSpec, initialScale = state.animScaleFactor)
                            } else EnterTransition.None
                            val zoomOut: ExitTransition = if (state.animScaleEnabled) {
                                scaleOut(floatAnimSpec, targetScale = state.animScaleFactor)
                            } else ExitTransition.None

                            val slideFrac = state.animSlideDistanceFraction.coerceIn(0.15f, 1.0f)
                            fun dist(full: Int): Int = (full * slideFrac).toInt()

                            fun directionalHorizontal(enterFromRight: Boolean): ContentTransform {
                                val isMetro = state.pageTransitionPreset == "metro_smooth"
                                val slideIn = if (state.animSlideEnabled) {
                                    slideInHorizontally(offsetAnimSpec) { if (enterFromRight) dist(it) else -dist(it) }
                                } else EnterTransition.None
                                val slideOut = if (state.animSlideEnabled) {
                                    if (isMetro) {
                                        slideOutHorizontally(offsetAnimSpec) { if (enterFromRight) -(dist(it) * 0.65f).toInt() else (dist(it) * 0.65f).toInt() }
                                    } else {
                                        slideOutHorizontally(offsetAnimSpec) { if (enterFromRight) -dist(it) else dist(it) }
                                    }
                                } else ExitTransition.None
                                val effectiveFadeIn = if (isMetro && state.animFadeEnabled) {
                                    fadeIn(tween(durationMillis = state.animFadeDurationMs, easing = easingCurve), initialAlpha = 0.20f)
                                } else fadeInPart
                                val effectiveFadeOut = if (isMetro && state.animFadeEnabled) {
                                    fadeOut(tween(durationMillis = state.animFadeDurationMs, easing = easingCurve), targetAlpha = 0.0f)
                                } else fadeOutPart
                                return (slideIn + effectiveFadeIn + zoomIn).togetherWith(slideOut + effectiveFadeOut + zoomOut)
                            }

                            fun directionalVertical(enterFromBottom: Boolean): ContentTransform {
                                val slideIn = if (state.animSlideEnabled) {
                                    slideInVertically(offsetAnimSpec) { if (enterFromBottom) dist(it) else -dist(it) }
                                } else EnterTransition.None
                                val slideOut = if (state.animSlideEnabled) {
                                    slideOutVertically(offsetAnimSpec) { if (enterFromBottom) -dist(it) / 3 else dist(it) / 3 }
                                } else ExitTransition.None
                                return (slideIn + fadeInPart + zoomIn).togetherWith(slideOut + fadeOutPart + zoomOut)
                            }

                            // Unified One UI-style Swipe-Up-to-Home Return Animation from ANY screen
                            if (targetState == LauncherScreen.HOME && initialState != LauncherScreen.HOME) {
                                val homeEase = androidx.compose.animation.core.CubicBezierEasing(0.20f, 0.90f, 0.24f, 1.0f)
                                (fadeIn(tween(260, easing = homeEase)) +
                                    scaleIn(tween(260, easing = homeEase), initialScale = 0.96f))
                                    .togetherWith(
                                        fadeOut(tween(220, easing = homeEase)) +
                                            scaleOut(tween(260, easing = homeEase), targetScale = 0.88f) +
                                            slideOutVertically(tween(260, easing = homeEase)) { -(it * 0.06f).toInt() }
                                    )
                            } else if (targetState != LauncherScreen.HOME && initialState != LauncherScreen.HOME) {
                                when (state.lastSwipeDirection) {
                                    com.freelauncher.app.ui.viewmodel.SwipeDirection.LEFT -> directionalHorizontal(enterFromRight = true)
                                    com.freelauncher.app.ui.viewmodel.SwipeDirection.RIGHT -> directionalHorizontal(enterFromRight = false)
                                    com.freelauncher.app.ui.viewmodel.SwipeDirection.UP -> directionalVertical(enterFromBottom = true)
                                    com.freelauncher.app.ui.viewmodel.SwipeDirection.DOWN -> directionalVertical(enterFromBottom = false)
                                }
                            } else {
                                fun slotFor(screen: LauncherScreen): String? {
                                    val name = screen.name
                                    return when {
                                        state.leftPage == name || (screen == LauncherScreen.FINDER && state.leftPage == "SEARCH") -> "LEFT"
                                        state.rightPage == name || (screen == LauncherScreen.FINDER && state.rightPage == "SEARCH") -> "RIGHT"
                                        state.topPage == name || (screen == LauncherScreen.FINDER && state.topPage == "SEARCH") -> "TOP"
                                        state.bottomPage == name || (screen == LauncherScreen.FINDER && state.bottomPage == "SEARCH") -> "BOTTOM"
                                        else -> null
                                    }
                                }

                                val targetSlot = if (targetState == LauncherScreen.HOME) null else slotFor(targetState)
                                val initialSlot = if (initialState == LauncherScreen.HOME) null else slotFor(initialState)

                                when {
                                    targetState == LauncherScreen.PAGE_3 && state.lastSwipeDirection == com.freelauncher.app.ui.viewmodel.SwipeDirection.RIGHT ->
                                        directionalHorizontal(enterFromRight = false)
                                    initialState == LauncherScreen.PAGE_3 && targetState == LauncherScreen.HOME && state.lastSwipeDirection == com.freelauncher.app.ui.viewmodel.SwipeDirection.LEFT ->
                                        directionalHorizontal(enterFromRight = true)
                                    targetState == LauncherScreen.PAGE_3 -> directionalHorizontal(enterFromRight = true)
                                    initialState == LauncherScreen.PAGE_3 -> directionalHorizontal(enterFromRight = false)
                                    targetSlot == "LEFT" -> directionalHorizontal(enterFromRight = false)
                                    initialSlot == "LEFT" -> directionalHorizontal(enterFromRight = true)
                                    targetSlot == "RIGHT" -> directionalHorizontal(enterFromRight = true)
                                    initialSlot == "RIGHT" -> directionalHorizontal(enterFromRight = false)
                                    targetSlot == "TOP" -> directionalVertical(enterFromBottom = false)
                                    initialSlot == "TOP" -> directionalVertical(enterFromBottom = true)
                                    targetSlot == "BOTTOM" -> directionalVertical(enterFromBottom = true)
                                    initialSlot == "BOTTOM" -> directionalVertical(enterFromBottom = false)
                                    targetState == LauncherScreen.FINDER -> directionalVertical(enterFromBottom = true)
                                    initialState == LauncherScreen.FINDER -> directionalVertical(enterFromBottom = false)
                                    else -> (fadeInPart + zoomIn).togetherWith(fadeOutPart + zoomOut)
                                }
                            }
                        },
                        label = "screen_navigation_animation",
                    ) { targetScreen ->
                        when (targetScreen) {
                            LauncherScreen.HOME -> {
                                HomeScreen(
                                    state = state,
                                    currentTimeFlow = viewModel.currentTime,
                                    onNavigate = onNavigate,
                                    onOpenSettings = onOpenSettings,
                                    scribbleState = scribbleState,
                                    onScribbleStrokeStarted = { pt -> viewModel.onScribbleStrokeStarted(pt) },
                                    onScribbleStrokeUpdated = { pt -> viewModel.onScribbleStrokeUpdated(pt) },
                                    onScribbleStrokeCompleted = { points, action, recognizer ->
                                        viewModel.onScribbleStrokeCompleted(points, action, recognizer)
                                    },
                                    onClearScribble = { viewModel.clearScribbleSearch() },
                                    onBackspaceScribble = { viewModel.onBackspaceScribble() },
                                    onLaunchApp = onLaunchApp,
                                    onLongPressApp = onLongPressApp,
                                    onOpenSearch = { viewModel.openSearchFromHome() },
                                    onOpenSearchWithQuery = { query -> viewModel.openSearchWithQuery(query) },
                                    onOpenDialer = { viewModel.openDialerApp(context) },
                                    onOpenClock = { viewModel.openClockApp(context) },
                                    onOpenCalendar = { viewModel.openCalendarApp(context) },
                                    onClockStyleChanged = onClockStyleChanged,
                                    onTimeCardOffsetChanged = onTimeCardOffsetChanged,
                                    onResetTimeCardOffset = onResetTimeCardOffset,
                                    onTimeCardScaleChanged = onTimeCardScaleChanged,
                                    onClockEditModeToggled = { onClockEditModeToggled(it) },
                                    onToggleUltraFocus = { onToggleLock() },
                                    onOpenMusicPlayer = { viewModel.setShowMusicPlayerOverlay(true) },
                                    onTogglePlayPause = { viewModel.toggleMediaPlayPause() },
                                    onSkipNext = { viewModel.skipMediaNext() },
                                    onSkipPrevious = { viewModel.skipMediaPrevious() },
                                    onDismissMusicPlayer = { viewModel.setShowMusicPlayerOverlay(false) },
                                    onSwipeLeftPage = { viewModel.handleSwipe(com.freelauncher.app.ui.viewmodel.SwipeDirection.LEFT) },
                                    onSwipeRightPage = { viewModel.handleSwipe(com.freelauncher.app.ui.viewmodel.SwipeDirection.RIGHT) },
                                    onSwipeTopPage = { viewModel.handleSwipe(com.freelauncher.app.ui.viewmodel.SwipeDirection.DOWN) },
                                    onSwipeBottomPage = { viewModel.handleSwipe(com.freelauncher.app.ui.viewmodel.SwipeDirection.UP) },
                                    appWidgetManager = appWidgetManager,
                                    appWidgetHost = appWidgetHost,
                                    onAddHomeWidget = { launchHomeWidgetPicker() },
                                    onRemoveHomeWidget = { viewModel.removeWidgetFromHome(it) },
                                    onResizeHomeWidgetGrid = { id, c, r -> viewModel.updateHomeWidgetGridSize(id, c, r) },
                                    onOpenTheming = { viewModel.setWallpaperPickerVisible(true) },
                                    onOpenAiWidgetCreator = { viewModel.setShowAiWidgetCreator(true) },
                                    onRemoveAiWidget = { viewModel.removeAiWidget(it) },
                                    onToggleAiWidgetLocation = { viewModel.toggleAiWidgetLocation(it) },
                                    onRefreshAiWidget = { viewModel.refreshAiWidget(it) },
                                    onUpdateStickyNote = { viewModel.setHomeStickyNoteText(it) },
                                    onHomeMenuBlurChanged = { isHomeMenuBlurActive = it },
                                    iconPackManager = viewModel.iconPackManager,
                                    scribbleRecognizer = viewModel.scribbleRecognizer,
                                    onSelectScribbleCandidate = { viewModel.replaceLastScribbleCandidate(it) },
                                    onScribbleTouchDown = { viewModel.onScribbleTouchDown() },
                                    onRefreshGeminiGreeting = { viewModel.refreshGeminiGreeting(force = true) },
                                    onHomeElementsConfigChanged = { viewModel.updateHomeElementsConfig(it) }
                                )
                            }
                            LauncherScreen.SIX_APPS -> {
                                SixAppsView(
                                    state = state,
                                    currentTimeFlow = viewModel.currentTime,
                                    onLaunchApp = onLaunchApp,
                                    onLongPressApp = onLongPressApp,
                                    onNavigate = onNavigate,
                                    onToggleLock = onToggleLock,
                                    onOpenMultiPin = onOpenMultiPin,
                                    onOpenRearrangePinned = { viewModel.setRearrangePinnedDialogVisible(true) },
                                    onClearLockFeedback = onClearLockFeedback,
                                    onToggleUltraFocus = { onToggleLock() },
                                    onAutoFillMostUsed = { viewModel.applyMostUsedToQuickAccess() },
                                    onSwipeDirection = { viewModel.handleSwipe(it) },
                                    iconPackManager = viewModel.iconPackManager
                                )
                            }
                            LauncherScreen.ALL_APPS -> {
                                AllAppsScreen(
                                    state = state,
                                    onLaunchApp = onLaunchApp,
                                    onLongPressApp = onLongPressApp,
                                    onNavigate = onNavigate,
                                    onSearchQueryChange = onSearchQueryChange,
                                    iconPackManager = viewModel.iconPackManager,
                                    onRequestFinderPermissions = { requestAllFinderPermissions() },
                                    onRequestRootAccess = {
                                        viewModel.requestRootForFinder { granted ->
                                            val msg = if (granted) "Root Access (su) Granted for OneUI Finder" else "Root Access Unavailable or Denied"
                                            android.widget.Toast.makeText(this@MainActivity, msg, android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onOpenSettings = onOpenSettings,
                                    onExitSearchOnlyMode = { viewModel.exitSearchOnlyMode() },
                                    onOpenCategoryManager = { viewModel.setCategoryManagerSheetVisible(true) },
                                    onOpenIconPackSheet = { viewModel.setShowIconPackSheetFromDrawer(true) },
                                    onMoveAppInFolder = { catId, orderedIds, appId, delta ->
                                        viewModel.moveAppInCategoryFolder(catId, orderedIds, appId, delta)
                                    },
                                    onPromoteAppInFolder = { catId, orderedIds, appId ->
                                        viewModel.promoteAppToFirstInFolder(catId, orderedIds, appId)
                                    },
                                    onResetFolderOrder = { catId ->
                                        viewModel.resetCategoryFolderOrder(catId)
                                    }
                                )
                            }
                            LauncherScreen.FINDER -> {
                                FinderScreen(
                                    state = state,
                                    onLaunchApp = onLaunchApp,
                                    onLongPressApp = onLongPressApp,
                                    onNavigate = onNavigate,
                                    onFinderQueryChange = onFinderQueryChange,
                                    iconPackManager = viewModel.iconPackManager,
                                    onRequestFinderPermissions = { requestAllFinderPermissions() },
                                    onRequestRootAccess = {
                                        viewModel.requestRootForFinder { granted ->
                                            val msg = if (granted) "Root Access (su) Granted for OneUI Finder" else "Root Access Unavailable or Denied"
                                            android.widget.Toast.makeText(this@MainActivity, msg, android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                            }
                            LauncherScreen.RSS_FEED -> {
                                RssFeedScreen(
                                    state = state,
                                    onNavigate = onNavigate,
                                    onOpenArticle = onOpenArticle,
                                    onManualRefresh = onManualRefresh,
                                    onOpenAddFeedDialog = onOpenRssManager,
                                    onOpenSettings = onOpenSettings,
                                    onSwipeDirection = { viewModel.handleSwipe(it) }
                                )
                            }
                            LauncherScreen.TIME_AWAY -> {
                                TimeAwayScreen(
                                    state = state,
                                    onNavigate = onNavigate,
                                    onOpenUsageSettings = { viewModel.openUsageAccessSettings(context) },
                                    onSwipeDirection = { viewModel.handleSwipe(it) }
                                )
                            }
                            LauncherScreen.WIDGETS -> {
                                WidgetsScreen(
                                    state = state,
                                    appWidgetHost = appWidgetHost,
                                    appWidgetManager = appWidgetManager,
                                    onNavigate = onNavigate,
                                    onSwipeDirection = { viewModel.handleSwipe(it) },
                                    onTogglePinToHome = { viewModel.toggleWidgetOnHome(it) },
                                    onRequestBindSystemWidget = { info -> requestBindSystemWidget(info) },
                                    onRemoveBoundWidget = { id ->
                                        appWidgetHost?.deleteAppWidgetId(id)
                                        viewModel.removeBoundWidget(id)
                                    },
                                    onUpdateWidgetHeight = { id, h -> viewModel.updateBoundWidgetHeight(id, h) },
                                    onToggleWidgetsLock = { viewModel.setWidgetsLayoutLocked(it) },
                                    onMoveWidget = { id, delta -> viewModel.moveBoundWidget(id, delta) },
                                    onResizeWidgetGrid = { id, c, r -> viewModel.updateHomeWidgetGridSize(id, c, r) },
                                    onToggleAiWidgetLocation = { viewModel.toggleAiWidgetLocation(it) },
                                    onRefreshAiWidget = { viewModel.refreshAiWidget(it) },
                                    onRemoveAiWidget = { viewModel.removeAiWidget(it) },
                                    onLaunchApp = onLaunchApp,
                                    onUpdateStickyNote = { viewModel.setHomeStickyNoteText(it) },
                                    onLiquidGlassPresetChanged = { viewModel.setLiquidGlassPreset(it) },
                                    onToggleForceLiquidGlassAllWidgets = { viewModel.setForceLiquidGlassWidgets(it) },
                                    onAddNote = { viewModel.addQuickNote(it) },
                                    onTogglePlayPause = { viewModel.toggleMediaPlayPause() },
                                    onSkipNext = { viewModel.skipMediaNext() },
                                    onSkipPrevious = { viewModel.skipMediaPrevious() },
                                    onOpenPageManager = { viewModel.setPageManagerSheetVisible(true) }
                                )
                            }
                            LauncherScreen.PAGE_3 -> {
                                TimeAwayScreen(
                                    state = state,
                                    onNavigate = onNavigate,
                                    onOpenUsageSettings = { viewModel.openUsageAccessSettings(context) },
                                    onSwipeDirection = { viewModel.handleSwipe(it) }
                                )
                            }
                        }
                    }
                    }
                    }

                    LauncherPrimaryOverlays(
                        state = state,
                        onSetAppCategory = onSetAppCategory,
                        onClockStyleChanged = onClockStyleChanged,
                        onOpenWallpaperPicker = onOpenWallpaperPicker,
                        onOpenCategoryManager = onOpenCategoryManager,
                        onOpenRssManager = onOpenRssManager,
                        onManualRefresh = onManualRefresh
                    )

                    LauncherSecondaryOverlays(
                        state = state,
                        onSelectWallpaper = onSelectWallpaper,
                        saveCustomWallpaper = saveCustomWallpaper,
                        removeCustomWallpaper = removeCustomWallpaper,
                        setWallpaperDim = setWallpaperDim,
                        onOpenCreator = onOpenCreator,
                        onDeleteTheme = onDeleteTheme
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Pressing Home or swiping Home from anywhere returns cleanly to the Home screen
        if (intent.action == android.content.Intent.ACTION_MAIN &&
            intent.hasCategory(android.content.Intent.CATEGORY_HOME)
        ) {
            viewModel.clearScribbleSearch()
            viewModel.setFinderQuery("")
            viewModel.setSearchQuery("")
            viewModel.setSettingsSheetVisible(false)
            viewModel.setWallpaperPickerVisible(false)
            viewModel.setPageManagerSheetVisible(false)
            viewModel.setScribbleTunerSheetVisible(false)
            viewModel.setShowAiWidgetCreator(false)
            viewModel.setAtmosphericCreatorVisible(false)
            viewModel.navigateTo(LauncherScreen.HOME)
            if (viewModel.uiState.value.customGreeting == "gemini_ai" && viewModel.uiState.value.geminiApiKey.isNotBlank()) {
                viewModel.refreshGeminiGreeting(force = false)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Always restore status bar clock when leaving Aether to any other app
        com.freelauncher.app.ui.util.RootPowerToolkit.sendHomeStatusBarClockVisibility(this, false)
    }

    override fun onResume() {
        super.onResume()
        val unlockAt = pendingUnlockTimestampMs
        pendingUnlockTimestampMs = 0L
        if (unlockAt > 0L && (android.os.SystemClock.elapsedRealtime() - unlockAt) in 0L..900L) {
            viewModel.triggerUnlockFlyIn()
        }
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.show(WindowInsetsCompat.Type.statusBars())
        // Defer background refreshes by 260ms so Recents -> Home frames stay locked at 120fps
        window.decorView.postDelayed({
            viewModel.refreshApps(forceRefresh = false)
            viewModel.refreshDigitalWellbeingStats()
            viewModel.refreshFinderPermissions()
            if (viewModel.uiState.value.customGreeting == "gemini_ai" && viewModel.uiState.value.geminiApiKey.isNotBlank()) {
                viewModel.refreshGeminiGreeting(force = false)
            }
        }, 260L)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            appWidgetHost?.stopListening()
        } catch (_: Exception) {}
    }

    @Composable
    private fun LauncherPrimaryOverlays(
        state: com.freelauncher.app.ui.viewmodel.LauncherUiState,
        onSetAppCategory: (String, String) -> Unit,
        onClockStyleChanged: (ClockStyle) -> Unit,
        onOpenWallpaperPicker: () -> Unit,
        onOpenCategoryManager: () -> Unit,
        onOpenRssManager: () -> Unit,
        onManualRefresh: () -> Unit
    ) {
        // Dialog 1.5: Multi-App Selection Dialog
        if (state.showMultiPinDialog) {
            MultiAppPinDialog(
                installedApps = state.installedApps,
                initiallyPinnedIds = state.pinnedApps.map { it.id },
                onDismiss = { viewModel.setMultiPinDialogVisible(false) },
                onConfirm = { ids ->
                    viewModel.updatePinnedApps(ids)
                    viewModel.setMultiPinDialogVisible(false)
                }
            )
        }

        // Dialog 1.7: Rearrange Pinned Apps Dialog
        if (state.showRearrangePinnedDialog) {
            RearrangePinnedDialog(
                pinnedApps = state.pinnedApps,
                currentAlignment = state.sixAppsAlignment,
                onSixAppsAlignmentChanged = { viewModel.setSixAppsAlignment(it) },
                onMoveUp = { viewModel.movePinnedAppUp(it) },
                onMoveDown = { viewModel.movePinnedAppDown(it) },
                onUnpin = { viewModel.unpinApp(it) },
                onDismiss = { viewModel.setRearrangePinnedDialogVisible(false) }
            )
        }

        // Dialog 1.6: Single App Pin & Category Customization Dialog
        if (state.selectedAppForPinning != null) {
            val selectedApp = state.selectedAppForPinning!!
            PinAppDialog(
                app = selectedApp,
                isAlreadyPinned = selectedApp.isPinned,
                pinnedCount = state.pinnedApps.size,
                maxSlots = 6,
                categories = state.categories,
                allAppsAlignment = state.allAppsAlignment,
                onAllAppsAlignmentChanged = { viewModel.setAllAppsAlignment(it) },
                isAppLocked = selectedApp.packageName in state.lockedAppPackages,
                onToggleAppLocked = { viewModel.toggleAppLocked(selectedApp.packageName) },
                iconPackManager = viewModel.iconPackManager,
                iconDisplayMode = state.iconDisplayMode,
                selectedIconPackPackage = state.selectedIconPackPackage,
                minimalConfig = state.minimalIconPackConfig,
                hasCustomIcon = selectedApp.packageName in state.customAppIcons,
                onCustomizeIcon = { appToCustomize -> viewModel.openAppIconPicker(appToCustomize) },
                isAppFrozen = selectedApp.packageName in state.frozenPackages,
                onFreezeStateChanged = { frozen ->
                    viewModel.refreshFrozenPackages()
                },
                currentCustomization = state.appCustomizations[selectedApp.packageName],
                onSaveCustomization = { custom -> viewModel.updateAppCustomization(custom) },
                onDismiss = { viewModel.closePinDialog() },
                onConfirmPin = { viewModel.pinApp(it) },
                onConfirmUnpin = { viewModel.unpinApp(it) },
                onSetCategory = onSetAppCategory
            )
        }

        // Per-App Custom Icon Picker Sheet
        if (state.appPendingIconPicker != null) {
            val pickerApp = state.appPendingIconPicker!!
            com.freelauncher.app.ui.components.AppIconPickerDialog(
                app = pickerApp,
                installedIconPacks = state.installedIconPacks,
                defaultIconPackPackage = state.selectedIconPackPackage,
                currentOverride = state.customAppIcons[pickerApp.packageName],
                iconPackManager = viewModel.iconPackManager,
                onSelectIcon = { packPkg, drawableName ->
                    viewModel.setCustomAppIcon(pickerApp.packageName, packPkg, drawableName)
                },
                onResetIcon = {
                    viewModel.clearCustomAppIcon(pickerApp.packageName)
                },
                onOpenIconPackSheet = {
                    viewModel.closeAppIconPicker()
                    viewModel.setShowIconPackSheetFromDrawer(true)
                },
                onDismiss = { viewModel.closeAppIconPicker() }
            )
        }

        // Quick Icon Pack & Styles Sheet opened directly from Apps Screen
        if (state.showIconPackSheetFromDrawer) {
            IconPackSheet(
                iconDisplayMode = state.iconDisplayMode,
                selectedIconPackPackage = state.selectedIconPackPackage,
                installedIconPacks = state.installedIconPacks,
                minimalIconPackConfig = state.minimalIconPackConfig,
                onIconDisplayModeChanged = { viewModel.setIconDisplayMode(it) },
                onSelectedIconPackChanged = { viewModel.setSelectedIconPack(it) },
                onOpenMinimalIconPackCreator = {
                    viewModel.setShowIconPackSheetFromDrawer(false)
                    viewModel.setShowMinimalIconPackCreator(true)
                },
                installedApps = state.installedApps,
                iconPackManager = viewModel.iconPackManager,
                geminiApiKey = state.geminiApiKey,
                aiIconRecipesCount = state.aiIconRecipes.size,
                isAnalyzingAiIcons = state.isAnalyzingAiIcons,
                aiIconStatus = state.aiIconStatus,
                onRunGeminiIconAssistant = { viewModel.runGeminiIconPackAssistant() },
                onClearAiIcons = { viewModel.clearAiIconRecipes() },
                onDismiss = { viewModel.setShowIconPackSheetFromDrawer(false) }
            )
        }

        // Dialog 2: RSS Manager Dialog
        if (state.showRssManagerDialog) {
            RssManagerDialog(
                feeds = state.feeds,
                onAddFeed = { title, url -> viewModel.addFeed(title, url) },
                onToggleFeed = { viewModel.toggleFeed(it) },
                onDeleteFeed = { viewModel.deleteFeed(it) },
                onManualRefresh = onManualRefresh,
            ) { viewModel.setRssManagerVisible(visible = false) }
        }

        // Dialog 3: Add Custom Category Dialog
        if (state.showAddCategoryDialog) {
            AddCategoryDialog(
                existingCategories = state.categories,
                onDismiss = { viewModel.setAddCategoryDialogVisible(visible = false) },
            ) { title ->
                viewModel.addCategory(title)
            }
        }

        LauncherSettingsOverlay(
            state = state,
            onClockStyleChanged = onClockStyleChanged,
            onOpenWallpaperPicker = onOpenWallpaperPicker,
            onOpenCategoryManager = onOpenCategoryManager,
            onOpenRssManager = onOpenRssManager,
            onManualRefresh = onManualRefresh
        )
    }

    @Composable
    private fun LauncherSettingsOverlay(
        state: com.freelauncher.app.ui.viewmodel.LauncherUiState,
        onClockStyleChanged: (ClockStyle) -> Unit,
        onOpenWallpaperPicker: () -> Unit,
        onOpenCategoryManager: () -> Unit,
        onOpenRssManager: () -> Unit,
        onManualRefresh: () -> Unit
    ) {
        // Sheet 1: Comprehensive Launcher Settings Sheet
        val safeModeCtx = androidx.compose.ui.platform.LocalContext.current
        var safeModeBannerVisible by remember { mutableStateOf(LauncherApplication.isSafeModeActive(safeModeCtx)) }
        LaunchedEffect(Unit) {
            viewModel.refreshPowerSaveMode(safeModeCtx)
            viewModel.refreshFrozenPackages()
        }
        if (safeModeBannerVisible) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                    color = Color(0xFF7F1D1D).copy(alpha = 0.94f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFCA5A5).copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Safe Mode Active",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "Two startup crashes were detected. Heavy effects are paused so you can recover safely.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                val trace = LauncherApplication.getLastCrashTrace(safeModeCtx) ?: "No crash trace saved."
                                val cb = safeModeCtx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                cb?.setPrimaryClip(android.content.ClipData.newPlainText("Aether Crash Trace", trace))
                                android.widget.Toast.makeText(safeModeCtx, "Crash trace copied", android.widget.Toast.LENGTH_SHORT).show()
                            }) {
                                Text("Copy Log", color = Color(0xFFFECACA))
                            }
                            TextButton(onClick = { viewModel.setSettingsSheetVisible(true) }) {
                                Text("Settings", color = Color.White)
                            }
                            Button(onClick = {
                                LauncherApplication.exitSafeMode(safeModeCtx)
                                safeModeBannerVisible = false
                            }) {
                                Text("Exit")
                            }
                        }
                    }
                }
            }
        }
        if (state.amoledInBatterySaver && state.isPowerSaveMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
            )
        }
        if (state.showSettingsSheet) {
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
                onClockStyleChanged = onClockStyleChanged,
                onFontChanged = { viewModel.setFontFamily(it) },
                onThemeChanged = { viewModel.setThemeMode(it) },
                onOpenWallpaperPicker = onOpenWallpaperPicker,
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
                onOpenCategoryManager = onOpenCategoryManager,
                onOpenRssManager = onOpenRssManager,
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
                onOpenWidgetsSection = { viewModel.navigateTo(LauncherScreen.WIDGETS) },
                onRequestFinderPermissions = { requestAllFinderPermissions() },
                onRequestRootAccess = {
                    viewModel.requestRootForFinder { granted ->
                        val msg = if (granted) "Root Access (su) Granted for OneUI Finder" else "Root Access Unavailable or Denied"
                        android.widget.Toast.makeText(this@MainActivity, msg, android.widget.Toast.LENGTH_SHORT).show()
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
                onAddHomeWidget = { launchHomeWidgetPicker() },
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
                onOpenAiWidgetCreator = { viewModel.setShowAiWidgetCreator(true) },
                enableNiagaraAlphabetSlider = state.enableNiagaraAlphabetSlider,
                onEnableNiagaraAlphabetSliderToggled = { viewModel.setEnableNiagaraAlphabetSlider(it) },
                enableRootDoubleTapSleep = state.enableRootDoubleTapSleep,
                onEnableRootDoubleTapSleepToggled = { viewModel.setEnableRootDoubleTapSleep(it) },
                showTelemetryHomeWidget = state.showTelemetryHomeWidget,
                onShowTelemetryHomeWidgetToggled = { viewModel.setShowTelemetryHomeWidget(it) },
                enableWallpaperZoom = state.enableWallpaperZoom,
                onEnableWallpaperZoomToggled = { viewModel.setEnableWallpaperZoom(it) },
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
                    try {
                        stickyFontPickerLauncher.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream", "*/*"))
                    } catch (_: Exception) {}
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
                onManualRefreshRss = onManualRefresh,
            ) { viewModel.setSettingsSheetVisible(visible = false) }
        }
    }

    @Composable
    private fun LauncherSecondaryOverlays(
        state: com.freelauncher.app.ui.viewmodel.LauncherUiState,
        onSelectWallpaper: (String) -> Unit,
        saveCustomWallpaper: (android.net.Uri) -> Unit,
        removeCustomWallpaper: () -> Unit,
        setWallpaperDim: (Float) -> Unit,
        onOpenCreator: () -> Unit,
        onDeleteTheme: (String) -> Unit
    ) {
        // Gemini AI Widget Creator Dialog
        if (state.showAiWidgetCreator) {
            com.freelauncher.app.ui.components.AiWidgetCreatorDialog(
                hasApiKey = state.geminiApiKey.isNotBlank(),
                isGenerating = state.isGeneratingAiWidget,
                onGenerate = { prompt -> viewModel.createAiWidget(prompt) },
                onGenerateAdvanced = { prompt, type, pinToHome ->
                    viewModel.createAiWidgetAdvanced(prompt, type, pinToHome)
                },
                onDismiss = { viewModel.setShowAiWidgetCreator(false) }
            )
        }

        // Apple Pencil Scribble Animation Tuner Sheet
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

        // Spatial 2D Page Manager Sheet
        if (state.showPageManagerSheet) {
            PageManagerSheet(
                topPage = state.topPage,
                leftPage = state.leftPage,
                rightPage = state.rightPage,
                bottomPage = state.bottomPage,
                onApply = { top, left, right, bottom ->
                    viewModel.saveDirectionalPages(top, left, right, bottom)
                },
                onDismiss = { viewModel.setPageManagerSheetVisible(false) }
            )
        }

        // Minimal Icon Pack Creator Dialog
        if (state.showMinimalIconPackCreator) {
            MinimalIconPackCreatorDialog(
                initialConfig = state.minimalIconPackConfig,
                onDismiss = { viewModel.setShowMinimalIconPackCreator(false) },
                onSaveConfig = { viewModel.saveMinimalIconPackConfig(it) },
                iconPackManager = viewModel.iconPackManager
            )
        }

        // About noma & Support Sheet
        if (state.showAboutSheet) {
            AboutSheet(
                onOpenUrl = { url -> viewModel.openWebUrl(this@MainActivity, url) },
                onDismiss = { viewModel.setAboutSheetVisible(false) }
            )
        }

        // Mindful Pause Dialog
        if (state.appPendingMindfulPause != null) {
            MindfulPauseDialog(
                app = state.appPendingMindfulPause,
                durationSeconds = state.mindfulPauseDurationSec,
                onContinue = { viewModel.confirmMindfulPause(this@MainActivity) },
                onCancel = { viewModel.cancelMindfulPause() }
            )
        }

        // Set/Change 4-Digit PIN Dialog
        if (state.showSetPinDialog) {
            SetPinDialog(
                existingPin = state.customPin,
                onDismiss = { viewModel.setSetPinDialogVisible(false) },
                onConfirmPin = { pin ->
                    viewModel.setCustomPin(pin)
                }
            )
        }

        // Backup & Restore Sheet
        if (state.showBackupSheet) {
            BackupRestoreSheet(
                onExportBackupJson = { viewModel.exportBackupJsonAsync() },
                onImportBackupJson = { json -> viewModel.importBackupJsonAsync(json) },
                onDismiss = { viewModel.setBackupSheetVisible(false) }
            )
        }

        // 4-Digit PIN Unlock Numpad Sheet
        if (state.showPinUnlockSheet) {
            PinUnlockSheet(
                targetPin = state.customPin,
                lockoutSeconds = state.pinLockoutSeconds,
                onVerifyPin = { pin -> viewModel.verifyEnteredPin(pin) },
                onPinCorrect = {
                    viewModel.unlockAllApps(this@MainActivity)
                },
                onSwitchToBiometric = {
                    viewModel.setPinUnlockSheetVisible(false)
                    viewModel.setLockMethod("biometric")
                    viewModel.requestAccessToAllApps()
                },
                onDismiss = {
                    viewModel.setPinUnlockSheetVisible(false)
                    viewModel.onBiometricPromptHandled()
                }
            )
        }

        // Onboarding & Gesture Guide Sheet
        if (state.showOnboardingGuide) {
            OnboardingSheet(
                onSetDefaultLauncher = {
                    viewModel.openDefaultLauncherChooser(this@MainActivity)
                },
                onCompleteOnboarding = {
                    viewModel.completeOnboarding()
                },
                onDismiss = {
                    viewModel.completeOnboarding()
                }
            )
        }

        // Sheet 2: Transparent Atmosphere & Wallpaper Selector
        if (state.showWallpaperPicker) {
            TransparentWallpaperSheet(
                currentWallpaperId = state.wallpaperId,
                customWallpaperUri = state.customWallpaperUri,
                userWallpapers = state.customWallpapers,
                wallpaperDim = state.wallpaperDim,
                wallpaperTintColorLong = state.wallpaperTintColorLong,
                wallpaperTintAlpha = state.wallpaperTintAlpha,
                onSelectWallpaper = onSelectWallpaper,
                onSelectCustomWallpaperUri = saveCustomWallpaper,
                onRemoveCustomWallpaper = removeCustomWallpaper,
                onWallpaperDimChange = setWallpaperDim,
                onWallpaperTintChange = { colorLong, alpha -> viewModel.setWallpaperTint(colorLong, alpha) },
                onOpenCreator = onOpenCreator,
                onDeleteTheme = onDeleteTheme,
            ) { viewModel.setWallpaperPickerVisible(visible = false) }
        }

        // Atmospheric Theme Creator Dialog
        if (state.showAtmosphericCreator) {
            AtmosphericThemeCreatorDialog(
                onSave = { name, colors, isDark, applyAsWallpaper ->
                    viewModel.saveAtmosphericTheme(name, colors, isDark, applyAsWallpaper)
                },
                onDismiss = { viewModel.setAtmosphericCreatorVisible(false) }
            )
        }

        // Sheet 3: Full Category Manager & Restructuring Sheet
        if (state.showCategoryManagerSheet) {
            CategoryManagerSheet(
                categories = state.categories,
                installedApps = state.installedApps,
                onAddCategory = { title ->
                    viewModel.addCategory(title)
                },
                onRenameCategory = { id, title ->
                    viewModel.renameCategory(id, title)
                },
                onDeleteCategory = { id ->
                    viewModel.deleteCategory(id)
                },
                onToggleCategoryVisibility = { id ->
                    viewModel.toggleCategoryVisibility(id)
                },
                onMoveCategoryUp = { id ->
                    viewModel.moveCategoryUp(id)
                },
                onMoveCategoryDown = { id ->
                    viewModel.moveCategoryDown(id)
                },
                onResetToDefaults = {
                    viewModel.resetCategoriesToDefault()
                },
                geminiApiKey = state.geminiApiKey,
                geminiKeyStatus = state.geminiKeyStatus,
                isAiCategorizing = state.isAiCategorizingApps,
                aiCategorizationStatus = state.aiCategorizationStatus,
                onSaveGeminiApiKey = { viewModel.setGeminiApiKey(it) },
                onRunAiCategorizeAll = { viewModel.runGeminiSmartCategorization(onlyUncategorized = false) },
                onRunAiCategorizeUncategorized = { viewModel.runGeminiSmartCategorization(onlyUncategorized = true) },
                onClearAiStatus = { viewModel.clearAiCategorizationStatus() },
            ) { viewModel.setCategoryManagerSheetVisible(visible = false) }
        }
    }
}
