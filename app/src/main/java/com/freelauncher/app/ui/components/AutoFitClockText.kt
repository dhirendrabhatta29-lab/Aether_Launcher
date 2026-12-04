package com.freelauncher.app.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

/**
 * Guarantees Home clock text (especially wider Devanagari numerals like १२:३१)
 * ALWAYS stays on a single line and auto-scales cleanly inside its available width.
 */
@Composable
fun AutoFitSingleLineClockText(
    text: String,
    baseFontSize: TextUnit,
    isDevanagari: Boolean,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    // Devanagari glyphs are ~22% wider than Latin numerals
    val initialScale = if (isDevanagari) 0.78f else 1.0f
    var scaleFactor by remember(text, baseFontSize, isDevanagari) {
        mutableFloatStateOf(initialScale)
    }
    var readyToDraw by remember(text, baseFontSize, isDevanagari) {
        mutableFloatStateOf(0f)
    }

    Text(
        text = text,
        color = color,
        style = style.copy(
            fontSize = baseFontSize * scaleFactor,
            lineHeight = baseFontSize * scaleFactor * 1.15f,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        onTextLayout = { result ->
            if ((result.didOverflowWidth || result.lineCount > 1) && scaleFactor > 0.42f) {
                scaleFactor *= 0.90f
            } else {
                readyToDraw = 1f
            }
        },
        modifier = modifier.drawWithContent {
            if (readyToDraw > 0f) drawContent()
        }
    )
}
