package com.freelauncher.app.ui.components

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import kotlin.math.hypot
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Samsung OneUI-style continuous horizontal canvas where Home and side pages form
 * a single wide horizontal strip dragged 1:1 across the screen like a tablet canvas.
 */
@OptIn(ExperimentalFoundationApi::class)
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
    onHomeElementsConfigChanged: (com.freelauncher.app.data.models.HomeElementsConfig) -> Unit = {}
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
    val totalPageCount = if (isInfiniteLoop) 10_000 else slotCount
    val homeSlotIndex = ringSlots.indexOf("HOME").coerceAtLeast(0)

    val currentRingSlotIdx = ringSlots.indexOfFirst { slotToScreen(it) == state.currentScreen }
        .let { if (it >= 0) it else homeSlotIndex }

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
        val initialPageIndex = remember(slotCount, isInfiniteLoop) {
            if (isInfiniteLoop) {
                val midBlock = (5_000 / slotCount) * slotCount
                midBlock + currentRingSlotIdx
            } else {
                currentRingSlotIdx
            }
        }

        val pagerState = rememberPagerState(
            initialPage = initialPageIndex,
            pageCount = { totalPageCount }
        )

        // Smoothly interpolate wallpaper effects by the pager's fractional distance from Home.
        // This avoids switching blur at the start/end of a gesture, which reads as a brightness flash.
        LaunchedEffect(pagerState, ringSlots, slotCount) {
            val homeSlot = ringSlots.indexOf("HOME").coerceAtLeast(0)
            snapshotFlow {
                val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
                val wrapped = ((position - homeSlot) % slotCount + slotCount) % slotCount
                val distance = minOf(wrapped, slotCount - wrapped)
                (1f - distance.coerceAtMost(1f)).coerceIn(0f, 1f)
            }.distinctUntilChanged().collect(onHomeProximityChanged)
        }

        val flingBehavior = PagerDefaults.flingBehavior(
            state = pagerState,
            snapAnimationSpec = snapSpec
        )
        val pagerScope = rememberCoroutineScope()

        var lastReportedScreen by remember { mutableStateOf(state.currentScreen) }

        // Keep wallpaper effects tied to the visible page until the swipe settles. Using targetPage
        // flips the effect at gesture start and causes a brightness flash during the transition.
        LaunchedEffect(pagerState, ringSlots, slotCount) {
            snapshotFlow {
                val idx = Math.floorMod(pagerState.settledPage, slotCount)
                slotToScreen(ringSlots[idx]) != LauncherScreen.HOME
            }.distinctUntilChanged().collect { away ->
                onAwayFromHomeChanged(away)
            }
        }

        // Sync settled page -> ViewModel currentScreen
        LaunchedEffect(pagerState.settledPage, ringSlots) {
            val modIdx = Math.floorMod(pagerState.settledPage, slotCount)
            val settledScreen = slotToScreen(ringSlots[modIdx])
            if (state.currentScreen in ringScreens && settledScreen != state.currentScreen) {
                lastReportedScreen = settledScreen
                onScreenSettled(settledScreen)
            }
        }

        // Sync external navigation into ring screens (e.g. Home button, back handler)
        LaunchedEffect(state.currentScreen, ringSlots, isInfiniteLoop) {
            if (state.currentScreen !in ringScreens || state.currentScreen == lastReportedScreen || pagerState.isScrollInProgress) {
                return@LaunchedEffect
            }
            val targetSlotIdx = ringSlots.indexOfFirst { slotToScreen(it) == state.currentScreen }
            if (targetSlotIdx == -1) return@LaunchedEffect

            lastReportedScreen = state.currentScreen
            val curMod = Math.floorMod(pagerState.currentPage, slotCount)
            if (curMod != targetSlotIdx) {
                val targetPage = if (isInfiniteLoop) {
                    val base = pagerState.currentPage - curMod
                    val candidates = listOf(base + targetSlotIdx, base + targetSlotIdx - slotCount, base + targetSlotIdx + slotCount)
                    candidates.minByOrNull { abs(it - pagerState.currentPage) }?.coerceIn(0, totalPageCount - 1) ?: initialPageIndex
                } else {
                    targetSlotIdx
                }
                pagerState.animateScrollToPage(page = targetPage, animationSpec = snapSpec)
            }
        }

        val verticalScrollGuard = remember {
            object : NestedScrollConnection {
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    return if (abs(consumed.y) > abs(available.x) * 1.2f && abs(consumed.y) > 2f) {
                        Offset(x = available.x, y = 0f)
                    } else {
                        Offset.Zero
                    }
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    return if (abs(consumed.y) > abs(available.x) * 1.2f && abs(consumed.y) > 25f) {
                        Velocity(x = available.x, y = 0f)
                    } else {
                        Velocity.Zero
                    }
                }
            }
        }

        val axisLockModifier = Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                    val downPos = down.position
                    var lockMode = 0 // 0 = undecided, 1 = verticalLocked, 2 = horizontalPass
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val dx = change.position.x - downPos.x
                        val dy = change.position.y - downPos.y
                        val dist = hypot(dx, dy)
                        if (lockMode == 0 && dist > 8f) {
                            if (abs(dy) >= abs(dx) * 0.70f) {
                                lockMode = 1
                            } else if (abs(dx) > abs(dy) * 1.65f && abs(dx) > 16f) {
                                lockMode = 2
                            }
                        }
                        if (lockMode == 1) {
                            change.consume()
                        }
                    }
                }
            }
        }

        androidx.compose.runtime.CompositionLocalProvider(
            LocalOverscrollConfiguration provides null
        ) {
        HorizontalPager(
            state = pagerState,
            flingBehavior = flingBehavior,
            // Keep adjacent pages out of composition: widgets pages can host several expensive
            // RemoteViews trees and composing them while scrolling caused visible frame drops.
            beyondViewportPageCount = 0,
            userScrollEnabled = !scribbleState.isActive && !scribbleState.isDrawing,
            modifier = modifier.fillMaxSize()
        ) { page ->
            val slotKey = ringSlots[Math.floorMod(page, slotCount)]
            val pageScreen = slotToScreen(slotKey)
            val targetMod = Math.floorMod(pagerState.targetPage, slotCount)
            val targetScreen = slotToScreen(ringSlots[targetMod])
            val uniformModifier = if (state.uniformSwipeToHomeAnim && pagerState.currentPageOffsetFraction != 0f && targetScreen == LauncherScreen.HOME) {
                val frac = abs(pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                val progress = if (pageScreen == LauncherScreen.HOME) (1f - frac) else frac
                Modifier.graphicsLayer {
                    when (state.uniformHomeAnimStyle) {
                        "slide_up" -> {
                            translationY = if (pageScreen == LauncherScreen.HOME) size.height * (1f - progress) * 0.25f else -size.height * progress * 0.25f
                            alpha = if (pageScreen == LauncherScreen.HOME) progress else 1f - progress
                        }
                        "slide_down" -> {
                            translationY = if (pageScreen == LauncherScreen.HOME) -size.height * (1f - progress) * 0.25f else size.height * progress * 0.25f
                            alpha = if (pageScreen == LauncherScreen.HOME) progress else 1f - progress
                        }
                        "crossfade" -> {
                            alpha = if (pageScreen == LauncherScreen.HOME) progress else 1f - progress
                        }
                        else -> { // "fade_zoom"
                            val s = if (pageScreen == LauncherScreen.HOME) 0.90f + 0.10f * progress else 1f + 0.05f * progress
                            scaleX = s
                            scaleY = s
                            alpha = if (pageScreen == LauncherScreen.HOME) progress else 1f - progress
                        }
                    }
                }
            } else Modifier

            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (pageScreen != LauncherScreen.HOME) {
                            Modifier.then(axisLockModifier).nestedScroll(verticalScrollGuard)
                        } else Modifier
                    )
                    .then(uniformModifier)
            ) {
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
                        onSwipeLeftPage = {
                            pagerScope.launch {
                                val next = (pagerState.currentPage + 1).coerceAtMost(totalPageCount - 1)
                                pagerState.animateScrollToPage(next, animationSpec = snapSpec)
                            }
                        },
                        onSwipeRightPage = {
                            pagerScope.launch {
                                val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                pagerState.animateScrollToPage(prev, animationSpec = snapSpec)
                            }
                        },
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
                        onHomeElementsConfigChanged = onHomeElementsConfigChanged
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
        }
    }
}
