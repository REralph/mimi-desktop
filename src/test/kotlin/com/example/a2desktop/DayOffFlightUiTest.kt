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
import com.example.a2desktop.ui.DAY_OFF_FLIGHT_MS
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.Page
import java.io.File
import java.nio.file.Files
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.sqrt
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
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
 * The 👾 flying from its chip on the Habits card (PC1.6.1) to the day the countdown goes to (2026-11-29). The flying 👾 is PC1.2.3 and exists only while it is on its way; the 👾 in the day's cell (PC1.2.2) is
 * hidden until it lands. The tests' pictures normally hold still (no flights: `a2desktop.flight=off` in the build); these switch it on and slow the flight to four seconds so it can be looked at on the way.
 */
@OptIn(ExperimentalComposeUiApi::class)
class DayOffFlightUiTest {
    private val london = ZoneId.of("Europe/London")
    private var flightBefore: String? = null
    private var durationBefore = 0

    @BeforeTest fun letItFly() {
        flightBefore = System.getProperty("a2desktop.flight")
        System.setProperty("a2desktop.flight", "on")
        durationBefore = DAY_OFF_FLIGHT_MS
        DAY_OFF_FLIGHT_MS = 4_000
    }

    @AfterTest fun putTheSwitchesBack() {
        if (flightBefore == null) System.clearProperty("a2desktop.flight") else System.setProperty("a2desktop.flight", flightBefore!!)
        DAY_OFF_FLIGHT_MS = durationBefore
    }

    private class NoPhone : SnapshotSource {
        override fun fetch(address: LinkAddress, pairingKey: String) = LinkResult.Failed("no phone in tests")
    }

    private class Rig(val scene: ImageComposeScene, val dev: DevMode, val timer: DayOffTimerStore) {
        var time = 0L
    }

    private fun nov(day: Int) = LocalDate.of(2026, 11, day)

    private fun rig(open: Boolean, timer: DayOffTimerStore = DayOffTimerStore(null)): Rig {
        val store = DesktopStore(nov(11))
        store.applySnapshot(
            LinkSnapshot(
                generatedAtMillis = 1, todayEpochDay = nov(11).toEpochDay(), deviceName = "Phone",
                workShifts = listOf(9, 10, 11, 12, 16, 17, 18, 19).map { LinkWorkShift(nov(it).toEpochDay(), 9 * 60, 17 * 60) },
                workCoveredDays = (9..22).map { nov(it).toEpochDay() },
            ),
        )
        val dir = Files.createTempDirectory("a2-dayoff-flight").toFile()
        val link = LinkController(store, LinkStorage(dir), NoPhone(), CoroutineScope(Job()), Dispatchers.Unconfined)
        val dev = DevMode()
        val now = ZonedDateTime.of(2026, 11, 11, 14, 0, 0, 0, london)
        val scene = ImageComposeScene(width = 1360, height = 1700, density = Density(1f)) {
            A2Theme { A2App(store, link, Page.CALENDAR, dev = dev, dayOff = timer, dayOffClock = { now }, initialDayOffOpen = open) }
        }
        return Rig(scene, dev, timer).also { it.settle(40) }
    }

    private fun Rig.settle(frames: Int = 6): Image {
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
        settle(1)
        val bounds = dev.groups[id]?.bounds
        dev.toggle()
        settle(1)
        return bounds
    }

    private fun Rig.press(at: Offset) {
        time += 100_000_000
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
        scene.render(time).close()
        scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
        scene.render(time + 16_000_000).close()
        time += 16_000_000
        // The flight waits for its day's cell with real-time pauses (a coroutine delay); give it a moment of real time to get going before the frames that follow.
        Thread.sleep(80)
    }

    private fun Rig.bitmap(): Bitmap = Bitmap.makeFromImage(settle(1))

    private fun distance(a: Offset, b: Offset): Float = sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y))

    /** The cell of [date] while the grid rests on November 2026 (six rows 6 dp apart, Monday 26 October at the top). */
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

    /** How many pixels of [area] are not the plain dark of the cell (the 👾 drawn there has colour in it). */
    private fun Bitmap.ink(area: Rect): Int {
        var n = 0
        for (y in area.top.toInt() until area.bottom.toInt()) for (x in area.left.toInt() until area.right.toInt()) {
            val c = getColor(x, y)
            val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
            if (maxOf(r, g, b) - minOf(r, g, b) > 40 && maxOf(r, g, b) > 90 && !(g > r + 60 && g > b + 40)) n++ // coloured, but not the countdown's green ring
        }
        return n
    }

    @Test fun pressingTheChipSendsTheAlienFlyingFromTheChipToTheDayAndItLandsThereAndStays() {
        val r = rig(open = false)
        try {
            assertNull(r.where("1.2.3"), "nothing flies before the chip is pressed")
            r.press(assertNotNull(r.where("1.6.1"), "the chip").center)
            r.settle(14) // 0.7 s of the 4 s flight
            val chip = assertNotNull(r.where("1.6.1"), "the chip, now lower in the column: the card has opened above it")
            val early = assertNotNull(r.where("1.2.3"), "the 👾 is in the air (PC1.2.3)")
            val day = r.cell(nov(13)) // the next days off
            assertTrue(distance(early.center, chip.center) < distance(chip.center, day.center) * 0.5f, "it has only just left the chip: $early")
            r.settle(30) // 2.3 s in: about half way
            val middle = assertNotNull(r.where("1.2.3"))
            val length = distance(chip.center, day.center)
            assertTrue(distance(middle.center, chip.center) > length * 0.2f && distance(middle.center, day.center) > length * 0.2f, "and half way it is between the two, not at either: $middle")
            val marker = assertNotNull(r.where("1.2.2"), "the day's own 👾 is in its cell")
            val hiddenInk = r.bitmap().ink(marker)
            r.shot("dayoff_flight_midway")
            r.settle(120) // 6 s: landed
            assertNull(r.where("1.2.3"), "it has landed: nothing flies any more")
            val landed = r.bitmap().ink(assertNotNull(r.where("1.2.2")))
            assertTrue(landed > hiddenInk + 20, "and the 👾 is there in the day's cell now: $landed pixels of colour against $hiddenInk while it flew")
            r.shot("dayoff_flight_landed")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theFlightEndsOnTheDayThatIsPickedToo() {
        val r = rig(open = true)
        try {
            r.settle(60)
            r.press(assertNotNull(r.where("1.14.9")).center) // arm the calendar
            r.settle(14)
            r.press(r.cell(nov(18)).center)
            r.settle(14)
            assertNotNull(r.where("1.2.3"), "a new day is a new flight")
            assertEquals(nov(18), r.timer.pickedDate)
            r.settle(120)
            assertNull(r.where("1.2.3"))
            val marker = assertNotNull(r.where("1.2.2"))
            val picked = r.cell(nov(18))
            assertTrue(marker.center.x in picked.left..picked.right && marker.center.y in picked.top..picked.bottom, "it lands on Wednesday 18: $marker in $picked")
        } finally {
            r.scene.close()
        }
    }

    @Test fun startingWithTheCardAlreadyShowingFliesNothing() {
        val r = rig(open = true)
        try {
            r.settle(30)
            assertNull(r.where("1.2.3"), "the first look has no flight")
            assertNotNull(r.where("1.2.2"), "the 👾 is simply on its day")
        } finally {
            r.scene.close()
        }
    }

    @Test fun closingTheCardInFlightCallsTheAlienBackAndLeavesNothingBehind() {
        val r = rig(open = false)
        try {
            r.press(assertNotNull(r.where("1.6.1")).center)
            r.settle(14)
            assertNotNull(r.where("1.2.3"), "in the air")
            r.press(assertNotNull(r.where("1.6.1")).center) // the chip again (it has moved down with the card): the card away
            r.settle(14)
            assertNull(r.where("1.2.3"), "called back")
            assertNull(r.where("1.2.2"), "and no 👾 is left on a day")
            r.press(assertNotNull(r.where("1.6.1")).center) // and open again: a fresh flight
            r.settle(14)
            assertNotNull(r.where("1.2.3"), "a new flight starts")
        } finally {
            r.scene.close()
        }
    }

    @Test fun withFlyingSwitchedOffTheAlienIsSimplyOnItsDay() {
        System.setProperty("a2desktop.flight", "off")
        val r = rig(open = false)
        try {
            r.press(assertNotNull(r.where("1.6.1")).center)
            r.settle(30)
            assertNull(r.where("1.2.3"), "no flight")
            assertNotNull(r.where("1.2.2"), "the 👾 is on its day at once")
        } finally {
            r.scene.close()
        }
    }

    private fun Rig.shot(name: String) {
        File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(settle(1).encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }
}
