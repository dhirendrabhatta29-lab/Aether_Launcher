package com.freelauncher.app.ui.components

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.freelauncher.app.ui.util.BikramSambatCalendar
import com.freelauncher.app.ui.util.BsCalendarEvent
import com.freelauncher.app.ui.util.BsDate
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.viewmodel.LauncherUiState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class DefaultWidgetDef(
    val id: String,
    val title: String,
    val subtitle: String,
    val styleTag: String,
    val defaultHeightDp: Int = 204,
    val defaultColSpan: Int = 2,
    val defaultRowSpan: Int = 2
)

object DefaultWidgetsCatalog {
    val all: List<DefaultWidgetDef> = listOf(
        DefaultWidgetDef("dashboard", "Weather & Media Duo", "Atmosphere, battery & active media controls", "Aether", 176, 4, 3),
        DefaultWidgetDef("bs_calendar", "Bikram Sambat Calendar", "BS calendar synced with device events & add events in BS", "Nepal", 362, 4, 6),
        DefaultWidgetDef("solar_day_progress", "Day & Year Chronometer", "Day, week, month & year completion + daylight left", "Chrono", 238, 4, 4),
        DefaultWidgetDef("world_clock", "World Clock", "Nepal time (NPT) & global zones on tap", "Smart", 176, 2, 3),
        DefaultWidgetDef("daily_habits", "Daily Habit Checklist", "Tap habits to track today's streaks", "Mindful", 238, 4, 4),
        DefaultWidgetDef("screen_time_glance", "Screen Time & Focus", "Today's active screen hours, unlocks & phone-free pace", "Wellbeing", 176, 4, 3),
        DefaultWidgetDef("upcoming_countdown", "Event Countdown", "Track days remaining to a custom milestone date", "Smart", 176, 2, 3),
        DefaultWidgetDef("smart_breathing", "Mindful Breathing Pacer", "Interactive 4-4 calm breathing guide", "Mindful", 176, 2, 3),
        DefaultWidgetDef("smart_quick_apps", "Quick Apps Dock", "Instant launch bar for your pinned apps", "Smart", 114, 4, 2)
    )
}

@Composable
fun ExtraDefaultWidgetCard(
    widgetId: String,
    state: LauncherUiState,
    heightDp: Int,
    onLaunchApp: (com.freelauncher.app.data.models.AppItem) -> Unit = {}
) {
    val context = LocalContext.current
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(26.dp)),
        cornerRadius = 26.dp,
        forceGlass = true
    ) {
        val usesScrollWrapper = widgetId in setOf("bs_calendar", "solar_day_progress", "daily_habits", "screen_time_glance")
        val contentModifier = if (usesScrollWrapper) {
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxSize()
        }
        Box(modifier = contentModifier) {
            when (widgetId) {
                "bs_calendar" -> BikramSambatCalendarWidgetContent(context)
                "solar_day_progress" -> SolarDayYearChronometerContent()
                "world_clock" -> WorldClockWidgetContent(context)
                "daily_habits" -> DailyHabitsChecklistContent(context)
                "screen_time_glance" -> ScreenTimeGlanceContent(state)
                "upcoming_countdown" -> UpcomingCountdownContent(context)
                "smart_breathing" -> SmartBreathingContent()
                "smart_quick_apps" -> SmartQuickAppsContent(state, onLaunchApp)
                else -> Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    Text(widgetId, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun BikramSambatCalendarWidgetContent(context: Context) {
    val todayBs = remember { BikramSambatCalendar.todayBs() }
    var viewYear by remember { mutableIntStateOf(todayBs.year) }
    var viewMonth by remember { mutableIntStateOf(todayBs.month) }
    var selectedDay by remember { mutableIntStateOf(todayBs.day) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }

    val daysInMonth = remember(viewYear, viewMonth) {
        BikramSambatCalendar.daysInBsMonth(viewYear, viewMonth)
    }
    val startDow = remember(viewYear, viewMonth) {
        BikramSambatCalendar.firstDayOfWeekForBsMonth(viewYear, viewMonth)
    }
    val monthEvents by produceState<Map<Int, List<BsCalendarEvent>>>(
        initialValue = emptyMap(),
        viewYear, viewMonth, refreshTrigger
    ) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            BikramSambatCalendar.queryEventsForBsMonth(context, viewYear, viewMonth)
        }
    }

    val clampedSelectedDay = selectedDay.coerceIn(1, daysInMonth)
    val selectedBs = BsDate(viewYear, viewMonth, clampedSelectedDay)
    val selectedAd = remember(selectedBs) {
        val (adY, adM, adD) = BikramSambatCalendar.bsToAd(selectedBs.year, selectedBs.month, selectedBs.day)
        String.format(Locale.US, "%04d-%02d-%02d AD", adY, adM, adD)
    }
    val eventsForSelectedDay = monthEvents[clampedSelectedDay].orEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    onClick = {
                        LauncherHaptics.playTick(context)
                        if (viewMonth > 1) viewMonth-- else if (viewYear > 2000) {
                            viewYear--
                            viewMonth = 12
                        }
                    },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Prev Month", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
                Column {
                    Text(
                        text = "${BikramSambatCalendar.MONTH_NAMES[viewMonth - 1]} $viewYear BS",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = selectedAd,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(
                    onClick = {
                        LauncherHaptics.playTick(context)
                        if (viewMonth < 12) viewMonth++ else if (viewYear < 2099) {
                            viewYear++
                            viewMonth = 1
                        }
                    },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Next Month", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }

            Surface(
                onClick = {
                    LauncherHaptics.playClick(context)
                    showAddDialog = true
                },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add BS Event", tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(14.dp))
                    Text("Event", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val totalCells = startDow + daysInMonth
        val weekRows = (totalCells + 6) / 7
        for (week in 0 until weekRows) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (dow in 0..6) {
                    val cellIdx = week * 7 + dow
                    val dayNum = cellIdx - startDow + 1
                    if (dayNum in 1..daysInMonth) {
                        val isToday = viewYear == todayBs.year && viewMonth == todayBs.month && dayNum == todayBs.day
                        val isSelected = dayNum == clampedSelectedDay
                        val hasEvents = !monthEvents[dayNum].isNullOrEmpty()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        isToday -> MaterialTheme.colorScheme.primary
                                        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable {
                                    LauncherHaptics.playTick(context)
                                    selectedDay = dayNum
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = dayNum.toString(),
                                    fontSize = 11.sp,
                                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        isToday -> MaterialTheme.colorScheme.onPrimary
                                        dow == 6 -> Color(0xFFF87171) // Saturday holiday tint
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                if (hasEvents) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f).height(30.dp))
                    }
                }
            }
        }

        val upcomingEvents by produceState<List<BsCalendarEvent>>(
            initialValue = emptyList(),
            refreshTrigger
        ) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                BikramSambatCalendar.queryUpcomingEvents(context, limit = 3)
            }
        }

        // Events summary for selected BS day (or next upcoming events if selected day has none)
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
        val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
        if (eventsForSelectedDay.isNotEmpty()) {
            eventsForSelectedDay.take(2).forEach { ev ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "• ${ev.title}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (ev.allDay) "All day" else timeFmt.format(Date(ev.startMillis)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        } else if (upcomingEvents.isNotEmpty()) {
            val todayStartMs = remember {
                Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            }
            Text(
                text = "UPCOMING EVENTS",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp, letterSpacing = 1.sp),
                color = MaterialTheme.colorScheme.primary
            )
            upcomingEvents.take(2).forEach { ev ->
                val evStartCal = Calendar.getInstance().apply {
                    timeInMillis = ev.startMillis
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val daysAway = ((evStartCal.timeInMillis - todayStartMs) / 86_400_000L).toInt().coerceAtLeast(0)
                val whenLabel = when (daysAway) {
                    0 -> if (ev.allDay) "Today" else timeFmt.format(Date(ev.startMillis))
                    1 -> "Tomorrow"
                    else -> "${ev.bsDate.shortMonthName} ${ev.bsDate.day} (${daysAway}d)"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "• ${ev.title}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = whenLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        } else {
            Text(
                text = "No upcoming events",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (showAddDialog) {
        var titleDraft by remember { mutableStateOf("") }
        var bsYearDraft by remember { mutableIntStateOf(selectedBs.year) }
        var bsMonthDraft by remember { mutableIntStateOf(selectedBs.month) }
        var bsDayDraft by remember { mutableIntStateOf(selectedBs.day) }
        var hourDraft by remember { mutableIntStateOf(9) }
        val maxDayInDraft = BikramSambatCalendar.daysInBsMonth(bsYearDraft, bsMonthDraft)
        val clampedDay = bsDayDraft.coerceIn(1, maxDayInDraft)
        val (adY, adM, adD) = BikramSambatCalendar.bsToAd(bsYearDraft, bsMonthDraft, clampedDay)

        Dialog(onDismissRequest = { showAddDialog = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Add Event (Bikram Sambat)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        label = { Text("Event title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Year: $bsYearDraft BS", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { bsYearDraft = (bsYearDraft - 1).coerceIn(2000, 2099) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("-") }
                            FilledTonalButton(onClick = { bsYearDraft = (bsYearDraft + 1).coerceIn(2000, 2099) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("+") }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Month: ${BikramSambatCalendar.MONTH_NAMES[bsMonthDraft - 1]}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { bsMonthDraft = if (bsMonthDraft > 1) bsMonthDraft - 1 else 12 }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("<") }
                            FilledTonalButton(onClick = { bsMonthDraft = if (bsMonthDraft < 12) bsMonthDraft + 1 else 1 }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text(">") }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Day: $clampedDay / Time: ${String.format(Locale.US, "%02d:00", hourDraft)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { bsDayDraft = if (clampedDay > 1) clampedDay - 1 else maxDayInDraft }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("-D") }
                            FilledTonalButton(onClick = { bsDayDraft = if (clampedDay < maxDayInDraft) clampedDay + 1 else 1 }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("+D") }
                            FilledTonalButton(onClick = { hourDraft = (hourDraft + 1) % 24 }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("+1h") }
                        }
                    }

                    Text(
                        text = String.format(Locale.US, "Syncs to Device Calendar as %04d-%02d-%02d AD", adY, adM, adD),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val title = titleDraft.trim().ifBlank { "Bikram Sambat Event" }
                                val inserted = BikramSambatCalendar.insertEventFromBsDate(
                                    context = context,
                                    bsDate = BsDate(bsYearDraft, bsMonthDraft, clampedDay),
                                    title = title,
                                    hour = hourDraft,
                                    minute = 0
                                )
                                android.widget.Toast.makeText(
                                    context,
                                    if (inserted) "Event synced to device calendar (AD)" else "Opening device calendar to save event",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                                refreshTrigger++
                                showAddDialog = false
                            }
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SolarDayYearChronometerContent() {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(15_000L)
        }
    }
    val cal = remember(now) { Calendar.getInstance().apply { time = now } }
    val minsToday = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val dayPct = (minsToday / 1440f).coerceIn(0f, 1f)
    val remainMins = (1440 - minsToday).coerceAtLeast(0)
    val dayOfWeek = ((cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY) + 7) % 7
    val weekPct = ((dayOfWeek + dayPct) / 7f).coerceIn(0f, 1f)
    val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
    val maxDom = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
    val monthPct = (dayOfMonth.toFloat() / maxDom.toFloat()).coerceIn(0f, 1f)
    val doy = cal.get(Calendar.DAY_OF_YEAR)
    val maxDoy = cal.getActualMaximum(Calendar.DAY_OF_YEAR).coerceAtLeast(365)
    val yearPct = (doy.toFloat() / maxDoy.toFloat()).coerceIn(0f, 1f)
    val phase = when (cal.get(Calendar.HOUR_OF_DAY)) {
        in 5..8 -> "Dawn Rhythm"
        in 9..11 -> "Peak Focus"
        in 12..16 -> "Afternoon Flow"
        in 17..20 -> "Golden Wind-Down"
        else -> "Rest & Night"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("CHRONOMETER", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp), color = MaterialTheme.colorScheme.primary)
                Text(phase, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                text = "${remainMins / 60}h ${remainMins % 60}m left",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
        }

        ChronoMeterRow("Today", dayPct, "${(dayPct * 100).toInt()}%")
        ChronoMeterRow("Week", weekPct, "${(weekPct * 100).toInt()}%")
        ChronoMeterRow("Month", monthPct, "$dayOfMonth/$maxDom")
        ChronoMeterRow("Year", yearPct, "$doy/$maxDoy d")
    }
}

@Composable
private fun ChronoMeterRow(label: String, progress: Float, suffix: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(suffix, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = MaterialTheme.colorScheme.secondary)
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun WorldClockWidgetContent(context: Context) {
    val zones = remember {
        listOf(
            "Kathmandu" to "Asia/Kathmandu",
            "UTC / London" to "Europe/London",
            "New York" to "America/New_York",
            "Tokyo" to "Asia/Tokyo",
            "Dubai" to "Asia/Dubai",
            "Sydney" to "Australia/Sydney"
        )
    }
    var selectedIdx by remember { mutableIntStateOf(0) }
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(5000L)
        }
    }
    val (city, tzId) = zones[selectedIdx]
    val formatted = remember(now, tzId) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone(tzId) }.format(now)
    }
    val dayStr = remember(now, tzId) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone(tzId) }.format(now)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable {
                LauncherHaptics.playTick(context)
                selectedIdx = (selectedIdx + 1) % zones.size
            }
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("WORLD", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp), color = MaterialTheme.colorScheme.primary)
            Icon(Icons.Outlined.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        }
        Column {
            Text(
                text = formatted,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = "$city · $dayStr",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DailyHabitsChecklistContent(context: Context) {
    val prefs = remember(context) { context.getSharedPreferences("aether_habits_prefs", Context.MODE_PRIVATE) }
    val todayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val habits = remember { listOf("Hydrate 2L", "Deep Work 60m", "Move / Walk", "Read 15 pages") }
    var checkedSet by remember(todayKey) {
        val saved = prefs.getString("checked_$todayKey", "") ?: ""
        mutableStateOf(saved.split("|").filter { it.isNotBlank() }.toSet())
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("DAILY HABITS", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp), color = MaterialTheme.colorScheme.primary)
            Text("${checkedSet.size}/${habits.size}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
        }
        habits.forEach { habit ->
            val done = habit in checkedSet
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (done) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .clickable {
                        LauncherHaptics.playTick(context)
                        val next = if (done) checkedSet - habit else checkedSet + habit
                        checkedSet = next
                        prefs.edit().putString("checked_$todayKey", next.joinToString("|")).apply()
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(habit, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
                Text(if (done) "✓" else "○", fontWeight = FontWeight.Bold, color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

@Composable
private fun ScreenTimeGlanceContent(state: LauncherUiState) {
    val stats = state.timeAwayStats
    val screenMins = stats?.todayScreenTimeMinutes ?: 0
    val freeMins = stats?.todayPhoneFreeMinutes ?: 0
    val topApp = stats?.topAppsToday?.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("FOCUS & SCREEN TIME", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp), color = MaterialTheme.colorScheme.primary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("${screenMins / 60}h ${screenMins % 60}m", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                Text("Screen time today", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${freeMins / 60}h ${freeMins % 60}m", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                Text("Phone-free (awake)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
        }
        if (topApp != null) {
            Text(
                text = "Most used: ${topApp.appLabel} (${topApp.minutes}m)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UpcomingCountdownContent(context: Context) {
    val prefs = remember(context) { context.getSharedPreferences("aether_widgets_prefs", Context.MODE_PRIVATE) }
    var targetName by remember { mutableStateOf(prefs.getString("countdown_title", "Nepali New Year") ?: "Nepali New Year") }
    var daysOffset by remember { mutableIntStateOf(prefs.getInt("countdown_days", 14).coerceIn(1, 365)) }
    var editing by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable {
                LauncherHaptics.playTick(context)
                editing = !editing
            }
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("COUNTDOWN", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp), color = MaterialTheme.colorScheme.primary)
            Text(if (editing) "Save" else "Edit", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        if (!editing) {
            Column {
                Text("${daysOffset}d", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                Text(targetName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = {
                    daysOffset = (daysOffset - 1).coerceAtLeast(1)
                    prefs.edit().putInt("countdown_days", daysOffset).apply()
                }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("-") }
                Text("${daysOffset}d", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FilledTonalButton(onClick = {
                    daysOffset = (daysOffset + 1).coerceAtMost(365)
                    prefs.edit().putInt("countdown_days", daysOffset).apply()
                }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("+") }
            }
        }
    }
}

@Composable
private fun SmartBreathingContent() {
    var active by remember { mutableStateOf(false) }
    val infinite = rememberInfiniteTransition(label = "breath")
    val anim by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath_scale"
    )
    val scale = if (active) anim else 0.6f
    val phase = if (!active) "Tap · 4-4 Calm" else if (anim > 0.72f) "Exhale..." else "Inhale..."

    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable { active = !active }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("BREATHE", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp), color = MaterialTheme.colorScheme.primary)
            Text(phase, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface, maxLines = 2)
        }
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(54.dp)) {
            Box(
                modifier = Modifier
                    .size((52 * scale).dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            )
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun SmartQuickAppsContent(
    state: LauncherUiState,
    onLaunchApp: (com.freelauncher.app.data.models.AppItem) -> Unit
) {
    val apps = state.pinnedApps.ifEmpty { state.installedApps.take(4) }.take(4)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text("QUICK APPS DOCK", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp), color = MaterialTheme.colorScheme.primary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            apps.forEach { app ->
                Surface(
                    onClick = { onLaunchApp(app) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}
