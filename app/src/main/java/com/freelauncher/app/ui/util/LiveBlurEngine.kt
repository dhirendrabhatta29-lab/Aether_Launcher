package com.freelauncher.app.ui.util

import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Native Hardware GPU Live Blur Engine for Aether (Samsung OneUI + AOSP Android 12–15).
 *
 * 1. On Samsung OneUI (Galaxy S23 / Android 12–15), SurfaceFlinger disables standard
 *    FLAG_BLUR_BEHIND on CATEGORY_HOME launcher windows. Samsung's own OneUI Home uses
 *    `android.view.SemBlurInfo` (`BLUR_MODE_WINDOW = 0`) + `View.semSetBlurInfo(info)`
 *    on `window.decorView`, which blurs live AND static wallpapers at 120fps on the GPU!
 * 2. On non-Samsung AOSP devices, falls back cleanly to FLAG_BLUR_BEHIND + blurBehindRadius.
 */
object LiveBlurEngine {

    private var semBlurApplied = false
    private var lastAppliedRadiusPx: Int = -1

    fun applyWindowLiveBlur(window: Window, radiusPx: Int) {
        val clamped = radiusPx.coerceIn(0, 180)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (clamped == lastAppliedRadiusPx) return

        try {
            window.setFormat(PixelFormat.TRANSLUCENT)
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

            // 1. Try Samsung OneUI native SemBlurInfo (BLUR_MODE_WINDOW = 0) on decorView
            val semSuccess = applySamsungSemBlur(window.decorView, clamped)
            if (semSuccess) {
                semBlurApplied = true
                lastAppliedRadiusPx = clamped
                // Ensure AOSP blurBehind doesn't double-composite or conflict with SemBlurInfo
                val lp = window.attributes
                if (lp.blurBehindRadius != 0) {
                    lp.blurBehindRadius = 0
                    window.attributes = lp
                }
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.setBackgroundBlurRadius(0)
                return
            }

            // 2. Standard AOSP Android 12+ fallback
            val lp = window.attributes
            if (clamped > 0) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                lp.blurBehindRadius = clamped.coerceAtMost(120)
                window.attributes = lp
                window.setBackgroundBlurRadius(clamped.coerceAtMost(120))
            } else {
                lp.blurBehindRadius = 0
                window.attributes = lp
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.setBackgroundBlurRadius(0)
            }
            lastAppliedRadiusPx = clamped
        } catch (_: Throwable) {
        }
    }

    private fun applySamsungSemBlur(decorView: View, radiusPx: Int): Boolean {
        return try {
            val semBlurInfoClass = Class.forName("android.view.SemBlurInfo")
            val setBlurMethod = View::class.java.getMethod("semSetBlurInfo", semBlurInfoClass)
            if (radiusPx <= 0) {
                setBlurMethod.invoke(decorView, null)
                true
            } else {
                val builderClass = Class.forName("android.view.SemBlurInfo\$Builder")
                // BLUR_MODE_WINDOW = 0 (blurs everything behind the window, including live wallpaper)
                val builder = builderClass.getConstructor(Int::class.javaPrimitiveType).newInstance(0)
                builderClass.getMethod("setRadius", Int::class.javaPrimitiveType).invoke(builder, radiusPx)
                try {
                    // Transparent background tint so turning blur on/off never causes wallpaper brightness flashes
                    builderClass.getMethod("setBackgroundColor", Int::class.javaPrimitiveType)
                        .invoke(builder, 0x00000000)
                } catch (_: Throwable) {}
                val blurInfo = builderClass.getMethod("build").invoke(builder)
                setBlurMethod.invoke(decorView, blurInfo)
                true
            }
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Applies Samsung OneUI real-time GPU canvas blur (BLUR_MODE_CANVAS = 2) to a single view
     * so floating pills (like Search Bars) genuinely blur live scrolling content behind them.
     */
    fun applySamsungCanvasBlur(
        view: View,
        radiusPx: Int,
        cornerRadiusPx: Float,
        tintColorArgb: Int
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return try {
            val semBlurInfoClass = Class.forName("android.view.SemBlurInfo")
            val setBlurMethod = View::class.java.getMethod("semSetBlurInfo", semBlurInfoClass)
            if (radiusPx <= 0) {
                setBlurMethod.invoke(view, null)
                true
            } else {
                val builderClass = Class.forName("android.view.SemBlurInfo\$Builder")
                // BLUR_MODE_CANVAS = 2 (blurs the live UI canvas directly behind this view)
                val builder = builderClass.getConstructor(Int::class.javaPrimitiveType).newInstance(2)
                builderClass.getMethod("setRadius", Int::class.javaPrimitiveType).invoke(builder, radiusPx.coerceIn(16, 180))
                try {
                    builderClass.getMethod("setBackgroundCornerRadius", Float::class.javaPrimitiveType)
                        .invoke(builder, cornerRadiusPx)
                } catch (_: Throwable) {}
                try {
                    builderClass.getMethod("setBackgroundColor", Int::class.javaPrimitiveType)
                        .invoke(builder, tintColorArgb)
                } catch (_: Throwable) {}
                val blurInfo = builderClass.getMethod("build").invoke(builder)
                setBlurMethod.invoke(view, blurInfo)
                true
            }
        } catch (_: Throwable) {
            false
        }
    }
}

/**
 * Real-time GPU live-blur backdrop for search bars & floating docks.
 * Uses Samsung OneUI SemBlurInfo(BLUR_MODE_CANVAS) on Galaxy devices so icons/content
 * scrolling directly underneath are live-blurred on GPU, with a clean frosted fallback on AOSP.
 */
@Composable
fun LiveBlurGlassBackdrop(
    cornerRadius: Dp,
    tintColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    blurRadiusPx: Int = 96
) {
    val density = LocalDensity.current
    val cornerPx = with(density) { cornerRadius.toPx() }
    val supportsSemCanvasBlur = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && try {
            Class.forName("android.view.SemBlurInfo")
            true
        } catch (_: Throwable) {
            false
        }
    }

    Box(modifier = modifier) {
        if (supportsSemCanvasBlur) {
            AndroidView(
                factory = { ctx ->
                    View(ctx).apply {
                        LiveBlurEngine.applySamsungCanvasBlur(this, blurRadiusPx, cornerPx, 0x00000000)
                    }
                },
                update = { view ->
                    LiveBlurEngine.applySamsungCanvasBlur(view, blurRadiusPx, cornerPx, 0x00000000)
                },
                modifier = Modifier.matchParentSize()
            )
        }
        // Rich frosted glass gradient overlay so content beneath is smoothly diffused even inside a single ComposeView surface
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                        colors = listOf(
                            tintColor.copy(alpha = (tintColor.alpha + 0.42f).coerceIn(0.76f, 0.90f)),
                            tintColor.copy(alpha = (tintColor.alpha + 0.34f).coerceIn(0.70f, 0.85f)),
                            tintColor.copy(alpha = (tintColor.alpha + 0.46f).coerceIn(0.80f, 0.92f))
                        )
                    ),
                    shape = RoundedCornerShape(cornerRadius)
                )
        )
    }
}
