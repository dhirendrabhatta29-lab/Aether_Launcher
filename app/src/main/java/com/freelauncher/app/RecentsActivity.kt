package com.freelauncher.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.graphics.Rect as AndroidRect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.lifecycleScope
import com.freelauncher.app.data.service.CachedTaskPreview
import com.freelauncher.app.data.service.DeckCardTransform
import com.freelauncher.app.data.service.DisplayAspectMetrics
import com.freelauncher.app.data.service.PrivilegedRecentsManager
import com.freelauncher.app.data.service.RecentTaskEntry
import com.freelauncher.app.data.service.RecentsLayoutStyle
import com.freelauncher.app.data.service.RecentsScrollSpeed
import com.freelauncher.app.data.service.RecentsSelectAnalyzer
import com.freelauncher.app.data.service.RecentsSelectResult
import com.freelauncher.app.data.service.RecentsSessionCache
import com.freelauncher.app.data.service.computeLeftCascadeDeckTransform
import com.freelauncher.app.data.service.openInCompactPopupView
import com.freelauncher.app.service.AetherGestureAccessibilityService
import com.freelauncher.app.ui.theme.FreeLauncherTheme
import com.freelauncher.app.ui.theme.LauncherFont
import com.freelauncher.app.ui.theme.LauncherThemeMode
import com.freelauncher.app.ui.util.LauncherHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Translucent fallback Recents Activity (`com.aether.launcher.ACTION_OPEN_RECENTS`)
 * for ADB / external intent launches, sharing the exact same [RecentsScreen] Composable
 * as [com.freelauncher.app.data.service.RecentsOverlayHost].
 */
class RecentsActivity : ComponentActivity() {

    companion object {
        const val ACTION_OPEN_RECENTS = "com.aether.launcher.ACTION_OPEN_RECENTS"
        const val EXTRA_FROM_INSIDE_APP = "from_inside_app"
    }

    private val loadedTasksState = mutableStateListOf<RecentTaskEntry>()
    private var lockedPackagesState = mutableStateOf<Set<String>>(emptySet())
    private var isLoadingState = mutableStateOf(false)
    private var rootAvailableState = mutableStateOf(true)
    private var snapshotSyncEpoch = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.action == ACTION_OPEN_RECENTS && AetherGestureAccessibilityService.isRunning()) {
            AetherGestureAccessibilityService.openRecentsFromExternal()
            finish()
            return
        }
        enableEdgeToEdge()
        window.setFormat(PixelFormat.TRANSLUCENT)
        window.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        applyWindowBlur(64)

        // Immediately seed from RecentsSessionCache for 0ms open with zero blocking spinner
        val cachedTasks = RecentsSessionCache.lastTasks
        loadedTasksState.clear()
        loadedTasksState.addAll(cachedTasks)
        lockedPackagesState.value = PrivilegedRecentsManager.getLockedPackages(this)
        isLoadingState.value = cachedTasks.isEmpty()

        val focusPrevious = intent?.getBooleanExtra(EXTRA_FROM_INSIDE_APP, false) == true
        pruneOldGrabCache()
        loadRecents()

        val prefs = getSharedPreferences("aether_boot_snapshot", Context.MODE_PRIVATE)
        val layoutStyle = RecentsLayoutStyle.fromId(
            prefs.getString("recents_layout_style", RecentsLayoutStyle.IOS_STACK.id)
        )
        val scrollSpeed = RecentsScrollSpeed.fromId(
            prefs.getString("recents_scroll_speed", RecentsScrollSpeed.NORMAL.id)
        )

        setContent {
            var childBackHandler by remember { mutableStateOf<() -> Boolean>({ false }) }
            BackHandler(enabled = true) {
                if (!childBackHandler()) {
                    returnToHome()
                }
            }

            FreeLauncherTheme(
                themeMode = LauncherThemeMode.OLED_BLACK,
                launcherFont = LauncherFont.MINIMAL_SANS
            ) {
                RecentsScreen(
                    tasks = loadedTasksState,
                    lockedPackages = lockedPackagesState.value,
                    isLoading = isLoadingState.value,
                    rootAvailable = rootAvailableState.value,
                    layoutStyle = layoutStyle,
                    scrollSpeed = scrollSpeed,
                    snapshotSyncEpoch = snapshotSyncEpoch.intValue,
                    focusPrevious = focusPrevious,
                    onUpdateBlurRadius = { radius -> applyWindowBlur(radius) },
                    onSaveScreenshot = { entry, bitmap ->
                        AetherGestureAccessibilityService.bridge?.onTakeScreenshot(this@RecentsActivity, entry, bitmap)
                            ?: saveBitmapToScreenshots(this@RecentsActivity, bitmap, entry.appLabel)
                    },
                    onRegisterBackHandler = { handler -> childBackHandler = handler },
                    onBackgroundTap = { returnToHome() },
                    onSelectTask = { task ->
                        LauncherHaptics.playClick(this@RecentsActivity)
                        PrivilegedRecentsManager.switchToTask(this@RecentsActivity, task)
                        finish()
                    },
                    onToggleLockInRecents = { task ->
                        LauncherHaptics.playTick(this@RecentsActivity)
                        val currentlyLocked = task.packageName in lockedPackagesState.value
                        lockedPackagesState.value = PrivilegedRecentsManager.setPackageLocked(
                            this@RecentsActivity,
                            task.packageName,
                            !currentlyLocked
                        )
                    },
                    onPinToScreen = { task ->
                        LauncherHaptics.playClick(this@RecentsActivity)
                        finish()
                        PrivilegedRecentsManager.ioScope.launch {
                            val ok = PrivilegedRecentsManager.pinAppToScreen(applicationContext, task)
                            withContext(Dispatchers.Main) {
                                val msg = if (ok) {
                                    "App pinned. Swipe up & hold (or hold Vol+ & Vol-) to unpin."
                                } else {
                                    "Couldn't pin app to screen"
                                }
                                Toast.makeText(applicationContext, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    onOpenInSplitScreen = { task ->
                        LauncherHaptics.playClick(this@RecentsActivity)
                        finish()
                        PrivilegedRecentsManager.ioScope.launch {
                            val ok = PrivilegedRecentsManager.openInSplitScreen(applicationContext, task)
                            if (!ok) {
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(applicationContext, "Couldn't open in split screen", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    onOpenInPopupView = { task ->
                        LauncherHaptics.playClick(this@RecentsActivity)
                        finish()
                        PrivilegedRecentsManager.ioScope.launch {
                            val ok = openInCompactPopupView(applicationContext, task)
                            if (!ok) {
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(applicationContext, "App doesn't support pop-up view", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    onDismissTask = { task ->
                        LauncherHaptics.playClick(this@RecentsActivity)
                        loadedTasksState.removeAll { it.taskId == task.taskId }
                        PrivilegedRecentsManager.ioScope.launch {
                            PrivilegedRecentsManager.dismissTask(task)
                        }
                        if (loadedTasksState.isEmpty()) {
                            returnToHome()
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        lockedPackagesState.value = PrivilegedRecentsManager.getLockedPackages(this)
        loadRecents()
    }

    private fun applyWindowBlur(radiusPx: Int) {
        val clamped = radiusPx.coerceIn(0, 140)
        val lp = window.attributes
        lp.dimAmount = if (clamped > 80) 0.62f else 0.34f
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (clamped > 0) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                lp.blurBehindRadius = clamped
            } else {
                lp.blurBehindRadius = 0
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            }
        }
        window.attributes = lp
    }

    private fun loadRecents() {
        val wasEmpty = loadedTasksState.isEmpty()
        if (wasEmpty) {
            isLoadingState.value = true
        }
        lifecycleScope.launch {
            val fresh = PrivilegedRecentsManager.fetchRecentTasksAndSyncSnapshots(this@RecentsActivity)
            if (fresh.isEmpty()) {
                val (hasRoot, _) = PrivilegedRecentsManager.testRootAndSnapshots()
                rootAvailableState.value = hasRoot
            } else {
                rootAvailableState.value = true
            }
            if (fresh != loadedTasksState.toList()) {
                loadedTasksState.clear()
                loadedTasksState.addAll(fresh)
            }
            snapshotSyncEpoch.intValue += 1
            isLoadingState.value = false
        }
    }

    private fun pruneOldGrabCache() {
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val dir = File(cacheDir, "recents_grabs")
                if (dir.exists()) {
                    val cutoff = System.currentTimeMillis() - 10 * 60_000L
                    dir.listFiles()?.forEach { f ->
                        if (f.lastModified() < cutoff) f.delete()
                    }
                }
            }
        }
    }

    private fun returnToHome() {
        runCatching {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
            )
        }
        finish()
    }
}

private data class SavedScreenshotInfo(
    val uri: Uri,
    val thumbnail: Bitmap,
    val appName: String
)

private sealed class SelectedGrabItem {
    data class TextGrab(val text: String) : SelectedGrabItem()
    data class ImageGrab(val bitmap: Bitmap) : SelectedGrabItem()
}

@Composable
fun RecentsScreen(
    tasks: SnapshotStateList<RecentTaskEntry>,
    lockedPackages: Set<String>,
    isLoading: Boolean,
    rootAvailable: Boolean,
    layoutStyle: RecentsLayoutStyle,
    scrollSpeed: RecentsScrollSpeed,
    snapshotSyncEpoch: Int,
    focusPrevious: Boolean,
    onUpdateBlurRadius: (Int) -> Unit = {},
    onSaveScreenshot: (suspend (RecentTaskEntry, Bitmap) -> Uri?)? = null,
    onRegisterBackHandler: (() -> Boolean) -> Unit = {},
    onBackgroundTap: () -> Unit,
    onSelectTask: (RecentTaskEntry) -> Unit,
    onToggleLockInRecents: (RecentTaskEntry) -> Unit,
    onPinToScreen: (RecentTaskEntry) -> Unit,
    onOpenInSplitScreen: (RecentTaskEntry) -> Unit,
    onOpenInPopupView: (RecentTaskEntry) -> Unit,
    onDismissTask: (RecentTaskEntry) -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val (cardWidth, cardHeight) = remember(configuration.screenWidthDp, configuration.screenHeightDp) {
        DisplayAspectMetrics.computeCardSize(
            context = context,
            maxWidth = configuration.screenWidthDp.dp,
            maxHeight = configuration.screenHeightDp.dp,
            heightFraction = 0.69f
        )
    }

    val pageSpacingDp = if (layoutStyle == RecentsLayoutStyle.IOS_STACK) (-24).dp else 18.dp
    val cardWidthPx = with(density) { cardWidth.toPx() }
    val pagePitchPx = with(density) { (cardWidth + pageSpacingDp).toPx() }

    val targetPreviewWidthPx = remember(configuration.screenWidthDp) {
        (context.resources.displayMetrics.widthPixels * 0.68f).toInt().coerceIn(480, 760)
    }

    // Cache decoded ImageBitmaps by (taskId, packageName) so Compose never re-allocates during scroll
    val previewCache = remember { mutableStateMapOf<Pair<Int, String>, CachedTaskPreview>() }
    val appIconCache = remember { mutableStateMapOf<String, ImageBitmap>() }
    val dominantColorCache = remember { mutableStateMapOf<String, Color>() }

    val initialIdx = if (focusPrevious && tasks.size > 1) 1 else 0
    val pagerState = rememberPagerState(
        initialPage = initialIdx,
        pageCount = { tasks.size.coerceAtLeast(1) }
    )
    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = PagerSnapDistance.atMost(scrollSpeed.maxFlingPages),
        snapAnimationSpec = spring(
            dampingRatio = scrollSpeed.snapDamping,
            stiffness = scrollSpeed.snapStiffness
        )
    )

    var activeMenuTaskId by remember { mutableStateOf<Int?>(null) }
    var activeMenuType by remember { mutableStateOf<String?>(null) }

    var isSelectMode by remember { mutableStateOf(false) }
    var selectResult by remember { mutableStateOf<RecentsSelectResult?>(null) }
    var selectedGrab by remember { mutableStateOf<SelectedGrabItem?>(null) }
    var selectAnalysisJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    var flashTaskId by remember { mutableStateOf<Int?>(null) }
    var savedScreenshot by remember { mutableStateOf<SavedScreenshotInfo?>(null) }

    // Smooth Hero Entry Animation (0f -> 1f): ramps window blur 0 -> 64, card scale 1.28f -> 1.0f, corners 0.dp -> 26.dp
    val entryProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entryProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.88f, stiffness = 540f)
        )
    }

    LaunchedEffect(Unit) {
        var lastBlur = -1
        snapshotFlow { entryProgress.value }.collect { p ->
            if (!isSelectMode) {
                val targetBlur = (p * 64f).roundToInt().coerceIn(0, 64)
                if (targetBlur != lastBlur) {
                    lastBlur = targetBlur
                    onUpdateBlurRadius(targetBlur)
                }
            }
        }
    }

    LaunchedEffect(isSelectMode) {
        if (isSelectMode) {
            onUpdateBlurRadius(115)
        } else {
            onUpdateBlurRadius((entryProgress.value * 64f).roundToInt().coerceIn(0, 64))
        }
    }

    // Only updates when the settled integer page changes — never per scroll frame
    val settledPage by remember { derivedStateOf { pagerState.currentPage } }

    LaunchedEffect(settledPage, tasks.size) {
        activeMenuTaskId = null
        activeMenuType = null
        selectAnalysisJob?.cancel()
        if (tasks.isNotEmpty()) {
            LauncherHaptics.playTick(context)
        }
    }

    LaunchedEffect(savedScreenshot) {
        if (savedScreenshot != null) {
            delay(4000L)
            savedScreenshot = null
        }
    }

    fun enterSelectMode(entry: RecentTaskEntry) {
        val bmp = previewCache[entry.taskId to entry.packageName]?.bitmap
        if (bmp == null || bmp.isRecycled) {
            Toast.makeText(context, "No preview available to select from", Toast.LENGTH_SHORT).show()
            return
        }
        activeMenuTaskId = null
        activeMenuType = null
        selectedGrab = null
        isSelectMode = true
        selectAnalysisJob?.cancel()
        selectAnalysisJob = scope.launch {
            selectResult = RecentsSelectAnalyzer.analyze(bmp)
        }
    }

    fun exitSelectMode() {
        selectAnalysisJob?.cancel()
        selectAnalysisJob = null
        isSelectMode = false
        selectResult = null
        selectedGrab = null
    }

    SideEffect {
        onRegisterBackHandler {
            when {
                activeMenuTaskId != null -> {
                    activeMenuTaskId = null
                    activeMenuType = null
                    true
                }
                selectedGrab != null -> {
                    selectedGrab = null
                    true
                }
                isSelectMode -> {
                    exitSelectMode()
                    true
                }
                else -> false
            }
        }
    }

    fun captureCurrentScreenshot(entry: RecentTaskEntry) {
        val bmp = previewCache[entry.taskId to entry.packageName]?.bitmap
        if (bmp == null || bmp.isRecycled) {
            Toast.makeText(context, "No preview available to capture", Toast.LENGTH_SHORT).show()
            return
        }
        LauncherHaptics.playClick(context)
        flashTaskId = entry.taskId
        scope.launch {
            delay(420L)
            flashTaskId = null
        }
        scope.launch {
            val uri = onSaveScreenshot?.invoke(entry, bmp) ?: saveBitmapToScreenshots(context, bmp, entry.appLabel)
            if (uri != null) {
                savedScreenshot = SavedScreenshotInfo(uri, bmp, entry.appLabel)
            } else {
                Toast.makeText(context, "Failed to save screenshot", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val scrimColor by animateColorAsState(
        targetValue = if (isSelectMode) Color(0xFF0A0A0C) else Color(0xFA1E1C16),
        animationSpec = tween(durationMillis = 180),
        label = "recents_translucent_scrim"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scrimColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (activeMenuTaskId != null) {
                        activeMenuTaskId = null
                        activeMenuType = null
                    } else if (selectedGrab != null) {
                        selectedGrab = null
                    } else if (!isSelectMode) {
                        onBackgroundTap()
                    }
                }
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Pixel Select Mode Top Banner
        AnimatedVisibility(
            visible = isSelectMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp, start = 20.dp, end = 20.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xF01E2631),
                border = BorderStroke(1.dp, Color(0x66A8C7FA)),
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFA8C7FA))
                    )
                    Text(
                        text = "Tap text or images to grab",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color(0xFFD3E3FD),
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        onClick = { exitSelectMode() },
                        shape = CircleShape,
                        color = Color(0xFFA8C7FA)
                    ) {
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF062E6F),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        when {
            isLoading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            !rootAvailable -> {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xCC1E1F22),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Root Access Required",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "Grant root permission (su) to Aether Launcher to read live Recents tasks and snapshots.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                }
            }
            tasks.isEmpty() -> {
                Text(
                    text = "No recent apps",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            else -> {
                val horizontalPadding = ((configuration.screenWidthDp.dp - cardWidth) / 2f).coerceAtLeast(16.dp)
                val centeredTask = tasks.getOrNull(settledPage)

                HorizontalPager(
                    state = pagerState,
                    reverseLayout = true,
                    userScrollEnabled = !isSelectMode,
                    beyondViewportPageCount = 3,
                    flingBehavior = flingBehavior,
                    pageSize = PageSize.Fixed(cardWidth),
                    contentPadding = PaddingValues(horizontal = horizontalPadding),
                    pageSpacing = pageSpacingDp,
                    key = { idx -> tasks.getOrNull(idx)?.taskId ?: idx },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                ) { page ->
                    val entry = tasks.getOrNull(page) ?: return@HorizontalPager
                    val isCentered = page == settledPage
                    val isHeroEntryCard = page == initialIdx
                    val isLocked = entry.packageName in lockedPackages
                    val cacheKey = entry.taskId to entry.packageName

                    // Decode preview & app icon off the main thread once and cache by (taskId, packageName)
                    LaunchedEffect(entry.taskId, entry.packageName, page == 0, snapshotSyncEpoch) {
                        if (appIconCache[entry.packageName] == null || dominantColorCache[entry.packageName] == null) {
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    val drawable = context.packageManager.getApplicationIcon(entry.packageName)
                                    val iconImg = drawable.toBitmap(96, 96).asImageBitmap()
                                    val domColor = Color(extractDominantColor(drawable))
                                    withContext(Dispatchers.Main) {
                                        appIconCache[entry.packageName] = iconImg
                                        dominantColorCache[entry.packageName] = domColor
                                    }
                                }
                            }
                        }

                        val isFgZero = page == 0
                        val liveMem = if (isFgZero) RecentsSessionCache.getLiveSnapshot(entry.packageName) else null
                        val existing = previewCache[cacheKey]
                        if (existing == null ||
                            existing.bitmap.isRecycled ||
                            (liveMem != null && existing.bitmap !== liveMem.bitmap) ||
                            snapshotSyncEpoch > 0
                        ) {
                            val decoded = PrivilegedRecentsManager.loadCardPreview(
                                context = context,
                                entry = entry,
                                isForegroundIndexZero = isFgZero,
                                targetWidthPx = targetPreviewWidthPx
                            )
                            if (decoded != null && !decoded.bitmap.isRecycled) {
                                previewCache[cacheKey] = decoded
                            }
                        }
                    }

                    // Pure transform lambda read ONLY inside layout{} & graphicsLayer{} -> 0 recompositions/frame
                    val transformProvider = remember(page, layoutStyle, pagerState, cardWidthPx, pagePitchPx) {
                        {
                            val pageOffset = (page - pagerState.currentPage) - pagerState.currentPageOffsetFraction
                            if (layoutStyle == RecentsLayoutStyle.IOS_STACK) {
                                computeLeftCascadeDeckTransform(pageOffset, cardWidthPx, pagePitchPx)
                            } else {
                                val clamped = pageOffset.coerceIn(-1f, 1f)
                                val absOff = abs(clamped)
                                DeckCardTransform(
                                    translationXPx = 0f,
                                    scale = 1f - (absOff * 0.09f),
                                    alpha = 1f - (absOff * 0.32f),
                                    dimScrimAlpha = 0f,
                                    headerControlsAlpha = (1f - abs(pageOffset) * 2.4f).coerceIn(0f, 1f),
                                    zIndex = 10f - absOff
                                )
                            }
                        }
                    }

                    val preview = previewCache[cacheKey]
                    val appIconBmp = appIconCache[entry.packageName]
                    val dominantColor = dominantColorCache[entry.packageName] ?: Color(0xFF1B2432)

                    RecentTaskCardItem(
                        entry = entry,
                        staticZIndex = (tasks.size - page).toFloat(),
                        isLocked = isLocked,
                        preview = preview,
                        appIconBmp = appIconBmp,
                        dominantColor = dominantColor,
                        cardWidth = cardWidth,
                        cardHeight = cardHeight,
                        screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() },
                        transformProvider = transformProvider,
                        entryProgressProvider = { entryProgress.value },
                        isHeroEntryCard = isHeroEntryCard,
                        isCentered = isCentered,
                        isSelectModeGlobal = isSelectMode,
                        isSelectModeOnCard = isSelectMode && isCentered,
                        selectResult = if (isSelectMode && isCentered) selectResult else null,
                        showFlash = flashTaskId == entry.taskId,
                        isLockMenuOpen = activeMenuTaskId == entry.taskId && activeMenuType == "lock",
                        isMoreMenuOpen = activeMenuTaskId == entry.taskId && activeMenuType == "more",
                        onOpenLockMenu = {
                            LauncherHaptics.playClick(context)
                            if (activeMenuTaskId == entry.taskId && activeMenuType == "lock") {
                                activeMenuTaskId = null; activeMenuType = null
                            } else {
                                activeMenuTaskId = entry.taskId; activeMenuType = "lock"
                            }
                        },
                        onOpenMoreMenu = {
                            LauncherHaptics.playClick(context)
                            if (activeMenuTaskId == entry.taskId && activeMenuType == "more") {
                                activeMenuTaskId = null; activeMenuType = null
                            } else {
                                activeMenuTaskId = entry.taskId; activeMenuType = "more"
                            }
                        },
                        onDismissMenus = { activeMenuTaskId = null; activeMenuType = null },
                        onSelect = { onSelectTask(entry) },
                        onLongPressCard = {
                            if (isCentered && !isSelectMode) {
                                LauncherHaptics.playLongPress(context)
                                enterSelectMode(entry)
                            }
                        },
                        onOpenAppInfo = {
                            LauncherHaptics.playClick(context)
                            onBackgroundTap()
                            PrivilegedRecentsManager.openAppInfo(context, entry.packageName)
                        },
                        onToggleLockInRecents = {
                            activeMenuTaskId = null; activeMenuType = null
                            onToggleLockInRecents(entry)
                        },
                        onPinToScreen = {
                            activeMenuTaskId = null; activeMenuType = null
                            onPinToScreen(entry)
                        },
                        onOpenInSplitScreen = {
                            activeMenuTaskId = null; activeMenuType = null
                            onOpenInSplitScreen(entry)
                        },
                        onOpenInPopupView = {
                            activeMenuTaskId = null; activeMenuType = null
                            onOpenInPopupView(entry)
                        },
                        onDismiss = {
                            previewCache.remove(cacheKey)
                            onDismissTask(entry)
                        },
                        onGrabText = { text ->
                            LauncherHaptics.playTick(context)
                            selectedGrab = SelectedGrabItem.TextGrab(text)
                        },
                        onGrabImage = { bmp ->
                            LauncherHaptics.playTick(context)
                            selectedGrab = SelectedGrabItem.ImageGrab(bmp)
                        }
                    )
                }

                // Bottom Action Dock: Screenshot & Select glass pills (hidden when selection popover is visible)
                if (centeredTask != null && selectedGrab == null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 36.dp, start = 28.dp, end = 28.dp)
                            .widthIn(max = 320.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            onClick = { captureCurrentScreenshot(centeredTask) },
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.20f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Screenshot,
                                    contentDescription = "Screenshot",
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = "Screenshot",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                    color = Color.White
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                LauncherHaptics.playClick(context)
                                if (isSelectMode) exitSelectMode() else enterSelectMode(centeredTask)
                            },
                            shape = CircleShape,
                            color = if (isSelectMode) Color(0x38A8C7FA) else Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(
                                0.9.dp,
                                if (isSelectMode) Color(0xFFA8C7FA) else Color.White.copy(alpha = 0.20f)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Select",
                                    tint = if (isSelectMode) Color(0xFFA8C7FA) else Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = "Select",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                    color = if (isSelectMode) Color(0xFFA8C7FA) else Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Bottom-Left Screenshot Captured Thumbnail Card
        AnimatedVisibility(
            visible = savedScreenshot != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 96.dp)
        ) {
            val info = savedScreenshot
            if (info != null) {
                Surface(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(info.uri, "image/*")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xF01E1F22),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    shadowElevation = 12.dp
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!info.thumbnail.isRecycled) {
                            Image(
                                bitmap = info.thumbnail.asImageBitmap(),
                                contentDescription = "Saved screenshot",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp, 58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Saved",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF82E0AA)
                            )
                            Surface(
                                onClick = {
                                    runCatching {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            putExtra(Intent.EXTRA_STREAM, info.uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(share, "Share screenshot")
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                },
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = "Share",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Bottom Contextual Selection Popover
        AnimatedVisibility(
            visible = selectedGrab != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp, start = 20.dp, end = 20.dp)
        ) {
            val grab = selectedGrab
            if (grab != null) {
                SelectionActionPopover(
                    grab = grab,
                    onDismiss = { selectedGrab = null }
                )
            }
        }
    }
}

@Composable
private fun SelectionActionPopover(
    grab: SelectedGrabItem,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xF21E1F22),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
        shadowElevation = 16.dp,
        modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (grab) {
                is SelectedGrabItem.TextGrab -> {
                    Text(
                        text = grab.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PopoverChip(label = "Copy", modifier = Modifier.weight(1f)) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Copied text", grab.text))
                            Toast.makeText(context, "Text copied to clipboard", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }
                        PopoverChip(label = "Share", modifier = Modifier.weight(1f)) {
                            runCatching {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, grab.text)
                                }
                                context.startActivity(
                                    Intent.createChooser(send, "Share text")
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                            onDismiss()
                        }
                        PopoverChip(label = "Search", modifier = Modifier.weight(1f)) {
                            try {
                                val search = Intent(Intent.ACTION_WEB_SEARCH).apply {
                                    putExtra("query", grab.text)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(search)
                            } catch (_: Throwable) {
                                runCatching {
                                    val url = "https://www.google.com/search?q=${Uri.encode(grab.text)}"
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                            onDismiss()
                        }
                    }
                }
                is SelectedGrabItem.ImageGrab -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!grab.bitmap.isRecycled) {
                            Image(
                                bitmap = grab.bitmap.asImageBitmap(),
                                contentDescription = "Cropped region",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }
                        Text(
                            text = "Image selection ready",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PopoverChip(label = "Copy Img", modifier = Modifier.weight(1f)) {
                            val uri = saveGrabImageForProvider(context, grab.bitmap)
                            if (uri != null) {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newUri(context.contentResolver, "Image", uri))
                                Toast.makeText(context, "Image copied to clipboard", Toast.LENGTH_SHORT).show()
                            }
                            onDismiss()
                        }
                        PopoverChip(label = "Share", modifier = Modifier.weight(1f)) {
                            val uri = saveGrabImageForProvider(context, grab.bitmap)
                            if (uri != null) {
                                runCatching {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(share, "Share image")
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                            onDismiss()
                        }
                        PopoverChip(label = "Lens", modifier = Modifier.weight(1f)) {
                            val uri = saveGrabImageForProvider(context, grab.bitmap)
                            if (uri != null) {
                                val lensIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    setPackage("com.google.android.googlequicksearchbox")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                try {
                                    context.startActivity(lensIntent)
                                } catch (_: Throwable) {
                                    runCatching {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(share, "Search image")
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                            }
                            onDismiss()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PopoverChip(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RecentTaskCardItem(
    entry: RecentTaskEntry,
    staticZIndex: Float,
    isLocked: Boolean,
    preview: CachedTaskPreview?,
    appIconBmp: ImageBitmap?,
    dominantColor: Color,
    cardWidth: androidx.compose.ui.unit.Dp,
    cardHeight: androidx.compose.ui.unit.Dp,
    screenHeightPx: Float,
    transformProvider: () -> DeckCardTransform,
    entryProgressProvider: () -> Float,
    isHeroEntryCard: Boolean,
    isCentered: Boolean,
    isSelectModeGlobal: Boolean,
    isSelectModeOnCard: Boolean,
    selectResult: RecentsSelectResult?,
    showFlash: Boolean,
    isLockMenuOpen: Boolean,
    isMoreMenuOpen: Boolean,
    onOpenLockMenu: () -> Unit,
    onOpenMoreMenu: () -> Unit,
    onDismissMenus: () -> Unit,
    onSelect: () -> Unit,
    onLongPressCard: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onToggleLockInRecents: () -> Unit,
    onPinToScreen: () -> Unit,
    onOpenInSplitScreen: () -> Unit,
    onOpenInPopupView: () -> Unit,
    onDismiss: () -> Unit,
    onGrabText: (String) -> Unit,
    onGrabImage: (Bitmap) -> Unit
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 120.dp.toPx() }
    val dismissVelocityPx = with(density) { 900.dp.toPx() }
    val dragOffsetY = remember(entry.taskId) { Animatable(0f) }
    val tapScale = remember(entry.taskId) { Animatable(1f) }
    val velocityTracker = remember(entry.taskId) { VelocityTracker() }
    val scope = rememberCoroutineScope()
    var cardSizePx by remember { mutableStateOf(IntSize.Zero) }
    var manualDragStart by remember { mutableStateOf<Offset?>(null) }
    var manualDragCurrent by remember { mutableStateOf<Offset?>(null) }

    val flashAlpha by animateFloatAsState(
        targetValue = if (showFlash) 0.92f else 0f,
        animationSpec = tween(durationMillis = if (showFlash) 90 else 330),
        label = "card_flash"
    )

    val entryCornerDp = if (isHeroEntryCard) (26f * entryProgressProvider()).dp else 26.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(cardWidth)
            .zIndex(staticZIndex)
            // Select Mode Focus Blur on background cards (API 31+)
            .then(
                if (isSelectModeGlobal && !isCentered && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Modifier.blur(20.dp)
                } else {
                    Modifier
                }
            )
            // Pointer input placed BEFORE graphicsLayer so coordinate space never shifts during translationY
            .then(
                if (!isSelectModeGlobal && isCentered) {
                    Modifier.pointerInput(entry.taskId, isLocked) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                velocityTracker.resetTracking()
                            },
                            onDragEnd = {
                                val velocityY = velocityTracker.calculateVelocity().y
                                scope.launch {
                                    if (!isLocked && (dragOffsetY.value <= -dismissThresholdPx || velocityY <= -dismissVelocityPx)) {
                                        dragOffsetY.animateTo(
                                            targetValue = -screenHeightPx,
                                            animationSpec = tween(durationMillis = 185, easing = FastOutLinearInEasing)
                                        )
                                        onDismiss()
                                    } else {
                                        if (isLocked && dragOffsetY.value < -36f) {
                                            view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                                        }
                                        dragOffsetY.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    dragOffsetY.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val factor = if (isLocked) 0.25f else 1f
                                val next = (dragOffsetY.value + dragAmount * factor).coerceAtMost(24f)
                                scope.launch { dragOffsetY.snapTo(next) }
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
            // Pure GPU graphics-layer transforms (translationX, translationY, scale, alpha)
            .graphicsLayer {
                val t = transformProvider()
                val p = entryProgressProvider().coerceIn(0f, 1f)
                val heroScale = if (isHeroEntryCard) (1.28f - 0.28f * p) else 1f
                val entryAlpha = if (isHeroEntryCard) 1f else p
                val dragFraction = ((-dragOffsetY.value) / (dismissThresholdPx * 1.6f)).coerceIn(0f, 1f)
                val finalScale = t.scale * heroScale * tapScale.value * (1f - dragFraction * 0.08f)
                val baseAlpha = if (isSelectModeGlobal && !isCentered) 0.18f else t.alpha * entryAlpha

                translationX = t.translationXPx
                translationY = dragOffsetY.value
                scaleX = finalScale
                scaleY = finalScale
                alpha = (baseAlpha * (1f - dragFraction * 0.65f)).coerceIn(0f, 1f)
            }
    ) {
        // Card Header Row: Top-Left Icon + Name (App Info), Top-Right Lock + Three-Dots (⋮)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenAppInfo)
                    .padding(vertical = 2.dp, horizontal = 2.dp)
            ) {
                if (appIconBmp != null) {
                    Image(
                        bitmap = appIconBmp,
                        contentDescription = entry.appLabel,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(9.dp))
                    )
                }
                Text(
                    text = entry.appLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        alpha = transformProvider().headerControlsAlpha * entryProgressProvider()
                    }
                )
            }

            // Right header controls fade out smoothly on background stacked cards
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer {
                    alpha = transformProvider().headerControlsAlpha * entryProgressProvider()
                }
            ) {
                // Lock Button + Anchored Dropdown
                Box {
                    Surface(
                        onClick = onOpenLockMenu,
                        enabled = isCentered && !isSelectModeGlobal,
                        shape = CircleShape,
                        color = if (isLocked) Color(0x40FCD34D) else Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(
                            0.8.dp,
                            if (isLocked) Color(0x99FCD34D) else Color.White.copy(alpha = 0.15f)
                        ),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                contentDescription = "Pin options",
                                tint = if (isLocked) Color(0xFFFCD34D) else Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = isLockMenuOpen,
                        onDismissRequest = onDismissMenus,
                        containerColor = Color(0xF21E1F22),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.15f))
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (isLocked) "Unpin from Recents" else "Pin in Recents (Keep Open)",
                                    color = Color.White,
                                    fontSize = 13.5.sp
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = Color(0xFFFCD34D)
                                )
                            },
                            onClick = onToggleLockInRecents
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Pin to Screen (Screen Pinning)",
                                    color = Color.White,
                                    fontSize = 13.5.sp
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.PushPin,
                                    contentDescription = null,
                                    tint = Color(0xFFA8C7FA)
                                )
                            },
                            onClick = onPinToScreen
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Three-Dots (⋮) Overflow Menu Button + Anchored Dropdown
                Box {
                    Surface(
                        onClick = onOpenMoreMenu,
                        enabled = isCentered && !isSelectModeGlobal,
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.15f)),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "More options",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = isMoreMenuOpen,
                        onDismissRequest = onDismissMenus,
                        containerColor = Color(0xF21E1F22),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.15f))
                    ) {
                        DropdownMenuItem(
                            text = { Text("Open in split screen view", color = Color.White, fontSize = 13.5.sp) },
                            leadingIcon = { Icon(Icons.Outlined.Splitscreen, contentDescription = null, tint = Color(0xFFA8C7FA)) },
                            onClick = onOpenInSplitScreen
                        )
                        DropdownMenuItem(
                            text = { Text("Open in pop-up view", color = Color.White, fontSize = 13.5.sp) },
                            leadingIcon = { Icon(Icons.Outlined.PictureInPictureAlt, contentDescription = null, tint = Color(0xFF82E0AA)) },
                            onClick = onOpenInPopupView
                        )
                        DropdownMenuItem(
                            text = { Text("App info", color = Color.White, fontSize = 13.5.sp) },
                            leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null, tint = Color.White.copy(alpha = 0.85f)) },
                            onClick = {
                                onDismissMenus()
                                onOpenAppInfo()
                            }
                        )
                    }
                }
            }
        }

        // Snapshot preview card (or dominant-color fallback card)
        Surface(
            shape = RoundedCornerShape(entryCornerDp),
            color = dominantColor,
            border = BorderStroke(
                if (isSelectModeOnCard) 2.dp else 1.dp,
                if (isSelectModeOnCard) Color(0xFFA8C7FA) else Color.White.copy(alpha = 0.15f)
            ),
            shadowElevation = 14.dp,
            modifier = Modifier
                .width(cardWidth)
                .height(cardHeight)
                .onSizeChanged { cardSizePx = it }
                .then(
                    if (!isSelectModeGlobal) {
                        Modifier.combinedClickable(
                            onClick = {
                                scope.launch {
                                    tapScale.animateTo(1.12f, tween(durationMillis = 110))
                                    onSelect()
                                }
                            },
                            onLongClick = onLongPressCard
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val bmp = preview?.bitmap
                val imgBmp = preview?.imageBitmap
                if (bmp != null && imgBmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = imgBmp,
                        contentDescription = entry.appLabel,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        dominantColor.copy(alpha = 0.95f),
                                        Color(0xFF0E131A)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (appIconBmp != null) {
                                Image(
                                    bitmap = appIconBmp,
                                    contentDescription = entry.appLabel,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                )
                            }
                            Text(
                                text = entry.appLabel,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Select Mode Interactive Overlay (ML Kit regions + Drag-to-Crop fallback)
                if (isSelectModeOnCard && bmp != null && !bmp.isRecycled && cardSizePx.width > 0 && cardSizePx.height > 0) {
                    val srcW = (selectResult?.sourceWidth ?: bmp.width).toFloat().coerceAtLeast(1f)
                    val srcH = (selectResult?.sourceHeight ?: bmp.height).toFloat().coerceAtLeast(1f)
                    val dstW = cardSizePx.width.toFloat()
                    val dstH = cardSizePx.height.toFloat()
                    val cropScale = max(dstW / srcW, dstH / srcH)
                    val offsetX = (dstW - srcW * cropScale) / 2f
                    val offsetYCrop = (dstH - srcH * cropScale) / 2f

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(selectResult, cardSizePx) {
                                detectTapGestures { tap ->
                                    val bx = ((tap.x - offsetX) / cropScale).roundToInt()
                                    val by = ((tap.y - offsetYCrop) / cropScale).roundToInt()
                                    val hitText = selectResult?.textRegions?.firstOrNull { it.bounds.contains(bx, by) }
                                    if (hitText != null) {
                                        onGrabText(hitText.text)
                                        return@detectTapGestures
                                    }
                                    val hitImg = selectResult?.imageRegions?.firstOrNull { it.bounds.contains(bx, by) }
                                    if (hitImg != null) {
                                        onGrabImage(hitImg.croppedBitmap)
                                    }
                                }
                            }
                            .pointerInput(bmp, cardSizePx) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        manualDragStart = start
                                        manualDragCurrent = start
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        manualDragCurrent = change.position
                                    },
                                    onDragEnd = {
                                        val s = manualDragStart
                                        val e = manualDragCurrent
                                        manualDragStart = null
                                        manualDragCurrent = null
                                        if (s != null && e != null) {
                                            val left = ((min(s.x, e.x) - offsetX) / cropScale).roundToInt()
                                            val top = ((min(s.y, e.y) - offsetYCrop) / cropScale).roundToInt()
                                            val right = ((max(s.x, e.x) - offsetX) / cropScale).roundToInt()
                                            val bottom = ((max(s.y, e.y) - offsetYCrop) / cropScale).roundToInt()
                                            val cropped = RecentsSelectAnalyzer.cropManualRegion(
                                                bmp,
                                                AndroidRect(left, top, right, bottom)
                                            )
                                            if (cropped != null) {
                                                onGrabImage(cropped)
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        manualDragStart = null
                                        manualDragCurrent = null
                                    }
                                )
                            }
                    ) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        selectResult?.textRegions?.forEach { region ->
                            val l = region.bounds.left * cropScale + offsetX
                            val t = region.bounds.top * cropScale + offsetYCrop
                            val w = region.bounds.width() * cropScale
                            val h = region.bounds.height() * cropScale
                            drawRoundRect(
                                color = Color(0x26A8C7FA),
                                topLeft = Offset(l, t),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                            drawRoundRect(
                                color = Color(0xFFA8C7FA),
                                topLeft = Offset(l, t),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(6f, 6f),
                                style = Stroke(width = 2.5f, pathEffect = dash)
                            )
                        }
                        selectResult?.imageRegions?.forEach { region ->
                            val l = region.bounds.left * cropScale + offsetX
                            val t = region.bounds.top * cropScale + offsetYCrop
                            val w = region.bounds.width() * cropScale
                            val h = region.bounds.height() * cropScale
                            drawRoundRect(
                                color = Color(0xFF82E0AA),
                                topLeft = Offset(l, t),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(10f, 10f),
                                style = Stroke(width = 3f, pathEffect = dash)
                            )
                        }
                        val ds = manualDragStart
                        val dc = manualDragCurrent
                        if (ds != null && dc != null) {
                            val l = min(ds.x, dc.x)
                            val t = min(ds.y, dc.y)
                            val w = abs(dc.x - ds.x)
                            val h = abs(dc.y - ds.y)
                            drawRoundRect(
                                color = Color(0x3382E0AA),
                                topLeft = Offset(l, t),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                            drawRoundRect(
                                color = Color(0xFF82E0AA),
                                topLeft = Offset(l, t),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(10f, 10f),
                                style = Stroke(width = 3.5f)
                            )
                        }
                    }
                }

                // Depth dim scrim for stacked background cards (graphicsLayer avoids recomposition)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = transformProvider().dimScrimAlpha }
                        .background(Color.Black)
                )

                // Screenshot Flash Overlay strictly inside card bounds
                if (flashAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = flashAlpha))
                    )
                }
            }
        }
    }
}

private fun extractDominantColor(drawable: Drawable?): Int {
    if (drawable == null) return 0xFF1B2432.toInt()
    return try {
        val bmp = if (drawable is BitmapDrawable && drawable.bitmap != null) {
            drawable.bitmap
        } else {
            val b = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            drawable.setBounds(0, 0, 24, 24)
            drawable.draw(c)
            b
        }
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0
        val w = bmp.width.coerceAtLeast(1)
        val h = bmp.height.coerceAtLeast(1)
        val stepX = (w / 6).coerceAtLeast(1)
        val stepY = (h / 6).coerceAtLeast(1)
        var x = 0
        while (x < w) {
            var y = 0
            while (y < h) {
                val px = bmp.getPixel(x, y)
                val a = (px ushr 24) and 0xFF
                if (a > 128) {
                    rSum += (px ushr 16) and 0xFF
                    gSum += (px ushr 8) and 0xFF
                    bSum += px and 0xFF
                    count++
                }
                y += stepY
            }
            x += stepX
        }
        if (drawable !is BitmapDrawable && !bmp.isRecycled) bmp.recycle()
        if (count == 0) 0xFF1B2432.toInt()
        else {
            val r = ((rSum / count) * 0.65f).toInt().coerceIn(18, 180)
            val g = ((gSum / count) * 0.65f).toInt().coerceIn(18, 180)
            val b = ((bSum / count) * 0.65f).toInt().coerceIn(22, 190)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    } catch (_: Throwable) {
        0xFF1B2432.toInt()
    }
}

internal suspend fun saveBitmapToScreenshots(
    context: Context,
    bitmap: Bitmap,
    appName: String
): Uri? = withContext(Dispatchers.IO) {
    try {
        val safeName = appName.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24)
        val fileName = "Aether_${safeName}_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Screenshots")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
        resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        uri
    } catch (_: Throwable) {
        null
    }
}

private fun saveGrabImageForProvider(context: Context, bitmap: Bitmap): Uri? {
    return try {
        val dir = File(context.cacheDir, "recents_grabs").apply { mkdirs() }
        val file = File(dir, "grab_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (_: Throwable) {
        null
    }
}
