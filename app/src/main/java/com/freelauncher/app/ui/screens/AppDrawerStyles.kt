package com.freelauncher.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.data.models.IconDisplayMode
import com.freelauncher.app.data.service.IconPackManager
import com.freelauncher.app.data.service.InstalledAppMatcher
import com.freelauncher.app.ui.components.AppIcon
import com.freelauncher.app.ui.components.LiquidGlassCard
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.util.TrackScrollHaptics
import com.freelauncher.app.ui.viewmodel.LauncherScreen
import com.freelauncher.app.ui.viewmodel.LauncherUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun rememberScrollAwareFabVisibility(listState: androidx.compose.foundation.lazy.LazyListState): Boolean {
    var visible by remember { mutableStateOf(true) }
    var prevIndex by remember { mutableIntStateOf(listState.firstVisibleItemIndex) }
    var prevOffset by remember { mutableIntStateOf(listState.firstVisibleItemScrollOffset) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (idx, off) ->
                if (idx == 0 && off < 36) {
                    visible = true
                } else {
                    val delta = (idx - prevIndex) * 1000 + (off - prevOffset)
                    if (delta > 18) visible = false
                    else if (delta < -14) visible = true
                }
                prevIndex = idx
                prevOffset = off
            }
    }
    return visible
}

/**
 * Cute floating bottom-right search icon that expands into a full-width glass search pill
 * and automatically pops up the soft keyboard.
 */
@Composable
fun BoxScope.ExpandableBottomRightSearchDock(
    query: String,
    isExpanded: Boolean,
    appCount: Int,
    focusRequester: FocusRequester,
    onExpand: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCollapse: () -> Unit,
    isVisible: Boolean = true
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val showExpanded = isExpanded || query.isNotBlank()

    LaunchedEffect(showExpanded) {
        if (showExpanded) {
            delay(80.milliseconds)
            try {
                focusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Throwable) {}
        }
    }

    val searchBarConfig by com.freelauncher.app.ui.util.SearchBarBlurStore.observe(context).collectAsState()
    androidx.compose.animation.AnimatedVisibility(
        visible = isVisible || showExpanded,
        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)) +
            androidx.compose.animation.slideInVertically(
                animationSpec = androidx.compose.animation.core.tween(220),
                initialOffsetY = { it / 2 }
            ),
        exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150)) +
            androidx.compose.animation.slideOutVertically(
                animationSpec = androidx.compose.animation.core.tween(160),
                targetOffsetY = { it / 2 }
            ),
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .imePadding()
            .padding(horizontal = 10.dp, vertical = 14.dp)
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
        AnimatedContent(
            targetState = showExpanded,
            transitionSpec = {
                (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) +
                    androidx.compose.animation.scaleIn(
                        androidx.compose.animation.core.spring(dampingRatio = 0.82f, stiffness = 460f),
                        initialScale = 0.88f
                    ))
                    .togetherWith(
                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)) +
                            androidx.compose.animation.scaleOut(
                                androidx.compose.animation.core.tween(160),
                                targetScale = 0.90f
                            )
                    )
            },
            label = "bottom_right_search_expand"
        ) { expanded ->
            if (!expanded) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            LauncherHaptics.playClick(context)
                            onExpand()
                        }
                        .testTag("all_apps_expand_search_fab"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search Apps",
                        tint = Color.White.copy(alpha = 0.94f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else {
                val pillBorder = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.14f),
                        Color.White.copy(alpha = 0.08f)
                    )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .border(0.9.dp, pillBorder, RoundedCornerShape(28.dp))
                        .clickable {
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        }
                ) {
                    com.freelauncher.app.ui.util.SearchBarGlassBackdrop(
                        config = searchBarConfig,
                        cornerRadius = 28.dp,
                        modifier = Modifier.matchParentSize()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 10.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search apps",
                                tint = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Search $appCount apps...",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                    color = Color.White.copy(alpha = 0.58f),
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = Color.White.copy(alpha = 0.95f),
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

                        Surface(
                            onClick = {
                                LauncherHaptics.playClick(context)
                                onQueryChange("")
                                keyboardController?.hide()
                                onCollapse()
                            },
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Collapse search",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

/**
 * iOS-Style App Library with Liquid Glass 2x2 category folders, full icon pack integration,
 * expandable folder sheets, and the cute bottom-right expandable search icon.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IosAppLibraryDrawer(
    state: LauncherUiState,
    onLaunchApp: (AppItem) -> Unit,
    onLongPressApp: (AppItem) -> Unit,
    onNavigate: (LauncherScreen) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSettings: () -> Unit,
    iconPackManager: IconPackManager?,
    modifier: Modifier = Modifier,
    onOpenCategoryManager: () -> Unit = {},
    onOpenIconPackSheet: () -> Unit = {},
    onMoveAppInFolder: (categoryId: String, orderedIds: List<String>, appId: String, delta: Int) -> Unit = { _, _, _, _ -> },
    onPromoteAppInFolder: (categoryId: String, orderedIds: List<String>, appId: String) -> Unit = { _, _, _ -> },
    onResetFolderOrder: (categoryId: String) -> Unit = {}
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val colCount = if (isLandscape) 3 else 2
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val density = LocalDensity.current
    val effectiveIconPackManager = remember(context, iconPackManager) {
        iconPackManager ?: IconPackManager(context)
    }
    val gridIconMode = remember(state.iconDisplayMode) {
        if (state.iconDisplayMode == IconDisplayMode.TEXT_ONLY) IconDisplayMode.ORIGINAL else state.iconDisplayMode
    }

    var isSearchExpanded by remember { mutableStateOf(false) }
    var expandedFolderId by remember { mutableStateOf<String?>(null) }
    var isArrangingFolder by remember { mutableStateOf(false) }
    var folderScale by remember(context) {
        mutableStateOf(context.getSharedPreferences("ios_drawer", android.content.Context.MODE_PRIVATE).getFloat("folder_scale", 1f).coerceIn(0.8f, 1.3f))
    }
    var customFolderSizeEnabled by remember(context) {
        mutableStateOf(context.getSharedPreferences("ios_drawer", android.content.Context.MODE_PRIVATE).getBoolean("custom_folder_size_enabled", false))
    }
    var perFolderScales by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }
    var perFolderWide by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var defaultGridCols by remember(context) {
        mutableIntStateOf(context.getSharedPreferences("ios_drawer", android.content.Context.MODE_PRIVATE).getInt("folder_cols", 3).coerceIn(2, 4))
    }
    var defaultGridRows by remember(context) {
        mutableIntStateOf(context.getSharedPreferences("ios_drawer", android.content.Context.MODE_PRIVATE).getInt("folder_rows", 2).coerceIn(1, 4))
    }
    var perFolderCols by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var perFolderRows by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    LaunchedEffect(state.currentScreen) {
        if (state.currentScreen == LauncherScreen.ALL_APPS) {
            val iosPrefs = context.getSharedPreferences("ios_drawer", android.content.Context.MODE_PRIVATE)
            folderScale = iosPrefs.getFloat("folder_scale", 1f).coerceIn(0.8f, 1.3f)
            customFolderSizeEnabled = iosPrefs.getBoolean("custom_folder_size_enabled", false)
            defaultGridCols = iosPrefs.getInt("folder_cols", 3).coerceIn(2, 4)
            defaultGridRows = iosPrefs.getInt("folder_rows", 2).coerceIn(1, 4)
            val allPrefs = iosPrefs.all
            perFolderScales = allPrefs.entries
                .filter { it.key.startsWith("folder_scale_") && it.value is Float }
                .associate { it.key.removePrefix("folder_scale_") to ((it.value as Float).coerceIn(0.8f, 1.3f)) }
            perFolderWide = allPrefs.entries
                .filter { it.key.startsWith("folder_wide_") && it.value is Boolean }
                .associate { it.key.removePrefix("folder_wide_") to (it.value as Boolean) }
            perFolderCols = allPrefs.entries
                .filter { it.key.startsWith("folder_cols_") && it.value is Int }
                .associate { it.key.removePrefix("folder_cols_") to ((it.value as Int).coerceIn(2, 4)) }
            perFolderRows = allPrefs.entries
                .filter { it.key.startsWith("folder_rows_") && it.value is Int }
                .associate { it.key.removePrefix("folder_rows_") to ((it.value as Int).coerceIn(1, 4)) }
        }
    }
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    LaunchedEffect(state.currentScreen, state.autoShowKeyboardInAllApps) {
        isSearchExpanded = state.currentScreen == LauncherScreen.ALL_APPS && state.autoShowKeyboardInAllApps
    }

    BackHandler(enabled = expandedFolderId != null || isImeVisible || state.searchQuery.isNotBlank() || isSearchExpanded) {
        when {
            expandedFolderId != null -> {
                expandedFolderId = null
                isArrangingFolder = false
            }
            isImeVisible -> {
                keyboardController?.hide()
                focusManager.clearFocus()
            }
            state.searchQuery.isNotBlank() || isSearchExpanded -> {
                onSearchQueryChange("")
                isSearchExpanded = false
            }
        }
    }

    val folderGroups = remember(state.installedApps, state.categories, state.folderAppOrders) {
        val visibleCats = state.categories.filter { !it.isHidden }
        val grouped = visibleCats.mapNotNull { cat ->
            val rawApps = state.installedApps
                .filter { it.categoryId == cat.id || (it.category.name == cat.id && it.categoryId.isBlank()) }
            if (rawApps.isEmpty()) null
            else Triple(
                cat.id,
                cat.title,
                com.freelauncher.app.data.repository.LauncherRepository.applyFolderOrder(
                    rawApps,
                    state.folderAppOrders[cat.id]
                )
            )
        }.toMutableList()

        val placedIds = grouped.flatMap { triple -> triple.third.map { it.id } }.toSet()
        val remaining = state.installedApps.filter { it.id !in placedIds }
        if (remaining.isNotEmpty()) {
            grouped.add(
                Triple(
                    "OTHER",
                    "Other",
                    com.freelauncher.app.data.repository.LauncherRepository.applyFolderOrder(
                        remaining,
                        state.folderAppOrders["OTHER"]
                    )
                )
            )
        }
        grouped
    }

    val matchingApps = remember(state.installedApps, state.searchQuery) {
        if (state.searchQuery.isBlank()) emptyList()
        else InstalledAppMatcher.matchApps(
            state.installedApps,
            state.searchQuery,
            limit = 100,
            isScribbleSearch = false,
            learnedBoosts = com.freelauncher.app.data.service.SearchLearningStore.getBoostsForQuery(context, state.searchQuery)
        )
    }

    LaunchedEffect(state.autoLaunchSingleAllAppsMatch, state.searchQuery, matchingApps) {
        if (state.autoLaunchSingleAllAppsMatch && state.searchQuery.trim().length >= 2 && matchingApps.size == 1) {
            delay(260.milliseconds)
            val soleMatch = matchingApps.firstOrNull()
            if (soleMatch != null && state.searchQuery.trim().length >= 2) {
                keyboardController?.hide()
                onSearchQueryChange("")
                isSearchExpanded = false
                onLaunchApp(soleMatch)
            }
        }
    }

    val listState = rememberLazyListState()
    TrackScrollHaptics(listState)
    val showSearchFab = rememberScrollAwareFabVisibility(listState)

    Box(
        modifier = modifier
            .fillMaxSize()
            .appDrawerTopSwipeToClose(
                isImeVisible = isImeVisible,
                guardRightRailBelowHeader = false,
                onHideIme = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                },
                onCloseDrawer = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    onSearchQueryChange("")
                    isSearchExpanded = false
                    onNavigate(LauncherScreen.HOME)
                }
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .navigationBarsPadding()
            .testTag("ios_app_library_root")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.searchQuery.isNotBlank()) state.searchQuery.lowercase(Locale.ROOT) else "apps",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-0.4).sp,
                            fontSize = 24.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.searchQuery.isNotBlank()) "${matchingApps.size} apps found" else "${folderGroups.size} folders • ${state.installedApps.size} apps",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            onOpenIconPackSheet()
                        },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.Palette, contentDescription = "Customize Icons", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(14.dp))
                            Text("Icons", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground)
                        }
                    }

                    Surface(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            onOpenSettings()
                        },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }

            if (state.searchQuery.isNotBlank()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(matchingApps, key = { it.id.ifBlank { "${it.packageName}/${it.activityName}" } }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .combinedClickable(
                                    onClick = {
                                        keyboardController?.hide()
                                        onLaunchApp(app)
                                    },
                                    onLongClick = {
                                        LauncherHaptics.playLongPress(context)
                                        onLongPressApp(app)
                                    }
                                )
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AppIcon(
                                app = app,
                                mode = gridIconMode,
                                iconPackPackage = state.selectedIconPackPackage,
                                iconPackManager = effectiveIconPackManager,
                                minimalConfig = state.minimalIconPackConfig,
                                size = 42.dp
                            )
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                val rows = remember(folderGroups, colCount, customFolderSizeEnabled, perFolderWide) {
                    if (!customFolderSizeEnabled || colCount <= 1) {
                        folderGroups.chunked(colCount)
                    } else {
                        val built = mutableListOf<List<Triple<String, String, List<AppItem>>>>()
                        val pending = mutableListOf<Triple<String, String, List<AppItem>>>()
                        folderGroups.forEach { group ->
                            val isWide = perFolderWide[group.first] == true
                            if (isWide) {
                                if (pending.isNotEmpty()) {
                                    built.add(pending.toList())
                                    pending.clear()
                                }
                                built.add(listOf(group))
                            } else {
                                pending.add(group)
                                if (pending.size >= colCount) {
                                    built.add(pending.toList())
                                    pending.clear()
                                }
                            }
                        }
                        if (pending.isNotEmpty()) built.add(pending.toList())
                        built
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(rows, key = { r -> r.joinToString("_") { it.first } }) { pair ->
                        val isSingleWideRow = customFolderSizeEnabled && pair.size == 1 && perFolderWide[pair.first().first] == true
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { (catId, catTitle, catApps) ->
                                key(catId) {
                                    val effectiveScale = if (customFolderSizeEnabled) {
                                        perFolderScales[catId] ?: folderScale
                                    } else 1.0f
                                    val effectiveCols = if (customFolderSizeEnabled) {
                                        perFolderCols[catId] ?: defaultGridCols
                                    } else 3
                                    val effectiveRows = if (customFolderSizeEnabled) {
                                        perFolderRows[catId] ?: defaultGridRows
                                    } else 2
                                    CompactSwipeableCategoryFolder(
                                        catTitle = catTitle,
                                        catApps = catApps,
                                        folderScale = effectiveScale,
                                        gridCols = effectiveCols,
                                        gridRows = effectiveRows,
                                        gridIconMode = gridIconMode,
                                        selectedIconPackPackage = state.selectedIconPackPackage,
                                        iconPackManager = effectiveIconPackManager,
                                        minimalConfig = state.minimalIconPackConfig,
                                        onLaunchApp = onLaunchApp,
                                        onLongPressApp = onLongPressApp,
                                        onOpenExpandedFolder = {
                                            LauncherHaptics.playClick(context)
                                            expandedFolderId = catId
                                            isArrangingFolder = false
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            if (!isSingleWideRow && pair.size < colCount) {
                                repeat(colCount - pair.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        ExpandableBottomRightSearchDock(
            query = state.searchQuery,
            isExpanded = isSearchExpanded,
            appCount = state.installedApps.size,
            focusRequester = focusRequester,
            onExpand = { isSearchExpanded = true },
            onQueryChange = onSearchQueryChange,
            onCollapse = { isSearchExpanded = false },
            isVisible = showSearchFab
        )
    }

    val openFolder = expandedFolderId?.let { id -> folderGroups.find { it.first == id } }
    if (openFolder != null) {
        val (openCatId, openTitle, openApps) = openFolder
        val hasCustomOrder = !state.folderAppOrders[openCatId].isNullOrEmpty()
        val orderedIds = remember(openApps) { openApps.map { it.id.ifBlank { it.packageName } } }

        Dialog(onDismissRequest = {
            expandedFolderId = null
            isArrangingFolder = false
        }) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp),
                cornerRadius = 28.dp,
                forceGlass = true
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = openTitle,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (hasCustomOrder && isArrangingFolder) {
                                IconButton(
                                    onClick = {
                                        LauncherHaptics.playClick(context)
                                        onResetFolderOrder(openCatId)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.RestartAlt, contentDescription = "Reset order", modifier = Modifier.size(18.dp))
                                }
                            }
                            FilterChip(
                                selected = isArrangingFolder,
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    isArrangingFolder = !isArrangingFolder
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isArrangingFolder) Icons.Default.Check else Icons.Outlined.SwapHoriz,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = if (isArrangingFolder) "Done" else "Arrange",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                            IconButton(
                                onClick = {
                                    expandedFolderId = null
                                    isArrangingFolder = false
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close folder", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (isArrangingFolder) {
                        Text(
                            text = "Tap arrows to reorder • First 6 apps show on Page 1",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (customFolderSizeEnabled) {
                        val activeCols = perFolderCols[openCatId] ?: defaultGridCols
                        val activeRows = perFolderRows[openCatId] ?: defaultGridRows
                        val isWideFolder = perFolderWide[openCatId] == true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(2 to 2, 3 to 2, 2 to 3, 3 to 3, 4 to 2, 4 to 3).forEach { (cols, rows) ->
                                val isSelected = activeCols == cols && activeRows == rows
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        LauncherHaptics.playTick(context)
                                        perFolderCols = perFolderCols + (openCatId to cols)
                                        perFolderRows = perFolderRows + (openCatId to rows)
                                        context.getSharedPreferences("ios_drawer", android.content.Context.MODE_PRIVATE)
                                            .edit()
                                            .putInt("folder_cols_$openCatId", cols)
                                            .putInt("folder_rows_$openCatId", rows)
                                            .apply()
                                    },
                                    label = { Text("${cols}×${rows}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                            FilterChip(
                                selected = isWideFolder,
                                onClick = {
                                    LauncherHaptics.playTick(context)
                                    val nextWide = !isWideFolder
                                    perFolderWide = perFolderWide + (openCatId to nextWide)
                                    context.getSharedPreferences("ios_drawer", android.content.Context.MODE_PRIVATE)
                                        .edit().putBoolean("folder_wide_$openCatId", nextWide).apply()
                                },
                                label = { Text("Wide", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.heightIn(max = 420.dp)
                    ) {
                        items(openApps.size, key = { idx -> openApps[idx].id.ifBlank { openApps[idx].packageName } }) { idx ->
                            val app = openApps[idx]
                            val appKey = app.id.ifBlank { app.packageName }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .then(
                                        if (isArrangingFolder) Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                        else Modifier.combinedClickable(
                                            onClick = {
                                                expandedFolderId = null
                                                isArrangingFolder = false
                                                onLaunchApp(app)
                                            },
                                            onLongClick = {
                                                LauncherHaptics.playLongPress(context)
                                                expandedFolderId = null
                                                isArrangingFolder = false
                                                onLongPressApp(app)
                                            }
                                        )
                                    )
                                    .padding(6.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    AppIcon(
                                        app = app,
                                        mode = gridIconMode,
                                        iconPackPackage = state.selectedIconPackPackage,
                                        iconPackManager = effectiveIconPackManager,
                                        minimalConfig = state.minimalIconPackConfig,
                                        size = 46.dp
                                    )
                                    if (isArrangingFolder) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (idx < 6) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.align(Alignment.TopEnd)
                                        ) {
                                            Text(
                                                text = "#${idx + 1}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                                color = if (idx < 6) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                if (isArrangingFolder) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = {
                                                LauncherHaptics.playClick(context)
                                                onMoveAppInFolder(openCatId, orderedIds, appKey, -1)
                                            },
                                            enabled = idx > 0,
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move earlier", modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                LauncherHaptics.playClick(context)
                                                onPromoteAppInFolder(openCatId, orderedIds, appKey)
                                            },
                                            enabled = idx > 0,
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move to #1", modifier = Modifier.size(14.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                LauncherHaptics.playClick(context)
                                                onMoveAppInFolder(openCatId, orderedIds, appKey, 1)
                                            },
                                            enabled = idx < openApps.size - 1,
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move later", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact Samsung Large Folder-style horizontal swipeable folder card inside [IosAppLibraryDrawer].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactSwipeableCategoryFolder(
    catTitle: String,
    catApps: List<AppItem>,
    folderScale: Float,
    gridCols: Int = 3,
    gridRows: Int = 2,
    gridIconMode: IconDisplayMode,
    selectedIconPackPackage: String,
    iconPackManager: IconPackManager,
    minimalConfig: com.freelauncher.app.data.models.MinimalIconPackConfig,
    onLaunchApp: (AppItem) -> Unit,
    onLongPressApp: (AppItem) -> Unit,
    onOpenExpandedFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val safeCols = gridCols.coerceIn(2, 4)
    val safeRows = gridRows.coerceIn(1, 4)
    val pageSize = (safeCols * safeRows).coerceAtLeast(1)
    val pages = remember(catApps, pageSize) { catApps.chunked(pageSize) }
    val folderPagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
    var isFirstSettle by remember { mutableStateOf(true) }

    LaunchedEffect(folderPagerState.settledPage) {
        if (isFirstSettle) {
            isFirstSettle = false
        } else {
            LauncherHaptics.playClick(context)
        }
    }

    val cardHeightDp = (52.dp * safeRows + 22.dp) * folderScale
    val slotSizeDp = (when {
        safeCols <= 2 -> 48.dp
        safeCols == 3 -> 42.dp
        else -> 34.dp
    }) * folderScale
    val iconSizeDp = (when {
        safeCols <= 2 -> 40.dp
        safeCols == 3 -> 36.dp
        else -> 28.dp
    }) * folderScale

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .height(cardHeightDp),
            cornerRadius = 20.dp,
            forceGlass = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HorizontalPager(
                    state = folderPagerState,
                    userScrollEnabled = pages.size > 1,
                    beyondViewportPageCount = 1,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { pageIdx ->
                    val pageApps = pages.getOrNull(pageIdx).orEmpty()
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (rowIndex in 0 until safeRows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                for (colIndex in 0 until safeCols) {
                                    val app = pageApps.getOrNull(rowIndex * safeCols + colIndex)
                                    Box(
                                        modifier = Modifier
                                            .size(slotSizeDp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .then(
                                                if (app != null) Modifier.combinedClickable(
                                                    onClick = { onLaunchApp(app) },
                                                    onLongClick = {
                                                        LauncherHaptics.playLongPress(context)
                                                        onLongPressApp(app)
                                                    }
                                                ) else Modifier
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (app != null) {
                                            AppIcon(
                                                app = app,
                                                mode = gridIconMode,
                                                iconPackPackage = selectedIconPackPackage,
                                                iconPackManager = iconPackManager,
                                                minimalConfig = minimalConfig,
                                                size = iconSizeDp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (pages.size > 1) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(pages.size.coerceAtMost(8)) { idx ->
                            val isActive = folderPagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .width(if (isActive) 12.dp else 4.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isActive) MaterialTheme.colorScheme.primary
                                        else Color.White.copy(alpha = 0.35f)
                                    )
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = "$catTitle · ${catApps.size}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp
            ),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onOpenExpandedFolder)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

/**
 * Pixel-Style App Drawer with Material You Suggested Apps row, A-Z icon grid (honoring Icon Pack &
 * Minimal Creator settings), optional Niagara A-Z rail, and expandable bottom-right search icon.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PixelAppDrawer(
    state: LauncherUiState,
    onLaunchApp: (AppItem) -> Unit,
    onLongPressApp: (AppItem) -> Unit,
    onNavigate: (LauncherScreen) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSettings: () -> Unit,
    iconPackManager: IconPackManager?,
    modifier: Modifier = Modifier,
    onOpenIconPackSheet: () -> Unit = {}
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val baseCols = state.pixelDrawerColumns.coerceIn(3, 7)
    val colCount = if (isLandscape) (baseCols + 1).coerceAtMost(7) else baseCols
    val showAppLabels = state.pixelDrawerForceLabels || colCount <= 5
    val effectiveIconSizeDp = state.pixelDrawerIconSizeDp.coerceIn(32, if (colCount >= 7) 44 else if (colCount == 6) 50 else 64).dp
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val density = LocalDensity.current
    val effectiveIconPackManager = remember(context, iconPackManager) {
        iconPackManager ?: IconPackManager(context)
    }
    val gridIconMode = remember(state.iconDisplayMode) {
        if (state.iconDisplayMode == IconDisplayMode.TEXT_ONLY) IconDisplayMode.ORIGINAL else state.iconDisplayMode
    }

    var isSearchExpanded by remember { mutableStateOf(false) }
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    LaunchedEffect(state.currentScreen, state.autoShowKeyboardInAllApps) {
        isSearchExpanded = state.currentScreen == LauncherScreen.ALL_APPS && state.autoShowKeyboardInAllApps
    }

    BackHandler(enabled = isImeVisible || state.searchQuery.isNotBlank() || isSearchExpanded) {
        when {
            isImeVisible -> {
                keyboardController?.hide()
                focusManager.clearFocus()
            }
            state.searchQuery.isNotBlank() || isSearchExpanded -> {
                onSearchQueryChange("")
                isSearchExpanded = false
            }
        }
    }

    val sortedApps = remember(state.installedApps) {
        state.installedApps.sortedBy { it.label.lowercase(Locale.ROOT) }
    }
    val suggestedApps = remember(state.mostUsedApps, sortedApps) {
        state.mostUsedApps.ifEmpty { sortedApps.take(4) }.take(colCount)
    }
    val matchingApps = remember(state.installedApps, state.searchQuery) {
        if (state.searchQuery.isBlank()) emptyList()
        else InstalledAppMatcher.matchApps(
            state.installedApps,
            state.searchQuery,
            limit = 100,
            isScribbleSearch = false,
            learnedBoosts = com.freelauncher.app.data.service.SearchLearningStore.getBoostsForQuery(context, state.searchQuery)
        )
    }

    LaunchedEffect(state.autoLaunchSingleAllAppsMatch, state.searchQuery, matchingApps) {
        if (state.autoLaunchSingleAllAppsMatch && state.searchQuery.trim().length >= 2 && matchingApps.size == 1) {
            delay(260.milliseconds)
            val soleMatch = matchingApps.firstOrNull()
            if (soleMatch != null && state.searchQuery.trim().length >= 2) {
                keyboardController?.hide()
                onSearchQueryChange("")
                isSearchExpanded = false
                onLaunchApp(soleMatch)
            }
        }
    }

    var activeLetterFilter by remember { mutableStateOf<Char?>(null) }
    val displayedApps = remember(state.searchQuery, matchingApps, sortedApps, activeLetterFilter) {
        when {
            state.searchQuery.isNotBlank() -> matchingApps
            activeLetterFilter != null -> sortedApps.filter {
                (it.label.trim().firstOrNull()?.uppercaseChar() ?: '#') == activeLetterFilter
            }
            else -> sortedApps
        }
    }
    val appRows = remember(displayedApps, colCount) { displayedApps.chunked(colCount) }
    val listState = rememberLazyListState()
    TrackScrollHaptics(listState)
    val showSearchFab = rememberScrollAwareFabVisibility(listState)
    val sliderScope = rememberCoroutineScope()
    var activeAlphaBubble by remember { mutableStateOf<Char?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .appDrawerTopSwipeToClose(
                isImeVisible = isImeVisible,
                guardRightRailBelowHeader = state.enableNiagaraAlphabetSlider,
                onHideIme = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                },
                onCloseDrawer = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    onSearchQueryChange("")
                    isSearchExpanded = false
                    onNavigate(LauncherScreen.HOME)
                }
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .navigationBarsPadding()
            .testTag("pixel_app_drawer_root")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            LauncherHaptics.playTick(context)
                            sliderScope.launch { listState.animateScrollToItem(0) }
                        }
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = if (state.searchQuery.isNotBlank()) state.searchQuery.lowercase(Locale.ROOT) else "apps",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-0.5).sp,
                            fontSize = 30.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.searchQuery.isNotBlank()) "${matchingApps.size} apps found" else "${sortedApps.size} apps",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            onOpenIconPackSheet()
                        },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.Palette, contentDescription = "Customize Icons", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(15.dp))
                            Text("Icons", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground)
                        }
                    }

                    Surface(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            onOpenSettings()
                        },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(16.dp))
                            Text("Settings", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = if (state.enableNiagaraAlphabetSlider && state.searchQuery.isBlank()) 32.dp else 18.dp,
                        top = 6.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (state.searchQuery.isBlank() && activeLetterFilter == null && suggestedApps.isNotEmpty()) {
                        item(key = "pixel_suggestions_card") {
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 22.dp,
                                forceGlass = true
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "SUGGESTED",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.2.sp,
                                            fontSize = 10.sp
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        suggestedApps.forEach { app ->
                                            PixelGridAppTile(
                                                app = app,
                                                iconMode = gridIconMode,
                                                iconPackPackage = state.selectedIconPackPackage,
                                                iconPackManager = effectiveIconPackManager,
                                                minimalConfig = state.minimalIconPackConfig,
                                                iconSize = effectiveIconSizeDp,
                                                showLabel = showAppLabels,
                                                onClick = { onLaunchApp(app) },
                                                onLongClick = {
                                                    LauncherHaptics.playLongPress(context)
                                                    onLongPressApp(app)
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.searchQuery.isBlank() && activeLetterFilter != null) {
                        item(key = "pixel_letter_filter_banner") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Apps starting with '${activeLetterFilter}' (${displayedApps.size})",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Surface(
                                    onClick = {
                                        LauncherHaptics.playClick(context)
                                        activeLetterFilter = null
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                    border = androidx.compose.foundation.BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "Show All",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    items(
                        items = appRows,
                        key = { row -> row.first().id.ifBlank { row.first().packageName } }
                    ) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { app ->
                                PixelGridAppTile(
                                    app = app,
                                    iconMode = gridIconMode,
                                    iconPackPackage = state.selectedIconPackPackage,
                                    iconPackManager = effectiveIconPackManager,
                                    minimalConfig = state.minimalIconPackConfig,
                                    iconSize = effectiveIconSizeDp,
                                    showLabel = showAppLabels,
                                    onClick = {
                                        keyboardController?.hide()
                                        onLaunchApp(app)
                                    },
                                    onLongClick = {
                                        LauncherHaptics.playLongPress(context)
                                        onLongPressApp(app)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat((colCount - row.size).coerceAtLeast(0)) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (state.enableNiagaraAlphabetSlider && state.searchQuery.isBlank() && sortedApps.size > 8) {
                    val letters = remember(sortedApps) {
                        sortedApps.map { it.label.trim().firstOrNull()?.uppercaseChar() ?: '#' }.distinct()
                    }
                    var railHeightPx by remember { mutableFloatStateOf(1f) }
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 4.dp, top = 16.dp, bottom = 92.dp)
                            .width(36.dp)
                            .fillMaxHeight()
                            .onSizeChanged { railHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                            .pointerInput(letters, appRows, suggestedApps) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        down.consume()
                                        val pointerId = down.id
                                        val startY = down.position.y
                                        var isDragging = false
                                        var lastLetter: Char? = null

                                        fun letterAt(y: Float): Char {
                                            val frac = (y / railHeightPx).coerceIn(0f, 0.9999f)
                                            return letters[(frac * letters.size).toInt().coerceIn(0, letters.lastIndex)]
                                        }

                                        fun scrubTo(ch: Char) {
                                            if (ch != lastLetter) {
                                                lastLetter = ch
                                                activeAlphaBubble = ch
                                                LauncherHaptics.playTick(context)
                                                val headerCount = if (suggestedApps.isNotEmpty() && activeLetterFilter == null) 1 else 0
                                                val fullRows = sortedApps.chunked(colCount)
                                                val rowIdx = fullRows.indexOfFirst { row ->
                                                    row.any { (it.label.trim().firstOrNull()?.uppercaseChar() ?: '#') == ch }
                                                }
                                                if (rowIdx >= 0) {
                                                    sliderScope.launch { listState.scrollToItem(rowIdx + headerCount) }
                                                }
                                            }
                                        }

                                        val initialLetter = letterAt(startY)
                                        activeAlphaBubble = initialLetter
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val chg = ev.changes.find { it.id == pointerId } ?: break
                                            if (chg.pressed) {
                                                chg.consume()
                                                if (!isDragging && kotlin.math.abs(chg.position.y - startY) > 12f) {
                                                    isDragging = true
                                                    activeLetterFilter = null
                                                }
                                                if (isDragging) {
                                                    scrubTo(letterAt(chg.position.y))
                                                }
                                            } else {
                                                if (!isDragging) {
                                                    LauncherHaptics.playClick(context)
                                                    activeLetterFilter = if (activeLetterFilter == initialLetter) null else initialLetter
                                                    sliderScope.launch { listState.scrollToItem(0) }
                                                }
                                                activeAlphaBubble = null
                                                break
                                            }
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceEvenly,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            letters.forEach { ch ->
                                val isActive = activeAlphaBubble == ch || activeLetterFilter == ch
                                Text(
                                    text = ch.toString(),
                                    fontSize = if (isActive) 12.sp else 10.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f)
                                )
                            }
                        }
                    }

                    activeAlphaBubble?.let { ch ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(64.dp)
                                .graphicsLayer { }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = ch.toString(),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        ExpandableBottomRightSearchDock(
            query = state.searchQuery,
            isExpanded = isSearchExpanded,
            appCount = state.installedApps.size,
            focusRequester = focusRequester,
            onExpand = { isSearchExpanded = true },
            onQueryChange = onSearchQueryChange,
            onCollapse = { isSearchExpanded = false },
            isVisible = showSearchFab
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PixelGridAppTile(
    app: AppItem,
    iconMode: IconDisplayMode,
    iconPackPackage: String,
    iconPackManager: IconPackManager,
    minimalConfig: com.freelauncher.app.data.models.MinimalIconPackConfig,
    iconSize: androidx.compose.ui.unit.Dp = 48.dp,
    showLabel: Boolean = true,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AppIcon(
            app = app,
            mode = iconMode,
            iconPackPackage = iconPackPackage,
            iconPackManager = iconPackManager,
            minimalConfig = minimalConfig,
            size = iconSize,
            bareOutline = true
        )
        if (showLabel) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Allows closing any App Drawer style by pulling/swiping down from the top header
 * (title, "Icons", and "Settings" controls) or upper region above the keyboard,
 * while keeping the right-edge A-Z rail below the header unblocked.
 */
@Composable
internal fun Modifier.appDrawerTopSwipeToClose(
    isImeVisible: Boolean,
    guardRightRailBelowHeader: Boolean,
    onHideIme: () -> Unit,
    onCloseDrawer: () -> Unit
): Modifier {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val headerSwipeZonePx = with(density) { 170.dp.toPx() }
    val niagaraRailGuardPx = with(density) { 68.dp.toPx() }

    return pointerInput(isImeVisible, guardRightRailBelowHeader, screenWidthPx, screenHeightPx) {
        awaitPointerEventScope {
            while (true) {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val startY = down.position.y
                val startX = down.position.x
                val inTopHeader = startY <= headerSwipeZonePx
                if (!inTopHeader && guardRightRailBelowHeader && startX >= screenWidthPx - niagaraRailGuardPx) {
                    continue
                }
                val pointerId = down.id
                var handled = false

                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.find { it.id == pointerId } ?: break
                    if (change.pressed) {
                        val totalDy = change.position.y - startY
                        val totalDx = change.position.x - startX
                        val thresholdPx = if (inTopHeader) 64f else 95f
                        if (!handled && totalDy > thresholdPx && kotlin.math.abs(totalDy) > kotlin.math.abs(totalDx) * 1.4f) {
                            handled = true
                            if (inTopHeader || startY <= screenHeightPx * 0.42f) {
                                onCloseDrawer()
                            } else if (isImeVisible) {
                                onHideIme()
                            }
                        }
                    } else {
                        break
                    }
                }
            }
        }
    }
}
