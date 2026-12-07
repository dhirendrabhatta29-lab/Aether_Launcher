package com.freelauncher.app.ui.components

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.widget.Toast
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
import com.freelauncher.app.ui.util.LauncherHaptics
import kotlinx.coroutines.delay
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(96.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 9.dp.toPx()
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
                    color = accent,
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
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = telemetry.statusLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = accent,
                    maxLines = 1
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "BATTERY HEALTH",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                color = accent
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TelemetryPill(
                    label = "TEMP",
                    value = String.format(Locale.US, "%.1f°C", telemetry.tempC),
                    modifier = Modifier.weight(1f)
                )
                TelemetryPill(
                    label = "HEALTH",
                    value = telemetry.healthLabel,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TelemetryPill(
                    label = "VOLT",
                    value = String.format(Locale.US, "%.2fV", telemetry.voltageMv / 1000f),
                    modifier = Modifier.weight(1f)
                )
                TelemetryPill(
                    label = if (telemetry.isCharging) "CHARGE" else "DRAW",
                    value = String.format(Locale.US, "%.1fW", watts),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TelemetryPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.6.sp),
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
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
                text = pendingOp?.let { op -> "${operand1?.let(::formatDecimal) ?: ""} $op" } ?: "CALC • TAP COPY",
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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "COMPASS",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                color = accent
            )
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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DEVICE & NETWORK",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                color = accent
            )
            Text(
                text = snap.netLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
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
