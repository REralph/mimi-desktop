package com.example.a2desktop

import com.example.a2desktop.kindle.BusArrival
import com.example.a2desktop.kindle.BusRow
import com.example.a2desktop.kindle.BusTimesSource
import com.example.a2desktop.kindle.BusWatch
import com.example.a2desktop.kindle.KindleView
import com.example.a2desktop.kindle.kindlePageHtml
import com.example.a2desktop.kindle.parseArrivals
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Live bus times on the Kindle page: TfL's arrivals read, filtered by route, cached briefly, and shown. No network. */
class KindleBusTest {
    private val now = Instant.parse("2030-01-07T10:00:00Z")
    private val utc = ZoneId.of("UTC")

    private fun arrival(line: String, at: String, secs: Int, dest: String = "Townsville") =
        """{"lineName":"$line","expectedArrival":"$at","timeToStation":$secs,"destinationName":"$dest"}"""

    private val body = "[" + listOf(
        arrival("X9", "2030-01-07T10:12:40Z", 760, "Elsewhere"),
        arrival("X1", "2030-01-07T10:20:05Z", 1205),
        arrival("X1", "2030-01-07T10:04:30Z", 270),
        arrival("X1", "2030-01-07T10:31:00Z", 1860),
        arrival("X1", "2030-01-07T10:45:00Z", 2700),
    ).joinToString(",") + "]"

    @Test fun onlyTheWatchedRouteSoonestFirstAsClockTimes() {
        val list = parseArrivals(body, "x1", now, utc)
        assertEquals(listOf(LocalTime.of(10, 4), LocalTime.of(10, 20), LocalTime.of(10, 31)), list.map { it.due }, "3 soonest, X9 left out")
        assertEquals(listOf(4, 20, 31), list.map { it.minutes })
        assertEquals("Townsville", list.first().destination)
    }

    @Test fun emptyStopMeansNoBusesDue() {
        assertEquals(emptyList(), parseArrivals("[]", "X1", now, utc))
    }

    @Test fun fetchesAtMostEvery30SecondsPerStopAndNeverShowsOldTimesAfterAFailure() {
        var t = now
        var calls = 0
        var fail = false
        val watches = listOf(BusWatch("STOP1", "X1", "High St"), BusWatch("STOP1", "X9", "High St"))
        val src = BusTimesSource({ watches }, clock = { t }, zone = utc, fetch = { calls++; if (fail) error("offline") else body })
        val rows = src.rows()
        assertEquals(1, calls, "two routes at one stop = one request")
        assertEquals(3, rows[0].arrivals!!.size)
        assertEquals("Elsewhere", rows[1].arrivals!!.single().destination)
        t = t.plusSeconds(20); src.rows()
        assertEquals(1, calls, "still fresh")
        t = t.plusSeconds(20); fail = true
        assertNull(src.rows()[0].arrivals, "TfL unreachable: unavailable, not old times")
    }

    @Test fun pageShowsTheBusesAtTheTopWithClockTimeAndMinutes() {
        val rows = listOf(
            BusRow(BusWatch("S1", "X1", "High St"), listOf(BusArrival(LocalTime.of(10, 4), 4, "Townsville"), BusArrival(LocalTime.of(10, 20), 20, "Townsville"))),
            BusRow(BusWatch("S2", "X2", "Mill Lane"), null),
            BusRow(BusWatch("S3", "X3", "<Odd>"), emptyList()),
        )
        val html = kindlePageHtml(KindleView("k", LocalDate.of(2030, 1, 7), LocalTime.of(10, 0), "Day off", emptyList(), null, emptyList(),
            YearMonth.of(2030, 1), emptyList(), null, null, buses = rows))
        assertTrue("High St &rarr; Townsville" in html)
        assertTrue("10:04 &middot; 4 min" in html && "then 10:20" in html)
        assertTrue("Bus times unavailable" in html && "No buses due" in html)
        assertTrue("&lt;Odd&gt;" in html)
        assertTrue(html.indexOf("id=\"buses\"") < html.indexOf("id=\"habits\""), "buses come before habits")
        assertTrue("content=\"120;" in html, "refreshes every 2 minutes when buses are shown")
    }
}
