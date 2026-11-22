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

    val fillBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = (0.12f + 0.08f * frostIntensity).coerceAtMost(0.24f)),
            Color(0xFF0E1422).copy(alpha = (0.28f + 0.34f * frostIntensity).coerceIn(0.22f, 0.72f))
        )
    )
    val rimBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.38f),
            Color.White.copy(alpha = 0.08f),
            MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
        )
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(1.dp, rimBrush),
        modifier = modifier
            .fillMaxWidth()
            .background(fillBrush, RoundedCornerShape(20.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TelemetryColumn(
                label = if (snapshot.isCharging) "CHARGE" else "POWER",
                value = String.format(Locale.US, "%.1fW", snapshot.batteryWatts),
                sub = String.format(Locale.US, "%.1f°C", snapshot.batteryTempC)
            )
            TelemetryColumn(
                label = "MEMORY",
                value = String.format(Locale.US, "%.1f GB", snapshot.ramUsedGb),
                sub = String.format(Locale.US, "of %.0f GB", snapshot.ramTotalGb)
            )
            TelemetryColumn(
                label = "NET",
                value = formatNetSpeed(snapshot.downloadKbps),
                sub = "↑ ${formatNetSpeed(snapshot.uploadKbps)}"
            )
        }
    }
}

@Composable
private fun TelemetryColumn(label: String, value: String, sub: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.sp),
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = Color.White.copy(alpha = 0.65f)
        )
    }
}

private fun formatNetSpeed(kbps: Float): String {
    return if (kbps >= 1024f) {
        String.format(Locale.US, "%.1f MB/s", kbps / 1024f)
    } else {
        String.format(Locale.US, "%.0f KB/s", kbps)
    }
}
