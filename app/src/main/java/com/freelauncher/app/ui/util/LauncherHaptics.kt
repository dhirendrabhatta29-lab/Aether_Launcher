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
import org.json.JSONObject

data class HapticActionConfig(
    val enabled: Boolean = true,
    val style: String = "crisp",      // "crisp", "mechanical", "soft_glass", "heavy_thud", "double_pulse", "sharp_tick"
    val intensity: Float = 0.85f      // 0.2f..1.0f
)

data class HapticsConfig(
    val masterEnabled: Boolean = true,
    val intensity: Float = 0.85f,            // Global multiplier 0.2f..1.0f
    val profile: String = "crisp",           // Global default style preset
    val buttonClicks: Boolean = true,
    val appLaunch: Boolean = true,
    val longPress: Boolean = true,
    val scrollTicks: Boolean = true,
    val swipeDetent: Boolean = false,        // OFF by default per user preference
    val scribbleConfirm: Boolean = true,
    val actions: Map<String, HapticActionConfig> = defaultActions()
) {
    fun configFor(kind: String): HapticActionConfig {
        val base = actions[kind]
        if (base != null) return base
        return when (kind) {
            "click", "tick" -> HapticActionConfig(buttonClicks, profile, intensity)
            "launch" -> HapticActionConfig(appLaunch, "double_pulse", intensity)
            "long_press" -> HapticActionConfig(longPress, "heavy_thud", intensity)
            "scroll" -> HapticActionConfig(scrollTicks, "sharp_tick", (intensity * 0.82f).coerceIn(0.2f, 1f))
            "swipe" -> HapticActionConfig(swipeDetent, "soft_glass", (intensity * 0.72f).coerceIn(0.2f, 1f))
            "scribble" -> HapticActionConfig(scribbleConfirm, "sharp_tick", intensity)
            else -> HapticActionConfig(true, profile, intensity)
        }
    }

    fun isChannelEnabled(kind: String): Boolean = when (kind) {
        "click", "tick" -> actions["click"]?.enabled ?: buttonClicks
        "launch" -> actions["launch"]?.enabled ?: appLaunch
        "long_press" -> actions["long_press"]?.enabled ?: longPress
        "scroll" -> actions["scroll"]?.enabled ?: scrollTicks
        "swipe" -> actions["swipe"]?.enabled ?: swipeDetent
        "scribble" -> actions["scribble"]?.enabled ?: scribbleConfirm
        else -> true
    }

    fun serializeActionsJson(): String {
        val root = JSONObject()
        actions.forEach { (k, v) ->
            val obj = JSONObject()
            obj.put("enabled", v.enabled)
            obj.put("style", v.style)
            obj.put("intensity", v.intensity.toDouble())
            root.put(k, obj)
        }
        return root.toString()
    }

    companion object {
        val ALL_STYLES: List<Pair<String, String>> = listOf(
            "crisp" to "Crisp Click",
            "velvet_tap" to "Velvet Tap",
            "liquid_pop" to "Liquid Pop",
            "mechanical" to "Mechanical",
            "soft_glass" to "Soft Glass",
            "heavy_thud" to "Deep Thud",
            "double_pulse" to "Double Pulse",
            "sharp_tick" to "Sharp Tick"
        )

        fun defaultActions(
            buttonClicks: Boolean = true,
            appLaunch: Boolean = true,
            longPress: Boolean = true,
            scrollTicks: Boolean = true,
            swipeDetent: Boolean = false,
            scribbleConfirm: Boolean = true,
            defaultProfile: String = "crisp",
            defaultIntensity: Float = 0.85f
        ): Map<String, HapticActionConfig> = mapOf(
            "click" to HapticActionConfig(buttonClicks, defaultProfile, defaultIntensity),
            "launch" to HapticActionConfig(appLaunch, "double_pulse", (defaultIntensity * 0.95f).coerceIn(0.2f, 1f)),
            "long_press" to HapticActionConfig(longPress, "heavy_thud", defaultIntensity),
            "scroll" to HapticActionConfig(scrollTicks, "sharp_tick", (defaultIntensity * 0.78f).coerceIn(0.2f, 1f)),
            "swipe" to HapticActionConfig(swipeDetent, "soft_glass", (defaultIntensity * 0.72f).coerceIn(0.2f, 1f)),
            "scribble" to HapticActionConfig(scribbleConfirm, "sharp_tick", (defaultIntensity * 0.82f).coerceIn(0.2f, 1f))
        )

        fun parseActionsJson(
            rawJson: String?,
            fallback: Map<String, HapticActionConfig>
        ): Map<String, HapticActionConfig> {
            if (rawJson.isNullOrBlank()) return fallback
            return try {
                val obj = JSONObject(rawJson)
                val out = fallback.toMutableMap()
                fallback.keys.forEach { key ->
                    val child = obj.optJSONObject(key)
                    if (child != null) {
                        val base = fallback[key] ?: HapticActionConfig()
                        out[key] = HapticActionConfig(
                            enabled = child.optBoolean("enabled", base.enabled),
                            style = child.optString("style", base.style),
                            intensity = child.optDouble("intensity", base.intensity.toDouble()).toFloat().coerceIn(0.2f, 1f)
                        )
                    }
                }
                out
            } catch (_: Throwable) {
                fallback
            }
        }
    }
}

object LauncherHaptics {

    @Volatile
    var config: HapticsConfig = HapticsConfig()

    private val hapticsScope = CoroutineScope(Dispatchers.Default)
    @Volatile private var lastTriggerUptimeMs: Long = 0L
    @Volatile private var cachedPrimitiveSupport: PrimitiveSupport? = null

    private data class PrimitiveSupport(
        val click: Boolean,
        val tick: Boolean,
        val lowTick: Boolean,
        val thud: Boolean,
        val quickRise: Boolean,
        val quickFall: Boolean
    )

    fun playDrawerOpen(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.isChannelEnabled("swipe")) return
        triggerAction(context, HapticActionConfig(true, "liquid_pop", (cfg.intensity * 0.72f).coerceIn(0.2f, 1f)), cfg.intensity)
    }

    fun playDrawerClose(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.isChannelEnabled("swipe")) return
        triggerAction(context, HapticActionConfig(true, "velvet_tap", (cfg.intensity * 0.65f).coerceIn(0.2f, 1f)), cfg.intensity)
    }

    fun playTick(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.isChannelEnabled("click")) return
        triggerAction(context, cfg.configFor("click"), cfg.intensity)
    }

    fun playClick(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.isChannelEnabled("click")) return
        triggerAction(context, cfg.configFor("click"), cfg.intensity)
    }

    fun playAppLaunch(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.isChannelEnabled("launch")) return
        triggerAction(context, cfg.configFor("launch"), cfg.intensity)
    }

    fun playLongPress(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.isChannelEnabled("long_press")) return
        triggerAction(context, cfg.configFor("long_press"), cfg.intensity)
    }

    fun playScrollTick(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.isChannelEnabled("scroll")) return
        triggerAction(context, cfg.configFor("scroll"), cfg.intensity)
    }

    fun playSwipeDetent(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.isChannelEnabled("swipe")) return
        triggerAction(context, cfg.configFor("swipe"), cfg.intensity)
    }

    fun playScribbleConfirm(context: Context) {
        val cfg = config
        if (!cfg.masterEnabled || !cfg.isChannelEnabled("scribble")) return
        triggerAction(context, cfg.configFor("scribble"), cfg.intensity)
    }

    /**
     * Plays a live preview inside Haptics Settings even if master/channel toggles are off.
     */
    fun playPreview(context: Context, kind: String, overrideConfig: HapticsConfig = config) {
        triggerAction(context, overrideConfig.configFor(kind), overrideConfig.intensity)
    }

    fun playActionPreview(context: Context, actionConfig: HapticActionConfig, globalIntensity: Float) {
        triggerAction(context, actionConfig, globalIntensity)
    }

    private fun triggerAction(
        context: Context,
        actionCfg: HapticActionConfig,
        globalIntensity: Float
    ) {
        val now = SystemClock.uptimeMillis()
        if (now - lastTriggerUptimeMs < 18L) return
        lastTriggerUptimeMs = now
        hapticsScope.launch {
            try {
                val vibrator = getVibrator(context) ?: return@launch
                if (!vibrator.hasVibrator()) return@launch

                val effectiveStrength = (actionCfg.intensity * globalIntensity).coerceIn(0.20f, 1.0f)
                val style = actionCfg.style

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val caps = cachedPrimitiveSupport ?: PrimitiveSupport(
                        click = safeSupportsPrimitive(vibrator, VibrationEffect.Composition.PRIMITIVE_CLICK),
                        tick = safeSupportsPrimitive(vibrator, VibrationEffect.Composition.PRIMITIVE_TICK),
                        lowTick = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            safeSupportsPrimitive(vibrator, VibrationEffect.Composition.PRIMITIVE_LOW_TICK),
                        thud = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            safeSupportsPrimitive(vibrator, VibrationEffect.Composition.PRIMITIVE_THUD),
                        quickRise = safeSupportsPrimitive(vibrator, VibrationEffect.Composition.PRIMITIVE_QUICK_RISE),
                        quickFall = safeSupportsPrimitive(vibrator, VibrationEffect.Composition.PRIMITIVE_QUICK_FALL)
                    ).also { cachedPrimitiveSupport = it }

                    if (caps.click || caps.tick) {
                        val clickPrim = if (caps.click) VibrationEffect.Composition.PRIMITIVE_CLICK else VibrationEffect.Composition.PRIMITIVE_TICK
                        val tickPrim = if (caps.tick) VibrationEffect.Composition.PRIMITIVE_TICK else VibrationEffect.Composition.PRIMITIVE_CLICK
                        val lowTickPrim = if (caps.lowTick) VibrationEffect.Composition.PRIMITIVE_LOW_TICK else tickPrim
                        val thudPrim = if (caps.thud) VibrationEffect.Composition.PRIMITIVE_THUD else clickPrim
                        val risePrim = if (caps.quickRise) VibrationEffect.Composition.PRIMITIVE_QUICK_RISE else tickPrim
                        val fallPrim = if (caps.quickFall) VibrationEffect.Composition.PRIMITIVE_QUICK_FALL else lowTickPrim

                        val comp = VibrationEffect.startComposition()
                        when (style) {
                            "velvet_tap" -> {
                                comp.addPrimitive(lowTickPrim, (effectiveStrength * 0.62f).coerceIn(0.18f, 1f))
                                comp.addPrimitive(fallPrim, (effectiveStrength * 0.42f).coerceIn(0.15f, 1f), 8)
                            }
                            "liquid_pop" -> {
                                comp.addPrimitive(risePrim, (effectiveStrength * 0.58f).coerceIn(0.18f, 1f))
                                comp.addPrimitive(tickPrim, (effectiveStrength * 0.84f).coerceIn(0.24f, 1f), 11)
                            }
                            "mechanical" -> {
                                comp.addPrimitive(clickPrim, (effectiveStrength * 0.90f).coerceIn(0.25f, 1f))
                                comp.addPrimitive(tickPrim, (effectiveStrength * 0.65f).coerceIn(0.20f, 1f), 10)
                            }
                            "soft_glass" -> {
                                comp.addPrimitive(lowTickPrim, (effectiveStrength * 0.78f).coerceIn(0.22f, 1f))
                            }
                            "heavy_thud" -> {
                                comp.addPrimitive(thudPrim, (effectiveStrength * 0.96f).coerceIn(0.28f, 1f))
                                comp.addPrimitive(clickPrim, (effectiveStrength * 0.72f).coerceIn(0.22f, 1f), 14)
                            }
                            "double_pulse" -> {
                                comp.addPrimitive(risePrim, (effectiveStrength * 0.72f).coerceIn(0.22f, 1f))
                                comp.addPrimitive(clickPrim, (effectiveStrength * 0.95f).coerceIn(0.28f, 1f), 14)
                            }
                            "sharp_tick" -> {
                                comp.addPrimitive(tickPrim, (effectiveStrength * 0.80f).coerceIn(0.25f, 1f))
                            }
                            else -> { // "crisp"
                                comp.addPrimitive(clickPrim, (effectiveStrength * 0.88f).coerceIn(0.24f, 1f))
                            }
                        }
                        vibrateWithTouchAttributes(vibrator, comp.compose())
                        return@launch
                    }
                }

                // Crafted waveform fallback for API 26-29 or devices without primitives
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val baseAmp = when (style) {
                        "heavy_thud" -> (225 * effectiveStrength).toInt().coerceIn(40, 255)
                        "double_pulse" -> (195 * effectiveStrength).toInt().coerceIn(35, 255)
                        "soft_glass" -> (110 * effectiveStrength).toInt().coerceIn(30, 200)
                        "sharp_tick" -> (135 * effectiveStrength).toInt().coerceIn(45, 225)
                        "mechanical" -> (180 * effectiveStrength).toInt().coerceIn(35, 255)
                        else -> (160 * effectiveStrength).toInt().coerceIn(35, 255)
                    }
                    val effect = when (style) {
                        "mechanical" -> VibrationEffect.createWaveform(
                            longArrayOf(0, 11, 10, 8),
                            intArrayOf(0, baseAmp, 0, (baseAmp * 0.7f).toInt().coerceAtLeast(25)),
                            -1
                        )
                        "double_pulse" -> VibrationEffect.createWaveform(
                            longArrayOf(0, 14, 15, 20),
                            intArrayOf(0, (baseAmp * 0.65f).toInt().coerceAtLeast(25), 0, baseAmp),
                            -1
                        )
                        "heavy_thud" -> VibrationEffect.createWaveform(
                            longArrayOf(0, 22, 12, 14),
                            intArrayOf(0, baseAmp, 0, (baseAmp * 0.75f).toInt().coerceAtLeast(30)),
                            -1
                        )
                        "sharp_tick" -> VibrationEffect.createOneShot(11L, baseAmp)
                        else -> VibrationEffect.createOneShot(14L, baseAmp)
                    }
                    vibrator.vibrate(effect)
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(if (style == "heavy_thud" || style == "double_pulse") 22L else 12L)
                }
            } catch (_: Exception) {}
        }
    }

    private fun vibrateWithTouchAttributes(vibrator: Vibrator, effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = android.os.VibrationAttributes.Builder()
                .setUsage(android.os.VibrationAttributes.USAGE_TOUCH)
                .build()
            vibrator.vibrate(effect, attrs)
        } else {
            vibrator.vibrate(effect)
        }
    }

    private fun safeSupportsPrimitive(vibrator: Vibrator, primitiveId: Int): Boolean {
        return try {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                vibrator.arePrimitivesSupported(primitiveId).firstOrNull() == true
        } catch (_: Throwable) {
            false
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
