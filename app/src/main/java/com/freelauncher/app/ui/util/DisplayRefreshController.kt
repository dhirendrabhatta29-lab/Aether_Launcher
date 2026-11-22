package com.freelauncher.app.ui.util

import android.os.Build
import android.view.View
import android.view.Window

enum class RefreshTier(val hz: Float) {
    IDLE_24(24f),
    TYPING_SCRIBBLE_60(60f),
    SCROLL_NAV_120(120f)
}

/**
 * Adaptive LTPO Display Refresh Rate Controller for Samsung Galaxy S23 (24–120Hz).
 * - 24Hz when idling on Home Screen clock
 * - 60Hz when typing or scribbling
 * - 120Hz when scrolling lists or navigating between pages
 */
object DisplayRefreshController {

    private var lastAppliedHz: Float = -1f

    fun applyTier(window: Window?, view: View?, tier: RefreshTier) {
        val targetHz = tier.hz
        if (lastAppliedHz == targetHz) return
        lastAppliedHz = targetHz

        try {
            if (Build.VERSION.SDK_INT >= 35 && view != null) {
                view.requestedFrameRate = targetHz
            }
            if (window != null) {
                val lp = window.attributes
                if (lp.preferredRefreshRate != targetHz) {
                    lp.preferredRefreshRate = targetHz
                    window.attributes = lp
                }
            }
        } catch (_: Throwable) {
        }
    }
}
