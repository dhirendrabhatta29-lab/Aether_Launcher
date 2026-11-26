package com.freelauncher.app.ui.components

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.util.RootPowerToolkit
import com.freelauncher.app.ui.util.SystemTelemetrySnapshot
import com.freelauncher.app.ui.viewmodel.LauncherUiState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DefaultWidgetDef(
    val id: String,
    val title: String,
    val subtitle: String,
    val styleTag: String,
    val defaultHeightDp: Int = 148
)

object DefaultWidgetsCatalog {
    val all: List<DefaultWidgetDef> = listOf(
        DefaultWidgetDef("dashboard", "Weather & Media Duo", "Atmosphere, battery & active media controls", "Aether", 148),
        DefaultWidgetDef("note", "Quick Mindful Note", "Capture thoughts & intentions directly", "Aether", 168),
        DefaultWidgetDef("nothing_clock", "Nothing Dot-Matrix Clock", "Iconic dot-matrix digital clock with live seconds", "Nothing", 132),
        DefaultWidgetDef("nothing_activity", "Nothing Focus Ring", "Daily phone-free progress ring & stats", "Nothing", 148),
        DefaultWidgetDef("nothing_toggles", "Nothing Quick Toggles", "Torch, Wi-Fi, Bluetooth & Sound pills", "Nothing", 120),
        DefaultWidgetDef("smart_battery", "Smart Battery & Power", "Live charge %, watts, temp & health bar", "Smart", 136),
        DefaultWidgetDef("smart_pomodoro", "Focus Pomodoro Timer", "Interactive 25:00 start / pause / reset timer", "Smart", 146),
        DefaultWidgetDef("smart_breathing", "Mindful Breathing Pacer", "Interactive 4-4-4 calm breathing circle", "Nothing", 152),
        DefaultWidgetDef("smart_calendar", "Smart Week Strip", "7-day dot calendar highlighting today", "Smart", 124),
        DefaultWidgetDef("smart_storage_ram", "System RAM & Storage", "Live memory & internal storage meters", "Smart", 140),
        DefaultWidgetDef("smart_day_progress", "Day Progress & Habit", "Elapsed day bar + tap-to-increment habit counter", "Nothing", 144),
        DefaultWidgetDef("smart_quick_apps", "Smart Top Apps Dock", "Instant launch bar for your pinned apps", "Smart", 128)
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
            .heightIn(min = heightDp.dp),
        cornerRadius = 26.dp,
        forceGlass = true
    ) {
        when (widgetId) {
            "nothing_clock" -> NothingDotClockContent()
            "nothing_activity" -> NothingFocusRingContent(state)
            "nothing_toggles" -> NothingQuickTogglesContent(context)
            "smart_battery" -> SmartBatteryContent(context)
            "smart_pomodoro" -> SmartPomodoroContent(context)
            "smart_breathing" -> SmartBreathingContent()
            "smart_calendar" -> SmartWeekStripContent()
            "smart_storage_ram" -> SmartStorageRamContent(context)
            "smart_day_progress" -> SmartDayProgressHabitContent(context)
            "smart_quick_apps" -> SmartQuickAppsContent(state, onLaunchApp)
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(widgetId, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun NothingDotClockContent() {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000L)
        }
    }
    val hhmm = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(now) }
    val secs = remember(now) { SimpleDateFormat("ss", Locale.getDefault()).format(now) }
    val dateStr = remember(now) { SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(now).uppercase(Locale.ROOT) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "NOTHING // TIME",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, letterSpacing = 2.sp, fontSize = 10.sp),
                color = MaterialTheme.colorScheme.primary
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE53935))
            )
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = hhmm,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = ":$secs",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Text(
            text = dateStr,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, letterSpacing = 1.5.sp),
            color = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
private fun NothingFocusRingContent(state: LauncherUiState) {
    val mins = state.timeAwayStats?.todayPhoneFreeMinutes ?: 0
    val progress = (mins / 480f).coerceIn(0.05f, 1f)
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "PHONE-FREE RING",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, letterSpacing = 1.6.sp),
                color = primary
            )
            Text(
                text = "${mins / 60}h ${mins % 60}m",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Goal: 8h mindful day",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(76.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(track, 0f, 360f, false, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round))
                drawArc(primary, -90f, 360f * progress, false, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round))
            }
            Text(
                text = "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun NothingQuickTogglesContent(context: Context) {
    var torchOn by remember { mutableStateOf(false) }

    fun openSettings(action: String) {
        try {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "QUICK TOGGLES",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, letterSpacing = 1.6.sp),
            color = MaterialTheme.colorScheme.primary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val tiles = listOf(
                Triple(Icons.Outlined.FlashlightOn, "Torch", torchOn),
                Triple(Icons.Outlined.Wifi, "Wi-Fi", false),
                Triple(Icons.Outlined.Bluetooth, "BT", false),
                Triple(Icons.Outlined.DoNotDisturbOn, "Sound", false)
            )
            tiles.forEachIndexed { idx, (icon, label, active) ->
                Surface(
                    onClick = {
                        LauncherHaptics.playClick(context)
                        when (idx) {
                            0 -> {
                                try {
                                    val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                                    val id = cm?.cameraIdList?.firstOrNull()
                                    if (id != null) {
                                        torchOn = !torchOn
                                        cm.setTorchMode(id, torchOn)
                                    }
                                } catch (_: Exception) {}
                            }
                            1 -> openSettings(Settings.ACTION_WIFI_SETTINGS)
                            2 -> openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
                            3 -> openSettings(Settings.ACTION_SOUND_SETTINGS)
                        }
                    },
                    shape = CircleShape,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(54.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = label,
                            fontSize = 9.sp,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartBatteryContent(context: Context) {
    var snap by remember { mutableStateOf(SystemTelemetrySnapshot()) }
    LaunchedEffect(Unit) {
        while (true) {
            snap = RootPowerToolkit.readTelemetry(context)
            delay(3000L)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("SMART BATTERY", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp), color = MaterialTheme.colorScheme.primary)
            Text(
                text = if (snap.isCharging) "⚡ CHARGING" else "DISCHARGING",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (snap.isCharging) Color(0xFF81C784) else MaterialTheme.colorScheme.secondary
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text("${snap.batteryPercent}%", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = String.format(Locale.US, "%.1fW • %.1f°C", snap.batteryWatts, snap.batteryTempC),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        LinearProgressIndicator(
            progress = { (snap.batteryPercent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun SmartPomodoroContent(context: Context) {
    var secondsLeft by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running && secondsLeft > 0) {
            delay(1000L)
            secondsLeft--
        }
        if (secondsLeft == 0) running = false
    }

    val mm = secondsLeft / 60
    val ss = secondsLeft % 60
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text("POMODORO FOCUS", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp), color = MaterialTheme.colorScheme.primary)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = String.format(Locale.US, "%02d:%02d", mm, ss),
                style = MaterialTheme.typography.displaySmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = {
                        LauncherHaptics.playClick(context)
                        running = !running
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(if (running) "Pause" else "Start")
                }
                OutlinedButton(
                    onClick = {
                        LauncherHaptics.playTick(context)
                        running = false
                        secondsLeft = 25 * 60
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("↺")
                }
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
    val phase = if (!active) "Tap to begin 4-4 calm breathing" else if (anim > 0.72f) "Exhale slowly..." else "Inhale deeply..."

    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable { active = !active }
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("BREATHING PACER", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp), color = MaterialTheme.colorScheme.primary)
            Text(phase, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
        }
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp)) {
            Box(
                modifier = Modifier
                    .size((62 * scale).dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            )
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun SmartWeekStripContent() {
    val cal = remember { Calendar.getInstance() }
    val todayDow = cal.get(Calendar.DAY_OF_WEEK)
    val days = remember {
        val list = mutableListOf<Pair<String, Int>>()
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_MONTH, -(todayDow - Calendar.SUNDAY))
        val fmt = SimpleDateFormat("EEEEE", Locale.getDefault())
        repeat(7) {
            list.add(fmt.format(c.time) to c.get(Calendar.DAY_OF_MONTH))
            c.add(Calendar.DAY_OF_MONTH, 1)
        }
        list
    }
    val todayDom = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date()).uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp),
            color = MaterialTheme.colorScheme.primary
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            days.forEach { (dow, dom) ->
                val isToday = dom == todayDom
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = dow,
                        fontSize = 10.sp,
                        color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = dom.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun SmartStorageRamContent(context: Context) {
    var snap by remember { mutableStateOf(SystemTelemetrySnapshot()) }
    LaunchedEffect(Unit) {
        while (true) {
            snap = RootPowerToolkit.readTelemetry(context)
            delay(3500L)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text("MEMORY & STORAGE", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp), color = MaterialTheme.colorScheme.primary)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("RAM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(String.format(Locale.US, "%.1f / %.0f GB", snap.ramUsedGb, snap.ramTotalGb), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            LinearProgressIndicator(
                progress = { (snap.ramUsedGb / snap.ramTotalGb.coerceAtLeast(1f)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Storage", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(String.format(Locale.US, "%.0f / %.0f GB", snap.storageUsedGb, snap.storageTotalGb), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            LinearProgressIndicator(
                progress = { (snap.storageUsedGb / snap.storageTotalGb.coerceAtLeast(1f)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
            )
        }
    }
}

@Composable
private fun SmartDayProgressHabitContent(context: Context) {
    val prefs = remember(context) { context.getSharedPreferences("aether_widgets_prefs", Context.MODE_PRIVATE) }
    var habitCount by remember { mutableIntStateOf(prefs.getInt("habit_counter", 0)) }
    val cal = Calendar.getInstance()
    val minsToday = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val dayPct = (minsToday / 1440f).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("DAY PROGRESS • ${(dayPct * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp), color = MaterialTheme.colorScheme.primary)
            Text(
                text = "Habit: $habitCount",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        LinearProgressIndicator(
            progress = { dayPct },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = {
                    LauncherHaptics.playTick(context)
                    habitCount++
                    prefs.edit().putInt("habit_counter", habitCount).apply()
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.weight(1f)
            ) { Text("+1 Habit") }
            OutlinedButton(
                onClick = {
                    LauncherHaptics.playTick(context)
                    habitCount = 0
                    prefs.edit().putInt("habit_counter", 0).apply()
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) { Text("Reset") }
        }
    }
}

@Composable
private fun SmartQuickAppsContent(
    state: LauncherUiState,
    onLaunchApp: (com.freelauncher.app.data.models.AppItem) -> Unit
) {
    val apps = remember(state.pinnedApps, state.installedApps) {
        state.pinnedApps.ifEmpty { state.installedApps.take(5) }.take(5)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text("SMART APP DOCK", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp), color = MaterialTheme.colorScheme.primary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            apps.forEach { app ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onLaunchApp(app) }
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = app.label.firstOrNull()?.uppercase() ?: "A",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = app.label.take(7),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
