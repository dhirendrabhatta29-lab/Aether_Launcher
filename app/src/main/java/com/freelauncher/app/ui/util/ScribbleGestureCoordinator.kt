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
    WATERCOLOR_GLOW("watercolor_glow", "Neon / Liquid Ink", "Luminous multi-layered core with soft outer bloom"),
    LASER_SABER("laser_saber", "Plasma Laser", "Electric plasma core with pulsing energy aura"),
    RAINBOW_PRISM("rainbow_prism", "Chromatic Prism", "Iridescent spectrum gradient flowing along ink"),
    STARDUST_TRAIL("stardust_trail", "Stardust Ribbon", "Luminous trail shedding twinkling micro-sparkles"),
    CALLIGRAPHY_RIBBON("calligraphy_ribbon", "Silk Calligraphy", "High-contrast flat ribbon nib with angled bevel"),
    CHALK_PASTEL("chalk_pastel", "Soft Chalk", "Textured grain stipple with warm matte edge"),
    ELECTRIC_FILAMENT("electric_filament", "Arc Filament", "Crackling dual-core neon arc with energy nodes");

    companion object {
        fun fromId(id: String): ScribbleBrushType {
            return entries.find { it.id == id || it.name.equals(id, ignoreCase = true) } ?: FOUNTAIN_PEN
        }
    }
}

enum class ScribbleAnimationStyle(val id: String, val displayName: String, val description: String) {
    COMET_SPARK("comet_spark", "Comet & Sparks", "Glowing fingertip orb with trailing spark particles"),
    RIPPLE_DISSOLVE("ripple_dissolve", "Glass Ripple", "Expanding circular ripple pulse as ink resolves"),
    ELECTRIC_PULSE("electric_pulse", "Energy Pulse", "Luminous wave traveling through the stroke while decoding"),
    INK_BLOOM("ink_bloom", "Liquid Ink Bloom", "Soft organic ink-drop mist as strokes fade out"),
    SMOOTH_FADE("smooth_fade", "Silky Fade", "Clean minimalist opacity dissolve"),
    MINIMAL_SNAP("minimal_snap", "Instant Crisp", "Zero-delay snap disappear for minimal focus"),
    AURORA_RIBBON("aurora_ribbon", "Aurora Sweep", "Sweeping prismatic sheen gliding across ink"),
    STARBURST_POP("starburst_pop", "Starburst Pop", "Crisp radial starburst particles on stroke finish"),
    WAVE_ECHO("wave_echo", "Wave Echo", "Concentric harmonic echo rings pulsing outward");

    companion object {
        fun fromId(id: String): ScribbleAnimationStyle {
            return entries.find { it.id == id || it.name.equals(id, ignoreCase = true) } ?: COMET_SPARK
        }
    }
}

enum class ScribbleColorMode(val id: String, val displayName: String) {
    THEME_PRIMARY("theme_primary", "Theme Accent"),
    PURE_WHITE("pure_white", "Pure White"),
    AURORA_GRADIENT("aurora_gradient", "Aurora Cyan-Violet"),
    SOLAR_GOLD("solar_gold", "Solar Gold"),
    MINT_CYBER("mint_cyber", "Cyber Mint");

    companion object {
        fun fromId(id: String): ScribbleColorMode {
            return entries.find { it.id == id || it.name.equals(id, ignoreCase = true) } ?: THEME_PRIMARY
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
    val smartSwipeFilter: Boolean = true,   // Suppress ugly accidental lines when just swiping
    val animationStyle: ScribbleAnimationStyle = ScribbleAnimationStyle.COMET_SPARK,
    val colorMode: ScribbleColorMode = ScribbleColorMode.THEME_PRIMARY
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

        // Suppress ink for fast linear flicks and straight upward All-Apps swipes so Magic Swipe
        // keeps swipes clean while curved letter strokes emit immediately.
        if (sharpTurns == 0 && straightness > 0.92f && isStronglyAxisAligned) {
            if (deltaY < -36f && abs(deltaY) > abs(deltaX) * 1.45f && velocity > 0.45f) return true
            if (velocity > 1.15f) return true
            if (durationMs < 95L && totalDistance < 140f) return true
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

        // If user is continuing a multi-stroke letter/word (dots over i/j, crossbars over t/H/E),
        // preserve all strokes as handwriting unless it is a large left swipe-to-backspace.
        if (isContinuingLetter) {
            if (deltaX < -(screenWidthPx * 0.45f) && abs(deltaX) > abs(deltaY) * 1.5f && velocity > 0.65f) {
                return GesturalAction.SWIPE_LEFT
            }
            return GesturalAction.HANDWRITING_STROKE
        }

        val straightnessRatio = if (pathLength > 0) totalDistance / pathLength else 0f

        // System Swipe Determination: strict linearity + long travel + high velocity so
        // vertical/horizontal letter strokes (I, L, T, Z, H, E) are NEVER lost as swipes.
        val effectiveSwipeDist = maxOf(swipeThresholdPx, screenWidthPx * 0.28f)
        val upSwipeDist = maxOf(110f, screenWidthPx * 0.22f)
        val isLinearMovement = straightnessRatio > 0.90f && directionChanges == 0
        val effectiveVelocityMin = if (smartSwipeFilter) 0.72f else 0.78f
        val upVelocityMin = if (smartSwipeFilter) 0.55f else 0.72f

        if (isLinearMovement && abs(deltaY) > abs(deltaX) * 1.45f && deltaY < 0f &&
            totalDistance > upSwipeDist && velocity > upVelocityMin &&
            (smartSwipeFilter || start.y > 400f)
        ) {
            return GesturalAction.SWIPE_UP
        }

        // Deliberate horizontal page-swipe from Home center (without breaking curved handwriting letters)
        val horizSwipeDist = maxOf(swipeThresholdPx, screenWidthPx * 0.22f)
        if (abs(deltaX) > abs(deltaY) * 1.85f && straightnessRatio > 0.82f && directionChanges <= 1 &&
            totalDistance > horizSwipeDist && velocity > 0.18f
        ) {
            return if (deltaX < 0f) GesturalAction.SWIPE_LEFT else GesturalAction.SWIPE_RIGHT
        }

        if (isLinearMovement && totalDistance > effectiveSwipeDist && velocity > effectiveVelocityMin) {
            if (abs(deltaX) > abs(deltaY) * 1.45f) {
                val isHorizontalSwipeZone = smartSwipeFilter || start.x < (screenWidthPx * 0.35f) || start.x > (screenWidthPx * 0.65f)
                if (isHorizontalSwipeZone) {
                    if (deltaX < 0f) return GesturalAction.SWIPE_LEFT
                    if (deltaX > 0f) return GesturalAction.SWIPE_RIGHT
                }
            } else if (abs(deltaY) > abs(deltaX) * 1.45f) {
                if (deltaY > 0f && (start.y < screenWidthPx * 0.75f || deltaY > screenWidthPx * 0.34f)) {
                    return GesturalAction.SWIPE_DOWN
                }
            }
        }

        // Handwriting Detection: ignore accidental taps/micro-jiggles (<34px)
        if (pathLength > 34f) {
            return GesturalAction.HANDWRITING_STROKE
        }

        return GesturalAction.NONE
    }
}
