package com.freelauncher.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.ui.util.RootPowerToolkit
import com.freelauncher.app.ui.util.SystemTelemetrySnapshot
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun SystemTelemetryGlassWidget(
    frostIntensity: Float,
    selectedMetrics: List<String> = listOf("power", "temp", "ram", "net"),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf(SystemTelemetrySnapshot()) }

    LaunchedEffect(Unit) {
        while (true) {
            snapshot = RootPowerToolkit.readTelemetry(context)
            delay(2500L)
        }
    }

    val metricsToShow = selectedMetrics.ifEmpty { listOf("power", "temp", "ram", "net") }

    // Top-left vertically stacked compact telemetry pills
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = Alignment.Start
    ) {
        metricsToShow.forEach { key ->
            val (label, value) = when (key) {
                "power" -> (if (snapshot.isCharging) "CHG" else "PWR") to String.format(Locale.US, "%.1fW", snapshot.batteryWatts)
                "temp" -> "TMP" to String.format(Locale.US, "%.1f°C", snapshot.batteryTempC)
                "battery" -> "BAT" to "${snapshot.batteryPercent}%"
                "ram" -> "RAM" to String.format(Locale.US, "%.1f/%.0fG", snapshot.ramUsedGb, snapshot.ramTotalGb)
                "net" -> "NET" to "↓${formatNetSpeed(snapshot.downloadKbps)} ↑${formatNetSpeed(snapshot.uploadKbps)}"
                "storage" -> "ROM" to String.format(Locale.US, "%.0f/%.0fG", snapshot.storageUsedGb, snapshot.storageTotalGb)
                "cpu" -> "CPU" to if (snapshot.cpuFreqMhz > 0) "${snapshot.cpuFreqMhz}MHz" else "Active"
                "uptime" -> "UP" to snapshot.uptimeFormatted
                else -> return@forEach
            }
            TelemetryVerticalPill(label = label, value = value, frostIntensity = frostIntensity)
        }
    }
}

@Composable
private fun TelemetryVerticalPill(label: String, value: String, frostIntensity: Float) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0E1422).copy(alpha = (0.36f + 0.24f * frostIntensity).coerceIn(0.28f, 0.68f)),
        border = androidx.compose.foundation.BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = Color.White
            )
        }
    }
}

private fun formatNetSpeed(kbps: Float): String {
    return if (kbps >= 1024f) {
        String.format(Locale.US, "%.1f MB/s", kbps / 1024f)
    } else {
        String.format(Locale.US, "%.0f KB/s", kbps)
    }
}
