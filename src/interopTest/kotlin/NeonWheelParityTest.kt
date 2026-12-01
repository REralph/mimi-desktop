package com.example.a2desktop

import com.example.a2.ui.calendar.WHEEL_DAYS as PHONE_DAYS
import com.example.a2.ui.calendar.WHEEL_MONTHS as PHONE_MONTHS
import com.example.a2.ui.calendar.dateAt as phoneDateAt
import com.example.a2.ui.calendar.dateIndex as phoneDateIndex
import com.example.a2.ui.calendar.dateLabel as phoneDateLabel
import com.example.a2.ui.calendar.dateWithMonthIndex as phoneDateWithMonthIndex
import com.example.a2.ui.calendar.monthIndex as phoneMonthIndex
import com.example.a2.ui.calendar.monthLabel as phoneMonthLabel
import com.example.a2.ui.calendar.wheelLook as phoneWheelLook
import com.example.a2desktop.ui.WHEEL_DAYS
import com.example.a2desktop.ui.WHEEL_MONTHS
import com.example.a2desktop.ui.dateAt
import com.example.a2desktop.ui.dateIndex
import com.example.a2desktop.ui.dateLabel
import com.example.a2desktop.ui.dateWithMonthIndex
import com.example.a2desktop.ui.monthIndex
import com.example.a2desktop.ui.monthLabel
import com.example.a2desktop.ui.wheelLook
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The neon scroll wheels are one file carried by both apps. This fails if the phone's copy and the desktop's ever differ in anything but the package
 * line — and checks, on the phone's own compiled copy, that its date and month arithmetic and its look give the same answers.
 */
class NeonWheelParityTest {
    private fun code(path: String) = File(path).readLines().filter { it.isNotBlank() && !it.trimStart().startsWith("//") && !it.startsWith("package ") }

    @Test fun thePhoneAndTheDesktopCarryTheSameFile() {
        assertEquals(
            code("build/phone-link/com/example/a2/ui/calendar/NeonWheelPicker.kt"),
            code("src/main/kotlin/com/example/a2desktop/ui/NeonWheelPicker.kt"),
            "NeonWheelPicker.kt has drifted between the phone and desktop projects",
        )
    }

    @Test fun theDayOffCalendarIsTheSameFileOnThePhoneAndTheDesktopToo() {
        // The month calendar on the phone's 👾 page, now also in the desktop's 👾 card: one file, so the two always look and act alike.
        assertEquals(
            code("build/phone-link/com/example/a2/ui/calendar/DayOffCalendar.kt"),
            code("src/main/kotlin/com/example/a2desktop/ui/DayOffCalendar.kt"),
            "DayOffCalendar.kt has drifted between the phone and desktop projects",
        )
    }

    @Test fun thePhonesCopyGivesTheSameAnswers() {
        assertEquals(WHEEL_DAYS, PHONE_DAYS)
        assertEquals(WHEEL_MONTHS, PHONE_MONTHS)
        val today = LocalDate.of(2026, 11, 11)
        for (i in listOf(0, 1, 19, 365, WHEEL_DAYS - 1)) {
            assertEquals(dateAt(today, i), phoneDateAt(today, i))
            assertEquals(dateLabel(dateAt(today, i)), phoneDateLabel(dateAt(today, i)))
        }
        for (date in listOf(LocalDate.of(2026, 1, 1), today, LocalDate.of(2026, 12, 3), LocalDate.of(2027, 1, 31), LocalDate.of(2100, 1, 1))) {
            assertEquals(dateIndex(today, date), phoneDateIndex(today, date))
            assertEquals(monthIndex(today, date), phoneMonthIndex(today, date))
            for (m in listOf(0, 1, 2, 5)) assertEquals(dateWithMonthIndex(today, date, m), phoneDateWithMonthIndex(today, date, m))
        }
        for (m in 0 until WHEEL_MONTHS) assertEquals(monthLabel(today, YearMonth.of(2026, 11).plusMonths(m.toLong())), phoneMonthLabel(today, YearMonth.of(2026, 11).plusMonths(m.toLong())))
        for (d in listOf(0f, 0.3f, 1f, 1.7f, 2f, 5f)) {
            val a = wheelLook(d)
            val b = phoneWheelLook(d)
            assertEquals(listOf(a.alpha, a.scale, a.emphasis, a.glow), listOf(b.alpha, b.scale, b.emphasis, b.glow), "look at $d rows")
        }
    }
}
