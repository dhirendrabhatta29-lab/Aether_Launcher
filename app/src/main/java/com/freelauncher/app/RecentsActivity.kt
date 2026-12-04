package com.freelauncher.app

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.lifecycleScope
import com.freelauncher.app.data.service.PrivilegedRecentsManager
import com.freelauncher.app.data.service.RecentTaskEntry
import com.freelauncher.app.ui.theme.FreeLauncherTheme
import com.freelauncher.app.ui.theme.LauncherFont
import com.freelauncher.app.ui.theme.LauncherThemeMode
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.util.LiveBlurEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Standalone root-powered Recents overview Activity (`com.aether.launcher.ACTION_OPEN_RECENTS`).
 * Renders live task snapshots over a blurred wallpaper backdrop with zero lingering RAM footprint.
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
        loadRecents()

        setContent {
            FreeLauncherTheme(
                themeMode = LauncherThemeMode.OLED_BLACK,
                launcherFont = LauncherFont.MINIMAL_SANS
            ) {
                RecentsOverviewScreen(
                    tasks = loadedTasksState.value,
                    isLoading = isLoadingState.value,
                    rootAvailable = rootAvailableState.value,
                    focusPrevious = focusPrevious,
                    onBackgroundTap = { returnToHome() },
                    onSelectTask = { task ->
                        LauncherHaptics.playClick(this@RecentsActivity)
                        lifecycleScope.launch {
                            PrivilegedRecentsManager.switchToTask(this@RecentsActivity, task)
                            finish()
                        }
                    },
                    onToggleLock = { task ->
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
                    onDismissTask = { task ->
                        LauncherHaptics.playClick(this@RecentsActivity)
                        val current = loadedTasksState.value
                        loadedTasksState.value = current.filterNot { it.taskId == task.taskId }
                        lifecycleScope.launch {
                            PrivilegedRecentsManager.dismissTask(task.taskId, task.packageName)
                            try {
                                task.snapshot?.let { if (!it.isRecycled) it.recycle() }
                            } catch (_: Throwable) {}
                            if (loadedTasksState.value.isEmpty()) {
                                returnToHome()
                            }
                        }
                    },
                    onClearAll = {
                        LauncherHaptics.playClick(this@RecentsActivity)
                        val snapshotList = loadedTasksState.value
                        val remainingLocked = snapshotList.filter { it.isLocked }
                        val toRelease = snapshotList.filter { !it.isLocked }
                        loadedTasksState.value = remainingLocked
                        lifecycleScope.launch {
                            PrivilegedRecentsManager.clearAllUnlocked(snapshotList)
                            PrivilegedRecentsManager.releaseBitmaps(toRelease)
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
        loadRecents()
    }

    override fun onStop() {
        super.onStop()
        val old = loadedTasksState.value
        loadedTasksState.value = emptyList()
        PrivilegedRecentsManager.releaseBitmaps(old)
    }

    override fun onDestroy() {
        val old = loadedTasksState.value
        loadedTasksState.value = emptyList()
        PrivilegedRecentsManager.releaseBitmaps(old)
        super.onDestroy()
    }

    private fun loadRecents() {
        isLoadingState.value = true
        lifecycleScope.launch {
            val dm = resources.displayMetrics
            val targetW = (dm.widthPixels * 0.56f).toInt().coerceIn(320, 640)
            val targetH = (dm.heightPixels * 0.56f).toInt().coerceIn(540, 1140)
            val hasRoot = PrivilegedRecentsManager.testRootAccess()
            rootAvailableState.value = hasRoot
            if (hasRoot) {
                val list = PrivilegedRecentsManager.fetchRecentTasks(
                    context = this@RecentsActivity,
                    maxTasks = 18,
                    targetWidthPx = targetW,
                    targetHeightPx = targetH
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

@Composable
private fun RecentsOverviewScreen(
    tasks: List<RecentTaskEntry>,
    isLoading: Boolean,
    rootAvailable: Boolean,
    focusPrevious: Boolean,
    onBackgroundTap: () -> Unit,
    onSelectTask: (RecentTaskEntry) -> Unit,
    onToggleLock: (RecentTaskEntry) -> Unit,
    onDismissTask: (RecentTaskEntry) -> Unit,
    onClearAll: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val cardWidth = (configuration.screenWidthDp * 0.68f).dp.coerceIn(220.dp, 340.dp)
    val cardHeight = (configuration.screenHeightDp * 0.58f).dp.coerceIn(320.dp, 560.dp)
    val initialIdx = if (focusPrevious && tasks.size > 1) 1 else 0
    val pagerState = rememberPagerState(initialPage = initialIdx, pageCount = { tasks.size.coerceAtLeast(1) })

    LaunchedEffect(pagerState.currentPage, tasks.size) {
        if (tasks.isNotEmpty()) {
            LauncherHaptics.playTick(context)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onBackgroundTap
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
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
                    color = Color(0xCC121720),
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
                HorizontalPager(
                    state = pagerState,
                    pageSize = PageSize.Fixed(cardWidth),
                    contentPadding = PaddingValues(horizontal = horizontalPadding),
                    pageSpacing = 18.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                ) { page ->
                    val entry = tasks.getOrNull(page) ?: return@HorizontalPager
                    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
                    val scale = 1f - (abs(pageOffset) * 0.08f)

                    RecentTaskCardItem(
                        entry = entry,
                        cardWidth = cardWidth,
                        cardHeight = cardHeight,
                        scale = scale,
                        onSelect = { onSelectTask(entry) },
                        onToggleLock = { onToggleLock(entry) },
                        onDismiss = { onDismissTask(entry) }
                    )
                }

                // Minimal "Clear All" pill near bottom
                Surface(
                    onClick = onClearAll,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 26.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ClearAll,
                            contentDescription = "Clear All",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Clear All",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentTaskCardItem(
    entry: RecentTaskEntry,
    cardWidth: androidx.compose.ui.unit.Dp,
    cardHeight: androidx.compose.ui.unit.Dp,
    scale: Float,
    onSelect: () -> Unit,
    onToggleLock: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 125.dp.toPx() }
    val offsetY = remember(entry.taskId) { Animatable(0f) }
    val scope = rememberCoroutineScope()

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
        modifier = Modifier
            .width(cardWidth)
            .offset { IntOffset(0, offsetY.value.roundToInt()) }
            .graphicsLayer {
                scaleX = scale * (1f - dragFraction * 0.08f)
                scaleY = scale * (1f - dragFraction * 0.08f)
                alpha = 1f - (dragFraction * 0.65f)
            }
            .pointerInput(entry.taskId) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            if (offsetY.value <= -dismissThresholdPx) {
                                offsetY.animateTo(-dismissThresholdPx * 2.2f, spring(stiffness = Spring.StiffnessMedium))
                                onDismiss()
                            } else {
                                offsetY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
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
                        val next = (offsetY.value + dragAmount).coerceAtMost(24f)
                        scope.launch { offsetY.snapTo(next) }
                    }
                )
            }
    ) {
        // Header above card: app icon, label, and Lock/Pin toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (appIconBmp != null) {
                Image(
                    bitmap = appIconBmp!!,
                    contentDescription = entry.label,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            }
            Text(
                text = entry.label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = onToggleLock,
                shape = CircleShape,
                color = if (entry.isLocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.12f),
                border = BorderStroke(0.8.dp, if (entry.isLocked) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.22f)),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (entry.isLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                        contentDescription = if (entry.isLocked) "Unlock app" else "Lock app",
                        tint = if (entry.isLocked) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        // Snapshot preview card (or dominant-color fallback card)
        Surface(
            onClick = onSelect,
            shape = RoundedCornerShape(26.dp),
            color = Color(entry.dominantColor),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
            shadowElevation = 12.dp,
            modifier = Modifier
                .width(cardWidth)
                .height(cardHeight)
        ) {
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
        }
    }
}
