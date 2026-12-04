package com.freelauncher.app.data.service

import android.content.Context
import android.os.Build
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.compose.ui.unit.Dp
import kotlin.math.abs

enum class RecentsLayoutStyle(
    val id: String,
    val title: String,
    val subtitle: String
) {
    IOS_STACK("ios_stack", "Stacked Deck", "Centered active app with fanned iOS-style depth stack"),
    CAROUSEL("carousel", "Classic Carousel", "Horizontal snapping cards with centered focus");

    companion object {
        // Safely migrates removed styles (grid / vertical_stack) to IOS_STACK
        fun fromId(id: String?): RecentsLayoutStyle =
            entries.firstOrNull { it.id == id } ?: IOS_STACK
    }
}

enum class RecentsScrollSpeed(
    val id: String,
    val title: String,
    val subtitle: String,
    val maxFlingPages: Int,
    val snapStiffness: Float,
    val snapDamping: Float
) {
    NORMAL("normal", "Normal", "Controlled one-card-per-flick snapping", 1, 420f, 0.86f),
    FAST("fast", "Fast", "Snappy multi-card flicking across recent apps", 4, 760f, 0.90f);

    companion object {
        fun fromId(id: String?): RecentsScrollSpeed =
            entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

enum class PillColorMode(val id: String, val label: String) {
    WHITE("white", "Light"),
    DARK("dark", "Dark"),
    ACCENT("accent", "Accent");

    companion object {
        fun fromId(id: String?): PillColorMode =
            entries.firstOrNull { it.id == id } ?: WHITE
    }
}

data class GestureBarConfig(
    val enabled: Boolean = true,
    // Touch capture region (works even when pill is hidden or outside pill width)
    val zoneWidthPercent: Float = 0.78f,   // 0.40f .. 1.00f
    val zoneHeightDp: Float = 32f,         // 16f .. 64f
    val zoneBottomOffsetDp: Float = 0f,    // 0f .. 24f
    val swipeUpThresholdDp: Float = 38f,   // 24f .. 80f
    val recentsHoldDelayMs: Long = 160L,   // 100L .. 350L
    // Visual pill customization
    val showPill: Boolean = true,
    val pillWidthDp: Float = 116f,         // 64f .. 180f
    val pillThicknessDp: Float = 4f,       // 2f .. 7f
    val pillBottomOffsetDp: Float = 8f,    // 3f .. 20f
    val pillOpacity: Float = 0.45f,        // 0.15f .. 1.0f
    val pillColorMode: PillColorMode = PillColorMode.WHITE
)

object GestureBarConfigPrefs {
    private const val PREFS_NAME = "aether_boot_snapshot"

    fun load(context: Context): GestureBarConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaults = GestureBarConfig()
        val enabled = if (prefs.contains("gesture_bar_enabled")) {
            prefs.getBoolean("gesture_bar_enabled", defaults.enabled)
        } else if (prefs.contains("enable_bottom_gesture_bar")) {
            prefs.getBoolean("enable_bottom_gesture_bar", defaults.enabled)
        } else {
            defaults.enabled
        }
        val showPill = if (prefs.contains("gesture_show_pill")) {
            prefs.getBoolean("gesture_show_pill", defaults.showPill)
        } else {
            prefs.getBoolean("show_gesture_bar_pill", defaults.showPill)
        }
        return GestureBarConfig(
            enabled = enabled,
            zoneWidthPercent = prefs.getFloat("gesture_zone_width_pct", defaults.zoneWidthPercent).coerceIn(0.40f, 1.00f),
            zoneHeightDp = prefs.getFloat("gesture_zone_height_dp", defaults.zoneHeightDp).coerceIn(16f, 64f),
            zoneBottomOffsetDp = prefs.getFloat("gesture_zone_bottom_offset_dp", defaults.zoneBottomOffsetDp).coerceIn(0f, 24f),
            swipeUpThresholdDp = prefs.getFloat("gesture_swipe_up_dp", defaults.swipeUpThresholdDp).coerceIn(24f, 80f),
            recentsHoldDelayMs = prefs.getLong("gesture_recents_hold_ms", defaults.recentsHoldDelayMs).coerceIn(100L, 350L),
            showPill = showPill,
            pillWidthDp = prefs.getFloat("gesture_pill_width_dp", defaults.pillWidthDp).coerceIn(64f, 180f),
            pillThicknessDp = prefs.getFloat("gesture_pill_thickness_dp", defaults.pillThicknessDp).coerceIn(2f, 7f),
            pillBottomOffsetDp = prefs.getFloat("gesture_pill_bottom_offset_dp", defaults.pillBottomOffsetDp).coerceIn(3f, 20f),
            pillOpacity = prefs.getFloat("gesture_pill_opacity", defaults.pillOpacity).coerceIn(0.15f, 1.0f),
            pillColorMode = PillColorMode.fromId(prefs.getString("gesture_pill_color_mode", defaults.pillColorMode.id))
        )
    }

    fun save(context: Context, config: GestureBarConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("gesture_bar_enabled", config.enabled)
            .putFloat("gesture_zone_width_pct", config.zoneWidthPercent.coerceIn(0.40f, 1.00f))
            .putFloat("gesture_zone_height_dp", config.zoneHeightDp.coerceIn(16f, 64f))
            .putFloat("gesture_zone_bottom_offset_dp", config.zoneBottomOffsetDp.coerceIn(0f, 24f))
            .putFloat("gesture_swipe_up_dp", config.swipeUpThresholdDp.coerceIn(24f, 80f))
            .putLong("gesture_recents_hold_ms", config.recentsHoldDelayMs.coerceIn(100L, 350L))
            .putBoolean("gesture_show_pill", config.showPill)
            .putFloat("gesture_pill_width_dp", config.pillWidthDp.coerceIn(64f, 180f))
            .putFloat("gesture_pill_thickness_dp", config.pillThicknessDp.coerceIn(2f, 7f))
            .putFloat("gesture_pill_bottom_offset_dp", config.pillBottomOffsetDp.coerceIn(3f, 20f))
            .putFloat("gesture_pill_opacity", config.pillOpacity.coerceIn(0.15f, 1.0f))
            .putString("gesture_pill_color_mode", config.pillColorMode.id)
            .apply()
    }
}

object DisplayAspectMetrics {
    fun getDisplayAspectRatio(context: Context): Float {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            b.width().coerceAtLeast(1).toFloat() / b.height().coerceAtLeast(1).toFloat()
        } else {
            @Suppress("DEPRECATION")
            val dm = DisplayMetrics().also { wm.defaultDisplay.getRealMetrics(it) }
            dm.widthPixels.coerceAtLeast(1).toFloat() / dm.heightPixels.coerceAtLeast(1).toFloat()
        }
    }

    fun computeCardSize(
        context: Context,
        maxWidth: Dp,
        maxHeight: Dp,
        heightFraction: Float = 0.62f
    ): Pair<Dp, Dp> {
        val ratio = getDisplayAspectRatio(context)
        var cardHeight = maxHeight * heightFraction
        var cardWidth = cardHeight * ratio
        if (cardWidth > maxWidth) {
            cardWidth = maxWidth
            cardHeight = cardWidth / ratio
        }
        return cardWidth to cardHeight
    }
}

data class DeckCardTransform(
    val translationXFraction: Float,
    val scale: Float,
    val alpha: Float,
    val dimScrimAlpha: Float,
    val headerControlsAlpha: Float,
    val zIndex: Float
)

/**
 * Pure math meant to be called inside Modifier.graphicsLayer {} (zero recompositions during scroll).
 * pageOffset = (pageIndex - currentPage) - currentPageOffsetFraction:
 *   0f   -> centered active card
 *  < 0f  -> older cards fanned behind to the left
 *  > 0f  -> newer card sweeping in from the right
 */
fun computeIosDeckTransform(pageOffset: Float): DeckCardTransform {
    val absOff = abs(pageOffset)
    val controlsAlpha = (1f - absOff * 2.4f).coerceIn(0f, 1f)

    return if (pageOffset < 0f) {
        val depth = absOff.coerceAtMost(3.2f)
        DeckCardTransform(
            translationXFraction = -pageOffset * 0.64f, // pulls left cards neatly behind centered card
            scale = (1f - depth * 0.085f).coerceAtLeast(0.72f),
            alpha = (1f - depth * 0.14f).coerceAtLeast(0.45f),
            dimScrimAlpha = (depth * 0.16f).coerceAtMost(0.42f),
            headerControlsAlpha = controlsAlpha,
            zIndex = 10f - depth
        )
    } else {
        val rightDepth = pageOffset.coerceAtMost(1.5f)
        DeckCardTransform(
            translationXFraction = -pageOffset * 0.08f,
            scale = 1f + rightDepth * 0.025f,
            alpha = (1f - rightDepth * 0.12f).coerceAtLeast(0.80f),
            dimScrimAlpha = 0f,
            headerControlsAlpha = controlsAlpha,
            zIndex = 10f + rightDepth
        )
    }
}
