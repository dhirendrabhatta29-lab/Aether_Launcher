package com.freelauncher.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.zIndex
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.data.service.IconPackManager
import com.freelauncher.app.data.service.ScribbleRecognizer
import com.freelauncher.app.ui.components.ClockStyle
import com.freelauncher.app.ui.components.MinimalistClock
import com.freelauncher.app.ui.components.ScribbleSearchOverlay
import com.freelauncher.app.ui.components.getContextualGreeting
import com.freelauncher.app.ui.util.BikramSambatCalendar
import com.freelauncher.app.ui.util.DateTimeUtils
import com.freelauncher.app.ui.util.GesturalAction
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.util.LawniconGlyph
import com.freelauncher.app.ui.util.LawniconsQuickIconRegistry
import com.freelauncher.app.ui.util.ScribblePoint
import com.freelauncher.app.ui.util.ScribbleSearchState
import com.freelauncher.app.ui.util.scribbleInputHandler
import com.freelauncher.app.ui.viewmodel.LauncherScreen
import com.freelauncher.app.ui.viewmodel.LauncherUiState
import java.util.*
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: LauncherUiState,
    currentTimeFlow: kotlinx.coroutines.flow.StateFlow<Date>,
    onNavigate: (LauncherScreen) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    scribbleState: ScribbleSearchState = ScribbleSearchState(),
    onScribbleStrokeStarted: (ScribblePoint) -> Unit = {},
    onScribbleStrokeUpdated: (ScribblePoint) -> Unit = {},
    onScribbleStrokeCompleted: (List<ScribblePoint>, GesturalAction, ScribbleRecognizer) -> Unit = { _, _, _ -> },
    onClearScribble: () -> Unit = {},
    onBackspaceScribble: () -> Unit = {},
    onLaunchApp: (AppItem) -> Unit = {},
    onLongPressApp: (AppItem) -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenSearchWithQuery: (String) -> Unit = {},
    onOpenDialer: () -> Unit = {},
    onOpenClock: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onClockStyleChanged: (ClockStyle) -> Unit = {},
    onTimeCardOffsetChanged: (Float, Float) -> Unit = { _, _ -> },
    onResetTimeCardOffset: () -> Unit = {},
    onTimeCardScaleChanged: (Float) -> Unit = {},
    onClockEditModeToggled: (Boolean) -> Unit = {},
    onToggleUltraFocus: () -> Unit = {},
    onOpenMusicPlayer: () -> Unit = {},
    onTogglePlayPause: () -> Unit = {},
    onSkipNext: () -> Unit = {},
    onSkipPrevious: () -> Unit = {},
    onDismissMusicPlayer: () -> Unit = {},
    onSwipeLeftPage: () -> Unit = { if (state.showNewsFeed) onNavigate(LauncherScreen.RSS_FEED) },
    onSwipeRightPage: () -> Unit = { if (state.showTimeAway) onNavigate(LauncherScreen.TIME_AWAY) },
    onSwipeTopPage: () -> Unit = {},
    onSwipeBottomPage: () -> Unit = { onNavigate(LauncherScreen.SIX_APPS) },
    disableHorizontalSwipe: Boolean = false,
    appWidgetManager: android.appwidget.AppWidgetManager? = null,
    appWidgetHost: android.appwidget.AppWidgetHost? = null,
    onAddHomeWidget: () -> Unit = {},
    onRemoveHomeWidget: (Int) -> Unit = {},
    onResizeHomeWidgetGrid: (Int, Int, Int) -> Unit = { _, _, _ -> },
    onOpenTheming: () -> Unit = {},
    onUpdateStickyNote: (String) -> Unit = {},
    onHomeMenuBlurChanged: (Boolean) -> Unit = {},
    iconPackManager: IconPackManager? = null,
    scribbleRecognizer: ScribbleRecognizer? = null,
    onSelectScribbleCandidate: (String) -> Unit = {},
    onScribbleTouchDown: () -> Unit = {},
    onRefreshGeminiGreeting: () -> Unit = {},
    onHomeElementsConfigChanged: (com.freelauncher.app.data.models.HomeElementsConfig) -> Unit = {},
    recentsReturnTrigger: Int = 0,
    isActivePage: Boolean = true
) {
    BackHandler(enabled = isActivePage && (state.isClockEditMode || scribbleState.isActive)) {
        if (state.isClockEditMode) {
            onClockEditModeToggled(false)
        } else if (scribbleState.isActive) {
            onClearScribble()
        }
    }

    val context = androidx.compose.ui.platform.LocalContext.current

    // Use shared ViewModel recognizer when supplied so page swipes never tear down ML Kit
    val ownedRecognizer = remember(context, scribbleRecognizer) {
        if (scribbleRecognizer == null) ScribbleRecognizer(context) else null
    }
    DisposableEffect(ownedRecognizer) {
        onDispose { ownedRecognizer?.close() }
    }
    val activeScribbleRecognizer = scribbleRecognizer ?: ownedRecognizer!!

    var lastScribbleTime by remember { mutableLongStateOf(0L) }

    val dateText by produceState(
        initialValue = if (state.homeElementsConfig.useBikramSambatDate) {
            val cal = Calendar.getInstance()
            val bs = BikramSambatCalendar.adToBs(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
            val dow = DateTimeUtils.format(cal.time, "EEE")
            "$dow, ${bs.day} ${bs.monthName}"
        } else {
            DateTimeUtils.format(Calendar.getInstance().time, DateTimeUtils.Patterns.DATE_EEEE_MMMM_D)
        },
        currentTimeFlow,
        state.homeElementsConfig.useBikramSambatDate
    ) {
        currentTimeFlow.collect { time ->
            value = if (state.homeElementsConfig.useBikramSambatDate) {
                val cal = Calendar.getInstance().apply { this.time = time }
                val bs = BikramSambatCalendar.adToBs(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
                val dow = DateTimeUtils.format(time, "EEE")
                "$dow, ${bs.day} ${bs.monthName}"
            } else {
                DateTimeUtils.format(time, DateTimeUtils.Patterns.DATE_EEEE_MMMM_D)
            }
        }
    }
    
    val greetingText by produceState(
        initialValue = when (state.customGreeting) {
            "auto" -> getContextualGreeting(Calendar.getInstance())
            "literary" -> com.freelauncher.app.data.service.GeminiService.getOfflineLiteraryGreeting()
            "gemini_ai" -> state.cachedGeminiGreeting.ifBlank {
                com.freelauncher.app.data.service.GeminiService.getOfflineLiteraryGreeting()
            }
            else -> state.customGreeting
        },
        currentTimeFlow, state.customGreeting, state.cachedGeminiGreeting
    ) {
        when (state.customGreeting) {
            "auto" -> {
                currentTimeFlow.collect { timeVal ->
                    value = getContextualGreeting(Calendar.getInstance().apply { time = timeVal })
                }
            }
            "literary" -> {
                currentTimeFlow.collect { timeVal ->
                    value = com.freelauncher.app.data.service.GeminiService.getOfflineLiteraryGreeting(
                        Calendar.getInstance().apply { time = timeVal }
                    )
                }
            }
            "gemini_ai" -> {
                value = state.cachedGeminiGreeting.ifBlank {
                    com.freelauncher.app.data.service.GeminiService.getOfflineLiteraryGreeting()
                }
            }
            else -> {
                value = state.customGreeting
            }
        }
    }

    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    // Realtime draggable coordinates for the Time Card
    var localOffsetX by remember(state.timeCardOffsetX) { mutableFloatStateOf(state.timeCardOffsetX) }
    var localOffsetY by remember(state.timeCardOffsetY) { mutableFloatStateOf(state.timeCardOffsetY) }
    var isDraggingCard by remember { mutableStateOf(value = false) }

    // Clock swipe tracking in Edit Mode (Style carousel)
    var clockSwipeAccumulator by remember { mutableFloatStateOf(0f) }
    val allClockStyles = remember { ClockStyle.entries.toList() }
    val currentStyleIndex = allClockStyles.indexOf(state.clockStyle).coerceAtLeast(0)
    val latestStyleIndex by rememberUpdatedState(currentStyleIndex)

    val isEditMode = state.isClockEditMode
    val rawClockAnimScale by animateFloatAsState(
        targetValue = state.timeCardScale * (if (isDraggingCard) 1.06f else if (isEditMode) 1.02f else 1f),
        animationSpec = spring(),
        label = "clock_edit_scale",
    )
    val clockAnimScale = if (isLandscape) rawClockAnimScale.coerceAtMost(0.85f) else rawClockAnimScale

    // Active edit tab state in edit mode (0: Style, 1: Resize)
    var editTab by remember { mutableIntStateOf(0) }

    // System handles adaptive LTPO refresh rate natively

    val density = androidx.compose.ui.platform.LocalDensity.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }

    var clockAnchorBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var pulldownProgress by remember { mutableFloatStateOf(0f) }
    var pulldownLabel by remember { mutableStateOf("") }
    var showHomeLongPressMenu by remember { mutableStateOf(false) }

    // Back (button / gesture) dismisses the long-press menu first instead of being swallowed
    BackHandler(enabled = showHomeLongPressMenu) {
        showHomeLongPressMenu = false
    }

    var isEditingSticky by remember { mutableStateOf(false) }
    var stickyDraft by remember(state.homeStickyNoteText) { mutableStateOf(state.homeStickyNoteText) }
    val stickyFocusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val stickyKeyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    val stickySyncScope = rememberCoroutineScope()
    fun saveAndCloseSticky() {
        if (isEditingSticky) {
            val saved = stickyDraft.trim()
            onUpdateStickyNote(saved)
            stickySyncScope.launch {
                com.freelauncher.app.data.service.StickyNoteFileSync.writeToLinkedFile(context, saved)
            }
            stickyFocusManager.clearFocus()
            stickyKeyboard?.hide()
            isEditingSticky = false
        }
    }

    BackHandler(enabled = isEditingSticky) {
        saveAndCloseSticky()
    }

    val homeMenuBlurDp by animateDpAsState(
        targetValue = if (showHomeLongPressMenu || isEditingSticky) 22.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 340f),
        label = "home_menu_blur"
    )

    // Engage window live blur for Home Long-Press Menu or Sticky Note Popup
    LaunchedEffect(showHomeLongPressMenu, isEditingSticky) {
        onHomeMenuBlurChanged(showHomeLongPressMenu || isEditingSticky)
    }
    DisposableEffect(Unit) {
        onDispose { onHomeMenuBlurChanged(false) }
    }

    val homeScope = rememberCoroutineScope()
    var lastEmptyTapMs by remember { mutableLongStateOf(0L) }

    // Subtle radial tap-origin screen-off collapse
    val sleepCollapseProgress = remember { androidx.compose.animation.core.Animatable(0f) }
    var sleepTapOrigin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Unspecified) }

    // iOS-style Recents -> Home focus-in animation (subtle 0.92x -> 1.0x spring + 14dp -> 0dp icon focus)
    val recentsFocusProgress = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(recentsReturnTrigger) {
        if (recentsReturnTrigger > 0) {
            val animScale = try {
                android.provider.Settings.Global.getFloat(
                    context.contentResolver,
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                )
            } catch (_: Throwable) { 1f }
            if (animScale > 0f) {
                recentsFocusProgress.snapTo(1f)
                recentsFocusProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = com.freelauncher.app.ui.util.AetherMotion.spatialSpring(
                        dampingRatio = 0.88f,
                        stiffness = 420f
                    )
                )
            } else {
                recentsFocusProgress.snapTo(0f)
            }
        }
    }
    val recentsFocusT = recentsFocusProgress.value
    val recentsFocusBlurDp = (14f * recentsFocusT).dp

    Box(modifier = modifier.fillMaxSize()) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (homeMenuBlurDp > 0.5.dp) Modifier.blur(homeMenuBlurDp) else Modifier)
            .then(
                if (recentsFocusBlurDp > 0.5.dp) {
                    Modifier.blur(
                        radius = recentsFocusBlurDp,
                        edgeTreatment = androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded
                    )
                } else Modifier
            )
            .graphicsLayer {
                if (recentsFocusT > 0.002f) {
                    val s = 1f - 0.08f * recentsFocusT
                    scaleX = s
                    scaleY = s
                    alpha = (1f - 0.30f * recentsFocusT).coerceIn(0f, 1f)
                }
            }
            .displayCutoutPadding()
            .navigationBarsPadding()
            .pointerInput(isEditMode, scribbleState.isActive, state.enableRootDoubleTapSleep) {
                detectTapGestures(
                    onTap = { tapOffset ->
                        val now = System.currentTimeMillis()
                        if (showHomeLongPressMenu) {
                            showHomeLongPressMenu = false
                        } else if (isEditMode) {
                            onClockEditModeToggled(false)
                        } else if (scribbleState.isActive) {
                            onClearScribble()
                        } else if (state.enableRootDoubleTapSleep) {
                            if (now - lastEmptyTapMs in 40L..340L) {
                                lastEmptyTapMs = 0L
                                LauncherHaptics.playClick(context)
                                sleepTapOrigin = tapOffset
                                homeScope.launch {
                                    sleepCollapseProgress.snapTo(0f)
                                    sleepCollapseProgress.animateTo(
                                        targetValue = 1f,
                                        animationSpec = com.freelauncher.app.ui.util.AetherMotion.exitTween(230)
                                    )
                                    com.freelauncher.app.ui.util.RootPowerToolkit.sleepScreenBiometricSafe(context)
                                    kotlinx.coroutines.delay(240L)
                                    sleepCollapseProgress.snapTo(0f)
                                }
                            } else {
                                lastEmptyTapMs = now
                            }
                        }
                    },
                    onLongPress = {
                        val now = System.currentTimeMillis()
                        val isDrawingOrRecent = scribbleState.isDrawing || scribbleState.isActive || (now - lastScribbleTime < 800L)
                        if (!isEditMode && !isDrawingOrRecent) {
                            LauncherHaptics.playLongPress(context)
                            showHomeLongPressMenu = true
                        }
                    }
                )
            }
            .scribbleInputHandler(
                enabled = isActivePage && !isEditMode && !showHomeLongPressMenu && !isEditingSticky,
                screenWidthPx = screenWidthPx,
                scribbleEnabled = state.enableScribbleSearch,
                isResultViewActive = scribbleState.isActive,
                smartSwipeFilter = state.scribbleTunerConfig.smartSwipeFilter,
                scribbleZoneTopPx = screenHeightPx * state.scribbleZoneTopRatio,
                enableSplitNotificationSwipe = state.enableSplitNotificationSwipe,
                notificationSplitRatio = state.notificationSplitRatio,
                clockAnchorBounds = clockAnchorBounds,
                hasPendingStrokes = scribbleState.strokes.isNotEmpty(),
                allowHorizontalPagerPassThrough = disableHorizontalSwipe,
                onRealtimePulldownProgress = { startX, progress ->
                    pulldownProgress = progress
                    pulldownLabel = if (startX < screenWidthPx * state.notificationSplitRatio) {
                        "Notifications"
                    } else {
                        "Control Centre"
                    }
                },
                onRealtimePulldownTrigger = { startX ->
                    if (startX < screenWidthPx * state.notificationSplitRatio) {
                        com.freelauncher.app.ui.util.SystemPanelHelper.expandNotificationsPanel(context)
                    } else {
                        com.freelauncher.app.ui.util.SystemPanelHelper.expandQuickSettingsPanel(context)
                    }
                },
                onRealtimePulldownEnd = {
                    pulldownProgress = 0f
                },
                onClockAnchorSwipe = { swipeAction ->
                    onClearScribble()
                    when (swipeAction) {
                        GesturalAction.SWIPE_LEFT -> onSwipeLeftPage()
                        GesturalAction.SWIPE_RIGHT -> onSwipeRightPage()
                        GesturalAction.SWIPE_UP -> onSwipeBottomPage()
                        GesturalAction.SWIPE_DOWN -> onSwipeTopPage()
                        else -> {}
                    }
                },
                onTouchDown = onScribbleTouchDown,
                onStrokeStarted = { pt ->
                    if (state.enableScribbleSearch) {
                        lastScribbleTime = System.currentTimeMillis()
                        onScribbleStrokeStarted(pt)
                    }
                },
                onStrokeUpdated = { pt ->
                    if (state.enableScribbleSearch) {
                        lastScribbleTime = System.currentTimeMillis()
                        onScribbleStrokeUpdated(pt)
                    }
                },
                onStrokeCompleted = { completedPoints, action ->
                    lastScribbleTime = System.currentTimeMillis()
                    if (completedPoints.isNotEmpty()) {
                        when (action) {
                            GesturalAction.SWIPE_UP -> {
                                onClearScribble()
                                onSwipeBottomPage()
                            }
                            GesturalAction.SWIPE_DOWN -> {
                                onClearScribble()
                                if (state.enableSwipeDownSearch) {
                                    onOpenSearch()
                                } else {
                                    onSwipeTopPage()
                                }
                            }
                            GesturalAction.SWIPE_LEFT -> {
                                if (scribbleState.isActive) {
                                    onBackspaceScribble()
                                } else {
                                    onClearScribble()
                                    onSwipeLeftPage()
                                }
                            }
                            GesturalAction.SWIPE_RIGHT -> {
                                onClearScribble()
                                if (!scribbleState.isActive) onSwipeRightPage()
                            }
                            GesturalAction.HANDWRITING_STROKE -> {
                                if (state.enableScribbleSearch) {
                                    onScribbleStrokeCompleted(completedPoints, action, activeScribbleRecognizer)
                                } else {
                                    onClearScribble()
                                }
                            }
                            GesturalAction.NONE -> {
                                if (scribbleState.strokes.isEmpty()) {
                                    onClearScribble()
                                }
                            }
                        }
                    } else if (scribbleState.isActive) {
                        when (action) {
                            GesturalAction.SWIPE_UP,
                            GesturalAction.SWIPE_DOWN,
                            GesturalAction.SWIPE_LEFT,
                            GesturalAction.SWIPE_RIGHT -> {
                                onClearScribble()
                            }
                            else -> { /* List scroll or tap inside results */ }
                        }
                    } else {
                        onClearScribble()
                    }
                }
            )
            .testTag("home_screen_root")
    ) {
        // Edge gesture hints when not editing or searching (Only shown if gesture hints setting is enabled)
        if (!isEditMode && !scribbleState.isActive && state.showGestureHints) {
            // Left hint: Time Away Screen
            if (state.showTimeAway) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 6.dp)
                        .width(3.dp)
                        .height(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f))
                )
            }
            // Right hint: News Feed
            if (state.showNewsFeed) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 6.dp)
                        .width(3.dp)
                        .height(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f))
                )
            }
        }

        // Single Sleek Floating Bottom Edit Dock (keeps the entire top of Home 100% open and uncluttered!)
        if (isEditMode) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                border = androidx.compose.foundation.BorderStroke(
                    0.85.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                ),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .zIndex(20f)
                    .testTag("clock_edit_mode_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = state.homeElementsConfig.freeGridEnabled,
                        onClick = {
                            LauncherHaptics.playClick(context)
                            onHomeElementsConfigChanged(
                                state.homeElementsConfig.copy(freeGridEnabled = !state.homeElementsConfig.freeGridEnabled)
                            )
                        },
                        label = { Text("Free Grid", fontSize = 11.5.sp, fontWeight = FontWeight.Medium) },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.height(34.dp)
                    )
                    FilledTonalButton(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            onAddHomeWidget()
                        },
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Widget", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Widget", fontSize = 11.5.sp)
                    }
                    IconButton(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            onResetTimeCardOffset()
                            onHomeElementsConfigChanged(
                                state.homeElementsConfig.copy(
                                    clockPosX = 0.50f,
                                    clockPosY = 0.22f,
                                    datePosX = 0.50f,
                                    datePosY = 0.32f,
                                    weatherPosX = 0.50f,
                                    weatherPosY = 0.38f,
                                    greetingPosX = 0.50f,
                                    greetingPosY = 0.48f,
                                    quickActionsPosX = 0.50f,
                                    quickActionsPosY = 0.74f
                                )
                            )
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            Icons.Outlined.RestartAlt,
                            contentDescription = "Reset layout",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Button(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            onClockEditModeToggled(false)
                        },
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp).testTag("exit_clock_edit_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Done", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Main Hero Elements: Detached 6x12 Free-Placement Grid OR Classic Centered Stack
        if ((!state.hideEverythingOnHome && !scribbleState.isActive) || isEditMode) {
            val elCfg = state.homeElementsConfig

            val clockElement: @Composable () -> Unit = {
                if (elCfg.showClock) {
                    Box(
                        modifier = Modifier
                            .offset(y = elCfg.clockOffsetYDp.dp)
                            .graphicsLayer { alpha = if (elCfg.showClock) elCfg.clockOpacity else 0.3f }
                            .onGloballyPositioned { coords ->
                                val next = coords.boundsInRoot()
                                val prev = clockAnchorBounds
                                if (prev == null ||
                                    abs(next.left - prev.left) > 2f ||
                                    abs(next.top - prev.top) > 2f ||
                                    abs(next.width - prev.width) > 2f ||
                                    abs(next.height - prev.height) > 2f
                                ) {
                                    clockAnchorBounds = next
                                }
                            }
                            .scale(clockAnimScale * elCfg.clockScale)
                            .clip(RoundedCornerShape(28.dp))
                            .then(
                                if (isEditMode && !elCfg.freeGridEnabled) {
                                    Modifier
                                        .background(
                                            if (isDraggingCard)
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                            else
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        )
                                        .border(
                                            if (isDraggingCard) 2.5.dp else 1.5.dp,
                                            MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(28.dp)
                                        )
                                        .padding(vertical = 12.dp, horizontal = 16.dp)
                                } else {
                                    when (state.clockBackgroundStyle) {
                                        "solid" -> Modifier
                                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f), RoundedCornerShape(28.dp))
                                            .padding(vertical = 14.dp, horizontal = 22.dp)
                                        "material3" -> Modifier
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f))
                                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(28.dp))
                                            .padding(vertical = 14.dp, horizontal = 22.dp)
                                        "blur" -> Modifier
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .border(0.9.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(28.dp))
                                            .padding(vertical = 14.dp, horizontal = 22.dp)
                                        "frosted" -> Modifier
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(28.dp))
                                            .padding(vertical = 14.dp, horizontal = 22.dp)
                                        "liquid" -> Modifier
                                            .background(
                                                Brush.linearGradient(
                                                    colors = listOf(
                                                        Color.White.copy(alpha = 0.24f),
                                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                                                        Color.White.copy(alpha = 0.10f)
                                                    )
                                                )
                                            )
                                            .border(
                                                1.2.dp,
                                                Brush.linearGradient(
                                                    colors = listOf(
                                                        Color.White.copy(alpha = 0.55f),
                                                        Color.White.copy(alpha = 0.12f),
                                                        Color.White.copy(alpha = 0.35f)
                                                    )
                                                ),
                                                RoundedCornerShape(28.dp)
                                            )
                                            .padding(vertical = 14.dp, horizontal = 22.dp)
                                        else -> Modifier.padding(vertical = 6.dp, horizontal = 8.dp)
                                    }
                                }
                            )
                            .pointerInput(isEditMode, elCfg.freeGridEnabled) {
                                if (isEditMode && !elCfg.freeGridEnabled) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { clockSwipeAccumulator = 0f },
                                        onDragEnd = {
                                            val swipeThreshold = 50f
                                            if (clockSwipeAccumulator < -swipeThreshold) {
                                                val nextIndex = (latestStyleIndex + 1) % allClockStyles.size
                                                onClockStyleChanged(allClockStyles[nextIndex])
                                            } else if (clockSwipeAccumulator > swipeThreshold) {
                                                val prevIndex = if ((latestStyleIndex - 1) < 0) allClockStyles.size - 1 else latestStyleIndex - 1
                                                onClockStyleChanged(allClockStyles[prevIndex])
                                            }
                                            clockSwipeAccumulator = 0f
                                        }
                                    ) { change, dragAmount ->
                                        change.consume()
                                        clockSwipeAccumulator += dragAmount
                                    }
                                }
                            }
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { if (!isEditMode) onOpenClock() },
                                onLongClick = { onClockEditModeToggled(true) }
                            )
                            .testTag("minimalist_clock_container"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            MinimalistClock(
                                timeFlow = currentTimeFlow,
                                clockStyle = state.clockStyle,
                                modifier = Modifier.testTag("minimalist_clock")
                            )
                        }
                    }
                }
            }

            val upcomingHomeEvents by produceState<List<com.freelauncher.app.ui.util.BsCalendarEvent>>(
                initialValue = emptyList(),
                dateText
            ) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    BikramSambatCalendar.queryUpcomingEvents(context, limit = 8)
                        .distinctBy { it.title.trim().lowercase(java.util.Locale.ROOT) }
                        .take(3)
                }
            }
            var dateSlideIndex by remember { mutableIntStateOf(0) }
            LaunchedEffect(upcomingHomeEvents, isEditMode) {
                if (upcomingHomeEvents.isEmpty() || isEditMode) {
                    dateSlideIndex = 0
                    return@LaunchedEffect
                }
                while (true) {
                    kotlinx.coroutines.delay(14_000L)
                    dateSlideIndex = if (dateSlideIndex == 0) 1 else 0
                }
            }
            val dateElement: @Composable () -> Unit = {
                if (elCfg.showDate) {
                    val showEventsSlide = dateSlideIndex == 1 && upcomingHomeEvents.isNotEmpty()
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .scale((clockAnimScale * elCfg.dateScale).coerceIn(0.6f, 1.5f))
                    ) {
                        AnimatedContent(
                            targetState = showEventsSlide,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                            label = "home_date_events_slide"
                        ) { isEvents ->
                            if (!isEvents) {
                                Text(
                                    text = dateText,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Normal,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (elCfg.showDate) 0.92f else 0.3f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .combinedClickable(
                                            onClick = {
                                                if (!isEditMode) {
                                                    if (upcomingHomeEvents.isNotEmpty()) {
                                                        LauncherHaptics.playTick(context)
                                                        dateSlideIndex = 1
                                                    } else {
                                                        onOpenCalendar()
                                                    }
                                                }
                                            },
                                            onLongClick = {
                                                if (!isEditMode) {
                                                    LauncherHaptics.playTick(context)
                                                    val nextBs = !elCfg.useBikramSambatDate
                                                    onHomeElementsConfigChanged(elCfg.copy(useBikramSambatDate = nextBs))
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        if (nextBs) "Switched to Bikram Sambat Date" else "Switched to Gregorian Date",
                                                        android.widget.Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        )
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("home_date_text")
                                )
                            } else {
                                val timeFmt = remember { java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()) }
                                val todayStartMs = remember {
                                    Calendar.getInstance().apply {
                                        set(Calendar.HOUR_OF_DAY, 0)
                                        set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }.timeInMillis
                                }
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .combinedClickable(
                                            onClick = {
                                                if (!isEditMode) {
                                                    LauncherHaptics.playTick(context)
                                                    dateSlideIndex = 0
                                                }
                                            },
                                            onLongClick = {
                                                if (!isEditMode) onOpenCalendar()
                                            }
                                        )
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .widthIn(max = 260.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    upcomingHomeEvents.take(2).forEach { ev ->
                                        val evCal = Calendar.getInstance().apply {
                                            timeInMillis = ev.startMillis
                                            set(Calendar.HOUR_OF_DAY, 0)
                                            set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0)
                                            set(Calendar.MILLISECOND, 0)
                                        }
                                        val daysAway = ((evCal.timeInMillis - todayStartMs) / 86_400_000L).toInt().coerceAtLeast(0)
                                        val whenLabel = when (daysAway) {
                                            0 -> if (ev.allDay) "Today" else timeFmt.format(Date(ev.startMillis))
                                            1 -> "Tomorrow"
                                            else -> "${ev.bsDate.shortMonthName} ${ev.bsDate.day}"
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = ev.title,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f),
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Text(
                                                text = whenLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val weatherBatteryElement: @Composable () -> Unit = {
                if (state.showWeatherBatteryGlance && (elCfg.showWeatherPart || elCfg.showBatteryPart)) {
                    val batteryStr = if (state.isBatteryCharging) "⚡ ${state.batteryLevel}%" else "${state.batteryLevel}%"
                    val weatherPart = state.weatherText ?: if (state.temperatureUnit == "C") "22°C Clear" else "72°F Clear"
                    val topCue = remember(state.batteryLevel, state.isBatteryCharging, weatherPart, upcomingHomeEvents) {
                        com.freelauncher.app.ui.util.DynamicZoneEngine.resolveTopCue(
                            context = context,
                            batteryPercent = state.batteryLevel,
                            isCharging = state.isBatteryCharging,
                            weatherSummary = if (elCfg.showWeatherPart) weatherPart else null,
                            upcomingEvents = upcomingHomeEvents
                        )
                    }
                    val glanceText = if (topCue.kind == com.freelauncher.app.ui.util.DynamicZoneEngine.CueKind.ALARM ||
                        topCue.kind == com.freelauncher.app.ui.util.DynamicZoneEngine.CueKind.EVENT
                    ) {
                        topCue.text
                    } else {
                        listOfNotNull(
                            if (elCfg.showWeatherPart) weatherPart else null,
                            if (elCfg.showBatteryPart) batteryStr else null
                        ).joinToString(" • ")
                    }

                    val wbStyleMod = when (elCfg.weatherBatteryStyle) {
                        "pill" -> Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                        "frosted" -> Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                        else -> Modifier
                    }

                    Text(
                        text = glanceText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.5.sp,
                            fontSize = 13.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (state.showWeatherBatteryGlance) 0.88f else 0.3f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .scale((clockAnimScale * elCfg.weatherBatteryScale).coerceIn(0.6f, 1.5f))
                            .then(wbStyleMod)
                            .testTag("home_weather_battery_glance")
                    )
                }
            }

            val quickActionsElement: @Composable () -> Unit = {
                if (state.homeQuickIconKeys.isNotEmpty() && (!isEditMode || elCfg.freeGridEnabled)) {
                    val whatsappApp = remember(state.installedApps) {
                        state.installedApps.find { it.packageName == "com.whatsapp" || it.packageName == "com.whatsapp.w4b" || it.label.equals("whatsapp", ignoreCase = true) }
                    }
                    val cameraApp = remember(state.installedApps) {
                        state.installedApps.find { it.packageName.contains("camera") || it.label.equals("camera", ignoreCase = true) }
                    }
                    var isTorchOn by remember { mutableStateOf(false) }

                    @Composable
                    fun QuickActionIconItem(key: String, modifier: Modifier = Modifier) {
                        val customApp = remember(key, state.installedApps) {
                            if (key.startsWith("app:")) {
                                val pkg = key.removePrefix("app:")
                                state.installedApps.find { it.packageName == pkg }
                            } else null
                        }
                        val (iconVec, contentDesc) = when (key) {
                            "music" -> Icons.Outlined.MusicNote to "Music"
                            "phone" -> Icons.Outlined.Call to "Phone"
                            "camera" -> Icons.Outlined.CameraAlt to "Camera"
                            "messages" -> Icons.AutoMirrored.Outlined.Chat to "Messages"
                            "calendar" -> Icons.Outlined.CalendarToday to "Calendar"
                            "torch" -> Icons.Outlined.FlashlightOn to "Torch"
                            "settings" -> Icons.Outlined.Settings to "Settings"
                            else -> Icons.Outlined.MusicNote to (customApp?.label ?: key)
                        }
                        val onActionClick: () -> Unit = {
                            LauncherHaptics.playClick(context)
                            if (customApp != null) {
                                onLaunchApp(customApp)
                            } else when (key) {
                                "music" -> onOpenMusicPlayer()
                                "phone" -> onOpenDialer()
                                "camera" -> {
                                    if (cameraApp != null) onLaunchApp(cameraApp)
                                    else try {
                                        context.startActivity(android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) })
                                    } catch (_: Exception) { onOpenSearch() }
                                }
                                "messages" -> {
                                    if (whatsappApp != null) onLaunchApp(whatsappApp)
                                    else try {
                                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_MAIN).apply { addCategory(android.content.Intent.CATEGORY_APP_MESSAGING); addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) })
                                    } catch (_: Exception) { onOpenSearch() }
                                }
                                "calendar" -> onOpenCalendar()
                                "torch" -> {
                                    try {
                                        val cm = context.getSystemService(android.content.Context.CAMERA_SERVICE) as? android.hardware.camera2.CameraManager
                                        val camId = cm?.cameraIdList?.firstOrNull()
                                        if (camId != null) {
                                            isTorchOn = !isTorchOn
                                            cm.setTorchMode(camId, isTorchOn)
                                        }
                                    } catch (_: Exception) {}
                                }
                                "settings" -> onOpenSettings()
                            }
                        }

                        val pillBgModifier = when (state.homeQuickIconsStyle) {
                            "none" -> Modifier
                            "solid" -> Modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f), CircleShape).border(0.9.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), CircleShape)
                            "material3" -> Modifier.background(MaterialTheme.colorScheme.primaryContainer, CircleShape).border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape)
                            "blur" -> Modifier.background(Color.White.copy(alpha = 0.16f), CircleShape).border(0.9.dp, Color.White.copy(alpha = 0.34f), CircleShape)
                            "liquid" -> Modifier
                                .background(Brush.linearGradient(colors = listOf(Color.White.copy(alpha = 0.28f), MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f), Color.White.copy(alpha = 0.12f))), CircleShape)
                                .border(1.1.dp, Brush.linearGradient(colors = listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.35f))), CircleShape)
                            else -> Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), CircleShape).border(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), CircleShape)
                        }

                        val quickSizeDp = state.homeQuickIconsSizeDp.coerceIn(28, 56)
                        val iconGlyphColor = when {
                            key == "torch" && isTorchOn -> MaterialTheme.colorScheme.primary
                            state.homeQuickIconsStyle == "material3" -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.90f)
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = modifier
                                .size(quickSizeDp.dp)
                                .clip(CircleShape)
                                .then(pillBgModifier)
                                .combinedClickable(
                                    enabled = !isEditMode,
                                    onClick = onActionClick,
                                    onLongClick = {
                                        if (customApp != null) {
                                            LauncherHaptics.playLongPress(context)
                                            try {
                                                val infoIntent = android.content.Intent(
                                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                    android.net.Uri.fromParts("package", customApp.packageName, null)
                                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                context.startActivity(infoIntent)
                                            } catch (_: Exception) {
                                            }
                                        }
                                    }
                                )
                                .testTag("home_quick_icon_$key")
                        ) {
                            val lookupKey = if (key.startsWith("app:")) key.removePrefix("app:") else key
                            val lawnicon = remember(lookupKey) {
                                LawniconsQuickIconRegistry.resolve(context, lookupKey)
                            }
                            if (lawnicon != null) {
                                LawniconGlyph(
                                    iconData = lawnicon,
                                    tint = iconGlyphColor,
                                    modifier = Modifier.size((quickSizeDp * 0.54f).dp)
                                )
                            } else {
                                val quickIconVec = if (key.startsWith("app:")) resolveQuickActionIconForApp(customApp, lookupKey) else iconVec
                                Icon(imageVector = quickIconVec, contentDescription = contentDesc, tint = iconGlyphColor, modifier = Modifier.size((quickSizeDp * 0.47f).dp))
                            }
                        }
                    }

                    val keys = state.homeQuickIconKeys
                    val quickSizeDp = state.homeQuickIconsSizeDp.coerceIn(28, 56)
                    val colGap = elCfg.quickActionsSpacingDp.dp
                    val rowGap = elCfg.quickActionsRowGapDp.dp
                    val containerMod = Modifier
                        .scale(clockAnimScale.coerceAtMost(1.1f))
                        .graphicsLayer { alpha = elCfg.quickActionsOpacity }
                        .padding(vertical = 4.dp)

                    when (elCfg.quickActionsLayoutStyle) {
                        "circular" -> {
                            val n = keys.size
                            val radiusDp = (quickSizeDp * 0.9f + n * 4f + elCfg.quickActionsSpacingDp).coerceIn(48f, 128f)
                            val boxSizeDp = (radiusDp * 2f + quickSizeDp + 8f).dp
                            val radiusPx = with(density) { radiusDp.dp.toPx() }
                            Box(
                                modifier = containerMod.size(boxSizeDp),
                                contentAlignment = Alignment.Center
                            ) {
                                keys.forEachIndexed { idx, key ->
                                    val angle = (2.0 * Math.PI * idx / n.coerceAtLeast(1)) - (Math.PI / 2.0)
                                    val xPx = (radiusPx * kotlin.math.cos(angle)).roundToInt()
                                    val yPx = (radiusPx * kotlin.math.sin(angle)).roundToInt()
                                    QuickActionIconItem(
                                        key = key,
                                        modifier = Modifier.offset { IntOffset(xPx, yPx) }
                                    )
                                }
                            }
                        }
                        "butterfly" -> {
                            val half = (keys.size + 1) / 2
                            val leftWing = keys.take(half)
                            val rightWing = keys.drop(half)
                            Row(
                                modifier = containerMod,
                                horizontalArrangement = Arrangement.spacedBy((elCfg.quickActionsSpacingDp * 2 + 12).dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(rowGap),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    leftWing.chunked(2).forEachIndexed { rIdx, pair ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(colGap),
                                            modifier = Modifier.padding(end = if (rIdx % 2 == 1) 10.dp else 0.dp)
                                        ) {
                                            pair.forEach { QuickActionIconItem(it) }
                                        }
                                    }
                                }
                                if (rightWing.isNotEmpty()) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(rowGap),
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        rightWing.chunked(2).forEachIndexed { rIdx, pair ->
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(colGap),
                                                modifier = Modifier.padding(start = if (rIdx % 2 == 1) 10.dp else 0.dp)
                                            ) {
                                                pair.forEach { QuickActionIconItem(it) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        "arc" -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(rowGap),
                                modifier = containerMod
                            ) {
                                keys.chunked(6).forEach { rowKeys ->
                                    val mid = (rowKeys.size - 1) / 2f
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(colGap),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(bottom = 12.dp)
                                    ) {
                                        rowKeys.forEachIndexed { i, key ->
                                            val distFromCenter = kotlin.math.abs(i - mid)
                                            val yDrop = (distFromCenter * distFromCenter * 4.5f).dp
                                            QuickActionIconItem(
                                                key = key,
                                                modifier = Modifier.offset(y = yDrop)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        "diamond" -> {
                            val rows = buildList {
                                var cursor = 0
                                val pattern = listOf(1, 3, 5, 3, 1)
                                var pIdx = 0
                                while (cursor < keys.size) {
                                    val takeCount = pattern[pIdx % pattern.size].coerceAtMost(keys.size - cursor)
                                    add(keys.subList(cursor, cursor + takeCount))
                                    cursor += takeCount
                                    pIdx++
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(rowGap),
                                modifier = containerMod
                            ) {
                                rows.forEach { rowKeys ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(colGap),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        rowKeys.forEach { QuickActionIconItem(it) }
                                    }
                                }
                            }
                        }
                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(rowGap),
                                modifier = containerMod
                            ) {
                                keys.chunked(6).forEach { rowKeys ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(colGap),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        rowKeys.forEach { QuickActionIconItem(it) }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val greetingElement: @Composable () -> Unit = {
                if (elCfg.showGreeting) {
                    val canTapGeminiGreeting = state.customGreeting == "gemini_ai" && !isEditMode
                    val greetBgMod = when (elCfg.greetingStyle) {
                        "pill" -> Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)).padding(horizontal = 12.dp, vertical = 4.dp)
                        "frosted" -> Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f)).border(0.8.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 4.dp)
                        else -> Modifier
                    }
                    val greetFontStyle = if (elCfg.greetingStyle == "italic") androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal

                    val greetClipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .scale((clockAnimScale * elCfg.greetingScale).coerceIn(0.6f, 1.5f))
                                .graphicsLayer { alpha = if (elCfg.showGreeting) elCfg.greetingOpacity else 0.3f }
                                .then(greetBgMod)
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (canTapGeminiGreeting) {
                                            LauncherHaptics.playClick(context)
                                            onRefreshGeminiGreeting()
                                        }
                                    },
                                    onLongClick = {
                                        if (greetingText.isNotBlank()) {
                                            LauncherHaptics.playTick(context)
                                            greetClipboard.setText(androidx.compose.ui.text.AnnotatedString(greetingText))
                                            android.widget.Toast.makeText(context, "Greeting copied", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            AnimatedContent(
                                targetState = greetingText,
                                transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(220)) },
                                label = "home_greeting_crossfade"
                            ) { targetGreeting ->
                                Text(
                                    text = targetGreeting,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Light,
                                        fontStyle = greetFontStyle,
                                        letterSpacing = 1.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.testTag("contextual_greeting_text")
                                )
                            }
                            if (canTapGeminiGreeting && state.isRefreshingGeminiGreeting) {
                                CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.4.dp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (state.showTimeAway && state.hasUsagePermission && state.timeAwayStats != null) {
                            val todayMins = state.timeAwayStats.todayScreenTimeMinutes
                            val hrs = todayMins / 60
                            val mins = todayMins % 60
                            val timeFormatted = if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
                            Text(
                                text = "$timeFormatted screen time today",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.scale(clockAnimScale.coerceAtMost(1.1f)).testTag("home_phone_free_today_text")
                            )
                        }
                    }
                }
            }

            if (elCfg.freeGridEnabled) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    val canvasWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
                    val canvasHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
                    var activeCenterGuide by remember { mutableStateOf(false) }

                    if (isEditMode) {
                        val dotColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.22f)
                        val guideColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                            // High-precision 12x24 micro-dot grid across full usable canvas
                            val cols = 12
                            val rows = 24
                            val rPx = 1.2.dp.toPx()
                            for (c in 1 until cols) {
                                val cx = size.width * (c / cols.toFloat())
                                for (r in 1 until rows) {
                                    val cy = size.height * (r / rows.toFloat())
                                    drawCircle(
                                        color = dotColor,
                                        radius = if (c == cols / 2 && r % 2 == 0) rPx * 1.45f else rPx,
                                        center = androidx.compose.ui.geometry.Offset(cx, cy)
                                    )
                                }
                            }
                            if (activeCenterGuide) {
                                drawLine(
                                    color = guideColor,
                                    start = androidx.compose.ui.geometry.Offset(size.width * 0.5f, 0f),
                                    end = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                        }
                    }

                    @Composable
                    fun FreeSlot(
                        tag: String,
                        normX: Float,
                        normY: Float,
                        onMoved: (Float, Float) -> Unit,
                        slotContent: @Composable () -> Unit
                    ) {
                        var dragX by remember(normX) { mutableFloatStateOf(normX) }
                        var dragY by remember(normY) { mutableFloatStateOf(normY) }
                        var isDraggingSlot by remember { mutableStateOf(false) }

                        Box(
                            modifier = Modifier
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                                    val maxW = canvasWidthPx.roundToInt().coerceAtLeast(placeable.width + 16)
                                    val maxH = canvasHeightPx.roundToInt().coerceAtLeast(placeable.height + 32)
                                    val x = (dragX * maxW - placeable.width / 2f).roundToInt()
                                        .coerceIn(8, (maxW - placeable.width - 8).coerceAtLeast(8))
                                    val y = (dragY * maxH - placeable.height / 2f).roundToInt()
                                        .coerceIn(20, (maxH - placeable.height - 20).coerceAtLeast(20))
                                    layout(placeable.width, placeable.height) {
                                        placeable.placeRelative(x, y)
                                    }
                                }
                                .then(
                                    if (isEditMode) {
                                        Modifier
                                            .border(
                                                width = if (isDraggingSlot) 1.5.dp else 0.75.dp,
                                                color = MaterialTheme.colorScheme.primary.copy(
                                                    alpha = if (isDraggingSlot) 0.90f else 0.34f
                                                ),
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            .pointerInput(isEditMode) {
                                                detectDragGestures(
                                                    onDragStart = {
                                                        isDraggingSlot = true
                                                        LauncherHaptics.playTick(context)
                                                    },
                                                    onDragCancel = {
                                                        isDraggingSlot = false
                                                        activeCenterGuide = false
                                                    },
                                                    onDragEnd = {
                                                        isDraggingSlot = false
                                                        activeCenterGuide = false
                                                        // Fine 1% micro-snap (100x100 precision) + magnetic center-X snap
                                                        val rawX = if (abs(dragX - 0.50f) <= 0.018f) 0.50f else dragX
                                                        val snappedX = (kotlin.math.round(rawX * 100f) / 100f).coerceIn(0.04f, 0.96f)
                                                        val snappedY = (kotlin.math.round(dragY * 100f) / 100f).coerceIn(0.05f, 0.94f)
                                                        dragX = snappedX
                                                        dragY = snappedY
                                                        onMoved(snappedX, snappedY)
                                                    }
                                                ) { change, dragAmount ->
                                                    change.consume()
                                                    val nextX = (dragX + dragAmount.x / canvasWidthPx).coerceIn(0.04f, 0.96f)
                                                    val nextY = (dragY + dragAmount.y / canvasHeightPx).coerceIn(0.05f, 0.94f)
                                                    val nearCenter = abs(nextX - 0.50f) <= 0.015f
                                                    if (nearCenter && !activeCenterGuide) {
                                                        LauncherHaptics.playTick(context)
                                                    }
                                                    activeCenterGuide = nearCenter
                                                    dragX = if (nearCenter) 0.50f else nextX
                                                    dragY = nextY
                                                }
                                            }
                                            .padding(3.dp)
                                    } else Modifier
                                )
                                .testTag(tag)
                        ) {
                            slotContent()
                            if (isEditMode && isDraggingSlot) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(y = (-22).dp)
                                ) {
                                    Text(
                                        text = "${(dragX * 100).roundToInt()}% · ${(dragY * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (elCfg.showClock) {
                        FreeSlot("free_grid_clock", elCfg.clockPosX, elCfg.clockPosY, { x, y ->
                            onHomeElementsConfigChanged(elCfg.copy(clockPosX = x, clockPosY = y))
                        }) { clockElement() }
                    }
                    if (elCfg.showDate) {
                        FreeSlot("free_grid_date", elCfg.datePosX, elCfg.datePosY, { x, y ->
                            onHomeElementsConfigChanged(elCfg.copy(datePosX = x, datePosY = y))
                        }) { dateElement() }
                    }
                    if (state.showWeatherBatteryGlance && (elCfg.showWeatherPart || elCfg.showBatteryPart)) {
                        FreeSlot("free_grid_weather", elCfg.weatherPosX, elCfg.weatherPosY, { x, y ->
                            onHomeElementsConfigChanged(elCfg.copy(weatherPosX = x, weatherPosY = y))
                        }) { weatherBatteryElement() }
                    }
                    if (state.homeQuickIconKeys.isNotEmpty()) {
                        FreeSlot("free_grid_quick", elCfg.quickActionsPosX, elCfg.quickActionsPosY, { x, y ->
                            onHomeElementsConfigChanged(elCfg.copy(quickActionsPosX = x, quickActionsPosY = y))
                        }) { quickActionsElement() }
                    }
                    if (elCfg.showGreeting) {
                        FreeSlot("free_grid_greeting", elCfg.greetingPosX, elCfg.greetingPosY, { x, y ->
                            onHomeElementsConfigChanged(elCfg.copy(greetingPosX = x, greetingPosY = y))
                        }) { greetingElement() }
                    }
                }
            } else {
                // Classic Centered Stack (whole-card drag preserved)
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset {
                            IntOffset(localOffsetX.roundToInt(), localOffsetY.roundToInt())
                        }
                        .pointerInput(isEditMode) {
                            if (isEditMode) {
                                detectDragGestures(
                                    onDragStart = { isDraggingCard = true },
                                    onDragEnd = {
                                        isDraggingCard = false
                                        onTimeCardOffsetChanged(localOffsetX, localOffsetY)
                                    },
                                    onDragCancel = {
                                        isDraggingCard = false
                                        onTimeCardOffsetChanged(localOffsetX, localOffsetY)
                                    }
                                ) { change, dragAmount ->
                                    change.consume()
                                    localOffsetX += dragAmount.x
                                    localOffsetY += dragAmount.y
                                }
                            }
                        }
                        .testTag("time_card_moveable_container")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .wrapContentSize()
                            .padding(horizontal = 12.dp)
                    ) {
                        clockElement()
                        if (elCfg.showDate) {
                            Spacer(modifier = Modifier.height(elCfg.dateTopGapDp.dp))
                            dateElement()
                        }
                        if (state.showWeatherBatteryGlance && (elCfg.showWeatherPart || elCfg.showBatteryPart)) {
                            Spacer(modifier = Modifier.height(elCfg.weatherBatteryTopGapDp.dp))
                            weatherBatteryElement()
                        }
                        if (!isEditMode && state.homeQuickIconKeys.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(elCfg.quickActionsTopGapDp.dp))
                            quickActionsElement()
                        }
                        if (elCfg.showGreeting) {
                            Spacer(modifier = Modifier.height(elCfg.greetingTopGapDp.dp))
                            greetingElement()
                        }
                    }
                }
            }
        }

        // Top-Right Home Sticky Note (shows contents on Home, opens blurred popup on tap)
        // Top-Left Vertically Stacked Live Telemetry Pills
        if (state.showTelemetryHomeWidget && !scribbleState.isActive && (!state.hideEverythingOnHome || isEditMode)) {
            com.freelauncher.app.ui.components.SystemTelemetryGlassWidget(
                frostIntensity = state.frostIntensity,
                selectedMetrics = state.selectedTelemetryMetrics,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 16.dp, top = 12.dp)
            )
        }

        if (state.showHomeStickyNote && state.homeElementsConfig.stickyNoteLocation != "widgets" && !scribbleState.isActive && (!state.hideEverythingOnHome || isEditMode)) {
            val stickyFontFamily = remember(state.stickyNoteFontPath) {
                if (state.stickyNoteFontPath.isNotBlank()) {
                    try {
                        val f = java.io.File(state.stickyNoteFontPath)
                        if (f.exists()) androidx.compose.ui.text.font.FontFamily(android.graphics.Typeface.createFromFile(f))
                        else null
                    } catch (_: Throwable) {
                        null
                    }
                } else null
            }
            val style = state.stickyNoteStyle
            val stickyModifierBg = when (style) {
                "classy" -> Modifier
                    .background(Color(0xFFFFF3B0).copy(alpha = 0.88f), RoundedCornerShape(18.dp))
                    .border(1.dp, Color(0xFFE0C568).copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                "solid" -> Modifier
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.90f), RoundedCornerShape(18.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                "material3", "theme" -> Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.86f), RoundedCornerShape(18.dp))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                "blur" -> Modifier
                    .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                    .border(0.9.dp, Color.White.copy(alpha = 0.34f), RoundedCornerShape(18.dp))
                "frosted" -> Modifier
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.44f), RoundedCornerShape(18.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
                else -> Modifier
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.26f),
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
                                Color.White.copy(alpha = 0.10f)
                            )
                        ),
                        RoundedCornerShape(18.dp)
                    )
                    .border(
                        1.2.dp,
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.60f),
                                Color.White.copy(alpha = 0.12f),
                                Color.White.copy(alpha = 0.38f)
                            )
                        ),
                        RoundedCornerShape(18.dp)
                    )
            }
            val stickyHeaderColor = when (style) {
                "classy" -> Color(0xFF5D4700)
                "material3", "theme" -> MaterialTheme.colorScheme.onPrimaryContainer
                "solid" -> MaterialTheme.colorScheme.primary
                else -> Color.White.copy(alpha = 0.85f)
            }
            val stickyTextColor = when (style) {
                "classy" -> Color(0xFF2A2100)
                "material3", "theme" -> MaterialTheme.colorScheme.onPrimaryContainer
                "solid" -> MaterialTheme.colorScheme.onSurface
                else -> Color.White.copy(alpha = 0.96f)
            }
            val stickyHintColor = when (style) {
                "classy" -> Color(0xFF6B5A20)
                "material3", "theme" -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                "solid" -> MaterialTheme.colorScheme.secondary
                else -> Color.White.copy(alpha = 0.65f)
            }

            val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(end = 16.dp, top = 12.dp)
                    .widthIn(min = 138.dp, max = 192.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .then(stickyModifierBg)
                    .combinedClickable(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            stickyDraft = state.homeStickyNoteText
                            isEditingSticky = true
                        },
                        onLongClick = {
                            val noteText = state.homeStickyNoteText.trim()
                            if (noteText.isNotEmpty()) {
                                LauncherHaptics.playTick(context)
                                clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(noteText))
                                android.widget.Toast.makeText(context, "Sticky note copied", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "STICKY NOTE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = stickyHeaderColor
                    )
                    Text(
                        text = state.homeStickyNoteText.ifBlank { "Tap to jot a note..." },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            fontFamily = stickyFontFamily ?: MaterialTheme.typography.bodySmall.fontFamily
                        ),
                        color = if (state.homeStickyNoteText.isBlank()) stickyHintColor else stickyTextColor,
                        maxLines = 5
                    )
                }
            }
        }

        // Home Screen 4x4 Resizable Grid Widgets
        var activeWidgetOptionsId by remember { mutableStateOf<Int?>(null) }

        val homeWidgets = remember(state.boundWidgets, state.homeWidgetIds) {
            state.boundWidgets.filter { it.appWidgetId in state.homeWidgetIds }
        }
        if (homeWidgets.isNotEmpty() && !scribbleState.isActive && (!state.hideEverythingOnHome || isEditMode)) {
            val glassFillBrush = androidx.compose.ui.graphics.Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.14f + 0.08f * state.frostIntensity).coerceAtMost(0.24f)),
                    Color(0xFF0E1422).copy(alpha = (0.24f + 0.36f * state.frostIntensity).coerceIn(0.16f, 0.68f))
                )
            )
            val glassRimBrush = androidx.compose.ui.graphics.Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.08f),
                    Color(0xFF8AB4F8).copy(alpha = 0.28f)
                )
            )
            val gridAvailableWidthDp = (configuration.screenWidthDp - 36).coerceAtLeast(240)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, bottom = 78.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                homeWidgets.take(3).forEach { widgetItem ->
                    val (colSpan, rowSpan) = state.homeWidgetGridSizes[widgetItem.appWidgetId] ?: (4 to 2)
                    val widthFraction = (colSpan / 4f).coerceIn(0.25f, 1f)
                    val targetWidthDp = (gridAvailableWidthDp * widthFraction).toInt()
                    val targetHeightDp = (rowSpan * 68).coerceIn(68, 280)

                    val providerInfo = remember(widgetItem.appWidgetId, appWidgetManager) {
                        try {
                            appWidgetManager?.getAppWidgetInfo(widgetItem.appWidgetId)
                        } catch (_: Exception) {
                            null
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent,
                        border = androidx.compose.foundation.BorderStroke(
                            width = 1.dp,
                            brush = glassRimBrush
                        ),
                        modifier = Modifier
                            .fillMaxWidth(widthFraction)
                            .height(targetHeightDp.dp)
                            .background(glassFillBrush, RoundedCornerShape(22.dp))
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (providerInfo != null && appWidgetHost != null) {
                                androidx.compose.ui.viewinterop.AndroidView(
                                    factory = { ctx ->
                                        val container = com.freelauncher.app.ui.components.LongPressWidgetContainer(ctx) {
                                            LauncherHaptics.playLongPress(ctx)
                                            activeWidgetOptionsId = widgetItem.appWidgetId
                                        }
                                        val hostView = try {
                                            appWidgetHost.createView(ctx, widgetItem.appWidgetId, providerInfo).apply {
                                                setAppWidget(widgetItem.appWidgetId, providerInfo)
                                                @Suppress("DEPRECATION")
                                                updateAppWidgetSize(null, targetWidthDp, targetHeightDp, targetWidthDp, targetHeightDp)
                                            }
                                        } catch (_: Exception) {
                                            android.widget.TextView(ctx).apply {
                                                text = widgetItem.label
                                                setTextColor(android.graphics.Color.WHITE)
                                                setPadding(24, 24, 24, 24)
                                            }
                                        }
                                        container.addView(
                                            hostView,
                                            android.widget.FrameLayout.LayoutParams(
                                                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                                                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
                                            )
                                        )
                                        container
                                    },
                                    update = { container ->
                                        val child = container.getChildAt(0)
                                        if (child is android.appwidget.AppWidgetHostView) {
                                            try {
                                                @Suppress("DEPRECATION")
                                                child.updateAppWidgetSize(null, targetWidthDp, targetHeightDp, targetWidthDp, targetHeightDp)
                                            } catch (_: Exception) {}
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(6.dp)
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = widgetItem.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }
                            }

                            if (isEditMode) {
                                // Grid Resize Controls Overlay (Columns 1..4, Rows 1..4, Remove)
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${colSpan}×${rowSpan}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = Color(0xFF8AB4F8)
                                    )
                                    Text(
                                        text = "W-",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color.White,
                                        modifier = Modifier
                                            .clickable { onResizeHomeWidgetGrid(widgetItem.appWidgetId, colSpan - 1, rowSpan) }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                    Text(
                                        text = "W+",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color.White,
                                        modifier = Modifier
                                            .clickable { onResizeHomeWidgetGrid(widgetItem.appWidgetId, colSpan + 1, rowSpan) }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                    Text(
                                        text = "H-",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color.White,
                                        modifier = Modifier
                                            .clickable { onResizeHomeWidgetGrid(widgetItem.appWidgetId, colSpan, rowSpan - 1) }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                    Text(
                                        text = "H+",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color.White,
                                        modifier = Modifier
                                            .clickable { onResizeHomeWidgetGrid(widgetItem.appWidgetId, colSpan, rowSpan + 1) }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove from Home",
                                        tint = Color(0xFFFF8A80),
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { onRemoveHomeWidget(widgetItem.appWidgetId) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Widget Long-Press Remove & Resize Dialog
        val widgetOptId = activeWidgetOptionsId
        if (widgetOptId != null) {
            val (cSpan, rSpan) = state.homeWidgetGridSizes[widgetOptId] ?: (4 to 2)
            val widgetLabel = state.boundWidgets.find { it.appWidgetId == widgetOptId }?.label ?: "Widget"
            AlertDialog(
                onDismissRequest = { activeWidgetOptionsId = null },
                title = { Text(widgetLabel) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Grid Size: $cSpan columns × $rSpan rows",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Width (1–4)", style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = { onResizeHomeWidgetGrid(widgetOptId, cSpan - 1, rSpan) },
                                    enabled = cSpan > 1
                                ) { Text("-") }
                                FilledTonalButton(
                                    onClick = { onResizeHomeWidgetGrid(widgetOptId, cSpan + 1, rSpan) },
                                    enabled = cSpan < 4
                                ) { Text("+") }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Height (1–4)", style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = { onResizeHomeWidgetGrid(widgetOptId, cSpan, rSpan - 1) },
                                    enabled = rSpan > 1
                                ) { Text("-") }
                                FilledTonalButton(
                                    onClick = { onResizeHomeWidgetGrid(widgetOptId, cSpan, rSpan + 1) },
                                    enabled = rSpan < 4
                                ) { Text("+") }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onRemoveHomeWidget(widgetOptId)
                            activeWidgetOptionsId = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                    ) {
                        Text("Remove Widget", color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeWidgetOptionsId = null }) {
                        Text("Done")
                    }
                }
            )
        }

        // OneUI native shade handles pulldown blur cleanly without competing overlays

        // iOS-style Finder Pill Button (Home screen only, placement & size configurable)
        if (!isEditMode && !scribbleState.isActive && !state.hideEverythingOnHome) {
            val finderBlurConfig by com.freelauncher.app.ui.util.SearchBarBlurStore.observe(context).collectAsState()
            val pillScale = state.homeElementsConfig.finderPillScale.coerceIn(0.75f, 1.40f)
            val finderAlignment = when (state.finderButtonPlacement) {
                "bottom_left" -> Alignment.BottomStart
                "bottom_center" -> Alignment.BottomCenter
                else -> Alignment.BottomEnd
            }
            val hidePillBg = state.homeElementsConfig.finderPillHideBackground
            Box(
                modifier = Modifier
                    .align(finderAlignment)
                    .padding(
                        start = state.finderButtonOffsetXDp.coerceIn(8, 64).dp,
                        end = state.finderButtonOffsetXDp.coerceIn(8, 64).dp,
                        bottom = state.finderButtonOffsetYDp.coerceIn(12, 160).dp
                    )
                    .heightIn(min = (48f * pillScale).dp)
                    .clip(CircleShape)
                    .then(
                        if (!hidePillBg) {
                            Modifier.border(
                                width = 0.85.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.28f),
                                        Color.White.copy(alpha = 0.08f)
                                    )
                                ),
                                shape = CircleShape
                            )
                        } else Modifier
                    )
                    .combinedClickable(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            onOpenSearch()
                        },
                        onLongClick = {
                            LauncherHaptics.playLongPress(context)
                            onOpenSettings()
                        }
                    )
                    .testTag("home_finder_pill")
            ) {
                if (!hidePillBg) {
                    com.freelauncher.app.ui.util.SearchBarGlassBackdrop(
                        config = finderBlurConfig,
                        cornerRadius = (28f * pillScale).dp,
                        modifier = Modifier.matchParentSize()
                    )
                }
                Row(
                    modifier = Modifier.padding(
                        horizontal = (if (hidePillBg) 14f else 24f * pillScale).dp,
                        vertical = (14f * pillScale).dp
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((8f * pillScale).dp)
                ) {
                    if (!hidePillBg) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Finder Search",
                            tint = Color.White.copy(alpha = 0.94f),
                            modifier = Modifier.size((20f * pillScale).dp)
                        )
                    }
                    Text(
                        text = "Search",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (15f * pillScale).sp,
                            letterSpacing = 0.25.sp,
                            shadow = if (hidePillBg) {
                                androidx.compose.ui.graphics.Shadow(
                                    color = Color.Black.copy(alpha = 0.45f),
                                    blurRadius = 6f
                                )
                            } else null
                        ),
                        color = Color.White.copy(alpha = 0.94f)
                    )
                }
            }
        }

        // Bottom gesture hint when not in edit mode or searching (Only shown if gesture hints setting is enabled)
        if (!isEditMode && !scribbleState.isActive && state.showGestureHints) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = "Tap for apps • Draw on screen to search • Long press settings",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Dedicated Home Screen Scribble Search Overlay & Ink Canvas rendered above all widgets
        if (!isEditMode && state.enableScribbleSearch) {
            ScribbleSearchOverlay(
                strokes = scribbleState.strokes,
                currentStroke = scribbleState.currentStroke,
                recognizedText = scribbleState.recognizedQuery,
                matchingApps = scribbleState.matchingApps,
                isRecognizing = scribbleState.isRecognizing,
                onLaunchApp = { app ->
                    onClearScribble()
                    onLaunchApp(app)
                },
                onLongPressApp = { app ->
                    onClearScribble()
                    onLongPressApp(app)
                },
                onClearScribble = onClearScribble,
                iconPackManager = iconPackManager,
                appDrawerStyle = state.appDrawerStyle,
                showMonograms = state.showMonograms,
                iconDisplayMode = state.iconDisplayMode,
                selectedIconPackPackage = state.selectedIconPackPackage,
                minimalConfig = state.minimalIconPackConfig,
                allAppsAlignment = state.allAppsAlignment,
                sixAppsScale = state.sixAppsScale,
                scribbleTunerConfig = state.scribbleTunerConfig,
                candidateSuggestions = scribbleState.candidateSuggestions,
                recognitionSource = scribbleState.lastRecognitionSource,
                onSelectCandidate = onSelectScribbleCandidate,
                onBackspaceScribble = onBackspaceScribble,
                onOpenInFinder = onOpenSearchWithQuery
            )
        }

        // 6. Floating Minimalist Music Player Overlay
        val petPrefs = remember(context) { context.getSharedPreferences("aether_widgets_prefs", android.content.Context.MODE_PRIVATE) }
        if (petPrefs.getBoolean("aether_pet_enabled", false) && !isEditMode) {
            com.freelauncher.app.ui.components.AetherCommandPetOverlay(
                installedApps = state.installedApps,
                onLaunchApp = onLaunchApp
            )
        }
        if (state.showMusicPlayerOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(onClick = onDismissMusicPlayer),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.clickable(enabled = false, onClick = {})) {
                    com.freelauncher.app.ui.components.MinimalistMusicPlayerOverlay(
                        playbackInfo = state.mediaPlaybackInfo,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        onDismiss = onDismissMusicPlayer
                    )
                }
            }
        }
    } // end blurred home content box

        // Blurred Sticky Note Popup (rendered crisp OUTSIDE the blurred home box)
        AnimatedVisibility(
            visible = isEditingSticky,
            enter = fadeIn(tween(240, easing = FastOutSlowInEasing)) + scaleIn(initialScale = 0.94f, animationSpec = tween(260, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) + scaleOut(targetScale = 0.94f, animationSpec = tween(180, easing = FastOutSlowInEasing)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .pointerInput(Unit) { detectTapGestures(onTap = { saveAndCloseSticky() }) }
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
                contentAlignment = Alignment.Center
            ) {
                val stickyScrollState = androidx.compose.foundation.rememberScrollState()
                LaunchedEffect(stickyDraft.length) {
                    stickyScrollState.animateScrollTo(stickyScrollState.maxValue)
                }
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFF141822).copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.1.dp,
                        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.12f)))
                    ),
                    modifier = Modifier
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                        .widthIn(min = 280.dp, max = 360.dp)
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "STICKY NOTE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.1.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${stickyDraft.length}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color.White.copy(alpha = 0.48f)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 140.dp, max = 250.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .verticalScroll(stickyScrollState)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            androidx.compose.foundation.text.BasicTextField(
                                value = stickyDraft,
                                onValueChange = { stickyDraft = it },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = Color.White.copy(alpha = 0.96f),
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp
                                ),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { inner ->
                                    if (stickyDraft.isEmpty()) {
                                        Text(
                                            text = "Jot down a quick note, checklist, or reminder...",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                            color = Color.White.copy(alpha = 0.45f)
                                        )
                                    }
                                    inner()
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                TextButton(
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp),
                                    onClick = {
                                        LauncherHaptics.playTick(context)
                                        stickyDraft = if (stickyDraft.isBlank() || stickyDraft.endsWith("\n")) {
                                            "${stickyDraft}• "
                                        } else {
                                            "$stickyDraft\n• "
                                        }
                                    }
                                ) {
                                    Text("+ •", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                TextButton(
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp),
                                    onClick = {
                                        LauncherHaptics.playTick(context)
                                        val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                        cb?.setPrimaryClip(android.content.ClipData.newPlainText("Sticky Note", stickyDraft))
                                        android.widget.Toast.makeText(context, "Copied note", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Text("Copy", fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
                                }
                                TextButton(
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp),
                                    onClick = {
                                        LauncherHaptics.playTick(context)
                                        stickyDraft = ""
                                        onUpdateStickyNote("")
                                    }
                                ) {
                                    Text("Clear", fontSize = 12.sp, color = Color(0xFFFF8A80))
                                }
                            }
                            Button(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp),
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    saveAndCloseSticky()
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Done", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Home Screen Long-Press Action Menu (rendered crisp OUTSIDE the blurred home box)
        AnimatedVisibility(
            visible = showHomeLongPressMenu,
            enter = fadeIn(tween(340, easing = FastOutSlowInEasing)) + slideInVertically(
                animationSpec = tween(380, easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
            ) { it / 3 },
            exit = fadeOut(tween(260, easing = FastOutSlowInEasing)) + slideOutVertically(
                animationSpec = tween(280, easing = FastOutSlowInEasing)
            ) { it / 3 },
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable { showHomeLongPressMenu = false },
                contentAlignment = Alignment.BottomCenter
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFF141822).copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.10f))
                        )
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 28.dp)
                        .clickable(enabled = false, onClick = {})
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    showHomeLongPressMenu = false
                                    LauncherHaptics.playClick(context)
                                    onAddHomeWidget()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Widgets",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Text("Add Widgets", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    showHomeLongPressMenu = false
                                    LauncherHaptics.playClick(context)
                                    onOpenTheming()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CenterFocusStrong,
                                contentDescription = "Change Theming",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Text("Theming", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    showHomeLongPressMenu = false
                                    LauncherHaptics.playClick(context)
                                    onOpenSettings()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Text("Settings", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    showHomeLongPressMenu = false
                                    LauncherHaptics.playClick(context)
                                    onClockEditModeToggled(true)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenWith,
                                contentDescription = "Edit Layout",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Text("Layout", style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Subtle radial screen-off collapse converging onto the exact double-tap point (#2)
        if (sleepCollapseProgress.value > 0.005f) {
            val p = sleepCollapseProgress.value
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val center = if (sleepTapOrigin == androidx.compose.ui.geometry.Offset.Unspecified) {
                    androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.5f)
                } else {
                    sleepTapOrigin
                }
                val maxR = kotlin.math.hypot(size.width.toDouble(), size.height.toDouble()).toFloat().coerceAtLeast(1f)
                val clearRadius = (maxR * (1f - p)).coerceAtLeast(1f)
                val edgeAlpha = (p * 1.15f).coerceIn(0f, 1f)
                val centerAlpha = ((p - 0.65f) / 0.35f).coerceIn(0f, 1f)
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color.Black.copy(alpha = centerAlpha),
                        0.55f to Color.Black.copy(alpha = (edgeAlpha * 0.72f).coerceIn(0f, 1f)),
                        1.0f to Color.Black.copy(alpha = edgeAlpha),
                        center = center,
                        radius = clearRadius
                    )
                )
            }
        }
    } // end outer root box
}

private fun resolveQuickActionIconForApp(
    app: com.freelauncher.app.data.models.AppItem?,
    packageName: String
): androidx.compose.ui.graphics.vector.ImageVector {
    val pkg = (app?.packageName ?: packageName).lowercase(Locale.ROOT)
    val label = (app?.label ?: "").lowercase(Locale.ROOT)
    return when {
        pkg.contains("chrome") || pkg.contains("browser") || pkg.contains("firefox") || pkg.contains("brave") || pkg.contains("opera") || label.contains("browser") ->
            Icons.Outlined.Language
        pkg.contains("whatsapp") || pkg.contains("telegram") || pkg.contains("signal") || pkg.contains("messenger") || pkg.contains("viber") || pkg.contains("discord") || pkg.contains("sms") || pkg.contains("mms") || label.contains("chat") ->
            Icons.AutoMirrored.Outlined.Chat
        pkg.contains("gmail") || pkg.contains("mail") || pkg.contains("outlook") || label.contains("mail") ->
            Icons.Outlined.Email
        pkg.contains("spotify") || pkg.contains("music") || pkg.contains("ytm") || pkg.contains("apple.android.music") || pkg.contains("soundcloud") ->
            Icons.Outlined.Headphones
        pkg.contains("youtube") || pkg.contains("netflix") || pkg.contains("vlc") || pkg.contains("mxtech") || pkg.contains("video") ->
            Icons.Outlined.PlayCircle
        pkg.contains("camera") -> Icons.Outlined.CameraAlt
        pkg.contains("gallery") || pkg.contains("photos") || pkg.contains("lightroom") ->
            Icons.Outlined.PhotoLibrary
        pkg.contains("keep") || pkg.contains("notion") || pkg.contains("obsidian") || pkg.contains("notes") ->
            Icons.Outlined.EditNote
        pkg.contains("maps") || pkg.contains("uber") || pkg.contains("pathao") || pkg.contains("indrive") || label.contains("map") ->
            Icons.Outlined.Map
        pkg.contains("esewa") || pkg.contains("khalti") || pkg.contains("imepay") || pkg.contains("fonepay") || pkg.contains("bank") || pkg.contains("pay") || pkg.contains("wallet") ->
            Icons.Outlined.AccountBalanceWallet
        pkg.contains("daraz") || pkg.contains("amazon") || pkg.contains("flipkart") || pkg.contains("shop") ->
            Icons.Outlined.ShoppingBag
        pkg.contains("files") || pkg.contains("documentsui") || pkg.contains("solidexplorer") ->
            Icons.Outlined.Folder
        pkg.contains("calculator") || label.contains("calc") ->
            Icons.Outlined.Calculate
        pkg.contains("clock") || pkg.contains("deskclock") || pkg.contains("alarm") ->
            Icons.Outlined.Alarm
        pkg.contains("calendar") ->
            Icons.Outlined.CalendarToday
        pkg.contains("termux") || pkg.contains("terminal") || pkg.contains("ssh") ->
            Icons.Outlined.Terminal
        pkg.contains("openai") || pkg.contains("gemini") || pkg.contains("claude") || pkg.contains("bard") ->
            Icons.Outlined.AutoAwesome
        else -> when (app?.category) {
            com.freelauncher.app.data.models.AppCategory.COMMUNICATION -> Icons.AutoMirrored.Outlined.Chat
            com.freelauncher.app.data.models.AppCategory.SOCIAL -> Icons.Outlined.Forum
            com.freelauncher.app.data.models.AppCategory.PRODUCTIVITY -> Icons.Outlined.EditNote
            com.freelauncher.app.data.models.AppCategory.WORK -> Icons.Outlined.WorkOutline
            com.freelauncher.app.data.models.AppCategory.FINANCE -> Icons.Outlined.AccountBalanceWallet
            com.freelauncher.app.data.models.AppCategory.SHOPPING -> Icons.Outlined.ShoppingBag
            com.freelauncher.app.data.models.AppCategory.MEDIA -> Icons.Outlined.Headphones
            com.freelauncher.app.data.models.AppCategory.PHOTOGRAPHY -> Icons.Outlined.PhotoLibrary
            com.freelauncher.app.data.models.AppCategory.TRAVEL -> Icons.Outlined.Flight
            com.freelauncher.app.data.models.AppCategory.FOOD -> Icons.Outlined.Restaurant
            com.freelauncher.app.data.models.AppCategory.GAMES -> Icons.Outlined.SportsEsports
            com.freelauncher.app.data.models.AppCategory.HEALTH_FITNESS -> Icons.Outlined.FitnessCenter
            com.freelauncher.app.data.models.AppCategory.EDUCATION -> Icons.Outlined.School
            com.freelauncher.app.data.models.AppCategory.NEWS -> Icons.Outlined.Newspaper
            com.freelauncher.app.data.models.AppCategory.ENTERTAINMENT -> Icons.Outlined.PlayCircle
            com.freelauncher.app.data.models.AppCategory.SYSTEM -> Icons.Outlined.Settings
            else -> Icons.Outlined.Apps
        }
    }
}
