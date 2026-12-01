package com.example.a2desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.link.LinkAddress
import com.example.a2desktop.link.LinkController
import com.example.a2desktop.link.LinkResult
import com.example.a2desktop.link.LinkStorage
import com.example.a2desktop.link.SnapshotSource
import com.example.a2desktop.logic.CellPoints
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.A2App
import com.example.a2desktop.ui.CellPointsLabel
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.LocalDevMode
import com.example.a2desktop.ui.Page
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.jetbrains.skia.Bitmap

/**
 * The points in a day's cell on the Calendar (2026-11-30, "show me how many plus points I've gathered or minus points on each date"): the little label itself — "+85" in green, and "−15" in red under it only when the day was short —
 * and that the month grid really puts one in the cells of the days that have a record (and none where nothing has been recorded).
 */
@OptIn(ExperimentalComposeUiApi::class)
class CalendarPointsUiTest {
    private val today = LocalDate.of(2026, 10, 15)

    private fun label(points: CellPoints, fade: Float = 1f): Pair<androidx.compose.ui.geometry.Rect, Bitmap> {
        val dev = DevMode().also { it.enabled = true }
        val scene = ImageComposeScene(width = 120, height = 80, density = Density(2f)) {
            A2Theme { CompositionLocalProvider(LocalDevMode provides dev) { Box(Modifier.padding(10.dp)) { CellPointsLabel(points, fade) } } }
        }
        try {
            var time = 0L
            repeat(4) { time += 50_000_000; scene.render(time).close() }
            time += 50_000_000
            return dev.groups.getValue("1.2.4").bounds to Bitmap.makeFromImage(scene.render(time))
        } finally {
            scene.close()
        }
    }

    /** How many pixels in [area] (the whole picture by default) pass [test] — which is given the colour, and how opaque it is. */
    private fun Bitmap.count(area: androidx.compose.ui.geometry.Rect? = null, test: (a: Int, r: Int, g: Int, b: Int) -> Boolean): Int {
        var n = 0
        for (x in (area?.left?.toInt() ?: 0) until (area?.right?.toInt() ?: width)) for (y in (area?.top?.toInt() ?: 0) until (area?.bottom?.toInt() ?: height)) {
            val c = getColor(x, y)
            if (test((c ushr 24) and 0xFF, (c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)) n++
        }
        return n
    }

    @Test fun thePlusIsGreenAndTheMinusIsRedAndOnlyThereWhenTheDayWasShort() {
        val (shortBounds, shortShot) = label(CellPoints(85, 15))
        val (fullBounds, fullShot) = label(CellPoints(100, 0))
        assertTrue(shortShot.count { a, r, g, b -> a > 150 && g > 170 && r < 150 && b < 150 } > 10, "the plus is green")
        assertTrue(shortShot.count { a, r, g, b -> a > 150 && r > 200 && g < 130 && b < 140 } > 5, "the minus is red")
        assertTrue(fullShot.count { a, r, g, b -> a > 150 && g > 170 && r < 150 && b < 150 } > 10, "a full day has its plus")
        assertTrue(fullShot.count { a, r, g, b -> a > 150 && r > 200 && g < 130 && b < 140 } == 0, "and no minus: nothing red")
        assertTrue(shortBounds.height > fullBounds.height + 8f, "the minus is a line of its own under the plus (${shortBounds.height} against ${fullBounds.height})")
    }

    @Test fun aCellForADayAwayFromTheMonthIsFainter() {
        val (_, bright) = label(CellPoints(85, 15), fade = 1f)
        val (_, faint) = label(CellPoints(85, 15), fade = 0.35f)
        assertTrue(bright.count { a, r, g, b -> a > 150 && g > 170 && r < 150 && b < 150 } > faint.count { a, r, g, b -> a > 150 && g > 170 && r < 150 && b < 150 }, "fainter when faded")
    }

    // ---- the month grid ----

    /** The Calendar drawn with [vitamins], as a picture, and where its grid of weeks is (found with Reference mode on, then the numbers put away). */
    private fun calendar(vitamins: VitaminStore): Pair<Bitmap, androidx.compose.ui.geometry.Rect> {
        val store = DesktopStore(today).also { it.loadSampleData() }
        val link = LinkController(store, LinkStorage(Files.createTempDirectory("a2-points").toFile()), object : SnapshotSource {
            override fun fetch(address: LinkAddress, pairingKey: String) = LinkResult.Failed("no phone in tests")
        }, CoroutineScope(Job()), Dispatchers.Unconfined)
        val dev = DevMode().also { it.enabled = true }
        val scene = ImageComposeScene(width = 1360, height = 860, density = Density(1f)) {
            A2Theme { A2App(store, link, Page.CALENDAR, vitamins = vitamins, dev = dev) }
        }
        try {
            var time = 0L
            repeat(8) { time += 50_000_000; scene.render(time).close() }
            val grid = dev.groups.getValue("1.2.1").bounds
            assertTrue(dev.groups.containsKey("1.2.4") == (vitamins.tickFrom != null), "the label is in some cell exactly when something is recorded")
            dev.enabled = false
            repeat(4) { time += 50_000_000; scene.render(time).close() }
            time += 50_000_000
            return Bitmap.makeFromImage(scene.render(time)) to grid
        } finally {
            scene.close()
        }
    }

    /** The middle of the right-hand side of the cell in week row [row] (0 = the first week shown) and column [col] (0 = Monday). */
    private fun cellRight(grid: androidx.compose.ui.geometry.Rect, row: Int, col: Int): androidx.compose.ui.geometry.Rect {
        val gap = 6f
        val rowHeight = (grid.height - gap * 5) / 6f
        val cellWidth = (grid.width - gap * 6) / 7f
        val left = grid.left + col * (cellWidth + gap)
        val top = grid.top + row * (rowHeight + gap)
        return androidx.compose.ui.geometry.Rect(left + cellWidth - 52f, top + rowHeight / 2f - 14f, left + cellWidth - 10f, top + rowHeight / 2f + 14f)
    }

    @Test fun theDaysThatHaveARecordShowTheirPointsAndTheDaysBeforeItAndTheDaysAheadDoNot() {
        val (shot, grid) = calendar(VitaminStore(null).also { it.ensureStarted(today.minusDays(5)) }) // ticking began on 10 Oct
        fun marks(row: Int, col: Int) = shot.count(cellRight(grid, row, col)) { a, r, g, b -> a > 150 && ((g > 170 && r < 150 && b < 150) || (r > 200 && g < 130 && b < 140)) }
        // October 2026 starts on a Thursday: the weeks shown are 28 Sep-4 Oct, 5-11 Oct, 12-18 Oct, 19-25 Oct.
        assertTrue(marks(2, 0) > 10, "Monday 12 October has a record (ticking began on the 10th, nothing was ticked): it shows its +0 and its −100")
        assertTrue(marks(1, 6) > 10, "Sunday 11 October too")
        assertTrue(marks(0, 3) == 0, "Thursday 1 October is before ticking began: no record, no points (${marks(0, 3)})")
        assertTrue(marks(3, 4) == 0, "and Friday 23 October is still to come (${marks(3, 4)})")
    }

    @Test fun withNothingTickedTheStartedFlagIsTheOnlyWayADayGetsAnyPoints() {
        // Without ticking having begun there is no label anywhere in this month's cells except what today's care day makes (the Supplements card starts the record on first showing): the days before it have none.
        val (shot, grid) = calendar(VitaminStore(null))
        fun marks(row: Int, col: Int) = shot.count(cellRight(grid, row, col)) { a, r, g, b -> a > 150 && ((g > 170 && r < 150 && b < 150) || (r > 200 && g < 130 && b < 140)) }
        assertTrue(marks(1, 5) == 0 && marks(2, 0) == 0, "no points on the days before anything was recorded: ${marks(1, 5)}, ${marks(2, 0)}")
    }
}
