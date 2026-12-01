package com.example.a2desktop

import com.example.a2desktop.ui.calendarTitle
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Calendar's heading (2026-11-29): today while the month in view is the current one — "SUN 29 November 2026" — and "December (12) 2026" for any other month. */
class CalendarTitleTest {
    @Test fun theCurrentMonthSaysTheFirstThreeLettersOfTheDayTheDateTheMonthInFullAndTheYear() {
        assertEquals("SUN 29 November 2026", calendarTitle(YearMonth.of(2026, 11), LocalDate.of(2026, 11, 29)))
        assertEquals("FRI 27 November 2026", calendarTitle(YearMonth.of(2026, 11), LocalDate.of(2026, 11, 27)))
        assertEquals("MON 30 November 2026", calendarTitle(YearMonth.of(2026, 11), LocalDate.of(2026, 11, 30)))
        assertEquals("WED 2 December 2026", calendarTitle(YearMonth.of(2026, 12), LocalDate.of(2026, 12, 2)))
        assertEquals("THU 1 January 2026", calendarTitle(YearMonth.of(2026, 1), LocalDate.of(2026, 1, 1)))
    }

    @Test fun everyDayOfTheWeekIsItsFirstThreeLettersInCapitals() {
        // Monday 2 November 2026 to Sunday 8 November.
        val names = (2..8).map { calendarTitle(YearMonth.of(2026, 11), LocalDate.of(2026, 11, it)).substringBefore(' ') }
        assertEquals(listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"), names)
    }

    @Test fun thereIsNoOrdinalEndingAndNoMonthNumberInBracketsOnTodaysHeading() {
        val title = calendarTitle(YearMonth.of(2026, 11), LocalDate.of(2026, 11, 22))
        assertEquals("SUN 22 November 2026", title)
        assertEquals(false, Regex("[0-9](st|nd|rd|th)").containsMatchIn(title), "no 22nd")
        assertEquals(false, "(" in title, "no (11)")
    }

    @Test fun anotherMonthJustSaysItsNameNumberAndYear() {
        val today = LocalDate.of(2026, 11, 29)
        assertEquals("December (12) 2026", calendarTitle(YearMonth.of(2026, 12), today))
        assertEquals("October (10) 2026", calendarTitle(YearMonth.of(2026, 10), today))
        assertEquals("November (11) 2027", calendarTitle(YearMonth.of(2027, 11), today), "the same month of another year is another month")
        assertEquals("September (9) 2025", calendarTitle(YearMonth.of(2025, 9), today))
    }
}
