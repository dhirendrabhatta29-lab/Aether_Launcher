package com.freelauncher.app.ui.screens

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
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
import kotlin.math.abs

@Composable
fun WidgetsScreen(
    state: LauncherUiState,
    appWidgetHost: AppWidgetHost?,
    appWidgetManager: AppWidgetManager?,
    onNavigate: (LauncherScreen) -> Unit,
    onSwipeDirection: (com.freelauncher.app.ui.viewmodel.SwipeDirection) -> Unit = {},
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
    modifier: Modifier = Modifier
) {
    BackHandler {
        onNavigate(LauncherScreen.HOME)
    }

    val context = LocalContext.current
    var showWidgetCatalogDialog by remember { mutableStateOf(false) }
    var quickNoteInput by remember { mutableStateOf("") }
    var totalDragX by remember { mutableFloatStateOf(0f) }
    var totalDragY by remember { mutableFloatStateOf(0f) }

    // Removable & resizable state for built-in widgets (persisted in SharedPreferences)
    val prefs = remember(context) { context.getSharedPreferences("aether_widgets_prefs", android.content.Context.MODE_PRIVATE) }
    var showDashboardRow by remember { mutableStateOf(prefs.getBoolean("show_dashboard_row", true)) }
    var dashboardHeightDp by remember { mutableIntStateOf(prefs.getInt("dashboard_height_dp", 148)) }
    var showQuickNote by remember { mutableStateOf(prefs.getBoolean("show_quick_note", true)) }
    var quickNoteHeightDp by remember { mutableIntStateOf(prefs.getInt("quick_note_height_dp", 168)) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (state.frostedSectionBackgrounds) {
                    Modifier.background(
                        Color(0xFF0E1118).copy(
                            alpha = (0.14f + 0.34f * state.frostIntensity).coerceIn(0.08f, 0.52f)
                        )
                    )
                } else Modifier
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        totalDragX = 0f
                        totalDragY = 0f
                    },
                    onDragEnd = {
                        val threshold = 70f
                        if (abs(totalDragX) > abs(totalDragY)) {
                            if (totalDragX > threshold) {
                                onSwipeDirection(com.freelauncher.app.ui.viewmodel.SwipeDirection.RIGHT)
                            } else if (totalDragX < -threshold) {
                                onSwipeDirection(com.freelauncher.app.ui.viewmodel.SwipeDirection.LEFT)
                            }
                        } else {
                            if (totalDragY > threshold) {
                                onSwipeDirection(com.freelauncher.app.ui.viewmodel.SwipeDirection.DOWN)
                            } else if (totalDragY < -threshold) {
                                onSwipeDirection(com.freelauncher.app.ui.viewmodel.SwipeDirection.UP)
                            }
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        totalDragX += dragAmount.x
                        totalDragY += dragAmount.y
                    }
                )
            }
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
                text = "widgets",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-0.5).sp,
                    fontSize = 30.sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Lock / Unlock Widget Layout button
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
            // Built-in Dashboard Row: Weather & Battery + Media Controller (removable & resizable when unlocked)
            if (showDashboardRow) {
                item(key = "builtin_glass_dashboard") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!state.isWidgetsLayoutLocked) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "-",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .clickable {
                                        dashboardHeightDp = (dashboardHeightDp - 24).coerceIn(115, 260)
                                        prefs.edit().putInt("dashboard_height_dp", dashboardHeightDp).apply()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                            Text(
                                text = "+",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .clickable {
                                        dashboardHeightDp = (dashboardHeightDp + 24).coerceIn(115, 260)
                                        prefs.edit().putInt("dashboard_height_dp", dashboardHeightDp).apply()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Remove Dashboard Widget",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable {
                                        showDashboardRow = false
                                        prefs.edit().putBoolean("show_dashboard_row", false).apply()
                                    }
                            )
                        }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Weather & Power Glass Tile
                            LiquidGlassCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(dashboardHeightDp.dp),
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
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }

                    // Active Media Glass Tile
                    LiquidGlassCard(
                        modifier = Modifier
                            .weight(1.25f)
                            .height(dashboardHeightDp.dp),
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
            }

            // 3. Mindful Note Card (removable & resizable)
            if (showQuickNote) {
                item(key = "glass_mindful_note") {
                    val topNote = state.notes.firstOrNull()
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = quickNoteHeightDp.dp),
                        cornerRadius = 24.dp,
                        forceGlass = true
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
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
                                if (!state.isWidgetsLayoutLocked) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "-",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier
                                            .clickable {
                                                quickNoteHeightDp = (quickNoteHeightDp - 24).coerceIn(130, 300)
                                                prefs.edit().putInt("quick_note_height_dp", quickNoteHeightDp).apply()
                                            }
                                            .padding(horizontal = 6.dp)
                                    )
                                    Text(
                                        text = "+",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier
                                            .clickable {
                                                quickNoteHeightDp = (quickNoteHeightDp + 24).coerceIn(130, 300)
                                                prefs.edit().putInt("quick_note_height_dp", quickNoteHeightDp).apply()
                                            }
                                            .padding(horizontal = 6.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Remove Note Widget",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                showQuickNote = false
                                                prefs.edit().putBoolean("show_quick_note", false).apply()
                                            }
                                    )
                                }
                                }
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

            if (!showDashboardRow || !showQuickNote) {
                item(key = "restore_builtin_widgets") {
                    TextButton(
                        onClick = {
                            showDashboardRow = true
                            showQuickNote = true
                            prefs.edit()
                                .putBoolean("show_dashboard_row", true)
                                .putBoolean("show_quick_note", true)
                                .apply()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Restore Hidden Built-in Widgets")
                    }
                }
            }

            // 4. Bound System AppWidgets wrapped in universal Liquid Glass container
            items(state.boundWidgets, key = { it.appWidgetId }) { widgetItem ->
                LiquidGlassAppWidgetCard(
                    item = widgetItem,
                    forceLiquidGlass = state.forceLiquidGlassWidgets || widgetItem.forceLiquidGlass,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager,
                    isLayoutLocked = state.isWidgetsLayoutLocked,
                    colSpan = (state.homeWidgetGridSizes[widgetItem.appWidgetId]?.first ?: 4).coerceIn(2, 4),
                    isPinnedToHome = widgetItem.appWidgetId in state.homeWidgetIds,
                    onTogglePinToHome = { onTogglePinToHome(widgetItem.appWidgetId) },
                    onMoveUp = { onMoveWidget(widgetItem.appWidgetId, -1) },
                    onMoveDown = { onMoveWidget(widgetItem.appWidgetId, 1) },
                    onResizeWidth = { deltaCols ->
                        val cur = state.homeWidgetGridSizes[widgetItem.appWidgetId] ?: (4 to 2)
                        onResizeWidgetGrid(widgetItem.appWidgetId, (cur.first + deltaCols).coerceIn(2, 4), cur.second)
                    },
                    onRemove = { onRemoveBoundWidget(widgetItem.appWidgetId) },
                    onResizeHeight = { delta ->
                        val nextHeight = (widgetItem.heightDp + delta).coerceIn(110, 460)
                        onUpdateWidgetHeight(widgetItem.appWidgetId, nextHeight)
                    }
                )
            }

            // 5. Add System AppWidget Button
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
                            text = "Add Any Installed App Widget (Auto Liquid Glass)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    if (showWidgetCatalogDialog) {
        InstalledWidgetPickerDialog(
            appWidgetManager = appWidgetManager,
            onSelectProvider = { providerInfo ->
                showWidgetCatalogDialog = false
                onRequestBindSystemWidget(providerInfo)
            },
            onDismiss = { showWidgetCatalogDialog = false }
        )
    }
}

@Composable
private fun LiquidGlassAppWidgetCard(
    item: BoundWidgetItem,
    forceLiquidGlass: Boolean,
    appWidgetHost: AppWidgetHost?,
    appWidgetManager: AppWidgetManager?,
    isLayoutLocked: Boolean,
    colSpan: Int,
    isPinnedToHome: Boolean,
    onTogglePinToHome: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onResizeWidth: (Int) -> Unit,
    onRemove: () -> Unit,
    onResizeHeight: (Int) -> Unit
) {
    val context = LocalContext.current
    val providerInfo = remember(item.appWidgetId, appWidgetManager) {
        try {
            appWidgetManager?.getAppWidgetInfo(item.appWidgetId)
        } catch (_: Exception) {
            null
        }
    }

    val widthFraction = (colSpan / 4f).coerceIn(0.5f, 1f)
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(item.heightDp.dp),
        cornerRadius = 26.dp,
        forceGlass = true
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Subtle Liquid Glass Widget Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (!isLayoutLocked) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "↑",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.clickable(onClick = onMoveUp).padding(horizontal = 4.dp)
                    )
                    Text(
                        text = "↓",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.clickable(onClick = onMoveDown).padding(horizontal = 4.dp)
                    )
                    IconButton(onClick = onTogglePinToHome, modifier = Modifier.size(26.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Home,
                            contentDescription = if (isPinnedToHome) "Remove from Home" else "Pin to Home",
                            tint = if (isPinnedToHome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    TextButton(
                        onClick = { onResizeWidth(-1) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        modifier = Modifier.height(24.dp)
                    ) { Text("W-", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    TextButton(
                        onClick = { onResizeWidth(1) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        modifier = Modifier.height(24.dp)
                    ) { Text("W+", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    TextButton(
                        onClick = { onResizeHeight(-40) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        modifier = Modifier.height(24.dp)
                    ) { Text("H-", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    TextButton(
                        onClick = { onResizeHeight(40) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        modifier = Modifier.height(24.dp)
                    ) { Text("H+", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remove Widget",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                }
            }

            // Hosted AppWidget View with automatic Liquid Glass override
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
                            val child = container.getChildAt(0)
                            if (child is android.appwidget.AppWidgetHostView) {
                                LiquidGlassWidgetTransformer.applyLiquidGlassTransform(child, forceLiquidGlass)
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
}

@Composable
private fun InstalledWidgetPickerDialog(
    appWidgetManager: AppWidgetManager?,
    onSelectProvider: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val pm = context.packageManager
    val providers = remember(appWidgetManager) {
        try {
            appWidgetManager?.installedProviders?.sortedBy { info ->
                info.loadLabel(pm) ?: info.provider.packageName
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f),
            cornerRadius = 26.dp,
            forceGlass = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Select System Widget",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Every widget is automatically styled with Liquid Glass",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(providers, key = { "${it.provider.packageName}/${it.provider.className}" }) { info ->
                        val label = remember(info) {
                            info.loadLabel(pm)?.toString() ?: info.provider.shortClassName
                        }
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
