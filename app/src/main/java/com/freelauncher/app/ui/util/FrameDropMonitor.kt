package com.freelauncher.app.ui.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Adaptive frame-drop monitor & diagnostics (#13).
 * Tracks 60-frame scroll windows; after 2 consecutive windows with >=40% late frames,
 * sets `effectsReduced = true` temporarily (without overwriting user settings).
 * After 4 smooth windows (<=15% late) or 30s idle, restores full decorative effects.
 */
object FrameDropMonitor {

    private const val WINDOW_SIZE = 60
    private const val LATE_RATIO_TRIGGER = 0.40f
    private const val SMOOTH_RATIO_RESTORE = 0.15f
    private const val BAD_WINDOWS_TO_REDUCE = 2
    private const val GOOD_WINDOWS_TO_RESTORE = 4
    private const val IDLE_RESET_MS = 30_000L

    data class FrameSample(
        val meanMs: Float = 0f,
        val p95Ms: Float = 0f,
        val lateCount: Int = 0,
        val totalFrames: Int = 0,
        val effectsReduced: Boolean = false
    )

    private val frameTimesMs = FloatArray(WINDOW_SIZE)
    private var frameIdx = 0
    private var badWindows = 0
    private var goodWindows = 0
    private var lastFrameTimestampMs = 0L

    private val _sample = MutableStateFlow(FrameSample())
    val sample: StateFlow<FrameSample> = _sample.asStateFlow()

    @Volatile
    var autoOptimizeEnabled: Boolean = true

    fun recordFrameDurationMs(durationMs: Float, targetRefreshHz: Float = 60f) {
        if (!autoOptimizeEnabled) {
            if (_sample.value.effectsReduced) {
                _sample.value = _sample.value.copy(effectsReduced = false)
            }
            return
        }
        val now = System.currentTimeMillis()
        if (lastFrameTimestampMs > 0L && now - lastFrameTimestampMs > IDLE_RESET_MS) {
            badWindows = 0
            goodWindows = 0
            frameIdx = 0
            if (_sample.value.effectsReduced) {
                _sample.value = _sample.value.copy(effectsReduced = false)
            }
        }
        lastFrameTimestampMs = now

        frameTimesMs[frameIdx++] = durationMs.coerceAtLeast(0f)
        if (frameIdx < WINDOW_SIZE) return
        frameIdx = 0

        val budgetMs = (1000f / targetRefreshHz.coerceAtLeast(30f))
        val sorted = frameTimesMs.copyOf().apply { sort() }
        val mean = sorted.average().toFloat()
        val p95 = sorted[((WINDOW_SIZE - 1) * 0.95f).roundToInt()]
        val lateCount = sorted.count { it > budgetMs }
        val lateRatio = lateCount.toFloat() / WINDOW_SIZE.toFloat()

        var reduced = _sample.value.effectsReduced
        if (lateRatio >= LATE_RATIO_TRIGGER) {
            badWindows++
            goodWindows = 0
            if (badWindows >= BAD_WINDOWS_TO_REDUCE) reduced = true
        } else if (lateRatio <= SMOOTH_RATIO_RESTORE) {
            goodWindows++
            badWindows = 0
            if (goodWindows >= GOOD_WINDOWS_TO_RESTORE) reduced = false
        }

        _sample.value = FrameSample(
            meanMs = mean,
            p95Ms = p95,
            lateCount = lateCount,
            totalFrames = WINDOW_SIZE,
            effectsReduced = reduced
        )
    }

    fun reset() {
        frameIdx = 0
        badWindows = 0
        goodWindows = 0
        _sample.value = FrameSample()
    }
}
