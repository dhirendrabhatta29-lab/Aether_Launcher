package com.freelauncher.app.ui.util

import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Custom Compose pointer input modifier to handle handwriting strokes and gestures anywhere on the screen.
 * Consumes drag events during stroke drawing to prevent scroll interference, while allowing
 * clean vertical scrolling on the result list when intended.
 * Includes Smart Swipe Filter ("Magic Swipe") to suppress ugly ink trails when the user is just swiping.
 */
@Composable
fun Modifier.scribbleInputHandler(
    enabled: Boolean,
    screenWidthPx: Float,
    isResultViewActive: Boolean = false,
    smartSwipeFilter: Boolean = true,
    onStrokeStarted: (ScribblePoint) -> Unit,
    onStrokeUpdated: (ScribblePoint) -> Unit,
    onStrokeCompleted: (List<ScribblePoint>, GesturalAction) -> Unit
): Modifier {
    if (!enabled) return this

    val currentIsResultViewActive by rememberUpdatedState(isResultViewActive)
    val currentSmartSwipeFilter by rememberUpdatedState(smartSwipeFilter)
    val currentOnStrokeStarted by rememberUpdatedState(onStrokeStarted)
    val currentOnStrokeUpdated by rememberUpdatedState(onStrokeUpdated)
    val currentOnStrokeCompleted by rememberUpdatedState(onStrokeCompleted)

    return this.pointerInput(enabled, screenWidthPx) {
        awaitPointerEventScope {
            while (true) {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val strokePoints = mutableListOf<ScribblePoint>()
                val startPt = ScribblePoint(
                    x = down.position.x,
                    y = down.position.y,
                    pressure = down.pressure.coerceIn(0.15f, 1.5f)
                )
                strokePoints.add(startPt)

                val pointerId = down.id
                var lastX = down.position.x
                var lastY = down.position.y
                var isStrokeActive = false
                var isScrollActive = false
                var hasEmittedInkToUi = false

                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val dragChange = event.changes.find { it.id == pointerId } ?: break

                    if (dragChange.pressed) {
                        val currentX = dragChange.position.x
                        val currentY = dragChange.position.y
                        val deltaX = currentX - startPt.x
                        val deltaY = currentY - startPt.y
                        val totalDist = hypot(deltaX, deltaY)

                        if (currentIsResultViewActive && !isStrokeActive && totalDist > 16f) {
                            val isLinearVerticalDrag = abs(deltaY) > abs(deltaX) * 2.2f
                            if (isLinearVerticalDrag && dragChange.isConsumed) {
                                isScrollActive = true
                                break
                            }
                        }

                        val dist = hypot(currentX - lastX, currentY - lastY)
                        if (totalDist > 24f || isStrokeActive) {
                            if (dist > 4f) {
                                isStrokeActive = true
                                dragChange.consume()
                                val pt = ScribblePoint(
                                    x = currentX,
                                    y = currentY,
                                    pressure = dragChange.pressure.coerceIn(0.15f, 1.5f)
                                )
                                strokePoints.add(pt)

                                val suppressInkForSwipe = ScribbleGestureCoordinator.isLikelyNavigationSwipeInProgress(
                                    points = strokePoints,
                                    smartFilterEnabled = currentSmartSwipeFilter
                                )

                                if (!suppressInkForSwipe) {
                                    if (!hasEmittedInkToUi) {
                                        hasEmittedInkToUi = true
                                        currentOnStrokeStarted(strokePoints.first())
                                        for (i in 1 until strokePoints.size) {
                                            currentOnStrokeUpdated(strokePoints[i])
                                        }
                                    } else {
                                        currentOnStrokeUpdated(pt)
                                    }
                                }
                                lastX = currentX
                                lastY = currentY
                            }
                        }
                    } else {
                        break
                    }
                }

                if (!isScrollActive && strokePoints.size > 1) {
                    val completedPoints = strokePoints.toList()
                    val action = ScribbleGestureCoordinator.analyzeStroke(
                        points = completedPoints,
                        screenWidthPx = screenWidthPx,
                        smartSwipeFilter = currentSmartSwipeFilter
                    )
                    // If a stroke was short, never emitted ink, and wasn't a deliberate handwriting curve, ignore it
                    currentOnStrokeCompleted(completedPoints, action)
                } else if (!isScrollActive) {
                    currentOnStrokeCompleted(emptyList(), GesturalAction.NONE)
                }
            }
        }
    }
}
