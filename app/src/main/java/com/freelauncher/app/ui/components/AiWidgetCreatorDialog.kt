package com.freelauncher.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.data.service.AiWidgetSpec

@Composable
fun AiWidgetCreatorDialog(
    hasApiKey: Boolean,
    isGenerating: Boolean,
    onGenerate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    val presets = listOf(
        "Daily Nepali proverb with English meaning",
        "Stoic focus quote + 3 mindful intentions",
        "Rare literary word of the day + usage"
    )

    AlertDialog(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        icon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color(0xFF8AB4F8)) },
        title = { Text("Gemini AI Widget Creator") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (hasApiKey) {
                        "Describe a lightweight Liquid Glass widget and Gemini will craft it natively for your Home Screen."
                    } else {
                        "Add your Gemini API key in Settings → Layout for live AI generation, or create a local glass widget right away."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    placeholder = { Text("e.g. Daily Murakami quote + 3 focus goals") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Quick Ideas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                presets.forEach { suggestion ->
                    Surface(
                        onClick = { prompt = suggestion },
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
                        Text("Crafting native glass widget...", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (prompt.isNotBlank()) onGenerate(prompt.trim()) },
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

    val glassFill = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = (0.14f + 0.08f * frostIntensity).coerceAtMost(0.26f)),
            Color(0xFF0E1422).copy(alpha = (0.34f + 0.36f * frostIntensity).coerceIn(0.25f, 0.78f))
        )
    )
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.42f),
            Color.White.copy(alpha = 0.08f),
            Color(0xFF8AB4F8).copy(alpha = 0.28f)
        )
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(1.dp, rimBrush),
        modifier = modifier
            .fillMaxWidth()
            .background(glassFill, RoundedCornerShape(22.dp))
    ) {
        Box(modifier = Modifier.padding(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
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
                        if (onRefresh != null) {
                            Text(
                                text = "↻",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                color = Color(0xFFD3E3FD),
                                modifier = Modifier
                                    .clickable {
                                        com.freelauncher.app.ui.util.LauncherHaptics.playClick(context)
                                        onRefresh()
                                    }
                                    .padding(horizontal = 3.dp)
                            )
                        }
                        if (onToggleLocation != null) {
                            Surface(
                                onClick = {
                                    com.freelauncher.app.ui.util.LauncherHaptics.playClick(context)
                                    onToggleLocation()
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF8AB4F8).copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = if (spec.pinnedToHome) "→ Widgets" else "→ Home",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    color = Color(0xFFD3E3FD),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF8AB4F8).copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = spec.badge,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    color = Color(0xFFD3E3FD),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (isEditMode) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove AI Widget",
                                tint = Color(0xFFFF8A80),
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable(onClick = onRemove)
                            )
                        }
                    }
                }
                if (isExpanded) {
                    if (spec.subtitle.isNotBlank()) {
                        Text(
                            text = spec.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                    spec.items.forEachIndexed { idx, line ->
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
                                color = if (isDone) Color(0xFF81C784) else Color(0xFF8AB4F8)
                            )
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    textDecoration = if (isDone) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                                ),
                                color = if (isDone) Color.White.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }
                    if (spec.footer.isNotBlank()) {
                        Text(
                            text = spec.footer,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.55f)
                        )
                    }
                }
            }
        }
    }
}
