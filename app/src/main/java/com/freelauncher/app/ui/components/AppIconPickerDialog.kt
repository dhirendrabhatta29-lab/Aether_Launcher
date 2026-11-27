package com.freelauncher.app.ui.components

import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.data.models.IconDisplayMode
import com.freelauncher.app.data.service.CustomAppIconOverride
import com.freelauncher.app.data.service.IconPackDrawableEntry
import com.freelauncher.app.data.service.IconPackInfo
import com.freelauncher.app.data.service.IconPackManager
import com.freelauncher.app.ui.util.LauncherHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppIconPickerDialog(
    app: AppItem,
    installedIconPacks: List<IconPackInfo>,
    defaultIconPackPackage: String,
    currentOverride: CustomAppIconOverride?,
    iconPackManager: IconPackManager,
    onSelectIcon: (iconPackPackage: String, drawableName: String) -> Unit,
    onResetIcon: () -> Unit,
    onOpenIconPackSheet: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedPackPkg by remember(currentOverride, defaultIconPackPackage, installedIconPacks) {
        mutableStateOf(
            when {
                currentOverride != null && installedIconPacks.any { it.packageName == currentOverride.iconPackPackage } ->
                    currentOverride.iconPackPackage
                defaultIconPackPackage.isNotBlank() && installedIconPacks.any { it.packageName == defaultIconPackPackage } ->
                    defaultIconPackPackage
                else -> installedIconPacks.firstOrNull()?.packageName ?: ""
            }
        )
    }
    var searchQuery by remember { mutableStateOf("") }
    var isLoadingPack by remember { mutableStateOf(false) }
    var drawables by remember { mutableStateOf<List<IconPackDrawableEntry>>(emptyList()) }

    LaunchedEffect(selectedPackPkg) {
        if (selectedPackPkg.isBlank()) {
            drawables = emptyList()
            return@LaunchedEffect
        }
        isLoadingPack = true
        drawables = withContext(Dispatchers.IO) {
            iconPackManager.listDrawablesInIconPack(selectedPackPkg)
        }
        isLoadingPack = false
    }

    val filteredDrawables = remember(drawables, searchQuery, app.label, app.packageName) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isNotBlank()) {
            drawables.filter {
                it.displayLabel.lowercase(Locale.ROOT).contains(q) ||
                    it.drawableName.lowercase(Locale.ROOT).contains(q)
            }
        } else {
            val labelTokens = app.label.lowercase(Locale.ROOT).split(" ", "-", "_").filter { it.length >= 2 }
            val (suggested, rest) = drawables.partition { entry ->
                val dn = entry.drawableName.lowercase(Locale.ROOT)
                labelTokens.any { token -> dn.contains(token) }
            }
            suggested + rest
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    AppIcon(
                        app = app,
                        mode = IconDisplayMode.ORIGINAL,
                        iconPackPackage = defaultIconPackPackage,
                        iconPackManager = iconPackManager,
                        size = 44.dp
                    )
                    Column {
                        Text(
                            text = "Choose Icon • ${app.label}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (currentOverride != null) "Custom icon active" else "Select an icon from installed packs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (currentOverride != null) {
                        TextButton(onClick = {
                            LauncherHaptics.playClick(context)
                            onResetIcon()
                            onDismiss()
                        }) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
            }

            if (installedIconPacks.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "No Third-Party Icon Packs Installed",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Install any Android Icon Pack (Nova/ADW compatible) from Play Store to pick custom per-app icons, or customize global shapes in Icon Style Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            textAlign = TextAlign.Center
                        )
                        FilledTonalButton(
                            onClick = {
                                onDismiss()
                                onOpenIconPackSheet()
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Open Global Icon Styles")
                        }
                    }
                }
            } else {
                // Pack selector chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(installedIconPacks, key = { it.packageName }) { pack ->
                        FilterChip(
                            selected = pack.packageName == selectedPackPkg,
                            onClick = {
                                LauncherHaptics.playClick(context)
                                selectedPackPkg = pack.packageName
                            },
                            label = { Text(pack.name, maxLines = 1) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                // Search bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    placeholder = { Text("Search ${drawables.size} icons...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (isLoadingPack) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator()
                            Text("Loading icon pack...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filteredDrawables.take(400), key = { it.drawableName }) { entry ->
                            val isSelected = currentOverride?.iconPackPackage == selectedPackPkg &&
                                currentOverride.drawableName == entry.drawableName
                            val entryDrawable by produceState<Drawable?>(
                                initialValue = null,
                                selectedPackPkg,
                                entry.drawableName
                            ) {
                                value = withContext(Dispatchers.IO) {
                                    iconPackManager.loadDrawableByName(selectedPackPkg, entry.drawableName)
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                    )
                                    .then(
                                        if (isSelected) Modifier.border(
                                            1.5.dp,
                                            MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(14.dp)
                                        ) else Modifier
                                    )
                                    .clickable {
                                        LauncherHaptics.playClick(context)
                                        onSelectIcon(selectedPackPkg, entry.drawableName)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                if (entryDrawable != null) {
                                    DrawableImageIcon(drawable = entryDrawable!!, size = 40.dp)
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    )
                                }
                                Text(
                                    text = entry.displayLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
