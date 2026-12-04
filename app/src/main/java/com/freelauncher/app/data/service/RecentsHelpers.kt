package com.freelauncher.app.data.service

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.view.WindowInsets
import android.view.WindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Strips status bar & bottom navigation bar insets from AccessibilityService.takeScreenshot()
 * so Recents cards look like pure, native app windows with no double status bar.
 */
fun cropSystemBarsFromCapture(context: Context, raw: Bitmap): Bitmap {
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    var topInset = 0
    var bottomInset = 0

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val insets = wm.currentWindowMetrics.windowInsets
            .getInsetsIgnoringVisibility(
                WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars()
            )
        topInset = insets.top
        bottomInset = insets.bottom
    } else {
        val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        if (resId > 0) topInset = context.resources.getDimensionPixelSize(resId)
    }

    val safeTop = topInset.coerceIn(0, raw.height / 5)
    val safeHeight = (raw.height - safeTop - bottomInset.coerceIn(0, raw.height / 6))
        .coerceAtLeast(raw.height / 2)

    return runCatching {
        Bitmap.createBitmap(raw, 0, safeTop, raw.width, safeHeight)
    }.getOrDefault(raw)
}

/**
 * Launches [entry] in a compact centered Pop-up View (~74% width x 54% height)
 * instead of fullscreen freeform.
 */
suspend fun openInCompactPopupView(context: Context, entry: RecentTaskEntry): Boolean =
    withContext(Dispatchers.IO) {
        val (screenW, screenH) = DisplayAspectMetrics.getDisplayBoundsPx(context)
        val popW = (screenW * 0.74f).toInt()
        val popH = (screenH * 0.54f).toInt()
        val left = (screenW - popW) / 2
        val top = (screenH - popH) / 2
        val bounds = Rect(left, top, left + popW, top + popH)

        // Ensure freeform resizing is allowed once
        PersistentRootShell.exec(
            "settings put global enable_freeform_support 1; settings put global force_resizable_activities 1",
            1200L
        )

        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(entry.packageName)
            ?.apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                )
            }

        // Primary: ActivityOptions with explicit smaller launchBounds + WINDOWING_MODE_FREEFORM (5)
        val launchedViaOptions = if (launchIntent != null) {
            withContext(Dispatchers.Main) {
                runCatching {
                    val opts = ActivityOptions.makeBasic().apply {
                        launchBounds = bounds
                    }
                    val bundle = opts.toBundle().apply {
                        putInt("android.activity.windowingMode", 5)
                    }
                    context.startActivity(launchIntent, bundle)
                    true
                }.getOrDefault(false)
            }
        } else false

        // Reinforce compact bounds via root for already-running fullscreen tasks on One UI
        val comp = entry.realActivity?.takeIf { it.contains("/") }
            ?: launchIntent?.component?.flattenToShortString()
        if (!launchedViaOptions && comp != null) {
            PersistentRootShell.exec(
                "am start --windowingMode 5 --activity-reorder-to-front -n '${PrivilegedRecentsManager.sanitizeToken(comp)}'",
                1500L
            )
        }
        delay(120L)
        PersistentRootShell.exec(
            "am task resize ${entry.taskId} ${bounds.left} ${bounds.top} ${bounds.right} ${bounds.bottom} 2>/dev/null || true",
            1200L
        )
        true
    }
