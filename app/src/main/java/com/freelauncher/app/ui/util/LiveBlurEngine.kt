package com.freelauncher.app.ui.util

import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.Window
import android.view.WindowManager

/**
 * Rewritten Android 12–15 (API 31+) Hardware GPU Live Blur Engine for Aether.
 *
 * Key Android ViewRootImpl / SurfaceFlinger fix (Samsung OneUI & AOSP):
 * - A pure 0x00000000 transparent windowBackground causes ViewRootImpl to skip
 *   background blur rendering entirely.
 * - Using an imperceptible 0x03000000 (1% alpha) ColorDrawable when blur is active
 *   combined with FLAG_BLUR_BEHIND + lp.blurBehindRadius + window.setBackgroundBlurRadius
 *   forces SurfaceFlinger's GPU Kawase blur pass on both live and static system wallpapers.
 */
object LiveBlurEngine {

    fun applyWindowLiveBlur(window: Window, radiusPx: Int) {
        val clamped = radiusPx.coerceIn(0, 120)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return

        try {
            val lp = window.attributes
            if (clamped > 0) {
                // Non-zero alpha (1%) ensures ViewRootImpl runs the GPU background blur pass
                window.setBackgroundDrawable(ColorDrawable(0x03000000))
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                lp.blurBehindRadius = clamped
                window.attributes = lp
                window.setBackgroundBlurRadius(clamped)
            } else {
                lp.blurBehindRadius = 0
                window.attributes = lp
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.setBackgroundBlurRadius(0)
                window.setBackgroundDrawable(ColorDrawable(0x00000000))
            }
        } catch (_: Throwable) {
        }
    }
}
