package com.freelauncher.app.ui.components

import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Wraps root Settings content when a submenu/sheet is open:
 * blurs (34.dp on API 31+) and dims (0.18f alpha) the underlying menu so text never bleeds through.
 */
@Composable
fun SettingsParentBlurContainer(
    isSubmenuOpen: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val blurRadius by animateDpAsState(
        targetValue = if (isSubmenuOpen) 34.dp else 0.dp,
        animationSpec = tween(220),
        label = "parentBlur"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (isSubmenuOpen) 0.18f else 1f,
        animationSpec = tween(220),
        label = "parentAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > 0.dp) {
                    Modifier.blur(blurRadius)
                } else {
                    Modifier
                }
            )
            .alpha(contentAlpha),
        content = content
    )
}

/**
 * Dense, dimmed full-screen backdrop for every Settings submenu route / overlay.
 */
@Composable
fun SettingsSubmenuSurface(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val denseBackdrop = Brush.verticalGradient(
        colors = listOf(
            Color(0xF20D0D0F),
            Color(0xF50A0A0C),
            Color(0xFA070709)
        )
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(denseBackdrop),
        content = content
    )
}
