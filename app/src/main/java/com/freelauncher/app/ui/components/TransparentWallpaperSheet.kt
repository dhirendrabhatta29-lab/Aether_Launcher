package com.freelauncher.app.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.freelauncher.app.ui.theme.LauncherWallpaper
import com.freelauncher.app.ui.theme.WallpaperCategory
import com.freelauncher.app.ui.util.LauncherHaptics
import java.io.File

@Composable
fun TransparentWallpaperSheet(
    currentWallpaperId: String,
    customWallpaperUri: String?,
    userWallpapers: List<LauncherWallpaper>,
    wallpaperDim: Float,
    wallpaperTintColorLong: Long = 0L,
    wallpaperTintAlpha: Float = 0f,
    onSelectWallpaper: (String) -> Unit,
    onSelectCustomWallpaperUri: (Uri) -> Unit,
    onRemoveCustomWallpaper: () -> Unit,
    onWallpaperDimChange: (Float) -> Unit,
    onWallpaperTintChange: (Long, Float) -> Unit = { _, _ -> },
    onOpenCreator: () -> Unit,
    onDeleteTheme: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var previewWallpaperId by remember { mutableStateOf(currentWallpaperId) }
    var previewDim by remember { mutableFloatStateOf(wallpaperDim) }
    var previewTintColorLong by remember { mutableLongStateOf(wallpaperTintColorLong) }
    var previewTintAlpha by remember { mutableFloatStateOf(wallpaperTintAlpha) }
    var selectedCategory by remember { mutableStateOf<WallpaperCategory?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onSelectCustomWallpaperUri(uri)
            previewWallpaperId = "custom_gallery"
            onSelectWallpaper("custom_gallery")
        }
    }

    // Filter out system_wallpaper here because it has a dedicated hero control card above
    val presetWallpapers = remember(selectedCategory) {
        LauncherWallpaper.ALL_WALLPAPERS
            .filter { it.id != "system_wallpaper" }
            .filter { selectedCategory == null || it.category == selectedCategory }
    }

    val isCustomActive = previewWallpaperId == "custom_gallery" && !customWallpaperUri.isNullOrBlank()
    val activePreviewWallpaper = remember(previewWallpaperId, userWallpapers) {
        userWallpapers.find { it.id == previewWallpaperId } ?: LauncherWallpaper.getById(previewWallpaperId)
    }

    Dialog(
        onDismissRequest = {
            onSelectWallpaper(previewWallpaperId)
            onWallpaperDimChange(previewDim)
            onWallpaperTintChange(previewTintColorLong, previewTintAlpha)
            onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("transparent_wallpaper_overlay")
        ) {
            // Live backdrop preview
            if (previewWallpaperId == "system_wallpaper") {
                Box(modifier = Modifier.fillMaxSize().background(Color.Transparent))
            } else if (isCustomActive) {
                AsyncImage(
                    model = File(customWallpaperUri),
                    contentDescription = "Custom Wallpaper Preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (activePreviewWallpaper.drawableResId != null) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(activePreviewWallpaper.drawableResId),
                    contentDescription = "Wallpaper Preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize().background(activePreviewWallpaper.brush))
            }

            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = previewDim)))

            if (previewTintColorLong != 0L && previewTintAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(previewTintColorLong.toInt()).copy(alpha = previewTintAlpha))
                )
            }

            // Neutral smoked frosted bottom sheet container
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.90f)
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                    .border(
                        1.dp,
                        Color.White.copy(alpha = 0.14f),
                        RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                    )
                    .testTag("transparent_wallpaper_surface"),
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                color = Color(0xCC0D1016),
                contentColor = Color(0xFFF3F6FC),
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp)
                        .padding(top = 12.dp)
                        .navigationBarsPadding()
                        .padding(bottom = 18.dp)
                ) {
                    // Drag handle
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.28f))
                    )

                    Spacer(modifier = Modifier.height(12.dp))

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
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Wallpaper,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Wallpaper & Atmosphere",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 19.sp
                                    ),
                                    color = Color(0xFFF8FAFC),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "System wallpaper, gallery photos & ambient studios",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF9EB0C7),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                LauncherHaptics.playTick(context)
                                onSelectWallpaper(previewWallpaperId)
                                onWallpaperDimChange(previewDim)
                                onWallpaperTintChange(previewTintColorLong, previewTintAlpha)
                                onDismiss()
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("close_wallpaper_picker")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFFE2E8F0))
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("wallpaper_grid_column"),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 18.dp)
                    ) {
                        // Hero Card: Use System Phone Wallpaper
                        item(key = "system_wallpaper_card") {
                            val isSysSelected = previewWallpaperId == "system_wallpaper"
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("use_system_wallpaper_button"),
                                onClick = {
                                    LauncherHaptics.playClick(context)
                                    previewWallpaperId = "system_wallpaper"
                                    onSelectWallpaper("system_wallpaper")
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = if (isSysSelected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                } else {
                                    Color(0x99171C26)
                                },
                                border = BorderStroke(
                                    width = if (isSysSelected) 1.5.dp else 1.dp,
                                    color = if (isSysSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.PhoneAndroid,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "System Phone Wallpaper",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                                                color = Color(0xFFF8FAFC),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isSysSelected) {
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = MaterialTheme.colorScheme.primary
                                                ) {
                                                    Text(
                                                        text = "ACTIVE",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "Mirrors your live or static device wallpaper with smooth tint & dim control.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFAAB8CC),
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }

                        // Compact Action Pair: Atmosphere Creator + Gallery Photo
                        item(key = "quick_actions_row") {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        LauncherHaptics.playClick(context)
                                        onOpenCreator()
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color(0x99171C26),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                                        Text("Gradient Studio", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFFF8FAFC), maxLines = 1)
                                        Text("Build custom multi-stop atmosphere", style = MaterialTheme.typography.bodySmall, color = Color(0xFF9EB0C7), maxLines = 2)
                                    }
                                }

                                Surface(
                                    onClick = {
                                        LauncherHaptics.playClick(context)
                                        galleryLauncher.launch("image/*")
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (isCustomActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color(0x99171C26),
                                    border = BorderStroke(
                                        width = if (isCustomActive) 1.5.dp else 1.dp,
                                        color = if (isCustomActive) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f)
                                    ),
                                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("pick_from_gallery_button")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                                            if (customWallpaperUri != null) {
                                                IconButton(
                                                    onClick = {
                                                        onRemoveCustomWallpaper()
                                                        previewWallpaperId = "system_wallpaper"
                                                        onSelectWallpaper("system_wallpaper")
                                                    },
                                                    modifier = Modifier.size(24.dp)
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Remove Photo", tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                        Text(
                                            text = if (isCustomActive) "Gallery Photo (Active)" else "Gallery Photo",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color(0xFFF8FAFC),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (customWallpaperUri != null) "Tap to change device photo" else "Pick photo from storage",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF9EB0C7),
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }

                        // Dim & Tint Fine-Tuning Card
                        item(key = "dim_slider_section") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0x99171C26),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Background Dim", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = Color(0xFFF8FAFC))
                                        Text("${(previewDim * 100).toInt()}%", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                    }
                                    Slider(
                                        value = previewDim,
                                        onValueChange = {
                                            previewDim = it
                                            onWallpaperDimChange(it)
                                        },
                                        valueRange = 0.0f..0.85f,
                                        modifier = Modifier.testTag("wallpaper_dim_slider")
                                    )

                                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                    Spacer(modifier = Modifier.height(2.dp))

                                    val tintSwatches = remember {
                                        listOf(
                                            0L to "None",
                                            0xFF1E3A8AL to "Cobalt",
                                            0xFF065F46L to "Emerald",
                                            0xFF581C87L to "Violet",
                                            0xFF7C2D12L to "Amber",
                                            0xFF831843L to "Rose",
                                            0xFF0F766EL to "Teal",
                                            0xFF111827L to "Noir"
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Color Glaze Tint", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = Color(0xFFF8FAFC))
                                        Text(
                                            text = if (previewTintColorLong == 0L) "Off" else "${(previewTintAlpha * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                    ) {
                                        items(tintSwatches, key = { it.first }) { (colorVal, label) ->
                                            val isSelected = previewTintColorLong == colorVal
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier.clickable {
                                                    LauncherHaptics.playTick(context)
                                                    previewTintColorLong = colorVal
                                                    if (colorVal == 0L) previewTintAlpha = 0f
                                                    else if (previewTintAlpha < 0.08f) previewTintAlpha = 0.28f
                                                    onWallpaperTintChange(previewTintColorLong, previewTintAlpha)
                                                }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(if (colorVal == 0L) Color.Transparent else Color(colorVal.toInt()))
                                                        .border(
                                                            width = if (isSelected) 2.dp else 1.dp,
                                                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.35f),
                                                            shape = CircleShape
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (colorVal == 0L) {
                                                        Icon(Icons.Default.Close, contentDescription = "None", tint = Color.White, modifier = Modifier.size(14.dp))
                                                    } else if (isSelected) {
                                                        Icon(Icons.Default.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color(0xFF9EB0C7)
                                                )
                                            }
                                        }
                                    }

                                    if (previewTintColorLong != 0L) {
                                        Slider(
                                            value = previewTintAlpha,
                                            onValueChange = {
                                                previewTintAlpha = it
                                                onWallpaperTintChange(previewTintColorLong, it)
                                            },
                                            valueRange = 0.0f..0.75f,
                                            modifier = Modifier.testTag("wallpaper_tint_slider")
                                        )
                                    }
                                }
                            }
                        }

                        // User Creations if present
                        if (userWallpapers.isNotEmpty()) {
                            item(key = "user_creations_header") {
                                Text(
                                    text = "YOUR CREATIONS",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                                )
                            }
                            items(userWallpapers, key = { it.id }) { wallpaper ->
                                val isSelected = previewWallpaperId == wallpaper.id
                                Surface(
                                    onClick = {
                                        previewWallpaperId = wallpaper.id
                                        onSelectWallpaper(wallpaper.id)
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color(0x99171C26),
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.1f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 56.dp, height = 56.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(wallpaper.brush),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(wallpaper.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                            Text("Custom Gradient", style = MaterialTheme.typography.bodySmall, color = Color(0xFF9EB0C7))
                                        }
                                        IconButton(onClick = { onDeleteTheme(wallpaper.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFF87171))
                                        }
                                    }
                                }
                            }
                        }

                        // Preset Category Chips + 2-column grid header
                        item(key = "preset_filter_chips") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "BUILT-IN ATMOSPHERES",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        FilterChip(
                                            selected = selectedCategory == null,
                                            onClick = { selectedCategory = null },
                                            label = { Text("All", maxLines = 1, softWrap = false) }
                                        )
                                    }
                                    items(
                                        LauncherWallpaper.ALL_WALLPAPERS
                                            .filter { it.id != "system_wallpaper" }
                                            .map { it.category }
                                            .distinct()
                                    ) { cat ->
                                        FilterChip(
                                            selected = selectedCategory == cat,
                                            onClick = { selectedCategory = cat },
                                            label = { Text(cat.title, maxLines = 1, softWrap = false) }
                                        )
                                    }
                                }
                            }
                        }

                        val rows = presetWallpapers.chunked(2)
                        items(rows, key = { row -> row.joinToString("_") { it.id } }) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { wallpaper ->
                                    val isSelected = previewWallpaperId == wallpaper.id
                                    Surface(
                                        onClick = {
                                            LauncherHaptics.playTick(context)
                                            previewWallpaperId = wallpaper.id
                                            onSelectWallpaper(wallpaper.id)
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        color = Color(0x99171C26),
                                        border = BorderStroke(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.1f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .testTag("wallpaper_card_${wallpaper.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(82.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .then(if (wallpaper.drawableResId == null) Modifier.background(wallpaper.brush) else Modifier)
                                            ) {
                                                if (wallpaper.drawableResId != null) {
                                                    androidx.compose.foundation.Image(
                                                        painter = androidx.compose.ui.res.painterResource(wallpaper.drawableResId),
                                                        contentDescription = wallpaper.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                if (isSelected) {
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "ACTIVE",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.onPrimary,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = wallpaper.name,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold),
                                                color = Color(0xFFF8FAFC),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = wallpaper.subtitle,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                                color = Color(0xFF9EB0C7),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
