package com.freelauncher.app.ui.components

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.data.service.AetherCommandPetEngine
import com.freelauncher.app.ui.util.LauncherHaptics
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * MuseDive-inspired floating draggable Aether Command Pet for <50ms app/system/contact actions.
 */
@Composable
fun AetherCommandPetOverlay(
    installedApps: List<AppItem>,
    onLaunchApp: (AppItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val prefs = remember(context) {
        context.getSharedPreferences("aether_widgets_prefs", android.content.Context.MODE_PRIVATE)
    }

    var offsetX by remember { mutableFloatStateOf(prefs.getFloat("pet_pos_x", 24f)) }
    var offsetY by remember { mutableFloatStateOf(prefs.getFloat("pet_pos_y", with(density) { 420.dp.toPx() })) }
    var isOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    fun runCommand(text: String) {
        if (text.isBlank()) return
        scope.launch {
            val result = AetherCommandPetEngine.execute(context, text, installedApps, onLaunchApp)
            statusBanner = result
            query = ""
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                query = spoken
                runCommand(spoken)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Draggable Pet Orb
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
            border = BorderStroke(
                1.2.dp,
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.65f), MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                )
            ),
            shadowElevation = 10.dp,
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .size(50.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = {
                            prefs.edit()
                                .putFloat("pet_pos_x", offsetX)
                                .putFloat("pet_pos_y", offsetY)
                                .apply()
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceAtLeast(8f)
                        offsetY = (offsetY + dragAmount.y).coerceAtLeast(48f)
                    }
                }
                .clickable {
                    LauncherHaptics.playClick(context)
                    isOpen = !isOpen
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Aether Pet",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Instant Command Popup
        AnimatedVisibility(
            visible = isOpen,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 18.dp)
        ) {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                forceGlass = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF101622).copy(alpha = 0.86f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusBanner ?: "Aether Pet · Instant Command",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(onClick = { isOpen = false }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("wifi off", "wifi on", "bt off", "dnd on", "dark on", "sleep").forEach { chip ->
                            Surface(
                                onClick = {
                                    LauncherHaptics.playTick(context)
                                    runCommand(chip)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.10f)
                            ) {
                                Text(
                                    text = chip,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.90f),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("open Chrome, call Mom, wifi off...", fontSize = 12.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { runCommand(query) }),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                LauncherHaptics.playClick(context)
                                try {
                                    val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Tell Aether Pet what to do")
                                    }
                                    voiceLauncher.launch(i)
                                } catch (_: Throwable) {
                                    statusBanner = "Voice recognizer unavailable"
                                }
                            }
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = "Voice", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { runCommand(query) }) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Run", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
