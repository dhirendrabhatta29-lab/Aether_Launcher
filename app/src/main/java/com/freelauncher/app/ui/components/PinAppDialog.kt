package com.freelauncher.app.ui.components

import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.data.models.AllAppsAlignment
import com.freelauncher.app.data.models.AppCategoryInfo
import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.data.models.IconDisplayMode
import com.freelauncher.app.data.models.MinimalIconPackConfig
import com.freelauncher.app.data.service.IconPackManager
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.util.RootPowerToolkit
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinAppDialog(
    app: AppItem,
    isAlreadyPinned: Boolean,
    pinnedCount: Int = 0,
    maxSlots: Int = 6,
    categories: List<AppCategoryInfo> = emptyList(),
    onDismiss: () -> Unit,
    onConfirmPin: (AppItem) -> Unit,
    onConfirmUnpin: (AppItem) -> Unit,
    onSetCategory: (packageName: String, categoryId: String) -> Unit = { _, _ -> },
    allAppsAlignment: AllAppsAlignment = AllAppsAlignment.CENTER,
    onAllAppsAlignmentChanged: (AllAppsAlignment) -> Unit = {},
    isAppLocked: Boolean = false,
    onToggleAppLocked: () -> Unit = {},
    iconPackManager: IconPackManager? = null,
    iconDisplayMode: IconDisplayMode = IconDisplayMode.ORIGINAL,
    selectedIconPackPackage: String = "",
    minimalConfig: MinimalIconPackConfig = MinimalIconPackConfig(),
    hasCustomIcon: Boolean = false,
    onCustomizeIcon: (AppItem) -> Unit = {},
    isAppFrozen: Boolean = false,
    onFreezeStateChanged: (Boolean) -> Unit = {},
    currentCustomization: com.freelauncher.app.data.models.AppItemCustomization? = null,
    onSaveCustomization: (com.freelauncher.app.data.models.AppItemCustomization) -> Unit = {}
) {
    val context = LocalContext.current
    var isSmartFreezeCandidate by remember(app.packageName) {
        mutableStateOf(app.packageName in com.freelauncher.app.data.service.FreezeNowTileService.getCandidates(context))
    }
    var customLabelDraft by remember(app.packageName, currentCustomization) {
        mutableStateOf(currentCustomization?.customLabel ?: "")
    }
    var selectedShowIn by remember(app.packageName, currentCustomization) {
        mutableStateOf(currentCustomization?.showInMode ?: com.freelauncher.app.data.models.ShowInMode.GRID_AND_SEARCH)
    }
    var shutterPkgDraft by remember(app.packageName, currentCustomization) {
        mutableStateOf(currentCustomization?.shutterPackage ?: "")
    }
    var showCustomizeSection by remember { mutableStateOf(false) }
    val effectiveIconPackManager = remember(context, iconPackManager) {
        iconPackManager ?: IconPackManager(context)
    }
    var selectedCategoryId by remember(app) { mutableStateOf(app.categoryId.ifBlank { app.category.name }) }
    val rootScope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 8.dp,
        modifier = Modifier.testTag("pin_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Hero App Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    )
                                )
                            )
                            .border(
                                0.8.dp,
                                Color.White.copy(alpha = 0.22f),
                                RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                LauncherHaptics.playClick(context)
                                onDismiss()
                                onCustomizeIcon(app)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        AppIcon(
                            app = app,
                            mode = if (iconDisplayMode == IconDisplayMode.TEXT_ONLY) IconDisplayMode.ORIGINAL else iconDisplayMode,
                            iconPackPackage = selectedIconPackPackage,
                            iconPackManager = effectiveIconPackManager,
                            minimalConfig = minimalConfig,
                            size = 42.dp
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val activeCatTitle = categories.find { it.id == selectedCategoryId }?.title
                            ?: app.categoryTitle.ifBlank { app.category.title }
                        Text(
                            text = "$activeCatTitle • ${app.packageName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                }
            }

            // 2. 4-Tile Quick Action Strip (Pin, Edit Icon, App Info, Uninstall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionMenuTile(
                    icon = if (isAlreadyPinned) Icons.Outlined.BookmarkRemove else Icons.Outlined.PushPin,
                    label = when {
                        isAlreadyPinned -> "Unpin"
                        pinnedCount >= maxSlots -> "Replace #6"
                        else -> "Pin Home"
                    },
                    isHighlighted = isAlreadyPinned,
                    highlightError = isAlreadyPinned,
                    onClick = {
                        LauncherHaptics.playClick(context)
                        if (isAlreadyPinned) onConfirmUnpin(app) else onConfirmPin(app)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("confirm_pin_button")
                )

                QuickActionMenuTile(
                    icon = Icons.Outlined.Palette,
                    label = "Edit Icon",
                    isHighlighted = hasCustomIcon,
                    onClick = {
                        LauncherHaptics.playClick(context)
                        onDismiss()
                        onCustomizeIcon(app)
                    },
                    modifier = Modifier.weight(1f)
                )

                QuickActionMenuTile(
                    icon = Icons.Outlined.Info,
                    label = "App Info",
                    onClick = {
                        LauncherHaptics.playClick(context)
                        try {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${app.packageName}")
                                ).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
                            )
                        } catch (_: Exception) {}
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )

                QuickActionMenuTile(
                    icon = Icons.Outlined.DeleteOutline,
                    label = "Uninstall",
                    onClick = {
                        LauncherHaptics.playClick(context)
                        try {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_UNINSTALL_PACKAGE,
                                    Uri.parse("package:${app.packageName}")
                                )
                            )
                        } catch (_: Exception) {}
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // 3. Category Assignment Card
            if (categories.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                    border = androidx.compose.foundation.BorderStroke(
                        0.75.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "FOLDER / CATEGORY",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            categories.forEach { cat ->
                                val isSelected = selectedCategoryId == cat.id ||
                                    (cat.id == app.category.name && selectedCategoryId.isBlank())
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(
                                            0.75.dp,
                                            if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            LauncherHaptics.playClick(context)
                                            selectedCategoryId = cat.id
                                            onSetCategory(app.packageName, cat.id)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                        Text(
                                            text = cat.title,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 12.sp
                                            ),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Individual App Lock Row
            Surface(
                onClick = {
                    LauncherHaptics.playClick(context)
                    onToggleAppLocked()
                },
                shape = RoundedCornerShape(16.dp),
                color = if (isAppLocked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isAppLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                        Column {
                            Text(
                                text = if (isAppLocked) "App Locked" else "Lock This App",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Require PIN or biometrics to launch",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    Switch(
                        checked = isAppLocked,
                        onCheckedChange = {
                            LauncherHaptics.playClick(context)
                            onToggleAppLocked()
                        }
                    )
                }
            }

            // 5. Compact Root Power Tools Strip
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "ROOT POWER TOOLS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            rootScope.launch {
                                val ok = RootPowerToolkit.forceStopApp(app.packageName)
                                android.widget.Toast.makeText(
                                    context,
                                    if (ok) "Force stopped ${app.label}" else "Root permission needed",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.StopCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Force Stop", fontSize = 11.sp, maxLines = 1)
                    }

                    FilledTonalButton(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            rootScope.launch {
                                val ok = RootPowerToolkit.clearAppCache(app.packageName)
                                android.widget.Toast.makeText(
                                    context,
                                    if (ok) "Cleared cache for ${app.label}" else "Root permission needed",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cache", fontSize = 11.sp, maxLines = 1)
                    }

                    FilledTonalButton(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            rootScope.launch {
                                val ok = if (isAppFrozen) {
                                    RootPowerToolkit.unfreezeApp(app.packageName)
                                } else {
                                    RootPowerToolkit.freezeApp(app.packageName)
                                }
                                android.widget.Toast.makeText(
                                    context,
                                    when {
                                        ok && isAppFrozen -> "Unfrozen ${app.label}"
                                        ok -> "Frozen ${app.label}"
                                        else -> "Root permission needed"
                                    },
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                                if (ok) {
                                    onFreezeStateChanged(!isAppFrozen)
                                    onDismiss()
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.AcUnit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isAppFrozen) "Unfreeze" else "Freeze", fontSize = 11.sp, maxLines = 1)
                    }
                }

                // Smart Freeze Queue & Per-Item Customization (#11, #16, Optional #1)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = isSmartFreezeCandidate,
                        onClick = {
                            LauncherHaptics.playClick(context)
                            isSmartFreezeCandidate = com.freelauncher.app.data.service.FreezeNowTileService.toggleCandidate(
                                context,
                                app.packageName
                            )
                        },
                        label = { Text(if (isSmartFreezeCandidate) "In Smart Freeze" else "Smart Freeze", fontSize = 11.sp) },
                        leadingIcon = { Icon(Icons.Outlined.AcUnit, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = showCustomizeSection,
                        onClick = {
                            LauncherHaptics.playClick(context)
                            showCustomizeSection = !showCustomizeSection
                        },
                        label = { Text("Customize", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (showCustomizeSection) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customLabelDraft,
                            onValueChange = { customLabelDraft = it },
                            label = { Text("Custom Name (original still searchable)", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("SHOW IN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            com.freelauncher.app.data.models.ShowInMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = selectedShowIn == mode,
                                    onClick = { selectedShowIn = mode },
                                    label = { Text(mode.label, fontSize = 10.sp, maxLines = 1) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = shutterPkgDraft,
                            onValueChange = { shutterPkgDraft = it },
                            label = { Text("Shutter swipe-up package (optional)", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                LauncherHaptics.playClick(context)
                                onSaveCustomization(
                                    com.freelauncher.app.data.models.AppItemCustomization(
                                        packageName = app.packageName,
                                        customLabel = customLabelDraft.trim(),
                                        showInMode = selectedShowIn,
                                        shutterPackage = shutterPkgDraft.trim()
                                    )
                                )
                                android.widget.Toast.makeText(context, "Saved customization", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Customization", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Bottom Done action
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("cancel_pin_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Done", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium))
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun QuickActionMenuTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    highlightError: Boolean = false,
    onClick: () -> Unit
) {
    val bgColor = when {
        highlightError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
        isHighlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val fgColor = when {
        highlightError -> MaterialTheme.colorScheme.onErrorContainer
        isHighlighted -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = androidx.compose.foundation.BorderStroke(
            0.75.dp,
            if (isHighlighted) fgColor.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fgColor,
                modifier = Modifier.size(21.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                ),
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
