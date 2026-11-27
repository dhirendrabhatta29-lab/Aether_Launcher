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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Settings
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
    onCollapse: () -> Unit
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

    Box(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.BottomEnd
    ) {
        AnimatedContent(
            targetState = showExpanded,
            transitionSpec = {
                (fadeIn() + scaleIn(initialScale = 0.85f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.85f))
            },
            label = "bottom_right_search_expand"
        ) { expanded ->
            if (!expanded) {
                Surface(
                    onClick = {
                        LauncherHaptics.playClick(context)
                        onExpand()
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.2.dp,
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
                            )
                        )
                    ),
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("all_apps_expand_search_fab")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search Apps",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            } else {
                val pillFill = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                    )
                )
                val pillBorder = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.62f),
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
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
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search apps",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Search $appCount apps...",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f),
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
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

                        Surface(
                            onClick = {
                                LauncherHaptics.playClick(context)
                                onQueryChange("")
                                keyboardController?.hide()
                                onCollapse()
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Collapse search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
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
    var expandedFolderTitle by remember { mutableStateOf<String?>(null) }
    var expandedFolderApps by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    LaunchedEffect(state.currentScreen, state.autoShowKeyboardInAllApps) {
        isSearchExpanded = state.currentScreen == LauncherScreen.ALL_APPS && state.autoShowKeyboardInAllApps
    }

    BackHandler(enabled = expandedFolderTitle != null || isImeVisible || state.searchQuery.isNotBlank() || isSearchExpanded) {
        when {
            expandedFolderTitle != null -> {
                expandedFolderTitle = null
                expandedFolderApps = emptyList()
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

    val folderGroups = remember(state.installedApps, state.categories) {
        val visibleCats = state.categories.filter { !it.isHidden }
        val grouped = visibleCats.mapNotNull { cat ->
            val apps = state.installedApps
                .filter { it.categoryId == cat.id || (it.category.name == cat.id && it.categoryId.isBlank()) }
                .sortedBy { it.label.lowercase(Locale.ROOT) }
            if (apps.isEmpty()) null else cat.title to apps
        }.toMutableList()

        val placedIds = grouped.flatMap { pair -> pair.second.map { it.id } }.toSet()
        val remaining = state.installedApps.filter { it.id !in placedIds }.sortedBy { it.label.lowercase(Locale.ROOT) }
        if (remaining.isNotEmpty()) {
            grouped.add("Other" to remaining)
        }
        grouped
    }

    val matchingApps = remember(state.installedApps, state.searchQuery) {
        if (state.searchQuery.isBlank()) emptyList()
        else InstalledAppMatcher.matchApps(state.installedApps, state.searchQuery, limit = 100, isScribbleSearch = false)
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .navigationBarsPadding()
            .testTag("ios_app_library_root")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (state.searchQuery.isNotBlank()) state.searchQuery.lowercase(Locale.ROOT) else "app library",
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
                        text = if (state.searchQuery.isNotBlank()) "${matchingApps.size} apps found" else "${folderGroups.size} categories • ${state.installedApps.size} apps",
                        style = MaterialTheme.typography.bodySmall,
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
                val rows = remember(folderGroups) { folderGroups.chunked(2) }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    items(rows, key = { r -> r.joinToString("_") { it.first } }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            pair.forEach { (catTitle, catApps) ->
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    LiquidGlassCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f),
                                        cornerRadius = 26.dp,
                                        forceGlass = true
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                listOf(0, 1).forEach { idx ->
                                                    val app = catApps.getOrNull(idx)
                                                    Box(
                                                        modifier = Modifier
                                                            .size(52.dp)
                                                            .clip(RoundedCornerShape(14.dp))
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
                                                                iconPackPackage = state.selectedIconPackPackage,
                                                                iconPackManager = effectiveIconPackManager,
                                                                minimalConfig = state.minimalIconPackConfig,
                                                                size = 46.dp
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                val app2 = catApps.getOrNull(2)
                                                Box(
                                                    modifier = Modifier
                                                        .size(52.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .then(
                                                            if (app2 != null) Modifier.combinedClickable(
                                                                onClick = { onLaunchApp(app2) },
                                                                onLongClick = {
                                                                    LauncherHaptics.playLongPress(context)
                                                                    onLongPressApp(app2)
                                                                }
                                                            ) else Modifier
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (app2 != null) {
                                                        AppIcon(
                                                            app = app2,
                                                            mode = gridIconMode,
                                                            iconPackPackage = state.selectedIconPackPackage,
                                                            iconPackManager = effectiveIconPackManager,
                                                            minimalConfig = state.minimalIconPackConfig,
                                                            size = 46.dp
                                                        )
                                                    }
                                                }

                                                // 4th quadrant: either 4th app directly or 2x2 mini-cluster opening folder sheet
                                                if (catApps.size <= 4) {
                                                    val app3 = catApps.getOrNull(3)
                                                    Box(
                                                        modifier = Modifier
                                                            .size(52.dp)
                                                            .clip(RoundedCornerShape(14.dp))
                                                            .then(
                                                                if (app3 != null) Modifier.combinedClickable(
                                                                    onClick = { onLaunchApp(app3) },
                                                                    onLongClick = {
                                                                        LauncherHaptics.playLongPress(context)
                                                                        onLongPressApp(app3)
                                                                    }
                                                                ) else Modifier
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (app3 != null) {
                                                            AppIcon(
                                                                app = app3,
                                                                mode = gridIconMode,
                                                                iconPackPackage = state.selectedIconPackPackage,
                                                                iconPackManager = effectiveIconPackManager,
                                                                minimalConfig = state.minimalIconPackConfig,
                                                                size = 46.dp
                                                            )
                                                        }
                                                    }
                                                } else {
                                                    val miniApps = catApps.drop(3).take(4)
                                                    Column(
                                                        modifier = Modifier
                                                            .size(52.dp)
                                                            .clip(RoundedCornerShape(14.dp))
                                                            .background(Color.White.copy(alpha = 0.08f))
                                                            .clickable {
                                                                LauncherHaptics.playClick(context)
                                                                expandedFolderTitle = catTitle
                                                                expandedFolderApps = catApps
                                                            }
                                                            .padding(5.dp),
                                                        verticalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            listOf(0, 1).forEach { mIdx ->
                                                                miniApps.getOrNull(mIdx)?.let { mApp ->
                                                                    AppIcon(
                                                                        app = mApp,
                                                                        mode = gridIconMode,
                                                                        iconPackPackage = state.selectedIconPackPackage,
                                                                        iconPackManager = effectiveIconPackManager,
                                                                        minimalConfig = state.minimalIconPackConfig,
                                                                        size = 18.dp
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            listOf(2, 3).forEach { mIdx ->
                                                                miniApps.getOrNull(mIdx)?.let { mApp ->
                                                                    AppIcon(
                                                                        app = mApp,
                                                                        mode = gridIconMode,
                                                                        iconPackPackage = state.selectedIconPackPackage,
                                                                        iconPackManager = effectiveIconPackManager,
                                                                        minimalConfig = state.minimalIconPackConfig,
                                                                        size = 18.dp
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = catTitle,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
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
            onCollapse = { isSearchExpanded = false }
        )
    }

    val openTitle = expandedFolderTitle
    if (openTitle != null) {
        Dialog(onDismissRequest = { expandedFolderTitle = null }) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp),
                cornerRadius = 28.dp,
                forceGlass = true
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.90f))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = openTitle,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(onClick = { expandedFolderTitle = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close folder")
                        }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.heightIn(max = 400.dp)
                    ) {
                        items(expandedFolderApps, key = { it.id.ifBlank { it.packageName } }) { app ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .combinedClickable(
                                        onClick = {
                                            expandedFolderTitle = null
                                            onLaunchApp(app)
                                        },
                                        onLongClick = {
                                            LauncherHaptics.playLongPress(context)
                                            expandedFolderTitle = null
                                            onLongPressApp(app)
                                        }
                                    )
                                    .padding(6.dp)
                            ) {
                                AppIcon(
                                    app = app,
                                    mode = gridIconMode,
                                    iconPackPackage = state.selectedIconPackPackage,
                                    iconPackManager = effectiveIconPackManager,
                                    minimalConfig = state.minimalIconPackConfig,
                                    size = 48.dp
                                )
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val colCount = if (isLandscape) 5 else 4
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
        else InstalledAppMatcher.matchApps(state.installedApps, state.searchQuery, limit = 100, isScribbleSearch = false)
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

    val displayedApps = if (state.searchQuery.isNotBlank()) matchingApps else sortedApps
    val appRows = remember(displayedApps, colCount) { displayedApps.chunked(colCount) }
    val listState = rememberLazyListState()
    TrackScrollHaptics(listState)
    val sliderScope = rememberCoroutineScope()
    var activeAlphaBubble by remember { mutableStateOf<Char?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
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
                Column {
                    Text(
                        text = if (state.searchQuery.isNotBlank()) state.searchQuery.lowercase(Locale.ROOT) else "all apps",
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
                        text = if (state.searchQuery.isNotBlank()) "${matchingApps.size} apps found" else "${sortedApps.size} apps • Pixel Grid",
                        style = MaterialTheme.typography.bodySmall,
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
                    if (state.searchQuery.isBlank() && suggestedApps.isNotEmpty()) {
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
                                                scale = state.sixAppsScale,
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
                                    scale = state.sixAppsScale,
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
                        sortedApps.map { it.label.firstOrNull()?.uppercaseChar() ?: '#' }.distinct()
                    }
                    var railHeightPx by remember { mutableFloatStateOf(1f) }
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 4.dp, top = 16.dp, bottom = 92.dp)
                            .width(34.dp)
                            .fillMaxHeight()
                            .onSizeChanged { railHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                            .pointerInput(letters, appRows) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val pointerId = down.id
                                        var lastLetter: Char? = null
                                        fun jump(y: Float) {
                                            val frac = (y / railHeightPx).coerceIn(0f, 0.999f)
                                            val ch = letters[(frac * letters.size).toInt().coerceIn(0, letters.lastIndex)]
                                            if (ch != lastLetter) {
                                                lastLetter = ch
                                                activeAlphaBubble = ch
                                                LauncherHaptics.playTick(context)
                                                val rowIdx = appRows.indexOfFirst { row ->
                                                    row.any { (it.label.firstOrNull()?.uppercaseChar() ?: '#') == ch }
                                                }
                                                if (rowIdx >= 0) {
                                                    sliderScope.launch { listState.scrollToItem(rowIdx + 1) }
                                                }
                                            }
                                        }
                                        jump(down.position.y)
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val chg = ev.changes.find { it.id == pointerId } ?: break
                                            if (chg.pressed) {
                                                chg.consume()
                                                jump(chg.position.y)
                                            } else {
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
                                Text(
                                    text = ch.toString(),
                                    fontSize = 10.sp,
                                    fontWeight = if (activeAlphaBubble == ch) FontWeight.Bold else FontWeight.Medium,
                                    color = if (activeAlphaBubble == ch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.52f)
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
            onCollapse = { isSearchExpanded = false }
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
    scale: Float,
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
            size = (48f * scale.coerceIn(0.8f, 1.25f)).dp
        )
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
