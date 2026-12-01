package com.freelauncher.app.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.data.service.AiWidgetSpec
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun AiWidgetCreatorDialog(
    hasApiKey: Boolean,
    isGenerating: Boolean,
    onGenerate: (String) -> Unit,
    onDismiss: () -> Unit,
    onGenerateAdvanced: ((prompt: String, widgetType: String, pinToHome: Boolean) -> Unit)? = null
) {
    var prompt by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("auto") }
    var pinToHome by remember { mutableStateOf(false) }

    val typeOptions = listOf(
        "auto" to "Auto",
        "checklist" to "Checklist",
        "counter" to "Counter",
        "timer" to "Timer",
        "habit_grid" to "7-Day Grid",
        "quote" to "Quote"
    )
    val presets = listOf(
        "Hydration tracker counter goal 8 glasses daily" to "counter",
        "25 min deep focus Pomodoro sprint timer" to "timer",
        "Morning focus 3-step checklist" to "checklist",
        "7-day reading & meditation habit streak" to "habit_grid",
        "Daily Nepali proverb with English meaning" to "quote"
    )

    AlertDialog(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        icon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Gemini AI Widget Creator") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (hasApiKey) {
                        "Describe any interactive Liquid Glass widget (counter, timer, 7-day habit grid, checklist, or card)."
                    } else {
                        "Add your Gemini API key in Widgets & Glass for live AI crafting, or create a smart local interactive widget right away."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    placeholder = { Text("e.g. Daily water counter goal 8 glasses") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Widget Type", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    typeOptions.forEach { (tKey, tLabel) ->
                        FilterChip(
                            selected = selectedType == tKey,
                            onClick = { selectedType = tKey },
                            label = { Text(tLabel, fontSize = 11.sp) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Also Pin to Home Screen", style = MaterialTheme.typography.labelMedium)
                    Switch(checked = pinToHome, onCheckedChange = { pinToHome = it })
                }
                Text("Quick Templates", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                presets.forEach { (suggestion, presetType) ->
                    Surface(
                        onClick = {
                            prompt = suggestion
                            selectedType = presetType
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
                if (isGenerating) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Crafting interactive widget...", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = prompt.trim()
                    if (trimmed.isNotBlank()) {
                        if (onGenerateAdvanced != null) {
                            onGenerateAdvanced(trimmed, selectedType, pinToHome)
                        } else {
                            onGenerate(trimmed)
                        }
                    }
                },
                enabled = prompt.isNotBlank() && !isGenerating
            ) {
                Text("Create Widget")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isGenerating) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun LiquidGlassAiWidgetCard(
    spec: AiWidgetSpec,
    frostIntensity: Float,
    isEditMode: Boolean = false,
    onRemove: () -> Unit = {},
    onToggleLocation: (() -> Unit)? = null,
    onRefresh: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("aether_ai_widget_checks", android.content.Context.MODE_PRIVATE) }
    var checkedIndices by remember(spec.id) {
        val saved = prefs.getStringSet("checked_${spec.id}", emptySet()) ?: emptySet()
        mutableStateOf(saved.mapNotNull { it.toIntOrNull() }.toSet())
    }
    var isExpanded by remember(spec.id) { mutableStateOf(true) }
    var showManageMenu by remember(spec.id) { mutableStateOf(false) }

    // Detect functional intents from explicit widgetType or Gemini's generated text
    val combinedLower = remember(spec) {
        "${spec.title} ${spec.subtitle} ${spec.footer} ${spec.items.joinToString(" ")}".lowercase(Locale.ROOT)
    }
    val hasHabitGridIntent = remember(spec.widgetType, combinedLower) {
        spec.widgetType == "habit_grid" || listOf("7-day", "7 day", "streak", "habit grid").any { combinedLower.contains(it) }
    }
    val hasTimerIntent = remember(spec.widgetType, combinedLower) {
        !hasHabitGridIntent && (spec.widgetType == "timer" || listOf("timer", "pomodoro", "countdown", "meditat", "breath", "tap to start", "focus session", "stopwatch")
            .any { combinedLower.contains(it) })
    }
    val hasCounterIntent = remember(spec.widgetType, combinedLower) {
        !hasHabitGridIntent && !hasTimerIntent && (spec.widgetType == "counter" || listOf("counter", "water", "glasses", "reps", "tally", "track")
            .any { combinedLower.contains(it) })
    }
    val defaultMinutes = remember(spec.timerMinutes, combinedLower) {
        if (spec.timerMinutes in 1..120 && spec.widgetType == "timer") spec.timerMinutes
        else Regex("(\\d{1,2})\\s*(min|m\\b)").find(combinedLower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 90) ?: spec.timerMinutes.coerceIn(1, 90)
    }
    var timerSeconds by remember(spec.id, defaultMinutes) { mutableIntStateOf(defaultMinutes * 60) }
    var timerRunning by remember(spec.id) { mutableStateOf(false) }
    LaunchedEffect(timerRunning) {
        while (timerRunning && timerSeconds > 0) {
            delay(1000L)
            timerSeconds--
        }
        if (timerSeconds == 0) timerRunning = false
    }

    var counterValue by remember(spec.id) { mutableIntStateOf(prefs.getInt("counter_${spec.id}", 0)) }
    val targetGoal = remember(spec.targetCount) { spec.targetCount.coerceIn(1, 100) }

    var customItems by remember(spec.id) {
        val raw = prefs.getString("extra_items_${spec.id}", "") ?: ""
        mutableStateOf(raw.split("\n").filter { it.isNotBlank() })
    }
    var showAddTaskDialog by remember(spec.id) { mutableStateOf(false) }
    val allChecklistItems = remember(spec.items, customItems) { spec.items + customItems }

    fun openExploreWeb() {
        try {
            val targetUrl = spec.actionUrl.takeIf { it.startsWith("http") }
                ?: "https://www.google.com/search?q=${Uri.encode("${spec.title} ${spec.subtitle}".trim())}"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    LiquidGlassCard(
        cornerRadius = 22.dp,
        forceGlass = true,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.padding(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                com.freelauncher.app.ui.util.LauncherHaptics.playTick(context)
                                isExpanded = !isExpanded
                            }
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                        ) {
                            Text(
                                text = spec.badge,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (spec.widgetType == "checklist" || spec.items.isNotEmpty() && !hasHabitGridIntent) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                    .clickable {
                                        com.freelauncher.app.ui.util.LauncherHaptics.playClick(context)
                                        showAddTaskDialog = true
                                    }
                            ) {
                                Text("+", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .clickable {
                                    com.freelauncher.app.ui.util.LauncherHaptics.playClick(context)
                                    showManageMenu = true
                                }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreHoriz,
                                contentDescription = "Widget Options",
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                if (isExpanded) {
                    if (spec.subtitle.isNotBlank()) {
                        Text(
                            text = spec.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f)
                        )
                    }
                    if (hasHabitGridIntent) {
                        val dayLabels = (spec.items.takeIf { it.isNotEmpty() } ?: listOf("M", "T", "W", "T", "F", "S", "S")).take(7)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            dayLabels.forEachIndexed { idx, lbl ->
                                val done = idx in checkedIndices
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.clickable {
                                        com.freelauncher.app.ui.util.LauncherHaptics.playTick(context)
                                        val next = if (done) checkedIndices - idx else checkedIndices + idx
                                        checkedIndices = next
                                        prefs.edit().putStringSet("checked_${spec.id}", next.map { it.toString() }.toSet()).apply()
                                    }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(if (done) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f))
                                    ) {
                                        Text(
                                            text = if (done) "✓" else lbl.take(2),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (done) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(lbl.take(3), fontSize = 9.sp, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                    if (hasTimerIntent) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%02d:%02d", timerSeconds / 60, timerSeconds % 60),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilledTonalButton(
                                        onClick = {
                                            com.freelauncher.app.ui.util.LauncherHaptics.playClick(context)
                                            timerRunning = !timerRunning
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text(if (timerRunning) "Pause" else "Start", fontSize = 11.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            com.freelauncher.app.ui.util.LauncherHaptics.playTick(context)
                                            timerRunning = false
                                            timerSeconds = defaultMinutes * 60
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text("Reset", fontSize = 11.sp)
                                    }
                                }
                            }
                            LinearProgressIndicator(
                                progress = { (1f - timerSeconds.toFloat() / (defaultMinutes * 60).coerceAtLeast(1)).coerceIn(0f, 1f) },
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                            )
                        }
                    }
                    if (hasCounterIntent) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$counterValue / $targetGoal",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        onClick = {
                                            com.freelauncher.app.ui.util.LauncherHaptics.playTick(context)
                                            counterValue = (counterValue - 1).coerceAtLeast(0)
                                            prefs.edit().putInt("counter_${spec.id}", counterValue).apply()
                                        },
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("-", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Surface(
                                        onClick = {
                                            com.freelauncher.app.ui.util.LauncherHaptics.playTick(context)
                                            counterValue++
                                            prefs.edit().putInt("counter_${spec.id}", counterValue).apply()
                                        },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("+", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            LinearProgressIndicator(
                                progress = { (counterValue.toFloat() / targetGoal.toFloat()).coerceIn(0f, 1f) },
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                            )
                        }
                    }
                    if (!hasHabitGridIntent) {
                        allChecklistItems.forEachIndexed { idx, line ->
                            val isDone = idx in checkedIndices
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        com.freelauncher.app.ui.util.LauncherHaptics.playTick(context)
                                        val next = if (isDone) checkedIndices - idx else checkedIndices + idx
                                        checkedIndices = next
                                        prefs.edit().putStringSet("checked_${spec.id}", next.map { it.toString() }.toSet()).apply()
                                    }
                                    .padding(vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (isDone) "☑" else "☐",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = if (isDone) Color(0xFF81C784) else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        textDecoration = if (isDone) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                                    ),
                                    color = if (isDone) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                                )
                            }
                        }
                    }
                    if (spec.footer.isNotBlank()) {
                        val footerLower = spec.footer.lowercase(Locale.ROOT)
                        Surface(
                            onClick = {
                                com.freelauncher.app.ui.util.LauncherHaptics.playClick(context)
                                when {
                                    hasTimerIntent && (footerLower.contains("start") || footerLower.contains("begin") || footerLower.contains("timer")) -> {
                                        timerRunning = !timerRunning
                                    }
                                    footerLower.contains("explore") || footerLower.contains("learn") || footerLower.contains("more") || footerLower.contains("read") || footerLower.contains("search") -> {
                                        openExploreWeb()
                                    }
                                    onRefresh != null -> onRefresh()
                                    else -> openExploreWeb()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.08f)
                        ) {
                            Text(
                                text = spec.footer,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddTaskDialog) {
        var newTaskDraft by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddTaskDialog = false },
            title = { Text("Add Step to ${spec.title}") },
            text = {
                OutlinedTextField(
                    value = newTaskDraft,
                    onValueChange = { newTaskDraft = it },
                    placeholder = { Text("Enter item or sub-goal...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val trimmed = newTaskDraft.trim()
                    if (trimmed.isNotBlank()) {
                        val updated = customItems + trimmed
                        customItems = updated
                        prefs.edit().putString("extra_items_${spec.id}", updated.joinToString("\n")).apply()
                    }
                    showAddTaskDialog = false
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddTaskDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Finished Material 3 Action Sheet Dialog for Gemini AI Widgets
    if (showManageMenu) {
        AlertDialog(
            onDismissRequest = { showManageMenu = false },
            shape = RoundedCornerShape(28.dp),
            icon = {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onToggleLocation != null) {
                        AiWidgetMenuActionRow(
                            icon = if (spec.pinnedToHome) Icons.Outlined.Widgets else Icons.Outlined.Home,
                            title = if (spec.pinnedToHome) "Send to Widgets Panel" else "Pin to Home Screen",
                            subtitle = if (spec.pinnedToHome) "Move this widget off Home into your Widgets page" else "Display this widget directly on your Home Screen",
                            onClick = {
                                showManageMenu = false
                                onToggleLocation()
                            }
                        )
                    }
                    if (onRefresh != null) {
                        AiWidgetMenuActionRow(
                            icon = Icons.Outlined.Refresh,
                            title = "Refresh with Gemini AI",
                            subtitle = "Generate fresh content for this widget",
                            onClick = {
                                showManageMenu = false
                                onRefresh()
                            }
                        )
                    }
                    AiWidgetMenuActionRow(
                        icon = Icons.Outlined.Public,
                        title = "Explore Topic on Web",
                        subtitle = "Search more details about ${spec.title}",
                        onClick = {
                            showManageMenu = false
                            openExploreWeb()
                        }
                    )
                    AiWidgetMenuActionRow(
                        icon = Icons.Outlined.DeleteOutline,
                        title = "Remove Widget",
                        subtitle = "Delete this Gemini AI widget permanently",
                        isDestructive = true,
                        onClick = {
                            showManageMenu = false
                            onRemove()
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showManageMenu = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun AiWidgetMenuActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val containerColor = if (isDestructive) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.16f))
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
