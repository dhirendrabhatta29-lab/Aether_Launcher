package com.freelauncher.app.ui.components

import android.Manifest
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.freelauncher.app.ui.util.LauncherHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private data class BatteryTelemetry(
    val pct: Int = 0,
    val statusLabel: String = "Discharging",
    val isCharging: Boolean = false,
    val tempC: Float = 0f,
    val voltageMv: Int = 0,
    val healthLabel: String = "Good",
    val currentMa: Int = 0
)

private fun readBatteryTelemetry(context: Context): BatteryTelemetry {
    val intent = try {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    } catch (_: Throwable) {
        null
    }
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else 0
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val statusLabel = when (status) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
        BatteryManager.BATTERY_STATUS_FULL -> "Full"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Idle"
        else -> "Discharging"
    }
    val tempRaw = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    val tempC = tempRaw / 10f
    val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    val healthCode = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
    val healthLabel = when (healthCode) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Warm"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Weak"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "High V"
        BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
        else -> "Good"
    }
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val currentUa = try {
        bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
    } catch (_: Throwable) {
        0
    }
    // OEM devices differ in microampere vs milliampere reporting
    val currentMa = if (kotlin.math.abs(currentUa) > 10_000) currentUa / 1000 else currentUa
    return BatteryTelemetry(
        pct = pct,
        statusLabel = statusLabel,
        isCharging = isCharging,
        tempC = tempC,
        voltageMv = voltageMv,
        healthLabel = healthLabel,
        currentMa = currentMa
    )
}

@Composable
fun BatteryHealthWidgetContent(context: Context) {
    var telemetry by remember { mutableStateOf(readBatteryTelemetry(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            telemetry = readBatteryTelemetry(context)
            delay(5_000L)
        }
    }

    val accent = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val watts = kotlin.math.abs(telemetry.currentMa) * (telemetry.voltageMv / 1000f) / 1000f

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(98.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 8.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = if (telemetry.isCharging) Color(0xFF4ADE80) else accent,
                    startAngle = -90f,
                    sweepAngle = 360f * (telemetry.pct / 100f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${telemetry.pct}%",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = String.format(Locale.US, "%.1fW", watts),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (telemetry.isCharging) Color(0xFF4ADE80) else accent,
                    maxLines = 1
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BatteryStatRow("STATUS", telemetry.statusLabel)
            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
            BatteryStatRow("TEMP", String.format(Locale.US, "%.1f°C", telemetry.tempC))
            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
            BatteryStatRow("HEALTH", telemetry.healthLabel)
            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
            BatteryStatRow("VOLTAGE", String.format(Locale.US, "%.2fV", telemetry.voltageMv / 1000f))
        }
    }
}

@Composable
private fun BatteryStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.7.sp, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun TelemetryPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f))
            .border(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
            .padding(horizontal = 9.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun QuickCalculatorWidgetContent(context: Context) {
    var display by remember { mutableStateOf("0") }
    var operand1 by remember { mutableStateOf<BigDecimal?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var resetOnNextDigit by remember { mutableStateOf(false) }

    fun formatDecimal(v: BigDecimal): String {
        val stripped = v.stripTrailingZeros()
        val s = stripped.toPlainString()
        return if (s == "-0") "0" else s
    }

    fun evaluate(op1: BigDecimal, op2: BigDecimal, op: String): BigDecimal? {
        return when (op) {
            "+" -> op1.add(op2)
            "-" -> op1.subtract(op2)
            "×" -> op1.multiply(op2)
            "÷" -> if (op2.compareTo(BigDecimal.ZERO) == 0) null else op1.divide(op2, 6, RoundingMode.HALF_UP)
            else -> op2
        }
    }

    fun onKey(key: String) {
        LauncherHaptics.playTick(context)
        when (key) {
            "AC" -> {
                display = "0"
                operand1 = null
                pendingOp = null
                resetOnNextDigit = false
            }
            "⌫" -> {
                if (resetOnNextDigit) {
                    display = "0"
                    resetOnNextDigit = false
                } else {
                    display = if (display.length <= 1 || display == "Error") "0" else display.dropLast(1)
                }
            }
            "%" -> {
                val curr = display.toBigDecimalOrNull() ?: return
                display = formatDecimal(curr.divide(BigDecimal(100), 6, RoundingMode.HALF_UP))
                resetOnNextDigit = true
            }
            "+", "-", "×", "÷" -> {
                val curr = display.toBigDecimalOrNull() ?: return
                val prev = operand1
                val op = pendingOp
                if (prev != null && op != null && !resetOnNextDigit) {
                    val res = evaluate(prev, curr, op)
                    if (res == null) {
                        display = "Error"
                        operand1 = null
                        pendingOp = null
                        resetOnNextDigit = true
                        return
                    }
                    operand1 = res
                    display = formatDecimal(res)
                } else {
                    operand1 = curr
                }
                pendingOp = key
                resetOnNextDigit = true
            }
            "=" -> {
                val prev = operand1
                val op = pendingOp
                val curr = display.toBigDecimalOrNull()
                if (prev != null && op != null && curr != null) {
                    val res = evaluate(prev, curr, op)
                    display = if (res == null) "Error" else formatDecimal(res)
                    operand1 = null
                    pendingOp = null
                    resetOnNextDigit = true
                }
            }
            "." -> {
                if (resetOnNextDigit || display == "Error") {
                    display = "0."
                    resetOnNextDigit = false
                } else if (!display.contains(".")) {
                    display += "."
                }
            }
            else -> {
                if (resetOnNextDigit || display == "0" || display == "Error") {
                    display = key
                    resetOnNextDigit = false
                } else if (display.length < 14) {
                    display += key
                }
            }
        }
    }

    val rows = remember {
        listOf(
            listOf("AC", "⌫", "%", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "+"),
            listOf("0", ".", "=")
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                .clickable {
                    LauncherHaptics.playClick(context)
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cb?.setPrimaryClip(ClipData.newPlainText("Calculator Result", display))
                    Toast.makeText(context, "Copied $display", Toast.LENGTH_SHORT).show()
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = pendingOp?.let { op -> "${operand1?.let(::formatDecimal) ?: ""} $op" } ?: "",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1
            )
            Text(
                text = display,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        rows.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { key ->
                    val isOp = key in setOf("÷", "×", "-", "+", "=")
                    val isMeta = key in setOf("AC", "⌫", "%")
                    val weight = if (key == "0") 2f else 1f
                    Surface(
                        onClick = { onKey(key) },
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isOp -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                            isMeta -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.56f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f)
                        },
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxHeight()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isOp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveCompassWidgetContent(context: Context) {
    var active by remember { mutableStateOf(true) }
    var azimuthDeg by remember { mutableFloatStateOf(0f) }

    DisposableEffect(active) {
        if (!active) {
            return@DisposableEffect onDispose {}
        }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sm == null) return@DisposableEffect onDispose {}
        val rotSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val rotMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var lastEmitNs = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
                val now = event.timestamp
                if (now - lastEmitNs < 55_000_000L) return
                lastEmitNs = now
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                SensorManager.getOrientation(rotMatrix, orientation)
                val deg = ((Math.toDegrees(orientation[0].toDouble()).toFloat()) + 360f) % 360f
                azimuthDeg = deg
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (rotSensor != null) {
            sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            sm.unregisterListener(listener)
        }
    }

    val smoothAzimuth by animateFloatAsState(
        targetValue = azimuthDeg,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "compass_azimuth"
    )
    val cardinal = remember(smoothAzimuth) {
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        dirs[((smoothAzimuth + 22.5f) / 45f).toInt() % 8]
    }
    val accent = MaterialTheme.colorScheme.primary
    val ringColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable {
                LauncherHaptics.playTick(context)
                active = !active
            }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (active) "LIVE" else "PAUSED",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                color = if (active) accent else MaterialTheme.colorScheme.secondary
            )
        }

        Box(modifier = Modifier.size(86.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f - 4.dp.toPx()
                val c = center
                drawCircle(color = ringColor, radius = r, center = c, style = Stroke(width = 2.dp.toPx()))
                for (i in 0 until 12) {
                    val rad = Math.toRadians((i * 30).toDouble())
                    val inner = r - if (i % 3 == 0) 7.dp.toPx() else 4.dp.toPx()
                    drawLine(
                        color = if (i == 0) accent else ringColor,
                        start = Offset(c.x + (inner * sin(rad)).toFloat(), c.y - (inner * cos(rad)).toFloat()),
                        end = Offset(c.x + (r * sin(rad)).toFloat(), c.y - (r * cos(rad)).toFloat()),
                        strokeWidth = if (i % 3 == 0) 2.2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                rotate(-smoothAzimuth, pivot = c) {
                    drawLine(
                        color = accent,
                        start = c,
                        end = Offset(c.x, c.y - r + 10.dp.toPx()),
                        strokeWidth = 3.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = accent, radius = 4.dp.toPx(), center = c)
                }
            }
            Text(
                text = cardinal,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)
            )
        }

        Text(
            text = "${smoothAzimuth.roundToInt()}° $cardinal",
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private data class DeviceNetSnapshot(
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    val storageUsedGb: Float = 0f,
    val storageTotalGb: Float = 0f,
    val netLabel: String = "Offline",
    val downKbps: Long = 0L,
    val upKbps: Long = 0L
)

private fun readDeviceNetSnapshot(
    context: Context,
    prevRxBytes: Long,
    prevTxBytes: Long,
    elapsedSec: Float
): Triple<DeviceNetSnapshot, Long, Long> {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)
    val totalGb = memInfo.totalMem / 1_073_741_824f
    val usedGb = (memInfo.totalMem - memInfo.availMem).coerceAtLeast(0L) / 1_073_741_824f

    val stat = StatFs(Environment.getDataDirectory().path)
    val sTotalGb = (stat.blockCountLong * stat.blockSizeLong) / 1_073_741_824f
    val sFreeGb = (stat.availableBlocksLong * stat.blockSizeLong) / 1_073_741_824f
    val sUsedGb = (sTotalGb - sFreeGb).coerceAtLeast(0f)

    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
    val netLabel = when {
        caps == null -> "Offline"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        else -> "Connected"
    }

    val rx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
    val tx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
    val dt = elapsedSec.coerceAtLeast(0.5f)
    val downKbps = if (prevRxBytes > 0L && rx >= prevRxBytes) ((rx - prevRxBytes) / 1024f / dt).roundToInt().toLong() else 0L
    val upKbps = if (prevTxBytes > 0L && tx >= prevTxBytes) ((tx - prevTxBytes) / 1024f / dt).roundToInt().toLong() else 0L

    return Triple(
        DeviceNetSnapshot(usedGb, totalGb, sUsedGb, sTotalGb, netLabel, downKbps, upKbps),
        rx,
        tx
    )
}

@Composable
fun DeviceNetworkGlanceWidgetContent(context: Context) {
    var snap by remember { mutableStateOf(DeviceNetSnapshot()) }
    LaunchedEffect(Unit) {
        var lastRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        var lastTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
        val initial = readDeviceNetSnapshot(context, lastRx, lastTx, 2f)
        snap = initial.first
        while (true) {
            delay(2_000L)
            val next = readDeviceNetSnapshot(context, lastRx, lastTx, 2f)
            snap = next.first
            lastRx = next.second
            lastTx = next.third
        }
    }

    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = snap.netLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TelemetryPill(
                label = "RAM",
                value = String.format(Locale.US, "%.1f / %.0fG", snap.ramUsedGb, snap.ramTotalGb),
                modifier = Modifier.weight(1f)
            )
            TelemetryPill(
                label = "STORAGE",
                value = String.format(Locale.US, "%.0f / %.0fG", snap.storageUsedGb, snap.storageTotalGb),
                modifier = Modifier.weight(1f)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TelemetryPill(
                label = "DOWN",
                value = "${snap.downKbps} KB/s",
                modifier = Modifier.weight(1f)
            )
            TelemetryPill(
                label = "UP",
                value = "${snap.upKbps} KB/s",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun SpiritLevelWidgetContent(context: Context) {
    var active by remember { mutableStateOf(true) }
    var rollDeg by remember { mutableFloatStateOf(0f) }
    var pitchDeg by remember { mutableFloatStateOf(0f) }
    var wasLevel by remember { mutableStateOf(false) }

    DisposableEffect(active) {
        if (!active) return@DisposableEffect onDispose {}
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            ?: return@DisposableEffect onDispose {}
        val rotSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val rotMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var lastEmitNs = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val now = event.timestamp
                if (now - lastEmitNs < 50_000_000L) return
                lastEmitNs = now
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        SensorManager.getOrientation(rotMatrix, orientation)
                        pitchDeg = Math.toDegrees(orientation[1].toDouble()).toFloat().coerceIn(-90f, 90f)
                        rollDeg = Math.toDegrees(orientation[2].toDouble()).toFloat().coerceIn(-90f, 90f)
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        val ax = event.values[0]
                        val ay = event.values[1]
                        val az = event.values[2]
                        rollDeg = Math.toDegrees(atan2(-ax.toDouble(), sqrt((ay * ay + az * az).toDouble()))).toFloat()
                        pitchDeg = Math.toDegrees(atan2(ay.toDouble(), sqrt((ax * ax + az * az).toDouble()))).toFloat()
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        val targetSensor = rotSensor ?: accelSensor
        if (targetSensor != null) {
            sm.registerListener(listener, targetSensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            sm.unregisterListener(listener)
        }
    }

    val smoothRoll by animateFloatAsState(
        targetValue = rollDeg,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 280f),
        label = "level_roll"
    )
    val smoothPitch by animateFloatAsState(
        targetValue = pitchDeg,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 280f),
        label = "level_pitch"
    )
    val isLevel = abs(smoothRoll) <= 1.2f && abs(smoothPitch) <= 1.2f

    LaunchedEffect(isLevel) {
        if (isLevel && !wasLevel && active) {
            LauncherHaptics.playTick(context)
        }
        wasLevel = isLevel
    }

    val accent = MaterialTheme.colorScheme.primary
    val ringColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable {
                LauncherHaptics.playTick(context)
                active = !active
            }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (active) "LIVE" else "PAUSED",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                color = if (active) accent else MaterialTheme.colorScheme.secondary
            )
        }

        Box(modifier = Modifier.size(92.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val outerR = size.minDimension / 2f - 3.dp.toPx()
                val c = center
                drawCircle(color = ringColor, radius = outerR, center = c, style = Stroke(width = 2.dp.toPx()))
                drawCircle(
                    color = if (isLevel) accent else ringColor,
                    radius = 13.dp.toPx(),
                    center = c,
                    style = Stroke(width = 1.6.dp.toPx())
                )
                drawLine(
                    color = ringColor,
                    start = Offset(c.x - outerR, c.y),
                    end = Offset(c.x + outerR, c.y),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = ringColor,
                    start = Offset(c.x, c.y - outerR),
                    end = Offset(c.x, c.y + outerR),
                    strokeWidth = 1.dp.toPx()
                )
                val maxTravel = outerR - 10.dp.toPx()
                val normX = (smoothRoll / 45f).coerceIn(-1f, 1f)
                val normY = (smoothPitch / 45f).coerceIn(-1f, 1f)
                val bubbleCenter = Offset(c.x + normX * maxTravel, c.y + normY * maxTravel)
                drawCircle(
                    color = if (isLevel) accent else accent.copy(alpha = 0.8f),
                    radius = 9.dp.toPx(),
                    center = bubbleCenter
                )
            }
        }

        Text(
            text = if (isLevel) "LEVEL • 0°" else "R ${smoothRoll.roundToInt()}°  P ${smoothPitch.roundToInt()}°",
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            ),
            color = if (isLevel) accent else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun DecibelMeterWidgetContent(context: Context) {
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var active by remember { mutableStateOf(false) }
    var currentDb by remember { mutableDoubleStateOf(0.0) }
    var peakDb by remember { mutableDoubleStateOf(0.0) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            active = true
        } else {
            Toast.makeText(context, "Microphone permission required for Decibel Meter", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(active, hasMicPermission) {
        if (!active || !hasMicPermission) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val sampleRate = 44100
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return@withContext
            val bufSize = minBuf * 2
            var recorder: AudioRecord? = null
            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufSize
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) return@withContext
                val buffer = ShortArray(bufSize)
                recorder.startRecording()
                while (isActive) {
                    val read = recorder.read(buffer, 0, bufSize)
                    if (read > 0) {
                        var sum = 0.0
                        for (i in 0 until read) {
                            sum += buffer[i].toDouble() * buffer[i].toDouble()
                        }
                        val rms = sqrt(sum / read)
                        val db = if (rms > 0) (20.0 * log10(rms / 32767.0) + 96.0).coerceIn(0.0, 120.0) else 0.0
                        withContext(Dispatchers.Main) {
                            currentDb = db
                            if (db > peakDb) peakDb = db
                        }
                    }
                    delay(120L)
                }
            } catch (_: SecurityException) {
                withContext(Dispatchers.Main) {
                    hasMicPermission = false
                    active = false
                }
            } catch (_: Throwable) {
                withContext(Dispatchers.Main) { active = false }
            } finally {
                try {
                    recorder?.stop()
                } catch (_: Throwable) {
                }
                try {
                    recorder?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    val accent = MaterialTheme.colorScheme.primary
    val mutedDot = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val dbInt = currentDb.roundToInt()
    val levelLabel = when {
        !active -> "Tap to measure"
        dbInt < 40 -> "Quiet"
        dbInt < 65 -> "Moderate"
        dbInt < 85 -> "Loud"
        else -> "Very Loud"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable {
                LauncherHaptics.playTick(context)
                if (!hasMicPermission) {
                    permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                } else {
                    active = !active
                    if (!active) currentDb = 0.0
                }
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (active) "LIVE" else "TAP",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                color = if (active) accent else MaterialTheme.colorScheme.secondary
            )
        }

        Column {
            Text(
                text = "$dbInt dB",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (peakDb > 0.0) "$levelLabel · Peak ${peakDb.roundToInt()} dB" else levelLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) accent else MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            val totalDots = 16
            val spacing = 3.dp.toPx()
            val dotW = ((size.width - (totalDots - 1) * spacing) / totalDots).coerceAtLeast(1f)
            val dotSize = minOf(dotW, size.height)
            val totalW = totalDots * dotSize + (totalDots - 1) * spacing
            val startX = ((size.width - totalW) / 2f).coerceAtLeast(0f)
            val startY = ((size.height - dotSize) / 2f).coerceAtLeast(0f)
            val filledCount = ((currentDb / 110.0) * totalDots).roundToInt().coerceIn(0, totalDots)
            val radius = CornerRadius(dotSize / 2f, dotSize / 2f)

            for (i in 0 until totalDots) {
                drawRoundRect(
                    color = if (i < filledCount) accent else mutedDot,
                    topLeft = Offset(startX + i * (dotSize + spacing), startY),
                    size = Size(dotSize, dotSize),
                    cornerRadius = radius
                )
            }
        }
    }
}

@Composable
fun BarometerPressureWidgetContent(context: Context) {
    val prefs = remember(context) { context.getSharedPreferences("aether_altimeter_prefs", Context.MODE_PRIVATE) }
    val sm = remember(context) { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
    val hasSensor = remember(sm) { sm?.getDefaultSensor(Sensor.TYPE_PRESSURE) != null }
    var pressureHpa by remember { mutableFloatStateOf(0f) }
    var initialPressureHpa by remember { mutableFloatStateOf(0f) }
    var seaLevelQnhHpa by remember { mutableFloatStateOf(prefs.getFloat("qnh_hpa", 1013.25f).coerceIn(950f, 1060f)) }
    var showCalibrateDialog by remember { mutableStateOf(false) }

    // Auto-calibrate QNH once from GPS altitude if location permission is granted & QNH wasn't manually locked
    LaunchedEffect(pressureHpa) {
        if (pressureHpa > 0f && !prefs.getBoolean("qnh_manual", false)) {
            val hasLoc = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
                androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (hasLoc) {
                try {
                    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
                    val loc = lm?.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
                        ?: lm?.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
                    if (loc != null && loc.hasAltitude() && loc.altitude > 1.0 && loc.altitude < 9000.0) {
                        val computedQnh = (pressureHpa / (1.0 - loc.altitude / 44330.0).pow(5.255)).toFloat().coerceIn(950f, 1060f)
                        seaLevelQnhHpa = computedQnh
                        prefs.edit().putFloat("qnh_hpa", computedQnh).apply()
                    }
                } catch (_: Throwable) {}
            }
        }
    }

    DisposableEffect(sm, hasSensor) {
        if (sm == null || !hasSensor) return@DisposableEffect onDispose {}
        val sensor = sm.getDefaultSensor(Sensor.TYPE_PRESSURE) ?: return@DisposableEffect onDispose {}
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type != Sensor.TYPE_PRESSURE) return
                val value = event.values[0]
                if (initialPressureHpa <= 0f) initialPressureHpa = value
                if (abs(value - pressureHpa) > 0.05f || pressureHpa <= 0f) {
                    pressureHpa = value
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose {
            sm.unregisterListener(listener)
        }
    }

    val accent = MaterialTheme.colorScheme.primary
    val mutedDot = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val outlineColor = MaterialTheme.colorScheme.onSurface

    val altitudeM = if (pressureHpa > 0f) {
        (44330f * (1f - (pressureHpa / seaLevelQnhHpa).toDouble().pow(0.1903).toFloat())).roundToInt()
    } else 0

    val trend = when {
        pressureHpa <= 0f || initialPressureHpa <= 0f -> ""
        pressureHpa - initialPressureHpa > 0.5f -> "Rising"
        pressureHpa - initialPressureHpa < -0.5f -> "Falling"
        else -> "Stable"
    }
    val stateLabel = when {
        !hasSensor -> "No Sensor"
        pressureHpa <= 0f -> "Reading..."
        pressureHpa < 1000f -> "Low"
        pressureHpa > 1020f -> "High"
        else -> "Normal"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = hasSensor && pressureHpa > 0f) {
                LauncherHaptics.playTick(context)
                showCalibrateDialog = true
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = String.format(Locale.US, "QNH %.0f", seaLevelQnhHpa),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f)
            )
            Text(
                text = if (trend.isNotEmpty()) "$stateLabel · $trend" else stateLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                color = accent
            )
        }

        Column {
            Text(
                text = if (!hasSensor) "N/A" else if (pressureHpa > 0f) String.format(Locale.US, "%.1f hPa", pressureHpa) else "--.- hPa",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = if (!hasSensor) "No Barometer" else if (pressureHpa > 0f) "Barometric Ht ${altitudeM} m" else "Waiting for sensor",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            val totalDots = 16
            val spacing = 3.dp.toPx()
            val dotW = ((size.width - (totalDots - 1) * spacing) / totalDots).coerceAtLeast(1f)
            val dotSize = minOf(dotW, size.height)
            val totalW = totalDots * dotSize + (totalDots - 1) * spacing
            val startX = ((size.width - totalW) / 2f).coerceAtLeast(0f)
            val startY = ((size.height - dotSize) / 2f).coerceAtLeast(0f)
            val norm = if (pressureHpa > 0f) ((pressureHpa - 960f) / 90f).coerceIn(0f, 1f) else 0f
            val activeIdx = if (pressureHpa > 0f) (norm * (totalDots - 1)).roundToInt().coerceIn(0, totalDots - 1) else -1
            val radius = CornerRadius(dotSize / 2f, dotSize / 2f)

            for (i in 0 until totalDots) {
                val x = startX + i * (dotSize + spacing)
                drawRoundRect(
                    color = if (i <= activeIdx) accent else mutedDot,
                    topLeft = Offset(x, startY),
                    size = Size(dotSize, dotSize),
                    cornerRadius = radius
                )
                if (i == activeIdx) {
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

    if (showCalibrateDialog && pressureHpa > 0f) {
        var altDraft by remember { mutableStateOf(altitudeM.toString()) }
        androidx.compose.ui.window.Dialog(onDismissRequest = { showCalibrateDialog = false }) {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 6.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Calibrate Altimeter", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(
                        "Enter known altitude (e.g. from Galaxy Watch 7) to lock local sea-level pressure (QNH).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = altDraft,
                        onValueChange = { altDraft = it.filter { ch -> ch.isDigit() || ch == '-' } },
                        label = { Text("Known Altitude (meters)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        androidx.compose.material3.TextButton(onClick = {
                            seaLevelQnhHpa = 1013.25f
                            prefs.edit().putFloat("qnh_hpa", 1013.25f).putBoolean("qnh_manual", false).apply()
                            showCalibrateDialog = false
                        }) { Text("Reset QNH") }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            androidx.compose.material3.TextButton(onClick = { showCalibrateDialog = false }) { Text("Cancel") }
                            androidx.compose.material3.Button(onClick = {
                                val knownAlt = altDraft.toDoubleOrNull()
                                if (knownAlt != null && knownAlt in -500.0..9000.0) {
                                    val newQnh = (pressureHpa / (1.0 - knownAlt / 44330.0).pow(5.255)).toFloat().coerceIn(950f, 1060f)
                                    seaLevelQnhHpa = newQnh
                                    prefs.edit().putFloat("qnh_hpa", newQnh).putBoolean("qnh_manual", true).apply()
                                    showCalibrateDialog = false
                                }
                            }) { Text("Apply") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GpsAltimeterWidgetContent(context: Context) {
    val hasLoc = remember(context) {
        androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    var gpsAltitudeM by remember { mutableStateOf<Int?>(null) }
    var accuracyM by remember { mutableStateOf<Int?>(null) }
    var statusLabel by remember { mutableStateOf(if (hasLoc) "Acquiring GPS..." else "Location Permission Needed") }
    var refreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(hasLoc, refreshTick) {
        if (!hasLoc) return@DisposableEffect onDispose {}
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
            ?: return@DisposableEffect onDispose {}
        val cached = runCatching {
            lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(android.location.LocationManager.FUSED_PROVIDER)
        }.getOrNull()
        if (cached != null && cached.hasAltitude()) {
            gpsAltitudeM = cached.altitude.roundToInt()
            accuracyM = if (cached.hasAccuracy()) cached.accuracy.roundToInt() else null
            statusLabel = "GPS Lock"
        }
        val listener = object : android.location.LocationListener {
            override fun onLocationChanged(loc: android.location.Location) {
                if (loc.hasAltitude()) {
                    gpsAltitudeM = loc.altitude.roundToInt()
                    accuracyM = if (loc.hasAccuracy()) loc.accuracy.roundToInt() else null
                    statusLabel = "Live GPS"
                }
            }
        }
        runCatching {
            if (lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(android.location.LocationManager.GPS_PROVIDER, 15_000L, 5f, listener, android.os.Looper.getMainLooper())
            }
        }
        onDispose { runCatching { lm.removeUpdates(listener) } }
    }

    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable {
                LauncherHaptics.playTick(context)
                refreshTick++
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "GPS ALTIMETER",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                color = accent
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = MaterialTheme.colorScheme.secondary
            )
        }
        Column {
            Text(
                text = gpsAltitudeM?.let { "$it m" } ?: "-- m",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = accuracyM?.let { "Accuracy ±${it} m · Tap to refresh" } ?: "Tap to refresh GPS elevation",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
