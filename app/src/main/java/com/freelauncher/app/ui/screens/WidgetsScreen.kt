package com.freelauncher.app.ui.screens

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.freelauncher.app.ui.components.DefaultWidgetsCatalog
import com.freelauncher.app.ui.components.ExtraDefaultWidgetCard
import com.freelauncher.app.ui.components.LiquidGlassAiWidgetCard
import com.freelauncher.app.ui.components.LiquidGlassCard
import com.freelauncher.app.ui.components.LiquidGlassWidgetTransformer
import com.freelauncher.app.ui.theme.LiquidGlassPreset
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.viewmodel.LauncherScreen
import com.freelauncher.app.ui.viewmodel.LauncherUiState
import kotlin.math.roundToInt

private const val GRID_ROW_DP = 96
private const val GRID_GAP_DP = 12

private fun snappedGridHeightDp(rowSpan: Int): Int {
    val r = rowSpan.coerceIn(1, 4)
    return (r * GRID_ROW_DP) + ((r - 1) * GRID_GAP_DP)
}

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
    var totalDragX by remember { mutableFloatStateOf(0f) }
    var isResizingWidget by remember { mutableStateOf(false) }

    val prefs = remember(context) {
        context.getSharedPreferences("aether_widgets_prefs", android.content.Context.MODE_PRIVATE)
    }

    val validExtraIds = remember { DefaultWidgetsCatalog.all.map { it.id }.toSet() - "dashboard" }

    var showDashboardRow by remember { mutableStateOf(prefs.getBoolean("show_dashboard_row", true)) }
    val dashboardHeightDp = remember { prefs.getInt("dashboard_height_dp", 148) }
    var enabledExtraDefaults by remember {
        val seededV8 = prefs.getBoolean("v80_widgets_seeded", false)
        val initial = if (!seededV8) {
            val savedRaw = (prefs.getString("enabled_extra_defaults", "") ?: "")
                .split(",")
                .filter { it in validExtraIds }
            val next = (savedRaw + listOf("bs_calendar", "solar_day_progress")).distinct()
            prefs.edit()
                .putBoolean("v80_widgets_seeded", true)
                .putString("enabled_extra_defaults", next.joinToString(","))
                .apply()
            next
        } else {
            val saved = prefs.getString("enabled_extra_defaults", "") ?: ""
            saved.split(",").filter { it in validExtraIds }.distinct()
        }
        mutableStateOf(initial)
    }

    val pageAiWidgets = remember(state.aiWidgets) {
        state.aiWidgets.filter { !it.pinnedToHome }
    }

    val activeTokens = remember(
        showDashboardRow,
        enabledExtraDefaults,
        state.boundWidgets,
        pageAiWidgets
    ) {
        buildList {
            if (showDashboardRow) add("def:dashboard")
            enabledExtraDefaults.forEach { add("extra:$it") }
            state.boundWidgets.forEach { add("bound:${it.appWidgetId}") }
            pageAiWidgets.forEach { add("ai:${it.id}") }
        }.distinct()
    }

    var unifiedOrder by remember {
        val savedUnified = prefs.getString("unified_widget_order", null)
        val initial = if (!savedUnified.isNullOrBlank()) {
            savedUnified.split(",").filter { it.isNotBlank() && it != "def:note" }.distinct()
        } else {
            buildList {
                add("def:dashboard")
                enabledExtraDefaults.forEach { add("extra:$it") }
                state.boundWidgets.forEach { add("bound:${it.appWidgetId}") }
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

    fun defaultColSpanFor(token: String): Int = when {
        token.startsWith("extra:") -> {
            val id = token.removePrefix("extra:")
            DefaultWidgetsCatalog.all.find { it.id == id }?.defaultColSpan ?: 2
        }
        else -> 2
    }

    fun defaultRowSpanFor(token: String): Int = when {
        token == "def:dashboard" -> 2
        token.startsWith("extra:") -> {
            val id = token.removePrefix("extra:")
            DefaultWidgetsCatalog.all.find { it.id == id }?.defaultRowSpan ?: 2
        }
        token.startsWith("bound:") -> 2
        else -> 2
    }

    var tokenColSpans by remember {
        val map = mutableMapOf<String, Int>()
        reconciledOrder.forEach { token ->
            map[token] = prefs.getInt("${token}_col_span", defaultColSpanFor(token)).coerceIn(1, 2)
        }
        mutableStateOf(map.toMap())
    }

    LaunchedEffect(reconciledOrder) {
        val updated = tokenColSpans.toMutableMap()
        reconciledOrder.forEach { token ->
            if (!updated.containsKey(token)) {
                updated[token] = prefs.getInt("${token}_col_span", defaultColSpanFor(token)).coerceIn(1, 2)
            }
        }
        tokenColSpans = updated
    }

    fun setTokenColSpan(token: String, cols: Int) {
        val clamped = cols.coerceIn(1, 2)
        prefs.edit().putInt("${token}_col_span", clamped).apply()
        tokenColSpans = tokenColSpans.toMutableMap().apply { put(token, clamped) }
    }

    // Pack consecutive colSpan == 1 widgets side-by-side into visual rows!
    val packedRows = remember(reconciledOrder, tokenColSpans) {
        val rows = mutableListOf<List<String>>()
        var pendingHalf: String? = null
        for (token in reconciledOrder) {
            val cols = tokenColSpans[token] ?: defaultColSpanFor(token)
            if (cols == 2) {
                if (pendingHalf != null) {
                    rows.add(listOf(pendingHalf!!))
                    pendingHalf = null
                }
                rows.add(listOf(token))
            } else {
                if (pendingHalf == null) {
                    pendingHalf = token
                } else {
                    rows.add(listOf(pendingHalf!!, token))
                    pendingHalf = null
                }
            }
        }
        if (pendingHalf != null) {
            rows.add(listOf(pendingHalf!!))
        }
        rows.toList()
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
                onDragStart = { totalDragX = 0f },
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

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = screenTitle,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-0.5).sp,
                        fontSize = 30.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (!state.isWidgetsLayoutLocked) {
                    Text(
                        text = "Snap-to-Grid Edit Mode Active",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    LauncherHaptics.playClick(context)
                    onToggleWidgetsLock(!state.isWidgetsLayoutLocked)
                }) {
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
                    IconButton(onClick = {
                        LauncherHaptics.playClick(context)
                        showWidgetCatalogDialog = true
                    }) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Widget",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        val gridStrokeColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 20.dp)
        ) {
            // Snap Grid overlay lines shown while unlocked for visual snap-to-grid editing
            if (!state.isWidgetsLayoutLocked) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val gapPx = GRID_GAP_DP.dp.toPx()
                    val rowHeightPx = GRID_ROW_DP.dp.toPx()
                    val colWidth = (size.width - gapPx) / 2f
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    val rowsToDraw = ((size.height / (rowHeightPx + gapPx)).toInt() + 1).coerceIn(3, 10)
                    for (r in 0 until rowsToDraw) {
                        val y = r * (rowHeightPx + gapPx) + 6.dp.toPx()
                        for (c in 0..1) {
                            val x = c * (colWidth + gapPx)
                            drawRoundRect(
                                color = gridStrokeColor,
                                topLeft = Offset(x, y),
                                size = Size(colWidth, rowHeightPx),
                                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                                style = Stroke(width = 1.dp.toPx(), pathEffect = dashEffect)
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(GRID_GAP_DP.dp),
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
                                    text = "Add Bikram Sambat Calendar, Day Chronometer, World Clock, Daily Habits, or Android app widgets.",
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
                        items = packedRows,
                        key = { _, rowTokens -> rowTokens.joinToString("|") }
                    ) { _, rowTokens ->
                        if (rowTokens.size == 2) {
                            // Two 1-column widgets arranged cleanly side-by-side!
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(GRID_GAP_DP.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                rowTokens.forEach { token ->
                                    val idx = reconciledOrder.indexOf(token)
                                    Box(modifier = Modifier.weight(1f)) {
                                        GridWidgetSlot(
                                            token = token,
                                            isHalfWidthColumn = true,
                                            colSpan = tokenColSpans[token] ?: defaultColSpanFor(token),
                                            defaultRowSpan = defaultRowSpanFor(token),
                                            prefs = prefs,
                                            state = state,
                                            dashboardHeightDp = dashboardHeightDp,
                                            boundWidgetById = boundWidgetById,
                                            aiWidgetById = aiWidgetById,
                                            appWidgetHost = appWidgetHost,
                                            appWidgetManager = appWidgetManager,
                                            canMoveUp = idx > 0,
                                            canMoveDown = idx < reconciledOrder.lastIndex,
                                            onMoveUp = { moveUnifiedWidget(token, -1) },
                                            onMoveDown = { moveUnifiedWidget(token, 1) },
                                            onColSpanChanged = { newCols -> setTokenColSpan(token, newCols) },
                                            onRemoveDefault = { removeDefaultWidget(it) },
                                            onTogglePinToHome = onTogglePinToHome,
                                            onRemoveBoundWidget = onRemoveBoundWidget,
                                            onUpdateWidgetHeight = onUpdateWidgetHeight,
                                            onToggleAiWidgetLocation = onToggleAiWidgetLocation,
                                            onRefreshAiWidget = onRefreshAiWidget,
                                            onRemoveAiWidget = onRemoveAiWidget,
                                            onTogglePlayPause = onTogglePlayPause,
                                            onSkipNext = onSkipNext,
                                            onSkipPrevious = onSkipPrevious,
                                            onLaunchApp = onLaunchApp,
                                            onResizingChanged = { isResizingWidget = it }
                                        )
                                    }
                                }
                            }
                        } else {
                            val token = rowTokens.first()
                            val idx = reconciledOrder.indexOf(token)
                            val cols = tokenColSpans[token] ?: defaultColSpanFor(token)
                            if (cols == 1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(GRID_GAP_DP.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        GridWidgetSlot(
                                            token = token,
                                            isHalfWidthColumn = true,
                                            colSpan = 1,
                                            defaultRowSpan = defaultRowSpanFor(token),
                                            prefs = prefs,
                                            state = state,
                                            dashboardHeightDp = dashboardHeightDp,
                                            boundWidgetById = boundWidgetById,
                                            aiWidgetById = aiWidgetById,
                                            appWidgetHost = appWidgetHost,
                                            appWidgetManager = appWidgetManager,
                                            canMoveUp = idx > 0,
                                            canMoveDown = idx < reconciledOrder.lastIndex,
                                            onMoveUp = { moveUnifiedWidget(token, -1) },
                                            onMoveDown = { moveUnifiedWidget(token, 1) },
                                            onColSpanChanged = { newCols -> setTokenColSpan(token, newCols) },
                                            onRemoveDefault = { removeDefaultWidget(it) },
                                            onTogglePinToHome = onTogglePinToHome,
                                            onRemoveBoundWidget = onRemoveBoundWidget,
                                            onUpdateWidgetHeight = onUpdateWidgetHeight,
                                            onToggleAiWidgetLocation = onToggleAiWidgetLocation,
                                            onRefreshAiWidget = onRefreshAiWidget,
                                            onRemoveAiWidget = onRemoveAiWidget,
                                            onTogglePlayPause = onTogglePlayPause,
                                            onSkipNext = onSkipNext,
                                            onSkipPrevious = onSkipPrevious,
                                            onLaunchApp = onLaunchApp,
                                            onResizingChanged = { isResizingWidget = it }
                                        )
                                    }
                                    if (!state.isWidgetsLayoutLocked) {
                                        Surface(
                                            onClick = { showWidgetCatalogDialog = true },
                                            shape = RoundedCornerShape(24.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(148.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxSize().padding(12.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                Text("Side-by-Side Slot", fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            } else {
                                GridWidgetSlot(
                                    token = token,
                                    isHalfWidthColumn = false,
                                    colSpan = 2,
                                    defaultRowSpan = defaultRowSpanFor(token),
                                    prefs = prefs,
                                    state = state,
                                    dashboardHeightDp = dashboardHeightDp,
                                    boundWidgetById = boundWidgetById,
                                    aiWidgetById = aiWidgetById,
                                    appWidgetHost = appWidgetHost,
                                    appWidgetManager = appWidgetManager,
                                    canMoveUp = idx > 0,
                                    canMoveDown = idx < reconciledOrder.lastIndex,
                                    onMoveUp = { moveUnifiedWidget(token, -1) },
                                    onMoveDown = { moveUnifiedWidget(token, 1) },
                                    onColSpanChanged = { newCols -> setTokenColSpan(token, newCols) },
                                    onRemoveDefault = { removeDefaultWidget(it) },
                                    onTogglePinToHome = onTogglePinToHome,
                                    onRemoveBoundWidget = onRemoveBoundWidget,
                                    onUpdateWidgetHeight = onUpdateWidgetHeight,
                                    onToggleAiWidgetLocation = onToggleAiWidgetLocation,
                                    onRefreshAiWidget = onRefreshAiWidget,
                                    onRemoveAiWidget = onRemoveAiWidget,
                                    onTogglePlayPause = onTogglePlayPause,
                                    onSkipNext = onSkipNext,
                                    onSkipPrevious = onSkipPrevious,
                                    onLaunchApp = onLaunchApp,
                                    onResizingChanged = { isResizingWidget = it }
                                )
                            }
                        }
                    }
                }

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
                                Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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
    }

    if (showWidgetCatalogDialog) {
        val activeDefaults = buildSet {
            if (showDashboardRow) add("dashboard")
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
private fun GridWidgetSlot(
    token: String,
    isHalfWidthColumn: Boolean,
    colSpan: Int,
    defaultRowSpan: Int,
    prefs: android.content.SharedPreferences,
    state: LauncherUiState,
    dashboardHeightDp: Int,
    boundWidgetById: Map<Int, BoundWidgetItem>,
    aiWidgetById: Map<String, com.freelauncher.app.data.service.AiWidgetSpec>,
    appWidgetHost: AppWidgetHost?,
    appWidgetManager: AppWidgetManager?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onColSpanChanged: (Int) -> Unit,
    onRemoveDefault: (String) -> Unit,
    onTogglePinToHome: (Int) -> Unit,
    onRemoveBoundWidget: (Int) -> Unit,
    onUpdateWidgetHeight: (Int, Int) -> Unit,
    onToggleAiWidgetLocation: (String) -> Unit,
    onRefreshAiWidget: (String) -> Unit,
    onRemoveAiWidget: (String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onLaunchApp: (com.freelauncher.app.data.models.AppItem) -> Unit,
    onResizingChanged: (Boolean) -> Unit
) {
    when {
        token == "def:dashboard" -> {
            SnapGridWidgetContainer(
                widgetKey = token,
                prefs = prefs,
                isLocked = state.isWidgetsLayoutLocked,
                colSpan = colSpan,
                defaultRowSpan = defaultRowSpan,
                canMoveUp = canMoveUp,
                canMoveDown = canMoveDown,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown,
                onColSpanChanged = onColSpanChanged,
                onRemove = { onRemoveDefault("dashboard") },
                onResizingChanged = onResizingChanged
            ) { targetHeightDp ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(targetHeightDp.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidGlassCard(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        cornerRadius = 26.dp,
                        forceGlass = true
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (state.isBatteryCharging) "⚡ ${state.batteryLevel}%" else "${state.batteryLevel}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column {
                                Text(
                                    text = state.weatherText ?: if (state.temperatureUnit == "C") "22°C Clear" else "72°F Clear",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("Atmosphere", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }

                    LiquidGlassCard(
                        modifier = Modifier.weight(1.2f).fillMaxHeight(),
                        cornerRadius = 26.dp,
                        forceGlass = true
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = state.mediaPlaybackInfo.title.ifBlank { "No Active Media" },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = state.mediaPlaybackInfo.artist.ifBlank { "Play music" },
                                    style = MaterialTheme.typography.labelSmall,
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
                                IconButton(onClick = onSkipPrevious, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = MaterialTheme.colorScheme.onSurface)
                                }
                                IconButton(
                                    onClick = onTogglePlayPause,
                                    modifier = Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                                ) {
                                    Icon(
                                        imageVector = if (state.mediaPlaybackInfo.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play/Pause",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = onSkipNext, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
            }
        }

        token.startsWith("extra:") -> {
            val defId = token.removePrefix("extra:")
            SnapGridWidgetContainer(
                widgetKey = token,
                prefs = prefs,
                isLocked = state.isWidgetsLayoutLocked,
                colSpan = colSpan,
                defaultRowSpan = defaultRowSpan,
                canMoveUp = canMoveUp,
                canMoveDown = canMoveDown,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown,
                onColSpanChanged = onColSpanChanged,
                onRemove = { onRemoveDefault(defId) },
                onResizingChanged = onResizingChanged
            ) { targetHeightDp ->
                ExtraDefaultWidgetCard(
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
                SnapGridWidgetContainer(
                    widgetKey = token,
                    prefs = prefs,
                    isLocked = state.isWidgetsLayoutLocked,
                    colSpan = colSpan,
                    defaultRowSpan = ((widgetItem.heightDp + GRID_GAP_DP) / (GRID_ROW_DP + GRID_GAP_DP)).coerceIn(1, 4),
                    canMoveUp = canMoveUp,
                    canMoveDown = canMoveDown,
                    onMoveUp = onMoveUp,
                    onMoveDown = onMoveDown,
                    onColSpanChanged = onColSpanChanged,
                    onRemove = { onRemoveBoundWidget(widgetItem.appWidgetId) },
                    isPinnedToHome = widgetItem.appWidgetId in state.homeWidgetIds,
                    onTogglePinToHome = { onTogglePinToHome(widgetItem.appWidgetId) },
                    onHeightCommitted = { newHeight -> onUpdateWidgetHeight(widgetItem.appWidgetId, newHeight) },
                    onResizingChanged = onResizingChanged
                ) { targetHeightDp ->
                    LiquidGlassAppWidgetCard(
                        item = widgetItem.copy(heightDp = targetHeightDp),
                        containerWidthFraction = if (isHalfWidthColumn) 0.48f else 1f,
                        forceLiquidGlass = state.forceLiquidGlassWidgets || widgetItem.forceLiquidGlass,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                        isLayoutLocked = state.isWidgetsLayoutLocked,
                        isPinnedToHome = widgetItem.appWidgetId in state.homeWidgetIds,
                        onTogglePinToHome = { onTogglePinToHome(widgetItem.appWidgetId) },
                        onRemove = { onRemoveBoundWidget(widgetItem.appWidgetId) },
                        onResizeHeight = { delta ->
                            val nextRows = (((targetHeightDp + delta) + GRID_GAP_DP).toFloat() / (GRID_ROW_DP + GRID_GAP_DP)).roundToInt().coerceIn(1, 4)
                            val snapped = snappedGridHeightDp(nextRows)
                            prefs.edit().putInt("${token}_row_span", nextRows).apply()
                            onUpdateWidgetHeight(widgetItem.appWidgetId, snapped)
                        }
                    )
                }
            }
        }

        token.startsWith("ai:") -> {
            val aiId = token.removePrefix("ai:")
            val aiSpec = aiWidgetById[aiId]
            if (aiSpec != null) {
                SnapGridWidgetContainer(
                    widgetKey = token,
                    prefs = prefs,
                    isLocked = state.isWidgetsLayoutLocked,
                    colSpan = colSpan,
                    defaultRowSpan = defaultRowSpan,
                    canMoveUp = canMoveUp,
                    canMoveDown = canMoveDown,
                    onMoveUp = onMoveUp,
                    onMoveDown = onMoveDown,
                    onColSpanChanged = onColSpanChanged,
                    onRemove = { onRemoveAiWidget(aiSpec.id) },
                    isPinnedToHome = aiSpec.pinnedToHome,
                    onTogglePinToHome = { onToggleAiWidgetLocation(aiSpec.id) },
                    onResizingChanged = onResizingChanged
                ) { targetHeightDp ->
                    LiquidGlassAiWidgetCard(
                        spec = aiSpec,
                        frostIntensity = state.frostIntensity,
                        isEditMode = !state.isWidgetsLayoutLocked,
                        onRemove = { onRemoveAiWidget(aiSpec.id) },
                        onToggleLocation = { onToggleAiWidgetLocation(aiSpec.id) },
                        onRefresh = { onRefreshAiWidget(aiSpec.id) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = targetHeightDp.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SnapGridWidgetContainer(
    widgetKey: String,
    prefs: android.content.SharedPreferences,
    isLocked: Boolean,
    colSpan: Int,
    defaultRowSpan: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onColSpanChanged: (Int) -> Unit,
    onRemove: () -> Unit,
    isPinnedToHome: Boolean? = null,
    onTogglePinToHome: (() -> Unit)? = null,
    onHeightCommitted: (Int) -> Unit = {},
    onResizingChanged: (Boolean) -> Unit = {},
    content: @Composable (targetHeightDp: Int) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var rowSpan by remember(widgetKey, defaultRowSpan) {
        mutableIntStateOf(prefs.getInt("${widgetKey}_row_span", defaultRowSpan).coerceIn(1, 4))
    }
    var dragDeltaYDp by remember { mutableFloatStateOf(0f) }
    var dragDeltaXDp by remember { mutableFloatStateOf(0f) }
    val snappedHeight = snappedGridHeightDp(rowSpan)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (!isLocked) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        LauncherHaptics.playTick(context)
                        onColSpanChanged(if (colSpan == 1) 2 else 1)
                    },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                ) {
                    Text(
                        text = "${colSpan}×${rowSpan}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (onTogglePinToHome != null && isPinnedToHome != null) {
                        IconButton(onClick = onTogglePinToHome, modifier = Modifier.size(22.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Home,
                                contentDescription = "Pin to Home",
                                tint = if (isPinnedToHome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = if (colSpan == 1) "←" else "↑",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.alpha(if (canMoveUp) 1f else 0.30f).clip(CircleShape).clickable(enabled = canMoveUp) {
                            LauncherHaptics.playTick(context)
                            onMoveUp()
                        }.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                    Text(
                        text = if (colSpan == 1) "→" else "↓",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.alpha(if (canMoveDown) 1f else 0.30f).clip(CircleShape).clickable(enabled = canMoveDown) {
                            LauncherHaptics.playTick(context)
                            onMoveDown()
                        }.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Remove Widget",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp).clickable {
                            LauncherHaptics.playClick(context)
                            onRemove()
                        }
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            content(snappedHeight)

            if (!isLocked) {
                Surface(
                    shape = RoundedCornerShape(topStart = 12.dp, bottomEnd = 22.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(26.dp)
                        .pointerInput(widgetKey, colSpan, rowSpan) {
                            detectDragGestures(
                                onDragStart = {
                                    dragDeltaYDp = 0f
                                    dragDeltaXDp = 0f
                                    onResizingChanged(true)
                                },
                                onDragEnd = {
                                    dragDeltaYDp = 0f
                                    dragDeltaXDp = 0f
                                    onResizingChanged(false)
                                    prefs.edit().putInt("${widgetKey}_row_span", rowSpan).apply()
                                    onHeightCommitted(snappedGridHeightDp(rowSpan))
                                },
                                onDragCancel = {
                                    dragDeltaYDp = 0f
                                    dragDeltaXDp = 0f
                                    onResizingChanged(false)
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                val dxDp = with(density) { dragAmount.x.toDp().value }
                                val dyDp = with(density) { dragAmount.y.toDp().value }
                                dragDeltaXDp += dxDp
                                dragDeltaYDp += dyDp

                                // Snap horizontally between 1-column and 2-column grid slots
                                if (dragDeltaXDp > 75f && colSpan == 1) {
                                    dragDeltaXDp = 0f
                                    LauncherHaptics.playTick(context)
                                    onColSpanChanged(2)
                                } else if (dragDeltaXDp < -75f && colSpan == 2) {
                                    dragDeltaXDp = 0f
                                    LauncherHaptics.playTick(context)
                                    onColSpanChanged(1)
                                }

                                // Snap vertically by 1 grid row unit
                                val stepDp = (GRID_ROW_DP + GRID_GAP_DP).toFloat()
                                if (dragDeltaYDp > stepDp * 0.65f && rowSpan < 4) {
                                    dragDeltaYDp = 0f
                                    rowSpan += 1
                                    LauncherHaptics.playTick(context)
                                } else if (dragDeltaYDp < -stepDp * 0.65f && rowSpan > 1) {
                                    dragDeltaYDp = 0f
                                    rowSpan -= 1
                                    LauncherHaptics.playTick(context)
                                }
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("↘", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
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
        try { appWidgetManager?.getAppWidgetInfo(item.appWidgetId) } catch (_: Exception) { null }
    }
    val widgetWidthDp = remember(configuration.screenWidthDp, containerWidthFraction) {
        ((configuration.screenWidthDp - 40) * containerWidthFraction - 20).toInt().coerceAtLeast(100)
    }

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth().height(item.heightDp.dp),
        cornerRadius = 26.dp,
        forceGlass = true
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!isLayoutLocked) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                    Text(
                        text = item.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 10.dp, vertical = 6.dp),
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
                            container.onLongPress = { if (!isLayoutLocked) showWidgetMenu = true }
                            val child = container.getChildAt(0)
                            if (child is android.appwidget.AppWidgetHostView) {
                                LiquidGlassWidgetTransformer.applyLiquidGlassTransform(child, forceLiquidGlass)
                                val targetSizeKey = widgetWidthDp to item.heightDp
                                if (container.tag != targetSizeKey) {
                                    container.tag = targetSizeKey
                                    try {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            child.updateAppWidgetSize(Bundle.EMPTY, listOf(SizeF(widgetWidthDp.toFloat(), item.heightDp.toFloat())))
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
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Snap Height (${item.heightDp}dp)")
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilledTonalButton(onClick = { onResizeHeight(-108) }) { Text("-") }
                                            FilledTonalButton(onClick = { onResizeHeight(108) }) { Text("+") }
                                        }
                                    }
                                    OutlinedButton(onClick = { onTogglePinToHome(); showWidgetMenu = false }, modifier = Modifier.fillMaxWidth()) {
                                        Text(if (isPinnedToHome) "Unpin from Home" else "Pin to Home")
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = { showWidgetMenu = false; onRemove() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                                ) { Text("Remove", color = Color.White) }
                            },
                            dismissButton = { TextButton(onClick = { showWidgetMenu = false }) { Text("Done") } }
                        )
                    }
                } else {
                    Text(text = "${item.label} (Ready)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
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
        try { appWidgetManager?.installedProviders?.sortedBy { safeProviderLabel(it) } ?: emptyList() } catch (_: Exception) { emptyList() }
    }
    val filteredDefaults = remember(searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) DefaultWidgetsCatalog.all
        else DefaultWidgetsCatalog.all.filter {
            it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true) || it.styleTag.contains(q, ignoreCase = true)
        }
    }
    val filteredProviders = remember(providers, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) providers
        else providers.filter { safeProviderLabel(it).contains(q, ignoreCase = true) || it.provider.packageName.contains(q, ignoreCase = true) }
    }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.86f), cornerRadius = 26.dp, forceGlass = true) {
            Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)).padding(18.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Add Widget", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                        Text("Aether widgets & installed app widgets", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search widgets (Bikram Sambat, World, Habits...)", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (filteredDefaults.isNotEmpty()) {
                        item(key = "header_defaults") {
                            Text(
                                text = "AETHER DEFAULT WIDGETS (${filteredDefaults.size})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        itemsIndexed(filteredDefaults, key = { _, def -> "def_${def.id}" }) { _, def ->
                            val isAdded = def.id in activeDefaultWidgetIds
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isAdded) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth().clickable { onToggleDefaultWidget(def.id) }
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(def.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                                            Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)) {
                                                Text(def.styleTag, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                            }
                                        }
                                        Text(def.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    }
                                    if (isAdded) {
                                        Text("Added · Remove", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                    } else {
                                        Icon(Icons.Default.Add, contentDescription = "Add", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    if (filteredProviders.isNotEmpty()) {
                        item(key = "header_system") {
                            Text(
                                text = "INSTALLED APP WIDGETS (${filteredProviders.size})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                            )
                        }
                        itemsIndexed(filteredProviders, key = { _, info -> "${info.provider.packageName}/${info.provider.className}" }) { _, info ->
                            val label = remember(info) { safeProviderLabel(info) }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth().clickable { onSelectProvider(info) }
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                                        Text(info.provider.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    }
                                    Icon(Icons.Default.Add, contentDescription = "Add", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
