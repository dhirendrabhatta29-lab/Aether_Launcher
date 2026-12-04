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
    CAROUSEL("carousel", "Classic Carousel", "Horizontal snapping cards with centered focus"),
    GRID("grid", "Compact Grid", "2-column overview to switch between 4–6 apps at once"),
    VERTICAL_STACK("vertical_stack", "Vertical Stack", "One-handed vertical overlapping card deck");

    companion object {
        fun fromId(id: String?): RecentsLayoutStyle =
            entries.firstOrNull { it.id == id } ?: IOS_STACK
    }
}

/**
 * Returns exact physical display width / height ratio (matches `adb shell wm size`).
 */
object DisplayAspectMetrics {
    fun getDisplayAspectRatio(context: Context): Float {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            val w = bounds.width().coerceAtLeast(1)
            val h = bounds.height().coerceAtLeast(1)
            w.toFloat() / h.toFloat()
        } else {
            @Suppress("DEPRECATION")
            val dm = DisplayMetrics().also { wm.defaultDisplay.getRealMetrics(it) }
            val w = dm.widthPixels.coerceAtLeast(1)
            val h = dm.heightPixels.coerceAtLeast(1)
            w.toFloat() / h.toFloat()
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
    val zIndex: Float
)

fun computeIosDeckTransform(pageOffset: Float): DeckCardTransform {
    return when {
        pageOffset < 0f -> {
            val depth = abs(pageOffset).coerceAtMost(3.5f)
            DeckCardTransform(
                translationXFraction = pageOffset * 0.62f,
                scale = (1f - depth * 0.085f).coerceAtLeast(0.72f),
                alpha = (1f - depth * 0.14f).coerceAtLeast(0.45f),
                dimScrimAlpha = (depth * 0.16f).coerceAtMost(0.45f),
                zIndex = 10f - depth
            )
        }
        else -> {
            val rightDepth = pageOffset.coerceAtMost(1.5f)
            DeckCardTransform(
                translationXFraction = pageOffset * 0.12f,
                scale = 1f + rightDepth * 0.03f,
                alpha = (1f - rightDepth * 0.10f).coerceAtLeast(0.82f),
                dimScrimAlpha = 0f,
                zIndex = 10f + rightDepth
            )
        }
    }
}
