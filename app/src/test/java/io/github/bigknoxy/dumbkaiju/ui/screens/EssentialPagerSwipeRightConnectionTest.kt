package io.github.bigknoxy.dumbkaiju.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class EssentialPagerSwipeRightConnectionTest {

    private class Fixture(
        page: Int = 0,
        offsetFraction: Float = 0f,
        enabled: Boolean = true,
        thresholdPx: Float = 100f,
        flingThreshold: Float = 900f
    ) {
        var page: Int = page
        var offsetFraction: Float = offsetFraction
        var enabled: Boolean = enabled
        var triggerCount: Int = 0

        val connection = EssentialPagerSwipeRightConnection(
            currentPage = { page },
            currentPageOffsetFraction = { offsetFraction },
            isSwipeRightEnabled = { enabled },
            thresholdPx = thresholdPx,
            flingVelocityThresholdPxPerSec = flingThreshold,
            onSwipeRightTriggered = { triggerCount++ }
        )
    }

    @Test
    fun rightwardDragOnPageZero_consumesDeltaAndTriggersOnceWhenThresholdCrossed() {
        val fixture = Fixture(thresholdPx = 100f)

        val first = fixture.connection.onPreScroll(
            available = Offset(40f, 12f),
            source = NestedScrollSource.UserInput
        )
        assertEquals(Offset(40f, 0f), first)
        assertEquals(0, fixture.triggerCount)

        val second = fixture.connection.onPreScroll(
            available = Offset(40f, 0f),
            source = NestedScrollSource.UserInput
        )
        assertEquals(Offset(40f, 0f), second)
        assertEquals(0, fixture.triggerCount)

        // Crossing the threshold fires the callback and is still consumed from the pager.
        val third = fixture.connection.onPreScroll(
            available = Offset(40f, 0f),
            source = NestedScrollSource.UserInput
        )
        assertEquals(Offset(40f, 0f), third)
        assertEquals(1, fixture.triggerCount)

        // Further drag deltas in the same gesture do not fire a second time.
        val fourth = fixture.connection.onPreScroll(
            available = Offset(300f, 0f),
            source = NestedScrollSource.UserInput
        )
        assertEquals(Offset(300f, 0f), fourth)
        assertEquals(1, fixture.triggerCount)
    }

    @Test
    fun rightwardDragOnPageZero_exactThresholdTriggers() {
        val fixture = Fixture(thresholdPx = 72f)

        val result = fixture.connection.onPreScroll(
            available = Offset(72f, 0f),
            source = NestedScrollSource.UserInput
        )

        assertEquals(Offset(72f, 0f), result)
        assertEquals(1, fixture.triggerCount)
    }

    @Test
    fun fastRightwardFlingOnPageZero_triggersEvenAfterShortDrag() = runBlocking {
        val fixture = Fixture(thresholdPx = 100f, flingThreshold = 900f)

        // Short drag that stays below the drag threshold.
        fixture.connection.onPreScroll(
            available = Offset(30f, 0f),
            source = NestedScrollSource.UserInput
        )
        assertEquals(0, fixture.triggerCount)

        val consumed = fixture.connection.onPreFling(Velocity(1200f, 0f))

        assertEquals(Velocity(1200f, 0f), consumed)
        assertEquals(1, fixture.triggerCount)

        // A second fling in the same gesture does not trigger again.
        assertEquals(Velocity.Zero, fixture.connection.onPreFling(Velocity(2000f, 0f)))
        assertEquals(1, fixture.triggerCount)
    }

    @Test
    fun slowRightwardFlingOnPageZero_doesNotTrigger() = runBlocking {
        val fixture = Fixture(thresholdPx = 100f, flingThreshold = 900f)

        val consumed = fixture.connection.onPreFling(Velocity(800f, 0f))

        assertEquals(Velocity.Zero, consumed)
        assertEquals(0, fixture.triggerCount)
    }

    @Test
    fun rightwardDragOnPageOne_returnsZeroAndDoesNotTrigger() {
        val fixture = Fixture(page = 1)

        val result = fixture.connection.onPreScroll(
            available = Offset(200f, 0f),
            source = NestedScrollSource.UserInput
        )

        assertEquals(Offset.Zero, result)
        assertEquals(0, fixture.triggerCount)
    }

    @Test
    fun rightwardDragWhilePagerIsNotSettled_returnsZeroAndDoesNotTrigger() {
        val fixture = Fixture(page = 0, offsetFraction = 0.25f)

        val result = fixture.connection.onPreScroll(
            available = Offset(200f, 0f),
            source = NestedScrollSource.UserInput
        )

        assertEquals(Offset.Zero, result)
        assertEquals(0, fixture.triggerCount)
    }

    @Test
    fun rightwardFlingOnPageOne_returnsZeroAndDoesNotTrigger() = runBlocking {
        val fixture = Fixture(page = 1)

        val consumed = fixture.connection.onPreFling(Velocity(2000f, 0f))

        assertEquals(Velocity.Zero, consumed)
        assertEquals(0, fixture.triggerCount)
    }

    @Test
    fun leftwardDragOnPageZero_returnsZeroAndDoesNotTrigger() {
        val fixture = Fixture(page = 0)

        val result = fixture.connection.onPreScroll(
            available = Offset(-200f, 0f),
            source = NestedScrollSource.UserInput
        )

        assertEquals(Offset.Zero, result)
        assertEquals(0, fixture.triggerCount)
    }

    @Test
    fun leftwardDragOnPageZero_resetsAccumulatedDistance() {
        val fixture = Fixture(thresholdPx = 100f)

        fixture.connection.onPreScroll(Offset(70f, 0f), NestedScrollSource.UserInput)
        fixture.connection.onPreScroll(Offset(-10f, 0f), NestedScrollSource.UserInput)
        fixture.connection.onPreScroll(Offset(70f, 0f), NestedScrollSource.UserInput)

        assertEquals(0, fixture.triggerCount)

        fixture.connection.onPreScroll(Offset(40f, 0f), NestedScrollSource.UserInput)
        assertEquals(1, fixture.triggerCount)
    }

    @Test
    fun disabledGesture_returnsZeroAndDoesNotTrigger() = runBlocking {
        val fixture = Fixture(page = 0, enabled = false)

        val scrollResult = fixture.connection.onPreScroll(
            available = Offset(500f, 0f),
            source = NestedScrollSource.UserInput
        )
        val flingResult = fixture.connection.onPreFling(Velocity(3000f, 0f))

        assertEquals(Offset.Zero, scrollResult)
        assertEquals(Velocity.Zero, flingResult)
        assertEquals(0, fixture.triggerCount)
    }

    @Test
    fun nonUserInputScroll_isIgnored() {
        val fixture = Fixture(page = 0)

        val result = fixture.connection.onPreScroll(
            available = Offset(500f, 0f),
            source = NestedScrollSource.SideEffect
        )

        assertEquals(Offset.Zero, result)
        assertEquals(0, fixture.triggerCount)
    }

    @Test
    fun onPostFling_resetsTrackerSoSubsequentSwipeRightTriggersAgain() = runBlocking {
        val fixture = Fixture(thresholdPx = 100f)

        fixture.connection.onPreScroll(Offset(100f, 0f), NestedScrollSource.UserInput)
        assertEquals(1, fixture.triggerCount)

        val postFlingResult = fixture.connection.onPostFling(
            consumed = Velocity(0f, 0f),
            available = Velocity(0f, 0f)
        )
        assertEquals(Velocity.Zero, postFlingResult)

        fixture.connection.onPreScroll(Offset(60f, 0f), NestedScrollSource.UserInput)
        assertEquals(1, fixture.triggerCount)
        fixture.connection.onPreScroll(Offset(60f, 0f), NestedScrollSource.UserInput)
        assertEquals(2, fixture.triggerCount)
    }

    @Test
    fun onPostFling_resetsAccumulatedDistance() = runBlocking {
        val fixture = Fixture(thresholdPx = 100f)

        fixture.connection.onPreScroll(Offset(80f, 0f), NestedScrollSource.UserInput)
        fixture.connection.onPostFling(Velocity.Zero, Velocity.Zero)
        fixture.connection.onPreScroll(Offset(80f, 0f), NestedScrollSource.UserInput)

        assertEquals(0, fixture.triggerCount)

        fixture.connection.onPreScroll(Offset(30f, 0f), NestedScrollSource.UserInput)
        assertEquals(1, fixture.triggerCount)
    }
}
