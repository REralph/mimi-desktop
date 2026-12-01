package com.example.a2desktop

import com.example.a2desktop.ui.GRID_YEARS_AHEAD
import com.example.a2desktop.ui.GRID_YEARS_BACK
import com.example.a2desktop.ui.MONTH_LINE_MARGIN_DP
import com.example.a2desktop.ui.MonthLineEdges
import com.example.a2desktop.ui.monthLineEdges
import com.example.a2desktop.ui.firstOfMonthColumn
import com.example.a2desktop.ui.gridAnchor
import com.example.a2desktop.ui.gridRowMonday
import com.example.a2desktop.ui.gridRowOf
import com.example.a2desktop.ui.gridWeeks
import com.example.a2desktop.ui.monthShownAt
import com.example.a2desktop.ui.monthStartRow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The dates behind the Calendar's scrolling month grid: which week is which row, which month a position shows, and where a month begins in a week. */
class MonthScrollTest {
    private val today = LocalDate.of(2026, 11, 11)
    private val anchor = gridAnchor(today)

    @Test fun theGridStartsOnTheMondayOfTheWeekWithNewYearFiveYearsBack() {
        assertEquals(DayOfWeek.MONDAY, anchor.dayOfWeek)
        assertEquals(LocalDate.of(2020, 12, 28), anchor, "1 January 2021 is a Friday: its week starts on Mon 28 Dec 2020")
        assertEquals(0, gridRowOf(anchor, LocalDate.of(2021, 1, 1)))
        assertEquals(0, gridRowOf(anchor, LocalDate.of(2020, 12, 28)))
    }

    @Test fun theGridGoesOnToTheWeekWithTheLastDayOfTheYearFiveYearsAhead() {
        val lastRow = gridWeeks(today) - 1
        val lastMonday = gridRowMonday(anchor, lastRow)
        assertTrue(!lastMonday.isAfter(LocalDate.of(GRID_YEARS_AHEAD + 2026, 12, 31)) && !lastMonday.plusDays(6).isBefore(LocalDate.of(GRID_YEARS_AHEAD + 2026, 12, 31)), "the last row holds 31 Dec 2031: $lastMonday")
        assertEquals(LocalDate.of(2021, 1, 1).year, 2026 - GRID_YEARS_BACK)
        assertTrue(gridWeeks(today) in 570..580, "about eleven years of weeks: ${gridWeeks(today)}")
    }

    @Test fun aRowIsItsMondayAndAWeekHoldsSevenDays() {
        val row = gridRowOf(anchor, today)
        assertEquals(LocalDate.of(2026, 11, 9), gridRowMonday(anchor, row), "Wed 11 Nov 2026 is in the week of Mon 9 Nov")
        assertEquals(row, gridRowOf(anchor, LocalDate.of(2026, 11, 15)), "Sunday is still that week")
        assertEquals(row + 1, gridRowOf(anchor, LocalDate.of(2026, 11, 16)))
    }

    @Test fun aMonthRestsWithTheWeekOfItsFirstDayAtTheTop() {
        assertEquals(LocalDate.of(2026, 10, 26), gridRowMonday(anchor, monthStartRow(anchor, YearMonth.of(2026, 11))), "1 Nov 2026 is a Sunday, in the week that starts on Mon 26 Oct")
        assertEquals(LocalDate.of(2026, 11, 30), gridRowMonday(anchor, monthStartRow(anchor, YearMonth.of(2026, 12))), "1 Dec is a Tuesday")
        assertEquals(LocalDate.of(2027, 2, 1), gridRowMonday(anchor, monthStartRow(anchor, YearMonth.of(2027, 2))), "1 Feb 2027 is a Monday: the week starts on it")
    }

    @Test fun withAMonthsFirstWeekAtTheTopTheMonthShownIsThatMonthForEveryMonthInTheGrid() {
        var month = YearMonth.of(2021, 1)
        val last = YearMonth.of(2031, 12)
        while (!month.isAfter(last)) {
            assertEquals(month, monthShownAt(anchor, monthStartRow(anchor, month)), "resting on $month")
            month = month.plusMonths(1)
        }
    }

    @Test fun theMonthShownChangesWhenMostOfTheRowsInViewBelongToTheNextOne() {
        val novemberTop = monthStartRow(anchor, YearMonth.of(2026, 11))
        assertEquals(YearMonth.of(2026, 11), monthShownAt(anchor, novemberTop + 1), "from Mon 2 Nov: the third row is Mon 16 Nov")
        assertEquals(YearMonth.of(2026, 11), monthShownAt(anchor, novemberTop + 2), "from Mon 9 Nov: the third row is Mon 23 Nov")
        assertEquals(YearMonth.of(2026, 12), monthShownAt(anchor, novemberTop + 3), "from Mon 16 Nov the third row is Mon 30 Nov, whose Thursday (3 Dec) is in December: most of what is in view is December now")
    }

    @Test fun aNewMonthBeginsInTheColumnOfItsFirstDay() {
        assertEquals(6, firstOfMonthColumn(LocalDate.of(2026, 10, 26)), "1 Nov 2026 is a Sunday")
        assertEquals(1, firstOfMonthColumn(LocalDate.of(2026, 11, 30)), "1 Dec 2026 is a Tuesday")
        assertEquals(0, firstOfMonthColumn(LocalDate.of(2027, 2, 1)), "1 Feb 2027 is a Monday")
        assertNull(firstOfMonthColumn(LocalDate.of(2026, 11, 9)), "no month begins in the week of Mon 9 Nov")
    }

    @Test fun theSkinCarePlanForTheGridsCodesReachesWellOverAYearAhead() {
        assertTrue(com.example.a2desktop.ui.GRID_PLAN_DAYS in 800..1500, "about three years of evenings are planned for the codes: ${com.example.a2desktop.ui.GRID_PLAN_DAYS}")
    }

    // ---- the gap at the month line (2026-12-01: "keep a gap at the line between the months, make both boxes smaller") ----

    @Test fun theCellsBesideTheMonthLineKnowWhichSideFacesIt() {
        // 1 December 2026 is a Tuesday: its cell's top and left edge face the line; 30 November (a Monday, the last day of its month) has the line to its right and below it.
        assertEquals(MonthLineEdges(top = true, start = true), monthLineEdges(LocalDate.of(2026, 12, 1)))
        assertEquals(MonthLineEdges(bottom = true, end = true), monthLineEdges(LocalDate.of(2026, 11, 30)))
        assertEquals(MonthLineEdges(), monthLineEdges(LocalDate.of(2026, 12, 15)), "the middle of a month has no line beside it")
        // A month that begins on a Monday has the line straight across above its first row, and the Sunday before it only below.
        assertEquals(MonthLineEdges(top = true), monthLineEdges(LocalDate.of(2026, 6, 1)))
        assertEquals(MonthLineEdges(bottom = true), monthLineEdges(LocalDate.of(2026, 5, 31)))
        assertTrue(MONTH_LINE_MARGIN_DP > 0)
    }

    @Test fun everyCellNextToALineHasTheMatchingCellOnTheOtherSideOfIt() {
        var d = LocalDate.of(2026, 1, 1)
        while (d.year == 2026) {
            val e = monthLineEdges(d)
            assertEquals(d.minusWeeks(1).month != d.month, e.top, "$d: the cell above is last month's")
            assertEquals(d.plusWeeks(1).month != d.month, e.bottom, "$d: the cell below is next month's")
            if (e.start) assertTrue(monthLineEdges(d.minusDays(1)).end, "$d: the day before has the line on its right")
            if (e.end) assertTrue(monthLineEdges(d.plusDays(1)).start, "$d: the day after has the line on its left")
            d = d.plusDays(1)
        }
    }

    @Test fun everyMonthInTheGridBeginsInExactlyOneRow() {
        val rows = (0 until gridWeeks(today)).count { firstOfMonthColumn(gridRowMonday(anchor, it)) != null }
        // January 2021 to December 2031 is 132 months, and the last row (Mon 29 Dec 2031 to Sun 4 Jan 2032) also holds 1 January 2032: every month's 1st sits in exactly one row, 133 in all.
        assertEquals(133, rows)
    }
}
