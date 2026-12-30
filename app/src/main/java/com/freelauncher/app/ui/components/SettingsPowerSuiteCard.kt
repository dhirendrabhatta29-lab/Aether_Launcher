package com.freelauncher.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.LinkRouterActivity
import com.freelauncher.app.data.service.ArtOptimizer
import com.freelauncher.app.data.service.FreezeNowTileService
import com.freelauncher.app.data.service.RenderedIconCache
import com.freelauncher.app.ui.util.FrameDropMonitor
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.util.RootPowerToolkit
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun SettingsPowerSuiteCard(
    installedPackageNames: List<String>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val frameSample by FrameDropMonitor.sample.collectAsState()
    var autoOptimize by remember { mutableStateOf(FrameDropMonitor.autoOptimizeEnabled) }
    var cacheSnap by remember { mutableStateOf(RenderedIconCache.snapshot()) }

    var artMode by remember { mutableStateOf("speed-profile") }
    var artRunning by remember { mutableStateOf(false) }
    var artStatus by remember { mutableStateOf("Idle") }

    var queuedFreezeCount by remember { mutableIntStateOf(FreezeNowTileService.getCandidates(context).size) }
    var frozenCount by remember { mutableIntStateOf(0) }
    var preferredBrowser by remember { mutableStateOf(LinkRouterActivity.getPreferredBrowser(context)) }

    LaunchedEffect(Unit) {
        frozenCount = RootPowerToolkit.getDisabledPackages().size
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        OrionSection(title = "Frame Engine & Icon Cache") {
            OrionToggleRow(
                icon = Icons.Outlined.Speed,
                title = "Adaptive Frame Optimization",
                subtitle = if (frameSample.totalFrames > 0) {
                    String.format(
                        Locale.US,
                        "Mean %.1fms · P95 %.1fms · Late %d/%d",
                        frameSample.meanMs, frameSample.p95Ms, frameSample.lateCount, frameSample.totalFrames
                    )
                } else {
                    "Scroll drawer/widgets to capture 60-frame sample"
                },
                checked = autoOptimize,
                onCheckedChange = {
                    autoOptimize = it
                    FrameDropMonitor.autoOptimizeEnabled = it
                    RenderedIconCache.configureForDevice(context, autoOptimize = it)
                    cacheSnap = RenderedIconCache.snapshot()
                }
            )
            OrionRowSurface {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        OrionTonalIcon(icon = Icons.Outlined.Memory)
                        Column {
                            Text(
                                text = "Rendered Icon Cache",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.1f / %.1f MiB (%d items)",
                                    cacheSnap.usedBytes / (1024f * 1024f),
                                    cacheSnap.maxBytes / (1024f * 1024f),
                                    cacheSnap.itemCount
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OrionTonalButton(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            RenderedIconCache.clear()
                            cacheSnap = RenderedIconCache.snapshot()
                            Toast.makeText(context, "Icon cache cleared", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("Clear", fontSize = 12.sp)
                    }
                }
            }
        }

        OrionSection(title = "ART App Optimizer (Root)") {
            OrionRowSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OrionTonalIcon(icon = Icons.Outlined.RocketLaunch)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ART Profile Compiler",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(
                                text = artStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("speed-profile", "speed", "everything").forEach { mode ->
                            OrionChoicePill(
                                selected = artMode == mode,
                                label = mode,
                                onClick = { artMode = mode }
                            )
                        }
                    }
                    OrionButton(
                        enabled = !artRunning && installedPackageNames.isNotEmpty(),
                        onClick = {
                            LauncherHaptics.playClick(context)
                            artRunning = true
                            artStatus = "Auditing ${installedPackageNames.size} apps..."
                            scope.launch {
                                val (compiled, skipped) = ArtOptimizer.smartOptimizeBatch(
                                    packages = installedPackageNames.take(40),
                                    mode = artMode
                                ) { done, total, pkg ->
                                    artStatus = "[$done/$total] ${pkg.substringAfterLast('.')}"
                                }
                                artStatus = "Done: $compiled compiled, $skipped already optimal"
                                artRunning = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (artRunning) "Optimizing..." else "Smart Optimize Apps")
                    }
                }
            }
        }

        OrionSection(title = "Smart Freeze & Quick Tile") {
            OrionRowSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OrionTonalIcon(icon = Icons.Outlined.AcUnit)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Smart Freeze Queue",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(
                                text = "Queued: $queuedFreezeCount apps · Frozen: $frozenCount · Add 'Freeze Now' tile in Quick Settings",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OrionButton(
                            onClick = {
                                val list = FreezeNowTileService.getCandidates(context)
                                scope.launch {
                                    var okCount = 0
                                    list.forEach { if (RootPowerToolkit.freezeApp(it)) okCount++ }
                                    frozenCount = RootPowerToolkit.getDisabledPackages().size
                                    queuedFreezeCount = FreezeNowTileService.getCandidates(context).size
                                    Toast.makeText(context, "Froze $okCount app(s)", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Freeze Queued", fontSize = 12.sp) }
                        OrionTonalButton(
                            onClick = {
                                scope.launch {
                                    val disabled = RootPowerToolkit.getDisabledPackages()
                                    val mine = FreezeNowTileService.getCandidates(context).filter { it in disabled }
                                    var okCount = 0
                                    mine.forEach { if (RootPowerToolkit.unfreezeApp(it)) okCount++ }
                                    frozenCount = RootPowerToolkit.getDisabledPackages().size
                                    Toast.makeText(context, "Unfroze $okCount app(s)", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Unfreeze Queue", fontSize = 12.sp) }
                    }
                }
            }
        }

        OrionSection(title = "Clean-URL Link Router") {
            OrionRowSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OrionTonalIcon(icon = Icons.Outlined.Link)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tracking Parameter Stripper",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(
                                text = "Choose 'Aether Clean Link' when opening URLs to strip utm_*, fbclid, gclid & tracking params.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedTextField(
                        value = preferredBrowser,
                        onValueChange = {
                            preferredBrowser = it
                            LinkRouterActivity.setPreferredBrowser(context, it.trim())
                        },
                        label = { Text("Preferred browser package (blank = Ask)", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
