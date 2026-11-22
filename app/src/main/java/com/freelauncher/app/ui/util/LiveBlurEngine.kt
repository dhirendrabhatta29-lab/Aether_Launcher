package com.freelauncher.app.ui.util

import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.Window
import android.view.WindowManager

/**
 * Clean Android 12–15 (API 31+) Hardware GPU Live Blur Engine for Aether.
 *
 * Uses SurfaceFlinger's native FLAG_BLUR_BEHIND + blurBehindRadius on a translucent
 * wallpaper-passthrough window so Samsung OneUI & AOSP blur both static and live
 * system wallpapers directly proportional to radiusPx (0 = sharp, 120 = deep blur)
 * without any conflicting windowBackground tint or inverted slider behavior.
 */
object LiveBlurEngine {

    fun applyWindowLiveBlur(window: Window, radiusPx: Int) {
        val clamped = radiusPx.coerceIn(0, 120)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return

        try {
            window.setFormat(PixelFormat.TRANSLUCENT)
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val lp = window.attributes
            if (clamped > 0) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                lp.blurBehindRadius = clamped
                window.attributes = lp
                // Keep window background blur at 0 so it never conflicts with blurBehindRadius
                window.setBackgroundBlurRadius(0)
            } else {
                lp.blurBehindRadius = 0
                window.attributes = lp
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.setBackgroundBlurRadius(0)
            }
        } catch (_: Throwable) {
        }
    }
}
