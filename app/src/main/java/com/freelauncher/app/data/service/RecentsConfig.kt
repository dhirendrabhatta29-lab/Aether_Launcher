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
    IOS_STACK("ios_stack", "Stacked Deck", "Centered active app with fanned iOS-style left cascade"),
    CAROUSEL("carousel", "Classic Carousel", "Horizontal snapping cards scrolling left through history");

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
    NORMAL("normal", "Normal", "Controlled one-card-per-flick snapping", 1, 460f, 0.88f),
    FAST("fast", "Fast", "Snappy multi-card flicking across recent apps", 4, 820f, 0.90f);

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
    fun getDisplayBoundsPx(context: Context): Pair<Int, Int> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            b.width().coerceAtLeast(1) to b.height().coerceAtLeast(1)
        } else {
            @Suppress("DEPRECATION")
            val dm = DisplayMetrics().also { wm.defaultDisplay.getRealMetrics(it) }
            dm.widthPixels.coerceAtLeast(1) to dm.heightPixels.coerceAtLeast(1)
        }
    }

    fun getDisplayAspectRatio(context: Context): Float {
        val (w, h) = getDisplayBoundsPx(context)
        return w.toFloat() / h.toFloat()
    }

    /**
     * Exact wm-size ratio, scaled larger (~69% screen height, capped at 78% width).
     */
    fun computeCardSize(
        context: Context,
        maxWidth: Dp,
        maxHeight: Dp,
        heightFraction: Float = 0.69f
    ): Pair<Dp, Dp> {
        val ratio = getDisplayAspectRatio(context)
        var cardHeight = maxHeight * heightFraction
        var cardWidth = cardHeight * ratio
        val cappedMaxWidth = maxWidth * 0.78f
        if (cardWidth > cappedMaxWidth) {
            cardWidth = cappedMaxWidth
            cardHeight = cardWidth / ratio
        }
        return cardWidth to cardHeight
    }
}

data class DeckCardTransform(
    val translationXPx: Float,
    val scale: Float,
    val alpha: Float,
    val dimScrimAlpha: Float,
    val headerControlsAlpha: Float,
    val zIndex: Float
)

/**
 * Designed for HorizontalPager(reverseLayout = true):
 *   page 0 = most recent app (centered on top)
 *   page 1, 2, 3... = older apps laid out to the LEFT by reverseLayout = true
 *
 * pageOffset = (pageIndex - currentPage) - currentPageOffsetFraction:
 *   0f   -> centered active card (highest zIndex)
 *   > 0f -> older apps cascading neatly to the LEFT behind the centered card
 *   < 0f -> newer app sweeping in cleanly from the RIGHT
 */
fun computeLeftCascadeDeckTransform(
    pageOffset: Float,
    cardWidthPx: Float,
    pagePitchPx: Float
): DeckCardTransform {
    val absOff = abs(pageOffset)
    val controlsAlpha = (1f - absOff * 2.6f).coerceIn(0f, 1f)
    // Where HorizontalPager(reverseLayout = true) naturally positions this page relative to center
    val naturalX = -pageOffset * pagePitchPx

    return if (pageOffset >= 0f) {
        // Older apps cascade to the LEFT behind the active centered card
        val d = pageOffset.coerceAtMost(3.6f)
        val desiredX = -cardWidthPx * (0.25f * d - 0.022f * d * d)
        val fadeOut = if (pageOffset > 2.8f) {
            (1f - (pageOffset - 2.8f) / 0.8f).coerceIn(0f, 1f)
        } else 1f

        DeckCardTransform(
            translationXPx = desiredX - naturalX,
            scale = (1f - d * 0.082f).coerceAtLeast(0.70f),
            alpha = ((1f - d * 0.12f).coerceAtLeast(0.45f)) * fadeOut,
            dimScrimAlpha = (d * 0.15f).coerceAtMost(0.42f),
            headerControlsAlpha = controlsAlpha,
            zIndex = 20f - d
        )
    } else {
        // Newer app (when scrolled left into history) sweeping cleanly on the RIGHT
        val r = (-pageOffset).coerceAtMost(1.5f)
        val desiredX = r * cardWidthPx * 0.96f
        DeckCardTransform(
            translationXPx = desiredX - naturalX,
            scale = 1f + r * 0.03f,
            alpha = (1f - r * 0.14f).coerceAtLeast(0.80f),
            dimScrimAlpha = 0f,
            headerControlsAlpha = controlsAlpha,
            zIndex = 20f + r
        )
    }
}
