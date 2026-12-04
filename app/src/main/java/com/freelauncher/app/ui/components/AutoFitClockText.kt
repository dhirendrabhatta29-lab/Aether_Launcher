package com.freelauncher.app.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/**
 * Synchronously measures Devanagari/Latin clock text BEFORE drawing.
 * Zero invisible frames (no readyToDraw gate), zero wrapping of the 4th minute digit.
 */
@Composable
fun AutoFitSingleLineClockText(
    text: String,
    baseFontSize: TextUnit,
    isDevanagari: Boolean,
    style: TextStyle,
    color: Color,
    alignment: Alignment = Alignment.Center,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val fallbackMaxWidthPx = with(density) { (configuration.screenWidthDp.dp - 32.dp).roundToPx().coerceAtLeast(1) }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = alignment
    ) {
        val maxWidthPx = if (constraints.hasBoundedWidth) {
            with(density) { maxWidth.roundToPx().coerceAtLeast(1) }
        } else {
            fallbackMaxWidthPx
        }

        val fittedFontSize = remember(text, baseFontSize, isDevanagari, style, maxWidthPx) {
            var scale = if (isDevanagari) 0.84f else 1.0f
            var candidate = baseFontSize * scale
            // Shrink deterministically until single-line width fits inside available box
            while (scale > 0.40f) {
                val measured = textMeasurer.measure(
                    text = text,
                    style = style.copy(
                        fontSize = candidate,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    softWrap = false,
                    constraints = Constraints(maxWidth = Int.MAX_VALUE)
                )
                if (measured.size.width <= maxWidthPx * 0.96f) break
                scale -= 0.04f
                candidate = baseFontSize * scale
            }
            candidate
        }

        Text(
            text = text,
            color = color,
            style = style.copy(
                fontSize = fittedFontSize,
                lineHeight = fittedFontSize * 1.12f,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible
        )
    }
}
