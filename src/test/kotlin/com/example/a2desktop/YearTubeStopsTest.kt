package com.example.a2desktop

import androidx.compose.ui.graphics.Color
import com.example.a2desktop.ui.YEAR_NEON_BLEND
import com.example.a2desktop.ui.yearTubeStops
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** How the colours of several habits on one day are laid along its single neon tube (2026-11-29: "connect the neon together", no black line between them): the plain numbers. */
class YearTubeStopsTest {
    private val red = Color(0xFFF44336)
    private val green = Color(0xFF4CAF50)
    private val blue = Color(0xFF2196F3)

    @Test fun noHabitsHaveNoStopsAndOneHabitIsItsOwnColourAllTheWay() {
        assertTrue(yearTubeStops(emptyList()).isEmpty())
        assertEquals(listOf(0f to red, 1f to red), yearTubeStops(listOf(red)))
    }

    @Test fun twoHabitsMeetInOneBlendWithNoGapAndEachHoldsItsColourInTheMiddleOfItsShare() {
        val stops = yearTubeStops(listOf(red, green))
        assertEquals(4, stops.size)
        assertEquals(0f, stops.first().first)
        assertEquals(1f, stops.last().first)
        assertEquals(listOf(red, red, green, green), stops.map { it.second })
        val positions = stops.map { it.first }
        assertEquals(positions.sorted(), positions, "left to right, never back")
        // The colours run into each other over a stretch round the half-way point, and nothing else (no stop of any other colour, no dark one, so no black line).
        val blendFrom = positions[1]
        val blendTo = positions[2]
        assertEquals(0.5f - YEAR_NEON_BLEND / 2f, blendFrom, 0.0001f)
        assertEquals(0.5f + YEAR_NEON_BLEND / 2f, blendTo, 0.0001f)
        assertTrue(blendFrom < 0.25f * 2f && blendTo > 0.5f, "the blend sits across the middle")
        assertTrue(0.25f < blendFrom && 0.75f > blendTo, "the middle of each share (a quarter and three quarters of the way) is still its own colour")
    }

    @Test fun threeHabitsGetEqualSharesAndTheMiddleOneHoldsItsColourAroundItsMiddle() {
        val stops = yearTubeStops(listOf(red, green, blue))
        assertEquals(listOf(red, red, green, green, blue, blue), stops.map { it.second })
        val positions = stops.map { it.first }
        assertEquals(positions.sorted(), positions)
        assertEquals(6, stops.size)
        // The first share's middle (1/6), the second's (1/2) and the third's (5/6) each fall in a stretch of that habit's own colour.
        fun colourAt(p: Float): Color {
            val i = stops.indexOfLast { it.first <= p }
            return stops[i].second
        }
        assertEquals(red, colourAt(1f / 6f))
        assertEquals(green, colourAt(0.5f))
        assertEquals(blue, colourAt(5f / 6f))
    }
}
