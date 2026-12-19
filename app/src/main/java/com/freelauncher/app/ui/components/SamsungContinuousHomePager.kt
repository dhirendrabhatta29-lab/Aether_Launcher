package com.freelauncher.app.ui.components

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.data.service.IconPackManager
import com.freelauncher.app.data.service.ScribbleRecognizer
import com.freelauncher.app.ui.screens.*
import com.freelauncher.app.ui.theme.LiquidGlassPreset
import com.freelauncher.app.ui.util.GesturalAction
import com.freelauncher.app.ui.util.ScribblePoint
import com.freelauncher.app.ui.util.ScribbleSearchState
import com.freelauncher.app.ui.viewmodel.LauncherScreen
import com.freelauncher.app.ui.viewmodel.LauncherUiState
import java.util.Date
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.round
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * True single-float continuous horizontal canvas (`scrollPos` in page units):
 * - Eliminates currentSlotIndex + dragOffsetPx desync, mid-animation teleporting,
 *   dropped fast swipes, and out-of-sync page indicator dots.
 * - Keeps all ring pages warm in memory (`key(slotKey)`) with off-screen GPU culling (`alpha = 0f`).
 * - Preserves PointerEventPass.Initial VERTICAL_PASS for smooth Widgets & News vertical scrolling.
 */
@Composable
fun SamsungContinuousHomePager(
    state: LauncherUiState,
    currentTimeFlow: kotlinx.coroutines.flow.StateFlow<Date>,
    scribbleState: ScribbleSearchState,
    onNavigate: (LauncherScreen) -> Unit,
    onOpenSettings: () -> Unit,
    onScreenSettled: (LauncherScreen) -> Unit,
    onAwayFromHomeChanged: (Boolean) -> Unit,
    onHomeProximityChanged: (Float) -> Unit = {},
    onSwipeTopPage: () -> Unit,
    onSwipeBottomPage: () -> Unit,
    onScribbleStrokeStarted: (ScribblePoint) -> Unit,
    onScribbleStrokeUpdated: (ScribblePoint) -> Unit,
    onScribbleStrokeCompleted: (List<ScribblePoint>, GesturalAction, ScribbleRecognizer) -> Unit,
    onClearScribble: () -> Unit,
    onBackspaceScribble: () -> Unit,
    onLaunchApp: (AppItem) -> Unit,
    onLongPressApp: (AppItem) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSearchWithQuery: (String) -> Unit,
    onOpenDialer: () -> Unit,
    onOpenClock: () -> Unit,
    onOpenCalendar: () -> Unit,
    onClockStyleChanged: (ClockStyle) -> Unit,
    onTimeCardOffsetChanged: (Float, Float) -> Unit,
    onResetTimeCardOffset: () -> Unit,
    onTimeCardScaleChanged: (Float) -> Unit,
    onClockEditModeToggled: (Boolean) -> Unit,
    onToggleLock: () -> Unit,
    onOpenMultiPin: () -> Unit,
    onOpenRearrangePinned: () -> Unit,
    onClearLockFeedback: () -> Unit,
    onAutoFillMostUsed: () -> Unit,
    onOpenMusicPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onDismissMusicPlayer: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenArticle: (String) -> Unit,
    onManualRefreshRss: () -> Unit,
    onOpenRssManager: () -> Unit,
    appWidgetManager: AppWidgetManager?,
    appWidgetHost: AppWidgetHost?,
    onAddHomeWidget: () -> Unit,
    onRemoveHomeWidget: (Int) -> Unit,
    onResizeHomeWidgetGrid: (Int, Int, Int) -> Unit,
    onOpenTheming: () -> Unit,
    onOpenAiWidgetCreator: () -> Unit,
    onRemoveAiWidget: (String) -> Unit,
    onToggleAiWidgetLocation: (String) -> Unit,
    onRefreshAiWidget: (String) -> Unit,
    onUpdateStickyNote: (String) -> Unit,
    onHomeMenuBlurChanged: (Boolean) -> Unit,
    onRequestBindSystemWidget: (AppWidgetProviderInfo) -> Unit,
    onTogglePinToHome: (Int) -> Unit,
    onRemoveBoundWidget: (Int) -> Unit,
    onUpdateWidgetHeight: (Int, Int) -> Unit,
    onToggleWidgetsLock: (Boolean) -> Unit,
    onMoveWidget: (Int, Int) -> Unit,
    onLiquidGlassPresetChanged: (LiquidGlassPreset) -> Unit,
    onToggleForceLiquidGlassAllWidgets: (Boolean) -> Unit,
    onAddNote: (String) -> Unit,
    onOpenPageManager: () -> Unit,
    iconPackManager: IconPackManager?,
    modifier: Modifier = Modifier,
    scribbleRecognizer: ScribbleRecognizer? = null,
    onSelectScribbleCandidate: (String) -> Unit = {},
    onScribbleTouchDown: () -> Unit = {},
    onRefreshGeminiGreeting: () -> Unit = {},
    onHomeElementsConfigChanged: (com.freelauncher.app.data.models.HomeElementsConfig) -> Unit = {},
    isInteractive: Boolean = true
) {
    val ringSlots = remember(state.leftPage, state.rightPage, state.showTimeAway, state.showNewsFeed) {
        buildList {
            if (!state.leftPage.isNullOrBlank()) {
                val allowedLeft = when (state.leftPage) {
                    "TIME_AWAY", "PAGE_3" -> state.showTimeAway
                    "RSS_FEED" -> state.showNewsFeed
                    else -> true
                }
                if (allowedLeft) add(state.leftPage)
            }
            add("HOME")
            if (!state.rightPage.isNullOrBlank()) {
                val allowedRight = when (state.rightPage) {
                    "TIME_AWAY", "PAGE_3" -> state.showTimeAway
                    "RSS_FEED" -> state.showNewsFeed
                    else -> true
                }
                if (allowedRight) add(state.rightPage)
            }
            if (state.showTimeAway) add("PAGE_3")
        }.distinct()
    }

    fun slotToScreen(slotKey: String): LauncherScreen = when (slotKey) {
        "SIX_APPS" -> LauncherScreen.SIX_APPS
        "RSS_FEED" -> LauncherScreen.RSS_FEED
        "TIME_AWAY" -> LauncherScreen.TIME_AWAY
        "WIDGETS" -> LauncherScreen.WIDGETS
        "PAGE_3" -> LauncherScreen.PAGE_3
        "ALL_APPS" -> LauncherScreen.ALL_APPS
        "SEARCH" -> LauncherScreen.FINDER
        else -> LauncherScreen.HOME
    }

    val ringScreens = remember(ringSlots) { ringSlots.map { slotToScreen(it) }.toSet() }
    val slotCount = ringSlots.size.coerceAtLeast(1)
    val isInfiniteLoop = state.enableLoopingHomeSwipes && slotCount > 1
    val homeSlotIndex = ringSlots.indexOf("HOME").coerceAtLeast(0)

    val snapEasing = when (state.pageTransitionPreset) {
        "metro_smooth" -> CubicBezierEasing(0.10f, 0.90f, 0.20f, 1.0f)
        "silky_quart" -> CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
        "linear_glide" -> LinearOutSlowInEasing
        "minimal_fade" -> CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
        else -> CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f)
    }

    val snapSpec = if (state.animUseSpringPhysics) {
        spring<Float>(dampingRatio = state.animSpringDamping.coerceIn(0.65f, 1.0f), stiffness = state.animSpringStiffness.coerceAtLeast(380f))
    } else {
        tween<Float>(durationMillis = state.animSlideDurationMs.coerceIn(140, 320), easing = snapEasing)
    }

    key(ringSlots, isInfiniteLoop) {
        val initialSlot = ringSlots.indexOfFirst { slotToScreen(it) == state.currentScreen }
            .let { if (it >= 0) it else homeSlotIndex }

        val context = LocalContext.current
        var scrollPos by remember { mutableFloatStateOf(initialSlot.toFloat()) }
        var containerWidthPx by remember { mutableFloatStateOf(1080f) }
        var isDraggingHorizontal by remember { mutableStateOf(false) }
        val pagerScope = rememberCoroutineScope()
        var activeSnapJob by remember { mutableStateOf<Job?>(null) }
        var lastReportedScreen by remember { mutableStateOf(slotToScreen(ringSlots[initialSlot])) }
        val pendingReportedScreens = remember { kotlin.collections.ArrayDeque<LauncherScreen>() }
        var showIndicatorUntil by remember { mutableLongStateOf(0L) }
        var lingering by remember { mutableStateOf(false) }

        LaunchedEffect(showIndicatorUntil) {
            if (showIndicatorUntil > 0L) {
                lingering = true
                delay(450L)
                lingering = false
            }
        }

        fun normalizeSlot(index: Int): Int = if (isInfiniteLoop) {
            Math.floorMod(index, slotCount)
        } else {
            index.coerceIn(0, slotCount - 1)
        }

        val activeSlotIndex = normalizeSlot(round(scrollPos).toInt())

        fun pageDelta(slotIdx: Int, pos: Float): Float {
            val raw = slotIdx - pos
            if (!isInfiniteLoop) return raw
            val period = slotCount.toFloat()
            var d = ((raw % period) + period) % period
            if (d > period / 2f) d -= period
            return d
        }

        fun animateScrollToPage(rawTargetPage: Int) {
            val clampedTarget = if (isInfiniteLoop) rawTargetPage else rawTargetPage.coerceIn(0, slotCount - 1)
            val startIdx = normalizeSlot(round(scrollPos).toInt())
            activeSnapJob?.cancel()
            activeSnapJob = pagerScope.launch {
                val anim = Animatable(scrollPos)
                anim.animateTo(clampedTarget.toFloat(), animationSpec = snapSpec) {
                    scrollPos = value
                }
                val settledIdx = normalizeSlot(clampedTarget)
                val settled = slotToScreen(ringSlots[settledIdx])
                Snapshot.withMutableSnapshot {
                    scrollPos = settledIdx.toFloat()
                    lastReportedScreen = settled
                    pendingReportedScreens.addLast(settled)
                    if (pendingReportedScreens.size > 4) pendingReportedScreens.removeFirst()
                }
                if (settledIdx != startIdx) {
                    com.freelauncher.app.ui.util.LauncherHaptics.playTick(context)
                }
                showIndicatorUntil = System.currentTimeMillis() + 450L
                if (settled != LauncherScreen.HOME) {
                    onClearScribble()
                }
                onScreenSettled(settled)
            }
        }

        fun stepBy(delta: Int) {
            if (slotCount <= 1 || delta == 0) {
                animateScrollToPage(round(scrollPos).toInt())
                return
            }
            val currentNearest = round(scrollPos).toInt()
            animateScrollToPage(currentNearest + delta)
        }

        fun animateToSlot(targetIdx: Int) {
            if (targetIdx !in 0 until slotCount) return
            val currentNearest = round(scrollPos).toInt()
            if (normalizeSlot(currentNearest) == targetIdx && abs(scrollPos - currentNearest) < 0.02f) return
            val delta = if (isInfiniteLoop) {
                val curMod = normalizeSlot(currentNearest)
                val forward = Math.floorMod(targetIdx - curMod, slotCount)
                val backward = forward - slotCount
                if (abs(forward) <= abs(backward)) forward else backward
            } else {
                targetIdx - currentNearest
            }
            animateScrollToPage(currentNearest + delta)
        }

        LaunchedEffect(ringSlots, slotCount) {
            snapshotFlow {
                val d = abs(pageDelta(homeSlotIndex, scrollPos))
                (1f - d.coerceAtMost(1f)).coerceIn(0f, 1f)
            }.distinctUntilChanged().collect(onHomeProximityChanged)
        }

        LaunchedEffect(ringSlots, slotCount) {
            snapshotFlow {
                slotToScreen(ringSlots[normalizeSlot(round(scrollPos).toInt())]) != LauncherScreen.HOME
            }.distinctUntilChanged().collect(onAwayFromHomeChanged)
        }

        LaunchedEffect(state.currentScreen, ringSlots, isInfiniteLoop) {
            val echoIdx = pendingReportedScreens.indexOf(state.currentScreen)
            if (echoIdx >= 0) {
                repeat(echoIdx + 1) { pendingReportedScreens.removeFirst() }
                return@LaunchedEffect
            }
            if (state.currentScreen !in ringScreens || state.currentScreen == lastReportedScreen || isDraggingHorizontal || activeSnapJob?.isActive == true) {
                return@LaunchedEffect
            }
            val targetIdx = ringSlots.indexOfFirst { slotToScreen(it) == state.currentScreen }
            if (targetIdx != -1 && targetIdx != normalizeSlot(round(scrollPos).toInt())) {
                animateToSlot(targetIdx)
            }
        }

        val currentScribbleActive by rememberUpdatedState(scribbleState.isActive || scribbleState.isDrawing)
        val currentHasScribbleStrokes by rememberUpdatedState(scribbleState.strokes.isNotEmpty())
        val currentScribbleEnabled by rememberUpdatedState(state.enableScribbleSearch)
        val currentScribbleZoneTopRatio by rememberUpdatedState(state.scribbleZoneTopRatio)
        val currentIsClockEditMode by rememberUpdatedState(state.isClockEditMode)
        val currentIsInteractive by rememberUpdatedState(isInteractive)
        val density = LocalDensity.current
        val touchSlopPx = with(density) { 10.dp.toPx() }
        val minFlingVelocityPx = with(density) { 360.dp.toPx() }

        Box(
            modifier = modifier
                .fillMaxSize()
                .onSizeChanged { containerWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(slotCount, isInfiniteLoop) {
                    if (slotCount <= 1) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val downPos = down.position
                            var mode = 0 // 0 = UNDECIDED, 1 = VERTICAL_PASS, 2 = HORIZONTAL_DRAG
                            var dragStartScrollPos = scrollPos
                            val velocityTracker = VelocityTracker()
                            velocityTracker.addPosition(down.uptimeMillis, down.position)

                            val currentScreen = slotToScreen(ringSlots[normalizeSlot(round(scrollPos).toInt())])
                            val horizontalAllowedHere = currentIsInteractive && !currentScribbleActive && !currentIsClockEditMode
                            val isCenterHomeZone = currentScreen == LauncherScreen.HOME &&
                                currentScribbleEnabled &&
                                downPos.x in (containerWidthPx * 0.16f)..(containerWidthPx * 0.84f) &&
                                downPos.y >= size.height * currentScribbleZoneTopRatio
                            val requiredHorizRatio = if (isCenterHomeZone) 1.55f else 1.25f

                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        if (mode == 2) {
                                            change.consume()
                                            val vx = velocityTracker.calculateVelocity().x
                                            val basePage = floor(dragStartScrollPos + 0.5f).toInt()
                                            val movedPages = scrollPos - dragStartScrollPos
                                            isDraggingHorizontal = false
                                            val targetPage = when {
                                                movedPages > 0.25f || (movedPages > 0.06f && vx < -minFlingVelocityPx) -> basePage + 1
                                                movedPages < -0.25f || (movedPages < -0.06f && vx > minFlingVelocityPx) -> basePage - 1
                                                else -> round(scrollPos).toInt()
                                            }
                                            animateScrollToPage(targetPage)
                                        }
                                        break
                                    }

                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    val dx = change.position.x - downPos.x
                                    val dy = change.position.y - downPos.y

                                    if (mode == 0 && hypot(dx, dy) > touchSlopPx) {
                                        if (abs(dy) > abs(dx) * 0.85f) {
                                            // Vertical/diagonal scroll: never touch events so LazyColumn owns 100% of scroll!
                                            mode = 1
                                        } else if (horizontalAllowedHere && abs(dx) > abs(dy) * requiredHorizRatio) {
                                            val canMove = isInfiniteLoop ||
                                                (dx < 0f && scrollPos < (slotCount - 1).toFloat()) ||
                                                (dx > 0f && scrollPos > 0f)
                                            if (canMove) {
                                                activeSnapJob?.cancel()
                                                activeSnapJob = null
                                                if (currentScribbleActive || currentHasScribbleStrokes) {
                                                    onClearScribble()
                                                }
                                                dragStartScrollPos = scrollPos
                                                mode = 2
                                                isDraggingHorizontal = true
                                            } else {
                                                mode = 1
                                            }
                                        } else {
                                            mode = 1
                                        }
                                    }

                                    if (mode == 2) {
                                        change.consume()
                                        val nextPos = dragStartScrollPos - (dx / containerWidthPx)
                                        scrollPos = if (isInfiniteLoop) {
                                            nextPos
                                        } else {
                                            nextPos.coerceIn(0f, (slotCount - 1).toFloat())
                                        }
                                    }
                                }
                            } finally {
                                if (mode == 2 && isDraggingHorizontal) {
                                    isDraggingHorizontal = false
                                    animateScrollToPage(round(scrollPos).toInt())
                                }
                            }
                        }
                    }
                }
        ) {
            @Composable
            fun RenderSlot(slotIdx: Int, deltaPages: Float, isVisible: Boolean) {
                val slotKey = ringSlots[slotIdx]
                val pageScreen = slotToScreen(slotKey)
                val offsetPx = deltaPages * containerWidthPx
                val isSwipingToHome = isVisible &&
                    state.uniformSwipeToHomeAnim &&
                    pageScreen == LauncherScreen.HOME &&
                    abs(deltaPages) > 0.005f

                val uniformMod = Modifier.graphicsLayer {
                    if (!isVisible) {
                        translationX = containerWidthPx * 2f
                        alpha = 0f
                    } else {
                        translationX = offsetPx
                        if (isSwipingToHome) {
                            val progress = (1f - abs(deltaPages)).coerceIn(0f, 1f)
                            when (state.uniformHomeAnimStyle) {
                                "slide_up" -> {
                                    translationY = size.height * (1f - progress) * 0.14f
                                    alpha = 0.82f + 0.18f * progress
                                }
                                "slide_down" -> {
                                    translationY = -size.height * (1f - progress) * 0.14f
                                    alpha = 0.82f + 0.18f * progress
                                }
                                "crossfade" -> {
                                    alpha = 0.82f + 0.18f * progress
                                }
                                else -> {
                                    val s = 0.94f + 0.06f * progress
                                    scaleX = s
                                    scaleY = s
                                    alpha = 0.82f + 0.18f * progress
                                }
                            }
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize().clipToBounds().then(uniformMod)) {
                    when (pageScreen) {
                        LauncherScreen.HOME -> {
                            HomeScreen(
                                state = state,
                                currentTimeFlow = currentTimeFlow,
                                onNavigate = onNavigate,
                                onOpenSettings = onOpenSettings,
                                scribbleState = scribbleState,
                                onScribbleStrokeStarted = onScribbleStrokeStarted,
                                onScribbleStrokeUpdated = onScribbleStrokeUpdated,
                                onScribbleStrokeCompleted = onScribbleStrokeCompleted,
                                onClearScribble = onClearScribble,
                                onBackspaceScribble = onBackspaceScribble,
                                onLaunchApp = onLaunchApp,
                                onLongPressApp = onLongPressApp,
                                onOpenSearch = onOpenSearch,
                                onOpenSearchWithQuery = onOpenSearchWithQuery,
                                onOpenDialer = onOpenDialer,
                                onOpenClock = onOpenClock,
                                onOpenCalendar = onOpenCalendar,
                                onClockStyleChanged = onClockStyleChanged,
                                onTimeCardOffsetChanged = onTimeCardOffsetChanged,
                                onResetTimeCardOffset = onResetTimeCardOffset,
                                onTimeCardScaleChanged = onTimeCardScaleChanged,
                                onClockEditModeToggled = onClockEditModeToggled,
                                onToggleUltraFocus = onToggleLock,
                                onOpenMusicPlayer = onOpenMusicPlayer,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipNext = onSkipNext,
                                onSkipPrevious = onSkipPrevious,
                                onDismissMusicPlayer = onDismissMusicPlayer,
                                onSwipeLeftPage = { stepBy(1) },
                                onSwipeRightPage = { stepBy(-1) },
                                onSwipeTopPage = onSwipeTopPage,
                                onSwipeBottomPage = onSwipeBottomPage,
                                disableHorizontalSwipe = true,
                                appWidgetManager = appWidgetManager,
                                appWidgetHost = appWidgetHost,
                                onAddHomeWidget = onAddHomeWidget,
                                onRemoveHomeWidget = onRemoveHomeWidget,
                                onResizeHomeWidgetGrid = onResizeHomeWidgetGrid,
                                onOpenTheming = onOpenTheming,
                                onOpenAiWidgetCreator = onOpenAiWidgetCreator,
                                onRemoveAiWidget = onRemoveAiWidget,
                                onToggleAiWidgetLocation = onToggleAiWidgetLocation,
                                onRefreshAiWidget = onRefreshAiWidget,
                                onUpdateStickyNote = onUpdateStickyNote,
                                onHomeMenuBlurChanged = onHomeMenuBlurChanged,
                                iconPackManager = iconPackManager,
                                scribbleRecognizer = scribbleRecognizer,
                                onSelectScribbleCandidate = onSelectScribbleCandidate,
                                onScribbleTouchDown = onScribbleTouchDown,
                                onRefreshGeminiGreeting = onRefreshGeminiGreeting,
                                onHomeElementsConfigChanged = onHomeElementsConfigChanged,
                                isActivePage = slotIdx == activeSlotIndex
                            )
                        }
                        LauncherScreen.WIDGETS -> {
                            WidgetsScreen(
                                state = state,
                                appWidgetHost = appWidgetHost,
                                appWidgetManager = appWidgetManager,
                                onNavigate = onNavigate,
                                onSwipeDirection = {},
                                disableHorizontalSwipe = true,
                                onTogglePinToHome = onTogglePinToHome,
                                onRequestBindSystemWidget = onRequestBindSystemWidget,
                                onRemoveBoundWidget = onRemoveBoundWidget,
                                onUpdateWidgetHeight = onUpdateWidgetHeight,
                                onToggleWidgetsLock = onToggleWidgetsLock,
                                onMoveWidget = onMoveWidget,
                                onResizeWidgetGrid = onResizeHomeWidgetGrid,
                                onToggleAiWidgetLocation = onToggleAiWidgetLocation,
                                onRefreshAiWidget = onRefreshAiWidget,
                                onRemoveAiWidget = onRemoveAiWidget,
                                onLaunchApp = onLaunchApp,
                                onLiquidGlassPresetChanged = onLiquidGlassPresetChanged,
                                onToggleForceLiquidGlassAllWidgets = onToggleForceLiquidGlassAllWidgets,
                                onAddNote = onAddNote,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipNext = onSkipNext,
                                onSkipPrevious = onSkipPrevious,
                                onOpenPageManager = onOpenPageManager
                            )
                        }
                        LauncherScreen.RSS_FEED -> {
                            RssFeedScreen(
                                state = state,
                                onNavigate = onNavigate,
                                onOpenArticle = onOpenArticle,
                                onManualRefresh = onManualRefreshRss,
                                onOpenAddFeedDialog = onOpenRssManager,
                                onOpenSettings = onOpenSettings,
                                onSwipeDirection = {},
                                disableHorizontalSwipe = true
                            )
                        }
                        LauncherScreen.TIME_AWAY, LauncherScreen.PAGE_3 -> {
                            TimeAwayScreen(
                                state = state,
                                onNavigate = onNavigate,
                                onOpenUsageSettings = onOpenUsageSettings,
                                onSwipeDirection = {},
                                disableHorizontalSwipe = true
                            )
                        }
                        LauncherScreen.SIX_APPS -> {
                            SixAppsView(
                                state = state,
                                currentTimeFlow = currentTimeFlow,
                                onLaunchApp = onLaunchApp,
                                onLongPressApp = onLongPressApp,
                                onNavigate = onNavigate,
                                onToggleLock = onToggleLock,
                                onOpenMultiPin = onOpenMultiPin,
                                onOpenRearrangePinned = onOpenRearrangePinned,
                                onClearLockFeedback = onClearLockFeedback,
                                onToggleUltraFocus = onToggleLock,
                                onAutoFillMostUsed = onAutoFillMostUsed,
                                onSwipeDirection = { dir ->
                                    when (dir) {
                                        com.freelauncher.app.ui.viewmodel.SwipeDirection.UP -> onSwipeBottomPage()
                                        com.freelauncher.app.ui.viewmodel.SwipeDirection.DOWN -> onSwipeTopPage()
                                        else -> {}
                                    }
                                },
                                disableHorizontalSwipe = true,
                                iconPackManager = iconPackManager
                            )
                        }
                        else -> {}
                    }
                }
            }

            // Keep all ring pages warm in memory; position every page purely from continuous scrollPos
            ringSlots.forEachIndexed { idx, slotKey ->
                val d = pageDelta(idx, scrollPos)
                val isVisible = abs(d) < 1.02f
                key(slotKey) {
                    RenderSlot(
                        slotIdx = idx,
                        deltaPages = d,
                        isVisible = isVisible
                    )
                }
            }

            // Restyled frosted pill with sliding capsule + live page name label
            val indicatorAlpha by animateFloatAsState(
                targetValue = if (slotCount > 1 && (isDraggingHorizontal || activeSnapJob?.isActive == true || lingering)) 1f else 0f,
                animationSpec = tween(durationMillis = if (isDraggingHorizontal) 90 else 280),
                label = "pager_dots_alpha"
            )
            if (indicatorAlpha > 0.01f && slotCount > 1) {
                val activeLabel = when (slotToScreen(ringSlots[activeSlotIndex])) {
                    LauncherScreen.HOME -> "home"
                    LauncherScreen.WIDGETS -> "widgets"
                    LauncherScreen.RSS_FEED -> "news"
                    LauncherScreen.TIME_AWAY, LauncherScreen.PAGE_3 -> "time away"
                    LauncherScreen.SIX_APPS -> "apps"
                    else -> "home"
                }
                val dotSize = 6.dp
                val activeWidth = 18.dp
                val gap = 6.dp
                val stepDp = dotSize + gap
                val trackWidth = stepDp * (slotCount - 1) + dotSize
                val visualPos = if (isInfiniteLoop) {
                    ((scrollPos % slotCount) + slotCount) % slotCount
                } else {
                    scrollPos.coerceIn(0f, (slotCount - 1).toFloat())
                }.coerceIn(0f, (slotCount - 1).toFloat())

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp)
                        .graphicsLayer { alpha = indicatorAlpha },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnimatedContent(
                        targetState = activeLabel,
                        transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                        label = "pager_label_fade"
                    ) { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.5.sp
                            ),
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.30f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(trackWidth)
                                .height(dotSize)
                        ) {
                            repeat(slotCount) { idx ->
                                Box(
                                    modifier = Modifier
                                        .offset(x = stepDp * idx)
                                        .size(dotSize)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.35f))
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .offset {
                                        val xPx = (visualPos * stepDp.toPx() - (activeWidth - dotSize).toPx() / 2f).roundToInt()
                                        IntOffset(xPx, 0)
                                    }
                                    .width(activeWidth)
                                    .height(dotSize)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }
    }
}
