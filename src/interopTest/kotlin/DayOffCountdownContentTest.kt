package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import com.example.a2.ui.calendar.CellWork
import com.example.a2.ui.calendar.DayOffCountdownButton
import com.example.a2.ui.calendar.DayOffCountdownUi
import com.example.a2.ui.calendar.DayOffPanel
import com.example.a2.ui.calendar.clockText
import com.example.a2.ui.calendar.formatTypedTime
import com.example.a2.ui.calendar.isCompleteClockText
import com.example.a2.ui.calendar.parseClockTime
import com.example.a2desktop.theme.A2Theme
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * The phone's 👾 section — the phone's own files (ui/calendar/DayOffCountdownContent.kt, DayOffCalendar.kt), compiled here and drawn at phone width (360) with real touches
 * and real typing: the card with the time left and its Pick date button at the side; the calendar and the time box that drop down under it; a tap on a day picks it (days
 * before today can't be picked), the arrows turn the months, the 👾 sits on the day it counts to by itself, a time typed in the box is reported as soon as it is whole, Use
 * automatic shows only while a date is picked, and every control asks for its Reference-mode number. Pictures are saved in build/test-shots.
 */
@OptIn(ExperimentalComposeUiApi::class)
class DayOffCountdownContentTest {
    private val automatic = DayOffCountdownUi(
        headline = "1 day 22 hours", total = "46 hours", until = "until Friday 13 November at 12:00",
        source = "Your next days off, from your work times",
        pickerDate = LocalDate.of(2026, 11, 13), pickerTime = LocalTime.NOON, automaticDate = LocalDate.of(2026, 11, 13),
        today = LocalDate.of(2026, 11, 11), isPicked = false,
    )
    private val picked = automatic.copy(
        headline = "4 days 3 hours 20 minutes", total = "99 hours 20 minutes", until = "until Saturday 21 November at 07:30",
        source = "The date you picked",
        pickerDate = LocalDate.of(2026, 11, 21), pickerTime = LocalTime.of(7, 30), isPicked = true,
    )

    /** Odd days are work (09:00 to 17:00), even days off. */
    private val work = { date: LocalDate -> if (date.dayOfMonth % 2 == 0) CellWork(off = true) else CellWork("09:00", "17:00") }

    private val dummy = java.awt.Panel()

    private class Page(first: DayOffCountdownUi, open: Boolean, work: (LocalDate) -> CellWork?, height: Int = 1100) {
        val dates = mutableListOf<LocalDate>()
        val times = mutableListOf<LocalTime>()
        val refs = mutableListOf<String>()
        /** Where the calendar starts on the page (read from its own layout, so a card above it that wraps onto more lines does not move the taps). */
        var calendarTop = 0f
        /** The middle of the first row of the calendar's cells: 96 dp under the calendar's top (its month row and the weekday names come first). */
        val firstRow get() = calendarTop + 96f
        var toggles = 0
        var useAutomatic = 0
        var time = 0L
        /** What the section is given and whether its calendar is down: the test changes them, as the phone does when a pick is kept. */
        val ui = mutableStateOf(first)
        val pickerOpen = mutableStateOf(open)
        val scene = ImageComposeScene(width = 360, height = height, density = Density(1f)) {
            A2Theme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    DayOffPanel(
                        ui.value, pickerOpen.value, { toggles++; pickerOpen.value = !pickerOpen.value }, work, { dates += it }, { times += it }, { useAutomatic++ },
                        ref = { id, _ -> refs += id; if (id == "0.28.2") Modifier.onGloballyPositioned { calendarTop = it.boundsInRoot().top } else Modifier },
                    )
                }
            }
        }
        init { settle().close() }
        fun settle(frames: Int = 14): Image {
            var image: Image? = null
            repeat(frames) { time += 50_000_000; image?.close(); image = scene.render(time) }
            return image!!
        }
        fun tap(x: Float, y: Float) {
            val at = Offset(x, y)
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time).close()
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            scene.render(time + 16_000_000).close()
            time += 16_000_000
            settle().close()
        }
        fun bitmap(): Bitmap = settle().let { image -> Bitmap.makeFromImage(image).also { image.close() } }
        fun shot(name: String) {
            val image = settle()
            File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            image.close()
        }
    }

    private fun page(ui: DayOffCountdownUi, open: Boolean = false, block: Page.() -> Unit) {
        val p = Page(ui, open, work)
        try { p.block() } finally { p.scene.close() }
    }

    private fun composeKeyEvent(awt: java.awt.event.KeyEvent): KeyEvent {
        val internal = Class.forName("androidx.compose.ui.input.key.KeyEvent_desktopKt").getMethod("toComposeEvent", java.awt.event.KeyEvent::class.java).invoke(null, awt)
        return KeyEvent::class.java.getMethod("box-impl", Any::class.java).invoke(null, internal) as KeyEvent
    }

    private fun Page.type(text: String) {
        for (c in text) {
            scene.sendKeyEvent(composeKeyEvent(java.awt.event.KeyEvent(dummy, java.awt.event.KeyEvent.KEY_TYPED, time / 1_000_000, 0, java.awt.event.KeyEvent.VK_UNDEFINED, c)))
            time += 16_000_000
            scene.render(time).close()
        }
        settle().close()
    }

    // Positions are read off countdown_closed.png / countdown_open.png (360 wide): the card is at the top, the Pick date button at its right; with the calendar down, its
    // cells are 296 / 7 wide, 49 apart; November 2026 starts on a Sunday. Everything with a date picked is the same, but the card's time left wraps onto a second line.
    private val pickDate = Offset(300f, 40f)
    private val cellWidth = 296f / 7f
    private fun nov(day: Int) = LocalDate.of(2026, 11, day)

    // ---- the pure parts of the time box (the phone's own unit tests cover them in full) ----

    @Test fun theTimeBoxLaysOutAndReadsTimesAsThePhoneDoes() {
        assertEquals("08:30", formatTypedTime("0830"))
        assertEquals("8:30", formatTypedTime("830"))
        assertTrue(isCompleteClockText("08:30"))
        assertEquals(LocalTime.of(8, 30), parseClockTime("0830"))
        assertEquals("07:05", clockText(LocalTime.of(7, 5)))
    }

    // ---- the card and its button ----

    @Test fun theCardShowsTheTimeLeftAndAPickDateButtonAtItsSide() = page(automatic) {
        shot("countdown_closed")
        assertTrue("0.28.1" in refs, "the Pick date button asks for its number: $refs")
        assertFalse("0.28.2" in refs, "no calendar yet")
    }

    @Test fun theCalendarAndTimeBoxAreNotThereUntilPickDateIsPressed() {
        val closed = Page(automatic, open = false, work = work)
        val opened = Page(automatic, open = true, work = work)
        try {
            val a = closed.bitmap()
            val b = opened.bitmap()
            var below = false
            for (y in 220 until 420) for (x in 20 until 340) if (a.getColor(x, y) != b.getColor(x, y)) below = true
            assertTrue(below, "the calendar is drawn under the card once it is down")
            assertEquals(listOf("0.28.1"), closed.refs.distinct())
            assertEquals(listOf("0.28.1", "0.28.2", "0.28.3"), opened.refs.distinct(), "the calendar and the time box have numbers too")
            opened.shot("countdown_open")
        } finally {
            closed.scene.close()
            opened.scene.close()
        }
    }

    @Test fun pressingPickDateDropsTheCalendarDownAndPressingItAgainPutsItAway() = page(automatic) {
        tap(pickDate.x, pickDate.y)
        assertEquals(1, toggles)
        assertTrue(pickerOpen.value)
        tap(pickDate.x, pickDate.y)
        assertEquals(2, toggles)
        assertFalse(pickerOpen.value)
    }

    // ---- the calendar ----

    private fun Page.cellCentre(date: LocalDate, top: Float): Offset {
        val leading = date.withDayOfMonth(1).dayOfWeek.value - 1
        val row = (leading + date.dayOfMonth - 1) / 7
        return Offset(32f + (date.dayOfWeek.value - 1 + 0.5f) * cellWidth, top + 49f * row)
    }

    @Test fun aTapOnADayPicksItAndPastDaysAreNotPickable() = page(automatic, open = true) {
        val firstRow = firstRow
        tap(cellCentre(nov(14), firstRow).x, cellCentre(nov(14), firstRow).y)
        assertEquals(listOf(nov(14)), dates, "Saturday 14 picked")
        tap(cellCentre(nov(10), firstRow).x, cellCentre(nov(10), firstRow).y)
        assertEquals(listOf(nov(14)), dates, "Tuesday 10 is before today (Wednesday 11): nothing")
    }

    @Test fun theEmojiStaysOnTheNextDaysOffWhileAnotherDayIsPicked() {
        val auto = Page(automatic, open = true, work = work)
        val other = Page(picked, open = true, work = work)
        try {
            auto.shot("countdown_automatic")
            other.shot("countdown_picked")
            // The 👾 is in the top-right corner of the cell of the day it counts to by itself: Friday 13. Saturday 14 (also off) has none, and is the plain reference.
            fun corner(page: Page, date: LocalDate): androidx.compose.ui.geometry.Rect {
                val c = page.cellCentre(date, page.firstRow)
                return androidx.compose.ui.geometry.Rect(c.x + cellWidth / 2 - 18f, c.y - 14f, c.x + cellWidth / 2 - 10f, c.y - 6f)
            }
            fun Bitmap.flat(area: androidx.compose.ui.geometry.Rect): Boolean {
                val first = getColor(area.left.toInt(), area.top.toInt())
                for (y in area.top.toInt() until area.bottom.toInt()) for (x in area.left.toInt() until area.right.toInt()) {
                    val c = getColor(x, y)
                    if (listOf(0, 8, 16).any { kotlin.math.abs(((c shr it) and 0xFF) - ((first shr it) and 0xFF)) > 6 }) return false
                }
                return true
            }
            val a = auto.bitmap()
            val b = other.bitmap()
            assertFalse(a.flat(corner(auto, nov(13))), "automatic: the 👾 is on Friday 13")
            assertTrue(a.flat(corner(auto, nov(14))), "and not on Saturday 14")
            assertFalse(b.flat(corner(other, nov(13))), "with Saturday 21 picked the 👾 is still on Friday 13, the day it counts to by itself")
            assertTrue(b.flat(corner(other, nov(21))), "and not on the picked day")
        } finally {
            auto.scene.close()
            other.scene.close()
        }
    }

    // ---- the time box ----

    @Test fun aTimeTypedInTheBoxIsReportedAsSoonAsItIsWhole() = page(automatic, open = true) {
        tap(TIME_BOX.x, TIME_BOX.y)
        // The box starts with the time in use ("12:00"); select it all and type over it.
        repeat(5) { scene.sendKeyEvent(composeKeyEvent(java.awt.event.KeyEvent(dummy, java.awt.event.KeyEvent.KEY_PRESSED, time / 1_000_000, 0, java.awt.event.KeyEvent.VK_BACK_SPACE, '\b'))) }
        settle().close()
        type("083")
        assertTrue(times.isEmpty() || times.last() == LocalTime.of(8, 30), "three digits are enough for 8:30 only when they cannot be an hour: $times")
        type("0")
        assertEquals(LocalTime.of(8, 30), times.lastOrNull(), "0830 typed: counting to 08:30 at once ($times)")
        shot("countdown_time_typed")
    }

    // ---- Use automatic, the button ----

    @Test fun useAutomaticIsOnlyOfferedWhileADateIsPicked() {
        val auto = Page(automatic, open = true, work = work)
        val other = Page(picked, open = true, work = work)
        try {
            assertFalse("0.28.4" in auto.refs)
            assertTrue("0.28.4" in other.refs, "the picked page has Use automatic (0.28.4)")
        } finally {
            auto.scene.close()
            other.scene.close()
        }
    }

    @Test fun theButtonOnTheCalendarsTopRowIsLitWhileTheSectionIsDown() {
        var presses = 0
        fun render(open: Boolean): Bitmap {
            val scene = ImageComposeScene(width = 120, height = 80, density = Density(1f)) {
                A2Theme { Box(Modifier.fillMaxSize().background(Color.Black)) { DayOffCountdownButton(onClick = { presses++ }, open = open) } }
            }
            try {
                var image: Image? = null
                repeat(8) { image?.close(); image = scene.render(it * 50_000_000L) }
                return Bitmap.makeFromImage(image!!).also { image!!.close() }
            } finally {
                scene.close()
            }
        }
        val up = render(false)
        val down = render(true)
        var differs = false
        for (y in 20 until 60) for (x in 10 until 60) if (up.getColor(x, y) != down.getColor(x, y)) differs = true
        assertTrue(differs, "the 👾 button looks different while its section is down")
    }

    private companion object {
        /** The middle of the first row of the calendar's cells, on the page with the calendar down (read off countdown_open.png). */


        /** The middle of the time box under the calendar (read off countdown_open.png). */
        val TIME_BOX = Offset(100f, 686f)
    }
}
