package com.freelauncher.app.ui.components

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import java.util.concurrent.ConcurrentHashMap

/**
 * One UI Home–style nested horizontal pager arbitration:
 * Stacked widgets register their screen-space bounds and which horizontal directions
 * they can still scroll. When a drag starts inside a stack and moves in a direction
 * the stack can consume, the outer continuous home pager yields 100% of the gesture.
 * Swiping past the first/last widget in a stack seamlessly hands off to the outer pager.
 */
class HorizontalExclusionRegistry {

    data class Entry(
        val boundsInWindow: Rect,
        val canScrollLeftContent: Boolean,  // dx < 0 (finger drags left -> next page)
        val canScrollRightContent: Boolean  // dx > 0 (finger drags right -> previous page)
    )

    private val entries = ConcurrentHashMap<String, Entry>()

    fun update(id: String, entry: Entry) {
        entries[id] = entry
    }

    fun remove(id: String) {
        entries.remove(id)
    }

    fun findAt(pointInWindow: Offset): Entry? {
        for (entry in entries.values) {
            if (entry.boundsInWindow.contains(pointInWindow)) {
                return entry
            }
        }
        return null
    }
}

val LocalHorizontalExclusionRegistry = compositionLocalOf<HorizontalExclusionRegistry?> { null }
