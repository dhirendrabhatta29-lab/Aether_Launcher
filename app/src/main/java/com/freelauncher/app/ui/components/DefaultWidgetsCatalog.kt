package com.freelauncher.app.ui.components

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
        DefaultWidgetDef("dashboard", "Weather & Media Duo", "Atmosphere, battery & active media controls", "Aether", 168, 6, 4),
        DefaultWidgetDef("bs_calendar", "Bikram Sambat Calendar", "BS calendar synced with device events & add events in BS", "Nepal", 344, 6, 8),
        DefaultWidgetDef("solar_day_progress", "Day & Year Chronometer (BS)", "Launch-style BS year dot-matrix, countdown & progress", "Chrono", 232, 6, 5),
        DefaultWidgetDef("battery_health", "Battery Health & Power", "Live battery %, temperature, voltage, health & wattage", "Power", 172, 6, 4),
        DefaultWidgetDef("inline_calculator", "Quick Calculator", "Interactive glass calculator with tap-to-copy result", "Tools", 256, 6, 6),
        DefaultWidgetDef("live_compass", "Glass Compass", "Live magnetic heading dial with cardinal & degree readout", "Tools", 172, 3, 4),
        DefaultWidgetDef("spirit_level", "Spirit Level", "Live 2-axis bubble level with pitch & roll degrees", "Tools", 172, 3, 4),
        DefaultWidgetDef("decibel_meter", "Decibel Meter", "Live ambient sound level (dB) with dot level meter", "Tools", 172, 3, 4),
        DefaultWidgetDef("barometer_pressure", "Barometer & Altitude", "Live atmospheric pressure (hPa), altitude & gauge", "Tools", 172, 3, 4),
        DefaultWidgetDef("device_network_glance", "Device & Network", "Live RAM, storage, network type & speed monitor", "System", 168, 6, 4),
        DefaultWidgetDef("world_clock", "Dual World Clock", "Display live time for up to 2 selectable countries", "Smart", 168, 3, 4),
        DefaultWidgetDef("screen_time_glance", "Screen Time & Focus", "Today's active screen hours, unlocks & phone-free pace", "Wellbeing", 168, 6, 4),
        DefaultWidgetDef("upcoming_countdown", "Milestone Countdown", "Pick any calendar date & count down days left", "Smart", 168, 3, 4),
        DefaultWidgetDef("smart_breathing", "Mindful Breathing Pacer", "Interactive 4-4 calm breathing guide", "Mindful", 168, 3, 4),
        DefaultWidgetDef("smart_quick_apps", "Quick Apps Dock", "Instant launch bar for your pinned apps", "Smart", 80, 6, 2)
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
        val usesScrollWrapper = widgetId in setOf("bs_calendar", "solar_day_progress", "screen_time_glance")
        val contentModifier = if (usesScrollWrapper) {
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxSize()
        }
        Box(modifier = contentModifier) {
            when (widgetId) {
                "bs_calendar" -> BikramSambatCalendarWidgetContent(context)
                "solar_day_progress" -> SolarDayYearChronometerContent()
                "battery_health" -> BatteryHealthWidgetContent(context)
                "inline_calculator" -> QuickCalculatorWidgetContent(context)
                "live_compass" -> LiveCompassWidgetContent(context)
                "spirit_level" -> SpiritLevelWidgetContent(context)
                "decibel_meter" -> DecibelMeterWidgetContent(context)
                "barometer_pressure" -> BarometerPressureWidgetContent(context)
                "device_network_glance" -> DeviceNetworkGlanceWidgetContent(context)
                "world_clock" -> WorldClockWidgetContent(context)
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
                        Text("Year: $bsYearDraft BS", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { bsYearDraft = (bsYearDraft - 1).coerceIn(2000, 2099) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minWidth = 44.dp)) { Text("-", maxLines = 1, softWrap = false) }
                            FilledTonalButton(onClick = { bsYearDraft = (bsYearDraft + 1).coerceIn(2000, 2099) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minWidth = 44.dp)) { Text("+", maxLines = 1, softWrap = false) }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Month: ${BikramSambatCalendar.MONTH_NAMES[bsMonthDraft - 1]}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { bsMonthDraft = if (bsMonthDraft > 1) bsMonthDraft - 1 else 12 }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minWidth = 44.dp)) { Text("<", maxLines = 1, softWrap = false) }
                            FilledTonalButton(onClick = { bsMonthDraft = if (bsMonthDraft < 12) bsMonthDraft + 1 else 1 }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minWidth = 44.dp)) { Text(">", maxLines = 1, softWrap = false) }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Day: $clampedDay", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { bsDayDraft = if (clampedDay > 1) clampedDay - 1 else maxDayInDraft }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minWidth = 48.dp)) { Text("-1d", maxLines = 1, softWrap = false) }
                            FilledTonalButton(onClick = { bsDayDraft = if (clampedDay < maxDayInDraft) clampedDay + 1 else 1 }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minWidth = 48.dp)) { Text("+1d", maxLines = 1, softWrap = false) }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(String.format(Locale.US, "Time: %02d:00", hourDraft), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { hourDraft = (hourDraft + 23) % 24 }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minWidth = 48.dp)) { Text("-1h", maxLines = 1, softWrap = false) }
                            FilledTonalButton(onClick = { hourDraft = (hourDraft + 1) % 24 }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minWidth = 48.dp)) { Text("+1h", maxLines = 1, softWrap = false) }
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

    // Bikram Sambat month & year progress (item 5)
    val todayBs = remember(now) {
        BikramSambatCalendar.adToBs(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }
    val bsMonthDays = remember(todayBs.year, todayBs.month) {
        BikramSambatCalendar.daysInBsMonth(todayBs.year, todayBs.month).coerceAtLeast(1)
    }
    val bsMonthPct = (todayBs.day.toFloat() / bsMonthDays.toFloat()).coerceIn(0f, 1f)
    val bsDoy = remember(todayBs) { BikramSambatCalendar.dayOfYearBs(todayBs) }
    val bsYearDays = remember(todayBs.year) { BikramSambatCalendar.daysInBsYear(todayBs.year).coerceAtLeast(365) }
    val bsYearPct = (bsDoy.toFloat() / bsYearDays.toFloat()).coerceIn(0f, 1f)

    val phase = when (cal.get(Calendar.HOUR_OF_DAY)) {
        in 5..8 -> "Dawn Rhythm"
        in 9..11 -> "Peak Focus"
        in 12..16 -> "Afternoon Flow"
        in 17..20 -> "Golden Wind-Down"
        else -> "Rest & Night"
    }

    val bsDaysRemaining = (bsYearDays - bsDoy).coerceAtLeast(0)
    val currentHour = cal.get(Calendar.HOUR_OF_DAY)
    val accent = MaterialTheme.colorScheme.primary
    val remainingCellColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val todayOutlineColor = MaterialTheme.colorScheme.onSurface

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                phase,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${remainMins / 60}h ${remainMins % 60}m left today",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }
        }

        // Launch-inspired 53x7 BS Year Dot-Matrix Grid
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
        ) {
            val cols = 53
            val rows = 7
            val spacing = 2.dp.toPx()
            val cellW = ((size.width - (cols - 1) * spacing) / cols).coerceAtLeast(1f)
            val cellH = ((size.height - (rows - 1) * spacing) / rows).coerceAtLeast(1f)
            val cellSize = minOf(cellW, cellH)
            val totalGridW = cols * cellSize + (cols - 1) * spacing
            val startX = ((size.width - totalGridW) / 2f).coerceAtLeast(0f)
            val radius = CornerRadius(2.dp.toPx(), 2.dp.toPx())

            for (day in 1..bsYearDays) {
                val week = (day - 1) / 7
                val dow = (day - 1) % 7
                if (week >= cols) break
                val x = startX + week * (cellSize + spacing)
                val y = dow * (cellSize + spacing)
                drawRoundRect(
                    color = if (day <= bsDoy) accent else remainingCellColor,
                    topLeft = Offset(x, y),
                    size = Size(cellSize, cellSize),
                    cornerRadius = radius
                )
                if (day == bsDoy) {
                    drawRoundRect(
                        color = todayOutlineColor,
                        topLeft = Offset(x - 1.dp.toPx(), y - 1.dp.toPx()),
                        size = Size(cellSize + 2.dp.toPx(), cellSize + 2.dp.toPx()),
                        cornerRadius = radius,
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }
            }
        }

        // Launch Countdown-style summary row for BS Year
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${todayBs.year} BS • $bsDoy/$bsYearDays (${(bsYearPct * 100).toInt()}%)",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${bsDaysRemaining}d remaining",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }

        // Compact bottom row for Today, Week & BS Month progress using dot grids
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChronoMiniStat(
                label = "Today",
                totalDots = 24,
                filledDots = currentHour + 1,
                currentDotIndex = currentHour,
                rows = 2,
                suffix = "${(dayPct * 100).toInt()}%",
                modifier = Modifier.weight(1f)
            )
            ChronoMiniStat(
                label = "Week",
                totalDots = 7,
                filledDots = dayOfWeek + 1,
                currentDotIndex = dayOfWeek,
                rows = 1,
                suffix = "${(weekPct * 100).toInt()}%",
                modifier = Modifier.weight(1f)
            )
            ChronoMiniStat(
                label = todayBs.shortMonthName,
                totalDots = bsMonthDays,
                filledDots = todayBs.day,
                currentDotIndex = todayBs.day - 1,
                rows = 2,
                suffix = "${todayBs.day}/$bsMonthDays",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ChronoMiniStat(
    label: String,
    totalDots: Int,
    filledDots: Int,
    currentDotIndex: Int,
    rows: Int,
    suffix: String,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val remainingCellColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val currentOutlineColor = MaterialTheme.colorScheme.onSurface
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            Text(suffix, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontFamily = FontFamily.Monospace), color = MaterialTheme.colorScheme.secondary, maxLines = 1)
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
        ) {
            val safeRows = rows.coerceAtLeast(1)
            val cols = ((totalDots + safeRows - 1) / safeRows).coerceAtLeast(1)
            val spacing = 2.dp.toPx()
            val cellW = ((size.width - (cols - 1) * spacing) / cols).coerceAtLeast(1f)
            val cellH = ((size.height - (safeRows - 1) * spacing) / safeRows).coerceAtLeast(1f)
            val cellSize = minOf(cellW, cellH, 6.dp.toPx())
            val totalGridH = safeRows * cellSize + (safeRows - 1) * spacing
            val startY = ((size.height - totalGridH) / 2f).coerceAtLeast(0f)
            val radius = CornerRadius(2.dp.toPx(), 2.dp.toPx())

            for (i in 0 until totalDots) {
                val r = i / cols
                val c = i % cols
                val x = c * (cellSize + spacing)
                val y = startY + r * (cellSize + spacing)
                drawRoundRect(
                    color = if (i < filledDots) accent else remainingCellColor,
                    topLeft = Offset(x, y),
                    size = Size(cellSize, cellSize),
                    cornerRadius = radius
                )
                if (i == currentDotIndex) {
                    drawRoundRect(
                        color = currentOutlineColor,
                        topLeft = Offset(x - 0.8.dp.toPx(), y - 0.8.dp.toPx()),
                        size = Size(cellSize + 1.6.dp.toPx(), cellSize + 1.6.dp.toPx()),
                        cornerRadius = radius,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun WorldClockWidgetContent(context: Context) {
    val prefs = remember(context) { context.getSharedPreferences("aether_widgets_prefs", Context.MODE_PRIVATE) }
    val countries = remember {
        listOf(
            "Nepal (Kathmandu)" to "Asia/Kathmandu",
            "United Kingdom (London)" to "Europe/London",
            "USA (New York)" to "America/New_York",
            "USA (Los Angeles)" to "America/Los_Angeles",
            "India (New Delhi)" to "Asia/Kolkata",
            "Japan (Tokyo)" to "Asia/Tokyo",
            "UAE (Dubai)" to "Asia/Dubai",
            "Australia (Sydney)" to "Australia/Sydney",
            "Germany (Berlin)" to "Europe/Berlin",
            "France (Paris)" to "Europe/Paris",
            "Singapore" to "Asia/Singapore",
            "South Korea (Seoul)" to "Asia/Seoul",
            "Canada (Toronto)" to "America/Toronto",
            "Qatar (Doha)" to "Asia/Qatar",
            "China (Beijing)" to "Asia/Shanghai",
            "Brazil (Sao Paulo)" to "America/Sao_Paulo"
        )
    }
    var tz1 by remember { mutableStateOf(prefs.getString("world_clock_tz_1", "Asia/Kathmandu") ?: "Asia/Kathmandu") }
    var tz2 by remember { mutableStateOf(prefs.getString("world_clock_tz_2", "Europe/London") ?: "Europe/London") }
    var dualEnabled by remember { mutableStateOf(prefs.getBoolean("world_clock_dual", true)) }
    var showCountryPicker by remember { mutableStateOf(false) }

    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(5000L)
        }
    }

    fun formatCountryClock(tzId: String): Triple<String, String, String> {
        val label = countries.find { it.second == tzId }?.first ?: tzId.substringAfterLast('/')
        val city = label.substringAfter('(').substringBefore(')').ifBlank { label }
        val tz = TimeZone.getTimeZone(tzId)
        val timeStr = SimpleDateFormat("h:mm a", Locale.getDefault()).apply { timeZone = tz }.format(now)
        val dayStr = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).apply { timeZone = tz }.format(now)
        return Triple(city, timeStr, dayStr)
    }

    val primary = formatCountryClock(tz1)
    val secondary = formatCountryClock(tz2)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable {
                LauncherHaptics.playTick(context)
                showCountryPicker = true
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Language, contentDescription = "Select Countries", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
        }

        Column(verticalArrangement = Arrangement.spacedBy(if (dualEnabled) 6.dp else 2.dp)) {
            Column {
                Text(
                    text = primary.second,
                    style = (if (dualEnabled) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall).copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "${primary.first} · ${primary.third}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (dualEnabled) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                Column {
                    Text(
                        text = secondary.second,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Text(
                        text = "${secondary.first} · ${secondary.third}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (showCountryPicker) {
        var editingSlot by remember { mutableIntStateOf(1) }
        Dialog(onDismissRequest = { showCountryPicker = false }) {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 6.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("World Clock Countries", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show 2nd Country", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = dualEnabled,
                            onCheckedChange = {
                                dualEnabled = it
                                prefs.edit().putBoolean("world_clock_dual", it).apply()
                                if (!it) editingSlot = 1
                            }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = editingSlot == 1,
                            onClick = { editingSlot = 1 },
                            label = { Text("Country 1: ${primary.first}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.weight(1f)
                        )
                        if (dualEnabled) {
                            FilterChip(
                                selected = editingSlot == 2,
                                onClick = { editingSlot = 2 },
                                label = { Text("Country 2: ${secondary.first}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        countries.forEach { (countryLabel, zoneId) ->
                            val isSelected = (editingSlot == 1 && tz1 == zoneId) || (editingSlot == 2 && tz2 == zoneId)
                            Surface(
                                onClick = {
                                    LauncherHaptics.playTick(context)
                                    if (editingSlot == 1) {
                                        tz1 = zoneId
                                        prefs.edit().putString("world_clock_tz_1", zoneId).apply()
                                    } else {
                                        tz2 = zoneId
                                        prefs.edit().putString("world_clock_tz_2", zoneId).apply()
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(countryLabel, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium))
                                    if (isSelected) Text("Selected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Button(onClick = { showCountryPicker = false }) { Text("Done") }
                    }
                }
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
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("${screenMins / 60}h ${screenMins % 60}m", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                Text("Screen time today", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${freeMins / 60}h ${freeMins % 60}m", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                Text("Phone-free today", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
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
    var targetName by remember { mutableStateOf(prefs.getString("countdown_title", "New Year 2084") ?: "New Year 2084") }
    val defaultTargetMs = remember {
        System.currentTimeMillis() + prefs.getInt("countdown_days", 14).coerceIn(1, 365).toLong() * 86_400_000L
    }
    var targetMillis by remember { mutableLongStateOf(prefs.getLong("countdown_target_ms", defaultTargetMs)) }
    var startMillis by remember {
        mutableLongStateOf(prefs.getLong("countdown_start_ms", targetMillis - 30L * 86_400_000L))
    }
    var showCalendarPicker by remember { mutableStateOf(false) }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    val targetBs = remember(targetMillis) {
        val c = Calendar.getInstance().apply { timeInMillis = targetMillis }
        BikramSambatCalendar.adToBs(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    val remainingMs = (targetMillis - nowMs).coerceAtLeast(0L)
    val totalDays = (remainingMs / 86_400_000L).toInt()
    val hoursLeft = ((remainingMs % 86_400_000L) / 3_600_000L).toInt()
    val minsLeft = ((remainingMs % 3_600_000L) / 60_000L).toInt()
    val totalSpanMs = (targetMillis - startMillis).coerceAtLeast(60_000L)
    val progress = (1f - (remainingMs.toFloat() / totalSpanMs.toFloat())).coerceIn(0f, 1f)

    val accent = MaterialTheme.colorScheme.primary
    val mutedDot = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val outlineColor = MaterialTheme.colorScheme.onSurface
    val bsFullDate = "${targetBs.shortMonthName} ${targetBs.day}, ${targetBs.year} BS"

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable {
                LauncherHaptics.playTick(context)
                showCalendarPicker = true
            }
    ) {
        val boxMaxWidth = maxWidth
        val boxMaxHeight = maxHeight
        when {
            // Case A — Short wide banner
            boxMaxHeight < 105.dp && boxMaxWidth >= 190.dp -> {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = targetName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = bsFullDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = when {
                                remainingMs == 0L -> "Today!"
                                totalDays == 0 -> "${hoursLeft}h ${minsLeft}m"
                                else -> "${totalDays}d ${hoursLeft}h"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            ),
                            color = accent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Case B — Compact / Tiny tile
            boxMaxWidth < 140.dp || boxMaxHeight < 115.dp -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when {
                            remainingMs == 0L -> "Today!"
                            totalDays == 0 -> "${hoursLeft}h"
                            else -> "${totalDays}d"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        ),
                        color = accent,
                        maxLines = 1,
                        softWrap = false
                    )
                    Column {
                        Text(
                            text = targetName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (boxMaxHeight >= 86.dp) {
                            Text(
                                text = "${targetBs.shortMonthName} ${targetBs.day}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Case C — Large / Wide card
            boxMaxWidth >= 240.dp && boxMaxHeight >= 115.dp -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                text = targetName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = bsFullDate,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Event,
                            contentDescription = "Pick Milestone",
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    if (remainingMs == 0L) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(accent.copy(alpha = 0.16f))
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Today!",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = accent
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CountdownUnitPill("DAYS", totalDays.toString(), Modifier.weight(1f))
                            CountdownUnitPill("HRS", hoursLeft.toString(), Modifier.weight(1f))
                            CountdownUnitPill("MIN", minsLeft.toString(), Modifier.weight(1f))
                        }
                    }

                    CountdownDotProgress(
                        dotCount = 20,
                        progress = progress,
                        accent = accent,
                        mutedDot = mutedDot,
                        outlineColor = outlineColor
                    )
                }
            }

            // Case D — Standard square / portrait card
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bsFullDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp)
                        )
                        Icon(
                            imageVector = Icons.Outlined.Event,
                            contentDescription = "Pick Milestone",
                            tint = accent,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = when {
                                remainingMs == 0L -> "Today!"
                                totalDays == 0 -> "${hoursLeft}h ${minsLeft}m"
                                else -> "${totalDays}d ${hoursLeft}h"
                            },
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = targetName,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = if (boxMaxHeight >= 175.dp) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    CountdownDotProgress(
                        dotCount = 12,
                        progress = progress,
                        accent = accent,
                        mutedDot = mutedDot,
                        outlineColor = outlineColor
                    )
                }
            }
        }
    }

    if (showCalendarPicker) {
        val todayBs = remember { BikramSambatCalendar.todayBs() }
        var draftTitle by remember { mutableStateOf(targetName) }
        var viewYear by remember { mutableIntStateOf(targetBs.year.coerceIn(todayBs.year, 2099)) }
        var viewMonth by remember { mutableIntStateOf(targetBs.month) }
        var pickedBs by remember { mutableStateOf(targetBs) }
        val daysInViewMonth = BikramSambatCalendar.daysInBsMonth(viewYear, viewMonth)
        val startDow = BikramSambatCalendar.firstDayOfWeekForBsMonth(viewYear, viewMonth)
        val (adY, adM, adD) = BikramSambatCalendar.bsToAd(pickedBs.year, pickedBs.month, pickedBs.day)

        Dialog(onDismissRequest = { showCalendarPicker = false }) {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 6.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Set Milestone Event", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it },
                        label = { Text("Milestone name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            if (viewMonth > 1) viewMonth-- else if (viewYear > 2000) { viewYear--; viewMonth = 12 }
                        }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Prev")
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "${BikramSambatCalendar.MONTH_NAMES[viewMonth - 1]} $viewYear BS",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                String.format(Locale.US, "Selected: %s • %04d-%02d-%02d AD", pickedBs.toString(), adY, adM, adD),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = {
                            if (viewMonth < 12) viewMonth++ else if (viewYear < 2099) { viewYear++; viewMonth = 1 }
                        }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next")
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                            Text(d, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp), color = MaterialTheme.colorScheme.secondary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        }
                    }
                    val totalCells = startDow + daysInViewMonth
                    val weekRows = (totalCells + 6) / 7
                    for (week in 0 until weekRows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (dow in 0..6) {
                                val cellIdx = week * 7 + dow
                                val dayNum = cellIdx - startDow + 1
                                if (dayNum in 1..daysInViewMonth) {
                                    val isSel = pickedBs.year == viewYear && pickedBs.month == viewMonth && pickedBs.day == dayNum
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent)
                                            .clickable {
                                                LauncherHaptics.playTick(context)
                                                pickedBs = BsDate(viewYear, viewMonth, dayNum)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = dayNum.toString(),
                                            fontSize = 11.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f).height(30.dp))
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showCalendarPicker = false }) { Text("Cancel") }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = {
                            val newMs = BikramSambatCalendar.bsToLocalEpochMillis(pickedBs, 0, 0)
                            val savedAtMs = System.currentTimeMillis()
                            val cleanName = draftTitle.trim().ifBlank { "Milestone" }
                            targetName = cleanName
                            targetMillis = newMs
                            startMillis = savedAtMs
                            prefs.edit()
                                .putString("countdown_title", cleanName)
                                .putLong("countdown_target_ms", newMs)
                                .putLong("countdown_start_ms", savedAtMs)
                                .apply()
                            showCalendarPicker = false
                        }) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountdownUnitPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1
        )
    }
}

@Composable
private fun CountdownDotProgress(
    dotCount: Int,
    progress: Float,
    accent: Color,
    mutedDot: Color,
    outlineColor: Color
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
    ) {
        val spacing = 3.dp.toPx()
        val dotW = ((size.width - (dotCount - 1) * spacing) / dotCount).coerceAtLeast(1f)
        val dotSize = minOf(dotW, size.height)
        val totalW = dotCount * dotSize + (dotCount - 1) * spacing
        val startX = ((size.width - totalW) / 2f).coerceAtLeast(0f)
        val startY = ((size.height - dotSize) / 2f).coerceAtLeast(0f)
        val filled = (progress * dotCount).toInt().coerceIn(0, dotCount)
        val currentIdx = if (filled > 0) (filled - 1).coerceAtMost(dotCount - 1) else 0
        val radius = CornerRadius(dotSize / 2f, dotSize / 2f)

        for (i in 0 until dotCount) {
            val x = startX + i * (dotSize + spacing)
            drawRoundRect(
                color = if (i < filled) accent else mutedDot,
                topLeft = Offset(x, startY),
                size = Size(dotSize, dotSize),
                cornerRadius = radius
            )
            if (i == currentIdx && filled > 0) {
                drawRoundRect(
                    color = outlineColor,
                    topLeft = Offset(x - 0.8.dp.toPx(), startY - 0.8.dp.toPx()),
                    size = Size(dotSize + 1.6.dp.toPx(), dotSize + 1.6.dp.toPx()),
                    cornerRadius = radius,
                    style = Stroke(width = 1.2.dp.toPx())
                )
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
        verticalArrangement = Arrangement.Center
    ) {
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
