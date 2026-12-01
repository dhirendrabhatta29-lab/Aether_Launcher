package com.freelauncher.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.data.models.IconDisplayMode
import com.freelauncher.app.data.models.MinimalIconPackConfig
import com.freelauncher.app.data.service.IconPackInfo
import com.freelauncher.app.data.service.IconPackManager
import com.freelauncher.app.ui.theme.LiquidGlassPreset
import com.freelauncher.app.ui.util.LauncherHaptics

/**
 * Redesigned Icon Pack Studio & Gemini Icon Pack Assistant sheet.
 * Includes a live app-icon preview dock, compact icon style selector, installed pack list
 * with coverage bars, and a Gemini AI Assistant to style unthemed icons cohesively.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconPackSheet(
    iconDisplayMode: IconDisplayMode,
    selectedIconPackPackage: String,
    installedIconPacks: List<IconPackInfo>,
    minimalIconPackConfig: MinimalIconPackConfig,
    onIconDisplayModeChanged: (IconDisplayMode) -> Unit,
    onSelectedIconPackChanged: (String) -> Unit,
    onOpenMinimalIconPackCreator: () -> Unit,
    installedApps: List<AppItem> = emptyList(),
    iconPackManager: IconPackManager? = null,
    geminiApiKey: String = "",
    aiIconRecipesCount: Int = 0,
    isAnalyzingAiIcons: Boolean = false,
    aiIconStatus: String? = null,
    onRunGeminiIconAssistant: () -> Unit = {},
    onClearAiIcons: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val previewApps = remember(installedApps) { installedApps.take(5) }
    val activePack = remember(installedIconPacks, selectedIconPackPackage) {
        installedIconPacks.find { it.packageName == selectedIconPackPackage }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        modifier = Modifier.testTag("icon_pack_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column {
                        Text(
                            text = "Icon Pack Studio",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${iconDisplayMode.label}${if (activePack != null) " • ${activePack.name}" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.secondary)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Live Sample App Icons Preview Banner
                if (previewApps.isNotEmpty()) {
                    LiquidGlassCard(
                        cornerRadius = 18.dp,
                        presetOverride = LiquidGlassPreset.FROSTED,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "LIVE DRAWER PREVIEW",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                previewApps.forEach { app ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.width(56.dp)
                                    ) {
                                        AppIcon(
                                            app = app,
                                            mode = iconDisplayMode,
                                            iconPackPackage = selectedIconPackPackage,
                                            iconPackManager = iconPackManager,
                                            minimalConfig = minimalIconPackConfig,
                                            size = 44.dp
                                        )
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Display Style Segmented Cards
                Text(
                    text = "DISPLAY MODE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp),
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconDisplayMode.entries.forEach { mode ->
                        val selected = iconDisplayMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = {
                                LauncherHaptics.playClick(context)
                                onIconDisplayModeChanged(mode)
                            },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = {
                                Text(
                                    text = when (mode) {
                                        IconDisplayMode.ORIGINAL -> "System Icons"
                                        IconDisplayMode.ICON_PACK -> "Icon Pack"
                                        IconDisplayMode.MINIMAL_CREATOR -> "Minimal Studio"
                                        IconDisplayMode.MONOGRAM -> "Monogram"
                                        IconDisplayMode.TEXT_ONLY -> "Text Only"
                                    },
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp
                                )
                            }
                        )
                    }
                }

                // Minimal Icon Creator Shortcut
                if (iconDisplayMode == IconDisplayMode.MINIMAL_CREATOR) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Minimal Icon Studio", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text("Shape, monochrome strokes & border styling", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            FilledTonalButton(onClick = {
                                LauncherHaptics.playClick(context)
                                onOpenMinimalIconPackCreator()
                            }) {
                                Icon(Icons.Outlined.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Customize")
                            }
                        }
                    }
                }

                // 3. Gemini Icon Pack Assistant (analyzes active pack & themes unthemed icons)
                Text(
                    text = "GEMINI ICON PACK ASSISTANT",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp),
                    color = MaterialTheme.colorScheme.primary
                )

                LiquidGlassCard(
                    cornerRadius = 18.dp,
                    presetOverride = LiquidGlassPreset.LIQUID,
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
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-Theme Unthemed Icons",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (geminiApiKey.isNotBlank()) {
                                        "Gemini samples ${activePack?.name ?: "your theme"} palette & synthesizes matching icons for unthemed apps."
                                    } else {
                                        "Uses local palette matching offline (add Gemini API Key in Widgets & Glass for AI-crafted icons)."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        if (!aiIconStatus.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    text = aiIconStatus,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    onRunGeminiIconAssistant()
                                },
                                enabled = !isAnalyzingAiIcons && installedApps.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isAnalyzingAiIcons) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Analyzing Pack...")
                                } else {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (aiIconRecipesCount > 0) "Re-Theme Unthemed ($aiIconRecipesCount)" else "Analyze & Theme Unthemed")
                                }
                            }
                            if (aiIconRecipesCount > 0 && !isAnalyzingAiIcons) {
                                FilledTonalIconButton(
                                    onClick = {
                                        LauncherHaptics.playClick(context)
                                        onClearAiIcons()
                                    }
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear AI Icons")
                                }
                            }
                        }
                    }
                }

                // 4. Installed Third-Party Icon Packs with Coverage Meter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "INSTALLED ICON PACKS (${installedIconPacks.size})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (installedIconPacks.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = "No third-party icon packs detected. Install compatible icon packs like Whicons, Delta, or Arcticons from Play Store.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        installedIconPacks.forEach { pack ->
                            val isSelectedPack = selectedIconPackPackage == pack.packageName
                            val (themedCnt, totalCnt) = remember(pack.packageName, installedApps) {
                                iconPackManager?.countThemedApps(installedApps, pack.packageName) ?: (0 to installedApps.size)
                            }
                            val pct = if (totalCnt > 0) (themedCnt.toFloat() / totalCnt.toFloat()).coerceIn(0f, 1f) else 0f

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelectedPack) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                border = BorderStroke(
                                    if (isSelectedPack) 1.5.dp else 0.75.dp,
                                    if (isSelectedPack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        LauncherHaptics.playClick(context)
                                        onIconDisplayModeChanged(IconDisplayMode.ICON_PACK)
                                        onSelectedIconPackChanged(pack.packageName)
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        val packBitmap = remember(pack.packageName, pack.icon) {
                                            try {
                                                pack.icon?.toBitmap(88, 88)?.asImageBitmap()
                                            } catch (_: Throwable) {
                                                null
                                            }
                                        }
                                        if (packBitmap != null) {
                                            Image(
                                                bitmap = packBitmap,
                                                contentDescription = pack.name,
                                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Outlined.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = pack.name,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (totalCnt > 0) "$themedCnt / $totalCnt apps natively themed" else pack.packageName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isSelectedPack) {
                                            Icon(Icons.Default.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    if (totalCnt > 0) {
                                        LinearProgressIndicator(
                                            progress = { pct },
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
