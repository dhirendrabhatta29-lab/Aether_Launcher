package com.freelauncher.app.ui.util

import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowManager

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
}
