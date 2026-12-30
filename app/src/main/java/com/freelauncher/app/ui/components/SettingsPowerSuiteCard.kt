package com.freelauncher.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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

/**
 * Modular v10.1.0 Power Suite settings card exposing:
 * - #9 AMOLED Theme in Battery Saver
 * - #12/#13 Rendered Icon Cache & Frame-Drop Diagnostics
 * - #15 ART App Optimizer (Root)
 * - #16 Smart Freeze Queue Controls
 * - #17 Clean-URL Link Router Preferred Browser
 */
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
        MetroSectionHeader(title = "FRAME ENGINE & ICON CACHE")
        MaterialYouCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Adaptive Frame Optimization", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text(
                            text = if (frameSample.totalFrames > 0) {
                                String.format(
                                    Locale.US,
                                    "Mean %.1fms · P95 %.1fms · Late %d/%d",
                                    frameSample.meanMs, frameSample.p95Ms, frameSample.lateCount, frameSample.totalFrames
                                )
                            } else {
                                "Scroll drawer/widgets to capture 60-frame sample"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Switch(
                        checked = autoOptimize,
                        onCheckedChange = {
                            autoOptimize = it
                            FrameDropMonitor.autoOptimizeEnabled = it
                            RenderedIconCache.configureForDevice(context, autoOptimize = it)
                            cacheSnap = RenderedIconCache.snapshot()
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = String.format(
                            Locale.US,
                            "Icon Cache: %.1f / %.1f MiB (%d items)",
                            cacheSnap.usedBytes / (1024f * 1024f),
                            cacheSnap.maxBytes / (1024f * 1024f),
                            cacheSnap.itemCount
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    TextButton(onClick = {
                        RenderedIconCache.clear()
                        cacheSnap = RenderedIconCache.snapshot()
                        Toast.makeText(context, "Icon cache cleared", Toast.LENGTH_SHORT).show()
                    }) { Text("Clear", fontSize = 11.sp) }
                }
            }
        }

        MetroSectionHeader(title = "ART APP OPTIMIZER (ROOT)")
        MaterialYouCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ART Profile Compiler", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(artStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("speed-profile", "speed", "everything").forEach { mode ->
                        FilterChip(
                            selected = artMode == mode,
                            onClick = { artMode = mode },
                            label = { Text(mode, fontSize = 10.sp) }
                        )
                    }
                }
                Button(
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
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (artRunning) "Optimizing..." else "Smart Optimize Apps")
                }
            }
        }

        MetroSectionHeader(title = "SMART FREEZE & QUICK TILE")
        MaterialYouCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Smart Freeze Queue", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "Queued: $queuedFreezeCount apps · Frozen: $frozenCount · Add 'Freeze Now' tile from Quick Settings",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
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
                    ) { Text("Freeze Queued", fontSize = 11.sp) }
                    OutlinedButton(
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
                    ) { Text("Unfreeze Queue", fontSize = 11.sp) }
                }
            }
        }

        MetroSectionHeader(title = "CLEAN-URL LINK ROUTER")
        MaterialYouCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tracking Parameter Stripper", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "Choose 'Aether Clean Link' when opening URLs to strip utm_*, fbclid, gclid & tracking params.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                OutlinedTextField(
                    value = preferredBrowser,
                    onValueChange = {
                        preferredBrowser = it
                        LinkRouterActivity.setPreferredBrowser(context, it.trim())
                    },
                    label = { Text("Preferred browser package (blank = Ask)", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
