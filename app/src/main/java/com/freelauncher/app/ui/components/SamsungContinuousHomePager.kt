package com.freelauncher.app.ui.components

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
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
import kotlin.math.hypot
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Rewritten zero-lag continuous horizontal canvas:
 * - Keeps all ring pages warm in composition (keyed by slotKey) so horizontal swipes
 *   never stall on Frame 1 to compose incoming pages.
 * - Off-screen inactive pages are parked off-canvas with alpha = 0f so the GPU skips them.
 * - Preserves PointerEventPass.Initial VERTICAL_PASS for Widgets & News vertical scrolling.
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
        spring<Float>(dampingRatio = state.animSpringDamping, stiffness = state.animSpringStiffness)
    } else {
        tween<Float>(durationMillis = state.animSlideDurationMs, easing = snapEasing)
    }

    key(ringSlots, isInfiniteLoop) {
        val initialSlot = ringSlots.indexOfFirst { slotToScreen(it) == state.currentScreen }
            .let { if (it >= 0) it else homeSlotIndex }

        var currentSlotIndex by remember { mutableIntStateOf(initialSlot) }
        var dragOffsetPx by remember { mutableFloatStateOf(0f) }
        var containerWidthPx by remember { mutableFloatStateOf(1080f) }
        var isDraggingHorizontal by remember { mutableStateOf(false) }
        val pagerScope = rememberCoroutineScope()
        var activeSnapJob by remember { mutableStateOf<Job?>(null) }
        var lastReportedScreen by remember { mutableStateOf(slotToScreen(ringSlots[initialSlot])) }
        val pendingReportedScreens = remember { kotlin.collections.ArrayDeque<LauncherScreen>() }

        fun startSnapAnimation(targetOffset: Float, targetSlot: Int?) {
            activeSnapJob?.cancel()
            activeSnapJob = pagerScope.launch {
                val anim = Animatable(dragOffsetPx)
                anim.animateTo(targetOffset, animationSpec = snapSpec) {
                    dragOffsetPx = value
                }
                if (targetSlot != null && targetSlot != currentSlotIndex && targetSlot in 0 until slotCount) {
                    val settled = slotToScreen(ringSlots[targetSlot])
                    Snapshot.withMutableSnapshot {
                        currentSlotIndex = targetSlot
                        dragOffsetPx = 0f
                        lastReportedScreen = settled
                        pendingReportedScreens.addLast(settled)
                        if (pendingReportedScreens.size > 4) pendingReportedScreens.removeFirst()
                    }
                    if (settled != LauncherScreen.HOME) {
                        onClearScribble()
                    }
                    onScreenSettled(settled)
                } else {
                    dragOffsetPx = 0f
                }
            }
        }

        fun stepBy(delta: Int) {
            if (isDraggingHorizontal || activeSnapJob?.isActive == true) return
            if (slotCount <= 1 || delta == 0) {
                startSnapAnimation(0f, null)
                return
            }
            val rawTarget = currentSlotIndex + delta
            val nextIdx = if (isInfiniteLoop) {
                Math.floorMod(rawTarget, slotCount)
            } else {
                rawTarget.coerceIn(0, slotCount - 1)
            }
            if (nextIdx == currentSlotIndex) {
                startSnapAnimation(0f, null)
                return
            }
            val targetOffset = if (delta > 0) -containerWidthPx else containerWidthPx
            startSnapAnimation(targetOffset, nextIdx)
        }

        fun animateToSlot(targetIdx: Int) {
            if (targetIdx == currentSlotIndex || targetIdx !in 0 until slotCount) return
            val delta = if (isInfiniteLoop) {
                val forward = Math.floorMod(targetIdx - currentSlotIndex, slotCount)
                val backward = forward - slotCount
                if (abs(forward) <= abs(backward)) forward else backward
            } else {
                targetIdx - currentSlotIndex
            }
            val targetOffset = if (delta > 0) -containerWidthPx else containerWidthPx
            startSnapAnimation(targetOffset, targetIdx)
        }

        LaunchedEffect(ringSlots, slotCount) {
            snapshotFlow {
                val frac = if (containerWidthPx > 0f) (-dragOffsetPx / containerWidthPx).coerceIn(-1f, 1f) else 0f
                val pos = currentSlotIndex + frac
                val wrapped = ((pos - homeSlotIndex) % slotCount + slotCount) % slotCount
                val distance = minOf(wrapped, slotCount - wrapped)
                (1f - distance.coerceAtMost(1f)).coerceIn(0f, 1f)
            }.distinctUntilChanged().collect(onHomeProximityChanged)
        }

        LaunchedEffect(ringSlots, slotCount) {
            snapshotFlow {
                slotToScreen(ringSlots[currentSlotIndex]) != LauncherScreen.HOME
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
            if (targetIdx != -1 && targetIdx != currentSlotIndex) {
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
        val minFlingDistancePx = with(density) { 48.dp.toPx() }
        val minFlingVelocityPx = with(density) { 420.dp.toPx() }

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
                            var dragStartOffset = 0f
                            val velocityTracker = VelocityTracker()
                            velocityTracker.addPosition(down.uptimeMillis, down.position)

                            val currentScreen = slotToScreen(ringSlots[currentSlotIndex])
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
                                            val offset = dragOffsetPx
                                            val threshold = containerWidthPx * 0.30f
                                            isDraggingHorizontal = false
                                            val goNext = offset < -threshold || (offset < -minFlingDistancePx && vx < -minFlingVelocityPx)
                                            val goPrev = offset > threshold || (offset > minFlingDistancePx && vx > minFlingVelocityPx)
                                            when {
                                                goNext -> stepBy(1)
                                                goPrev -> stepBy(-1)
                                                else -> startSnapAnimation(0f, null)
                                            }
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
                                                (dx < 0f && currentSlotIndex < slotCount - 1) ||
                                                (dx > 0f && currentSlotIndex > 0)
                                            if (canMove) {
                                                activeSnapJob?.cancel()
                                                activeSnapJob = null
                                                if (currentScribbleActive || currentHasScribbleStrokes) {
                                                    onClearScribble()
                                                }
                                                dragStartOffset = dragOffsetPx.coerceIn(-containerWidthPx * 0.45f, containerWidthPx * 0.45f)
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
                                        val rawDx = dragStartOffset + dx
                                        val clamped = if (isInfiniteLoop) {
                                            rawDx.coerceIn(-containerWidthPx, containerWidthPx)
                                        } else {
                                            val minDx = if (currentSlotIndex < slotCount - 1) -containerWidthPx else 0f
                                            val maxDx = if (currentSlotIndex > 0) containerWidthPx else 0f
                                            rawDx.coerceIn(minDx, maxDx)
                                        }
                                        dragOffsetPx = clamped
                                    }
                                }
                            } finally {
                                if (mode == 2 && isDraggingHorizontal) {
                                    isDraggingHorizontal = false
                                    startSnapAnimation(0f, null)
                                }
                            }
                        }
                    }
                }
        ) {
            @Composable
            fun RenderSlot(slotIdx: Int, offsetPx: Float, isVisible: Boolean) {
                val slotKey = ringSlots[slotIdx]
                val pageScreen = slotToScreen(slotKey)
                val dragVal = dragOffsetPx
                val frac = if (containerWidthPx > 0f) (abs(dragVal) / containerWidthPx).coerceIn(0f, 1f) else 0f
                val neighborIdx = when {
                    dragVal < -0.5f -> if (isInfiniteLoop) Math.floorMod(currentSlotIndex + 1, slotCount) else (currentSlotIndex + 1).coerceAtMost(slotCount - 1)
                    dragVal > 0.5f -> if (isInfiniteLoop) Math.floorMod(currentSlotIndex - 1, slotCount) else (currentSlotIndex - 1).coerceAtLeast(0)
                    else -> currentSlotIndex
                }
                val incomingScreen = slotToScreen(ringSlots[neighborIdx])
                val isSwipingToHome = isVisible && state.uniformSwipeToHomeAnim && frac > 0f && incomingScreen == LauncherScreen.HOME && neighborIdx != currentSlotIndex

                val uniformMod = Modifier.graphicsLayer {
                    if (!isVisible) {
                        translationX = containerWidthPx * 2f
                        alpha = 0f
                    } else {
                        translationX = offsetPx
                        if (isSwipingToHome) {
                            val progress = if (pageScreen == LauncherScreen.HOME) frac else (1f - frac)
                            when (state.uniformHomeAnimStyle) {
                                "slide_up" -> {
                                    translationY = if (pageScreen == LauncherScreen.HOME) size.height * (1f - progress) * 0.14f else -size.height * (1f - progress) * 0.14f
                                    alpha = if (pageScreen == LauncherScreen.HOME) 0.82f + 0.18f * progress else 0.72f + 0.28f * progress
                                }
                                "slide_down" -> {
                                    translationY = if (pageScreen == LauncherScreen.HOME) -size.height * (1f - progress) * 0.14f else size.height * (1f - progress) * 0.14f
                                    alpha = if (pageScreen == LauncherScreen.HOME) 0.82f + 0.18f * progress else 0.72f + 0.28f * progress
                                }
                                "crossfade" -> {
                                    alpha = if (pageScreen == LauncherScreen.HOME) 0.82f + 0.18f * progress else 0.72f + 0.28f * progress
                                }
                                else -> {
                                    val s = if (pageScreen == LauncherScreen.HOME) 0.94f + 0.06f * progress else 1f - 0.03f * (1f - progress)
                                    scaleX = s
                                    scaleY = s
                                    alpha = if (pageScreen == LauncherScreen.HOME) 0.82f + 0.18f * progress else 0.72f + 0.28f * progress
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
                                isActivePage = slotIdx == currentSlotIndex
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

            val dragVal = dragOffsetPx
            val neighborIdx = if (abs(dragVal) > 0.5f && slotCount > 1) {
                val idx = when {
                    dragVal < 0f -> if (isInfiniteLoop) Math.floorMod(currentSlotIndex + 1, slotCount) else (currentSlotIndex + 1).coerceAtMost(slotCount - 1)
                    else -> if (isInfiniteLoop) Math.floorMod(currentSlotIndex - 1, slotCount) else (currentSlotIndex - 1).coerceAtLeast(0)
                }
                if (idx != currentSlotIndex) idx else -1
            } else {
                -1
            }
            val neighborOffset = if (dragVal < 0f) dragVal + containerWidthPx else dragVal - containerWidthPx

            // Keep all ring pages warm in memory so horizontal swiping never stalls on Frame 1
            ringSlots.forEachIndexed { idx, slotKey ->
                val isCurrent = idx == currentSlotIndex
                val isNeighbor = idx == neighborIdx
                val offsetPx = when {
                    isCurrent -> dragVal
                    isNeighbor -> neighborOffset
                    else -> containerWidthPx * 2f
                }
                key(slotKey) {
                    RenderSlot(
                        slotIdx = idx,
                        offsetPx = offsetPx,
                        isVisible = isCurrent || isNeighbor
                    )
                }
            }

            // QoL: Auto-fading spatial page indicator dots during horizontal swipes
            val indicatorAlpha by animateFloatAsState(
                targetValue = if (slotCount > 1 && (isDraggingHorizontal || activeSnapJob?.isActive == true)) 1f else 0f,
                animationSpec = tween(durationMillis = if (isDraggingHorizontal) 90 else 280),
                label = "pager_dots_alpha"
            )
            if (indicatorAlpha > 0.01f && slotCount > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 10.dp)
                        .graphicsLayer { alpha = indicatorAlpha }
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(slotCount) { idx ->
                        val active = idx == currentSlotIndex
                        Box(
                            modifier = Modifier
                                .size(if (active) 7.dp else 5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else Color.White.copy(alpha = 0.45f)
                                )
                        )
                    }
                }
            }
        }
    }
}
