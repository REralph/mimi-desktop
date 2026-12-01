package com.example.a2desktop

import com.example.a2desktop.ui.WHEEL_HIDE_MS
import com.example.a2desktop.ui.gridAnchor
import com.example.a2desktop.ui.gridWeeks
import com.example.a2desktop.ui.monthOfIndex
import com.example.a2desktop.ui.monthPosition
import com.example.a2desktop.ui.monthPositionAt
import com.example.a2desktop.ui.monthShownAt
import com.example.a2desktop.ui.monthStartRow
import com.example.a2desktop.ui.wheelAlpha
import com.example.a2desktop.ui.wheelMonths
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The month wheel (2026-11-29): where it is as the month grid scrolls, and how bright each month on it is. */
class MonthWheelTest {
    private val today = LocalDate.of(2026, 11, 29)
    private val anchor = gridAnchor(today)

    private fun index(month: YearMonth) = month.year * 12 + month.monthValue - 1

    @Test fun aDatesPositionIsItsMonthsNumberAndHowFarThroughTheMonthItIs() {
        assertEquals(index(YearMonth.of(2026, 11)), floor(monthPosition(LocalDate.of(2026, 11, 1))).toInt())
        assertEquals(index(YearMonth.of(2026, 11)), floor(monthPosition(LocalDate.of(2026, 11, 30))).toInt(), "the last day is still November's")
        val positions = (1..30).map { monthPosition(LocalDate.of(2026, 11, it)) }
        assertTrue(positions.zipWithNext().all { (a, b) -> b > a }, "later in the month is further round the wheel")
        assertEquals(index(YearMonth.of(2026, 11)) + 14.5f / 30f, monthPosition(LocalDate.of(2026, 11, 15)), 0.0001f, "the 15th is just short of the middle of a 30-day month")
    }

    @Test fun theMonthOfANumberIsFoundAcrossYears() {
        assertEquals(YearMonth.of(2026, 11), monthOfIndex(index(YearMonth.of(2026, 11))))
        assertEquals(YearMonth.of(2027, 1), monthOfIndex(index(YearMonth.of(2026, 12)) + 1))
        assertEquals(YearMonth.of(2025, 12), monthOfIndex(index(YearMonth.of(2026, 1)) - 1))
    }

    @Test fun theWheelAgreesWithTheMonthNameAboveTheGridAtEveryRestingPlace() {
        for (top in 0 until gridWeeks(today) - 8) {
            assertEquals(index(monthShownAt(anchor, top)), floor(monthPositionAt(anchor, top, 0f)).toInt(), "row $top on top")
        }
    }

    @Test fun aMonthRestingWithItsFirstWeekAtTheTopIsInThatMonthOnTheWheel() {
        var month = YearMonth.of(2021, 1)
        while (!month.isAfter(YearMonth.of(2031, 12))) {
            assertEquals(index(month), floor(monthPositionAt(anchor, monthStartRow(anchor, month), 0f)).toInt(), "resting on $month")
            month = month.plusMonths(1)
        }
    }

    @Test fun scrollingARowAtATimeTurnsTheWheelForwardAndNeverBack() {
        val start = monthStartRow(anchor, YearMonth.of(2026, 11))
        val positions = (0 until 30).flatMap { row -> (0 until 10).map { step -> monthPositionAt(anchor, start + row, step / 10f) } }
        assertTrue(positions.zipWithNext().all { (a, b) -> b >= a }, "every step on moves the wheel on")
        assertTrue(positions.last() - positions.first() in 5f..9f, "thirty weeks is about seven months: ${positions.last() - positions.first()}")
    }

    @Test fun theMiddleMonthIsFullAndTheOnesAboveAndBelowAreEightyPercentThenTheyFadeAway() {
        assertEquals(1f, wheelAlpha(0f))
        assertEquals(0.8f, wheelAlpha(1f), 0.0001f)
        assertEquals(0.8f, wheelAlpha(-1f), 0.0001f)
        assertEquals(0f, wheelAlpha(2.2f))
        assertEquals(0f, wheelAlpha(-3f))
        val steps = (0..22).map { wheelAlpha(it / 10f) }
        assertTrue(steps.zipWithNext().all { (a, b) -> b <= a + 1e-6f }, "the further from the middle, the dimmer: $steps")
        assertEquals(wheelAlpha(0.7f), wheelAlpha(-0.7f), 0f, "the same above and below")
    }

    @Test fun theWheelAtTheMiddleOfNovemberHasNovemberInTheMiddleAndTheMonthsEitherSideDimmer() {
        val months = wheelMonths(index(YearMonth.of(2026, 11)) + 0.5f)
        val byMonth = months.associateBy { it.month }
        assertEquals(1f, byMonth.getValue(YearMonth.of(2026, 11)).alpha, 0.0001f)
        assertEquals(0f, byMonth.getValue(YearMonth.of(2026, 11)).offset, 0.0001f, "in the middle")
        assertEquals(-1f, byMonth.getValue(YearMonth.of(2026, 10)).offset, 0.0001f, "October is one above")
        assertEquals(1f, byMonth.getValue(YearMonth.of(2026, 12)).offset, 0.0001f, "December one below")
        assertEquals(0.8f, byMonth.getValue(YearMonth.of(2026, 10)).alpha, 0.0001f)
        assertEquals(0.8f, byMonth.getValue(YearMonth.of(2026, 12)).alpha, 0.0001f)
        assertTrue(byMonth.getValue(YearMonth.of(2026, 9)).alpha < 0.2f, "two away it is nearly gone")
        assertTrue(YearMonth.of(2026, 7) !in byMonth, "and further away it is not there at all")
        assertEquals(months.sortedBy { it.offset }.map { it.month }, months.map { it.month }, "listed from the top down")
    }

    @Test fun asTheWheelTurnsTheNextMonthComesInDimAndBrightensTowardTheMiddle() {
        val atNovember = index(YearMonth.of(2026, 11)) + 0.5f
        val december = { position: Float -> wheelMonths(position).firstOrNull { it.month == YearMonth.of(2026, 12) }?.alpha ?: 0f }
        val alphas = (0..10).map { december(atNovember + it / 10f) }
        assertTrue(alphas.zipWithNext().all { (a, b) -> b >= a - 1e-6f }, "December brightens as it comes up: $alphas")
        assertEquals(1f, alphas.last(), 0.0001f, "and is full when it reaches the middle")
        assertTrue(abs(alphas.first() - 0.8f) < 0.0001f)
    }

    @Test fun theWheelStaysFiveSecondsAfterTheScrollingStops() {
        assertEquals(5_000L, WHEEL_HIDE_MS)
    }
}
