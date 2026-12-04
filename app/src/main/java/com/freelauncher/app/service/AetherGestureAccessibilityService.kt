package com.freelauncher.app.service

import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.freelauncher.app.RecentsActivity
import com.freelauncher.app.data.service.LiveSnapshotCache
import com.freelauncher.app.data.service.PrivilegedRecentsManager
import java.lang.ref.WeakReference
import kotlin.math.abs

/**
 * AccessibilityService providing bottom-edge Home, Recents (with live takeScreenshot),
 * Quick-Switch, Split Screen global action, and Screen Pinning unpinning even when
 * One UI Home (com.sec.android.app.launcher) is disabled.
 */
class AetherGestureAccessibilityService : AccessibilityService() {

    companion object {
        private var serviceRef: WeakReference<AetherGestureAccessibilityService>? = null

        fun isServiceConnected(): Boolean = serviceRef?.get() != null

        fun triggerSplitScreen(): Boolean {
            val service = serviceRef?.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
        }
    }

    private lateinit var windowManager: WindowManager
    private var gestureStrip: View? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private var downX = 0f
    private var downY = 0f
    private var holdTriggered = false
    private var unpinTriggered = false
    private var currentForegroundPkg: String? = null
    private var volUpDown = false
    private var volDownDown = false

    private val recentsHoldRunnable = Runnable {
        if (!isScreenPinned()) {
            holdTriggered = true
            gestureStrip?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            captureAndOpenRecents()
        }
    }

    private val unpinRunnable = Runnable {
        if (isScreenPinned()) {
            unpinTriggered = true
            executeSecureUnpin()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceRef = WeakReference(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        attachBottomGestureStrip()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString() ?: return
            if (pkg != packageName && pkg != "com.android.systemui") {
                currentForegroundPkg = pkg
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        detachBottomGestureStrip()
        attachBottomGestureStrip()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        serviceRef?.clear()
        serviceRef = null
        detachBottomGestureStrip()
        super.onDestroy()
    }

    private fun isScreenPinned(): Boolean {
        val am = getSystemService(ACTIVITY_SERVICE) as? ActivityManager ?: return false
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    private fun executeSecureUnpin() {
        gestureStrip?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        val requireUnlock = Settings.Secure.getInt(
            contentResolver,
            "lock_to_app_exit_locked",
            0
        ) == 1

        PrivilegedRecentsManager.stopScreenPinningAsync {
            if (requireUnlock && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                mainHandler.post {
                    performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                }
            }
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!isScreenPinned()) return false
        val isDown = event.action == KeyEvent.ACTION_DOWN

        when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> volUpDown = isDown
            KeyEvent.KEYCODE_VOLUME_DOWN -> volDownDown = isDown
            else -> return false
        }

        if (volUpDown && volDownDown) {
            mainHandler.removeCallbacks(unpinRunnable)
            mainHandler.postDelayed(unpinRunnable, 1000L)
            return true
        } else {
            mainHandler.removeCallbacks(unpinRunnable)
        }
        return false
    }

    private fun attachBottomGestureStrip() {
        if (gestureStrip != null) return
        val density = resources.displayMetrics.density
        val stripHeightPx = (24 * density).toInt().coerceAtLeast(1)
        val stripWidthPx = (resources.displayMetrics.widthPixels * 0.55f).toInt().coerceAtLeast(1)

        val view = View(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setOnTouchListener { v, event -> handleGestureTouch(v, event) }
        }

        val params = WindowManager.LayoutParams(
            stripWidthPx,
            stripHeightPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        try {
            windowManager.addView(view, params)
            gestureStrip = view
        } catch (_: Throwable) {}
    }

    private fun detachBottomGestureStrip() {
        gestureStrip?.let {
            runCatching { windowManager.removeView(it) }
            gestureStrip = null
        }
    }

    private fun handleGestureTouch(v: View, event: MotionEvent): Boolean {
        val density = resources.displayMetrics.density
        val swipeUpThreshold = 42 * density
        val quickSwitchThreshold = 56 * density
        val pinned = isScreenPinned()

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                holdTriggered = false
                unpinTriggered = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downX
                val dy = event.rawY - downY

                if (pinned) {
                    // When pinned, only intentional Swipe Up & Hold (1000ms) can unpin
                    if (dy < -swipeUpThreshold && !unpinTriggered) {
                        mainHandler.removeCallbacks(unpinRunnable)
                        mainHandler.postDelayed(unpinRunnable, 1000L)
                    } else if (dy >= -swipeUpThreshold) {
                        mainHandler.removeCallbacks(unpinRunnable)
                    }
                    return true
                }

                if (dy < -swipeUpThreshold && !holdTriggered) {
                    mainHandler.removeCallbacks(recentsHoldRunnable)
                    mainHandler.postDelayed(recentsHoldRunnable, 175L)
                } else if (dy >= -swipeUpThreshold) {
                    mainHandler.removeCallbacks(recentsHoldRunnable)
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                mainHandler.removeCallbacks(recentsHoldRunnable)
                mainHandler.removeCallbacks(unpinRunnable)
                if (pinned || holdTriggered || unpinTriggered) return true

                val dx = event.rawX - downX
                val dy = event.rawY - downY

                when {
                    dy < -swipeUpThreshold -> {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    }
                    abs(dx) > quickSwitchThreshold && abs(dy) < swipeUpThreshold -> {
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        PrivilegedRecentsManager.quickSwitchAsync(
                            context = this,
                            direction = if (dx > 0) 1 else -1,
                            currentPkg = currentForegroundPkg
                        )
                    }
                }
                return true
            }
        }
        return false
    }

    private fun captureAndOpenRecents() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        val hwBitmap = Bitmap.wrapHardwareBuffer(
                            screenshot.hardwareBuffer,
                            screenshot.colorSpace
                        )
                        val swBitmap = hwBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                        hwBitmap?.recycle()
                        screenshot.hardwareBuffer.close()

                        LiveSnapshotCache.clear()
                        LiveSnapshotCache.lastForegroundPackage = currentForegroundPkg
                        LiveSnapshotCache.lastForegroundBitmap = swBitmap
                        launchRecentsActivity()
                    }

                    override fun onFailure(errorCode: Int) {
                        launchRecentsActivity()
                    }
                }
            )
        } else {
            launchRecentsActivity()
        }
    }

    private fun launchRecentsActivity() {
        val intent = Intent(RecentsActivity.ACTION_OPEN_RECENTS).apply {
            setPackage(packageName)
            putExtra(RecentsActivity.EXTRA_FROM_INSIDE_APP, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
        try {
            startActivity(intent)
        } catch (_: Throwable) {}
    }
}
