package com.freelauncher.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.ui.util.LauncherHaptics
import com.freelauncher.app.ui.util.SoothingAudioPlayer
import kotlinx.coroutines.delay

@Composable
fun MindfulPauseDialog(
    app: AppItem,
    durationSeconds: Int = 5,
    onContinue: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val totalSeconds = durationSeconds.coerceIn(5, 15)
    var secondsLeft by remember(app.packageName, totalSeconds) { mutableIntStateOf(totalSeconds) }
    var isMuted by remember { mutableStateOf(false) }

    val audioPlayer = remember(app.packageName) { SoothingAudioPlayer() }
    DisposableEffect(app.packageName, isMuted) {
        if (!isMuted) {
            audioPlayer.start()
        } else {
            audioPlayer.stop()
        }
        onDispose {
            audioPlayer.stop()
        }
    }

    LaunchedEffect(app.packageName, totalSeconds) {
        secondsLeft = totalSeconds
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft--
        }
    }

    // Guided breathing orb synced with calm 4.5s inhale / 4.5s exhale cycle
    val infinite = rememberInfiniteTransition(label = "mindful_breath")
    val breathRatio by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath_orb_ratio"
    )
    val breathInstruction = when {
        secondsLeft == 0 -> "Ready when you are"
        breathRatio < 0.78f -> "Breathe in slowly..."
        else -> "Hold gently..."
    }

    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Top-right sound mute toggle
                IconButton(
                    onClick = {
                        LauncherHaptics.playTick(context)
                        isMuted = !isMuted
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = if (isMuted) "Unmute ambient audio" else "Mute ambient audio",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SelfImprovement,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Text(
                        text = breathInstruction,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Do you really want to open ${app.label} right now?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        textAlign = TextAlign.Center
                    )

                    // Guided Breathing Orb + Countdown Progress Ring
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(134.dp)
                            .padding(vertical = 6.dp)
                    ) {
                        val orbSize = (64f + 46f * breathRatio).dp
                        Box(
                            modifier = Modifier
                                .size(orbSize)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                        )
                                    )
                                )
                        )
                        CircularProgressIndicator(
                            progress = { (totalSeconds - secondsLeft).toFloat() / totalSeconds.toFloat() },
                            modifier = Modifier.size(92.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            strokeWidth = 5.dp
                        )
                        Text(
                            text = if (secondsLeft > 0) "${secondsLeft}s" else "✓",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Button(
                        onClick = {
                            LauncherHaptics.playClick(context)
                            onContinue()
                        },
                        enabled = secondsLeft == 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            text = if (secondsLeft > 0) "Breathing (${secondsLeft}s)" else "Continue to ${app.label}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    // Bottom row: Stay Present on left, Open Now button on bottom right
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                LauncherHaptics.playClick(context)
                                onCancel()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(42.dp)
                        ) {
                            Text(
                                text = "Stay Present",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium)
                            )
                        }

                        TextButton(
                            onClick = {
                                LauncherHaptics.playClick(context)
                                onContinue()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(42.dp)
                        ) {
                            Text(
                                text = "Open Now →",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
