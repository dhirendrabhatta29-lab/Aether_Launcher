package com.freelauncher.app.data.service

import android.graphics.Bitmap

/**
 * Holds a fresh in-memory screenshot of the foreground app captured via
 * AccessibilityService.takeScreenshot() right before opening Recents.
 */
object LiveSnapshotCache {
    @Volatile
    var lastForegroundPackage: String? = null

    @Volatile
    var lastForegroundBitmap: Bitmap? = null

    fun clear() {
        val old = lastForegroundBitmap
        lastForegroundBitmap = null
        lastForegroundPackage = null
        try {
            if (old != null && !old.isRecycled) {
                old.recycle()
            }
        } catch (_: Throwable) {}
    }
}
