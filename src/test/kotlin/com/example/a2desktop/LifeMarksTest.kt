package com.example.a2desktop

import androidx.compose.ui.graphics.Color
import com.example.a2desktop.logic.LIFE_MONTHS
import com.example.a2desktop.logic.fiveYearMarkPassed
import com.example.a2desktop.logic.fiveYearMarksPassed
import com.example.a2desktop.logic.isFiveYearMark
import com.example.a2desktop.logic.lifeMonthSeason
import com.example.a2desktop.logic.lifeProgress
import com.example.a2desktop.ui.drawLifeBlock
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The green five-year marks (age 5, 10 ... 75) on the desktop's Life page, same as the phone's page 0.21. */
class LifeMarksTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    @Test fun theMarksAreAges5To75InStepsOfFive() {
        val marked = (0..80).filter { isFiveYearMark(it) }
        assertEquals(listOf(5, 10, 15, 20, 25, 30, 35, 40, 45, 50, 55, 60, 65, 70, 75), marked)
    }

    @Test fun aMarkIsPassedExactlyWhenThatManyWholeYearsAreDone() {
        val dob = d(1998, 3, 12)
        val exactly28 = lifeProgress(dob, d(2026, 3, 12))
        assertTrue(fiveYearMarkPassed(25, exactly28))
        assertTrue(!fiveYearMarkPassed(30, exactly28))
        assertEquals(5, fiveYearMarksPassed(exactly28))
        assertEquals(5, fiveYearMarksPassed(lifeProgress(dob, d(2028, 3, 11)))) // the day before the 30th birthday
        assertEquals(6, fiveYearMarksPassed(lifeProgress(dob, d(2028, 3, 12)))) // the 30th birthday itself
    }

    @Test fun theCountMatchesTheCompletedSquaresAtTheEdges() {
        val dob = d(2000, 1, 1)
        assertEquals(0, fiveYearMarksPassed(lifeProgress(dob, d(2000, 1, 1))))
        assertEquals(0, fiveYearMarksPassed(lifeProgress(dob, d(2004, 12, 31))))
        assertEquals(1, fiveYearMarksPassed(lifeProgress(dob, d(2005, 1, 1))))
        assertEquals(15, fiveYearMarksPassed(lifeProgress(dob, d(2075, 1, 1))))
        assertEquals(15, fiveYearMarksPassed(lifeProgress(dob, d(2090, 6, 1)))) // over 80: all of them, never more
    }

    // dob 1 Jan 2000 and 28 years 4 months 8 days old: the marks at 5, 10, 15, 20, 25 are reached (5), the other 10 are ahead.
    private val dob = LocalDate.of(2000, 1, 1)
    private val today = dob.plusYears(28).plusMonths(4).plusDays(8)
    private val seasons = Array(LIFE_MONTHS) { lifeMonthSeason(dob, it) }
    private fun block(firstYear: Int, years: Int) =
        renderCanvas(480, 40 * years) { drawLifeBlock(firstYear, years, seasons, lifeProgress(dob, today), null, 1f, Color.White) }

    /** The green line across the top of a row is drawn 1.5 dp thick at the very top of its 40 px slot: look at its first pixel row, over a gap. */
    private fun lineAt(image: java.awt.image.BufferedImage, row: Int): Triple<Int, Int, Int> {
        val x = 20 + 40 * 4 // the middle of a slot, where the line is 6 px clear of the square below it
        val y = row * 40
        return Triple(image.r(x, y), image.g(x, y), image.b(x, y))
    }

    @Test fun theGridDrawsGreenLinesSolidForReachedMarksAndFadedForTheOnesAhead() {
        // Ages 0-19: marks at 5, 10, 15 (rows 5, 10, 15) are all reached: solid green 0x4ADE80 (74, 222, 128).
        val first = block(0, 20)
        for (row in listOf(5, 10, 15)) {
            val (r, g, b) = lineAt(first, row)
            assertTrue(g > 190 && r < 130 && g > r + 80, "age $row: solid green line expected, got ($r, $g, $b)")
        }
        // Ages 20-39: 20 and 25 (rows 0 and 5) are reached, 30 and 35 (rows 10 and 15) are still ahead: the same green at 45%.
        val second = block(20, 20)
        for (row in listOf(0, 5)) {
            val (r, g, b) = lineAt(second, row)
            assertTrue(g > 190 && r < 130, "age ${20 + row}: solid green line expected, got ($r, $g, $b)")
        }
        for (row in listOf(10, 15)) {
            val (r, g, b) = lineAt(second, row)
            assertTrue(g in 70..170 && g > r + 25, "age ${20 + row}: faded green line expected, got ($r, $g, $b)")
        }
        // Every other row top is just the dark gap between two bands (maybe a little glow in it): no green line.
        for (row in listOf(1, 4, 6, 9, 11, 14, 16, 19)) {
            val (r, g, b) = lineAt(second, row)
            assertTrue(g - maxOf(r, b) < 30, "age ${20 + row}: no green line expected, got ($r, $g, $b)")
        }
    }
}
