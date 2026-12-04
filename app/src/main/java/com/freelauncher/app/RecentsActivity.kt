package com.freelauncher.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.graphics.Rect as AndroidRect
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.zIndex
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.lifecycleScope
import com.freelauncher.app.data.service.DisplayAspectMetrics
import com.freelauncher.app.data.service.LiveSnapshotCache
import com.freelauncher.app.data.service.PrivilegedRecentsManager
import com.freelauncher.app.data.service.RecentTaskEntry
import com.freelauncher.app.data.service.RecentsLayoutStyle
import com.freelauncher.app.data.service.RecentsSelectAnalyzer
import com.freelauncher.app.data.service.RecentsSelectResult
import com.freelauncher.app.data.service.computeIosDeckTransform
import com.freelauncher.app.ui.theme.FreeLauncherTheme
import com.freelauncher.app.ui.theme.LauncherFont
import com.freelauncher.app.ui.theme.LauncherThemeMode
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.util.LiveBlurEngine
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
 * Standalone root-powered Recents overview Activity (`com.aether.launcher.ACTION_OPEN_RECENTS`).
 * Matches the Aether Recents design with live snapshots, Screenshot, Select (ML Kit text/image),
 * Dual Pinning, Split Screen / Pop-up View menu, and App Info shortcuts.
 */
class RecentsActivity : ComponentActivity() {

    companion object {
        const val ACTION_OPEN_RECENTS = "com.aether.launcher.ACTION_OPEN_RECENTS"
        const val EXTRA_FROM_INSIDE_APP = "from_inside_app"
    }

    private var loadedTasksState = mutableStateOf<List<RecentTaskEntry>>(emptyList())
    private var isLoadingState = mutableStateOf(true)
    private var rootAvailableState = mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.setFormat(PixelFormat.TRANSLUCENT)
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        LiveBlurEngine.applyWindowLiveBlur(window, 110)

        val focusPrevious = intent?.getBooleanExtra(EXTRA_FROM_INSIDE_APP, false) == true
        pruneOldGrabCache()
        loadRecents()

        val layoutStyleId = getSharedPreferences("aether_boot_snapshot", Context.MODE_PRIVATE)
            .getString("recents_layout_style", RecentsLayoutStyle.IOS_STACK.id)
        val layoutStyle = RecentsLayoutStyle.fromId(layoutStyleId)

        setContent {
            FreeLauncherTheme(
                themeMode = LauncherThemeMode.OLED_BLACK,
                launcherFont = LauncherFont.MINIMAL_SANS
            ) {
                RecentsOverviewScreen(
                    tasks = loadedTasksState.value,
                    isLoading = isLoadingState.value,
                    rootAvailable = rootAvailableState.value,
                    layoutStyle = layoutStyle,
                    focusPrevious = focusPrevious,
                    onBackgroundTap = { returnToHome() },
                    onSelectTask = { task ->
                        LauncherHaptics.playClick(this@RecentsActivity)
                        lifecycleScope.launch {
                            PrivilegedRecentsManager.switchToTask(this@RecentsActivity, task)
                            finish()
                        }
                    },
                    onToggleLockInRecents = { task ->
                        LauncherHaptics.playTick(this@RecentsActivity)
                        val updatedSet = PrivilegedRecentsManager.setPackageLocked(
                            this@RecentsActivity,
                            task.packageName,
                            !task.isLocked
                        )
                        loadedTasksState.value = loadedTasksState.value.map {
                            it.copy(isLocked = it.packageName in updatedSet)
                        }
                    },
                    onPinToScreen = { task ->
                        LauncherHaptics.playClick(this@RecentsActivity)
                        finish()
                        lifecycleScope.launch {
                            val ok = PrivilegedRecentsManager.pinAppToScreen(
                                this@RecentsActivity,
                                task.taskId,
                                task.packageName,
                                task.componentName
                            )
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
                        lifecycleScope.launch {
                            val ok = PrivilegedRecentsManager.openInSplitScreen(
                                applicationContext,
                                task.taskId,
                                task.packageName,
                                task.componentName
                            )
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
                        lifecycleScope.launch {
                            val ok = PrivilegedRecentsManager.openInPopupView(
                                applicationContext,
                                task.packageName,
                                task.componentName
                            )
                            if (!ok) {
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(applicationContext, "App doesn't support pop-up view", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    onDismissTask = { task ->
                        LauncherHaptics.playClick(this@RecentsActivity)
                        val current = loadedTasksState.value
                        loadedTasksState.value = current.filterNot { it.taskId == task.taskId }
                        lifecycleScope.launch {
                            PrivilegedRecentsManager.dismissTask(task.taskId, task.packageName)
                            try {
                                val cachedBmp = LiveSnapshotCache.lastForegroundBitmap
                                task.snapshot?.let { if (it !== cachedBmp && !it.isRecycled) it.recycle() }
                            } catch (_: Throwable) {}
                            if (loadedTasksState.value.isEmpty()) {
                                returnToHome()
                            }
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        loadRecents()
    }

    override fun onStop() {
        super.onStop()
        val old = loadedTasksState.value
        loadedTasksState.value = emptyList()
        PrivilegedRecentsManager.releaseBitmaps(old)
        LiveSnapshotCache.clear()
    }

    override fun onDestroy() {
        val old = loadedTasksState.value
        loadedTasksState.value = emptyList()
        PrivilegedRecentsManager.releaseBitmaps(old)
        LiveSnapshotCache.clear()
        super.onDestroy()
    }

    private fun loadRecents() {
        isLoadingState.value = true
        lifecycleScope.launch {
            val dm = resources.displayMetrics
            val targetW = (dm.widthPixels * 0.68f).toInt().coerceIn(480, 760)
            val hasRoot = PrivilegedRecentsManager.testRootAccess()
            rootAvailableState.value = hasRoot
            if (hasRoot) {
                val list = PrivilegedRecentsManager.fetchRecentTasks(
                    context = this@RecentsActivity,
                    maxTasks = 18,
                    targetWidthPx = targetW
                )
                val old = loadedTasksState.value
                loadedTasksState.value = list
                PrivilegedRecentsManager.releaseBitmaps(old)
            } else {
                loadedTasksState.value = emptyList()
            }
            isLoadingState.value = false
        }
    }

    private fun pruneOldGrabCache() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val dir = File(cacheDir, "recents_grabs")
                if (dir.exists()) {
                    val cutoff = System.currentTimeMillis() - 10 * 60_000L
                    dir.listFiles()?.forEach { f ->
                        if (f.lastModified() < cutoff) f.delete()
                    }
                }
            } catch (_: Throwable) {}
        }
    }

    private fun returnToHome() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
            )
        } catch (_: Throwable) {}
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
private fun RecentsOverviewScreen(
    tasks: List<RecentTaskEntry>,
    isLoading: Boolean,
    rootAvailable: Boolean,
    layoutStyle: RecentsLayoutStyle,
    focusPrevious: Boolean,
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
    val scope = rememberCoroutineScope()

    val (cardWidth, cardHeight) = remember(configuration.screenWidthDp, configuration.screenHeightDp) {
        DisplayAspectMetrics.computeCardSize(
            context = context,
            maxWidth = (configuration.screenWidthDp * 0.72f).dp,
            maxHeight = configuration.screenHeightDp.dp,
            heightFraction = 0.56f
        )
    }
    val initialIdx = if (focusPrevious && tasks.size > 1) 1 else 0
    val pagerState = rememberPagerState(initialPage = initialIdx, pageCount = { tasks.size.coerceAtLeast(1) })
    val verticalPagerState = rememberPagerState(initialPage = initialIdx, pageCount = { tasks.size.coerceAtLeast(1) })

    var activeMenuTaskId by remember { mutableStateOf<Int?>(null) }
    var activeMenuType by remember { mutableStateOf<String?>(null) }

    var isSelectMode by remember { mutableStateOf(false) }
    var selectResult by remember { mutableStateOf<RecentsSelectResult?>(null) }
    var selectedGrab by remember { mutableStateOf<SelectedGrabItem?>(null) }
    var selectAnalysisJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    var flashTaskId by remember { mutableStateOf<Int?>(null) }
    var savedScreenshot by remember { mutableStateOf<SavedScreenshotInfo?>(null) }

    val activePage = if (layoutStyle == RecentsLayoutStyle.VERTICAL_STACK) verticalPagerState.currentPage else pagerState.currentPage

    LaunchedEffect(activePage, tasks.size) {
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
        val bmp = entry.snapshot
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

    fun captureCurrentScreenshot(entry: RecentTaskEntry) {
        val bmp = entry.snapshot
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
            val uri = saveBitmapToScreenshots(context, bmp, entry.label)
            if (uri != null) {
                savedScreenshot = SavedScreenshotInfo(uri, bmp, entry.label)
            } else {
                Toast.makeText(context, "Failed to save screenshot", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xD8262318),
                        Color(0xE0171611),
                        Color(0xEB0D0D0B)
                    )
                )
            )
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
                val centeredTask = tasks.getOrNull(activePage)

                when (layoutStyle) {
                    RecentsLayoutStyle.GRID -> {
                        val (gridCardW, gridCardH) = remember(configuration.screenWidthDp, configuration.screenHeightDp) {
                            DisplayAspectMetrics.computeCardSize(
                                context = context,
                                maxWidth = ((configuration.screenWidthDp - 48) / 2f).dp,
                                maxHeight = configuration.screenHeightDp.dp,
                                heightFraction = 0.34f
                            )
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 100.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(items = tasks, key = { it.taskId }) { entry ->
                                RecentTaskCardItem(
                                    entry = entry,
                                    cardWidth = gridCardW,
                                    cardHeight = gridCardH,
                                    scale = 1f,
                                    cardAlpha = 1f,
                                    dimScrimAlpha = 0f,
                                    isSelectMode = isSelectMode && centeredTask?.taskId == entry.taskId,
                                    selectResult = if (isSelectMode && centeredTask?.taskId == entry.taskId) selectResult else null,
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
                                        if (!isSelectMode) {
                                            LauncherHaptics.playLongPress(context)
                                            enterSelectMode(entry)
                                        }
                                    },
                                    onOpenAppInfo = {
                                        LauncherHaptics.playClick(context)
                                        PrivilegedRecentsManager.openAppInfo(context, entry.packageName)
                                    },
                                    onToggleLockInRecents = { activeMenuTaskId = null; activeMenuType = null; onToggleLockInRecents(entry) },
                                    onPinToScreen = { activeMenuTaskId = null; activeMenuType = null; onPinToScreen(entry) },
                                    onOpenInSplitScreen = { activeMenuTaskId = null; activeMenuType = null; onOpenInSplitScreen(entry) },
                                    onOpenInPopupView = { activeMenuTaskId = null; activeMenuType = null; onOpenInPopupView(entry) },
                                    onDismiss = { onDismissTask(entry) },
                                    onGrabText = { text -> LauncherHaptics.playTick(context); selectedGrab = SelectedGrabItem.TextGrab(text) },
                                    onGrabImage = { bmp -> LauncherHaptics.playTick(context); selectedGrab = SelectedGrabItem.ImageGrab(bmp) }
                                )
                            }
                        }
                    }

                    RecentsLayoutStyle.VERTICAL_STACK -> {
                        val verticalPadding = ((configuration.screenHeightDp.dp - cardHeight) / 2f).coerceAtLeast(36.dp)
                        VerticalPager(
                            state = verticalPagerState,
                            userScrollEnabled = !isSelectMode,
                            pageSize = PageSize.Fixed(cardHeight + 48.dp),
                            contentPadding = PaddingValues(vertical = verticalPadding),
                            pageSpacing = (-36).dp,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val entry = tasks.getOrNull(page) ?: return@VerticalPager
                            val pageOffset = ((verticalPagerState.currentPage - page) + verticalPagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
                            val targetScale = 1f - (abs(pageOffset) * 0.08f)
                            val targetAlpha = 1f - (abs(pageOffset) * 0.25f)
                            val isCentered = page == verticalPagerState.currentPage

                            Box(modifier = Modifier.fillMaxWidth().zIndex(if (isCentered) 10f else 5f - abs(pageOffset)), contentAlignment = Alignment.Center) {
                                RecentTaskCardItem(
                                    entry = entry,
                                    cardWidth = cardWidth,
                                    cardHeight = cardHeight,
                                    scale = targetScale,
                                    cardAlpha = targetAlpha,
                                    dimScrimAlpha = (abs(pageOffset) * 0.22f).coerceIn(0f, 0.35f),
                                    isSelectMode = isSelectMode && isCentered,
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
                                        PrivilegedRecentsManager.openAppInfo(context, entry.packageName)
                                    },
                                    onToggleLockInRecents = { activeMenuTaskId = null; activeMenuType = null; onToggleLockInRecents(entry) },
                                    onPinToScreen = { activeMenuTaskId = null; activeMenuType = null; onPinToScreen(entry) },
                                    onOpenInSplitScreen = { activeMenuTaskId = null; activeMenuType = null; onOpenInSplitScreen(entry) },
                                    onOpenInPopupView = { activeMenuTaskId = null; activeMenuType = null; onOpenInPopupView(entry) },
                                    onDismiss = { onDismissTask(entry) },
                                    onGrabText = { text -> LauncherHaptics.playTick(context); selectedGrab = SelectedGrabItem.TextGrab(text) },
                                    onGrabImage = { bmp -> LauncherHaptics.playTick(context); selectedGrab = SelectedGrabItem.ImageGrab(bmp) }
                                )
                            }
                        }
                    }

                    else -> {
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = !isSelectMode,
                            pageSize = PageSize.Fixed(cardWidth),
                            contentPadding = PaddingValues(horizontal = horizontalPadding),
                            pageSpacing = if (layoutStyle == RecentsLayoutStyle.IOS_STACK) (-24).dp else 18.dp,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth()
                        ) { page ->
                            val entry = tasks.getOrNull(page) ?: return@HorizontalPager
                            val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                            val deck = if (layoutStyle == RecentsLayoutStyle.IOS_STACK) {
                                computeIosDeckTransform(pageOffset)
                            } else {
                                val clamped = pageOffset.coerceIn(-1f, 1f)
                                com.freelauncher.app.data.service.DeckCardTransform(
                                    translationXFraction = 0f,
                                    scale = 1f - (abs(clamped) * 0.09f),
                                    alpha = 1f - (abs(clamped) * 0.32f),
                                    dimScrimAlpha = 0f,
                                    zIndex = 10f - abs(clamped)
                                )
                            }
                            val isCentered = page == pagerState.currentPage

                            RecentTaskCardItem(
                                entry = entry,
                                cardWidth = cardWidth,
                                cardHeight = cardHeight,
                                scale = deck.scale,
                                cardAlpha = deck.alpha,
                                dimScrimAlpha = deck.dimScrimAlpha,
                                modifier = Modifier
                                    .zIndex(deck.zIndex)
                                    .graphicsLayer {
                                        translationX = size.width * deck.translationXFraction
                                    },
                                isSelectMode = isSelectMode && isCentered,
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
                                    PrivilegedRecentsManager.openAppInfo(context, entry.packageName)
                                },
                                onToggleLockInRecents = { activeMenuTaskId = null; activeMenuType = null; onToggleLockInRecents(entry) },
                                onPinToScreen = { activeMenuTaskId = null; activeMenuType = null; onPinToScreen(entry) },
                                onOpenInSplitScreen = { activeMenuTaskId = null; activeMenuType = null; onOpenInSplitScreen(entry) },
                                onOpenInPopupView = { activeMenuTaskId = null; activeMenuType = null; onOpenInPopupView(entry) },
                                onDismiss = { onDismissTask(entry) },
                                onGrabText = { text -> LauncherHaptics.playTick(context); selectedGrab = SelectedGrabItem.TextGrab(text) },
                                onGrabImage = { bmp -> LauncherHaptics.playTick(context); selectedGrab = SelectedGrabItem.ImageGrab(bmp) }
                            )
                        }
                    }
                }

                // Bottom Action Dock: Screenshot & Select pills (no Clear All)
                if (centeredTask != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 26.dp, start = 28.dp, end = 28.dp)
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
                .padding(start = 18.dp, bottom = 88.dp)
        ) {
            val info = savedScreenshot
            if (info != null) {
                Surface(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(info.uri, "image/*")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        } catch (_: Throwable) {}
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
                                    try {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            putExtra(Intent.EXTRA_STREAM, info.uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share screenshot").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    } catch (_: Throwable) {}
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

        // Floating Bottom Contextual Selection Popover (#selectionPopover)
        AnimatedVisibility(
            visible = selectedGrab != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 86.dp, start = 20.dp, end = 20.dp)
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
                            try {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, grab.text)
                                }
                                context.startActivity(Intent.createChooser(send, "Share text").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: Throwable) {}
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
                                try {
                                    val url = "https://www.google.com/search?q=${Uri.encode(grab.text)}"
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                } catch (_: Throwable) {}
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
                                try {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Share image").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                } catch (_: Throwable) {}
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
                                    try {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Search image").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    } catch (_: Throwable) {}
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
    cardWidth: androidx.compose.ui.unit.Dp,
    cardHeight: androidx.compose.ui.unit.Dp,
    scale: Float,
    cardAlpha: Float,
    dimScrimAlpha: Float = 0f,
    modifier: Modifier = Modifier,
    isSelectMode: Boolean,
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
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 125.dp.toPx() }
    val offsetY = remember(entry.taskId) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var cardSizePx by remember { mutableStateOf(IntSize.Zero) }
    var manualDragStart by remember { mutableStateOf<Offset?>(null) }
    var manualDragCurrent by remember { mutableStateOf<Offset?>(null) }

    val flashAlpha by animateFloatAsState(
        targetValue = if (showFlash) 0.92f else 0f,
        animationSpec = tween(durationMillis = if (showFlash) 90 else 330),
        label = "card_flash"
    )

    val appIconBmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, key1 = entry.packageName) {
        value = withContext(Dispatchers.IO) {
            try {
                context.packageManager.getApplicationIcon(entry.packageName).toBitmap(96, 96).asImageBitmap()
            } catch (_: Throwable) {
                null
            }
        }
    }

    val dragFraction = ((-offsetY.value) / (dismissThresholdPx * 1.4f)).coerceIn(0f, 1f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(cardWidth)
            .offset { IntOffset(0, offsetY.value.roundToInt()) }
            .graphicsLayer {
                scaleX = scale * (1f - dragFraction * 0.08f)
                scaleY = scale * (1f - dragFraction * 0.08f)
                alpha = (cardAlpha * (1f - dragFraction * 0.65f)).coerceIn(0f, 1f)
            }
            .then(
                if (!isSelectMode) {
                    Modifier.pointerInput(entry.taskId, entry.isLocked) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    if (!entry.isLocked && offsetY.value <= -dismissThresholdPx) {
                                        offsetY.animateTo(-dismissThresholdPx * 2.2f, spring(stiffness = Spring.StiffnessMedium))
                                        onDismiss()
                                    } else {
                                        if (entry.isLocked && offsetY.value < -36f) {
                                            view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                                        }
                                        offsetY.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    offsetY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
                                }
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val factor = if (entry.isLocked) 0.25f else 1f
                                val next = (offsetY.value + dragAmount * factor).coerceAtMost(24f)
                                scope.launch { offsetY.snapTo(next) }
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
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
                        bitmap = appIconBmp!!,
                        contentDescription = entry.label,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(9.dp))
                    )
                }
                Text(
                    text = entry.label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Lock Button + Anchored Dropdown
            Box {
                Surface(
                    onClick = onOpenLockMenu,
                    shape = CircleShape,
                    color = if (entry.isLocked) Color(0x40FCD34D) else Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(
                        0.8.dp,
                        if (entry.isLocked) Color(0x99FCD34D) else Color.White.copy(alpha = 0.15f)
                    ),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (entry.isLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                            contentDescription = "Pin options",
                            tint = if (entry.isLocked) Color(0xFFFCD34D) else Color.White.copy(alpha = 0.85f),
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
                                if (entry.isLocked) "Unpin from Recents" else "Pin in Recents (Keep Open)",
                                color = Color.White,
                                fontSize = 13.5.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (entry.isLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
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

        // Snapshot preview card (or dominant-color fallback card)
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(entry.dominantColor),
            border = BorderStroke(
                if (isSelectMode) 2.dp else 1.dp,
                if (isSelectMode) Color(0xFFA8C7FA) else Color.White.copy(alpha = 0.15f)
            ),
            shadowElevation = 14.dp,
            modifier = Modifier
                .width(cardWidth)
                .height(cardHeight)
                .onSizeChanged { cardSizePx = it }
                .then(
                    if (!isSelectMode) {
                        Modifier.combinedClickable(
                            onClick = onSelect,
                            onLongClick = onLongPressCard
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val bmp = entry.snapshot
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = entry.label,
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
                                        Color(entry.dominantColor).copy(alpha = 0.95f),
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
                                    bitmap = appIconBmp!!,
                                    contentDescription = entry.label,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                )
                            }
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Select Mode Interactive Overlay (ML Kit regions + Drag-to-Crop fallback)
                if (isSelectMode && bmp != null && !bmp.isRecycled && cardSizePx.width > 0 && cardSizePx.height > 0) {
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

                // Depth dim scrim for stacked background cards
                if (dimScrimAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = dimScrimAlpha))
                    )
                }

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

private suspend fun saveBitmapToScreenshots(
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
