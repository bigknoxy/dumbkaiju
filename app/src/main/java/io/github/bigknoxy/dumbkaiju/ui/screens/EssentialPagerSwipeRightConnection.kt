package io.github.bigknoxy.dumbkaiju.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity

/**
 * Nested scroll connection for the 2-page Essential Apps pager.
 *
 * On Android 12+ the pager's platform stretch overscroll effect consumes rightward
 * overscroll deltas before [onPostScroll] runs, so the swipe-right gesture has to be
 * observed and consumed in [onPreScroll] instead.
 *
 * On page 0 with the rightward swipe enabled, rightward drag deltas are accumulated and
 * consumed from the pager before it (or its edge effect) can swallow them. Once the drag
 * crosses [thresholdPx], or a fast rightward fling is detected in [onPreFling], the swipe
 * callback fires. Leftward drags and any gesture on page 1 are left untouched so the
 * pager can page normally.
 */
class EssentialPagerSwipeRightConnection(
    private val currentPage: () -> Int,
    private val currentPageOffsetFraction: () -> Float,
    private val isSwipeRightEnabled: () -> Boolean,
    private val thresholdPx: Float,
    private val flingVelocityThresholdPxPerSec: Float = 900f,
    private val onSwipeRightTriggered: () -> Unit
) : NestedScrollConnection {

    private var accumulatedX: Float = 0f
    private var triggered: Boolean = false

    private fun isOnPageZeroSettled(): Boolean =
        currentPage() == 0 && currentPageOffsetFraction() <= 0.001f

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) {
            return Offset.Zero
        }
        if (!isOnPageZeroSettled() || available.x <= 0f || !isSwipeRightEnabled()) {
            accumulatedX = 0f
            return Offset.Zero
        }
        if (!triggered) {
            accumulatedX += available.x
            if (accumulatedX >= thresholdPx) {
                triggered = true
                accumulatedX = 0f
                onSwipeRightTriggered()
            }
        }
        return Offset(available.x, 0f)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (
            isOnPageZeroSettled() &&
            isSwipeRightEnabled() &&
            !triggered &&
            available.x >= flingVelocityThresholdPxPerSec
        ) {
            triggered = true
            accumulatedX = 0f
            onSwipeRightTriggered()
            return Velocity(available.x, 0f)
        }
        return Velocity.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        accumulatedX = 0f
        triggered = false
        return Velocity.Zero
    }
}
