package com.freelauncher.app.ui.util

import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Custom Compose pointer input modifier for Aether's Home Screen:
 * 1. Above [scribbleZoneTopPx]: gesture typing is NOT counted; downward drags smoothly drive
 *    real-time ColorOS/Glass-UI Notification Panel & Control Centre pulldown without waiting for lift.
 * 2. Starting inside [clockAnchorBounds]: acts as a navigation anchor (no scribble ink; swiping
 *    left/right/up/down switches spatial pages).
 * 3. Starting below [scribbleZoneTopPx] and outside [clockAnchorBounds]: handwriting strokes pass
 *    through freely even if the user's stroke later crosses upward over the clock or threshold line.
 */
@Composable
fun Modifier.scribbleInputHandler(
    enabled: Boolean,
    screenWidthPx: Float,
    scribbleEnabled: Boolean = true,
    isResultViewActive: Boolean = false,
    smartSwipeFilter: Boolean = true,
    scribbleZoneTopPx: Float = 0f,
    enableSplitNotificationSwipe: Boolean = true,
    notificationSplitRatio: Float = 0.5f,
    clockAnchorBounds: Rect? = null,
    hasPendingStrokes: Boolean = false,
    allowHorizontalPagerPassThrough: Boolean = false,
    onRealtimePulldownProgress: (startX: Float, progress: Float) -> Unit = { _, _ -> },
    onRealtimePulldownTrigger: (startX: Float) -> Unit = {},
    onRealtimePulldownEnd: () -> Unit = {},
    onLsposedShadeTouch: (action: Int, x: Float, y: Float) -> Unit = { _, _, _ -> },
    onClockAnchorSwipe: (GesturalAction) -> Unit = {},
    onTouchDown: () -> Unit = {},
    onStrokeStarted: (ScribblePoint) -> Unit,
    onStrokeUpdated: (ScribblePoint) -> Unit,
    onStrokeCompleted: (List<ScribblePoint>, GesturalAction) -> Unit
): Modifier {
    if (!enabled) return this

    val currentScribbleEnabled by rememberUpdatedState(scribbleEnabled)
    val currentIsResultViewActive by rememberUpdatedState(isResultViewActive)
    val currentSmartSwipeFilter by rememberUpdatedState(smartSwipeFilter)
    val currentScribbleZoneTopPx by rememberUpdatedState(scribbleZoneTopPx)
    val currentEnableSplitSwipe by rememberUpdatedState(enableSplitNotificationSwipe)
    val currentSplitRatio by rememberUpdatedState(notificationSplitRatio)
    val currentClockBounds by rememberUpdatedState(clockAnchorBounds)
    val currentHasPendingStrokes by rememberUpdatedState(hasPendingStrokes)
    val currentAllowPagerPassThrough by rememberUpdatedState(allowHorizontalPagerPassThrough)
    val currentOnPulldownProgress by rememberUpdatedState(onRealtimePulldownProgress)
    val currentOnPulldownTrigger by rememberUpdatedState(onRealtimePulldownTrigger)
    val currentOnPulldownEnd by rememberUpdatedState(onRealtimePulldownEnd)
    val currentOnLsposedShadeTouch by rememberUpdatedState(onLsposedShadeTouch)
    val currentOnClockAnchorSwipe by rememberUpdatedState(onClockAnchorSwipe)
    val currentOnTouchDown by rememberUpdatedState(onTouchDown)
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
                var hasTriggeredPulldown = false
                var isPulldownGesture = false
                var isStreamingLsposedShade = false
                var passedToPager = false
                var lsposedMappedX = startPt.x
                var lsposedLastY = 2f

                val startedAboveScribbleZone = !currentIsResultViewActive && startPt.y < currentScribbleZoneTopPx
                val startedOnClockAnchor = !currentIsResultViewActive &&
                    (currentClockBounds?.contains(Offset(startPt.x, startPt.y)) == true)
                val startedNearHorizontalEdge = startPt.x < screenWidthPx * 0.07f || startPt.x > screenWidthPx * 0.93f
                val downUptimeMs = System.currentTimeMillis()
                // Always allow handwriting everywhere below the top notification/control zone!
                val allowHandwriting = !startedAboveScribbleZone

                // Immediately pause pending word recognition timer when touching down to continue a word
                if (currentScribbleEnabled && !startedAboveScribbleZone && !currentIsResultViewActive) {
                    currentOnTouchDown()
                }

                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val dragChange = event.changes.find { it.id == pointerId } ?: break

                    if (dragChange.pressed) {
                        val currentX = dragChange.position.x
                        val currentY = dragChange.position.y
                        val deltaX = currentX - startPt.x
                        val deltaY = currentY - startPt.y
                        val totalDist = hypot(deltaX, deltaY)
                        val elapsedMs = (System.currentTimeMillis() - downUptimeMs).coerceAtLeast(1L)

                        // Always consume subsequent pointer events once scribble stroke has claimed the gesture
                        if (isStrokeActive) {
                            dragChange.consume()
                        }

                        // Yield to HorizontalPager ONLY when scribble is off, or when swipe begins
                        // at screen edges / top panel zone / clock anchor — never steal center strokes!
                        val canYieldToPager = currentAllowPagerPassThrough &&
                            !currentHasPendingStrokes &&
                            !currentIsResultViewActive &&
                            !isStrokeActive &&
                            !hasEmittedInkToUi &&
                            when {
                                !currentScribbleEnabled -> totalDist > 8f && abs(deltaX) > abs(deltaY) * 1.15f
                                startedNearHorizontalEdge || startedAboveScribbleZone || startedOnClockAnchor ->
                                    totalDist > 10f && abs(deltaX) > abs(deltaY) * 1.25f
                                else -> false
                            }

                        if (canYieldToPager) {
                            passedToPager = true
                            break
                        }

                        if (currentIsResultViewActive && !isStrokeActive && totalDist > 16f) {
                            val isLinearVerticalDrag = abs(deltaY) > abs(deltaX) * 2.2f
                            if (isLinearVerticalDrag || dragChange.isConsumed) {
                                isScrollActive = true
                                break
                            }
                        }

                        // Clean OneUI Notification / Control Centre pulldown above scribble zone
                        if (startedAboveScribbleZone && currentEnableSplitSwipe) {
                            if (isStreamingLsposedShade) {
                                dragChange.consume()
                                lsposedLastY = (2f + deltaY.coerceAtLeast(0f))
                                currentOnLsposedShadeTouch(android.view.MotionEvent.ACTION_MOVE, lsposedMappedX, lsposedLastY)
                                lastX = currentX
                                lastY = currentY
                                continue
                            } else if (!hasTriggeredPulldown && deltaY > 14f && abs(deltaY) > abs(deltaX) * 1.25f) {
                                isPulldownGesture = true
                                dragChange.consume()
                                if (SystemPanelHelper.isLsposedBridgeActive) {
                                    isStreamingLsposedShade = true
                                    lsposedMappedX = if (startPt.x < screenWidthPx * currentSplitRatio) {
                                        screenWidthPx * 0.22f
                                    } else {
                                        screenWidthPx * 0.82f
                                    }
                                    lsposedLastY = 2f
                                    currentOnLsposedShadeTouch(android.view.MotionEvent.ACTION_DOWN, lsposedMappedX, 2f)
                                    lsposedLastY = 2f + deltaY.coerceAtLeast(0f)
                                    currentOnLsposedShadeTouch(android.view.MotionEvent.ACTION_MOVE, lsposedMappedX, lsposedLastY)
                                } else if (deltaY >= 36f) {
                                    hasTriggeredPulldown = true
                                    currentOnPulldownTrigger(startPt.x)
                                }
                                lastX = currentX
                                lastY = currentY
                                continue
                            }
                        }

                        val dist = hypot(currentX - lastX, currentY - lastY)
                        // Record points cleanly from initial hooks/stems (>2.5px) so ML Kit keeps complete letter geometry
                        if (dist > 2.5f) {
                            val pt = ScribblePoint(
                                x = currentX,
                                y = currentY,
                                pressure = dragChange.pressure.coerceIn(0.15f, 1.5f)
                            )
                            strokePoints.add(pt)
                            lastX = currentX
                            lastY = currentY

                            val strokeStartThreshold = if (currentScribbleEnabled && !startedAboveScribbleZone) 6f else 12f
                            val fastNavigationSwipe = allowHandwriting && currentScribbleEnabled &&
                                !currentHasPendingStrokes && totalDist > strokeStartThreshold &&
                                ScribbleGestureCoordinator.isLikelyNavigationSwipeInProgress(
                                    points = strokePoints,
                                    smartFilterEnabled = currentSmartSwipeFilter
                                )
                            if (fastNavigationSwipe) {
                                // Let the pager/system gesture recognizer handle fast, straight
                                // flicks instead of consuming them as invisible handwriting.
                                passedToPager = true
                                break
                            }

                            // Give a touch a brief intent window before handwriting claims it.
                            // Points are buffered above, so the stroke remains continuous.
                            val handwritingIntentConfirmed = elapsedMs >= 90L
                            if ((totalDist > strokeStartThreshold && handwritingIntentConfirmed) || isStrokeActive) {
                                isStrokeActive = true
                                dragChange.consume()

                                if (allowHandwriting) {
                                    val suppressInkForSwipe = !currentHasPendingStrokes &&
                                        totalDist < 120f &&
                                        elapsedMs < 95L &&
                                        ScribbleGestureCoordinator.isLikelyNavigationSwipeInProgress(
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
                                }
                            }
                        }
                    } else {
                        if (isStrokeActive || currentHasPendingStrokes) {
                            dragChange.consume()
                        }
                        break
                    }
                }

                if (passedToPager) {
                    continue
                }

                if (isStreamingLsposedShade) {
                    currentOnLsposedShadeTouch(android.view.MotionEvent.ACTION_UP, lsposedMappedX, lsposedLastY)
                    currentOnPulldownEnd()
                    continue
                }

                if (isPulldownGesture) {
                    currentOnPulldownEnd()
                    continue
                }

                if (!isScrollActive && currentScribbleEnabled && currentHasPendingStrokes && !startedAboveScribbleZone && strokePoints.size <= 1) {
                    val dotStroke = listOf(
                        startPt,
                        startPt.copy(x = startPt.x + 1f, timestamp = startPt.timestamp + 10L)
                    )
                    currentOnStrokeCompleted(dotStroke, GesturalAction.HANDWRITING_STROKE)
                    continue
                }

                if (!isScrollActive && strokePoints.size > 1) {
                    val completedPoints = strokePoints.toList()
                    if (completedPoints.last().timestamp - completedPoints.first().timestamp < 90L) {
                        continue
                    }
                    val first = completedPoints.first()
                    val last = completedPoints.last()
                    val dx = last.x - first.x
                    val dy = last.y - first.y

                    if (startedOnClockAnchor && !currentHasPendingStrokes) {
                        val analyzed = ScribbleGestureCoordinator.analyzeStroke(
                            points = completedPoints,
                            screenWidthPx = screenWidthPx,
                            smartSwipeFilter = currentSmartSwipeFilter,
                            isContinuingLetter = false
                        )
                        if (analyzed == GesturalAction.SWIPE_LEFT ||
                            analyzed == GesturalAction.SWIPE_RIGHT ||
                            analyzed == GesturalAction.SWIPE_UP ||
                            analyzed == GesturalAction.SWIPE_DOWN
                        ) {
                            currentOnClockAnchorSwipe(analyzed)
                            continue
                        }
                    }

                    if (startedAboveScribbleZone) {
                        val threshold = 72f
                        val navAction = when {
                            abs(dx) > abs(dy) && dx < -threshold -> GesturalAction.SWIPE_LEFT
                            abs(dx) > abs(dy) && dx > threshold -> GesturalAction.SWIPE_RIGHT
                            abs(dy) >= abs(dx) && dy < -threshold -> GesturalAction.SWIPE_UP
                            else -> GesturalAction.NONE
                        }
                        if (navAction != GesturalAction.NONE) {
                            currentOnStrokeCompleted(completedPoints, navAction)
                        }
                        continue
                    }

                    val action = ScribbleGestureCoordinator.analyzeStroke(
                        points = completedPoints,
                        screenWidthPx = screenWidthPx,
                        smartSwipeFilter = currentSmartSwipeFilter,
                        isContinuingLetter = currentHasPendingStrokes
                    )
                    currentOnStrokeCompleted(completedPoints, action)
                }
            }
        }
    }
}
