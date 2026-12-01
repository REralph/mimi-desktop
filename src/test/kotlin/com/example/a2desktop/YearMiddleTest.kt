package com.example.a2desktop

import com.example.a2desktop.ui.YEAR_NEON_LINE_CLEAR_DP
import com.example.a2desktop.ui.YearMiddle
import com.example.a2desktop.ui.yearLineOffsets
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What fills the see-through middle of a year square (2026-11-30: "add multiple lines inside each to give it a better neon, or a slight, very transparent shade of the colour"): where the thin lines stand, and that a narrow square
 * has none (they would run through its number). Plain numbers.
 */
class YearMiddleTest {
    @Test fun aWideSquareGetsTwoLinesAtEachEndWhereTheDefaultsPutThem() {
        assertEquals(listOf(5f, 10.5f), yearLineOffsets(102f, YearMiddle()))
    }

    @Test fun aNarrowSquareGetsNoLinesBecauseTheyWouldRunThroughItsNumber() {
        // The phone's squares are about 24 dp wide; the Month Overview on the narrowest PC window about 82 dp.
        for (width in listOf(15f, 19f, 24f, 28f)) assertEquals(emptyList<Float>(), yearLineOffsets(width, YearMiddle()), "at $width dp")
        assertEquals(listOf(5f, 10.5f), yearLineOffsets(82f, YearMiddle()))
    }

    @Test fun aLineNeverStandsWithinTheNumbersRoomOfTheMiddleHoweverManyAreAskedFor() {
        for (width in listOf(30f, 40f, 60f, 82f, 102f, 200f)) {
            val offsets = yearLineOffsets(width, YearMiddle(linesPerSide = 9))
            assertTrue(offsets.all { it < width / 2f - YEAR_NEON_LINE_CLEAR_DP }, "$width dp: $offsets")
        }
        assertTrue(yearLineOffsets(200f, YearMiddle(linesPerSide = 9)).size > 5, "a very wide square has room for plenty")
    }

    @Test fun theLinesAreSpacedAndInsetAsAskedAndNoneOrFewerMeansNoLines() {
        assertEquals(listOf(3f, 7f, 11f), yearLineOffsets(200f, YearMiddle(linesPerSide = 3, spacingDp = 4f, insetDp = 3f)))
        assertTrue(yearLineOffsets(200f, YearMiddle(linesPerSide = 0)).isEmpty())
        assertTrue(yearLineOffsets(200f, YearMiddle(linesPerSide = -2)).isEmpty())
    }

    @Test fun theDefaultMiddleIsAFaintWashAndTwoLinesDimmerThanTheTube() {
        val middle = YearMiddle()
        assertTrue(middle.tint in 0.05f..0.12f, "very transparent: ${middle.tint}")
        assertEquals(2, middle.linesPerSide)
        assertTrue(middle.brightness in 0.3f..0.8f, "dimmer than the tube, but there: ${middle.brightness}")
    }
}
