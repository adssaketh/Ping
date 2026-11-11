package com.ping.sms.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow

/**
 * Same thresholds as ConversationList.tsx lines 258-266 (scroll position in px of CSS = dp):
 * only act when the scroll moved more than 10 since the last decision; at the top (< 24) or moving up (< -6) expand;
 * moving down (> 6) and past 64 collapse.
 */
class BarCollapseTracker {
    var collapsed by mutableStateOf(false)
        private set

    /** The floating button tucks away while you scroll down and returns when you scroll up (`fabHidden`, ConversationList.tsx line 267). */
    var fabHidden by mutableStateOf(false)
        private set
    /** The bottom bar shrinks to icons while you scroll DOWN and grows the moment you scroll UP (direction, not idle time). Read outside composition. */
    var barCompact by mutableStateOf(false)
        private set
    private var last = 0f

    fun onDirection(dyDp: Float, atTop: Boolean) {
        if (atTop || dyDp > 1f) barCompact = false else if (dyDp < -1f) barCompact = true
    }

    /** [top] = scroll offset in dp from the very top of the list. */
    fun onScroll(top: Float) {
        val delta = top - last
        if (kotlin.math.abs(delta) > 10f) {
            if (top < 24f || delta < -6f) collapsed = false else if (delta > 6f && top > 64f) collapsed = true
            fabHidden = delta > 0f && top > 80f
            last = top
        }
    }

    fun expand() { collapsed = false }

    /** A new tab starts at the top again: bar expanded, button back, position forgotten. */
    fun reset() { collapsed = false; fabHidden = false; barCompact = false; last = 0f }
}

/**
 * Follows the REAL scroll distance of a list with a nested-scroll connection (the old code read `scrollTop`). Estimating it from the item
 * index would jump whenever a tall item (the Latest card) leaves the screen and wrongly expand the bar. [density] converts px to dp.
 */
class ScrollDistance(private val tracker: BarCollapseTracker, private val density: Float, private val atTop: () -> Boolean) : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
    private var top = 0f
    override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
        top = if (atTop()) 0f else maxOf(0f, top - consumed.y / density)
        tracker.onDirection(consumed.y / density, atTop())
        tracker.onScroll(top)
        return androidx.compose.ui.geometry.Offset.Zero
    }
    fun reset() { top = 0f }
}

/** Feeds a LazyColumn's scroll offset into a tracker without recomposing the list. [density] converts px to dp. */
@Composable
fun rememberBarCollapse(list: LazyListState, density: Float, rowHeightDp: Float = 76f): BarCollapseTracker {
    val tracker = remember { BarCollapseTracker() }
    LaunchedEffect(list, density) {
        snapshotFlow { list.firstVisibleItemIndex * rowHeightDp + list.firstVisibleItemScrollOffset / density }
            .collect { tracker.onScroll(it) }
    }
    return tracker
}
