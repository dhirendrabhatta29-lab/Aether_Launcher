package com.freelauncher.app.ui.screens

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.rememberNestedScrollInteropConnection
import androidx.compose.ui.window.Dialog
import com.freelauncher.app.data.models.BoundWidgetItem
import com.freelauncher.app.data.service.HtmlWidgetItem
import com.freelauncher.app.data.service.HtmlWidgetStore
import com.freelauncher.app.ui.components.DefaultWidgetsCatalog
import com.freelauncher.app.ui.components.ExtraDefaultWidgetCard
import com.freelauncher.app.ui.components.HtmlWidgetCard
import com.freelauncher.app.ui.components.LiquidGlassCard
import com.freelauncher.app.ui.components.LiquidGlassWidgetTransformer
import com.freelauncher.app.ui.components.LocalWidgetAccentOverride
import com.freelauncher.app.ui.components.LocalWidgetM3Palette
import com.freelauncher.app.ui.components.resolveWidgetM3Palette
import com.freelauncher.app.ui.theme.LiquidGlassPreset
import com.freelauncher.app.ui.theme.LocalLiquidGlassPreset
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.viewmodel.LauncherScreen
import com.freelauncher.app.ui.viewmodel.LauncherUiState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val GRID_COLUMNS = 100
private const val MIN_COL_SPAN = 16
private const val MIN_ROW_SPAN = 10
private const val GRID_GAP_DP = 8
private const val MAX_ROW_SPAN = 100

private fun snappedGridHeightDp(rowSpan: Int): Int {
    val r = rowSpan.coerceIn(MIN_ROW_SPAN, MAX_ROW_SPAN)
    return (72f + ((r - MIN_ROW_SPAN) * 488f / (MAX_ROW_SPAN - MIN_ROW_SPAN).toFloat())).roundToInt()
}

@OptIn(ExperimentalFoundationApi::class)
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
    onLaunchApp: (com.freelauncher.app.data.models.AppItem) -> Unit = {},
    onUpdateStickyNote: (String) -> Unit = {},
    screenTitle: String = "widgets",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showWidgetCatalogDialog by remember { mutableStateOf(false) }
    var isEditingSticky by remember { mutableStateOf(false) }
    var stickyDraft by remember(state.homeStickyNoteText) { mutableStateOf(state.homeStickyNoteText) }
    var totalDragX by remember { mutableFloatStateOf(0f) }
    var isResizingWidget by remember { mutableStateOf(false) }

    val prefs = remember(context) {
        context.getSharedPreferences("aether_widgets_prefs", android.content.Context.MODE_PRIVATE)
    }

    LaunchedEffect(Unit) {
        HtmlWidgetStore.ensureLoaded(context)
    }
    val allHtmlWidgets by HtmlWidgetStore.widgets.collectAsState()
    val visibleHtmlWidgets = remember(allHtmlWidgets) {
        allHtmlWidgets.filter { it.showInSelector }
    }
    val htmlWidgetById = remember(visibleHtmlWidgets) {
        visibleHtmlWidgets.associateBy { it.id }
    }

    val validExtraIds = remember { DefaultWidgetsCatalog.all.map { it.id }.toSet() - "dashboard" }

    // Synchronous one-time grid migrations BEFORE reading any saved col/row spans (prevents widget collapse on reopen!)
    remember(prefs) {
        if (!prefs.getBoolean("v85_grid6x12_migrated", false)) {
            val hadV84 = prefs.getBoolean("v84_fine_grid_migrated", false)
            val ed = prefs.edit()
            val allKeys = prefs.all.keys.toList()
            for (k in allKeys) {
                if (k.endsWith("_col_span")) {
                    val oldVal = prefs.getInt(k, if (hadV84) 4 else 2).coerceAtLeast(1)
                    val nextVal = if (hadV84) ((oldVal * 6 + 2) / 4) else (oldVal * 3)
                    ed.putInt(k, nextVal.coerceIn(1, 6))
                } else if (k.endsWith("_row_span")) {
                    val oldVal = prefs.getInt(k, if (hadV84) 4 else 2).coerceAtLeast(1)
                    val nextVal = if (hadV84) ((oldVal * 12 + 4) / 8) else (oldVal * 3)
                    ed.putInt(k, nextVal.coerceIn(1, 12))
                }
            }
            ed.putBoolean("v84_fine_grid_migrated", true)
            ed.putBoolean("v85_grid6x12_migrated", true)
            ed.apply()
        }
        if (!prefs.getBoolean("v104_grid100x100_migrated", false)) {
            val ed = prefs.edit()
            val allKeys = prefs.all.keys.toList()
            for (k in allKeys) {
                if (k.endsWith("_col_span")) {
                    val oldVal = prefs.getInt(k, 6).coerceIn(1, 6)
                    val nextVal = ((oldVal * GRID_COLUMNS + 3) / 6).coerceIn(MIN_COL_SPAN, GRID_COLUMNS)
                    ed.putInt(k, nextVal)
                } else if (k.endsWith("_row_span")) {
                    val oldVal = prefs.getInt(k, 4).coerceIn(1, 12)
                    val nextVal = ((oldVal * MAX_ROW_SPAN + 6) / 12).coerceIn(MIN_ROW_SPAN, MAX_ROW_SPAN)
                    ed.putInt(k, nextVal)
                }
            }
            ed.putBoolean("v104_grid100x100_migrated", true)
            ed.apply()
        }
        true
    }

    var showDashboardRow by remember { mutableStateOf(prefs.getBoolean("show_dashboard_row", true)) }
    val dashboardHeightDp = remember { prefs.getInt("dashboard_height_dp", 168) }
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

    var enabledHtmlWidgetIds by remember {
        val saved = prefs.getString("enabled_html_widgets", "") ?: ""
        mutableStateOf(saved.split(",").filter { it.isNotBlank() }.distinct())
    }
    val activeHtmlWidgetIds = remember(enabledHtmlWidgetIds, htmlWidgetById) {
        enabledHtmlWidgetIds.filter { it in htmlWidgetById }
    }

    val activeTokens = remember(
        showDashboardRow,
        enabledExtraDefaults,
        activeHtmlWidgetIds,
        state.boundWidgets
    ) {
        buildList {
            if (showDashboardRow) add("def:dashboard")
            enabledExtraDefaults.forEach { add("extra:$it") }
            activeHtmlWidgetIds.forEach { add("html:$it") }
            state.boundWidgets.forEach { add("bound:${it.appWidgetId}") }
        }.distinct()
    }

    var unifiedOrder by remember {
        val savedUnified = prefs.getString("unified_widget_order", null)
        val initial = if (!savedUnified.isNullOrBlank()) {
            savedUnified.split(",").filter { it.isNotBlank() && it != "def:note" && it != "extra:daily_habits" && !it.startsWith("ai:") }.distinct()
        } else {
            buildList {
                add("def:dashboard")
                enabledExtraDefaults.forEach { add("extra:$it") }
                state.boundWidgets.forEach { add("bound:${it.appWidgetId}") }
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
            val c6 = DefaultWidgetsCatalog.all.find { it.id == id }?.defaultColSpan ?: 6
            ((c6 * GRID_COLUMNS + 3) / 6).coerceIn(MIN_COL_SPAN, GRID_COLUMNS)
        }
        token.startsWith("html:") -> {
            val id = token.removePrefix("html:")
            htmlWidgetById[id]?.defaultColSpan?.coerceIn(MIN_COL_SPAN, GRID_COLUMNS) ?: GRID_COLUMNS
        }
        else -> GRID_COLUMNS
    }

    fun defaultRowSpanFor(token: String): Int = when {
        token == "def:dashboard" -> 34
        token.startsWith("extra:") -> {
            val id = token.removePrefix("extra:")
            val r12 = DefaultWidgetsCatalog.all.find { it.id == id }?.defaultRowSpan ?: 4
            ((r12 * MAX_ROW_SPAN + 6) / 12).coerceIn(MIN_ROW_SPAN, MAX_ROW_SPAN)
        }
        token.startsWith("html:") -> {
            val id = token.removePrefix("html:")
            htmlWidgetById[id]?.defaultRowSpan?.coerceIn(MIN_ROW_SPAN, MAX_ROW_SPAN) ?: 34
        }
        token.startsWith("bound:") -> 42
        else -> 42
    }

    var tokenColSpans by remember {
        val map = mutableMapOf<String, Int>()
        reconciledOrder.forEach { token ->
            map[token] = prefs.getInt("${token}_col_span", defaultColSpanFor(token)).coerceIn(MIN_COL_SPAN, GRID_COLUMNS)
        }
        mutableStateOf(map.toMap())
    }

    var tokenRowSpans by remember {
        val map = mutableMapOf<String, Int>()
        reconciledOrder.forEach { token ->
            map[token] = prefs.getInt("${token}_row_span", defaultRowSpanFor(token)).coerceIn(MIN_ROW_SPAN, MAX_ROW_SPAN)
        }
        mutableStateOf(map.toMap())
    }

    LaunchedEffect(reconciledOrder) {
        val updatedCols = tokenColSpans.toMutableMap()
        val updatedRows = tokenRowSpans.toMutableMap()
        reconciledOrder.forEach { token ->
            if (!updatedCols.containsKey(token)) {
                updatedCols[token] = prefs.getInt("${token}_col_span", defaultColSpanFor(token)).coerceIn(MIN_COL_SPAN, GRID_COLUMNS)
            }
            if (!updatedRows.containsKey(token)) {
                updatedRows[token] = prefs.getInt("${token}_row_span", defaultRowSpanFor(token)).coerceIn(MIN_ROW_SPAN, MAX_ROW_SPAN)
            }
        }
        tokenColSpans = updatedCols
        tokenRowSpans = updatedRows
    }

    fun setTokenColSpan(token: String, cols: Int) {
        val clamped = cols.coerceIn(MIN_COL_SPAN, GRID_COLUMNS)
        prefs.edit().putInt("${token}_col_span", clamped).apply()
        tokenColSpans = tokenColSpans.toMutableMap().apply { put(token, clamped) }
    }

    fun setTokenRowSpan(token: String, rows: Int) {
        val clamped = rows.coerceIn(MIN_ROW_SPAN, MAX_ROW_SPAN)
        prefs.edit().putInt("${token}_row_span", clamped).apply()
        tokenRowSpans = tokenRowSpans.toMutableMap().apply { put(token, clamped) }
    }

    // Widget Stacks (#7): parentToken -> list of stacked child tokens
    var widgetStacks by remember {
        val raw = prefs.getString("widget_stacks_v1", "") ?: ""
        val map = mutableMapOf<String, List<String>>()
        raw.split(";").forEach { entry ->
            val eq = entry.indexOf('=')
            if (eq > 0) {
                val p = entry.substring(0, eq)
                val kids = entry.substring(eq + 1).split("|").filter { it.isNotBlank() && it != p }
                if (kids.isNotEmpty()) map[p] = kids
            }
        }
        mutableStateOf(map.toMap())
    }
    var stackPickerParentToken by remember { mutableStateOf<String?>(null) }

    fun persistStacks(next: Map<String, List<String>>) {
        val cleaned = next.filterValues { it.isNotEmpty() }
        widgetStacks = cleaned
        val serialized = cleaned.entries.joinToString(";") { (k, v) -> "$k=${v.joinToString("|")}" }
        prefs.edit().putString("widget_stacks_v1", serialized).apply()
    }

    fun addWidgetToStack(parentToken: String, childToken: String) {
        if (parentToken == childToken) return
        val next = widgetStacks.toMutableMap()
        // Remove child from any previous stack and flatten child's own stack into parent
        val childOwnKids = next.remove(childToken).orEmpty()
        val updatedParentKids = (next[parentToken].orEmpty() + childToken + childOwnKids)
            .filter { it != parentToken }
            .distinct()
        next[parentToken] = updatedParentKids
        persistStacks(next)
    }

    fun unstackWidget(parentToken: String) {
        val next = widgetStacks.toMutableMap()
        next.remove(parentToken)
        persistStacks(next)
    }

    fun friendlyTokenName(token: String): String = when {
        token == "def:dashboard" -> "Dashboard"
        token.startsWith("extra:") -> {
            val id = token.removePrefix("extra:")
            DefaultWidgetsCatalog.all.find { it.id == id }?.title ?: id
        }
        token.startsWith("html:") -> {
            val id = token.removePrefix("html:")
            htmlWidgetById[id]?.name ?: "HTML Widget"
        }
        token.startsWith("bound:") -> {
            val wid = token.removePrefix("bound:").toIntOrNull()
            state.boundWidgets.find { it.appWidgetId == wid }?.label ?: "Widget #$wid"
        }
        else -> token
    }

    val stackedChildrenSet = remember(widgetStacks, reconciledOrder) {
        val activeSet = reconciledOrder.toSet()
        widgetStacks.entries
            .filter { it.key in activeSet }
            .flatMap { it.value }
            .filter { it in activeSet }
            .toSet()
    }

    // Greedily pack widgets into 6-column visual rows (supports 3+3, 2+2+2, 1+1+1+1+1+1, 2+4, 6...)
    val packedRows = remember(reconciledOrder, tokenColSpans, stackedChildrenSet) {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        var currentWidth = 0
        for (token in reconciledOrder) {
            if (token in stackedChildrenSet) continue
            val cols = (tokenColSpans[token] ?: defaultColSpanFor(token)).coerceIn(1, GRID_COLUMNS)
            if (currentRow.isNotEmpty() && currentWidth + cols > GRID_COLUMNS) {
                rows.add(currentRow.toList())
                currentRow = mutableListOf()
                currentWidth = 0
            }
            currentRow.add(token)
            currentWidth += cols
            if (currentWidth == GRID_COLUMNS) {
                rows.add(currentRow.toList())
                currentRow = mutableListOf()
                currentWidth = 0
            }
        }
        if (currentRow.isNotEmpty()) {
            rows.add(currentRow.toList())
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

    fun addHtmlWidget(id: String) {
        if (id !in enabledHtmlWidgetIds) {
            val next = (enabledHtmlWidgetIds + id).distinct()
            enabledHtmlWidgetIds = next
            prefs.edit().putString("enabled_html_widgets", next.joinToString(",")).apply()
        }
        val token = "html:$id"
        if (token !in unifiedOrder) {
            val nextOrder = (unifiedOrder + token).distinct()
            unifiedOrder = nextOrder
            prefs.edit().putString("unified_widget_order", nextOrder.joinToString(",")).apply()
        }
    }

    fun removeHtmlWidget(id: String) {
        val next = enabledHtmlWidgetIds.filter { it != id }
        enabledHtmlWidgetIds = next
        prefs.edit().putString("enabled_html_widgets", next.joinToString(",")).apply()
    }

    val boundWidgetById = remember(state.boundWidgets) {
        state.boundWidgets.associateBy { it.appWidgetId }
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
        val widgetsListState = androidx.compose.foundation.lazy.rememberLazyListState()
        val widgetsScope = rememberCoroutineScope()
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

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        LauncherHaptics.playTick(context)
                        widgetsScope.launch { widgetsListState.animateScrollToItem(0) }
                    }
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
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
            // 10x20 subtle reference guide overlay representing 100x100 precision grid while unlocked
            if (!state.isWidgetsLayoutLocked) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cols = 10
                    val rows = 20
                    val dotR = 1.3.dp.toPx()
                    for (c in 1 until cols) {
                        val x = size.width * (c / cols.toFloat())
                        for (r in 1 until rows) {
                            val y = size.height * (r / rows.toFloat())
                            drawCircle(
                                color = gridStrokeColor,
                                radius = if (c == cols / 2 && r % 2 == 0) dotR * 1.45f else dotR,
                                center = Offset(x, y)
                            )
                        }
                    }
                }
            }

            val showWidgetsStickyNote = state.showHomeStickyNote && state.homeElementsConfig.stickyNoteLocation != "home"
            LazyColumn(
                state = widgetsListState,
                // Android widget RemoteViews participate in nested scrolling through the
                // AndroidView bridge. This lets the widgets list take over when a child reaches
                // its vertical scroll boundary, while leaving widget interactions intact.
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(rememberNestedScrollInteropConnection()),
                verticalArrangement = Arrangement.spacedBy(GRID_GAP_DP.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 44.dp)
            ) {
                if (showWidgetsStickyNote) {
                    item(key = "widgets_sticky_note") {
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
                        val csSticky = MaterialTheme.colorScheme
                        val isDarkSticky = csSticky.background.luminance() < 0.5f
                        val m3Sticky = remember(csSticky, isDarkSticky) { resolveWidgetM3Palette("", csSticky, isDarkSticky) }
                        val m3StickyBorder = csSticky.outlineVariant.copy(alpha = if (isDarkSticky) 0.24f else 0.35f)
                        val stickyShape = if (style == "material3" || style == "theme") RoundedCornerShape(24.dp) else RoundedCornerShape(22.dp)
                        val stickyBgMod = when (style) {
                            "classy" -> Modifier
                                .background(Color(0xFFFFF3B0).copy(alpha = 0.88f), RoundedCornerShape(22.dp))
                                .border(1.dp, Color(0xFFE0C568).copy(alpha = 0.7f), RoundedCornerShape(22.dp))
                            "solid" -> Modifier
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.90f), RoundedCornerShape(22.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                            "material3", "theme" -> Modifier
                                .background(m3Sticky.container, stickyShape)
                                .border(0.75.dp, m3StickyBorder, stickyShape)
                            else -> Modifier
                                .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                        }
                        val stickyHeaderColor = when (style) {
                            "classy" -> Color(0xFF5D4700)
                            "material3", "theme" -> MaterialTheme.colorScheme.primary
                            "solid" -> MaterialTheme.colorScheme.primary
                            else -> Color.White.copy(alpha = 0.85f)
                        }
                        val stickyTextColor = when (style) {
                            "classy" -> Color(0xFF2A2100)
                            "material3", "theme" -> MaterialTheme.colorScheme.onSurface
                            "solid" -> MaterialTheme.colorScheme.onSurface
                            else -> Color.White.copy(alpha = 0.96f)
                        }
                        val stickyHintColor = when (style) {
                            "classy" -> Color(0xFF6B5A20)
                            "material3", "theme" -> MaterialTheme.colorScheme.onSurfaceVariant
                            "solid" -> MaterialTheme.colorScheme.secondary
                            else -> Color.White.copy(alpha = 0.65f)
                        }
                        val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(stickyShape)
                                .then(stickyBgMod)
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
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "STICKY NOTE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = stickyHeaderColor
                                )
                                Text(
                                    text = state.homeStickyNoteText.ifBlank { "Tap to jot a note..." },
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.sp,
                                        fontFamily = stickyFontFamily ?: MaterialTheme.typography.bodyMedium.fontFamily
                                    ),
                                    color = if (state.homeStickyNoteText.isBlank()) stickyHintColor else stickyTextColor,
                                    maxLines = 8
                                )
                            }
                        }
                    }
                }
                if (reconciledOrder.isEmpty() && !showWidgetsStickyNote) {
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
                                    text = "Add Bikram Sambat Calendar, BS Chronometer, Dual World Clock, Milestone Countdown, or Android app widgets.",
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
                        val rowTotalCols = rowTokens.sumOf { (tokenColSpans[it] ?: defaultColSpanFor(it)).coerceIn(MIN_COL_SPAN, GRID_COLUMNS) }
                        if (rowTokens.size == 1 && rowTotalCols >= GRID_COLUMNS - 2) {
                            val token = rowTokens.first()
                            val idx = reconciledOrder.indexOf(token)
                            val rSpan = (tokenRowSpans[token] ?: defaultRowSpanFor(token)).coerceIn(1, MAX_ROW_SPAN)
                            val stackKids = widgetStacks[token].orEmpty().filter { it in reconciledOrder }
                            val stackPages = remember(token, stackKids) { listOf(token) + stackKids }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (stackPages.size > 1) {
                                    val stackPagerState = androidx.compose.foundation.pager.rememberPagerState(pageCount = { stackPages.size })
                                    var showStackIndicatorDev by remember(prefs) {
                                        mutableStateOf(prefs.getBoolean("dev_show_stack_indicator", false))
                                    }
                                    var swipeStyle by remember(prefs) {
                                        mutableStateOf(prefs.getString("dev_widget_swipe_anim", "standard") ?: "standard")
                                    }
                                    DisposableEffect(prefs) {
                                        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
                                            when (key) {
                                                "dev_show_stack_indicator" -> showStackIndicatorDev = sp.getBoolean(key, false)
                                                "dev_widget_swipe_anim" -> swipeStyle = sp.getString(key, "standard") ?: "standard"
                                            }
                                        }
                                        prefs.registerOnSharedPreferenceChangeListener(listener)
                                        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
                                    }
                                    val exclusionRegistry = com.freelauncher.app.ui.components.LocalHorizontalExclusionRegistry.current
                                    var stackBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
                                    val canScrollNext = stackPagerState.currentPage < stackPages.lastIndex
                                    val canScrollPrev = stackPagerState.currentPage > 0
                                    DisposableEffect(exclusionRegistry, token) {
                                        onDispose { exclusionRegistry?.remove("stack_$token") }
                                    }
                                    LaunchedEffect(exclusionRegistry, token, stackBounds, canScrollNext, canScrollPrev) {
                                        if (exclusionRegistry != null && !stackBounds.isEmpty) {
                                            exclusionRegistry.update(
                                                "stack_$token",
                                                com.freelauncher.app.ui.components.HorizontalExclusionRegistry.Entry(
                                                    boundsInWindow = stackBounds,
                                                    canScrollLeftContent = canScrollNext,
                                                    canScrollRightContent = canScrollPrev
                                                )
                                            )
                                        }
                                    }
                                    androidx.compose.foundation.pager.HorizontalPager(
                                        state = stackPagerState,
                                        pageSpacing = 12.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(26.dp))
                                            .onGloballyPositioned { stackBounds = it.boundsInWindow() }
                                    ) { pageIdx ->
                                        val pageToken = stackPages[pageIdx]
                                        val pageSpan = (tokenRowSpans[pageToken] ?: rSpan).coerceIn(1, MAX_ROW_SPAN)
                                        val pageOffset = (stackPagerState.currentPage - pageIdx) + stackPagerState.currentPageOffsetFraction
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    when (swipeStyle) {
                                                        "book" -> {
                                                            cameraDistance = 16f * density
                                                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (pageOffset < 0f) 1f else 0f, 0.5f)
                                                            rotationY = (-pageOffset * 28f).coerceIn(-45f, 45f)
                                                            alpha = (1f - kotlin.math.abs(pageOffset) * 0.25f).coerceIn(0.4f, 1f)
                                                        }
                                                        "cube" -> {
                                                            cameraDistance = 16f * density
                                                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (pageOffset < 0f) 1f else 0f, 0.5f)
                                                            rotationY = (-pageOffset * 45f).coerceIn(-65f, 65f)
                                                        }
                                                        "depth" -> {
                                                            val s = (1f - kotlin.math.abs(pageOffset) * 0.14f).coerceIn(0.84f, 1f)
                                                            scaleX = s
                                                            scaleY = s
                                                            alpha = (1f - kotlin.math.abs(pageOffset) * 0.35f).coerceIn(0.35f, 1f)
                                                        }
                                                        "fade" -> {
                                                            alpha = (1f - kotlin.math.abs(pageOffset) * 0.55f).coerceIn(0.25f, 1f)
                                                        }
                                                    }
                                                }
                                                .clip(RoundedCornerShape(24.dp))
                                        ) {
                                            GridWidgetSlot(
                                                token = pageToken,
                                                colSpan = GRID_COLUMNS,
                                                rowSpan = pageSpan,
                                                prefs = prefs,
                                                state = state,
                                                dashboardHeightDp = dashboardHeightDp,
                                                boundWidgetById = boundWidgetById,
                                                htmlWidgetById = htmlWidgetById,
                                                appWidgetHost = appWidgetHost,
                                                appWidgetManager = appWidgetManager,
                                                canMoveUp = idx > 0,
                                                canMoveDown = idx < reconciledOrder.lastIndex,
                                                onMoveUp = { moveUnifiedWidget(token, -1) },
                                                onMoveDown = { moveUnifiedWidget(token, 1) },
                                                onColSpanChanged = { newCols -> setTokenColSpan(token, newCols) },
                                                onRowSpanChanged = { newRows -> setTokenRowSpan(pageToken, newRows) },
                                                onRemoveDefault = { removeDefaultWidget(it) },
                                                onRemoveHtmlWidget = { removeHtmlWidget(it) },
                                                onTogglePinToHome = onTogglePinToHome,
                                                onRemoveBoundWidget = onRemoveBoundWidget,
                                                onUpdateWidgetHeight = onUpdateWidgetHeight,
                                                onTogglePlayPause = onTogglePlayPause,
                                                onSkipNext = onSkipNext,
                                                onSkipPrevious = onSkipPrevious,
                                                onLaunchApp = onLaunchApp,
                                                onResizingChanged = { isResizingWidget = it }
                                            )
                                        }
                                    }
                                    if (showStackIndicatorDev) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            repeat(stackPages.size) { dotIdx ->
                                                val active = stackPagerState.currentPage == dotIdx
                                                Box(
                                                    modifier = Modifier
                                                        .padding(horizontal = 3.dp)
                                                        .size(if (active) 6.dp else 4.dp)
                                                        .clip(CircleShape)
                                                        .background(if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.32f))
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    GridWidgetSlot(
                                        token = token,
                                        colSpan = GRID_COLUMNS,
                                        rowSpan = rSpan,
                                        prefs = prefs,
                                        state = state,
                                        dashboardHeightDp = dashboardHeightDp,
                                        boundWidgetById = boundWidgetById,
                                        htmlWidgetById = htmlWidgetById,
                                        appWidgetHost = appWidgetHost,
                                        appWidgetManager = appWidgetManager,
                                        canMoveUp = idx > 0,
                                        canMoveDown = idx < reconciledOrder.lastIndex,
                                        onMoveUp = { moveUnifiedWidget(token, -1) },
                                        onMoveDown = { moveUnifiedWidget(token, 1) },
                                        onColSpanChanged = { newCols -> setTokenColSpan(token, newCols) },
                                        onRowSpanChanged = { newRows -> setTokenRowSpan(token, newRows) },
                                        onRemoveDefault = { removeDefaultWidget(it) },
                                        onRemoveHtmlWidget = { removeHtmlWidget(it) },
                                        onTogglePinToHome = onTogglePinToHome,
                                        onRemoveBoundWidget = onRemoveBoundWidget,
                                        onUpdateWidgetHeight = onUpdateWidgetHeight,
                                        onTogglePlayPause = onTogglePlayPause,
                                        onSkipNext = onSkipNext,
                                        onSkipPrevious = onSkipPrevious,
                                        onLaunchApp = onLaunchApp,
                                        onResizingChanged = { isResizingWidget = it }
                                    )
                                }
                                if (!state.isWidgetsLayoutLocked) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AssistChip(
                                            onClick = { stackPickerParentToken = token },
                                            label = { Text("+ Stack Widget", fontSize = 11.sp) }
                                        )
                                        if (stackPages.size > 1) {
                                            AssistChip(
                                                onClick = { unstackWidget(token) },
                                                label = { Text("Unstack (${stackPages.size})", fontSize = 11.sp) }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Multi-column visual row: proportional weights keep every side-by-side widget aligned
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(GRID_GAP_DP.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                rowTokens.forEach { token ->
                                    val idx = reconciledOrder.indexOf(token)
                                    val cSpan = (tokenColSpans[token] ?: defaultColSpanFor(token)).coerceIn(MIN_COL_SPAN, GRID_COLUMNS)
                                    val rSpan = (tokenRowSpans[token] ?: defaultRowSpanFor(token)).coerceIn(MIN_ROW_SPAN, MAX_ROW_SPAN)
                                    Box(modifier = Modifier.weight(cSpan.toFloat())) {
                                        GridWidgetSlot(
                                            token = token,
                                            colSpan = cSpan,
                                            rowSpan = rSpan,
                                            prefs = prefs,
                                            state = state,
                                            dashboardHeightDp = dashboardHeightDp,
                                            boundWidgetById = boundWidgetById,
                                            htmlWidgetById = htmlWidgetById,
                                            appWidgetHost = appWidgetHost,
                                            appWidgetManager = appWidgetManager,
                                            canMoveUp = idx > 0,
                                            canMoveDown = idx < reconciledOrder.lastIndex,
                                            onMoveUp = { moveUnifiedWidget(token, -1) },
                                            onMoveDown = { moveUnifiedWidget(token, 1) },
                                            onColSpanChanged = { newCols -> setTokenColSpan(token, newCols) },
                                            onRowSpanChanged = { newRows -> setTokenRowSpan(token, newRows) },
                                            onRemoveDefault = { removeDefaultWidget(it) },
                                            onRemoveHtmlWidget = { removeHtmlWidget(it) },
                                            onTogglePinToHome = onTogglePinToHome,
                                            onRemoveBoundWidget = onRemoveBoundWidget,
                                            onUpdateWidgetHeight = onUpdateWidgetHeight,
                                            onTogglePlayPause = onTogglePlayPause,
                                            onSkipNext = onSkipNext,
                                            onSkipPrevious = onSkipPrevious,
                                            onLaunchApp = onLaunchApp,
                                            onResizingChanged = { isResizingWidget = it }
                                        )
                                    }
                                }
                                val remainingCols = GRID_COLUMNS - rowTotalCols
                                if (remainingCols > 0) {
                                    if (!state.isWidgetsLayoutLocked) {
                                        val firstToken = rowTokens.first()
                                        val matchRowSpan = (tokenRowSpans[firstToken] ?: defaultRowSpanFor(firstToken)).coerceIn(1, MAX_ROW_SPAN)
                                        Column(
                                            modifier = Modifier.weight(remainingCols.toFloat()),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Spacer(modifier = Modifier.height(26.dp))
                                            Surface(
                                                onClick = { showWidgetCatalogDialog = true },
                                                shape = RoundedCornerShape(24.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(snappedGridHeightDp(matchRowSpan).dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.fillMaxSize().padding(8.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    Text(
                                                        text = "${remainingCols} col free",
                                                        fontSize = 10.sp,
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(remainingCols.toFloat()))
                                    }
                                }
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

    if (stackPickerParentToken != null) {
        val parentToken = stackPickerParentToken!!
        val candidates = reconciledOrder.filter { it != parentToken && it !in widgetStacks[parentToken].orEmpty() }
        AlertDialog(
            onDismissRequest = { stackPickerParentToken = null },
            title = { Text("Stack into ${friendlyTokenName(parentToken)}") },
            text = {
                if (candidates.isEmpty()) {
                    Text("No other widgets available to stack.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        candidates.forEach { cand ->
                            FilledTonalButton(
                                onClick = {
                                    addWidgetToStack(parentToken, cand)
                                    stackPickerParentToken = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(friendlyTokenName(cand), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { stackPickerParentToken = null }) { Text("Close") }
            }
        )
    }

    if (showWidgetCatalogDialog) {
        val activeDefaults = buildSet {
            if (showDashboardRow) add("dashboard")
            addAll(enabledExtraDefaults)
        }
        InstalledWidgetPickerDialog(
            appWidgetManager = appWidgetManager,
            activeDefaultWidgetIds = activeDefaults,
            availableHtmlWidgets = visibleHtmlWidgets,
            activeHtmlWidgetIds = activeHtmlWidgetIds.toSet(),
            onToggleDefaultWidget = { defId ->
                if (defId in activeDefaults) {
                    removeDefaultWidget(defId)
                } else {
                    addDefaultWidget(defId)
                    showWidgetCatalogDialog = false
                }
            },
            onToggleHtmlWidget = { htmlId ->
                if (htmlId in activeHtmlWidgetIds) {
                    removeHtmlWidget(htmlId)
                } else {
                    addHtmlWidget(htmlId)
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

    if (isEditingSticky) {
        val stickyScope = rememberCoroutineScope()
        var linkedFileUri by remember { mutableStateOf(com.freelauncher.app.data.service.StickyNoteFileSync.getLinkedUri(context)) }
        var conflictState by remember { mutableStateOf<com.freelauncher.app.data.service.StickyNoteFileSync.ReadResult.Conflict?>(null) }
        val linkLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                } catch (_: Throwable) {}
                com.freelauncher.app.data.service.StickyNoteFileSync.setLinkedUri(context, uri.toString(), stickyDraft)
                linkedFileUri = uri.toString()
                stickyScope.launch {
                    when (val res = com.freelauncher.app.data.service.StickyNoteFileSync.readFromLinkedFile(context, stickyDraft)) {
                        is com.freelauncher.app.data.service.StickyNoteFileSync.ReadResult.Ok -> {
                            stickyDraft = res.text
                            onUpdateStickyNote(res.text)
                        }
                        is com.freelauncher.app.data.service.StickyNoteFileSync.ReadResult.Conflict -> {
                            conflictState = res
                        }
                        is com.freelauncher.app.data.service.StickyNoteFileSync.ReadResult.Error -> {
                            linkedFileUri = null
                            android.widget.Toast.makeText(context, res.reason, android.widget.Toast.LENGTH_LONG).show()
                        }
                        else -> Unit
                    }
                }
            }
        }
        LaunchedEffect(linkedFileUri) {
            if (linkedFileUri != null) {
                when (val res = com.freelauncher.app.data.service.StickyNoteFileSync.readFromLinkedFile(context, stickyDraft)) {
                    is com.freelauncher.app.data.service.StickyNoteFileSync.ReadResult.Ok -> {
                        if (res.text != stickyDraft) {
                            stickyDraft = res.text
                            onUpdateStickyNote(res.text)
                        }
                    }
                    is com.freelauncher.app.data.service.StickyNoteFileSync.ReadResult.Conflict -> {
                        conflictState = res
                    }
                    is com.freelauncher.app.data.service.StickyNoteFileSync.ReadResult.Error -> {
                        linkedFileUri = null
                        android.widget.Toast.makeText(context, res.reason, android.widget.Toast.LENGTH_LONG).show()
                    }
                    else -> Unit
                }
            }
        }
        val saveAndCloseSticky = {
            val saved = stickyDraft.trim()
            onUpdateStickyNote(saved)
            stickyScope.launch {
                com.freelauncher.app.data.service.StickyNoteFileSync.writeToLinkedFile(context, saved)
            }
            isEditingSticky = false
        }
        if (conflictState != null) {
            val c = conflictState!!
            AlertDialog(
                onDismissRequest = { conflictState = null },
                title = { Text("Sticky Note Sync Conflict") },
                text = { Text("The linked file was modified outside Aether. Which version should we keep?") },
                confirmButton = {
                    TextButton(onClick = {
                        stickyDraft = c.diskText
                        onUpdateStickyNote(c.diskText)
                        conflictState = null
                    }) { Text("Use File") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        stickyScope.launch {
                            com.freelauncher.app.data.service.StickyNoteFileSync.writeToLinkedFile(context, c.localText)
                        }
                        conflictState = null
                    }) { Text("Keep Local") }
                }
            )
        }
        Dialog(
            onDismissRequest = saveAndCloseSticky,
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val stickyScrollState = androidx.compose.foundation.rememberScrollState()
            LaunchedEffect(stickyDraft.length) {
                stickyScrollState.animateScrollTo(stickyScrollState.maxValue)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .pointerInput(Unit) {
                        detectTapGestures { saveAndCloseSticky() }
                    }
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(min = 280.dp, max = 380.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color(0xFF141B29).copy(alpha = 0.88f))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(26.dp))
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
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (linkedFileUri != null) "Linked ✓" else "Link file",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                                    color = if (linkedFileUri != null) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .clickable { linkLauncher.launch(arrayOf("text/plain", "text/markdown")) }
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                                if (linkedFileUri != null) {
                                    Text(
                                        text = "×",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                        color = Color(0xFFFF8A80),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                com.freelauncher.app.data.service.StickyNoteFileSync.setLinkedUri(context, null)
                                                linkedFileUri = null
                                            }
                                            .padding(horizontal = 4.dp)
                                    )
                                }
                                Text(
                                    text = "${stickyDraft.length}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = Color.White.copy(alpha = 0.45f)
                                )
                            }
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
    }
}

@Composable
private fun GridWidgetSlot(
    token: String,
    colSpan: Int,
    rowSpan: Int,
    prefs: android.content.SharedPreferences,
    state: LauncherUiState,
    dashboardHeightDp: Int,
    boundWidgetById: Map<Int, BoundWidgetItem>,
    htmlWidgetById: Map<String, HtmlWidgetItem> = emptyMap(),
    appWidgetHost: AppWidgetHost?,
    appWidgetManager: AppWidgetManager?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onColSpanChanged: (Int) -> Unit,
    onRowSpanChanged: (Int) -> Unit,
    onRemoveDefault: (String) -> Unit,
    onRemoveHtmlWidget: (String) -> Unit = {},
    onTogglePinToHome: (Int) -> Unit,
    onRemoveBoundWidget: (Int) -> Unit,
    onUpdateWidgetHeight: (Int, Int) -> Unit,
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
                isLocked = state.isWidgetsLayoutLocked,
                colSpan = colSpan,
                rowSpan = rowSpan,
                canMoveUp = canMoveUp,
                canMoveDown = canMoveDown,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown,
                onColSpanChanged = onColSpanChanged,
                onRowSpanChanged = onRowSpanChanged,
                onRemove = { onRemoveDefault("dashboard") },
                onResizingChanged = onResizingChanged
            ) { targetHeightDp ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(targetHeightDp.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                isLocked = state.isWidgetsLayoutLocked,
                colSpan = colSpan,
                rowSpan = rowSpan,
                canMoveUp = canMoveUp,
                canMoveDown = canMoveDown,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown,
                onColSpanChanged = onColSpanChanged,
                onRowSpanChanged = onRowSpanChanged,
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

        token.startsWith("html:") -> {
            val htmlId = token.removePrefix("html:")
            val htmlItem = htmlWidgetById[htmlId]
            if (htmlItem != null) {
                SnapGridWidgetContainer(
                    widgetKey = token,
                    isLocked = state.isWidgetsLayoutLocked,
                    colSpan = colSpan,
                    rowSpan = rowSpan,
                    canMoveUp = canMoveUp,
                    canMoveDown = canMoveDown,
                    onMoveUp = onMoveUp,
                    onMoveDown = onMoveDown,
                    onColSpanChanged = onColSpanChanged,
                    onRowSpanChanged = onRowSpanChanged,
                    onRemove = { onRemoveHtmlWidget(htmlId) },
                    onResizingChanged = onResizingChanged
                ) { targetHeightDp ->
                    HtmlWidgetCard(
                        item = htmlItem,
                        state = state,
                        heightDp = targetHeightDp
                    )
                }
            }
        }

        token.startsWith("bound:") -> {
            val appWidgetId = token.removePrefix("bound:").toIntOrNull()
            val widgetItem = appWidgetId?.let { boundWidgetById[it] }
            if (widgetItem != null) {
                SnapGridWidgetContainer(
                    widgetKey = token,
                    isLocked = state.isWidgetsLayoutLocked,
                    colSpan = colSpan,
                    rowSpan = rowSpan,
                    canMoveUp = canMoveUp,
                    canMoveDown = canMoveDown,
                    onMoveUp = onMoveUp,
                    onMoveDown = onMoveDown,
                    onColSpanChanged = onColSpanChanged,
                    onRowSpanChanged = onRowSpanChanged,
                    onRemove = { onRemoveBoundWidget(widgetItem.appWidgetId) },
                    isPinnedToHome = widgetItem.appWidgetId in state.homeWidgetIds,
                    onTogglePinToHome = { onTogglePinToHome(widgetItem.appWidgetId) },
                    onHeightCommitted = { newHeight -> onUpdateWidgetHeight(widgetItem.appWidgetId, newHeight) },
                    onResizingChanged = onResizingChanged
                ) { targetHeightDp ->
                    LiquidGlassAppWidgetCard(
                        item = widgetItem.copy(heightDp = targetHeightDp),
                        colSpan = colSpan,
                        forceLiquidGlass = state.forceLiquidGlassWidgets || widgetItem.forceLiquidGlass,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                        isLayoutLocked = state.isWidgetsLayoutLocked,
                        isPinnedToHome = widgetItem.appWidgetId in state.homeWidgetIds,
                        onTogglePinToHome = { onTogglePinToHome(widgetItem.appWidgetId) },
                        onRemove = { onRemoveBoundWidget(widgetItem.appWidgetId) },
                        onResizeHeight = { delta ->
                            val targetDp = (targetHeightDp + delta).coerceIn(72, 560)
                            val nextRows = (MIN_ROW_SPAN + ((targetDp - 72f) * (MAX_ROW_SPAN - MIN_ROW_SPAN) / 488f)).roundToInt().coerceIn(MIN_ROW_SPAN, MAX_ROW_SPAN)
                            val snapped = snappedGridHeightDp(nextRows)
                            onRowSpanChanged(nextRows)
                            onUpdateWidgetHeight(widgetItem.appWidgetId, snapped)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SnapGridWidgetContainer(
    widgetKey: String,
    isLocked: Boolean,
    colSpan: Int,
    rowSpan: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onColSpanChanged: (Int) -> Unit,
    onRowSpanChanged: (Int) -> Unit,
    onRemove: () -> Unit,
    isPinnedToHome: Boolean? = null,
    onTogglePinToHome: (() -> Unit)? = null,
    onHeightCommitted: (Int) -> Unit = {},
    onResizingChanged: (Boolean) -> Unit = {},
    content: @Composable (targetHeightDp: Int) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var dragDeltaYDp by remember { mutableFloatStateOf(0f) }
    var dragDeltaXDp by remember { mutableFloatStateOf(0f) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    val snappedHeight = snappedGridHeightDp(rowSpan)
    val widgetPrefs = remember(context) {
        context.getSharedPreferences("aether_widgets_prefs", android.content.Context.MODE_PRIVATE)
    }
    var m3ColorKey by remember(widgetKey) {
        mutableStateOf(widgetPrefs.getString("${widgetKey}_m3_color", "") ?: "")
    }
    var showColorWheelDialog by remember { mutableStateOf(false) }
    val m3PaletteKeys = remember { listOf("", "primary", "secondary", "tertiary", "sage", "ocean", "amber", "rose") }
    val csWidget = MaterialTheme.colorScheme
    val isDarkWidget = csWidget.background.luminance() < 0.5f
    val resolvedM3Palette = remember(m3ColorKey, csWidget, isDarkWidget) {
        resolveWidgetM3Palette(m3ColorKey, csWidget, isDarkWidget)
    }
    val isM3WidgetPreset = LocalLiquidGlassPreset.current == LiquidGlassPreset.M3_EXPRESSIVE

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (!isLocked) {
            // Strictly fixed 26.dp edit bar height; switches to clean overflow menu when colSpan <= 2 so icons never squash
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                var showQuickSizeMenu by remember { mutableStateOf(false) }
                Box {
                    Surface(
                        onClick = {
                            LauncherHaptics.playTick(context)
                            showQuickSizeMenu = true
                        },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = "${colSpan}×${rowSpan}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showQuickSizeMenu,
                        onDismissRequest = { showQuickSizeMenu = false }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "WIDTH (${colSpan}%)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(33, 50, 67, 100).forEach { wPreset ->
                                    val selected = kotlin.math.abs(colSpan - wPreset) <= 2
                                    Surface(
                                        onClick = {
                                            LauncherHaptics.playTick(context)
                                            onColSpanChanged(wPreset)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = "$wPreset%",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "HEIGHT (${rowSpan})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("S" to 22, "M" to 38, "L" to 56, "XL" to 76).forEach { (label, hPreset) ->
                                    val selected = kotlin.math.abs(rowSpan - hPreset) <= 4
                                    Surface(
                                        onClick = {
                                            LauncherHaptics.playTick(context)
                                            onRowSpanChanged(hPreset)
                                            onHeightCommitted(snappedGridHeightDp(hPreset))
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        LauncherHaptics.playTick(context)
                                        onColSpanChanged((colSpan - 5).coerceAtLeast(MIN_COL_SPAN))
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) { Text("W -5", fontSize = 10.5.sp) }
                                OutlinedButton(
                                    onClick = {
                                        LauncherHaptics.playTick(context)
                                        onColSpanChanged((colSpan + 5).coerceAtMost(GRID_COLUMNS))
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) { Text("W +5", fontSize = 10.5.sp) }
                                OutlinedButton(
                                    onClick = {
                                        LauncherHaptics.playTick(context)
                                        val nextR = (rowSpan - 5).coerceAtLeast(MIN_ROW_SPAN)
                                        onRowSpanChanged(nextR)
                                        onHeightCommitted(snappedGridHeightDp(nextR))
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) { Text("H -5", fontSize = 10.5.sp) }
                                OutlinedButton(
                                    onClick = {
                                        LauncherHaptics.playTick(context)
                                        val nextR = (rowSpan + 5).coerceAtMost(MAX_ROW_SPAN)
                                        onRowSpanChanged(nextR)
                                        onHeightCommitted(snappedGridHeightDp(nextR))
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) { Text("H +5", fontSize = 10.5.sp) }
                            }
                        }
                    }
                }

                if (colSpan <= 36) {
                    Box {
                        Surface(
                            onClick = {
                                LauncherHaptics.playTick(context)
                                showOverflowMenu = true
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreHoriz,
                                    contentDescription = "Widget Controls",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            if (colSpan < GRID_COLUMNS) {
                                DropdownMenuItem(
                                    text = { Text("Wider (+5%)") },
                                    onClick = { showOverflowMenu = false; onColSpanChanged((colSpan + 5).coerceAtMost(GRID_COLUMNS)) }
                                )
                            }
                            if (colSpan > MIN_COL_SPAN) {
                                DropdownMenuItem(
                                    text = { Text("Narrower (-5%)") },
                                    onClick = { showOverflowMenu = false; onColSpanChanged((colSpan - 5).coerceAtLeast(MIN_COL_SPAN)) }
                                )
                            }
                            if (rowSpan < MAX_ROW_SPAN) {
                                DropdownMenuItem(
                                    text = { Text("Taller (+5%)") },
                                    onClick = {
                                        showOverflowMenu = false
                                        val nextR = (rowSpan + 5).coerceIn(MIN_ROW_SPAN, MAX_ROW_SPAN)
                                        onRowSpanChanged(nextR)
                                        onHeightCommitted(snappedGridHeightDp(nextR))
                                    }
                                )
                            }
                            if (rowSpan > MIN_ROW_SPAN) {
                                DropdownMenuItem(
                                    text = { Text("Shorter (-5%)") },
                                    onClick = {
                                        showOverflowMenu = false
                                        val nextR = (rowSpan - 5).coerceIn(MIN_ROW_SPAN, MAX_ROW_SPAN)
                                        onRowSpanChanged(nextR)
                                        onHeightCommitted(snappedGridHeightDp(nextR))
                                    }
                                )
                            }
                            if (canMoveUp) {
                                DropdownMenuItem(
                                    text = { Text("Move Earlier") },
                                    onClick = { showOverflowMenu = false; onMoveUp() }
                                )
                            }
                            if (canMoveDown) {
                                DropdownMenuItem(
                                    text = { Text("Move Later") },
                                    onClick = { showOverflowMenu = false; onMoveDown() }
                                )
                            }
                            if (onTogglePinToHome != null && isPinnedToHome != null) {
                                DropdownMenuItem(
                                    text = { Text(if (isPinnedToHome) "Unpin from Home" else "Pin to Home") },
                                    onClick = { showOverflowMenu = false; onTogglePinToHome() }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Remove", color = Color(0xFFEF4444)) },
                                onClick = { showOverflowMenu = false; onRemove() }
                            )
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (onTogglePinToHome != null && isPinnedToHome != null) {
                            IconButton(onClick = onTogglePinToHome, modifier = Modifier.size(20.dp)) {
                                Icon(
                                    imageVector = Icons.Outlined.Home,
                                    contentDescription = "Pin to Home",
                                    tint = if (isPinnedToHome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = if (colSpan < GRID_COLUMNS) "←" else "↑",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.alpha(if (canMoveUp) 1f else 0.30f).clip(CircleShape).clickable(enabled = canMoveUp) {
                                LauncherHaptics.playTick(context)
                                onMoveUp()
                            }.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                        Text(
                            text = if (colSpan < GRID_COLUMNS) "→" else "↓",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.alpha(if (canMoveDown) 1f else 0.30f).clip(CircleShape).clickable(enabled = canMoveDown) {
                                LauncherHaptics.playTick(context)
                                onMoveDown()
                            }.padding(horizontal = 4.dp, vertical = 1.dp)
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
        }

        if (!isLocked && isM3WidgetPreset) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Color",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                m3PaletteKeys.forEach { key ->
                    val selected = m3ColorKey == key
                    val pal = resolveWidgetM3Palette(key, csWidget, isDarkWidget)
                    val swatch = if (key.isBlank()) csWidget.surfaceContainerHighest else pal.container
                    Box(
                        modifier = Modifier
                            .size(if (selected) 18.dp else 14.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (selected) 2.dp else 0.75.dp,
                                color = if (selected) csWidget.onSurface else csWidget.outlineVariant.copy(alpha = 0.55f),
                                shape = CircleShape
                            )
                            .clickable {
                                LauncherHaptics.playTick(context)
                                m3ColorKey = key
                                widgetPrefs.edit().putString("${widgetKey}_m3_color", key).apply()
                            }
                    )
                }
                val isCustomHexSelected = m3ColorKey.startsWith("#")
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(
                            brush = androidx.compose.ui.graphics.Brush.sweepGradient(
                                listOf(
                                    Color.Red,
                                    Color.Yellow,
                                    Color.Green,
                                    Color.Cyan,
                                    Color.Blue,
                                    Color.Magenta,
                                    Color.Red
                                )
                            )
                        )
                        .border(
                            width = if (isCustomHexSelected) 2.dp else 1.dp,
                            color = if (isCustomHexSelected) csWidget.onSurface else csWidget.outlineVariant.copy(alpha = 0.7f),
                            shape = CircleShape
                        )
                        .clickable {
                            LauncherHaptics.playTick(context)
                            showColorWheelDialog = true
                        }
                )
            }
        }

        if (showColorWheelDialog) {
            com.freelauncher.app.ui.components.M3WidgetColorWheelDialog(
                initialKey = m3ColorKey,
                onDismiss = { showColorWheelDialog = false },
                onReset = {
                    LauncherHaptics.playTick(context)
                    m3ColorKey = ""
                    widgetPrefs.edit().putString("${widgetKey}_m3_color", "").apply()
                },
                onApply = { hex ->
                    LauncherHaptics.playTick(context)
                    m3ColorKey = hex
                    widgetPrefs.edit().putString("${widgetKey}_m3_color", hex).apply()
                }
            )
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            CompositionLocalProvider(
                LocalWidgetM3Palette provides resolvedM3Palette,
                LocalWidgetAccentOverride provides if (m3ColorKey.isBlank()) null else resolvedM3Palette.accent
            ) {
                content(snappedHeight)
            }

            if (!isLocked) {
                Surface(
                    shape = RoundedCornerShape(topStart = 10.dp, bottomEnd = 22.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(20.dp)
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
                                    onRowSpanChanged(rowSpan)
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

                                // Fine 100x100 horizontal drag (~3.4dp per 1 column unit)
                                val colStepDp = 3.4f
                                val dCols = (dragDeltaXDp / colStepDp).toInt()
                                if (dCols != 0) {
                                    dragDeltaXDp -= dCols * colStepDp
                                    val nextC = (colSpan + dCols).coerceIn(MIN_COL_SPAN, GRID_COLUMNS)
                                    if (nextC != colSpan) {
                                        LauncherHaptics.playTick(context)
                                        onColSpanChanged(nextC)
                                    }
                                }

                                // Fine 100x100 vertical drag (~4.8dp per 1 row unit)
                                val rowStepDp = 4.8f
                                val dRows = (dragDeltaYDp / rowStepDp).toInt()
                                if (dRows != 0) {
                                    dragDeltaYDp -= dRows * rowStepDp
                                    val nextR = (rowSpan + dRows).coerceIn(MIN_ROW_SPAN, MAX_ROW_SPAN)
                                    if (nextR != rowSpan) {
                                        LauncherHaptics.playTick(context)
                                        onRowSpanChanged(nextR)
                                    }
                                }
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("↘", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassAppWidgetCard(
    item: BoundWidgetItem,
    colSpan: Int,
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
    val density = LocalDensity.current
    val providerInfo = remember(item.appWidgetId, appWidgetManager) {
        try { appWidgetManager?.getAppWidgetInfo(item.appWidgetId) } catch (_: Exception) { null }
    }
    val slotWidthDp = remember(configuration.screenWidthDp, colSpan) {
        val totalGridW = (configuration.screenWidthDp - 40).coerceAtLeast(240)
        val colW = (totalGridW - GRID_GAP_DP * (GRID_COLUMNS - 1)).toFloat() / GRID_COLUMNS.toFloat()
        (colW * colSpan + GRID_GAP_DP * (colSpan - 1)).roundToInt().coerceAtLeast(64)
    }
    val innerWidthDp = (slotWidthDp - 16).coerceAtLeast(48)
    val headerDp = if (!isLayoutLocked) 24 else 0
    val innerHeightDp = (item.heightDp - headerDp - 10).coerceAtLeast(36)

    // Keep widget internals proportioned accurately even on small 1-col or 1-row tiles
    val densityVal = density.density.coerceAtLeast(1f)
    val rawMinW = providerInfo?.let { if (it.minResizeWidth > 0) it.minResizeWidth else it.minWidth } ?: 0
    val rawMinH = providerInfo?.let { if (it.minResizeHeight > 0) it.minResizeHeight else it.minHeight } ?: 0
    val minSlotW = (rawMinW / densityVal).roundToInt().coerceIn(0, 220)
    val minSlotH = (rawMinH / densityVal).roundToInt().coerceIn(0, 150)
    val virtualWidthDp = maxOf(innerWidthDp, minSlotW)
    val virtualHeightDp = maxOf(innerHeightDp, minSlotH)
    val fitScale = minOf(
        innerWidthDp.toFloat() / virtualWidthDp.toFloat(),
        innerHeightDp.toFloat() / virtualHeightDp.toFloat(),
        1f
    ).coerceIn(0.45f, 1f)

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(item.heightDp.dp)
            .clip(RoundedCornerShape(26.dp)),
        cornerRadius = 26.dp,
        forceGlass = true
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!isLayoutLocked) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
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
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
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
                                child.scaleX = fitScale
                                child.scaleY = fitScale
                                val targetSizeKey = virtualWidthDp to virtualHeightDp
                                if (container.tag != targetSizeKey) {
                                    container.tag = targetSizeKey
                                    try {
                                        val opts = Bundle().apply {
                                            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, virtualWidthDp)
                                            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, virtualWidthDp)
                                            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, virtualHeightDp)
                                            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, virtualHeightDp)
                                        }
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            child.updateAppWidgetSize(opts, listOf(SizeF(virtualWidthDp.toFloat(), virtualHeightDp.toFloat())))
                                        } else {
                                            @Suppress("DEPRECATION")
                                            child.updateAppWidgetSize(opts, virtualWidthDp, virtualHeightDp, virtualWidthDp, virtualHeightDp)
                                        }
                                    } catch (_: Throwable) {}
                                }
                            }
                        },
                        modifier = Modifier.requiredSize(virtualWidthDp.dp, virtualHeightDp.dp)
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
                                            FilledTonalButton(onClick = { onResizeHeight(-24) }) { Text("-") }
                                            FilledTonalButton(onClick = { onResizeHeight(24) }) { Text("+") }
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
    availableHtmlWidgets: List<HtmlWidgetItem> = emptyList(),
    activeHtmlWidgetIds: Set<String> = emptySet(),
    onToggleDefaultWidget: (String) -> Unit = {},
    onToggleHtmlWidget: (String) -> Unit = {},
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
    val filteredHtmlWidgets = remember(availableHtmlWidgets, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) availableHtmlWidgets
        else availableHtmlWidgets.filter {
            it.name.contains(q, ignoreCase = true) || it.launchAppPackage.contains(q, ignoreCase = true)
        }
    }
    val filteredProviders = remember(providers, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) providers
        else providers.filter { safeProviderLabel(it).contains(q, ignoreCase = true) || it.provider.packageName.contains(q, ignoreCase = true) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassCard(modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.85f), cornerRadius = 26.dp, forceGlass = true) {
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
                    placeholder = { Text("Search widgets (Bikram Sambat, World Clock, Countdown...)", fontSize = 12.sp) },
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
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 76.dp, height = 56.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                                            .border(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.20f), RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val previewLabel = when (def.id) {
                                            "bikram_sambat_calendar" -> "पुष ८\nआइ..शनि"
                                            "solar_day_progress" -> "●●●●○\nDAY/YR"
                                            "battery_health" -> "89%\n3.9V"
                                            "barometer_pressure" -> "1013 hPa\nBARO"
                                            "gps_altimeter" -> "1350 m\nGPS ALT"
                                            "upcoming_countdown" -> "14d\nCOUNT"
                                            "compass_bubble_level" -> "0.0°\nLEVEL"
                                            "decibel_meter" -> "42 dB\nQUIET"
                                            else -> def.styleTag.uppercase()
                                        }
                                        Text(
                                            text = previewLabel,
                                            fontSize = 9.5.sp,
                                            lineHeight = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(def.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                            Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)) {
                                                Text(def.styleTag, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                            }
                                        }
                                        Text(def.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (isAdded) {
                                        Text("Added", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                    } else {
                                        Icon(Icons.Default.Add, contentDescription = "Add", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    if (filteredHtmlWidgets.isNotEmpty()) {
                        item(key = "header_html_widgets") {
                            Text(
                                text = "HTML WIDGETS (GINKO) (${filteredHtmlWidgets.size})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                            )
                        }
                        itemsIndexed(filteredHtmlWidgets, key = { _, hw -> "hw_${hw.id}" }) { _, hw ->
                            val isAdded = hw.id in activeHtmlWidgetIds
                            val appLabel = remember(hw.launchAppPackage) {
                                if (hw.launchAppPackage.isBlank()) null
                                else try {
                                    pm.getApplicationLabel(pm.getApplicationInfo(hw.launchAppPackage, 0)).toString()
                                } catch (_: Throwable) {
                                    hw.launchAppPackage
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isAdded) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth().clickable { onToggleHtmlWidget(hw.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 76.dp, height = 56.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                                            .border(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "</>\nHTML",
                                            fontSize = 10.sp,
                                            lineHeight = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(hw.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                            Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)) {
                                                Text("Ginko", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                            }
                                        }
                                        Text(
                                            text = if (appLabel != null) "Tap opens $appLabel" else "Custom HTML/CSS/JS widget",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isAdded) {
                                        Text("Added", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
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
                            val appLabel = remember(info) {
                                try {
                                    pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
                                } catch (_: Throwable) {
                                    info.provider.packageName
                                }
                            }
                            val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
                            val minCols = ((info.minWidth / density) / 56f).toInt().coerceIn(1, 6)
                            val minRows = ((info.minHeight / density) / 36f).toInt().coerceIn(1, 12)
                            val previewBitmap by produceState<android.graphics.Bitmap?>(initialValue = null, key1 = info.provider) {
                                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    try {
                                        val densityDpi = context.resources.displayMetrics.densityDpi
                                        val drawable = info.loadPreviewImage(context, densityDpi)
                                            ?: info.loadIcon(context, densityDpi)
                                        drawable?.let { d ->
                                            val rawW = d.intrinsicWidth.takeIf { it > 0 } ?: 160
                                            val rawH = d.intrinsicHeight.takeIf { it > 0 } ?: 120
                                            val scale = minOf(220f / rawW, 140f / rawH, 1f)
                                            val w = (rawW * scale).toInt().coerceIn(48, 220)
                                            val h = (rawH * scale).toInt().coerceIn(48, 140)
                                            val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
                                            val canvas = android.graphics.Canvas(bmp)
                                            d.setBounds(0, 0, w, h)
                                            d.draw(canvas)
                                            bmp
                                        }
                                    } catch (_: Throwable) {
                                        null
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth().clickable { onSelectProvider(info) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                        modifier = Modifier.size(width = 76.dp, height = 56.dp)
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.Center) {
                                            if (previewBitmap != null) {
                                                androidx.compose.foundation.Image(
                                                    bitmap = previewBitmap!!.asImageBitmap(),
                                                    contentDescription = label,
                                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "${minCols}×${minRows}",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = appLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1
                                        )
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
