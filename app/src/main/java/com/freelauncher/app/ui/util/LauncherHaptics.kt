package com.freelauncher.app.ui.util

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

data class HapticsConfig(
    val masterEnabled: Boolean = true,
    val intensity: Float = 0.85f,            // 0.2f..1.0f
    val profile: String = "crisp",           // "crisp", "mechanical", "soft_glass", "heavy_thud"
    val buttonClicks: Boolean = true,
    val appLaunch: Boolean = true,
    val longPress: Boolean = true,
    val scrollTicks: Boolean = true,
    val swipeDetent: Boolean = false,        // OFF by default per user preference
    val scribbleConfirm: Boolean = true
)

object LauncherHaptics {

    @Volatile
    var config: HapticsConfig = HapticsConfig()

    private val hapticsScope = CoroutineScope(Dispatchers.Default)

    fun playTick(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.buttonClicks) return
        triggerPattern(context, cfg, kind = "tick")
    }

    fun playClick(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.buttonClicks) return
        triggerPattern(context, cfg, kind = "click")
    }

    fun playAppLaunch(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.appLaunch) return
        triggerPattern(context, cfg, kind = "launch")
    }

    fun playLongPress(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.longPress) return
        triggerPattern(context, cfg, kind = "long_press")
    }

    fun playScrollTick(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.scrollTicks) return
        triggerPattern(context, cfg, kind = "scroll")
    }

    fun playSwipeDetent(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.swipeDetent) return
        triggerPattern(context, cfg, kind = "swipe")
    }

    fun playScribbleConfirm(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.scribbleConfirm) return
        triggerPattern(context, cfg, kind = "scribble")
    }

    /**
     * Plays a live preview inside Haptics Settings even when testing individual channels.
     */
    fun playPreview(context: Context, kind: String, overrideConfig: HapticsConfig = config) {
        triggerPattern(context, overrideConfig, kind = kind)
    }

    private fun triggerPattern(context: Context, cfg: HapticsConfig, kind: String) {
        hapticsScope.launch {
            try {
                val vibrator = getVibrator(context) ?: return@launch
                if (!vibrator.hasVibrator()) return@launch
                val strength = cfg.intensity.coerceIn(0.2f, 1.0f)
                val profile = cfg.profile

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && vibrator.arePrimitivesSupported(
                        VibrationEffect.Composition.PRIMITIVE_CLICK,
                        VibrationEffect.Composition.PRIMITIVE_TICK
                    ).all { it }
                ) {
                    val comp = VibrationEffect.startComposition()
                    val hasSPrimitives = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    val clickPrim = VibrationEffect.Composition.PRIMITIVE_CLICK
                    val tickPrim = VibrationEffect.Composition.PRIMITIVE_TICK
                    val lowTickPrim = if (hasSPrimitives) VibrationEffect.Composition.PRIMITIVE_LOW_TICK else tickPrim
                    val thudPrim = if (hasSPrimitives) VibrationEffect.Composition.PRIMITIVE_THUD else clickPrim
                    val risePrim = VibrationEffect.Composition.PRIMITIVE_QUICK_RISE

                    when (kind) {
                        "launch" -> {
                            comp.addPrimitive(risePrim, (strength * 0.70f).coerceIn(0.15f, 1f))
                            comp.addPrimitive(clickPrim, (strength * 0.95f).coerceIn(0.2f, 1f), 14)
                        }
                        "long_press" -> {
                            comp.addPrimitive(thudPrim, (strength * 0.85f).coerceIn(0.2f, 1f))
                            comp.addPrimitive(clickPrim, (strength * 0.90f).coerceIn(0.2f, 1f), 18)
                        }
                        "scroll" -> {
                            comp.addPrimitive(tickPrim, (strength * 0.72f).coerceIn(0.28f, 1.0f))
                        }
                        "swipe" -> {
                            comp.addPrimitive(thudPrim, (strength * 0.55f).coerceIn(0.12f, 0.9f))
                        }
                        "scribble" -> {
                            comp.addPrimitive(tickPrim, (strength * 0.65f).coerceIn(0.15f, 0.95f))
                        }
                        "tick" -> {
                            val prim = if (profile == "soft_glass") lowTickPrim else tickPrim
                            comp.addPrimitive(prim, (strength * 0.60f).coerceIn(0.12f, 0.95f))
                        }
                        else -> { // "click"
                            when (profile) {
                                "mechanical" -> {
                                    comp.addPrimitive(clickPrim, (strength * 0.85f).coerceIn(0.2f, 1f))
                                    comp.addPrimitive(tickPrim, (strength * 0.60f).coerceIn(0.15f, 0.9f), 10)
                                }
                                "soft_glass" -> {
                                    comp.addPrimitive(lowTickPrim, (strength * 0.72f).coerceIn(0.18f, 1f))
                                }
                                "heavy_thud" -> {
                                    comp.addPrimitive(thudPrim, (strength * 0.95f).coerceIn(0.25f, 1f))
                                    comp.addPrimitive(clickPrim, (strength * 0.70f).coerceIn(0.2f, 1f), 12)
                                }
                                else -> { // "crisp"
                                    comp.addPrimitive(clickPrim, (strength * 0.88f).coerceIn(0.2f, 1f))
                                }
                            }
                        }
                    }
                    vibrator.vibrate(comp.compose())
                    return@launch
                }

                // Crafted waveform / amplitude fallback for API 26-29 or devices lacking primitives
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val baseAmp = when (kind) {
                        "launch" -> (190 * strength).toInt().coerceIn(25, 255)
                        "long_press" -> (210 * strength).toInt().coerceIn(30, 255)
                        "scroll" -> (125 * strength).toInt().coerceIn(45, 220)
                        "swipe" -> (110 * strength).toInt().coerceIn(20, 200)
                        "scribble" -> (95 * strength).toInt().coerceIn(20, 180)
                        "tick" -> (80 * strength).toInt().coerceIn(15, 180)
                        else -> when (profile) {
                            "heavy_thud" -> (220 * strength).toInt().coerceIn(30, 255)
                            "soft_glass" -> (95 * strength).toInt().coerceIn(20, 190)
                            else -> (150 * strength).toInt().coerceIn(25, 255)
                        }
                    }
                    val effect = when (kind) {
                        "launch" -> VibrationEffect.createWaveform(longArrayOf(0, 14, 16, 20), intArrayOf(0, (baseAmp * 0.65f).toInt().coerceAtLeast(15), 0, baseAmp), -1)
                        "long_press" -> VibrationEffect.createWaveform(longArrayOf(0, 22, 14, 16), intArrayOf(0, baseAmp, 0, (baseAmp * 0.8f).toInt().coerceAtLeast(20)), -1)
                        "scroll" -> VibrationEffect.createOneShot(12L, baseAmp)
                        "scribble", "tick" -> VibrationEffect.createOneShot(10L, baseAmp)
                        "swipe" -> VibrationEffect.createOneShot(16L, baseAmp)
                        else -> if (profile == "mechanical") {
                            VibrationEffect.createWaveform(longArrayOf(0, 12, 10, 8), intArrayOf(0, baseAmp, 0, (baseAmp * 0.7f).toInt().coerceAtLeast(15)), -1)
                        } else {
                            VibrationEffect.createOneShot(if (profile == "heavy_thud") 24L else 15L, baseAmp)
                        }
                    }
                    vibrator.vibrate(effect)
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(if (kind == "long_press" || kind == "launch") 24L else 14L)
                }
            } catch (_: Exception) {}
        }
    }

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}

/**
 * Attaches rich, subtle haptic feedback as the user scrolls through any LazyList
 * when scroll ticks are enabled in Haptics Settings.
 */
@Composable
fun TrackScrollHaptics(lazyListState: LazyListState) {
    val context = LocalContext.current
    LaunchedEffect(lazyListState) {
        var lastItemIndex = lazyListState.firstVisibleItemIndex
        var lastOffsetBucket = lazyListState.firstVisibleItemScrollOffset / 180
        var lastTickTimeMs = 0L
        snapshotFlow {
            Triple(
                lazyListState.isScrollInProgress,
                lazyListState.firstVisibleItemIndex,
                lazyListState.firstVisibleItemScrollOffset / 180
            )
        }.distinctUntilChanged().collect { (isScrolling, newIndex, newBucket) ->
            if (isScrolling && (newIndex != lastItemIndex || newBucket != lastOffsetBucket)) {
                val now = SystemClock.uptimeMillis()
                if (now - lastTickTimeMs >= 48L) {
                    LauncherHaptics.playScrollTick(context)
                    lastTickTimeMs = now
                }
            }
            lastItemIndex = newIndex
            lastOffsetBucket = newBucket
        }
    }
}
