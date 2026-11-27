package com.freelauncher.app.ui.screens

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.freelauncher.app.data.models.BoundWidgetItem
import com.freelauncher.app.ui.components.LiquidGlassCard
import com.freelauncher.app.ui.components.LiquidGlassWidgetTransformer
import com.freelauncher.app.ui.theme.LiquidGlassPreset
import com.freelauncher.app.ui.viewmodel.LauncherScreen
import com.freelauncher.app.ui.viewmodel.LauncherUiState

@Composable
fun WidgetsScreen(
    state: LauncherUiState,
    appWidgetHost: AppWidgetHost?,
    appWidgetManager: AppWidgetManager?,
    onNavigate: (LauncherScreen) -> Unit,
    onSwipeDirection: (com.freelauncher.app.ui.viewmodel.SwipeDirection) -> Unit = {},
    disableHorizontalSwipe: Boolean = false,
    onTogglePinToHome: (Int) -> Unit = {},
    onRequestBindSystemWidget: (AppWidgetProviderInfo) -> Unit,
    onRemoveBoundWidget: (Int) -> Unit,
    onUpdateWidgetHeight: (Int, Int) -> Unit,
    onLiquidGlassPresetChanged: (LiquidGlassPreset) -> Unit,
    onToggleForceLiquidGlassAllWidgets: (Boolean) -> Unit,
    onAddNote: (String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onOpenPageManager: () -> Unit,
    onToggleWidgetsLock: (Boolean) -> Unit = {},
    onMoveWidget: (Int, Int) -> Unit = { _, _ -> },
    onResizeWidgetGrid: (Int, Int, Int) -> Unit = { _, _, _ -> },
    onToggleAiWidgetLocation: (String) -> Unit = {},
    onRefreshAiWidget: (String) -> Unit = {},
    onRemoveAiWidget: (String) -> Unit = {},
    onLaunchApp: (com.freelauncher.app.data.models.AppItem) -> Unit = {},
    screenTitle: String = "widgets",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showWidgetCatalogDialog by remember { mutableStateOf(false) }
    var quickNoteInput by remember { mutableStateOf("") }
    var totalDragX by remember { mutableFloatStateOf(0f) }
    var isResizingWidget by remember { mutableStateOf(false) }

    // Removable, reorderable & resizable state persisted cleanly in SharedPreferences
    val prefs = remember(context) {
        context.getSharedPreferences("aether_widgets_prefs", android.content.Context.MODE_PRIVATE)
    }
    var showDashboardRow by remember { mutableStateOf(prefs.getBoolean("show_dashboard_row", true)) }
    val dashboardHeightDp = remember { prefs.getInt("dashboard_height_dp", 148) }
    var showQuickNote by remember { mutableStateOf(prefs.getBoolean("show_quick_note", true)) }
    val quickNoteHeightDp = remember { prefs.getInt("quick_note_height_dp", 168) }
    var enabledExtraDefaults by remember {
        val saved = prefs.getString("enabled_extra_defaults", "") ?: ""
        mutableStateOf(saved.split(",").filter { it.isNotBlank() }.distinct())
    }

    val pageAiWidgets = remember(state.aiWidgets) {
        state.aiWidgets.filter { !it.pinnedToHome }
    }

    val activeTokens = remember(
        showDashboardRow,
        showQuickNote,
        enabledExtraDefaults,
        state.boundWidgets,
        pageAiWidgets
    ) {
        buildList {
            if (showDashboardRow) add("def:dashboard")
            if (showQuickNote) add("def:note")
            enabledExtraDefaults.forEach { add("extra:$it") }
            state.boundWidgets.forEach { add("bound:${it.appWidgetId}") }
            pageAiWidgets.forEach { add("ai:${it.id}") }
        }.distinct()
    }

    var unifiedOrder by remember {
        val savedUnified = prefs.getString("unified_widget_order", null)
        val initial = if (!savedUnified.isNullOrBlank()) {
            savedUnified.split(",").filter { it.isNotBlank() }.distinct()
        } else {
            val legacyBuiltin = (prefs.getString("builtin_order", "dashboard,note,bound") ?: "dashboard,note,bound")
                .split(",")
                .filter { it.isNotBlank() }
            buildList {
                legacyBuiltin.forEach { sec ->
                    when (sec) {
                        "dashboard" -> add("def:dashboard")
                        "note" -> add("def:note")
                        "bound" -> state.boundWidgets.forEach { add("bound:${it.appWidgetId}") }
                    }
                }
                enabledExtraDefaults.forEach { add("extra:$it") }
                pageAiWidgets.forEach { add("ai:${it.id}") }
            }.distinct()
        }
        mutableStateOf(initial)
    }

    val reconciledOrder = remember(unifiedOrder, activeTokens) {
        val activeSet = activeTokens.toSet()
        val kept = unifiedOrder.filter { it in activeSet }.distinct()
        val added = activeTokens.filter { it !in kept }
        (kept + added).distinct()
    }

    LaunchedEffect(reconciledOrder) {
        if (reconciledOrder != unifiedOrder || prefs.getString("unified_widget_order", null) == null) {
            unifiedOrder = reconciledOrder
            prefs.edit().putString("unified_widget_order", reconciledOrder.joinToString(",")).apply()
        }
    }

    fun moveUnifiedWidget(token: String, delta: Int) {
        val list = reconciledOrder.toMutableList()
        val idx = list.indexOf(token)
        if (idx == -1) return
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return
        val item = list.removeAt(idx)
        list.add(target, item)
        unifiedOrder = list
        prefs.edit().putString("unified_widget_order", list.joinToString(",")).apply()
    }

    fun addDefaultWidget(id: String) {
        val token = when (id) {
            "dashboard" -> {
                showDashboardRow = true
                prefs.edit().putBoolean("show_dashboard_row", true).apply()
                "def:dashboard"
            }
            "note" -> {
                showQuickNote = true
                prefs.edit().putBoolean("show_quick_note", true).apply()
                "def:note"
            }
            else -> {
                if (id !in enabledExtraDefaults) {
                    val next = (enabledExtraDefaults + id).distinct()
                    enabledExtraDefaults = next
                    prefs.edit().putString("enabled_extra_defaults", next.joinToString(",")).apply()
                }
                "extra:$id"
            }
        }
        if (token !in unifiedOrder) {
            val nextOrder = (unifiedOrder + token).distinct()
            unifiedOrder = nextOrder
            prefs.edit().putString("unified_widget_order", nextOrder.joinToString(",")).apply()
        }
    }

    fun removeDefaultWidget(id: String) {
        when (id) {
            "dashboard" -> {
                showDashboardRow = false
                prefs.edit().putBoolean("show_dashboard_row", false).apply()
            }
            "note" -> {
                showQuickNote = false
                prefs.edit().putBoolean("show_quick_note", false).apply()
            }
            else -> {
                val next = enabledExtraDefaults.filter { it != id }
                enabledExtraDefaults = next
                prefs.edit().putString("enabled_extra_defaults", next.joinToString(",")).apply()
            }
        }
    }

    val boundWidgetById = remember(state.boundWidgets) {
        state.boundWidgets.associateBy { it.appWidgetId }
    }
    val aiWidgetById = remember(pageAiWidgets) {
        pageAiWidgets.associateBy { it.id }
    }

    val horizontalSwipeMod = if (!disableHorizontalSwipe) {
        Modifier.pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = {
                    totalDragX = 0f
                },
                onDragEnd = {
                    if (!isResizingWidget) {
                        val threshold = 65f
                        if (totalDragX > threshold) {
                            onSwipeDirection(com.freelauncher.app.ui.viewmodel.SwipeDirection.RIGHT)
                        } else if (totalDragX < -threshold) {
                            onSwipeDirection(com.freelauncher.app.ui.viewmodel.SwipeDirection.LEFT)
                        }
                    }
                },
                onHorizontalDrag = { change, dragAmount ->
                    if (!isResizingWidget) {
                        change.consume()
                        totalDragX += dragAmount
                    }
                }
            )
        }
    } else Modifier

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .then(horizontalSwipeMod)
            .testTag("widgets_screen_root")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onNavigate(LauncherScreen.HOME) }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Home",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Text(
                text = screenTitle,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-0.5).sp,
                    fontSize = 30.sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onToggleWidgetsLock(!state.isWidgetsLayoutLocked) }) {
                    Icon(
                        imageVector = if (state.isWidgetsLayoutLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                        contentDescription = if (state.isWidgetsLayoutLocked) "Unlock Widget Layout" else "Lock Widget Layout",
                        tint = if (state.isWidgetsLayoutLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                    )
                }
                if (!state.isWidgetsLayoutLocked) {
                    IconButton(onClick = onOpenPageManager) {
                        Icon(
                            imageVector = Icons.Outlined.ViewCarousel,
                            contentDescription = "Arrange Pages",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = { showWidgetCatalogDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add System Widget",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 44.dp)
        ) {
            if (reconciledOrder.isEmpty()) {
                item(key = "widgets_empty_state") {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp,
                        forceGlass = true
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "No widgets on this page",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Add built-in Aether widgets, Nothing/Smart cards, or Android app widgets.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            FilledTonalButton(onClick = { showWidgetCatalogDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Widget")
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = reconciledOrder,
                    key = { _, token -> token }
                ) { idx, token ->
                    val canMoveUp = idx > 0
                    val canMoveDown = idx < reconciledOrder.lastIndex

                    when {
                        token == "def:dashboard" -> {
                            FreeTransformWidgetContainer(
                                widgetKey = "builtin_dashboard",
                                prefs = prefs,
                                isLocked = state.isWidgetsLayoutLocked,
                                defaultHeightDp = dashboardHeightDp,
                                canMoveUp = canMoveUp,
                                canMoveDown = canMoveDown,
                                onMoveUp = { moveUnifiedWidget(token, -1) },
                                onMoveDown = { moveUnifiedWidget(token, 1) },
                                onRemove = { removeDefaultWidget("dashboard") },
                                onResizingChanged = { isResizingWidget = it }
                            ) { targetHeightDp, _ ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(targetHeightDp.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // Weather & Power Glass Tile
                                    LiquidGlassCard(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        cornerRadius = 26.dp,
                                        forceGlass = true
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.WbSunny,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = if (state.isBatteryCharging) "⚡ ${state.batteryLevel}%" else "${state.batteryLevel}%",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }

                                            Column {
                                                Text(
                                                    text = state.weatherText ?: if (state.temperatureUnit == "C") "22°C Clear" else "72°F Clear",
                                                    style = MaterialTheme.typography.titleLarge.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 20.sp
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "Atmosphere & Power",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.secondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    // Active Media Glass Tile
                                    LiquidGlassCard(
                                        modifier = Modifier
                                            .weight(1.25f)
                                            .fillMaxHeight(),
                                        cornerRadius = 26.dp,
                                        forceGlass = true
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(
                                                    text = state.mediaPlaybackInfo.title.ifBlank { "No Active Media" },
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = state.mediaPlaybackInfo.artist.ifBlank { "Play music to control here" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.secondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceEvenly,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                IconButton(onClick = onSkipPrevious, modifier = Modifier.size(32.dp)) {
                                                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = MaterialTheme.colorScheme.onSurface)
                                                }
                                                IconButton(
                                                    onClick = onTogglePlayPause,
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                                                ) {
                                                    Icon(
                                                        imageVector = if (state.mediaPlaybackInfo.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                        contentDescription = "Play/Pause",
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                IconButton(onClick = onSkipNext, modifier = Modifier.size(32.dp)) {
                                                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = MaterialTheme.colorScheme.onSurface)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        token == "def:note" -> {
                            val topNote = state.notes.firstOrNull()
                            FreeTransformWidgetContainer(
                                widgetKey = "builtin_note",
                                prefs = prefs,
                                isLocked = state.isWidgetsLayoutLocked,
                                defaultHeightDp = quickNoteHeightDp,
                                canMoveUp = canMoveUp,
                                canMoveDown = canMoveDown,
                                onMoveUp = { moveUnifiedWidget(token, -1) },
                                onMoveDown = { moveUnifiedWidget(token, 1) },
                                onRemove = { removeDefaultWidget("note") },
                                onResizingChanged = { isResizingWidget = it }
                            ) { targetHeightDp, _ ->
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = targetHeightDp.dp),
                                    cornerRadius = 24.dp,
                                    forceGlass = true
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.EditNote,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "QUICK NOTE",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 1.sp
                                                ),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }

                                        if (topNote != null) {
                                            Text(
                                                text = topNote.content,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = quickNoteInput,
                                                onValueChange = { quickNoteInput = it },
                                                placeholder = { Text("Write a mindful note...", fontSize = 12.sp) },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            FilledTonalButton(
                                                onClick = {
                                                    if (quickNoteInput.isNotBlank()) {
                                                        onAddNote(quickNoteInput.trim())
                                                        quickNoteInput = ""
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text("Save")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        token.startsWith("extra:") -> {
                            val defId = token.removePrefix("extra:")
                            val def = com.freelauncher.app.ui.components.DefaultWidgetsCatalog.all.find { it.id == defId }
                            FreeTransformWidgetContainer(
                                widgetKey = "extra_$defId",
                                prefs = prefs,
                                isLocked = state.isWidgetsLayoutLocked,
                                defaultHeightDp = def?.defaultHeightDp ?: 140,
                                canMoveUp = canMoveUp,
                                canMoveDown = canMoveDown,
                                onMoveUp = { moveUnifiedWidget(token, -1) },
                                onMoveDown = { moveUnifiedWidget(token, 1) },
                                onRemove = { removeDefaultWidget(defId) },
                                onResizingChanged = { isResizingWidget = it }
                            ) { targetHeightDp, _ ->
                                com.freelauncher.app.ui.components.ExtraDefaultWidgetCard(
                                    widgetId = defId,
                                    state = state,
                                    heightDp = targetHeightDp,
                                    onLaunchApp = onLaunchApp
                                )
                            }
                        }

                        token.startsWith("bound:") -> {
                            val appWidgetId = token.removePrefix("bound:").toIntOrNull()
                            val widgetItem = appWidgetId?.let { boundWidgetById[it] }
                            if (widgetItem != null) {
                                FreeTransformWidgetContainer(
                                    widgetKey = "bound_${widgetItem.appWidgetId}",
                                    prefs = prefs,
                                    isLocked = state.isWidgetsLayoutLocked,
                                    defaultHeightDp = widgetItem.heightDp,
                                    canMoveUp = canMoveUp,
                                    canMoveDown = canMoveDown,
                                    onMoveUp = { moveUnifiedWidget(token, -1) },
                                    onMoveDown = { moveUnifiedWidget(token, 1) },
                                    onRemove = { onRemoveBoundWidget(widgetItem.appWidgetId) },
                                    isPinnedToHome = widgetItem.appWidgetId in state.homeWidgetIds,
                                    onTogglePinToHome = { onTogglePinToHome(widgetItem.appWidgetId) },
                                    onHeightCommitted = { newHeight ->
                                        onUpdateWidgetHeight(widgetItem.appWidgetId, newHeight)
                                    },
                                    onResizingChanged = { isResizingWidget = it }
                                ) { targetHeightDp, widthFrac ->
                                    LiquidGlassAppWidgetCard(
                                        item = widgetItem.copy(heightDp = targetHeightDp),
                                        containerWidthFraction = widthFrac,
                                        forceLiquidGlass = state.forceLiquidGlassWidgets || widgetItem.forceLiquidGlass,
                                        appWidgetHost = appWidgetHost,
                                        appWidgetManager = appWidgetManager,
                                        isLayoutLocked = state.isWidgetsLayoutLocked,
                                        isPinnedToHome = widgetItem.appWidgetId in state.homeWidgetIds,
                                        onTogglePinToHome = { onTogglePinToHome(widgetItem.appWidgetId) },
                                        onRemove = { onRemoveBoundWidget(widgetItem.appWidgetId) },
                                        onResizeHeight = { delta ->
                                            val nextHeight = (targetHeightDp + delta).coerceIn(110, 460)
                                            prefs.edit().putInt("bound_${widgetItem.appWidgetId}_h_dp", nextHeight).apply()
                                            onUpdateWidgetHeight(widgetItem.appWidgetId, nextHeight)
                                        }
                                    )
                                }
                            }
                        }

                        token.startsWith("ai:") -> {
                            val aiId = token.removePrefix("ai:")
                            val aiSpec = aiWidgetById[aiId]
                            if (aiSpec != null) {
                                FreeTransformWidgetContainer(
                                    widgetKey = "ai_${aiSpec.id}",
                                    prefs = prefs,
                                    isLocked = state.isWidgetsLayoutLocked,
                                    defaultHeightDp = 160,
                                    canMoveUp = canMoveUp,
                                    canMoveDown = canMoveDown,
                                    onMoveUp = { moveUnifiedWidget(token, -1) },
                                    onMoveDown = { moveUnifiedWidget(token, 1) },
                                    onRemove = { onRemoveAiWidget(aiSpec.id) },
                                    isPinnedToHome = aiSpec.pinnedToHome,
                                    onTogglePinToHome = { onToggleAiWidgetLocation(aiSpec.id) },
                                    onResizingChanged = { isResizingWidget = it }
                                ) { targetHeightDp, _ ->
                                    com.freelauncher.app.ui.components.LiquidGlassAiWidgetCard(
                                        spec = aiSpec,
                                        frostIntensity = state.frostIntensity,
                                        isEditMode = !state.isWidgetsLayoutLocked,
                                        onRemove = { onRemoveAiWidget(aiSpec.id) },
                                        onToggleLocation = { onToggleAiWidgetLocation(aiSpec.id) },
                                        onRefresh = { onRefreshAiWidget(aiSpec.id) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = targetHeightDp.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Add System or Default Widget Button
            if (!state.isWidgetsLayoutLocked) {
                item(key = "add_widget_footer") {
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showWidgetCatalogDialog = true },
                        cornerRadius = 22.dp,
                        forceGlass = true
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Add Default or Installed Widget",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }

    if (showWidgetCatalogDialog) {
        val activeDefaults = buildSet {
            if (showDashboardRow) add("dashboard")
            if (showQuickNote) add("note")
            addAll(enabledExtraDefaults)
        }
        InstalledWidgetPickerDialog(
            appWidgetManager = appWidgetManager,
            activeDefaultWidgetIds = activeDefaults,
            onToggleDefaultWidget = { defId ->
                if (defId in activeDefaults) {
                    removeDefaultWidget(defId)
                } else {
                    addDefaultWidget(defId)
                    showWidgetCatalogDialog = false
                }
            },
            onSelectProvider = { providerInfo ->
                showWidgetCatalogDialog = false
                onRequestBindSystemWidget(providerInfo)
            },
            onDismiss = { showWidgetCatalogDialog = false }
        )
    }
}

@Composable
private fun FreeTransformWidgetContainer(
    widgetKey: String,
    prefs: android.content.SharedPreferences,
    isLocked: Boolean,
    defaultHeightDp: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    isPinnedToHome: Boolean? = null,
    onTogglePinToHome: (() -> Unit)? = null,
    onHeightCommitted: (Int) -> Unit = {},
    onResizingChanged: (Boolean) -> Unit = {},
    content: @Composable (targetHeightDp: Int, widthFraction: Float) -> Unit
) {
    val density = LocalDensity.current
    var widthFraction by remember(widgetKey) {
        mutableFloatStateOf(prefs.getFloat("${widgetKey}_w_frac", 1f).coerceIn(0.45f, 1f))
    }
    var heightDp by remember(widgetKey, defaultHeightDp) {
        mutableIntStateOf(prefs.getInt("${widgetKey}_h_dp", defaultHeightDp).coerceIn(96, 560))
    }
    var alignmentMode by remember(widgetKey) {
        mutableStateOf(prefs.getString("${widgetKey}_align", "center") ?: "center")
    }

    // Sync external height updates (e.g. from Long-Press Menu Dialog)
    LaunchedEffect(defaultHeightDp) {
        heightDp = prefs.getInt("${widgetKey}_h_dp", defaultHeightDp).coerceIn(96, 560)
    }

    val boxAlignment = when (alignmentMode) {
        "left" -> Alignment.CenterStart
        "right" -> Alignment.CenterEnd
        else -> Alignment.Center
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = boxAlignment
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(widthFraction),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!isLocked) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Clean Alignment Cycler Pill (L / C / R without LazyColumn overlap)
                    Surface(
                        onClick = {
                            val nextAlign = when (alignmentMode) {
                                "center" -> "left"
                                "left" -> "right"
                                else -> "center"
                            }
                            alignmentMode = nextAlign
                            prefs.edit().putString("${widgetKey}_align", nextAlign).apply()
                        },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.OpenWith,
                                contentDescription = "Cycle Alignment",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            val alignLabel = when (alignmentMode) {
                                "left" -> "L"
                                "right" -> "R"
                                else -> "C"
                            }
                            Text(
                                text = "Align $alignLabel",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (onTogglePinToHome != null && isPinnedToHome != null) {
                            IconButton(
                                onClick = onTogglePinToHome,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Home,
                                    contentDescription = if (isPinnedToHome) "Unpin from Home" else "Pin to Home",
                                    tint = if (isPinnedToHome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        Text(
                            text = "↑",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .alpha(if (canMoveUp) 1f else 0.30f)
                                .clip(CircleShape)
                                .clickable(enabled = canMoveUp, onClick = onMoveUp)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        Text(
                            text = "↓",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .alpha(if (canMoveDown) 1f else 0.30f)
                                .clip(CircleShape)
                                .clickable(enabled = canMoveDown, onClick = onMoveDown)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        if (alignmentMode != "center" || widthFraction < 0.99f || heightDp != defaultHeightDp) {
                            Text(
                                text = "↺",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        alignmentMode = "center"
                                        widthFraction = 1f
                                        heightDp = defaultHeightDp
                                        prefs.edit()
                                            .remove("${widgetKey}_align")
                                            .remove("${widgetKey}_off_x")
                                            .remove("${widgetKey}_off_y")
                                            .remove("${widgetKey}_w_frac")
                                            .remove("${widgetKey}_h_dp")
                                            .apply()
                                        onHeightCommitted(defaultHeightDp)
                                    }
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remove Widget",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(onClick = onRemove)
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                content(heightDp, widthFraction)

                // Bottom-right corner resize handle (consumes drag cleanly so page swipe never fires)
                if (!isLocked) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 12.dp, bottomEnd = 22.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(28.dp)
                            .pointerInput(widgetKey) {
                                detectDragGestures(
                                    onDragStart = {
                                        onResizingChanged(true)
                                    },
                                    onDragEnd = {
                                        onResizingChanged(false)
                                        prefs.edit()
                                            .putFloat("${widgetKey}_w_frac", widthFraction)
                                            .putInt("${widgetKey}_h_dp", heightDp)
                                            .apply()
                                        onHeightCommitted(heightDp)
                                    },
                                    onDragCancel = {
                                        onResizingChanged(false)
                                        prefs.edit()
                                            .putFloat("${widgetKey}_w_frac", widthFraction)
                                            .putInt("${widgetKey}_h_dp", heightDp)
                                            .apply()
                                        onHeightCommitted(heightDp)
                                    }
                                ) { change, dragAmount ->
                                    change.consume()
                                    val dxDp = with(density) { dragAmount.x.toDp().value }
                                    val dyDp = with(density) { dragAmount.y.toDp().value }
                                    widthFraction = (widthFraction + dxDp / 340f).coerceIn(0.45f, 1f)
                                    heightDp = (heightDp + dyDp.toInt()).coerceIn(96, 560)
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "↘",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassAppWidgetCard(
    item: BoundWidgetItem,
    containerWidthFraction: Float,
    forceLiquidGlass: Boolean,
    appWidgetHost: AppWidgetHost?,
    appWidgetManager: AppWidgetManager?,
    isLayoutLocked: Boolean,
    isPinnedToHome: Boolean,
    onTogglePinToHome: () -> Unit,
    onRemove: () -> Unit,
    onResizeHeight: (Int) -> Unit
) {
    val configuration = LocalConfiguration.current
    val providerInfo = remember(item.appWidgetId, appWidgetManager) {
        try {
            appWidgetManager?.getAppWidgetInfo(item.appWidgetId)
        } catch (_: Exception) {
            null
        }
    }
    val widgetWidthDp = remember(configuration.screenWidthDp, containerWidthFraction) {
        ((configuration.screenWidthDp - 40) * containerWidthFraction - 20).toInt().coerceAtLeast(100)
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(item.heightDp.dp),
        cornerRadius = 26.dp,
        forceGlass = true
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Subtle header label shown while editing so widget identity is always clear
            if (!isLayoutLocked) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Widgets,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = item.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            fontSize = 10.sp
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Hosted AppWidget View with automatic Liquid Glass override & size sync
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                if (appWidgetHost != null && providerInfo != null) {
                    var showWidgetMenu by remember(item.appWidgetId) { mutableStateOf(false) }
                    AndroidView(
                        factory = { ctx ->
                            val container = com.freelauncher.app.ui.components.LongPressWidgetContainer(ctx) {
                                if (!isLayoutLocked) showWidgetMenu = true
                            }
                            val hostView = appWidgetHost.createView(ctx.applicationContext, item.appWidgetId, providerInfo).apply {
                                setAppWidget(item.appWidgetId, providerInfo)
                                LiquidGlassWidgetTransformer.applyLiquidGlassTransform(this, forceLiquidGlass)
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
                            container.onLongPress = {
                                if (!isLayoutLocked) showWidgetMenu = true
                            }
                            val child = container.getChildAt(0)
                            if (child is android.appwidget.AppWidgetHostView) {
                                LiquidGlassWidgetTransformer.applyLiquidGlassTransform(child, forceLiquidGlass)
                                val targetSizeKey = widgetWidthDp to item.heightDp
                                if (container.tag != targetSizeKey) {
                                    container.tag = targetSizeKey
                                    try {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            val size = SizeF(widgetWidthDp.toFloat(), item.heightDp.toFloat())
                                            child.updateAppWidgetSize(Bundle.EMPTY, listOf(size))
                                        } else {
                                            @Suppress("DEPRECATION")
                                            child.updateAppWidgetSize(Bundle.EMPTY, widgetWidthDp, item.heightDp, widgetWidthDp, item.heightDp)
                                        }
                                    } catch (_: Throwable) {}
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    if (showWidgetMenu) {
                        AlertDialog(
                            onDismissRequest = { showWidgetMenu = false },
                            title = { Text(item.label) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Resize Height (${item.heightDp}dp)")
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilledTonalButton(onClick = { onResizeHeight(-40) }) { Text("-") }
                                            FilledTonalButton(onClick = { onResizeHeight(40) }) { Text("+") }
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onTogglePinToHome()
                                            showWidgetMenu = false
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (isPinnedToHome) "Unpin from Home Screen" else "Pin to Home Screen")
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        showWidgetMenu = false
                                        onRemove()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                                ) {
                                    Text("Remove Widget", color = Color.White)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showWidgetMenu = false }) { Text("Done") }
                            }
                        )
                    }
                } else {
                    Text(
                        text = "${item.label} (Widget Ready)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun InstalledWidgetPickerDialog(
    appWidgetManager: AppWidgetManager?,
    activeDefaultWidgetIds: Set<String> = emptySet(),
    onToggleDefaultWidget: (String) -> Unit = {},
    onSelectProvider: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val pm = context.packageManager
    var searchQuery by remember { mutableStateOf("") }
    fun safeProviderLabel(info: AppWidgetProviderInfo): String = try {
        info.loadLabel(pm)?.toString() ?: info.provider.shortClassName
    } catch (_: Throwable) {
        info.provider.shortClassName
    }

    val providers = remember(appWidgetManager) {
        try {
            appWidgetManager?.installedProviders?.sortedBy { info ->
                safeProviderLabel(info)
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }
    val filteredDefaults = remember(searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) com.freelauncher.app.ui.components.DefaultWidgetsCatalog.all
        else com.freelauncher.app.ui.components.DefaultWidgetsCatalog.all.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.subtitle.contains(q, ignoreCase = true) ||
                it.styleTag.contains(q, ignoreCase = true)
        }
    }
    val filteredProviders = remember(providers, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) providers
        else providers.filter { info ->
            val label = safeProviderLabel(info)
            label.contains(q, ignoreCase = true) || info.provider.packageName.contains(q, ignoreCase = true)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f),
            cornerRadius = 26.dp,
            forceGlass = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Add Widget",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Search Aether defaults & installed app widgets",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search widgets (Nothing, Smart, Clock, Pomodoro...)", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filteredDefaults.isNotEmpty()) {
                        item(key = "header_defaults") {
                            Text(
                                text = "AETHER DEFAULT WIDGETS (${filteredDefaults.size})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        itemsIndexed(filteredDefaults, key = { _, def -> "def_${def.id}" }) { _, def ->
                            val isAdded = def.id in activeDefaultWidgetIds
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isAdded) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleDefaultWidget(def.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = def.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = def.styleTag,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = def.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    if (isAdded) {
                                        Text(
                                            text = "Added · Tap to remove",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Add Default",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredProviders.isNotEmpty()) {
                        item(key = "header_system") {
                            Text(
                                text = "INSTALLED APP WIDGETS (${filteredProviders.size})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                            )
                        }
                        itemsIndexed(filteredProviders, key = { _, info -> "${info.provider.packageName}/${info.provider.className}" }) { _, info ->
                            val label = remember(info) { safeProviderLabel(info) }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectProvider(info) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = info.provider.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Add",
                                        tint = MaterialTheme.colorScheme.primary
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
