package com.example.a2desktop

import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.Place
import com.example.a2desktop.data.SkinCareStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.data.WeatherStore
import com.example.a2desktop.kindle.HourPoint
import com.example.a2desktop.kindle.KindleServer
import com.example.a2desktop.kindle.KindleSettings
import com.example.a2desktop.kindle.RainForecastSource
import com.example.a2desktop.kindle.halvesByDay
import com.example.a2desktop.kindle.kindlePageHtml
import com.example.a2desktop.kindle.monthCells
import com.example.a2desktop.kindle.parseRainForecast
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Kindle page: its weather halves, month grid, HTML, key, and that its ticks change Mimi's data like the window's do. No network. */
class KindlePageTest {
    private val today = LocalDate.of(2026, 11, 18)
    private val place = Place("Testville", 1.0, 2.0)

    // ---- weather: morning / evening ----

    @Test fun morningAndEveningTakeTheHighestRainChanceOfTheirHours() {
        val hours = (0 until 24).map { h -> HourPoint(LocalDateTime.of(2026, 11, 18, h, 0), if (h == 8) 70 else if (h == 20) 30 else 5, if (h == 8) 63 else 3) }
        val day = halvesByDay(hours, mapOf(today to (12.0 to 4.0))).single()
        assertEquals(70, day.morning!!.rainPct)
        assertEquals(63, day.morning!!.code)
        assertEquals(30, day.evening!!.rainPct)
        assertEquals(12.0, day.hi)
    }

    @Test fun hoursOutsideTheTwoHalvesDoNotCount() {
        val hours = listOf(HourPoint(LocalDateTime.of(2026, 11, 18, 13, 0), 99, 65), HourPoint(LocalDateTime.of(2026, 11, 18, 23, 0), 99, 65))
        val day = halvesByDay(hours, emptyMap()).single()
        assertNull(day.morning)
        assertNull(day.evening)
    }

    @Test fun parsesOpenMeteo() {
        val body = """{"hourly":{"time":["2026-11-18T07:00","2026-11-18T18:00","2026-11-19T07:00"],
            "precipitation_probability":[80,null,10],"weather_code":[61,3,null]},
            "daily":{"time":["2026-11-18","2026-11-19"],"temperature_2m_max":[13.4,null],"temperature_2m_min":[5.1,3.0]}}"""
        val days = parseRainForecast(body)
        assertEquals(listOf(today), days.map { it.date }, "a day with nothing usable (no coded hour, no high) is left out")
        assertEquals(80, days[0].morning!!.rainPct)
        assertEquals(0, days[0].evening!!.rainPct, "missing chance counts as 0")
        assertEquals(13.4 to 5.1, days[0].hi to days[0].lo)
    }

    @Test fun keepsTheLastGoodForecastWhenAFetchFails() {
        var now = 0L
        var fail = false
        val body = """{"hourly":{"time":["2026-11-18T07:00"],"precipitation_probability":[40],"weather_code":[3]},"daily":{"time":[],"temperature_2m_max":[],"temperature_2m_min":[]}}"""
        val src = RainForecastSource({ place }, clock = { now }, fetch = { if (fail) error("offline") else body })
        src.refreshNow(place)
        assertNotNull(src.current())
        fail = true
        now = 2 * 3_600_000
        src.refreshNow(place)
        assertNotNull(src.current(), "a failed fetch keeps the last good one")
        now = 7 * 3_600_000
        src.refreshNow(place)
        assertNull(src.current(), "too old: unavailable rather than old numbers")
    }

    // ---- calendar ----

    @Test fun monthGridIsWholeMondayFirstWeeksWithShiftsAndOff() {
        val nov = YearMonth.of(2026, 11)
        val cells = monthCells(nov, { d -> if (d.dayOfMonth == 17) LocalTime.of(7, 0) to LocalTime.of(15, 30) else null }, { d -> d.dayOfMonth == 20 })
        assertEquals(0, cells.size % 7)
        assertEquals(LocalDate.of(2026, 10, 26), cells.first().date, "starts on the Monday before the 1st")
        assertFalse(cells.first().inMonth)
        val c17 = cells.first { it.date == LocalDate.of(2026, 11, 17) }
        assertEquals("07:00" to "15:30", c17.start to c17.end)
        assertTrue(cells.first { it.date == LocalDate.of(2026, 11, 20) }.off)
    }

    // ---- settings ----

    @Test fun aKeyIsMadeOnceAndKept() {
        val file = Files.createTempDirectory("kindle").resolve("kindle.json").toFile()
        val first = KindleSettings.load(file)
        assertEquals(8, first.key.length)
        assertEquals(first.key, KindleSettings.load(file).key)
        assertEquals(KindleSettings.DEFAULT_PORT, first.port)
    }

    // ---- the page and its ticks, through real HTTP on a spare port ----

    private fun server(skin: SkinCareStore = SkinCareStore()): Pair<KindleServer, DesktopStore> {
        val store = DesktopStore(today).apply { loadSampleData() }
        val settings = KindleSettings(key = "testkey9", place = place)
        val rain = RainForecastSource({ place }, fetch = { error("no network in tests") })
        val s = KindleServer(settings, store, null, skin, VitaminStore(), CustomSupplementStore(), WeatherStore(), rain,
            clock = { today to LocalTime.of(9, 30) }).start(bindPort = 0)
        return s to store
    }

    private fun request(port: Int, path: String, post: String? = null): Pair<Int, String> {
        val c = URI("http://127.0.0.1:$port$path").toURL().openConnection() as HttpURLConnection
        c.instanceFollowRedirects = false
        if (post != null) {
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            c.outputStream.use { it.write(post.toByteArray()) }
        }
        val code = c.responseCode
        val body = (if (code >= 400) c.errorStream else c.inputStream)?.readBytes()?.toString(Charsets.UTF_8).orEmpty()
        return code to (if (code == 303) c.getHeaderField("Location") else body)
    }

    @Test fun onlyTheAddressWithTheKeyShowsThePage() {
        val (s, _) = server()
        try {
            assertEquals(404, request(s.port, "/").first)
            assertEquals(404, request(s.port, "/k/wrongkey").first)
            val (code, html) = request(s.port, "/k/testkey9")
            assertEquals(200, code)
            assertTrue("Wednesday 18 November" in html)
            assertTrue("Habits today" in html && "Skin care tonight" in html && "Vitamins today" in html && "Shifts" in html)
            assertTrue("Weather unavailable" in html, "no network: says so")
            assertFalse("<script" in html, "no scripts for the Kindle browser")
        } finally {
            s.stop()
        }
    }

    @Test fun aSkinCareProductTakenOffTheListIsLeftOutOfTonightOnThePageToo() {
        val everything = SkinCareStore().also { skin -> com.example.a2desktop.logic.REMOVABLE_PRODUCTS.forEach { skin.retire(it) } }
        val (kept, _) = server()
        val (removed, _) = server(everything)
        try {
            val keptHtml = request(kept.port, "/k/testkey9").second
            val removedHtml = request(removed.port, "/k/testkey9").second
            assertNotEquals(keptHtml, removedHtml, "the page plans tonight without the removed products")
            assertTrue("Rest night" in removedHtml, "with every product off the list tonight is a blank rest night")
        } finally {
            kept.stop()
            removed.stop()
        }
    }

    @Test fun tickingAHabitOnThePageRecordsItAndComesBack() {
        val (s, store) = server()
        try {
            val habit = store.habits.first { !it.isStreak }
            val before = habit.id in store.logs[today].orEmpty()
            val (code, location) = request(s.port, "/k/testkey9/do", "a=habit&id=${habit.id}&m=2026-11&at=habits")
            assertEquals(303, code)
            assertEquals("/k/testkey9?m=2026-11#habits", location)
            assertNotEquals(before, habit.id in store.logs[today].orEmpty())
            request(s.port, "/k/testkey9/do", "a=habit&id=${habit.id}&m=2026-11&at=habits")
            assertEquals(before, habit.id in store.logs[today].orEmpty(), "second tap takes it back")
        } finally {
            s.stop()
        }
    }

    @Test fun wrongKeyCannotTick() {
        val (s, store) = server()
        try {
            val habit = store.habits.first { !it.isStreak }
            val before = store.logs[today].orEmpty()
            assertEquals(404, request(s.port, "/k/nope/do", "a=habit&id=${habit.id}").first)
            assertEquals(before, store.logs[today].orEmpty())
        } finally {
            s.stop()
        }
    }

    @Test fun pageTextIsEscaped() {
        val v = KindleServer.query("a=%3Cb%3E&id=1")
        assertEquals("<b>", v["a"])
        val html = kindlePageHtml(
            com.example.a2desktop.kindle.KindleView("k", today, LocalTime.NOON, "Day off",
                listOf(com.example.a2desktop.kindle.HabitButton(1, "<Gym>", true)), null, emptyList(), YearMonth.of(2026, 11),
                emptyList(), null, null),
        )
        assertTrue("&lt;Gym&gt;" in html && "<Gym>" !in html)
    }
}
