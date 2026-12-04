package com.freelauncher.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import com.freelauncher.app.MainActivity
import com.freelauncher.app.RecentsActivity
import com.freelauncher.app.data.service.PrivilegedRecentsManager
import com.freelauncher.app.ui.util.LauncherHaptics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Optional lightweight bottom-edge gesture bar overlay (`SYSTEM_ALERT_WINDOW`)
 * allowing independent Home, Recents (swipe-up & hold >180ms), and Quick-Switch
 * (swipe left/right) navigation without One UI Home / stock Quickstep.
 */
class GestureBarService : Service() {

    companion object {
        const val EXTRA_SHOW_PILL = "show_pill"
        const val EXTRA_SENSITIVITY = "sensitivity"

        fun syncService(context: Context, enabled: Boolean, showPill: Boolean, sensitivity: Float) {
            if (enabled && (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context))) {
                val intent = Intent(context, GestureBarService::class.java).apply {
                    putExtra(EXTRA_SHOW_PILL, showPill)
                    putExtra(EXTRA_SENSITIVITY, sensitivity)
                }
                context.startService(intent)
            } else {
                context.stopService(Intent(context, GestureBarService::class.java))
            }
        }
    }

    private var windowManager: WindowManager? = null
    private var rootView: FrameLayout? = null
    private var pillView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var showPill: Boolean = true
    private var sensitivity: Float = 1.0f
    private var quickSwitchIndex: Int = 1

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager
        val prefs = getSharedPreferences("aether_boot_snapshot", Context.MODE_PRIVATE)
        showPill = prefs.getBoolean("show_gesture_bar_pill", true)
        sensitivity = prefs.getFloat("gesture_bar_sensitivity", 1.0f).coerceIn(0.6f, 1.5f)
        attachOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null) {
            showPill = intent.getBooleanExtra(EXTRA_SHOW_PILL, showPill)
            sensitivity = intent.getFloatExtra(EXTRA_SENSITIVITY, sensitivity).coerceIn(0.6f, 1.5f)
            updateOverlayAppearance()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        try {
            if (rootView != null) {
                windowManager?.removeViewImmediate(rootView)
            }
        } catch (_: Throwable) {}
        rootView = null
        pillView = null
        super.onDestroy()
    }

    private fun dpToPx(dp: Float): Int = (dp * resources.displayMetrics.density).toInt().coerceAtLeast(1)

    private fun attachOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        val wm = windowManager ?: return
        val container = FrameLayout(this)

        val indicator = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(4f).toFloat()
                setColor(Color.argb(175, 255, 255, 255))
            }
        }
        val pillParams = FrameLayout.LayoutParams(dpToPx(112f), dpToPx(4f)).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = dpToPx(7f)
        }
        container.addView(indicator, pillParams)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val lp = WindowManager.LayoutParams(
            dpToPx(168f),
            dpToPx(24f * sensitivity),
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        }

        container.setOnTouchListener(createGestureTouchListener())
        rootView = container
        pillView = indicator
        layoutParams = lp
        updateOverlayAppearance()
        try {
            wm.addView(container, lp)
        } catch (_: Throwable) {
            stopSelf()
        }
    }

    private fun updateOverlayAppearance() {
        pillView?.visibility = if (showPill) View.VISIBLE else View.INVISIBLE
        val lp = layoutParams ?: return
        lp.height = dpToPx(24f * sensitivity)
        try {
            if (rootView != null) {
                windowManager?.updateViewLayout(rootView, lp)
            }
        } catch (_: Throwable) {}
    }

    private fun createGestureTouchListener(): View.OnTouchListener {
        var downX = 0f
        var downY = 0f
        var gestureHandled = false
        var recentsHoldPosted = false

        val holdRunnable = Runnable {
            if (!gestureHandled) {
                gestureHandled = true
                LauncherHaptics.playLongPress(this)
                openRecents()
            }
        }

        return View.OnTouchListener { _, event ->
            val upThreshold = dpToPx(44f / sensitivity).toFloat()
            val sideThreshold = dpToPx(42f / sensitivity).toFloat()

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    gestureHandled = false
                    recentsHoldPosted = false
                    mainHandler.removeCallbacks(holdRunnable)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (gestureHandled) return@OnTouchListener true
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY

                    // Swipe left / right along the pill -> quick-switch recent tasks
                    if (abs(dx) > sideThreshold && abs(dx) > abs(dy) * 1.4f) {
                        mainHandler.removeCallbacks(holdRunnable)
                        gestureHandled = true
                        LauncherHaptics.playTick(this)
                        quickSwitchTask(forward = dx < 0f)
                        return@OnTouchListener true
                    }

                    // Swipe up and hold (>180ms pause) -> open Recents
                    if (dy < -upThreshold) {
                        if (!recentsHoldPosted) {
                            recentsHoldPosted = true
                            mainHandler.postDelayed(holdRunnable, 190L)
                        }
                    } else if (recentsHoldPosted) {
                        recentsHoldPosted = false
                        mainHandler.removeCallbacks(holdRunnable)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(holdRunnable)
                    if (!gestureHandled) {
                        val dy = event.rawY - downY
                        if (dy < -upThreshold) {
                            gestureHandled = true
                            LauncherHaptics.playClick(this)
                            goHome()
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun goHome() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
            )
        } catch (_: Throwable) {}
    }

    private fun openRecents() {
        try {
            startActivity(
                Intent(RecentsActivity.ACTION_OPEN_RECENTS).apply {
                    setPackage(packageName)
                    putExtra(RecentsActivity.EXTRA_FROM_INSIDE_APP, true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        } catch (_: Throwable) {}
    }

    private fun quickSwitchTask(forward: Boolean) {
        serviceScope.launch {
            val tasks = PrivilegedRecentsManager.fetchRecentTasks(this@GestureBarService, maxTasks = 6)
            if (tasks.isEmpty()) return@launch
            val idx = if (forward) {
                quickSwitchIndex.coerceIn(0, tasks.lastIndex)
            } else {
                (quickSwitchIndex - 1).coerceIn(0, tasks.lastIndex)
            }
            val target = tasks[idx]
            quickSwitchIndex = if (idx + 1 < tasks.size) idx + 1 else 0
            PrivilegedRecentsManager.switchToTask(this@GestureBarService, target)
            PrivilegedRecentsManager.releaseBitmaps(tasks)
        }
    }
}
