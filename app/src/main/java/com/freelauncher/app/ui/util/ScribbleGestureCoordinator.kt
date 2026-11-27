package com.freelauncher.app.ui.util

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

data class ScribblePoint(
    val x: Float,
    val y: Float,
    val timestamp: Long = System.currentTimeMillis(),
    val pressure: Float = 0.5f,
    val tilt: Float = 0f
)

data class ScribbleStroke(
    val points: List<ScribblePoint>,
    val id: String = java.util.UUID.randomUUID().toString()
)

enum class ScribbleBrushType(val id: String, val displayName: String, val description: String) {
    FOUNTAIN_PEN("fountain_pen", "Fountain Pen", "Velocity-sensitive dynamic taper & calligraphic tip"),
    GRAPHITE_PENCIL("graphite_pencil", "Apple Pencil Graphite", "Textured organic graphite stroke with pressure shading"),
    MONOLINE("monoline", "Monoline Technical", "Crisp uniform vector curve with streamlined stabilization"),
    MARKER_CHISEL("marker_chisel", "Chisel Marker", "Angled broad-edge stroke with directional thickness"),
    WATERCOLOR_GLOW("watercolor_glow", "Neon / Liquid Ink", "Luminous multi-layered core with soft outer bloom");

    companion object {
        fun fromId(id: String): ScribbleBrushType {
            return entries.find { it.id == id || it.name.equals(id, ignoreCase = true) } ?: FOUNTAIN_PEN
        }
    }
}

data class ScribbleTunerConfig(
    val brushType: ScribbleBrushType = ScribbleBrushType.FOUNTAIN_PEN,
    val baseSizeDp: Float = 5.5f,
    val streamlineSmoothing: Float = 0.65f, // 0f..1f Apple Pencil streamline stabilization
    val taperStrength: Float = 0.70f,       // 0f..1f dynamic start/end & velocity taper
    val opacity: Float = 0.95f,
    val glowIntensity: Float = 0.35f,
    val fadeOutTail: Boolean = true,        // Comet-tail fade while drawing
    val smartSwipeFilter: Boolean = true    // Suppress ugly accidental lines when just swiping
)

enum class GesturalAction {
    NONE,
    SWIPE_UP,
    SWIPE_DOWN,
    SWIPE_LEFT,
    SWIPE_RIGHT,
    HANDWRITING_STROKE
}

object ScribbleGestureCoordinator {

    /**
     * Evaluates a live in-progress touch movement path to determine if it looks like a fast
     * directional navigation swipe rather than an intentional letter stroke.
     * Used by Smart Swipe Filter ("Magic Swipe") to avoid drawing ugly lines while swiping.
     */
    fun isLikelyNavigationSwipeInProgress(
        points: List<ScribblePoint>,
        smartFilterEnabled: Boolean = true
    ): Boolean {
        if (!smartFilterEnabled || points.size < 2) return false
        val start = points.first()
        val end = points.last()
        val deltaX = end.x - start.x
        val deltaY = end.y - start.y
        val totalDistance = hypot(deltaX, deltaY)
        val durationMs = (end.timestamp - start.timestamp).coerceAtLeast(1L)
        val velocity = totalDistance / durationMs // px per ms

        var pathLength = 0f
        var sharpTurns = 0
        var prevAngle: Float? = null

        for (i in 1 until points.size) {
            val p1 = points[i - 1]
            val p2 = points[i]
            val dx = p2.x - p1.x
            val dy = p2.y - p1.y
            val seg = hypot(dx, dy)
            pathLength += seg
            if (seg > 10f) {
                val angle = atan2(dy, dx)
                if (prevAngle != null) {
                    var diff = abs(angle - prevAngle)
                    if (diff > Math.PI) diff = (2 * Math.PI - diff).toFloat()
                    if (diff > Math.PI / 3.5) {
                        sharpTurns++
                    }
                }
                prevAngle = angle
            }
        }

        val straightness = if (pathLength > 0f) totalDistance / pathLength else 1f
        val isStronglyAxisAligned = abs(deltaX) > abs(deltaY) * 1.35f || abs(deltaY) > abs(deltaX) * 1.35f

        // During the first ~140ms or < 180px of a fast straight gesture, hold ink until the user
        // either slows down or makes a curve/turn characteristic of handwriting.
        if (sharpTurns == 0 && straightness > 0.88f) {
            if (velocity > 0.85f && isStronglyAxisAligned) return true
            if (durationMs < 115L && totalDistance < 160f && isStronglyAxisAligned) return true
        }
        return false
    }

    /**
     * Evaluates a completed touch movement path to distinguish between
     * a fast directional system swipe vs. an intentional handwriting stroke.
     */
    fun analyzeStroke(
        points: List<ScribblePoint>,
        screenWidthPx: Float,
        edgeMarginPx: Float = 64f,
        swipeThresholdPx: Float = 125f,
        smartSwipeFilter: Boolean = true,
        isContinuingLetter: Boolean = false
    ): GesturalAction {
        if (points.size < 2) return GesturalAction.NONE

        val start = points.first()
        val end = points.last()

        val deltaX = end.x - start.x
        val deltaY = end.y - start.y
        val totalDistance = hypot(deltaX, deltaY)

        val durationMs = (end.timestamp - start.timestamp).coerceAtLeast(1L)
        val velocity = totalDistance / durationMs

        // Calculate path straightness / linearity:
        var pathLength = 0f
        var directionChanges = 0
        var prevAngle: Float? = null

        for (i in 1 until points.size) {
            val p1 = points[i - 1]
            val p2 = points[i]
            val dx = p2.x - p1.x
            val dy = p2.y - p1.y
            pathLength += hypot(dx, dy)

            if (hypot(dx, dy) > 8f) {
                val currentAngle = atan2(dy, dx)
                if (prevAngle != null) {
                    var angleDiff = abs(currentAngle - prevAngle)
                    if (angleDiff > Math.PI) angleDiff = (2 * Math.PI - angleDiff).toFloat()
                    if (angleDiff > Math.PI / 3.2) { // ~56 degree turn
                        directionChanges++
                    }
                }
                prevAngle = currentAngle
            }
        }

        // If user is mid-letter (multi-stroke character like T, H, E, F, A, X, K),
        // treat short/medium straight crossbars strictly as handwriting strokes unless it's a huge left swipe-to-backspace.
        if (isContinuingLetter) {
            if (deltaX < -(screenWidthPx * 0.45f) && abs(deltaX) > abs(deltaY) * 1.5f && velocity > 0.65f) {
                return GesturalAction.SWIPE_LEFT
            }
            if (pathLength > 10f) {
                return GesturalAction.HANDWRITING_STROKE
            }
            return GesturalAction.NONE
        }

        val straightnessRatio = if (pathLength > 0) totalDistance / pathLength else 0f

        // System Swipe Determination (balanced so deliberate straight letters I/L/T/Z aren't lost):
        val isLinearMovement = straightnessRatio > 0.84f && directionChanges == 0
        val isHorizontalSwipeZone = smartSwipeFilter || start.x < (screenWidthPx * 0.38f) || start.x > (screenWidthPx * 0.62f)
        val effectiveVelocityMin = if (smartSwipeFilter) 0.55f else 0.62f

        if (isLinearMovement) {
            if (abs(deltaX) > abs(deltaY) * 1.35f) {
                if (isHorizontalSwipeZone && totalDistance > swipeThresholdPx && velocity > effectiveVelocityMin) {
                    if (deltaX < -swipeThresholdPx) return GesturalAction.SWIPE_LEFT
                    if (deltaX > swipeThresholdPx) return GesturalAction.SWIPE_RIGHT
                }
            } else if (abs(deltaY) > abs(deltaX) * 1.35f) {
                val upVelocityMin = if (smartSwipeFilter) 0.62f else 0.78f
                if (deltaY < -swipeThresholdPx && velocity > upVelocityMin && (smartSwipeFilter || start.y > 400f)) {
                    return GesturalAction.SWIPE_UP
                }
                val maxDownStartY = if (smartSwipeFilter) 900f else 300f
                if (deltaY > swipeThresholdPx && start.y < maxDownStartY && velocity > upVelocityMin) {
                    return GesturalAction.SWIPE_DOWN
                }
            }
        }

        // Handwriting Detection: capture even short stems/dots/hooks accurately
        if (pathLength > 10f) {
            return GesturalAction.HANDWRITING_STROKE
        }

        return GesturalAction.NONE
    }
}
