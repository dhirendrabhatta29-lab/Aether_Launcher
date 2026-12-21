package com.freelauncher.app.ui.util

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Centralized Material 3 / One UI coherent motion tokens for Aether Launcher.
 * Follows ui-ux-pro-max guidelines: spring physics for spatial motion,
 * exit faster than enter, cancellable state transitions.
 */
object AetherMotion {

    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    const val ENTER_DURATION_MS = 280
    const val EXIT_DURATION_MS = 190
    const val QUICK_DURATION_MS = 150

    fun <T> spatialSpring(
        dampingRatio: Float = 0.88f,
        stiffness: Float = 420f
    ): SpringSpec<T> = spring(dampingRatio = dampingRatio, stiffness = stiffness)

    fun <T> snappySpring(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 560f)

    fun <T> gentleSpring(): SpringSpec<T> =
        spring(dampingRatio = 0.92f, stiffness = 320f)

    fun <T> enterTween(durationMs: Int = ENTER_DURATION_MS): TweenSpec<T> =
        tween(durationMillis = durationMs, easing = EmphasizedDecelerate)

    fun <T> exitTween(durationMs: Int = EXIT_DURATION_MS): TweenSpec<T> =
        tween(durationMillis = durationMs, easing = EmphasizedAccelerate)
}
