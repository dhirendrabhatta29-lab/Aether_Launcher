package com.freelauncher.app.data.service

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.compositionContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class RecentsOverlayHost(
    private val serviceContext: Context,
    private val windowManager: WindowManager
) {
    private var rootFrame: FrameLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var recomposer: Recomposer? = null
    private var recomposerJob: Job? = null

    val isShowing: Boolean get() = rootFrame != null

    fun show(
        onBackPressed: () -> Boolean,
        content: @Composable (updateBlurRadius: (Int) -> Unit, dismiss: () -> Unit) -> Unit
    ) {
        if (rootFrame != null) return

        val owner = OverlayLifecycleOwner()
        val uiContext = AndroidUiDispatcher.CurrentThread
        val comp = Recomposer(uiContext)
        val job = CoroutineScope(uiContext).launch { comp.runRecomposeAndApplyChanges() }

        val container = object : FrameLayout(serviceContext) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    if (!onBackPressed()) dismiss()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }

        val composeView = ComposeView(serviceContext).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            compositionContext = comp
            setContent {
                content({ radius -> setWindowBlurRadius(radius) }, ::dismiss)
            }
        }
        container.addView(composeView)

        owner.attachTo(container)
        owner.moveToResumed()

        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or
            WindowManager.LayoutParams.FLAG_DIM_BEHIND or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) WindowManager.LayoutParams.FLAG_BLUR_BEHIND else 0)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            dimAmount = 0.34f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = 64
            }
        }

        runCatching {
            windowManager.addView(container, params)
            rootFrame = container
            layoutParams = params
            lifecycleOwner = owner
            recomposer = comp
            recomposerJob = job
        }.onFailure {
            job.cancel()
            comp.cancel()
            owner.destroy()
        }
    }

    fun setWindowBlurRadius(radiusPx: Int, dim: Float = if (radiusPx > 80) 0.62f else 0.34f) {
        val frame = rootFrame ?: return
        val params = layoutParams ?: return
        params.dimAmount = dim
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.blurBehindRadius = radiusPx.coerceIn(0, 140)
        }
        runCatching { windowManager.updateViewLayout(frame, params) }
    }

    fun dismiss() {
        val frame = rootFrame ?: return
        rootFrame = null
        layoutParams = null
        runCatching { windowManager.removeView(frame) }
        recomposer?.cancel()
        recomposerJob?.cancel()
        lifecycleOwner?.destroy()
        recomposer = null
        recomposerJob = null
        lifecycleOwner = null
        EphemeralForegroundPreview.clear()
    }

    private class OverlayLifecycleOwner :
        LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
        private val registry = LifecycleRegistry(this)
        private val savedController = SavedStateRegistryController.create(this)
        override val viewModelStore = ViewModelStore()
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = savedController.savedStateRegistry

        init {
            savedController.performRestore(Bundle())
            registry.currentState = Lifecycle.State.CREATED
        }

        fun attachTo(view: FrameLayout) {
            view.setViewTreeLifecycleOwner(this)
            view.setViewTreeSavedStateRegistryOwner(this)
            view.setViewTreeViewModelStoreOwner(this)
        }

        fun moveToResumed() {
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun destroy() {
            registry.currentState = Lifecycle.State.DESTROYED
            viewModelStore.clear()
        }
    }
}
