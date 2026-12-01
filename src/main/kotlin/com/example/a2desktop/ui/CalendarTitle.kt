package com.example.a2desktop.ui

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

// The heading of the Calendar page. While the month in view is the current one it says today — "SUN 29 November 2026" (2026-11-29: "only the first three letters of the day, SUN for Sunday, then 29 November
// 2026"; it was "Friday 27th November (11) 2026" from 2026-11-27, with the full day name, the ordinal ending and the month's number in brackets) — so today is never hard to find; any other month says
// "December (12) 2026" (a day of the week and a date mean nothing for a month as a whole). Plain functions, unit-tested.

/** The heading for [month] when today is [today]: "SUN 29 November 2026" for the current month, "December (12) 2026" for another. */
internal fun calendarTitle(month: YearMonth, today: LocalDate): String {
    val name = month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    if (YearMonth.from(today) != month) return "$name (${month.monthValue}) ${month.year}"
    val day = today.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).take(3).uppercase(Locale.ENGLISH)
    return "$day ${today.dayOfMonth} $name ${month.year}"
}
