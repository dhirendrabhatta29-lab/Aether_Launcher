package com.freelauncher.app.ui.screens

import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.ui.input.pointer.PointerEventPass
import kotlinx.coroutines.launch
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.data.service.UniversalSearchManager
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.util.TrackScrollHaptics
import com.freelauncher.app.ui.viewmodel.LauncherScreen
import com.freelauncher.app.ui.viewmodel.LauncherUiState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

import kotlin.time.Duration.Companion.milliseconds

private fun Modifier.verticalFadingEdge(
    topFadeHeight: Dp = 48.dp,
    bottomFadeHeight: Dp = 64.dp
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val topFadePx = topFadeHeight.toPx()
        val bottomFadePx = bottomFadeHeight.toPx()
        val height = size.height

        if (topFadePx > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startY = 0f,
                    endY = topFadePx
                ),
                blendMode = BlendMode.DstIn
            )
        }

        if (bottomFadePx > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startY = height - bottomFadePx,
                    endY = height
                ),
                blendMode = BlendMode.DstIn
            )
        }
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NeoMinimalAppDrawer(
    state: LauncherUiState,
    onLaunchApp: (AppItem) -> Unit,
    onLongPressApp: (AppItem) -> Unit,
    onNavigate: (LauncherScreen) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit = {},
    onExitSearchOnlyMode: () -> Unit = {},
    onOpenCategoryManager: () -> Unit = {},
    iconPackManager: com.freelauncher.app.data.service.IconPackManager? = null,
    onRequestFinderPermissions: () -> Unit = {},
    onRequestRootAccess: () -> Unit = {}
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val effectiveIconPackManager = remember(context, iconPackManager) {
        iconPackManager ?: com.freelauncher.app.data.service.IconPackManager(context)
    }

    var isSearchFocused by remember(state.isSearchOnlyMode) { mutableStateOf(state.isSearchOnlyMode) }
    // Home Screen Search button opens dedicated Finder (isSearchOnlyMode == true);
    // In normal All Apps drawer (isSearchOnlyMode == false), clearing the search bar immediately shows All Apps!
    val isSearching = state.isSearchOnlyMode || state.searchQuery.isNotBlank()

    DisposableEffect(Unit) {
        onDispose {
            keyboardController?.hide()
        }
    }

    LaunchedEffect(state.isSearchOnlyMode, state.isScribbleSearchMode, state.currentScreen, state.autoShowKeyboardInAllApps) {
        val shouldShowKeyboard = state.currentScreen == LauncherScreen.ALL_APPS &&
            (state.isSearchOnlyMode || state.autoShowKeyboardInAllApps) &&
            !state.isScribbleSearchMode
        if (shouldShowKeyboard) {
            isSearchFocused = true
            focusRequester.requestFocus()
            delay(120.milliseconds)
            if (state.currentScreen == LauncherScreen.ALL_APPS &&
                (state.isSearchOnlyMode || state.autoShowKeyboardInAllApps) &&
                !state.isScribbleSearchMode
            ) {
                keyboardController?.show()
            }
        } else {
            isSearchFocused = false
            keyboardController?.hide()
        }
    }

    val densityForBack = androidx.compose.ui.platform.LocalDensity.current
    val focusManagerForBack = androidx.compose.ui.platform.LocalFocusManager.current
    val isKeyboardUpForBack = WindowInsets.ime.getBottom(densityForBack) > 0

    BackHandler(enabled = isKeyboardUpForBack || state.searchQuery.isNotBlank() || state.isSearchOnlyMode) {
        when {
            isKeyboardUpForBack -> {
                keyboardController?.hide()
                focusManagerForBack.clearFocus()
                isSearchFocused = false
                if (state.isSearchOnlyMode && state.searchQuery.isBlank()) {
                    onExitSearchOnlyMode()
                }
            }
            state.searchQuery.isNotBlank() -> {
                onSearchQueryChange("")
                isSearchFocused = false
                if (state.isSearchOnlyMode) {
                    onExitSearchOnlyMode()
                }
            }
            state.isSearchOnlyMode -> {
                isSearchFocused = false
                onExitSearchOnlyMode()
            }
        }
    }

    // Visible Categories for Horizontal Swiping
    val visibleCategories = remember(state.categories) {
        state.categories.filter { !it.isHidden }
    }
    val categoryIds = remember(visibleCategories) {
        listOf<String?>(null) + visibleCategories.map { it.id }
    }

    val pagerState = rememberPagerState(pageCount = { categoryIds.size })

    // Universal Search Results
    val matchingApps = remember(state.installedApps, state.searchQuery, state.isScribbleSearchMode) {
        if (state.searchQuery.isNotBlank()) {
            com.freelauncher.app.data.service.InstalledAppMatcher.matchApps(
                installedApps = state.installedApps,
                query = state.searchQuery,
                limit = 100,
                isScribbleSearch = state.isScribbleSearchMode
            )
        } else {
            emptyList()
        }
    }

    // Auto-open single remaining app match in All Apps Search when enabled in Settings
    LaunchedEffect(state.autoLaunchSingleAllAppsMatch, state.searchQuery, matchingApps) {
        if (state.autoLaunchSingleAllAppsMatch && state.searchQuery.trim().length >= 2 && matchingApps.size == 1) {
            delay(260.milliseconds)
            val soleMatch = matchingApps.firstOrNull()
            if (soleMatch != null && state.searchQuery.trim().length >= 2) {
                LauncherHaptics.playClick(context)
                keyboardController?.hide()
                onSearchQueryChange("")
                onLaunchApp(soleMatch)
            }
        }
    }

    val matchingSettings = remember(state.searchQuery) {
        if (state.searchQuery.isNotBlank()) {
            UniversalSearchManager.searchSettings(state.searchQuery)
        } else {
            emptyList()
        }
    }

    val scope = rememberCoroutineScope()
    val scribbleRecognizer = remember(context) { com.freelauncher.app.data.service.ScribbleRecognizer(context) }
    DisposableEffect(scribbleRecognizer) {
        onDispose { scribbleRecognizer.close() }
    }

    var scribbleStrokes by remember { mutableStateOf<List<com.freelauncher.app.ui.util.ScribbleStroke>>(emptyList()) }
    var currentStrokePoints by remember { mutableStateOf<List<com.freelauncher.app.ui.util.ScribblePoint>>(emptyList()) }
    var isRecognizing by remember { mutableStateOf(false) }
    var recognitionJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val isImeVisible = imeBottomPx > 0
    var wasImeVisible by remember { mutableStateOf(false) }

    // When keyboard is hidden while in search-only mode with blank query, reveal All Apps
    LaunchedEffect(isImeVisible) {
        if (wasImeVisible && !isImeVisible && state.isSearchOnlyMode && state.searchQuery.isBlank()) {
            isSearchFocused = false
            onExitSearchOnlyMode()
        }
        wasImeVisible = isImeVisible
    }

    val currentStroke = remember(currentStrokePoints) {
        if (currentStrokePoints.size > 1) com.freelauncher.app.ui.util.ScribbleStroke(currentStrokePoints) else null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .navigationBarsPadding()
            .pointerInput(isImeVisible, screenHeightPx, screenWidthPx, state.isSearchOnlyMode, state.searchQuery, state.enableNiagaraAlphabetSlider) {
                // Swipe down near top of keyboard -> hides keyboard & reveals All Apps;
                // Swipe down from upper area above keyboard -> dismisses All Apps back to Home.
                // Guard right-edge Niagara A-Z alphabet rail so scrubbing A->Z never triggers swipe-down-to-home!
                val niagaraRailGuardPx = with(density) { 68.dp.toPx() }
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val startY = down.position.y
                        val startX = down.position.x
                        if (state.enableNiagaraAlphabetSlider && startX >= screenWidthPx - niagaraRailGuardPx) {
                            continue
                        }
                        var totalDy = 0f
                        var totalDx = 0f
                        val pointerId = down.id
                        var handled = false

                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.find { it.id == pointerId } ?: break
                            if (change.pressed) {
                                totalDy = change.position.y - startY
                                totalDx = change.position.x - startX
                                if (!handled && totalDy > 95f && kotlin.math.abs(totalDy) > kotlin.math.abs(totalDx) * 1.6f) {
                                    handled = true
                                    if (isImeVisible && startY > screenHeightPx * 0.42f) {
                                        // Swiping down from top of keyboard -> hide keyboard & show All Apps
                                        keyboardController?.hide()
                                        focusManager.clearFocus()
                                        isSearchFocused = false
                                        if (state.isSearchOnlyMode && state.searchQuery.isBlank()) {
                                            onExitSearchOnlyMode()
                                        }
                                    } else if (startY <= screenHeightPx * 0.42f) {
                                        // Swiping down from upper area above keyboard -> dismiss All Apps to Home
                                        keyboardController?.hide()
                                        focusManager.clearFocus()
                                        onSearchQueryChange("")
                                        onNavigate(LauncherScreen.HOME)
                                    }
                                }
                            } else {
                                break
                            }
                        }
                    }
                }
            }
            .pointerInput(false) {
                // Scribble is intentionally disabled in the All Apps menu
                if (false && state.enableScribbleSearch && isSearching) {
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val strokePoints = mutableListOf<com.freelauncher.app.ui.util.ScribblePoint>()
                            strokePoints.add(com.freelauncher.app.ui.util.ScribblePoint(down.position.x, down.position.y))
                            currentStrokePoints = strokePoints.toList()
                            val pointerId = down.id

                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                val dragChange = event.changes.find { it.id == pointerId } ?: break

                                if (dragChange.pressed) {
                                    val lastPt = strokePoints.last()
                                    val dx = dragChange.position.x - lastPt.x
                                    val dy = dragChange.position.y - lastPt.y
                                    if (kotlin.math.hypot(dx, dy) > 6f) {
                                        strokePoints.add(com.freelauncher.app.ui.util.ScribblePoint(dragChange.position.x, dragChange.position.y))
                                        currentStrokePoints = strokePoints.toList()
                                    }
                                } else {
                                    break
                                }
                            }

                            val completedStrokePoints = strokePoints.toList()
                            currentStrokePoints = emptyList()

                            if (completedStrokePoints.size > 1) {
                                val gesturalAction = com.freelauncher.app.ui.util.ScribbleGestureCoordinator.analyzeStroke(
                                    points = completedStrokePoints,
                                    screenWidthPx = screenWidthPx
                                )

                                when (gesturalAction) {
                                    com.freelauncher.app.ui.util.GesturalAction.SWIPE_LEFT,
                                    com.freelauncher.app.ui.util.GesturalAction.SWIPE_RIGHT -> {
                                        if (state.searchQuery.isNotEmpty()) {
                                            com.freelauncher.app.ui.util.LauncherHaptics.playClick(context)
                                            val updatedQuery = state.searchQuery.dropLast(1)
                                            onSearchQueryChange(updatedQuery)
                                        }
                                    }
                                    com.freelauncher.app.ui.util.GesturalAction.HANDWRITING_STROKE -> {
                                        val newStrokes = scribbleStrokes + com.freelauncher.app.ui.util.ScribbleStroke(completedStrokePoints)
                                        scribbleStrokes = newStrokes

                                        recognitionJob?.cancel()
                                        recognitionJob = scope.launch {
                                            isRecognizing = true
                                            delay(state.scribbleSpeedMs.milliseconds)
                                            val candidates = scribbleRecognizer.recognizeStrokes(newStrokes)
                                            isRecognizing = false
                                            scribbleStrokes = emptyList()
                                            if (candidates.isNotEmpty()) {
                                                val resolvedCandidate = com.freelauncher.app.data.service.ScribbleRecognizer.resolveCandidate(
                                                    candidates = candidates,
                                                    isMultiStroke = newStrokes.size > 1
                                                )
                                                if (resolvedCandidate.isNotBlank()) {
                                                    com.freelauncher.app.ui.util.LauncherHaptics.playClick(context)
                                                    val accumulatedQuery = (state.searchQuery + resolvedCandidate).uppercase(Locale.ROOT)
                                                    onSearchQueryChange(accumulatedQuery)
                                                }
                                            }
                                        }
                                    }
                                    else -> { /* Tap or system swipe */ }
                                }
                            }
                        }
                    }
                }
            }
            .testTag("neo_minimal_drawer_root")
    ) {
        if (!isSearching) {
            // Main Category View with Horizontal Category Pager
            Column(modifier = Modifier.fillMaxSize()) {
                // Header Row: Category Title on left, Settings pill cleanly aligned on right
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val currentCatId = categoryIds[pagerState.currentPage]
                    val currentCatTitle = remember(currentCatId, visibleCategories) {
                        if (currentCatId == null) "all apps"
                        else visibleCategories.find { it.id == currentCatId }?.title?.lowercase(Locale.ROOT) ?: currentCatId.lowercase(Locale.ROOT)
                    }

                    val catApps = remember(currentCatId, state.installedApps) {
                        if (currentCatId == null) state.installedApps
                        else state.installedApps.filter { it.categoryId == currentCatId || (it.category.name == currentCatId && it.categoryId.isBlank()) }
                    }

                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = currentCatTitle,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Light,
                                letterSpacing = (-0.5).sp,
                                fontSize = 32.sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Text(
                            text = "${catApps.size} apps",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                letterSpacing = 0.5.sp
                            ),
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                        )
                    }

                    Surface(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            onOpenSettings()
                        },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f),
                        border = androidx.compose.foundation.BorderStroke(
                            0.8.dp,
                            Color.White.copy(alpha = 0.22f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Aether Settings",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Settings",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }

                // Horizontal Pager for Swipeable Categories
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { page ->
                    val catId = categoryIds[page]
                    val pageApps = remember(catId, state.installedApps) {
                        if (catId == null) {
                            state.installedApps.sortedBy { it.label.lowercase(Locale.ROOT) }
                        } else {
                            state.installedApps
                                .filter { it.categoryId == catId || (it.category.name == catId && it.categoryId.isBlank()) }
                                .sortedBy { it.label.lowercase(Locale.ROOT) }
                        }
                    }

                    val listState = rememberLazyListState()
                    TrackScrollHaptics(listState)
                    val sliderScope = rememberCoroutineScope()
                    var activeAlphaBubble by remember { mutableStateOf<Char?>(null) }

                    Box(modifier = Modifier.fillMaxSize()) {
                        if (pageApps.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No apps in this category",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalFadingEdge(topFadeHeight = 44.dp, bottomFadeHeight = 70.dp),
                                contentPadding = PaddingValues(
                                    top = 12.dp,
                                    bottom = 85.dp,
                                    end = if (state.enableNiagaraAlphabetSlider) 28.dp else 0.dp
                                ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                items(
                                    items = pageApps,
                                    key = { it.id.ifBlank { "${it.packageName}/${it.activityName}" } }
                                ) { app ->
                                    val appTextAlignment = when (state.allAppsAlignment) {
                                        com.freelauncher.app.data.models.AllAppsAlignment.LEFT -> TextAlign.Start
                                        com.freelauncher.app.data.models.AllAppsAlignment.CENTER -> TextAlign.Center
                                        com.freelauncher.app.data.models.AllAppsAlignment.RIGHT -> TextAlign.End
                                    }
                                    val boxContentAlignment = when (state.allAppsAlignment) {
                                        com.freelauncher.app.data.models.AllAppsAlignment.LEFT -> Alignment.CenterStart
                                        com.freelauncher.app.data.models.AllAppsAlignment.CENTER -> Alignment.Center
                                        com.freelauncher.app.data.models.AllAppsAlignment.RIGHT -> Alignment.CenterEnd
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 44.dp)
                                            .combinedClickable(
                                                onClick = {
                                                    LauncherHaptics.playClick(context)
                                                    onLaunchApp(app)
                                                },
                                                onLongClick = {
                                                    LauncherHaptics.playClick(context)
                                                    onLongPressApp(app)
                                                }
                                            )
                                            .padding(vertical = 5.dp, horizontal = 24.dp),
                                        contentAlignment = boxContentAlignment
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = when (state.allAppsAlignment) {
                                                com.freelauncher.app.data.models.AllAppsAlignment.LEFT -> Arrangement.Start
                                                com.freelauncher.app.data.models.AllAppsAlignment.CENTER -> Arrangement.Center
                                                com.freelauncher.app.data.models.AllAppsAlignment.RIGHT -> Arrangement.End
                                            }
                                        ) {
                                            if (state.iconDisplayMode != com.freelauncher.app.data.models.IconDisplayMode.TEXT_ONLY && state.allAppsAlignment == com.freelauncher.app.data.models.AllAppsAlignment.LEFT) {
                                                com.freelauncher.app.ui.components.AppIcon(
                                                    app = app,
                                                    mode = state.iconDisplayMode,
                                                    iconPackPackage = state.selectedIconPackPackage,
                                                    iconPackManager = effectiveIconPackManager,
                                                    minimalConfig = state.minimalIconPackConfig,
                                                    size = (22.sp.value * state.sixAppsScale).dp
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                            }

                                            Text(
                                                text = app.label,
                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                    fontSize = 22.sp * state.sixAppsScale,
                                                    fontWeight = FontWeight.Normal,
                                                    letterSpacing = 0.3.sp,
                                                    textAlign = appTextAlignment
                                                ),
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // Niagara-Style Right-Side Alphabet Quick-Scroll Rail with Swing-Springing Wave Bulge
                            if (state.enableNiagaraAlphabetSlider && pageApps.size > 6) {
                                val letters = remember(pageApps) {
                                    pageApps.map { it.label.firstOrNull()?.uppercaseChar() ?: '#' }
                                        .distinct()
                                }
                                var railHeightPx by remember { mutableFloatStateOf(1f) }
                                var activeTouchY by remember { mutableStateOf<Float?>(null) }

                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(end = 4.dp, top = 24.dp, bottom = 92.dp)
                                        .width(72.dp)
                                        .fillMaxHeight()
                                        .onSizeChanged { railHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                                        .pointerInput(letters, pageApps) {
                                            awaitPointerEventScope {
                                                while (true) {
                                                    val down = awaitFirstDown(requireUnconsumed = false)
                                                    // Only grab touch if near the right edge rail (outer 34dp)
                                                    if (down.position.x < size.width - 36.dp.toPx()) continue
                                                    val pointerId = down.id
                                                    var lastLetter: Char? = null
                                                    fun jumpToY(y: Float) {
                                                        activeTouchY = y.coerceIn(0f, railHeightPx)
                                                        val fraction = (y / railHeightPx).coerceIn(0f, 0.999f)
                                                        val idx = (fraction * letters.size).toInt().coerceIn(0, letters.lastIndex)
                                                        val ch = letters[idx]
                                                        if (ch != lastLetter) {
                                                            lastLetter = ch
                                                            activeAlphaBubble = ch
                                                            LauncherHaptics.playTick(context)
                                                            val appIndex = pageApps.indexOfFirst {
                                                                (it.label.firstOrNull()?.uppercaseChar() ?: '#') == ch
                                                            }
                                                            if (appIndex >= 0) {
                                                                sliderScope.launch {
                                                                    listState.scrollToItem(appIndex)
                                                                }
                                                            }
                                                        }
                                                    }
                                                    jumpToY(down.position.y)
                                                    while (true) {
                                                        val ev = awaitPointerEvent()
                                                        val chg = ev.changes.find { it.id == pointerId } ?: break
                                                        if (chg.pressed) {
                                                            chg.consume()
                                                            jumpToY(chg.position.y)
                                                        } else {
                                                            activeTouchY = null
                                                            activeAlphaBubble = null
                                                            break
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .padding(end = 6.dp),
                                        verticalArrangement = Arrangement.SpaceEvenly,
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        val touchY = activeTouchY
                                        val sigma = (railHeightPx / letters.size.coerceAtLeast(1)) * 2.4f
                                        letters.forEachIndexed { idx, ch ->
                                            val itemCenterY = ((idx + 0.5f) / letters.size.coerceAtLeast(1)) * railHeightPx
                                            val bulge = if (touchY != null && sigma > 1f) {
                                                val d = itemCenterY - touchY
                                                kotlin.math.exp(-(d * d) / (2f * sigma * sigma))
                                            } else 0f

                                            val springSpec = androidx.compose.animation.core.spring<Float>(
                                                dampingRatio = 0.56f,
                                                stiffness = 420f
                                            )
                                            val animatedOffsetX by androidx.compose.animation.core.animateFloatAsState(
                                                targetValue = -40f * bulge,
                                                animationSpec = springSpec,
                                                label = "niagara_swing_$ch"
                                            )
                                            val animatedScale by androidx.compose.animation.core.animateFloatAsState(
                                                targetValue = 1f + 0.85f * bulge,
                                                animationSpec = springSpec,
                                                label = "niagara_bulge_$ch"
                                            )
                                            val isPeak = activeAlphaBubble == ch
                                            Text(
                                                text = ch.toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isPeak || bulge > 0.55f) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (isPeak || bulge > 0.45f) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onBackground.copy(alpha = (0.52f + 0.48f * bulge).coerceIn(0.45f, 1f))
                                                },
                                                modifier = Modifier.graphicsLayer {
                                                    translationX = animatedOffsetX * density.density
                                                    scaleX = animatedScale
                                                    scaleY = animatedScale
                                                }
                                            )
                                        }
                                    }
                                }

                                // Floating Liquid Glass Letter Preview Bubble with spring pop
                                val bubbleChar = activeAlphaBubble
                                val bubbleScale by androidx.compose.animation.core.animateFloatAsState(
                                    targetValue = if (bubbleChar != null) 1f else 0f,
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = 0.62f,
                                        stiffness = 440f
                                    ),
                                    label = "niagara_bubble_scale"
                                )
                                if (bubbleChar != null && bubbleScale > 0.05f) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                                        ),
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .size(66.dp)
                                            .graphicsLayer {
                                                scaleX = bubbleScale
                                                scaleY = bubbleScale
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = bubbleChar.toString(),
                                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Search Results Mode
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val headerText = if (state.isScribbleSearchMode) {
                            if (state.searchQuery.isBlank()) "scribble search" else state.searchQuery.uppercase(Locale.ROOT)
                        } else if (state.isSearchOnlyMode) {
                            if (state.searchQuery.isBlank()) "finder" else state.searchQuery.lowercase(Locale.ROOT)
                        } else {
                            if (state.searchQuery.isBlank()) "search" else state.searchQuery.lowercase(Locale.ROOT)
                        }

                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Light,
                                letterSpacing = (-0.5).sp,
                                fontSize = 32.sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Text(
                            text = "${matchingApps.size} apps found",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                letterSpacing = 0.5.sp
                            ),
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                        )
                    }
                }

                val matchingRootCommands = remember(state.searchQuery) {
                    com.freelauncher.app.ui.util.RootPowerToolkit.searchQuickCommands(state.searchQuery)
                }
                val rootCmdScope = rememberCoroutineScope()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 100.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.isSearchOnlyMode && state.searchQuery.isBlank()) {
                        val suggestions = state.mostUsedApps
                            .ifEmpty { state.installedApps.take(8) }
                            .take(8)
                        if (suggestions.isNotEmpty()) {
                            item(key = "app_suggestions_section") {
                                com.freelauncher.app.ui.components.LiquidGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 20.dp
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "APP SUGGESTIONS",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 1.1.sp
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        suggestions.chunked(2).forEach { rowApps ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                rowApps.forEach { suggestedApp ->
                                                    Surface(
                                                        onClick = { onLaunchApp(suggestedApp) },
                                                        shape = RoundedCornerShape(14.dp),
                                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Text(
                                                                text = suggestedApp.label,
                                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                                if (rowApps.size == 1) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item(key = "search_mode_blank_space") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Type to search apps, contacts, files, settings, math, web...",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else if (
                        matchingApps.isEmpty() &&
                        matchingSettings.isEmpty() &&
                        matchingRootCommands.isEmpty() &&
                        state.finderSearchBundle.contacts.isEmpty() &&
                        state.finderSearchBundle.files.isEmpty() &&
                        state.finderSearchBundle.shortcuts.isEmpty() &&
                        state.finderSearchBundle.calendarEvents.isEmpty() &&
                        state.finderSearchBundle.rootResults.isEmpty() &&
                        state.finderSearchBundle.calculatorAnswer == null &&
                        state.searchQuery.isNotBlank()
                    ) {
                        item(key = "empty_state") {
                            Text(
                                text = "No local matches found — try Google or YouTube below",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(top = 40.dp)
                            )
                        }
                    } else {
                        // One-Tap Root Quick Toggles & System Commands
                        if (matchingRootCommands.isNotEmpty()) {
                            items(matchingRootCommands, key = { "root_cmd_${it.id}" }) { cmd ->
                                com.freelauncher.app.ui.components.LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            LauncherHaptics.playClick(context)
                                            rootCmdScope.launch {
                                                val msg = com.freelauncher.app.ui.util.RootPowerToolkit.executeQuickCommand(context, cmd)
                                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                    cornerRadius = 18.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cmd.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = cmd.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        Text(
                                            text = "RUN",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        // Instant Calculator Result
                        val calcAnswer = state.finderSearchBundle.calculatorAnswer
                        if (calcAnswer != null) {
                            item(key = "finder_calculator_card") {
                                com.freelauncher.app.ui.components.LiquidGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 18.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${state.searchQuery} =",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        Text(
                                            text = calcAnswer,
                                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        // Matching Apps
                        if (matchingApps.isNotEmpty()) {
                            items(
                                items = matchingApps,
                                key = { "search_${it.id}" }
                            ) { app ->
                                val appTextAlignment = when (state.allAppsAlignment) {
                                    com.freelauncher.app.data.models.AllAppsAlignment.LEFT -> TextAlign.Start
                                    com.freelauncher.app.data.models.AllAppsAlignment.CENTER -> TextAlign.Center
                                    com.freelauncher.app.data.models.AllAppsAlignment.RIGHT -> TextAlign.End
                                }
                                val boxContentAlignment = when (state.allAppsAlignment) {
                                    com.freelauncher.app.data.models.AllAppsAlignment.LEFT -> Alignment.CenterStart
                                    com.freelauncher.app.data.models.AllAppsAlignment.CENTER -> Alignment.Center
                                    com.freelauncher.app.data.models.AllAppsAlignment.RIGHT -> Alignment.CenterEnd
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .combinedClickable(
                                            onClick = {
                                                LauncherHaptics.playClick(context)
                                                onLaunchApp(app)
                                            },
                                            onLongClick = {
                                                LauncherHaptics.playClick(context)
                                                onLongPressApp(app)
                                            }
                                        )
                                        .padding(vertical = 5.dp),
                                    contentAlignment = boxContentAlignment
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = when (state.allAppsAlignment) {
                                            com.freelauncher.app.data.models.AllAppsAlignment.LEFT -> Arrangement.Start
                                            com.freelauncher.app.data.models.AllAppsAlignment.CENTER -> Arrangement.Center
                                            com.freelauncher.app.data.models.AllAppsAlignment.RIGHT -> Arrangement.End
                                        }
                                    ) {
                                        if (state.iconDisplayMode != com.freelauncher.app.data.models.IconDisplayMode.TEXT_ONLY && state.allAppsAlignment == com.freelauncher.app.data.models.AllAppsAlignment.LEFT) {
                                            com.freelauncher.app.ui.components.AppIcon(
                                                app = app,
                                                mode = state.iconDisplayMode,
                                                iconPackPackage = state.selectedIconPackPackage,
                                                iconPackManager = effectiveIconPackManager,
                                                minimalConfig = state.minimalIconPackConfig,
                                                size = (22.sp.value * state.sixAppsScale).dp
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                        }

                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontSize = 22.sp * state.sixAppsScale,
                                                fontWeight = FontWeight.Normal,
                                                letterSpacing = 0.3.sp,
                                                textAlign = appTextAlignment
                                            ),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Matching Contacts (OneUI Finder)
                        if (state.finderSearchBundle.contacts.isNotEmpty()) {
                            item(key = "finder_contacts_header") {
                                Text(
                                    text = "CONTACTS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                )
                            }
                            items(
                                items = state.finderSearchBundle.contacts,
                                key = { "contact_${it.id}_${it.phoneNumber}" }
                            ) { contact ->
                                com.freelauncher.app.ui.components.LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            try {
                                                val dialIntent = Intent(Intent.ACTION_DIAL, "tel:${contact.phoneNumber}".toUri()).apply {
                                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                                }
                                                context.startActivity(dialIntent)
                                            } catch (_: Exception) {}
                                        },
                                    cornerRadius = 16.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = contact.name,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = contact.phoneNumber,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        Text(
                                            text = "CALL",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        // Matching App Deep Shortcuts (OneUI Finder)
                        if (state.finderSearchBundle.shortcuts.isNotEmpty()) {
                            item(key = "finder_shortcuts_header") {
                                Text(
                                    text = "APP ACTIONS & SHORTCUTS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                )
                            }
                            items(
                                items = state.finderSearchBundle.shortcuts,
                                key = { "shortcut_${it.packageName}_${it.id}" }
                            ) { sc ->
                                com.freelauncher.app.ui.components.LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            try {
                                                val launchIntent = context.packageManager.getLaunchIntentForPackage(sc.packageName)
                                                if (launchIntent != null) {
                                                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    context.startActivity(launchIntent)
                                                }
                                            } catch (_: Exception) {}
                                        },
                                    cornerRadius = 16.dp
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = sc.shortLabel,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${sc.appLabel} • ${sc.longLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }

                        // Matching Files & Documents (OneUI Finder)
                        if (state.finderSearchBundle.files.isNotEmpty()) {
                            item(key = "finder_files_header") {
                                Text(
                                    text = "DEVICE FILES & MEDIA",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                )
                            }
                            items(
                                items = state.finderSearchBundle.files,
                                key = { "file_${it.path}_${it.name}" }
                            ) { fileRes ->
                                com.freelauncher.app.ui.components.LiquidGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 16.dp
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = fileRes.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = fileRes.path,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Matching Calendar Events
                        if (state.finderSearchBundle.calendarEvents.isNotEmpty()) {
                            item(key = "finder_calendar_header") {
                                Text(
                                    text = "CALENDAR EVENTS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                )
                            }
                            items(
                                items = state.finderSearchBundle.calendarEvents,
                                key = { "cal_${it.id}" }
                            ) { cal ->
                                com.freelauncher.app.ui.components.LiquidGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 16.dp
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = cal.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (cal.location.isNotBlank()) {
                                            Text(
                                                text = cal.location,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Root System Index Results (when root is enabled)
                        if (state.finderSearchBundle.rootResults.isNotEmpty()) {
                            item(key = "finder_root_header") {
                                Text(
                                    text = "ROOT SYSTEM PACKAGES (SU)",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                )
                            }
                            items(
                                items = state.finderSearchBundle.rootResults,
                                key = { "root_${it.commandOrPath}" }
                            ) { rootRes ->
                                com.freelauncher.app.ui.components.LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            UniversalSearchManager.launchRootPackageMain(context, rootRes.commandOrPath)
                                        },
                                    cornerRadius = 16.dp
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = rootRes.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = rootRes.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }

                        // Matching Settings
                        if (matchingSettings.isNotEmpty()) {
                            items(
                                items = matchingSettings,
                                key = { "setting_${it.intentAction}" }
                            ) { setting ->
                                com.freelauncher.app.ui.components.LiquidGlassCard(
                                    cornerRadius = 16.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            try {
                                                context.startActivity(Intent(setting.intentAction).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                                            } catch (_: Exception) {}
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = setting.title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = setting.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Web Search & YouTube Search Shortcuts (when user typed a search query)
                    if (state.searchQuery.isNotBlank()) {
                        item(key = "web_search_item") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        try {
                                            val webIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                                                putExtra(SearchManager.QUERY, state.searchQuery)
                                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                            }
                                            context.startActivity(webIntent)
                                        } catch (_: Exception) {
                                            try {
                                                val browserIntent = Intent(
                                                    Intent.ACTION_VIEW,
                                                    "https://www.google.com/search?q=${Uri.encode(state.searchQuery)}".toUri()
                                                ).apply {
                                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                                }
                                                context.startActivity(browserIntent)
                                            } catch (_: Exception) {}
                                        }
                                    }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Language,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Search Google for \"${state.searchQuery}\"",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 16.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Open web browser search",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }

                        item(key = "youtube_search_item") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        try {
                                            context.startActivity(UniversalSearchManager.getYouTubeSearchIntent(state.searchQuery))
                                        } catch (_: Exception) {
                                            try {
                                                context.startActivity(UniversalSearchManager.getYouTubeWebSearchIntent(state.searchQuery))
                                            } catch (_: Exception) {}
                                        }
                                    }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFFF0000).copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Language,
                                        contentDescription = null,
                                        tint = Color(0xFFFF0000),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Search YouTube for \"${state.searchQuery}\"",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 16.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Open YouTube app or web",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Redesigned Floating Bottom Search Dock (Liquid Glass + Tinted Icon Badge + Expressive Typography)
        if (!state.isScribbleSearchMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                val pillFill = androidx.compose.ui.graphics.Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    )
                )
                val pillBorder = androidx.compose.ui.graphics.Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.60f),
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.20f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(pillFill, RoundedCornerShape(28.dp))
                        .border(1.2.dp, pillBorder, RoundedCornerShape(28.dp))
                        .clickable {
                            isSearchFocused = true
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 10.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Tinted Circular Search Emblem
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.90f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            if (state.searchQuery.isEmpty() && !isSearchFocused) {
                                Text(
                                    text = if (state.isSearchOnlyMode) "Search apps, contacts, files..." else "Search apps (fuzzy enabled)...",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Normal,
                                        letterSpacing = 0.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                                    maxLines = 1
                                )
                            }

                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = {
                                    onSearchQueryChange(it)
                                    isSearchFocused = true
                                },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                            )
                        }

                        if (state.searchQuery.isNotEmpty()) {
                            Surface(
                                onClick = {
                                    onSearchQueryChange("")
                                    isSearchFocused = false
                                    keyboardController?.hide()
                                    if (state.isSearchOnlyMode) {
                                        onNavigate(LauncherScreen.HOME)
                                    }
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "${state.installedApps.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live Smooth Ink Drawing Canvas Overlay for Scribble Search
        if (state.enableScribbleSearch) {
            com.freelauncher.app.ui.components.ScribbleCanvas(
                strokes = scribbleStrokes,
                currentStroke = currentStroke,
                strokeColor = MaterialTheme.colorScheme.primary,
                strokeWidth = state.scribbleTunerConfig.baseSizeDp.dp,
                tunerConfig = state.scribbleTunerConfig
            )
        }
    }
}

