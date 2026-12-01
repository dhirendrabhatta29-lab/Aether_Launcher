package com.freelauncher.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private enum class PageSlotPosition(val label: String) {
    TOP("Top (Swipe Down)"),
    LEFT("Left (Swipe Right)"),
    RIGHT("Right (Swipe Left)"),
    BOTTOM("Bottom (Swipe Up)")
}

private data class PageOption(
    val key: String,
    val title: String,
    val icon: ImageVector
)

private val AVAILABLE_PAGE_OPTIONS = listOf(
    PageOption("ALL_APPS", "App page", Icons.Outlined.Apps),
    PageOption("SIX_APPS", "Quick Access", Icons.Outlined.Home),
    PageOption("SEARCH", "Search page", Icons.Outlined.Pageview),
    PageOption("RSS_FEED", "News Feed", Icons.Outlined.Newspaper),
    PageOption("TIME_AWAY", "Time Away", Icons.Outlined.SelfImprovement),
    PageOption("WIDGETS", "Widgets", Icons.Outlined.Widgets)
)

@Composable
fun PageManagerSheet(
    topPage: String?,
    leftPage: String?,
    rightPage: String?,
    bottomPage: String?,
    onApply: (top: String?, left: String?, right: String?, bottom: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var draftTop by remember(topPage) { mutableStateOf(topPage) }
    var draftLeft by remember(leftPage) { mutableStateOf(leftPage) }
    var draftRight by remember(rightPage) { mutableStateOf(rightPage) }
    var draftBottom by remember(bottomPage) { mutableStateOf(bottomPage) }
    var pickingSlot by remember { mutableStateOf<PageSlotPosition?>(null) }

    val hasChanges = draftTop != topPage ||
        draftLeft != leftPage ||
        draftRight != rightPage ||
        draftBottom != bottomPage

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xBD121418),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 32.dp)
            ) {
                // Header
                Text(
                    text = "Page manager",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 26.sp
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(top = 6.dp, bottom = 18.dp)
                )

                // Spatial 2D Cross Grid (Top, Left-Home-Right, Bottom)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Top Slot
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            SpatialPageCard(
                                pageKey = draftTop,
                                onAddOrConfigure = { pickingSlot = PageSlotPosition.TOP },
                                onRemove = { draftTop = null },
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        // Middle Row: Left, Home (center), Right
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpatialPageCard(
                                pageKey = draftLeft,
                                onAddOrConfigure = { pickingSlot = PageSlotPosition.LEFT },
                                onRemove = { draftLeft = null },
                                modifier = Modifier.weight(1f)
                            )
                            HomeCenterCard(modifier = Modifier.weight(1f))
                            SpatialPageCard(
                                pageKey = draftRight,
                                onAddOrConfigure = { pickingSlot = PageSlotPosition.RIGHT },
                                onRemove = { draftRight = null },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Bottom Slot
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            SpatialPageCard(
                                pageKey = draftBottom,
                                onAddOrConfigure = { pickingSlot = PageSlotPosition.BOTTOM },
                                onRemove = { draftBottom = null },
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Bottom Bar: Reset + Apply
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Cancel",
                                tint = Color.White.copy(alpha = 0.7f)
                            )
                        }
                        IconButton(
                            onClick = {
                                draftTop = null
                                draftLeft = "SIX_APPS"
                                draftRight = "RSS_FEED"
                                draftBottom = "ALL_APPS"
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reset to defaults",
                                tint = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }

                    Button(
                        onClick = { onApply(draftTop, draftLeft, draftRight, draftBottom) },
                        enabled = hasChanges,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF4C8BF5),
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFF2D3036),
                            disabledContentColor = Color.White.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .widthIn(min = 160.dp)
                            .height(44.dp)
                    ) {
                        Text(
                            text = "Apply",
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }

    // Slot Page Picker Dialog
    val activeSlot = pickingSlot
    if (activeSlot != null) {
        AlertDialog(
            onDismissRequest = { pickingSlot = null },
            title = { Text("Assign ${activeSlot.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AVAILABLE_PAGE_OPTIONS.forEach { option ->
                        Surface(
                            onClick = {
                                when (activeSlot) {
                                    PageSlotPosition.TOP -> draftTop = option.key
                                    PageSlotPosition.LEFT -> draftLeft = option.key
                                    PageSlotPosition.RIGHT -> draftRight = option.key
                                    PageSlotPosition.BOTTOM -> draftBottom = option.key
                                }
                                pickingSlot = null
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = option.icon,
                                    contentDescription = null,
                                    tint = Color(0xFF6BA5FF),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = option.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickingSlot = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HomeCenterCard(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .height(176.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF25282C))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Home,
                contentDescription = "Home page",
                tint = Color.White.copy(alpha = 0.35f),
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = "Home page",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = Color.White.copy(alpha = 0.45f),
                textAlign = TextAlign.Center
            )
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.28f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SpatialPageCard(
    pageKey: String?,
    onAddOrConfigure: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val option = AVAILABLE_PAGE_OPTIONS.find { it.key == pageKey }
    if (option == null) {
        // Dashed Empty Slot with Blue '+'
        Box(
            modifier = modifier
                .height(176.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onAddOrConfigure),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    ),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
            }
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Add page",
                tint = Color(0xFF4C8BF5),
                modifier = Modifier.size(24.dp)
            )
        }
    } else {
        Column(
            modifier = modifier
                .height(176.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF282B30))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                .clickable(onClick = onAddOrConfigure)
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = option.icon,
                    contentDescription = option.title,
                    tint = Color(0xFF6BA5FF),
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = option.title,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color.White.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Remove page",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onRemove)
                    )
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Configure page",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onAddOrConfigure)
                    )
                }
            }
        }
    }
}
