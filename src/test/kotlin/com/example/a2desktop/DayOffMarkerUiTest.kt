package com.example.a2desktop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.example.a2desktop.data.DayOffTimerStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.link.LinkAddress
import com.example.a2desktop.link.LinkController
import com.example.a2desktop.link.LinkResult
import com.example.a2desktop.link.LinkSnapshot
import com.example.a2desktop.link.LinkStorage
import com.example.a2desktop.link.LinkWorkShift
import com.example.a2desktop.link.SnapshotSource
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.A2App
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.Page
import java.io.File
import java.nio.file.Files
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * The 👾 on the Calendar after 2026-11-29: its button is a chip on the Habits card (PC1.6.1, the top bar's PC0.5 is gone) with the time left in small type; the day the countdown goes to has the 👾 landed in
 * its cell with a green ring (PC1.2.2 is the 👾); the marker follows a date picked on the calendar; the pointer over a day (while the calendar is armed) shows the time left to THAT day; and the time is a
 * small button right of "Pick your own date" (PC1.14.16) that opens the box and the number pad. Found by Reference-mode numbers.
 */
@OptIn(ExperimentalComposeUiApi::class)
class DayOffMarkerUiTest {
    private val london = ZoneId.of("Europe/London")

    private class NoPhone : SnapshotSource {
        override fun fetch(address: LinkAddress, pairingKey: String) = LinkResult.Failed("no phone in tests")
    }

    private class Rig(val scene: ImageComposeScene, val dev: DevMode, val timer: DayOffTimerStore) {
        var time = 0L
    }

    private fun nov(day: Int) = LocalDate.of(2026, 11, day)

    /** Mon 9 – Thu 12 and Mon 16 – Thu 19 at work, Fri–Sun off, every day from 9 to 22 read: so the next days off from Wednesday 11 are Friday 13. */
    private fun store(): DesktopStore = DesktopStore(nov(11)).also { store ->
        store.applySnapshot(
            LinkSnapshot(
                generatedAtMillis = 1, todayEpochDay = nov(11).toEpochDay(), deviceName = "Phone",
                workShifts = listOf(9, 10, 11, 12, 16, 17, 18, 19).map { LinkWorkShift(nov(it).toEpochDay(), 9 * 60, 17 * 60) },
                workCoveredDays = (9..22).map { nov(it).toEpochDay() },
            ),
        )
    }

    private fun rig(open: Boolean = true, timer: DayOffTimerStore = DayOffTimerStore(null)): Rig {
        val store = store()
        val dir = Files.createTempDirectory("a2-dayoff-marker").toFile()
        val link = LinkController(store, LinkStorage(dir), NoPhone(), CoroutineScope(Job()), Dispatchers.Unconfined)
        val dev = DevMode()
        val now = ZonedDateTime.of(2026, 11, 11, 14, 0, 0, 0, london)
        val scene = ImageComposeScene(width = 1360, height = 1700, density = Density(1f)) {
            A2Theme { A2App(store, link, Page.CALENDAR, dev = dev, dayOff = timer, dayOffClock = { now }, initialDayOffOpen = open) }
        }
        return Rig(scene, dev, timer).also { it.settle(40) }
    }

    private fun Rig.settle(frames: Int = 14): Image {
        var image: Image? = null
        repeat(frames) {
            time += 50_000_000
            image?.close()
            image = scene.render(time)
        }
        return image!!
    }

    private fun Rig.where(id: String): Rect? {
        dev.enabled = true
        settle(3)
        val bounds = dev.groups[id]?.bounds
        dev.toggle()
        settle(3)
        return bounds
    }

    private fun Rig.click(at: Offset) {
        time += 100_000_000
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
        scene.render(time).close()
        scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
        scene.render(time + 16_000_000).close()
        time += 16_000_000
        settle(40)
    }

    private fun Rig.clickGroup(id: String) = click(assertNotNull(where(id), "group $id").center)

    private fun Rig.hover(at: Offset) {
        time += 30_000_000
        scene.sendPointerEvent(PointerEventType.Move, at)
        settle(6)
    }

    private fun Rig.bitmap(): Bitmap = Bitmap.makeFromImage(settle())

    private fun Rig.shot(name: String) {
        File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(settle().encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    /** The cell of [date] in the month grid while it rests on November 2026 (six rows 6 dp apart, Mon 26 Oct at the top). */
    private fun Rig.cell(date: LocalDate): Rect {
        val grid = assertNotNull(where("1.2.1"), "the month grid's weeks (PC1.2.1)")
        val rowHeight = (grid.height - 5 * 6f) / 6f
        val cellWidth = (grid.width - 6 * 6f) / 7f
        fun mondayOf(day: LocalDate) = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val row = ChronoUnit.WEEKS.between(mondayOf(nov(1)), mondayOf(date)).toInt()
        val left = grid.left + (date.dayOfWeek.value - 1) * (cellWidth + 6f)
        val top = grid.top + row * (rowHeight + 6f)
        return Rect(left, top, left + cellWidth, top + rowHeight)
    }

    private fun inside(marker: Rect, cell: Rect) = marker.center.x in cell.left..cell.right && marker.center.y in cell.top..cell.bottom

    // ---- the chip on the Habits card ----

    @Test fun theAlienIsAChipAtTheRightOfTheHabitsCardAndTheTopBarHasNoAlienButton() {
        val r = rig(open = false)
        try {
            assertNull(r.where("0.5"), "the top bar's 👾 button (PC0.5) is gone")
            val habits = assertNotNull(r.where("1.6"), "the Habits card")
            val chip = assertNotNull(r.where("1.6.1"), "the 👾 chip (PC1.6.1)")
            assertTrue(chip.left > habits.center.x && chip.right <= habits.right, "at the right of the card: $chip in $habits")
            assertTrue(chip.top >= habits.top && chip.bottom <= habits.top + 80f, "in its title row")
            assertTrue(chip.height < 36f && chip.width < 120f, "small: ${chip.width} x ${chip.height}")
            r.shot("dayoff_chip_on_habits")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theChipShowsAndHidesTheCountdownCard() {
        val r = rig(open = false)
        try {
            assertNull(r.where("1.14"), "no card at first")
            r.clickGroup("1.6.1")
            assertNotNull(r.where("1.14"), "pressing the chip shows the countdown card")
            r.clickGroup("1.6.1")
            assertNull(r.where("1.14"), "and pressing it again hides it")
        } finally {
            r.scene.close()
        }
    }

    // ---- the 👾 on the day ----

    @Test fun theAlienLandsInTheCellOfTheNextDaysOffWithAGreenRingWhileTheCardIsShowing() {
        val r = rig(open = true)
        try {
            val marker = assertNotNull(r.where("1.2.2"), "the 👾 on the grid (PC1.2.2)")
            val friday = r.cell(nov(13))
            assertTrue(marker.center.x in friday.left..friday.right && marker.center.y in friday.top..friday.bottom, "it is in the cell of Friday 13 November, the next days off: $marker in $friday")
            // The cell is ringed in the countdown's green: its edge has far more green than the cell beside it (Thursday 12).
            val picture = r.bitmap()
            // A band two pixels either side of the cell's left edge, clear of the rounded corners: the line is 1.4 dp wide and anti-aliased, and the glow spills outside it, so look for anything clearly greener than red.
            fun greenOnEdge(cell: Rect): Int {
                var n = 0
                for (y in cell.top.toInt() + 14 until cell.bottom.toInt() - 14) for (x in cell.left.toInt() - 2..cell.left.toInt() + 2) {
                    val c = picture.getColor(x, y)
                    if (((c shr 8) and 0xFF) - ((c shr 16) and 0xFF) > 25 && ((c shr 8) and 0xFF) > 70) n++
                }
                return n
            }
            assertTrue(greenOnEdge(friday) > greenOnEdge(r.cell(nov(12))) + 40, "the ring: ${greenOnEdge(friday)} green pixels on Friday's edge against ${greenOnEdge(r.cell(nov(12)))} on Thursday's")
            r.shot("dayoff_marker_landed")
        } finally {
            r.scene.close()
        }
    }

    @Test fun thereIsNoAlienOnTheGridWhileTheCardIsHidden() {
        val r = rig(open = false)
        try {
            assertNull(r.where("1.2.2"))
        } finally {
            r.scene.close()
        }
    }

    @Test fun aDatePickedOnTheCalendarMovesTheAlienThere() {
        val r = rig(open = true)
        try {
            r.clickGroup("1.14.9") // Pick your own date: the calendar is armed
            r.click(r.cell(nov(18)).center)
            val marker = assertNotNull(r.where("1.2.2"))
            val picked = r.cell(nov(18))
            assertTrue(marker.center.x in picked.left..picked.right && marker.center.y in picked.top..picked.bottom, "the 👾 is on Wednesday 18 November now: $marker in $picked")
            assertEquals(nov(18), r.timer.pickedDate)
        } finally {
            r.scene.close()
        }
    }

    @Test fun closingTheCardTakesTheAlienAway() {
        val r = rig(open = true)
        try {
            assertNotNull(r.where("1.2.2"))
            r.clickGroup("1.14.13")
            assertNull(r.where("1.2.2"), "no 👾 once the card is closed")
        } finally {
            r.scene.close()
        }
    }

    @Test fun openingTheCardTakesTheGridToADayThatIsOutOfViewAndStartingWithItShowingLeavesTheGridAlone() {
        val december = LocalDate.of(2026, 12, 20)
        fun far() = DayOffTimerStore(null).also { it.pick(december, LocalTime.of(8, 30)) }
        val started = rig(open = true, timer = far())
        val opened = rig(open = false, timer = far())
        try {
            assertNull(started.where("1.2.2"), "Mimi started with the card showing: the grid stays on November, where it opened, so Sunday 20 December is not in view")
            assertNull(opened.where("1.2.2"), "the card is away: no 👾")
            opened.clickGroup("1.6.1")
            val grid = assertNotNull(opened.where("1.2.1"))
            val marker = assertNotNull(opened.where("1.2.2"), "the card opens and the grid scrolls to the day, so the 👾 is in view")
            assertTrue(marker.center.x in grid.left..grid.right && marker.center.y in grid.top..grid.bottom, "inside the grid: $marker in $grid")
        } finally {
            started.scene.close()
            opened.scene.close()
        }
    }

    @Test fun pressingTheDayItAlreadyCountsToOnTheArmedCalendarIsFineAndTheMarkerStaysThroughAutomatic() {
        val r = rig(open = true)
        try {
            r.clickGroup("1.14.9") // armed
            r.click(r.cell(nov(13)).center) // Friday 13 is where the countdown goes already
            assertEquals(nov(13), r.timer.pickedDate, "it is the date now")
            r.clickGroup("1.14.8") // Automatic again: the target is still Friday 13
            assertNull(r.timer.pickedDate)
            assertNotNull(r.where("1.2.2"), "still ringed and marked")
        } finally {
            r.scene.close()
        }
    }

    // ---- the pointer over a day ----

    @Test fun thePointerOverADayWhileTheCalendarIsArmedShowsTheTimeLeftToThatDayAndLeavingPutsItBack() {
        val r = rig(open = true)
        try {
            r.clickGroup("1.14.9") // armed
            val headline = assertNotNull(r.where("1.14.1"), "the time left")
            r.hover(Offset(5f, 400f))
            val resting = r.bitmap()
            r.hover(r.cell(nov(20)).center)
            val over = r.bitmap()
            fun differs(a: Bitmap, b: Bitmap): Boolean {
                for (y in headline.top.toInt() until headline.bottom.toInt()) for (x in headline.left.toInt() until headline.right.toInt()) if (a.getColor(x, y) != b.getColor(x, y)) return true
                return false
            }
            assertTrue(differs(resting, over), "over Friday 20 November the headline counts to THAT day")
            r.hover(Offset(5f, 400f))
            assertFalse(differs(resting, r.bitmap()), "and when the pointer leaves it goes back")
        } finally {
            r.scene.close()
        }
    }

    @Test fun thePointerOverADayDoesNothingWhileTheCalendarIsNotArmed() {
        val r = rig(open = true)
        try {
            val headline = assertNotNull(r.where("1.14.1"))
            r.hover(Offset(5f, 400f))
            val resting = r.bitmap()
            r.hover(r.cell(nov(20)).center)
            val over = r.bitmap()
            var same = true
            for (y in headline.top.toInt() until headline.bottom.toInt()) for (x in headline.left.toInt() until headline.right.toInt()) if (resting.getColor(x, y) != over.getColor(x, y)) same = false
            assertTrue(same, "nothing is armed, so a day under the pointer changes nothing")
        } finally {
            r.scene.close()
        }
    }

    // ---- the time as a small button ----

    @Test fun theTimeIsASmallButtonRightOfPickYourOwnDateAndTheBoxAndPadOpenOnlyWhenItIsPressed() {
        val r = rig(open = true)
        try {
            val pick = assertNotNull(r.where("1.14.9"), "Pick your own date")
            val time = assertNotNull(r.where("1.14.16"), "the time button (PC1.14.16)")
            assertTrue(time.left >= pick.right, "to the right of Pick your own date: $time beside $pick")
            assertEquals(pick.center.y, time.center.y, 6f, "on the same row")
            assertTrue(time.width < 100f, "small: ${time.width} dp wide")
            assertNull(r.where("1.14.10"), "the time box is not showing: the card stays short")
            val closed = assertNotNull(r.where("1.14")).height
            r.clickGroup("1.14.16")
            assertNotNull(r.where("1.14.10"), "pressing the button drops the time box down")
            assertTrue(assertNotNull(r.where("1.14")).height > closed + 20f, "the card grows only then")
            r.clickGroup("1.14.16")
            assertNull(r.where("1.14.10"), "and pressing it again puts it away")
            r.shot("dayoff_card_time_button")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theCountdownIsNotTheBigNumberItWas() {
        val r = rig(open = true)
        try {
            val headline = assertNotNull(r.where("1.14.1"), "the time left")
            assertTrue(headline.height < 80f, "the time left takes under 80 dp now (two small lines): ${headline.height}")
        } finally {
            r.scene.close()
        }
    }
}
