package com.freelauncher.app.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.data.service.AetherCommandPetEngine
import com.freelauncher.app.ui.util.LauncherHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class PetAnimMode { IDLE, LISTENING, THINKING, SPEAKING, ERROR }

/**
 * Voice-only, headless animated Pet overlay (inspired by MuseDive's animated avatar).
 * Uses Android's SpeechRecognizer silently behind our own animated Canvas pet with zero Google popup.
 */
@Composable
fun AetherCommandPetOverlay(
    installedApps: List<AppItem>,
    geminiApiKey: String = "",
    onLaunchApp: (AppItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val prefs = remember(context) {
        context.getSharedPreferences("aether_widgets_prefs", android.content.Context.MODE_PRIVATE)
    }

    var petCharacter by remember { mutableStateOf(prefs.getString("aether_pet_character", "pixel_muse") ?: "pixel_muse") }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            if (key == "aether_pet_character") {
                petCharacter = sp.getString(key, "pixel_muse") ?: "pixel_muse"
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    var offsetX by remember { mutableFloatStateOf(prefs.getFloat("pet_pos_x", 24f)) }
    var offsetY by remember { mutableFloatStateOf(prefs.getFloat("pet_pos_y", with(density) { 420.dp.toPx() })) }
    var mode by remember { mutableStateOf(PetAnimMode.IDLE) }
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    var caption by remember { mutableStateOf<String?>(null) }
    var pendingDisambiguation by remember { mutableStateOf<AetherCommandPetEngine.ExecutionResult.DisambiguationNeeded?>(null) }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
    }
    DisposableEffect(speechRecognizer) {
        onDispose { runCatching { speechRecognizer?.destroy() } }
    }

    fun showTransientCaption(msg: String, newMode: PetAnimMode) {
        caption = msg
        mode = newMode
        scope.launch {
            delay(3200L)
            if (pendingDisambiguation == null) {
                caption = null
                mode = PetAnimMode.IDLE
            }
        }
    }

    fun handleVoiceResult(spoken: String) {
        mode = PetAnimMode.THINKING
        caption = "\"$spoken\""
        scope.launch {
            when (val res = AetherCommandPetEngine.execute(context, spoken, installedApps, geminiApiKey, onLaunchApp)) {
                is AetherCommandPetEngine.ExecutionResult.Done -> {
                    pendingDisambiguation = null
                    showTransientCaption(res.message, PetAnimMode.SPEAKING)
                }
                is AetherCommandPetEngine.ExecutionResult.DisambiguationNeeded -> {
                    pendingDisambiguation = res
                    caption = "Which ${res.query}?"
                    mode = PetAnimMode.SPEAKING
                }
            }
        }
    }

    fun startHeadlessListening() {
        if (speechRecognizer == null) {
            showTransientCaption("Speech recognizer unavailable", PetAnimMode.ERROR)
            return
        }
        pendingDisambiguation = null
        mode = PetAnimMode.LISTENING
        caption = "Listening..."
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                rmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { rmsLevel = 0f }
            override fun onError(error: Int) {
                rmsLevel = 0f
                showTransientCaption("Tap to speak again", PetAnimMode.ERROR)
            }
            override fun onResults(results: Bundle?) {
                rmsLevel = 0f
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) handleVoiceResult(spoken)
                else showTransientCaption("Didn't catch that", PetAnimMode.ERROR)
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) caption = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { speechRecognizer.startListening(intent) }
            .onFailure { showTransientCaption("Mic busy", PetAnimMode.ERROR) }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startHeadlessListening()
        else showTransientCaption("Grant mic permission", PetAnimMode.ERROR)
    }

    // Idle breathing + blinking animation
    val infinite = rememberInfiniteTransition(label = "pet_anim")
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pet_breath"
    )

    val accent = MaterialTheme.colorScheme.primary

    Box(modifier = modifier.fillMaxSize()) {
        // Floating Draggable Animated Pet
        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .size(62.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = {
                            prefs.edit().putFloat("pet_pos_x", offsetX).putFloat("pet_pos_y", offsetY).apply()
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceAtLeast(8f)
                        offsetY = (offsetY + dragAmount.y).coerceAtLeast(48f)
                    }
                }
                .clickable {
                    LauncherHaptics.playClick(context)
                    if (mode == PetAnimMode.LISTENING) {
                        runCatching { speechRecognizer?.stopListening() }
                        mode = PetAnimMode.IDLE
                        caption = null
                    } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        startHeadlessListening()
                    } else {
                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension * 0.40f
                val cx = size.width / 2f
                val cy = size.height / 2f + (breath - 0.5f) * 3.dp.toPx()

                // Voice-reactive aura ring when listening/thinking
                if (mode == PetAnimMode.LISTENING || mode == PetAnimMode.THINKING) {
                    val pulseR = r * (1.16f + rmsLevel * 0.35f + breath * 0.12f)
                    drawCircle(
                        color = (if (mode == PetAnimMode.LISTENING) Color(0xFF4ADE80) else accent).copy(alpha = 0.28f),
                        radius = pulseR,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = if (mode == PetAnimMode.LISTENING) Color(0xFF4ADE80) else accent,
                        radius = pulseR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }

                // Pet body colors by character
                val bodyColor = when (petCharacter) {
                    "neko" -> Color(0xFF1E2433)
                    "mochi_fox" -> Color(0xFFD97736)
                    "astro_bot" -> Color(0xFF2B4C7E)
                    else -> Color(0xFF151922) // pixel_muse
                }

                // Ears for Neko / Mochi Fox
                if (petCharacter == "neko" || petCharacter == "mochi_fox") {
                    val earColor = if (petCharacter == "neko") Color(0xFF2B3245) else Color(0xFFE08544)
                    val leftEar = Path().apply {
                        moveTo(cx - r * 0.72f, cy - r * 0.35f)
                        lineTo(cx - r * 0.85f, cy - r * 1.12f)
                        lineTo(cx - r * 0.22f, cy - r * 0.78f)
                        close()
                    }
                    val rightEar = Path().apply {
                        moveTo(cx + r * 0.72f, cy - r * 0.35f)
                        lineTo(cx + r * 0.85f, cy - r * 1.12f)
                        lineTo(cx + r * 0.22f, cy - r * 0.78f)
                        close()
                    }
                    drawPath(leftEar, earColor)
                    drawPath(rightEar, earColor)
                }

                // Head
                drawRoundRect(
                    color = bodyColor,
                    topLeft = Offset(cx - r, cy - r * 0.9f),
                    size = Size(r * 2f, r * 1.8f),
                    cornerRadius = CornerRadius(r * 0.65f, r * 0.65f)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.26f),
                    topLeft = Offset(cx - r, cy - r * 0.9f),
                    size = Size(r * 2f, r * 1.8f),
                    cornerRadius = CornerRadius(r * 0.65f, r * 0.65f),
                    style = Stroke(width = 1.2.dp.toPx())
                )

                // Eyes (MuseDive LED-style animated eyes)
                val eyeColor = when (mode) {
                    PetAnimMode.LISTENING -> Color(0xFF4ADE80)
                    PetAnimMode.ERROR -> Color(0xFFF87171)
                    PetAnimMode.THINKING -> Color(0xFFFBBF24)
                    else -> Color(0xFF7DD3FC)
                }
                val eyeH = if (mode == PetAnimMode.LISTENING) r * 0.30f else r * 0.24f
                drawRoundRect(
                    color = eyeColor,
                    topLeft = Offset(cx - r * 0.52f, cy - r * 0.16f),
                    size = Size(r * 0.28f, eyeH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawRoundRect(
                    color = eyeColor,
                    topLeft = Offset(cx + r * 0.24f, cy - r * 0.16f),
                    size = Size(r * 0.28f, eyeH),
                    cornerRadius = CornerRadius(4f, 4f)
                )

                // Animated mouth when speaking/listening
                val mouthW = r * (0.36f + rmsLevel * 0.35f)
                val mouthH = if (mode == PetAnimMode.SPEAKING || mode == PetAnimMode.LISTENING) r * (0.10f + rmsLevel * 0.22f) else 2.dp.toPx()
                drawRoundRect(
                    color = eyeColor.copy(alpha = 0.9f),
                    topLeft = Offset(cx - mouthW / 2f, cy + r * 0.32f),
                    size = Size(mouthW, mouthH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }

        // Compact Status & Contact Disambiguation Bubble (no text box!)
        AnimatedVisibility(
            visible = caption != null || pendingDisambiguation != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF101622).copy(alpha = 0.92f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = caption ?: "",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                    pendingDisambiguation?.let { dis ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            dis.candidates.forEach { cand ->
                                Surface(
                                    onClick = {
                                        LauncherHaptics.playClick(context)
                                        scope.launch {
                                            val r = AetherCommandPetEngine.executeForCandidate(
                                                context, dis.actionType, dis.query, dis.extraMessage, cand
                                            )
                                            pendingDisambiguation = null
                                            if (r is AetherCommandPetEngine.ExecutionResult.Done) {
                                                showTransientCaption(r.message, PetAnimMode.SPEAKING)
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = accent.copy(alpha = 0.20f),
                                    border = BorderStroke(0.8.dp, accent.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = cand.name,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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
