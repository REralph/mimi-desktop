package com.example.a2desktop

import androidx.compose.ui.geometry.Offset
import com.example.a2desktop.ui.DAY_OFF_FLIGHT_ARC
import com.example.a2desktop.ui.DayOffFlightState
import com.example.a2desktop.ui.flightPoint
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The path of the 👾 flying from its chip to the day, and the little state the page, the chip and the day's cell share while it does. Plain numbers in, plain numbers out. */
class DayOffFlightTest {
    private val chip = Offset(1100f, 900f)
    private val day = Offset(700f, 400f)

    private fun distance(a: Offset, b: Offset): Float = sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y))

    @Test fun theFlightStartsAtTheChipAndLandsOnTheDay() {
        assertEquals(chip.x, flightPoint(chip, day, 0f).x, 0.01f)
        assertEquals(chip.y, flightPoint(chip, day, 0f).y, 0.01f)
        assertEquals(day.x, flightPoint(chip, day, 1f).x, 0.01f)
        assertEquals(day.y, flightPoint(chip, day, 1f).y, 0.01f)
    }

    @Test fun halfWayItIsHalfWayAcrossAndLiftedAboveTheStraightLine() {
        val mid = flightPoint(chip, day, 0.5f)
        assertEquals((chip.x + day.x) / 2f, mid.x, 0.01f)
        val straightY = (chip.y + day.y) / 2f
        assertTrue(mid.y < straightY - 20f, "it arcs up over the line: y ${mid.y} against ${straightY} on the line")
        assertEquals(DAY_OFF_FLIGHT_ARC * distance(chip, day), straightY - mid.y, 0.5f, "by the arc's part of the distance flown")
    }

    @Test fun itIsSlowAtBothEndsLikeSomethingThrownAndCaught() {
        val early = distance(chip, flightPoint(chip, day, 0.1f))
        val late = distance(day, flightPoint(chip, day, 0.9f))
        val total = distance(chip, day)
        assertTrue(early < 0.08f * total, "the first tenth of the time covers well under a tenth of the way (it is still getting going, and rising): $early of $total")
        assertTrue(late < 0.08f * total, "and the last tenth is just as gentle, the other way: $late of $total")
    }

    @Test fun itNeverStraysFarFromTheLineBetweenTheTwo() {
        val total = distance(chip, day)
        for (i in 0..100) {
            val p = flightPoint(chip, day, i / 100f)
            assertTrue(p.x in minOf(chip.x, day.x) - 1f..maxOf(chip.x, day.x) + 1f, "x stays between the two: ${p.x}")
            assertTrue(abs(p.y - (chip.y + (day.y - chip.y) * (p.x - chip.x) / (day.x - chip.x))) <= DAY_OFF_FLIGHT_ARC * total + 1f, "never further off the line than the arc's height at $i%")
        }
    }

    @Test fun aTimeOutsideZeroToOneIsHeldAtTheEnds() {
        assertEquals(chip, flightPoint(chip, day, -0.5f))
        assertEquals(day.x, flightPoint(chip, day, 3f).x, 0.01f)
        assertEquals(day.y, flightPoint(chip, day, 3f).y, 0.01f)
    }

    @Test fun flyingBetweenTheSamePlaceAndItselfStaysPut() {
        val p = flightPoint(chip, chip, 0.5f)
        assertEquals(chip.x, p.x, 0.01f)
        assertEquals(chip.y, p.y, 0.01f)
    }

    @Test fun launchingHidesTheDaysOwnMarkerUntilTheFlightIsCalledOffOrLands() {
        val state = DayOffFlightState()
        assertFalse(state.flying, "nothing flies to begin with")
        assertEquals(0, state.nonce)
        state.launch()
        assertTrue(state.flying && state.wanted, "a launched flight hides the day's own 👾")
        assertEquals(1, state.nonce)
        state.launch()
        assertEquals(2, state.nonce, "every launch is a new flight")
        state.stop()
        assertFalse(state.flying, "calling it back shows the day's 👾 again")
        assertFalse(state.wanted)
        assertEquals(3, state.nonce, "and the overlay is told, so it stops")
    }
}
