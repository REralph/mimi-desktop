package com.example.a2desktop

import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.runtime.BroadcastFrameClock
import com.example.a2.ui.calendar.CappedFlingBehavior
import com.example.a2.ui.calendar.FLING_MAX_ROWS
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield

/**
 * The phone's month grid stops a fling after about two months (2026-12-01, "it should stop after two months, a brief pause, and a second fling can go on"): the phone's own CappedFlingBehavior run here against a fake list
 * that records how far it was asked to scroll.
 */
class PhoneFlingTest {
    private val rowPx = 100f
    private val cap = rowPx * FLING_MAX_ROWS

    /** How far (px, signed) the list is carried by a fling that starts at [velocity] px/s, with the list long enough that it never reaches an end. */
    private fun carried(velocity: Float, edgeAt: Float = Float.MAX_VALUE): Float {
        val clock = BroadcastFrameClock()
        var total = 0f
        val scope = object : ScrollScope {
            override fun scrollBy(pixels: Float): Float {
                val allowed = if (abs(total + pixels) > edgeAt) (edgeAt * (if (pixels > 0) 1 else -1) - total) else pixels
                total += allowed
                return allowed
            }
        }
        runBlocking {
            val job = launch(clock) { with(CappedFlingBehavior(maxDistance = { cap })) { scope.performFling(velocity) } }
            var t = 0L
            repeat(600) {
                t += 16_000_000
                clock.sendFrame(t)
                yield()
            }
            job.join()
        }
        return total
    }

    @Test fun aHardFlingIsCarriedAboutTwoMonthsOfWeeksAndNoFurther() {
        val far = carried(60_000f)
        assertTrue(far in cap * 0.85f..cap * 1.02f, "a very hard fling is carried nearly the cap and not past it: $far of $cap")
        assertTrue(FLING_MAX_ROWS in 8f..9f, "the cap is about 2 months of weeks (8-9 rows): $FLING_MAX_ROWS")
    }

    @Test fun aFlingTheOtherWayIsCarriedTheSameDistanceBackwards() {
        assertEquals(-carried(60_000f), carried(-60_000f), 1f)
    }

    @Test fun aGentleFlingIsNotHeldBackAndStillMoves() {
        val gentle = carried(1_500f)
        assertTrue(gentle > 20f && gentle < cap * 0.5f, "a gentle flick goes a short way: $gentle")
        val harder = carried(6_000f)
        assertTrue(harder > gentle, "a harder one goes further: $harder against $gentle")
    }

    @Test fun aFlingThatMeetsTheEndOfTheListStopsThere() {
        val stopped = carried(60_000f, edgeAt = 120f)
        assertEquals(120f, stopped, 1f)
    }
}
