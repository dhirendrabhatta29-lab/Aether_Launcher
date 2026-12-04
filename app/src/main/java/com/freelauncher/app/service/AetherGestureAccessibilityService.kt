package com.freelauncher.app.service

import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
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
import android.widget.FrameLayout
import com.freelauncher.app.RecentsActivity
import com.freelauncher.app.data.service.GestureBarConfig
import com.freelauncher.app.data.service.GestureBarConfigPrefs
import com.freelauncher.app.data.service.PillColorMode
import com.freelauncher.app.data.service.PrivilegedRecentsManager
import com.freelauncher.app.data.service.RecentsSessionCache
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.hypot

class AetherGestureAccessibilityService : AccessibilityService() {

    companion object {
        private var serviceRef: WeakReference<AetherGestureAccessibilityService>? = null
        @Volatile
        private var currentConfig: GestureBarConfig = GestureBarConfig()

        fun isRunning(): Boolean = serviceRef?.get() != null

        fun updateConfig(config: GestureBarConfig, showZonePreview: Boolean = false) {
            currentConfig = config
            serviceRef?.get()?.applyConfigOnMain(config, showZonePreview)
        }

        fun setZonePreviewVisible(visible: Boolean) {
            serviceRef?.get()?.setPreviewOverlayOnMain(visible)
        }

        fun triggerSplitScreen(): Boolean =
            serviceRef?.get()?.performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN) ?: false
    }

    private lateinit var windowManager: WindowManager
    private var rootContainer: FrameLayout? = null
    private var pillView: View? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private var currentForegroundPkg: String? = null
    private var downX = 0f
    private var downY = 0f
    private var holdAnchorX = 0f
    private var holdAnchorY = 0f
    private var holdScheduled = false
    private var holdTriggered = false
    private var unpinTriggered = false
    private var volUpDown = false
    private var volDownDown = false

    private val hidePreviewRunnable = Runnable {
        setPreviewOverlayOnMain(false)
    }

    private val recentsHoldRunnable = Runnable {
        holdTriggered = true
        holdScheduled = false
        rootContainer?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        captureCurrentAppAndOpenRecents()
    }

    private val unpinRunnable = Runnable {
        if (isScreenPinned()) {
            unpinTriggered = true
            holdScheduled = false
            executeSecureUnpin()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceRef = WeakReference(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        currentConfig = GestureBarConfigPrefs.load(this)
        attachOrRebuildOverlay(currentConfig, showPreview = false)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        attachOrRebuildOverlay(currentConfig, showPreview = false)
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

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        detachOverlay()
        serviceRef?.clear()
        serviceRef = null
        super.onDestroy()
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

    private fun applyConfigOnMain(config: GestureBarConfig, showZonePreview: Boolean) {
        mainHandler.post {
            attachOrRebuildOverlay(config, showZonePreview)
            if (showZonePreview) {
                mainHandler.removeCallbacks(hidePreviewRunnable)
                mainHandler.postDelayed(hidePreviewRunnable, 1600L)
            }
        }
    }

    private fun setPreviewOverlayOnMain(visible: Boolean) {
        mainHandler.post {
            val container = rootContainer ?: return@post
            if (visible) {
                val density = resources.displayMetrics.density
                container.background = GradientDrawable().apply {
                    setColor(Color.argb(72, 110, 185, 255))
                    setStroke((1.5f * density).toInt(), Color.argb(230, 168, 199, 250))
                    cornerRadius = 14f * density
                }
                mainHandler.removeCallbacks(hidePreviewRunnable)
                mainHandler.postDelayed(hidePreviewRunnable, 1600L)
            } else {
                container.background = null
            }
        }
    }

    private fun attachOrRebuildOverlay(config: GestureBarConfig, showPreview: Boolean) {
        detachOverlay()
        if (!config.enabled) return

        val dm = resources.displayMetrics
        val density = dm.density
        val zoneWidthPx = (dm.widthPixels * config.zoneWidthPercent.coerceIn(0.4f, 1.0f)).toInt()
        val zoneHeightPx = (config.zoneHeightDp.coerceIn(16f, 64f) * density).toInt()
        val zoneBottomPx = (config.zoneBottomOffsetDp.coerceIn(0f, 24f) * density).toInt()

        val container = FrameLayout(this).apply {
            isClickable = true
            setOnTouchListener { v, ev -> handleGestureTouch(v, ev) }
        }

        // Visual pill inside the same TYPE_ACCESSIBILITY_OVERLAY window (never triggers system alert notif)
        val pill = View(this).apply {
            visibility = if (config.showPill) View.VISIBLE else View.GONE
            val baseColor = when (config.pillColorMode) {
                PillColorMode.WHITE -> Color.WHITE
                PillColorMode.DARK -> Color.rgb(36, 36, 40)
                PillColorMode.ACCENT -> Color.rgb(168, 199, 250)
            }
            val alphaInt = (config.pillOpacity.coerceIn(0.15f, 1f) * 255).toInt()
            background = GradientDrawable().apply {
                setColor(Color.argb(alphaInt, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor)))
                cornerRadius = 999f
            }
        }

        val pillParams = FrameLayout.LayoutParams(
            (config.pillWidthDp.coerceIn(64f, 180f) * density).toInt(),
            (config.pillThicknessDp.coerceIn(2f, 7f) * density).toInt(),
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply {
            bottomMargin = (config.pillBottomOffsetDp.coerceIn(2f, 20f) * density).toInt()
        }
        container.addView(pill, pillParams)

        val wmParams = WindowManager.LayoutParams(
            zoneWidthPx,
            zoneHeightPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = zoneBottomPx
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        runCatching {
            windowManager.addView(container, wmParams)
            rootContainer = container
            pillView = pill
            if (showPreview) setPreviewOverlayOnMain(true)
        }
    }

    private fun detachOverlay() {
        rootContainer?.let {
            runCatching { windowManager.removeView(it) }
            rootContainer = null
            pillView = null
        }
    }

    private fun isScreenPinned(): Boolean {
        val am = getSystemService(ACTIVITY_SERVICE) as? ActivityManager ?: return false
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    private fun handleGestureTouch(v: View, event: MotionEvent): Boolean {
        val cfg = currentConfig
        val density = resources.displayMetrics.density
        val swipeUpThreshold = cfg.swipeUpThresholdDp.coerceIn(24f, 80f) * density
        val holdDeadzonePx = 12f * density
        val quickSwitchThreshold = 54f * density
        val pinned = isScreenPinned()

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                holdAnchorX = downX
                holdAnchorY = downY
                holdScheduled = false
                holdTriggered = false
                unpinTriggered = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dy = event.rawY - downY

                if (dy < -swipeUpThreshold && !holdTriggered && !unpinTriggered) {
                    if (!holdScheduled) {
                        // Start hold timer ONCE — don't reset on tiny 1px digitizer jitter!
                        holdAnchorX = event.rawX
                        holdAnchorY = event.rawY
                        holdScheduled = true
                        if (pinned) {
                            mainHandler.postDelayed(unpinRunnable, 1000L)
                        } else {
                            mainHandler.postDelayed(recentsHoldRunnable, cfg.recentsHoldDelayMs.coerceIn(100L, 350L))
                        }
                    } else {
                        // Only reset timer if the finger intentionally moved >12dp from the pause anchor
                        val drift = hypot(event.rawX - holdAnchorX, event.rawY - holdAnchorY)
                        if (drift > holdDeadzonePx) {
                            holdAnchorX = event.rawX
                            holdAnchorY = event.rawY
                            mainHandler.removeCallbacks(if (pinned) unpinRunnable else recentsHoldRunnable)
                            mainHandler.postDelayed(
                                if (pinned) unpinRunnable else recentsHoldRunnable,
                                if (pinned) 1000L else cfg.recentsHoldDelayMs.coerceIn(100L, 350L)
                            )
                        }
                    }
                } else if (dy > -swipeUpThreshold * 0.6f && holdScheduled) {
                    holdScheduled = false
                    mainHandler.removeCallbacks(recentsHoldRunnable)
                    mainHandler.removeCallbacks(unpinRunnable)
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                holdScheduled = false
                mainHandler.removeCallbacks(recentsHoldRunnable)
                mainHandler.removeCallbacks(unpinRunnable)
                if (holdTriggered || unpinTriggered || pinned) return true

                val dx = event.rawX - downX
                val dy = event.rawY - downY

                when {
                    dy < -swipeUpThreshold -> {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        captureLiveFrameBeforeHome()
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

    /**
     * Captures a quick live screenshot right as the user swipes Home so the app
     * always has an up-to-date preview later, bounded by a 90ms guard so Home stays instant.
     */
    private fun captureLiveFrameBeforeHome() {
        val pkg = currentForegroundPkg
        if (pkg == null || pkg == packageName || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            return
        }
        var navigated = false
        val fallback = Runnable {
            if (!navigated) {
                navigated = true
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
        }
        mainHandler.postDelayed(fallback, 90L)
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(screenshot: ScreenshotResult) {
                val hw = Bitmap.wrapHardwareBuffer(screenshot.hardwareBuffer, screenshot.colorSpace)
                val sw = hw?.copy(Bitmap.Config.ARGB_8888, false)
                hw?.recycle()
                screenshot.hardwareBuffer.close()
                if (sw != null) RecentsSessionCache.putLiveSnapshot(applicationContext, pkg, sw)
                mainHandler.removeCallbacks(fallback)
                if (!navigated) {
                    navigated = true
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
            }

            override fun onFailure(errorCode: Int) {
                mainHandler.removeCallbacks(fallback)
                if (!navigated) {
                    navigated = true
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
            }
        })
    }

    private fun captureCurrentAppAndOpenRecents() {
        val pkg = currentForegroundPkg
        if (pkg != null && pkg != packageName && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    val hw = Bitmap.wrapHardwareBuffer(screenshot.hardwareBuffer, screenshot.colorSpace)
                    val sw = hw?.copy(Bitmap.Config.ARGB_8888, false)
                    hw?.recycle()
                    screenshot.hardwareBuffer.close()
                    if (sw != null) RecentsSessionCache.putLiveSnapshot(applicationContext, pkg, sw)
                    launchRecents()
                }

                override fun onFailure(errorCode: Int) = launchRecents()
            })
        } else {
            launchRecents()
        }
    }

    private fun launchRecents() {
        val intent = Intent(RecentsActivity.ACTION_OPEN_RECENTS).apply {
            setPackage(packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
        runCatching { startActivity(intent) }
    }

    private fun executeSecureUnpin() {
        rootContainer?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        val requireUnlock = Settings.Secure.getInt(contentResolver, "lock_to_app_exit_locked", 0) == 1
        PrivilegedRecentsManager.stopScreenPinningAsync {
            if (requireUnlock && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                mainHandler.post { performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) }
            }
        }
    }
}
