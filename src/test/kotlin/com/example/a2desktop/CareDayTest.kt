package com.example.a2desktop

import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.Place
import com.example.a2desktop.data.SkinCareStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.data.WeatherStore
import com.example.a2desktop.kindle.KindleServer
import com.example.a2desktop.kindle.KindleSettings
import com.example.a2desktop.kindle.RainForecastSource
import com.example.a2desktop.logic.CARE_DAY_STARTS_AT_HOUR
import com.example.a2desktop.logic.EveningKind
import com.example.a2desktop.logic.SeasonalUv
import com.example.a2desktop.logic.SkinCareLog
import com.example.a2desktop.logic.Supplement
import com.example.a2desktop.logic.WorkSchedule
import com.example.a2desktop.logic.careDayOf
import com.example.a2desktop.logic.followCareDay
import com.example.a2desktop.logic.planRoutine
import com.example.a2desktop.logic.skinNote
import com.example.a2desktop.logic.skinNoteFor
import java.net.HttpURLConnection
import java.net.URI
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The day the Supplements and the Skin care call "today" on the desktop (it begins at 03:00, so a late night is still the evening before): the rule itself, how the store keeps it beside the calendar's today, what the
 * Kindle page ticks on, and what the small line over an evening on the Skin care card says. Saturday 28 November 2026 is the day in these tests.
 */
class CareDayTest {
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 11, day, hour, minute)
    private fun nov(day: Int) = LocalDate.of(2026, 11, day)

    // ---- the care day ----

    @Test fun theCareDayBeginsAtThreeInTheMorning() {
        assertEquals(3, CARE_DAY_STARTS_AT_HOUR)
        assertEquals(nov(28), careDayOf(at(28, 3, 0)))
        assertEquals(nov(27), careDayOf(at(28, 2, 59)), "a minute before is still the evening before")
        assertEquals(nov(27), careDayOf(at(28, 0, 0)))
        assertEquals(nov(27), careDayOf(at(28, 0, 30)))
        assertEquals(nov(28), careDayOf(at(28, 23, 59)), "the evening before midnight is still its own day")
    }

    @Test fun theDayBeforeIsFoundAcrossAMonthAndAYear() {
        assertEquals(LocalDate.of(2026, 10, 31), careDayOf(LocalDateTime.of(2026, 11, 1, 1, 0)))
        assertEquals(LocalDate.of(2026, 12, 31), careDayOf(LocalDateTime.of(2027, 1, 1, 0, 30)))
    }

    @Test fun theSelectedDayFollowsTheCareDayOnlyIfItWasTheOneSelected() {
        assertEquals(nov(28), followCareDay(selected = nov(27), was = nov(27), now = nov(28)))
        assertEquals(nov(20), followCareDay(selected = nov(20), was = nov(27), now = nov(28)), "a day picked by hand stays")
    }

    // ---- the store ----

    @Test fun aStoreMadeWithJustADateKeepsTheCareDayTheSameAsIt() {
        val store = DesktopStore(nov(28))
        assertEquals(nov(28), store.today)
        assertEquals(nov(28), store.careToday)
    }

    @Test fun theStoreMovesBothDaysFromTheClockAndTheCareDayLagsUntilThree() {
        val store = DesktopStore(nov(27))
        store.refreshToday(at(27, 22, 0))
        assertEquals(nov(27), store.today); assertEquals(nov(27), store.careToday)
        store.refreshToday(at(28, 0, 30))
        assertEquals(nov(28), store.today, "the calendar has gone on to the 28th")
        assertEquals(nov(27), store.careToday, "the supplements and the skin care have not")
        store.refreshToday(at(28, 2, 59))
        assertEquals(nov(27), store.careToday)
        store.refreshToday(at(28, 3, 0))
        assertEquals(nov(28), store.careToday, "at 03:00 they follow")
        assertEquals(nov(28), store.today)
    }

    // ---- the Kindle page ----

    private val place = Place("Testville", 1.0, 2.0)

    private fun request(port: Int, path: String, post: String): Int {
        val c = URI("http://127.0.0.1:$port$path").toURL().openConnection() as HttpURLConnection
        c.instanceFollowRedirects = false
        c.requestMethod = "POST"
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        c.outputStream.use { it.write(post.toByteArray()) }
        return c.responseCode
    }

    @Test fun halfPastMidnightTheKindlePageTicksTheSupplementsOnTheEveningBeforeButTheHabitsOnTheCalendarDay() {
        val calendarDay = nov(19)
        val vitamins = VitaminStore()
        val store = DesktopStore(calendarDay).apply { loadSampleData() }
        val server = KindleServer(
            KindleSettings(key = "testkey9", place = place), store, null, SkinCareStore(), vitamins, CustomSupplementStore(), WeatherStore(),
            RainForecastSource({ place }, fetch = { error("no network in tests") }),
            clock = { calendarDay to LocalTime.of(0, 30) },
        ).start(bindPort = 0)
        try {
            val habit = store.habits.first { !it.isStreak }
            assertEquals(303, request(server.port, "/k/testkey9/do", "a=supp&id=b:CREATINE&at=supp"))
            assertEquals(true, vitamins.marksOn(nov(18))[Supplement.CREATINE], "the supplement went to the evening before (the 18th)")
            assertNull(vitamins.marksOn(calendarDay)[Supplement.CREATINE], "and not to the new date")
            assertEquals(303, request(server.port, "/k/testkey9/do", "a=habit&id=${habit.id}&at=habits"))
            assertTrue(habit.id in store.logs[calendarDay].orEmpty(), "a habit goes by the calendar day, as before")
            assertTrue(habit.id !in store.logs[nov(18)].orEmpty())
        } finally {
            server.stop()
        }
    }

    @Test fun fromThreeInTheMorningTheKindlePageTicksTheNewDay() {
        val calendarDay = nov(19)
        val vitamins = VitaminStore()
        val store = DesktopStore(calendarDay).apply { loadSampleData() }
        val server = KindleServer(
            KindleSettings(key = "testkey9", place = place), store, null, SkinCareStore(), vitamins, CustomSupplementStore(), WeatherStore(),
            RainForecastSource({ place }, fetch = { error("no network in tests") }),
            clock = { calendarDay to LocalTime.of(3, 0) },
        ).start(bindPort = 0)
        try {
            assertEquals(303, request(server.port, "/k/testkey9/do", "a=supp&id=b:CREATINE&at=supp"))
            assertEquals(true, vitamins.marksOn(calendarDay)[Supplement.CREATINE])
            assertNull(vitamins.marksOn(nov(18))[Supplement.CREATINE])
        } finally {
            server.stop()
        }
    }

    // ---- the line over an evening ----

    @Test fun theSkinNoteIsTheSameOnTheDesktop() {
        assertEquals(skinNote(EveningKind.REST, EveningKind.BRIGHTEN, beforeSkipped = false), "Rest day · day before: Vitamin C")
        assertEquals(skinNote(EveningKind.GLYCOLIC, EveningKind.REST, beforeSkipped = false), "Day before: rest")
        assertEquals(skinNote(EveningKind.REST, EveningKind.GLYCOLIC, beforeSkipped = true), "Rest day · day before: rest")
        assertEquals(skinNote(EveningKind.REST, null, beforeSkipped = false), "Rest day")
        assertEquals(skinNote(EveningKind.CALM, null, beforeSkipped = false), "")
    }

    @Test fun eachEveningOfTheRealRoutineNamesTheEveningBeforeIt() {
        val start = nov(20)
        val log = SkinCareLog()
        val routine = planRoutine(nov(28), start, 2, log, WorkSchedule.EMPTY, SeasonalUv, null)
        val byDate = routine.associateBy { it.date }
        routine.filter { it.date.isAfter(start) }.forEach { day ->
            val before = byDate.getValue(day.date.minusDays(1)).eveningKind
            val note = skinNoteFor(day, routine, log)
            assertEquals(if (before == EveningKind.REST) "rest" else before.label, note.substringAfter("ay before: "), "${day.date}: $note")
            assertEquals(day.eveningKind == EveningKind.REST, note.startsWith("Rest day"))
        }
    }
}
