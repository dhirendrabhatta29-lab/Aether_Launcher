package com.freelauncher.app.ui.screens

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.data.service.AppUsageBreakdown
import com.freelauncher.app.data.service.TimeAwayStats
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.viewmodel.LauncherScreen
import com.freelauncher.app.ui.viewmodel.LauncherUiState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val TIME_AWAY_PREFS = "aether_time_away_prefs"
private const val KEY_DAILY_BUDGET_MINS = "daily_budget_mins"

@Composable
fun TimeAwayScreen(
    state: LauncherUiState,
    onNavigate: (LauncherScreen) -> Unit,
    onOpenUsageSettings: () -> Unit,
    onSwipeDirection: (com.freelauncher.app.ui.viewmodel.SwipeDirection) -> Unit = {},
    disableHorizontalSwipe: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var totalDragX by remember { mutableFloatStateOf(0f) }

    val hasPerm = state.hasUsagePermission
    val stats = state.timeAwayStats
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    var dailyBudgetMins by remember {
        val prefs = context.getSharedPreferences(TIME_AWAY_PREFS, Context.MODE_PRIVATE)
        mutableIntStateOf(prefs.getInt(KEY_DAILY_BUDGET_MINS, 240).coerceIn(60, 480))
    }

    fun updateBudget(newMins: Int) {
        val clamped = newMins.coerceIn(60, 480)
        dailyBudgetMins = clamped
        context.getSharedPreferences(TIME_AWAY_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_DAILY_BUDGET_MINS, clamped)
            .apply()
    }

    val horizontalSwipeMod = if (!disableHorizontalSwipe) {
        Modifier.pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { totalDragX = 0f },
                onDragEnd = {
                    val threshold = 65f
                    if (totalDragX < -threshold) {
                        onSwipeDirection(com.freelauncher.app.ui.viewmodel.SwipeDirection.LEFT)
                    } else if (totalDragX > threshold) {
                        onSwipeDirection(com.freelauncher.app.ui.viewmodel.SwipeDirection.RIGHT)
                    }
                },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    totalDragX += dragAmount
                }
            )
        }
    } else Modifier

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = if (isLandscape) 8.dp else 18.dp)
            .navigationBarsPadding()
            .then(horizontalSwipeMod)
            .testTag("time_away_screen_root")
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp)
        ) {
            // Header Row
            item(key = "header") {
                TimeAwayHeader(
                    hasPerm = hasPerm,
                    stats = stats,
                    dailyBudgetMins = dailyBudgetMins,
                    onBackClick = { onNavigate(LauncherScreen.HOME) },
                    onTitleClick = {
                        LauncherHaptics.playTick(context)
                        scope.launch { listState.animateScrollToItem(0) }
                    }
                )
            }

            if (!hasPerm) {
                item(key = "perm_banner") {
                    UsagePermissionBanner(onOpenUsageSettings = onOpenUsageSettings)
                }
            }

            // 1. Hero Balance Card
            item(key = "hero_balance") {
                HeroBalanceCard(hasPerm = hasPerm, stats = stats)
            }

            // 2. 3 Plain-English Quick Metrics
            item(key = "quick_metrics") {
                QuickMetricsRow(hasPerm = hasPerm, stats = stats)
            }

            // 3. Daily Screen Budget Card
            item(key = "daily_budget") {
                DailyBudgetCard(
                    hasPerm = hasPerm,
                    stats = stats,
                    dailyBudgetMins = dailyBudgetMins,
                    onAdjustBudget = { delta ->
                        LauncherHaptics.playClick(context)
                        updateBudget(dailyBudgetMins + delta)
                    }
                )
            }

            // 4. When You Used It (24h Dot-Matrix Rhythm)
            item(key = "hourly_rhythm") {
                HourlyDotRhythmCard(hasPerm = hasPerm, stats = stats)
            }

            // 5. Where Time Went (Top Apps)
            item(key = "where_time_went") {
                WhereTimeWentCard(
                    hasPerm = hasPerm,
                    screenMins = stats?.todayScreenTimeMinutes ?: 0,
                    apps = stats?.topAppsToday ?: emptyList()
                )
            }

            // 6. This Week (7-Day Visual Comparison)
            item(key = "this_week") {
                ThisWeekCard(
                    hasPerm = hasPerm,
                    stats = stats,
                    dailyBudgetMins = dailyBudgetMins
                )
            }
        }
    }
}

@Composable
private fun TimeAwayHeader(
    hasPerm: Boolean,
    stats: TimeAwayStats?,
    dailyBudgetMins: Int,
    onBackClick: () -> Unit,
    onTitleClick: () -> Unit
) {
    val awakeMins = stats?.elapsedMinutesToday ?: 0
    val screenMins = stats?.todayScreenTimeMinutes ?: 0
    val ratio = if (dailyBudgetMins > 0) screenMins.toFloat() / dailyBudgetMins.toFloat() else 0f
    val (statusLabel, statusColor) = when {
        !hasPerm || stats == null -> "No Access" to MaterialTheme.colorScheme.secondary
        ratio <= 0.75f -> "Balanced" to Color(0xFF4ADE80)
        ratio <= 1.0f -> "Near Limit" to Color(0xFFFBBF24)
        else -> "Over Budget" to Color(0xFFF87171)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .testTag("time_away_back_to_home")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Home",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onTitleClick)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "time away",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-0.5).sp,
                        fontSize = 30.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (hasPerm && awakeMins > 0) "Today · ${fmtMins(awakeMins)} awake" else "Digital balance",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = statusColor.copy(alpha = 0.14f),
            border = androidx.compose.foundation.BorderStroke(0.8.dp, statusColor.copy(alpha = 0.35f))
        ) {
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = statusColor,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun UsagePermissionBanner(onOpenUsageSettings: () -> Unit) {
    Surface(
        onClick = onOpenUsageSettings,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().testTag("usage_permission_banner")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text("Grant Usage Access", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text("Needed to measure screen time, pickups & breaks.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
            Text("Enable", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun HeroBalanceCard(hasPerm: Boolean, stats: TimeAwayStats?) {
    val screenMins = if (hasPerm) (stats?.todayScreenTimeMinutes ?: 0) else 0
    val awakeMins = if (hasPerm) (stats?.elapsedMinutesToday ?: 0).coerceAtLeast(screenMins).coerceAtLeast(1) else 1
    val offMins = (awakeMins - screenMins).coerceAtLeast(0)
    val onPct = ((screenMins.toFloat() / awakeMins.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    val offPct = 100 - onPct
    val delta = if (hasPerm) (stats?.deltaVsWeeklyAvgMinutes ?: 0) else 0

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = "Screen Time Today",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = if (hasPerm) fmtMins(screenMins) else "--",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-1).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (hasPerm && stats != null) {
                    val isLess = delta <= 0
                    val pillColor = if (isLess) Color(0xFF4ADE80) else Color(0xFFFBBF24)
                    val deltaText = if (delta == 0) "On avg"
                    else if (isLess) "−${fmtMins(abs(delta))} vs avg"
                    else "+${fmtMins(delta)} vs avg"

                    Surface(
                        shape = CircleShape,
                        color = pillColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = deltaText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = pillColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // On Phone vs Off Phone segmented bar
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
                ) {
                    val onWeight = (onPct / 100f).coerceIn(0.02f, 0.98f)
                    val offWeight = (1f - onWeight).coerceAtLeast(0.02f)
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(onWeight)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(offWeight)
                            .background(Color(0xFF4ADE80).copy(alpha = 0.75f))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                            Text("On phone", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Text(
                            text = if (hasPerm) "${fmtMins(screenMins)} ($onPct%)" else "--",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF4ADE80)))
                            Text("Off phone", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Text(
                            text = if (hasPerm) "${fmtMins(offMins)} ($offPct%)" else "--",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickMetricsRow(hasPerm: Boolean, stats: TimeAwayStats?) {
    val pickups = if (hasPerm) (stats?.todayUnlocks ?: 0) else 0
    val awakeMins = if (hasPerm) (stats?.elapsedMinutesToday ?: 0) else 0
    val everyMins = if (pickups > 0 && awakeMins > 0) (awakeMins / pickups).coerceAtLeast(1) else 0
    val avgSession = if (hasPerm) (stats?.avgSessionMinutes ?: 0) else 0
    val sessionCue = when {
        !hasPerm -> "--"
        avgSession <= 5 -> "Quick checks"
        avgSession <= 10 -> "Moderate"
        else -> "Long scrolls"
    }
    val longestBreak = if (hasPerm) (stats?.todayLongestBreakMinutes ?: 0) else 0

    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        QuickMetricTile(
            label = "Pickups",
            value = if (hasPerm) "${pickups}×" else "--",
            sub = if (hasPerm && everyMins > 0) "~every ${everyMins}m" else "Unlocks today",
            modifier = Modifier.weight(1f).fillMaxHeight()
        )
        QuickMetricTile(
            label = "Avg Session",
            value = if (hasPerm) "${avgSession}m" else "--",
            sub = sessionCue,
            modifier = Modifier.weight(1f).fillMaxHeight()
        )
        QuickMetricTile(
            label = "Best Break",
            value = if (hasPerm) fmtMins(longestBreak) else "--",
            sub = "Longest stretch",
            modifier = Modifier.weight(1f).fillMaxHeight()
        )
    }
}

@Composable
private fun QuickMetricTile(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 18.sp), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DailyBudgetCard(
    hasPerm: Boolean,
    stats: TimeAwayStats?,
    dailyBudgetMins: Int,
    onAdjustBudget: (Int) -> Unit
) {
    val screenMins = if (hasPerm) (stats?.todayScreenTimeMinutes ?: 0) else 0
    val pctUsed = if (dailyBudgetMins > 0) ((screenMins.toFloat() / dailyBudgetMins.toFloat()) * 100f).roundToInt() else 0
    val fillFrac = if (dailyBudgetMins > 0) (screenMins.toFloat() / dailyBudgetMins.toFloat()).coerceIn(0f, 1f) else 0f
    val fillColor = when {
        pctUsed <= 75 -> Color(0xFF4ADE80)
        pctUsed <= 100 -> Color(0xFFFBBF24)
        else -> Color(0xFFF87171)
    }
    val diff = dailyBudgetMins - screenMins
    val remainingText = when {
        !hasPerm -> "Budget: ${fmtMins(dailyBudgetMins)}"
        diff >= 0 -> "${fmtMins(diff)} left of ${fmtMins(dailyBudgetMins)} budget"
        else -> "${fmtMins(-diff)} over ${fmtMins(dailyBudgetMins)} budget"
    }
    val currentBreak = if (hasPerm) (stats?.currentBreakMinutes ?: 0) else 0

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DAILY SCREEN BUDGET",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { onAdjustBudget(-30) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease budget", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = if (hasPerm) "$pctUsed%" else fmtMins(dailyBudgetMins),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = fillColor
                    )
                    Surface(
                        onClick = { onAdjustBudget(30) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Add, contentDescription = "Increase budget", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fillFrac)
                        .clip(CircleShape)
                        .background(fillColor)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(remainingText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = if (hasPerm) "Current break: ${fmtMins(currentBreak)}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun HourlyDotRhythmCard(hasPerm: Boolean, stats: TimeAwayStats?) {
    val hourly = if (hasPerm && stats != null && stats.hourlyScreenMinutes.size == 24) {
        stats.hourlyScreenMinutes
    } else {
        List(24) { 0 }
    }
    val maxHourMins = (hourly.maxOrNull() ?: 0).coerceAtLeast(10)
    val peakHour = hourly.indices.maxByOrNull { hourly[it] } ?: 0
    val peakMins = hourly.getOrElse(peakHour) { 0 }
    var selectedHour by remember { mutableStateOf<Int?>(null) }

    val callout = if (!hasPerm) {
        "Grant usage access to see hourly rhythm"
    } else if (peakMins > 0) {
        "First pickup ${stats?.firstPickupTimeLabel ?: "--"} · Peak ${fmtHour(peakHour)} (${peakMins}m)"
    } else {
        "First pickup ${stats?.firstPickupTimeLabel ?: "--"}"
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("When You Used It", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                    Text(callout, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (selectedHour != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${fmtHour(selectedHour!!)} · ${hourly[selectedHour!!]}m",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // 24-hour Dot-Matrix Columns (5 dots tall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                for (hr in 0 until 24) {
                    val mins = hourly[hr]
                    val activeDots = if (mins <= 0) 0 else ((mins.toFloat() / maxHourMins.toFloat()) * 5f).roundToInt().coerceIn(1, 5)
                    val isPeak = mins > 0 && hr == peakHour
                    val isSelected = selectedHour == hr

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
                            .clickable { selectedHour = hr }
                            .padding(vertical = 4.dp)
                    ) {
                        for (row in 4 downTo 0) {
                            val lit = row < activeDots
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            lit && isPeak -> Color(0xFFFBBF24)
                                            lit -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                        }
                                    )
                            )
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("12a", "6a", "12p", "6p", "11p").forEach { tick ->
                    Text(tick, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}

@Composable
private fun WhereTimeWentCard(
    hasPerm: Boolean,
    screenMins: Int,
    apps: List<AppUsageBreakdown>
) {
    val topMax = (apps.maxOfOrNull { it.minutes } ?: 1).coerceAtLeast(1)
    val totalDenominator = screenMins.coerceAtLeast(1)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Where Time Went", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                Text("Share of screen time", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }

            if (!hasPerm || apps.isEmpty()) {
                Text(
                    text = if (!hasPerm) "Grant usage access to see app breakdown" else "No significant app usage recorded today",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else {
                val context = LocalContext.current
                apps.take(5).forEachIndexed { idx, app ->
                    val sharePct = ((app.minutes.toFloat() / totalDenominator.toFloat()) * 100f).roundToInt().coerceIn(1, 100)
                    val barFrac = (app.minutes.toFloat() / topMax.toFloat()).coerceIn(0.05f, 1f)
                    val fallbackColor = when (idx) {
                        0 -> MaterialTheme.colorScheme.primary
                        1 -> Color(0xFF38BDF8)
                        2 -> Color(0xFF4ADE80)
                        3 -> Color(0xFFFBBF24)
                        else -> MaterialTheme.colorScheme.secondary
                    }
                    val appColor = rememberAppIconColor(context = context, packageName = app.packageName, fallback = fallbackColor)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = app.appLabel,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = appColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "→",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = appColor.copy(alpha = 0.85f)
                                )
                            }
                            Text(
                                text = "${fmtMins(app.minutes)} · $sharePct%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(barFrac)
                                    .clip(CircleShape)
                                    .background(appColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThisWeekCard(
    hasPerm: Boolean,
    stats: TimeAwayStats?,
    dailyBudgetMins: Int
) {
    val history = if (hasPerm) (stats?.weeklyHistory ?: emptyList()) else emptyList()
    val avgMins = if (history.isNotEmpty()) (history.sumOf { it.screenTimeMinutes } / history.size) else 0
    val bestBreakMins = if (hasPerm) {
        (stats?.longestBreaksHistory?.maxOfOrNull { it.minutes } ?: stats?.todayLongestBreakMinutes ?: 0)
    } else 0
    val weekMax = maxOf(
        (dailyBudgetMins * 1.15f).roundToInt(),
        history.maxOfOrNull { it.screenTimeMinutes } ?: 60
    ).coerceAtLeast(60)
    val budgetFrac = (dailyBudgetMins.toFloat() / weekMax.toFloat()).coerceIn(0.05f, 0.95f)
    val budgetColor = Color(0xFFFBBF24)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("This Week", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                    Text("Dashed = budget", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFBBF24))
                }
                Text(
                    text = if (hasPerm && history.isNotEmpty()) "Avg ${fmtMins(avgMins)}/day · Best break ${fmtMins(bestBreakMins)}" else "7-day screen time vs budget",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (!hasPerm || history.isEmpty()) {
                Text(
                    text = "Grant usage access to compare your 7-day trend.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else {
                Box(modifier = Modifier.fillMaxWidth().height(124.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(bottom = 20.dp, top = 16.dp)) {
                        val y = size.height * (1f - budgetFrac)
                        drawLine(
                            color = budgetColor.copy(alpha = 0.75f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        history.forEach { day ->
                            val over = day.screenTimeMinutes > dailyBudgetMins
                            val barColor = when {
                                over -> Color(0xFFFBBF24)
                                day.isToday -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                            }
                            val hDp = ((day.screenTimeMinutes.toFloat() / weekMax.toFloat()) * 84f).dp.coerceIn(6.dp, 84.dp)

                            Column(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Text(
                                    text = if (day.screenTimeMinutes >= 60) "${day.screenTimeMinutes / 60}h" else "${day.screenTimeMinutes}m",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .width(20.dp)
                                        .height(hDp)
                                        .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                        .background(barColor)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = day.dayLetter.take(3),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (day.isToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun fmtMins(mins: Int): String {
    val absM = abs(mins)
    val h = absM / 60
    val m = absM % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h 00m"
        else -> "${m}m"
    }
}

private fun fmtHour(hr: Int): String = when {
    hr == 0 -> "12 AM"
    hr < 12 -> "$hr AM"
    hr == 12 -> "12 PM"
    else -> "${hr - 12} PM"
}

private val appIconColorCache = java.util.concurrent.ConcurrentHashMap<String, Color>()

@Composable
private fun rememberAppIconColor(
    context: android.content.Context,
    packageName: String,
    fallback: Color
): Color {
    val cached = appIconColorCache[packageName]
    val color by produceState(initialValue = cached ?: fallback, packageName) {
        if (cached != null) {
            value = cached
            return@produceState
        }
        val extracted = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val size = 24
                val bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bmp)
                drawable.setBounds(0, 0, size, size)
                drawable.draw(canvas)
                var bestColor = 0
                var bestScore = 0f
                val hsv = FloatArray(3)
                for (y in 0 until size step 2) {
                    for (x in 0 until size step 2) {
                        val px = bmp.getPixel(x, y)
                        if (android.graphics.Color.alpha(px) < 180) continue
                        android.graphics.Color.colorToHSV(px, hsv)
                        val sat = hsv[1]
                        val v = hsv[2]
                        val score = sat * (if (v in 0.25f..0.95f) 1.2f else 0.4f)
                        if (score > bestScore) {
                            bestScore = score
                            bestColor = px
                        }
                    }
                }
                bmp.recycle()
                if (bestColor != 0 && bestScore > 0.25f) {
                    android.graphics.Color.colorToHSV(bestColor, hsv)
                    hsv[2] = hsv[2].coerceAtLeast(0.72f)
                    Color(android.graphics.Color.HSVToColor(hsv))
                } else null
            } catch (_: Throwable) {
                null
            }
        }
        if (extracted != null) {
            appIconColorCache[packageName] = extracted
            value = extracted
        }
    }
    return color
}
