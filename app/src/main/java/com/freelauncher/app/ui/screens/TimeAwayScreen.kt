package com.freelauncher.app.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.EnergySavingsLeaf
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.data.service.AppUsageBreakdown
import com.freelauncher.app.data.service.LongestBreakData
import com.freelauncher.app.data.service.TimeAwayStats
import com.freelauncher.app.ui.viewmodel.LauncherScreen
import com.freelauncher.app.ui.viewmodel.LauncherUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeAwayScreen(
    state: LauncherUiState,
    onNavigate: (LauncherScreen) -> Unit,
    onOpenUsageSettings: () -> Unit,
    onSwipeDirection: (com.freelauncher.app.ui.viewmodel.SwipeDirection) -> Unit = {},
    disableHorizontalSwipe: Boolean = false,
    modifier: Modifier = Modifier,
) {
    // Predictive back to Home is handled by MainActivity's PredictiveBackHandler with live Home preview

    var totalDragX by remember { mutableFloatStateOf(0f) }

    val hasPerm = state.hasUsagePermission
    val stats = state.timeAwayStats
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val horizontalSwipeMod = if (!disableHorizontalSwipe) {
        Modifier.pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = {
                    totalDragX = 0f
                },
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
            .padding(top = if (isLandscape) 8.dp else 20.dp)
            .navigationBarsPadding()
            .then(horizontalSwipeMod)
            .testTag("time_away_screen_root")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 12.dp else 16.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp)
        ) {
            // Header Row
            item {
                HeaderRow(
                    onBackClick = { onNavigate(LauncherScreen.HOME) },
                    isLandscape = isLandscape
                )
            }

            // Permission Warning Banner if Usage Stats access is missing
            if (!hasPerm) {
                item {
                    PermissionBanner(onOpenUsageSettings = onOpenUsageSettings)
                }
            }

            if (isLandscape) {
                // LANDSCAPE MODE: Optimized Dashboard Layout

                // Top Metrics Row: Today Hero Card + Last Break + Longest Break
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TodayHeroCard(
                            hasPerm = hasPerm,
                            stats = stats,
                            isLandscape = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        LastBreakCard(
                            hasPerm = hasPerm,
                            stats = stats,
                            modifier = Modifier.weight(1f)
                        )
                        LongestBreakCard(
                            hasPerm = hasPerm,
                            stats = stats,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Middle Row: Reclaimed Time Card + Mindful Insights + Top Apps
                item {
                    MindfulInsightsRow(hasPerm = hasPerm, stats = stats)
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DailyBudgetGoalCard(
                            hasPerm = hasPerm,
                            stats = stats,
                            modifier = Modifier.weight(1f)
                        )
                        FocusDetoxTimerCard(modifier = Modifier.weight(1f))
                    }
                }

                item {
                    HourlyActivityRhythmCard(hasPerm = hasPerm, stats = stats)
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ReclaimedTimeCard(
                            hasPerm = hasPerm,
                            stats = stats,
                            modifier = Modifier.weight(1f)
                        )
                        TopAppsTodayCard(
                            hasPerm = hasPerm,
                            apps = stats?.topAppsToday ?: emptyList(),
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }

                item {
                    MetricsGuideCard()
                }

                // Bottom Row: 2-Column Side-by-Side (Weekly Overview & Recent Longest Breaks)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Left Column: Weekly Overview
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Weekly Overview",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            WeeklyOverviewCard(hasPerm = hasPerm, stats = stats)
                        }

                        // Right Column: Recent Longest Breaks
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Recent Longest Breaks",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            val breaks = if (hasPerm) (stats?.longestBreaksHistory ?: emptyList()) else emptyList()
                            RecentLongestBreaksCard(hasPerm = hasPerm, breaks = breaks)
                        }
                    }
                }
            } else {
                // PORTRAIT MODE: Standard Single-Column Layout

                // Today Hero Card
                item {
                    TodayHeroCard(
                        hasPerm = hasPerm,
                        stats = stats,
                        isLandscape = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Stat Grid: Current Off-Screen Streak vs Longest Break (equal height!)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LastBreakCard(
                            hasPerm = hasPerm,
                            stats = stats,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        LongestBreakCard(
                            hasPerm = hasPerm,
                            stats = stats,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }

                // Mindful Insights Row (Focus Score, Avg Session, First Pickup)
                item {
                    MindfulInsightsRow(hasPerm = hasPerm, stats = stats)
                }

                // Pickup Cadence, Late-Night Wind-Down & Daily Streak Card
                item {
                    PickupCadenceAndWindDownCard(hasPerm = hasPerm, stats = stats)
                }

                // Daily Screen-Time Goal Tracker
                item {
                    DailyBudgetGoalCard(hasPerm = hasPerm, stats = stats)
                }

                // 24-Hour Activity Rhythm Chart
                item {
                    HourlyActivityRhythmCard(hasPerm = hasPerm, stats = stats)
                }

                // App Category Time Share
                item {
                    CategoryTimeBreakdownCard(
                        hasPerm = hasPerm,
                        stats = stats,
                        installedApps = state.installedApps
                    )
                }

                // Offline Focus Detox Timer
                item {
                    FocusDetoxTimerCard()
                }

                // 7-Day Screen Time Summary Card
                item {
                    ReclaimedTimeCard(hasPerm = hasPerm, stats = stats)
                }

                // Top Apps Today Card
                item {
                    Text(
                        text = "Top Apps Today",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                item {
                    TopAppsTodayCard(hasPerm = hasPerm, apps = stats?.topAppsToday ?: emptyList())
                }

                // Expandable Metrics Explainer
                item {
                    MetricsGuideCard()
                }

                // Weekly History Section Header & Card
                item {
                    Text(
                        text = "Weekly Screen Time",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                item {
                    WeeklyOverviewCard(hasPerm = hasPerm, stats = stats)
                }

                // Recent Longest Breaks Section Header
                item {
                    Text(
                        text = "Longest Daily Screen-Off Gaps",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                val breaks = if (hasPerm) (stats?.longestBreaksHistory ?: emptyList()) else emptyList()
                if (breaks.isNotEmpty()) {
                    items(breaks) { breakData ->
                        LongestBreakItem(breakData = breakData)
                    }
                } else {
                    item {
                        Text(
                            text = if (hasPerm) "No break history recorded yet." else "Grant usage access permission to track screen-off breaks.",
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
private fun HeaderRow(
    onBackClick: () -> Unit,
    isLandscape: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (isLandscape) 4.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("time_away_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to Home",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }

        Text(
            text = "time away",
            style = MaterialTheme.typography.displaySmall.copy(
                fontWeight = FontWeight.Light,
                letterSpacing = (-0.5).sp,
                fontSize = 32.sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.size(48.dp))
    }
}

@Composable
private fun PermissionBanner(onOpenUsageSettings: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Usage Access Required",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Text(
                text = "To accurately track phone-free time and break durations, grant Usage Access permission in system settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
            )
            Button(
                onClick = onOpenUsageSettings,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Grant Permission", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun TodayHeroCard(
    hasPerm: Boolean,
    stats: TimeAwayStats?,
    isLandscape: Boolean,
    modifier: Modifier = Modifier
) {
    val screenMins = if (hasPerm && stats != null) stats.todayScreenTimeMinutes else -1
    val formattedScreenTime = if (screenMins >= 0) {
        val hours = screenMins / 60
        val mins = screenMins % 60
        if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
    } else {
        "--"
    }
    val freeMins = if (hasPerm && stats != null) stats.todayPhoneFreeMinutes else -1
    val formattedFree = if (freeMins >= 0) {
        val fh = freeMins / 60
        val fm = freeMins % 60
        if (fh > 0) "${fh}h ${fm}m" else "${fm}m"
    } else "--"
    val elapsedMins = if (hasPerm && stats != null) stats.elapsedMinutesToday else -1
    val formattedElapsed = if (elapsedMins >= 0) {
        val eh = elapsedMins / 60
        val em = elapsedMins % 60
        if (eh > 0) "${eh}h ${em}m" else "${em}m"
    } else "--"
    val unlocksStr = if (hasPerm && stats != null) "${stats.todayUnlocks}" else "--"
    val phoneFreePct = if (hasPerm && stats != null) stats.phoneFreePercentToday.coerceIn(0, 100) else 0
    val deltaMins = if (hasPerm && stats != null) stats.deltaVsWeeklyAvgMinutes else 0
    val deltaText = when {
        !hasPerm || stats == null -> ""
        deltaMins <= -5 -> "${-deltaMins}m below 7d avg"
        deltaMins >= 5 -> "+${deltaMins}m above 7d avg"
        else -> "On par with 7d avg"
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            primaryColor.copy(alpha = 0.35f)
        ),
        modifier = modifier.testTag("today_hero_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isLandscape) 14.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SelfImprovement,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "SCREEN TIME TODAY",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.0.sp
                        ),
                        color = primaryColor
                    )
                }
                if (deltaText.isNotBlank()) {
                    val tokens = com.freelauncher.app.ui.theme.LocalAetherSurfaceTokens.current
                    Surface(
                        shape = CircleShape,
                        color = if (deltaMins <= 0) tokens.positiveContainer else tokens.negativeContainer,
                        border = androidx.compose.foundation.BorderStroke(
                            0.75.dp,
                            (if (deltaMins <= 0) tokens.positiveOnContainer else tokens.negativeOnContainer).copy(alpha = 0.35f)
                        )
                    ) {
                        Text(
                            text = deltaText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                            color = if (deltaMins <= 0) tokens.positiveOnContainer else tokens.negativeOnContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (hasPerm && stats != null) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(if (isLandscape) 58.dp else 68.dp)) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = primaryColor,
                                startAngle = -90f,
                                sweepAngle = 360f * (phoneFreePct / 100f),
                                useCenter = false,
                                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${phoneFreePct}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = primaryColor
                            )
                            Text("FREE", fontSize = 8.sp, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }

                Column(horizontalAlignment = if (hasPerm && stats != null) Alignment.Start else Alignment.CenterHorizontally) {
                    Text(
                        text = formattedScreenTime,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isLandscape) 30.sp else 40.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$unlocksStr unlocks • $formattedFree screen-off",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)
            ) {
                Text(
                    text = "Day elapsed: $formattedElapsed = $formattedScreenTime on-screen + $formattedFree screen-off",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun MindfulInsightsRow(
    hasPerm: Boolean,
    stats: TimeAwayStats?
) {
    val scoreText = if (hasPerm && stats != null) "${stats.todayFocusScore}/100" else "--"
    val avgText = if (hasPerm && stats != null) "${stats.avgSessionMinutes}m" else "--"
    val pickupText = if (hasPerm && stats != null) stats.firstPickupTimeLabel else "--"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        listOf(
            Triple("Focus Score", scoreText, "Balance index"),
            Triple("Avg Session", avgText, "Per unlock"),
            Triple("First Pickup", pickupText, "First active")
        ).forEach { (title, value, subtitle) ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                ),
                modifier = Modifier.weight(1f).fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TopAppsTodayCard(
    hasPerm: Boolean,
    apps: List<AppUsageBreakdown>,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!hasPerm) {
                Text(
                    text = "Grant usage access above to see which apps took your attention today.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else if (apps.isEmpty()) {
                Text(
                    text = "No app sessions over 1 minute recorded yet today.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else {
                val maxMins = apps.maxOfOrNull { it.minutes }?.coerceAtLeast(1) ?: 1
                apps.forEach { app ->
                    val hrs = app.minutes / 60
                    val remMins = app.minutes % 60
                    val timeLabel = if (hrs > 0) "${hrs}h ${remMins}m" else "${remMins}m"
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = app.appLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$timeLabel • ${app.percentOfScreenTime}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (app.minutes.toFloat() / maxMins.toFloat()).coerceIn(0.05f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricsGuideCard() {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "How These Metrics Work",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.secondary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Screen Time Today" to "Total foreground time inside user apps since 12:00 AM (Aether Launcher, keyboard, and SystemUI are excluded).",
                        "Screen-Off (Phone-Free)" to "All time elapsed since midnight minus active Screen Time (Elapsed - Screen Time = Screen-Off).",
                        "Idle Streak & Longest Break" to "Continuous locked or screen-off gaps detected from Android system keyguard and screen events.",
                        "Focus Score (0–100)" to "Up to 50 pts for low screen time (<2h best), 30 pts for low pickups (<30 unlocks best), plus mindful balance and focus session bonuses.",
                        "Avg Session & First Pickup" to "Average minutes spent per unlock (Screen Time ÷ Unlocks) and the timestamp of your first phone unlock today."
                    ).forEach { (metricName, explanation) ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = metricName,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LastBreakCard(
    hasPerm: Boolean,
    stats: TimeAwayStats?,
    modifier: Modifier = Modifier
) {
    val currentFormatted = if (hasPerm && stats != null) {
        val currentMins = stats.currentBreakMinutes
        val currentHrs = currentMins / 60
        val currentRemMins = currentMins % 60
        if (currentHrs > 0) "${currentHrs}h ${currentRemMins}m" else "${currentMins}m"
    } else {
        "--"
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
        ),
        modifier = modifier.testTag("current_break_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Idle Streak",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = currentFormatted,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Since last screen lock",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LongestBreakCard(
    hasPerm: Boolean,
    stats: TimeAwayStats?,
    modifier: Modifier = Modifier
) {
    val longestFormatted = if (hasPerm && stats != null) {
        val longestMins = stats.todayLongestBreakMinutes
        val longestHrs = longestMins / 60
        val longestRemMins = longestMins % 60
        if (longestHrs > 0) "${longestHrs}h ${longestRemMins}m" else "${longestMins}m"
    } else {
        "--"
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
        ),
        modifier = modifier.testTag("longest_break_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.HourglassTop,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Longest Break",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = longestFormatted,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Longest gap today",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReclaimedTimeCard(
    hasPerm: Boolean,
    stats: TimeAwayStats?,
    modifier: Modifier = Modifier
) {
    val totalWeeklyScreenMins = if (hasPerm && stats != null) {
        stats.weeklyHistory.sumOf { it.screenTimeMinutes }
    } else 0
    val weeklyFormatted = if (hasPerm && stats != null) {
        val weeklyHrs = totalWeeklyScreenMins / 60
        val weeklyRemMins = totalWeeklyScreenMins % 60
        if (weeklyHrs > 0) "${weeklyHrs}h ${weeklyRemMins}m" else "${weeklyRemMins}m"
    } else {
        "--"
    }
    val avgDailyMins = if (hasPerm && stats != null && stats.weeklyHistory.isNotEmpty()) {
        totalWeeklyScreenMins / stats.weeklyHistory.size.coerceAtLeast(1)
    } else 0
    val avgFormatted = if (hasPerm && stats != null) "${avgDailyMins / 60}h ${avgDailyMins % 60}m/day avg" else "Usage access needed"

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("reclaimed_time_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.EnergySavingsLeaf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "7-DAY SCREEN TIME",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = weeklyFormatted,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$avgFormatted across past 7 days",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun WeeklyOverviewCard(
    hasPerm: Boolean,
    stats: TimeAwayStats?,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("weekly_overview_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val history = if (hasPerm) (stats?.weeklyHistory ?: emptyList()) else emptyList()
            if (history.isEmpty()) {
                Text(
                    text = if (hasPerm) "No historical usage data recorded yet." else "Grant usage access permission above to view weekly statistics.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else {
                history.forEach { dayData ->
                    val screenMins = dayData.screenTimeMinutes
                    val maxChartMins = history.maxOfOrNull { it.screenTimeMinutes }?.coerceAtLeast(120) ?: 360
                    val usageRatio = (screenMins.toFloat() / maxChartMins.toFloat()).coerceIn(0f, 1f)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = dayData.dayLetter,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (dayData.isToday) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (dayData.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.width(24.dp)
                        )

                        LinearProgressIndicator(
                            progress = { usageRatio },
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(CircleShape),
                            color = if (dayData.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f),
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )

                        val hrs = screenMins / 60
                        val remMins = screenMins % 60
                        val formatted = if (hrs > 0) "${hrs}h ${remMins}m" else "${remMins}m"
                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (dayData.isToday) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (dayData.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.width(68.dp),
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentLongestBreaksCard(
    hasPerm: Boolean,
    breaks: List<LongestBreakData>,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (breaks.isEmpty()) {
                Text(
                    text = if (hasPerm) "No break history recorded yet." else "Grant usage access permission to track screen-off breaks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else {
                breaks.forEach { breakData ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = breakData.dayLabel,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        val hrs = breakData.minutes / 60
                        val mins = breakData.minutes % 60
                        val formatted = if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"

                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LongestBreakItem(breakData: LongestBreakData) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = breakData.dayLabel,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )

            val hrs = breakData.minutes / 60
            val mins = breakData.minutes % 60
            val formatted = if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"

            Text(
                text = formatted,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            )
        }
    }
}

@Composable
private fun DailyBudgetGoalCard(
    hasPerm: Boolean,
    stats: TimeAwayStats?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("aether_time_away_prefs", android.content.Context.MODE_PRIVATE) }
    var budgetHours by remember { mutableFloatStateOf(prefs.getFloat("daily_budget_hours", 3.0f).coerceIn(1f, 8f)) }
    val budgetMinutes = (budgetHours * 60f).toInt().coerceAtLeast(60)
    val usedMinutes = if (hasPerm && stats != null) stats.todayScreenTimeMinutes else 0
    val pct = (usedMinutes.toFloat() / budgetMinutes.toFloat()).coerceIn(0f, 1f)
    val overMinutes = (usedMinutes - budgetMinutes).coerceAtLeast(0)
    val leftMinutes = (budgetMinutes - usedMinutes).coerceAtLeast(0)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("DAILY SCREEN BUDGET", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp), color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (!hasPerm) "Goal: ${budgetHours}h/day"
                        else if (overMinutes > 0) "${overMinutes / 60}h ${overMinutes % 60}m over ${budgetHours}h goal"
                        else "${leftMinutes / 60}h ${leftMinutes % 60}m remaining of ${budgetHours}h goal",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (overMinutes > 0) Color(0xFFEF4444) else MaterialTheme.colorScheme.secondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilledTonalButton(
                        onClick = {
                            budgetHours = (budgetHours - 0.5f).coerceAtLeast(1f)
                            prefs.edit().putFloat("daily_budget_hours", budgetHours).apply()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.height(28.dp)
                    ) { Text("-30m", fontSize = 10.sp) }
                    FilledTonalButton(
                        onClick = {
                            budgetHours = (budgetHours + 0.5f).coerceAtMost(8f)
                            prefs.edit().putFloat("daily_budget_hours", budgetHours).apply()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.height(28.dp)
                    ) { Text("+30m", fontSize = 10.sp) }
                }
            }
            LinearProgressIndicator(
                progress = { pct },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = if (overMinutes > 0) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface
            )
        }
    }
}

@Composable
private fun HourlyActivityRhythmCard(
    hasPerm: Boolean,
    stats: TimeAwayStats?,
    modifier: Modifier = Modifier
) {
    val hourly = if (hasPerm && stats != null && stats.hourlyScreenMinutes.size == 24) {
        stats.hourlyScreenMinutes
    } else List(24) { 0 }
    val maxHourMins = (hourly.maxOrNull() ?: 0).coerceAtLeast(15)
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.surface

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = androidx.compose.foundation.BorderStroke(1.dp, primary.copy(alpha = 0.24f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("24-HOUR RHYTHM", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp), color = primary)
                Text(
                    text = if (hasPerm && stats != null) "Peak: ${stats.peakHourLabel}" else "Usage access needed",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                val count = 24
                val gap = 3.dp.toPx()
                val barW = ((size.width - gap * (count - 1)) / count.toFloat()).coerceAtLeast(2f)
                val peakVal = hourly.maxOrNull() ?: 0
                for (h in 0 until count) {
                    val mins = hourly[h]
                    val ratio = (mins.toFloat() / maxHourMins.toFloat()).coerceIn(0.06f, 1f)
                    val barH = size.height * ratio
                    val x = h * (barW + gap)
                    drawRoundRect(
                        color = subtle.copy(alpha = 0.4f),
                        topLeft = Offset(x, 0f),
                        size = Size(barW, size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                    )
                    if (mins > 0) {
                        drawRoundRect(
                            color = if (mins == peakVal) primary else primary.copy(alpha = 0.65f),
                            topLeft = Offset(x, size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("12a", "6a", "12p", "6p", "11p").forEach { lbl ->
                    Text(lbl, fontSize = 10.sp, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}

@Composable
private fun FocusDetoxTimerCard(modifier: Modifier = Modifier) {
    var selectedMins by remember { mutableIntStateOf(25) }
    var remainingSec by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running && remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
            if (remainingSec <= 0) {
                running = false
            }
        }
    }

    val totalSec = (selectedMins * 60).coerceAtLeast(1)
    val progress = 1f - (remainingSec.toFloat() / totalSec.toFloat())
    val mm = remainingSec / 60
    val ss = remainingSec % 60

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("DETOX FOCUS TIMER", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp), color = MaterialTheme.colorScheme.primary)
                    Text(String.format(java.util.Locale.US, "%02d:%02d", mm, ss), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(
                        onClick = { running = !running },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) { Text(if (running) "Pause" else "Start", fontSize = 12.sp) }
                    if (remainingSec != totalSec) {
                        TextButton(onClick = {
                            running = false
                            remainingSec = selectedMins * 60
                        }) { Text("Reset", fontSize = 11.sp) }
                    }
                }
            }
            LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(15, 25, 45, 60).forEach { m ->
                    FilterChip(
                        selected = selectedMins == m,
                        onClick = {
                            running = false
                            selectedMins = m
                            remainingSec = m * 60
                        },
                        label = { Text("${m}m", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PickupCadenceAndWindDownCard(
    hasPerm: Boolean,
    stats: TimeAwayStats?,
    modifier: Modifier = Modifier
) {
    val tokens = com.freelauncher.app.ui.theme.LocalAetherSurfaceTokens.current
    val unlocks = if (hasPerm && stats != null) stats.todayUnlocks else 0
    val elapsed = if (hasPerm && stats != null) stats.elapsedMinutesToday else 0
    val cadenceText = if (hasPerm && unlocks > 1 && elapsed > 0) "Every ${elapsed / unlocks}m" else "--"

    val hourly = if (hasPerm && stats != null && stats.hourlyScreenMinutes.size == 24) stats.hourlyScreenMinutes else emptyList()
    val lateNightMins = if (hourly.size == 24) hourly[23] + hourly.subList(0, 6).sum() else 0
    val goodWindDown = lateNightMins <= 20

    val streakDays = if (hasPerm && stats != null) {
        stats.weeklyHistory.count { it.focusScore >= 65 }
    } else 0

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("CADENCE & WIND-DOWN HEALTH", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp), color = MaterialTheme.colorScheme.primary)
                Surface(
                    shape = CircleShape,
                    color = if (goodWindDown) tokens.positiveContainer else tokens.negativeContainer
                ) {
                    Text(
                        text = if (!hasPerm) "No access" else if (goodWindDown) "Clean sleep window" else "${lateNightMins}m late-night",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        color = if (goodWindDown) tokens.positiveOnContainer else tokens.negativeOnContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    Triple("Pickup Interval", cadenceText, "Avg gap between checks"),
                    Triple("Late Night (11p–6a)", if (hasPerm) "${lateNightMins}m" else "--", "Sleep hygiene screen time"),
                    Triple("Mindful Days (7d)", if (hasPerm) "$streakDays / 7" else "--", "Days with Focus >= 65")
                ).forEach { (title, valStr, sub) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(title, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(valStr, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                            Text(sub, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTimeBreakdownCard(
    hasPerm: Boolean,
    stats: TimeAwayStats?,
    installedApps: List<com.freelauncher.app.data.models.AppItem>,
    modifier: Modifier = Modifier
) {
    val categoryTotals = remember(hasPerm, stats, installedApps) {
        if (!hasPerm || stats == null || stats.topAppsToday.isEmpty()) emptyList()
        else {
            val appByPkg = installedApps.associateBy { it.packageName }
            stats.topAppsToday
                .groupBy { breakdown -> appByPkg[breakdown.packageName]?.categoryTitle ?: "OTHER" }
                .map { (catTitle, list) -> catTitle to list.sumOf { it.minutes } }
                .sortedByDescending { it.second }
                .take(4)
        }
    }
    if (categoryTotals.isEmpty()) return

    val totalMins = categoryTotals.sumOf { it.second }.coerceAtLeast(1)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("CATEGORY ATTENTION MIX", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp), color = MaterialTheme.colorScheme.primary)
            categoryTotals.forEach { (catTitle, mins) ->
                val pct = ((mins * 100f) / totalMins).toInt().coerceIn(1, 100)
                val hrs = mins / 60
                val rem = mins % 60
                val lbl = if (hrs > 0) "${hrs}h ${rem}m" else "${rem}m"
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(catTitle, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                        Text("$lbl • $pct%", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    }
                    LinearProgressIndicator(
                        progress = { (mins.toFloat() / totalMins.toFloat()).coerceIn(0.05f, 1f) },
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                    )
                }
            }
        }
    }
}
