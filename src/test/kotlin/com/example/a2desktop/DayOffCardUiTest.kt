package com.example.a2desktop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEvent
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
import com.example.a2desktop.logic.WorkSchedule
import com.example.a2desktop.logic.buildWorkSchedule
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.A2App
import com.example.a2desktop.ui.CellWork
import com.example.a2desktop.ui.DAY_OFF_PICK_BUTTON_DP
import com.example.a2desktop.ui.DAY_OFF_TIME_BUTTON_DP
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.KEYPAD_BACK_LABEL
import com.example.a2desktop.ui.KEYPAD_BUTTON_LABEL
import com.example.a2desktop.ui.KEYPAD_DONE_LABEL
import com.example.a2desktop.ui.Page
import com.example.a2desktop.ui.cellFor
import com.example.a2desktop.ui.mondayOf
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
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
 * The 👾 countdown card at the top of the Calendar's right-hand column, above the Habits card, and the 👾 chip on the Habits card that shows and hides it (PC1.6.1; it was a button in the top bar, PC0.5,
 * until 2026-11-29): where they are, opening and closing, the time left, the three buttons under it (Automatic, Pick your own date and the small time button), the main calendar that is armed to pick a
 * day, the time box (it drops down only when the time button is pressed) and the number pad that drops down under it, and that what it shows follows the clock. The groups are found by their
 * Reference-mode numbers (PC1.6.1 the chip, PC1.14 the card, PC1.14.1 the time left, PC1.14.8 Automatic, PC1.14.9 Pick your own date, PC1.14.16 the time button, PC1.14.10 the time box, PC1.14.11 the Keypad
 * button, PC1.14.12 the pad and PC1.14.12.n its keys, PC1.14.13 the cross, PC1.6 the Habits card) so nothing here depends on a pixel position — except inside the calendar, whose days are worked out from its
 * bounds.
 */
@OptIn(ExperimentalComposeUiApi::class)
class DayOffCardUiTest {
    private val london = ZoneId.of("Europe/London")
    private val width = 1360
    private val height = 1700 // tall: the card holds a calendar, the time box and the pad, and Habits sits below it, so everything is in view

    private class NoPhone : SnapshotSource {
        override fun fetch(address: LinkAddress, pairingKey: String) = LinkResult.Failed("no phone in tests")
    }

    private class Rig(val scene: ImageComposeScene, val dev: DevMode, val timer: DayOffTimerStore, val clock: Clock) {
        var time = 0L
    }

    /** The time the card sees; tests move it. */
    private class Clock(var now: ZonedDateTime)

    private val dummy = java.awt.Panel()

    private fun nov(day: Int) = LocalDate.of(2026, 11, day)

    /** Mon 9 – Thu 12 and Mon 16 – Thu 19 at work, Fri–Sun off, every day from 9 to 22 read. */
    private fun storeWithRota(): DesktopStore {
        val store = DesktopStore(nov(11))
        store.applySnapshot(
            LinkSnapshot(
                generatedAtMillis = 1, todayEpochDay = nov(11).toEpochDay(), deviceName = "Phone",
                workShifts = listOf(9, 10, 11, 12, 16, 17, 18, 19).map { LinkWorkShift(nov(it).toEpochDay(), 9 * 60, 17 * 60) },
                workCoveredDays = (9..22).map { nov(it).toEpochDay() },
            ),
        )
        return store
    }

    private fun rig(
        store: DesktopStore = storeWithRota(),
        now: ZonedDateTime = ZonedDateTime.of(2026, 11, 11, 14, 0, 0, 0, london),
        timer: DayOffTimerStore = DayOffTimerStore(null),
        open: Boolean = false,
        page: Page = Page.CALENDAR,
    ): Rig {
        val dir = Files.createTempDirectory("a2-dayoff-ui").toFile()
        val link = LinkController(store, LinkStorage(dir), NoPhone(), CoroutineScope(Job()), Dispatchers.Unconfined)
        val dev = DevMode()
        val clock = Clock(now)
        val scene = ImageComposeScene(width = width, height = height, density = Density(1f)) {
            A2Theme { A2App(store, link, page, dev = dev, dayOff = timer, dayOffClock = { clock.now }, initialDayOffOpen = open) }
        }
        return Rig(scene, dev, timer, clock).also { it.settle() }
    }

    private fun Rig.settle(frames: Int = 14): Image {
        var image: Image? = null
        repeat(frames) {
            time += 50_000_000
            image?.close() // each frame is a 9 MB native picture nothing else uses: let go of it now rather than whenever the garbage collector gets to it
            image = scene.render(time)
        }
        return image!!
    }

    /** Where group [id] is, or null if it isn't on screen. Reference mode is only on while looking, so its labels never catch a click. */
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
        settle()
    }

    /** Presses the 👾 chip on the Habits card (PC1.6.1): the countdown card shows, or hides. */
    private fun Rig.clickButton() = click(assertNotNull(where("1.6.1"), "the 👾 chip on the Habits card (PC1.6.1)").center)

    private fun Rig.clickGroup(id: String) = click(assertNotNull(where(id), "group $id").center)

    /** Presses "Pick your own date": the main calendar is armed (nothing drops down: the card stays as short as it was). */
    private fun Rig.openPicker() = clickGroup("1.14.9")

    /** Presses the small time button (PC1.14.16): the time box drops down under the buttons, or goes away again. */
    private fun Rig.openTime() = clickGroup("1.14.16")

    private fun Rig.pointerAway() {
        scene.sendPointerEvent(PointerEventType.Move, Offset(5f, 400f))
        settle(2)
    }

    private fun Rig.shot(name: String) {
        File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(settle().encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    // ---- the keyboard ----

    private fun composeKeyEvent(awt: java.awt.event.KeyEvent): KeyEvent {
        val internal = Class.forName("androidx.compose.ui.input.key.KeyEvent_desktopKt")
            .getMethod("toComposeEvent", java.awt.event.KeyEvent::class.java).invoke(null, awt)
        return KeyEvent::class.java.getMethod("box-impl", Any::class.java).invoke(null, internal) as KeyEvent
    }

    /** Types [text] one character at a time as real AWT KEY_TYPED events, to whatever has the keyboard. */
    private fun Rig.type(text: String) {
        for (c in text) {
            scene.sendKeyEvent(composeKeyEvent(java.awt.event.KeyEvent(dummy, java.awt.event.KeyEvent.KEY_TYPED, time / 1_000_000, 0, java.awt.event.KeyEvent.VK_UNDEFINED, c)))
            time += 16_000_000
            scene.render(time).close()
        }
        settle(3)
    }

    /** Types [text] as a burst: every key arrives before the next frame is drawn, as when it is typed fast (or sent by a program). */
    private fun Rig.typeBurst(text: String) {
        for (c in text) {
            scene.sendKeyEvent(composeKeyEvent(java.awt.event.KeyEvent(dummy, java.awt.event.KeyEvent.KEY_TYPED, time / 1_000_000, 0, java.awt.event.KeyEvent.VK_UNDEFINED, c)))
        }
        settle(3)
    }

    /** One press and release of the key with AWT code [code]. */
    private fun Rig.press(code: Int, char: Char = java.awt.event.KeyEvent.CHAR_UNDEFINED, shift: Boolean = false) {
        for (kind in listOf(java.awt.event.KeyEvent.KEY_PRESSED, java.awt.event.KeyEvent.KEY_RELEASED)) {
            val modifiers = if (shift) java.awt.event.InputEvent.SHIFT_DOWN_MASK else 0
            scene.sendKeyEvent(composeKeyEvent(java.awt.event.KeyEvent(dummy, kind, time / 1_000_000, modifiers, code, char)))
            time += 16_000_000
            scene.render(time).close()
        }
        settle(3)
    }

    private fun Rig.tab() = press(java.awt.event.KeyEvent.VK_TAB, '\t')

    // ---- the main calendar's days, worked out from its bounds (PC1.2.1, the scrolling weeks): it rests on November 2026 with Mon 26 Oct at the top, six rows 6 dp apart ----

    private val gridGap = 6f

    /** The cell of [date] in the main month grid while it rests on November 2026. */
    private fun Rig.gridCell(date: LocalDate): Rect {
        val grid = assertNotNull(where("1.2.1"), "the month grid's weeks (PC1.2.1)")
        val rowHeight = (grid.height - gridGap * 5) / 6f
        val cellWidth = (grid.width - gridGap * 6) / 7f
        val row = ChronoUnit.WEEKS.between(mondayOf(nov(1)), mondayOf(date)).toInt()
        val column = date.dayOfWeek.value - 1
        val left = grid.left + column * (cellWidth + gridGap)
        val top = grid.top + row * (rowHeight + gridGap)
        return Rect(left, top, left + cellWidth, top + rowHeight)
    }

    /** Presses [date] on the main calendar. */
    private fun Rig.pressDay(date: LocalDate) = click(gridCell(date).center)

    private fun Bitmap.pixelsDiffer(other: Bitmap, area: Rect): Boolean {
        for (y in area.top.toInt() until area.bottom.toInt()) for (x in area.left.toInt() until area.right.toInt()) {
            if (getColor(x, y) != other.getColor(x, y)) return true
        }
        return false
    }

    /** True when [area] is one colour, give or take the card's faint gradient (a few steps a channel): nothing is drawn in it. Writing is far brighter than that. */
    private fun Bitmap.isFlat(area: Rect): Boolean {
        val first = getColor(area.left.toInt(), area.top.toInt())
        fun channel(c: Int, shift: Int) = (c shr shift) and 0xFF
        for (y in area.top.toInt() until area.bottom.toInt()) for (x in area.left.toInt() until area.right.toInt()) {
            val c = getColor(x, y)
            if (listOf(0, 8, 16).any { kotlin.math.abs(channel(c, it) - channel(first, it)) > 6 }) return false
        }
        return true
    }

    /** How many pixels of [area] are the countdown's neon green (the lit edge of a selected button, or the big time left). */
    private fun Bitmap.greenPixels(area: Rect): Int {
        var count = 0
        for (y in area.top.toInt() until area.bottom.toInt()) for (x in area.left.toInt() until area.right.toInt()) {
            val c = getColor(x, y)
            if (((c shr 8) and 0xFF) > 220 && ((c shr 16) and 0xFF) < 110 && (c and 0xFF) in 90..170) count++
        }
        return count
    }

    private fun Image.toBitmap(): Bitmap = Bitmap.makeFromImage(this)

    private val whole = Rect(0f, 0f, 1360f, 1700f)

    // ---- the 👾 chip on the Habits card ----

    @Test fun theTopBarHasNoAlienButtonAnyMore() {
        val r = rig()
        try {
            assertNull(r.where("0.5"), "PC0.5 is retired: the 👾 moved to the Habits card")
            assertNotNull(r.where("1.6.1"), "and it is the chip there (PC1.6.1)")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theChipSaysTheHoursAndMinutesLeftAndFollowsTheClockTheTimeToCountToAndThePick() {
        fun chip(now: ZonedDateTime, timer: DayOffTimerStore = DayOffTimerStore(null)): Pair<Bitmap, Rect> {
            val r = rig(now = now, timer = timer)
            try {
                val area = assertNotNull(r.where("1.6.1"), "the 👾 chip (PC1.6.1)")
                r.pointerAway()
                return r.settle().toBitmap() to area
            } finally {
                r.scene.close()
            }
        }
        val afternoon = ZonedDateTime.of(2026, 11, 11, 14, 0, 0, 0, london)
        val (base, area) = chip(afternoon)
        val (same, _) = chip(afternoon)
        val (later, _) = chip(afternoon.plusMinutes(1))
        val (otherTime, _) = chip(afternoon, DayOffTimerStore(null).also { it.changeTime(LocalTime.of(7, 0)) })
        val (picked, _) = chip(afternoon, DayOffTimerStore(null).also { it.pick(nov(20), LocalTime.of(8, 30)) })
        val (passed, _) = chip(afternoon, DayOffTimerStore(null).also { it.pick(nov(10), LocalTime.of(8, 30)) })
        assertFalse(base.pixelsDiffer(same, area), "the same moment draws the same chip")
        assertTrue(base.pixelsDiffer(later, area), "a minute later: the minutes on the chip have changed")
        assertTrue(base.pixelsDiffer(otherTime, area), "another time to count to: the chip says another time left")
        assertTrue(base.pixelsDiffer(picked, area), "a date picked: the chip counts to that date")
        assertTrue(base.pixelsDiffer(passed, area), "a moment that has passed: the chip says so")
    }

    @Test fun theChipIsSmallAtTheRightOfTheHabitsTitleAndLitWhileTheCardIsShowing() {
        val closed = rig()
        val open = rig(open = true)
        try {
            val habits = assertNotNull(closed.where("1.6"), "the Habits card")
            val chip = assertNotNull(closed.where("1.6.1"), "the 👾 chip")
            assertTrue(chip.left > habits.center.x && chip.right <= habits.right, "at the right of the card: $chip in $habits")
            assertTrue(chip.top >= habits.top && chip.bottom <= habits.top + 80f, "in its title row")
            assertTrue(chip.height < 36f && chip.width < 120f, "small: ${chip.width} x ${chip.height}")
            closed.pointerAway(); open.pointerAway()
            val a = closed.settle().toBitmap()
            val b = open.settle().toBitmap()
            assertTrue(b.greenPixels(open.where("1.6.1")!!) > a.greenPixels(chip) + 10, "lit in the countdown's green while the card is showing")
            closed.shot("dayoff_chip")
        } finally {
            closed.scene.close()
            open.scene.close()
        }
    }

    // ---- where the card is, and showing and hiding it ----

    @Test fun theCardIsNotThereUntilItIsOpened() {
        val r = rig()
        try {
            assertNull(r.where("1.14"), "hidden: nothing is added to the Calendar")
            assertNotNull(r.where("1.6"), "the Habits card is at the top as before")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theCardSitsAtTheTopOfTheRightHandColumnAboveHabits() {
        val r = rig(open = true)
        try {
            val card = assertNotNull(r.where("1.14"), "the countdown card (PC1.14)")
            val habits = assertNotNull(r.where("1.6"), "the Habits card (PC1.6)")
            val upcoming = assertNotNull(r.where("1.16"), "the Upcoming card (PC1.16)")
            assertTrue(card.bottom <= upcoming.top, "above Upcoming, which sits right under it: card bottom ${card.bottom}, Upcoming top ${upcoming.top}")
            assertEquals(card.left, upcoming.left, 1f, "the same column as Upcoming")
            assertTrue(card.bottom <= habits.top, "above Habits: card bottom ${card.bottom}, Habits top ${habits.top}")
            assertEquals(card.left, habits.left, 1f, "the same column")
            assertEquals(card.width, habits.width, 1f, "the same width")
            assertTrue(card.top < 120f, "right at the top of the page (below the bar): ${card.top}")
            assertTrue(card.left > width * 0.6f, "in the right-hand column: ${card.left}")
            assertNull(r.where("0.6"), "there is no panel sliding up from the bottom any more")
            r.shot("dayoff_card")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theButtonShowsTheCardAndHidesItAgain() {
        val r = rig()
        try {
            r.clickButton()
            assertNotNull(r.where("1.14"))
            r.clickButton()
            assertNull(r.where("1.14"))
        } finally {
            r.scene.close()
        }
    }

    @Test fun theCrossInTheCardPutsItAway() {
        val r = rig(open = true)
        try {
            val cross = assertNotNull(r.where("1.14.13"), "the cross (PC1.14.13)")
            val card = r.where("1.14")!!
            assertTrue(cross.right <= card.right && cross.top >= card.top && cross.top < card.top + 30f, "in the top-right corner of the card")
            r.click(cross.center)
            assertNull(r.where("1.14"))
        } finally {
            r.scene.close()
        }
    }

    // ---- what is in the card: the time left and three buttons, nothing else until a date is to be picked or the time button is pressed ----

    @Test fun theCardIsTheTimeLeftAndThreeButtonsSideBySideAndNothingElse() {
        val r = rig(open = true)
        try {
            val card = r.where("1.14")!!
            val left = assertNotNull(r.where("1.14.1"), "the time left")
            val automatic = assertNotNull(r.where("1.14.8"), "the Automatic button (PC1.14.8)")
            val pick = assertNotNull(r.where("1.14.9"), "the Pick your own date button (PC1.14.9)")
            val time = assertNotNull(r.where("1.14.16"), "the time button (PC1.14.16)")
            assertTrue(left.bottom <= automatic.top, "the buttons are under the time left")
            assertTrue(automatic.right <= pick.left + 1f && pick.right <= time.left + 1f, "Automatic, Pick your own date, then the small time button, left to right")
            assertEquals(automatic.top, pick.top, 1f, "side by side")
            assertEquals(automatic.top, time.top, 1f, "the time button is on the same row: the card does not grow upwards or downwards for it")
            assertEquals(DAY_OFF_PICK_BUTTON_DP.toFloat(), pick.width, 1f, "Pick your own date is as wide as its words need (Automatic has what is left of the row)")
            assertTrue(automatic.width > 100f, "and Automatic still has room for its label: ${automatic.width}")
            assertEquals(DAY_OFF_TIME_BUTTON_DP.toFloat(), time.width, 1f, "and the time button is small")
            assertEquals(40f, automatic.height, 1f, "one line of text: a label that wrapped would make the button taller")
            assertEquals(40f, time.height, 1f, "the time button is one line too")
            listOf(left, automatic, pick, time).forEach { assertTrue(it.left >= card.left && it.right <= card.right && it.bottom <= card.bottom, "inside the card") }
            assertTrue(left.top - card.top < 24f, "no title above the time left, just the card's own edge: ${left.top - card.top}")
            // Nothing is dropped down yet: no calendar, no time box, no keypad, no wheels, no Use automatic, no hint.
            listOf("1.14.7", "1.14.10", "1.14.11", "1.14.12", "1.14.14", "1.14.4", "1.14.5", "1.14.6").forEach { assertNull(r.where(it), "$it is not showing yet") }
            r.shot("dayoff_card_closed")
        } finally {
            r.scene.close()
        }
    }

    @Test fun noButtonLabelIsCutOffAtTheEdge() {
        val r = rig(open = true)
        try {
            r.pointerAway()
            val picture = r.settle().toBitmap()
            // A label that fits has its button's padding empty beyond it; one that is too long runs on to the very end of the room it was given (the first version of the three-button row cut "Pick your own date" to
            // "Pick your own dat"). So the strip just inside the padding must hold no bright text pixels.
            listOf("1.14.8" to "Automatic", "1.14.9" to "Pick your own date", "1.14.16" to "the time").forEach { (id, name) ->
                val b = assertNotNull(r.where(id), id)
                var bright = 0
                for (y in (b.top + 10f).toInt() until (b.bottom - 10f).toInt()) for (x in (b.right - 8f).toInt() until (b.right - 5f).toInt()) {
                    val c = picture.getColor(x, y)
                    if ((((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000 > 150) bright++
                }
                assertEquals(0, bright, "the label of $name ($id) is cut off at the right edge of its button")
            }
        } finally {
            r.scene.close()
        }
    }

    @Test fun theRetiredNumbersAreNotReused() {
        val r = rig(open = true)
        try {
            r.openPicker()
            // PC1.14.2 and PC1.14.3 (the date and month wheels), PC1.14.4 and PC1.14.5 (the hour and minute wheels), PC1.14.6 (Use automatic) and PC0.6.x (the old
            // bottom panel) are retired: the buttons, the main calendar and the time box replace them (PC1.14.7, the card's own calendar of three rows of weeks, went on 2026-11-26;
            // PC1.14.14, the hint line, and PC0.5, the top bar's 👾 button, on 2026-11-29).
            listOf("1.14.2", "1.14.3", "1.14.4", "1.14.5", "1.14.6", "1.14.7", "1.14.14", "0.5", "0.6", "0.6.1", "0.6.2", "0.6.3").forEach { assertNull(r.where(it), it) }
        } finally {
            r.scene.close()
        }
    }

    @Test fun untilADateIsPickedNothingIsPickedAndTheTimeIsEightThirty() {
        val r = rig(open = true)
        try {
            assertNull(r.timer.pickedDate)
            assertEquals(LocalTime.of(8, 30), r.timer.time)
        } finally {
            r.scene.close()
        }
    }

    // ---- the two buttons ----

    @Test fun theButtonThatSaysHowItIsCountingIsLitInGreen() {
        val automatic = rig(open = true)
        val picked = rig(open = true, timer = DayOffTimerStore(null).also { it.pick(nov(20), LocalTime.of(8, 30)) })
        try {
            automatic.pointerAway(); picked.pointerAway()
            val a = automatic.settle().toBitmap()
            val p = picked.settle().toBitmap()
            val (aAuto, aPick) = automatic.where("1.14.8")!! to automatic.where("1.14.9")!!
            assertTrue(a.greenPixels(aAuto) > 20, "counting to the next days off: Automatic is lit (${a.greenPixels(aAuto)} green pixels)")
            assertEquals(0, a.greenPixels(aPick), "and Pick your own date is not")
            val (pAuto, pPick) = picked.where("1.14.8")!! to picked.where("1.14.9")!!
            assertEquals(0, p.greenPixels(pAuto), "a date picked: Automatic is not lit")
            assertTrue(p.greenPixels(pPick) > 20, "and Pick your own date is (${p.greenPixels(pPick)} green pixels)")
            picked.shot("dayoff_card_picked_buttons")
        } finally {
            automatic.scene.close()
            picked.scene.close()
        }
    }

    @Test fun pickYourOwnDateArmsTheMainCalendarAndAddsNothingToTheCardAndPressingItAgainPutsTheArmingAway() {
        val r = rig(open = true)
        try {
            val cardBefore = r.where("1.14")!!
            val habitsBefore = r.where("1.6")!!
            val pick = r.where("1.14.9")!!
            r.pointerAway()
            val before = r.settle().toBitmap()
            r.openPicker()
            r.pointerAway()
            assertTrue(r.settle().toBitmap().pixelsDiffer(before, pick), "the button now says 'Press a day…' and is lit")
            assertEquals(cardBefore.height, r.where("1.14")!!.height, 1f, "arming adds nothing to the card: no hint line, no time box — it stays as short as it was")
            listOf("1.14.10", "1.14.11", "1.14.12", "1.14.14").forEach { assertNull(r.where(it), "$it is not down: the time box comes only with its own button") }
            assertNull(r.where("1.14.7"), "and no calendar of its own — the main calendar is what is picked on")
            assertNull(r.timer.pickedDate, "arming it picks nothing")
            r.shot("dayoff_card_armed")
            r.openPicker()
            r.pointerAway()
            assertFalse(r.settle().toBitmap().pixelsDiffer(before, pick), "pressed again: the button is as it was")
            assertEquals(habitsBefore.top, r.where("1.6")!!.top, 1f, "and Habits has not moved")
            r.pressDay(nov(20))
            assertNull(r.timer.pickedDate, "no longer armed: a day pressed is only looked at")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theTimeButtonDropsTheTimeBoxDownUnderTheButtonsAndPutsItAwayAgain() {
        val r = rig(open = true)
        try {
            val habitsBefore = r.where("1.6")!!
            val cardBefore = r.where("1.14")!!
            val button = assertNotNull(r.where("1.14.16"), "the time button (PC1.14.16)")
            assertNull(r.where("1.14.10"), "the time box is not showing: the card stays short")
            r.openTime()
            val box = assertNotNull(r.where("1.14.10"), "pressing the button drops the time box down")
            assertNotNull(r.where("1.14.11"), "with its round pad key")
            assertTrue(button.bottom <= box.top, "under the buttons")
            assertTrue(r.where("1.14")!!.height > cardBefore.height + 20f, "the card grows only then")
            assertNull(r.where("1.14.12"), "the number pad is not down until its key is pressed")
            r.shot("dayoff_card_time_button")
            r.openTime()
            listOf("1.14.10", "1.14.11").forEach { assertNull(r.where(it), "$it put away again") }
            assertEquals(cardBefore.height, r.where("1.14")!!.height, 1f, "the card is as short as it was")
            assertEquals(habitsBefore.top, r.where("1.6")!!.top, 1f, "and Habits is back where it was")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theTimeButtonIsLitWhileTheBoxIsDownAndSaysTheTimeItCountsTo() {
        val early = rig(open = true)
        val late = rig(open = true, timer = DayOffTimerStore(null).also { it.changeTime(LocalTime.of(19, 45)) })
        try {
            early.pointerAway(); late.pointerAway()
            val area = early.where("1.14.16")!!
            assertTrue(early.settle().toBitmap().pixelsDiffer(late.settle().toBitmap(), area), "the button says 08:30 or 19:45")
            val closed = early.settle().toBitmap()
            assertEquals(0, closed.greenPixels(area), "not lit while the box is up")
            early.openTime(); early.pointerAway()
            assertTrue(early.settle().toBitmap().greenPixels(early.where("1.14.16")!!) > 20, "lit while the box is down")
        } finally {
            early.scene.close()
            late.scene.close()
        }
    }

    @Test fun pickingAndAutomaticLeaveTheTimeBoxAsTheTimeButtonLeftIt() {
        val r = rig(open = true)
        try {
            r.openTime()
            r.openPicker()
            assertNotNull(r.where("1.14.10"), "arming the calendar does not put the time box away")
            r.pressDay(nov(20))
            r.clickGroup("1.14.8")
            assertNotNull(r.where("1.14.10"), "nor does Automatic: the time is the time of day it counts to on the days off and on a picked day alike")
            r.openTime()
            assertNull(r.where("1.14.10"), "only the time button puts it away")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theNextDayPressedOnTheMainCalendarIsTheDateAtTheSameTimeAndTheCalendarStaysArmedForTheNext() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.pressDay(nov(20))
            assertEquals(nov(20), r.timer.pickedDate, "the day pressed on the main calendar is the date")
            assertEquals(LocalTime.of(8, 30), r.timer.time, "at the time already set")
            r.pressDay(nov(21))
            assertEquals(nov(21), r.timer.pickedDate, "still armed (2026-11-27): the next day pressed is the new date")
            r.shot("dayoff_card_picked_on_calendar")
        } finally {
            r.scene.close()
        }
    }

    @Test fun everyDayPressedWhileArmedIsTheNewDateAndTheHoursAndMinutesOnTopChangeAtOnce() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.pressDay(nov(20))
            r.pointerAway()
            val first = r.settle().toBitmap()
            val top = r.where("1.14.1")!!
            r.pressDay(nov(25))
            assertEquals(nov(25), r.timer.pickedDate, "the next day pressed is the new date — no need to press Pick your own date again")
            r.pointerAway()
            assertTrue(r.settle().toBitmap().pixelsDiffer(first, top), "and the time left on top is the new one, at once")
            r.pressDay(nov(13))
            assertEquals(nov(13), r.timer.pickedDate, "and again, any day from today on")
            r.pressDay(nov(5))
            assertEquals(nov(13), r.timer.pickedDate, "a day that has gone is only looked at")
            r.pressDay(nov(14))
            assertEquals(nov(14), r.timer.pickedDate, "and the calendar stays armed: the next day pressed is the date")
        } finally {
            r.scene.close()
        }
    }

    @Test fun pressingPickYourOwnDateAgainPutsTheArmingAwayButKeepsTheDateAndTheCardCountingToIt() {
        val r = rig(open = true)
        try {
            r.openTime()
            r.openPicker()
            r.pressDay(nov(20))
            r.openPicker() // the button again: stop picking
            assertEquals(nov(20), r.timer.pickedDate, "the date stays")
            assertNotNull(r.where("1.14.10"), "the time box is the time button's: it stays down")
            r.pressDay(nov(25))
            assertEquals(nov(20), r.timer.pickedDate, "no longer armed: a day pressed now is only looked at")
            r.openPicker() // arm again
            r.pressDay(nov(25))
            assertEquals(nov(25), r.timer.pickedDate, "armed again, it is the date")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aDayPressedOnTheMainCalendarWithNothingArmedJustShowsThatDay() {
        val r = rig(open = true)
        try {
            r.pressDay(nov(20))
            assertNull(r.timer.pickedDate, "nothing was armed: the countdown is untouched")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aDayBeforeTodayIsNotTakenAndTheCalendarStaysArmedForAnother() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.pressDay(nov(5))
            assertNull(r.timer.pickedDate, "a day that has gone can't be counted to")
            r.pressDay(nov(12))
            assertEquals(nov(12), r.timer.pickedDate, "tomorrow can be: the calendar stayed armed for another")
        } finally {
            r.scene.close()
        }
    }

    @Test fun automaticGoesBackToTheNextDaysOffAndPutsTheArmingAway() {
        val r = rig(open = true)
        val automatic = rig(open = true)
        try {
            r.openPicker()
            r.pressDay(nov(14))
            assertEquals(nov(14), r.timer.pickedDate)
            r.clickGroup("1.14.8")
            assertNull(r.timer.pickedDate, "counting to the next days off by itself again")
            r.click(r.gridCell(nov(11)).center) // look at today again, as the other card's page has it
            r.pointerAway(); automatic.pointerAway()
            val area = r.where("1.14")!!
            assertFalse(r.settle().toBitmap().pixelsDiffer(automatic.settle().toBitmap(), area), "the card is exactly as if nothing had ever been picked")
        } finally {
            r.scene.close()
            automatic.scene.close()
        }
    }

    @Test fun automaticWhileItIsAlreadyAutomaticJustPutsTheArmingAwayAndLeavesTheTimeBoxAlone() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            assertNotNull(r.where("1.14.10"))
            r.clickGroup("1.14.8")
            assertNotNull(r.where("1.14.10"), "the time box is the time button's: Automatic leaves it as it was")
            assertNull(r.timer.pickedDate)
            r.pressDay(nov(20))
            assertNull(r.timer.pickedDate, "and the calendar is not armed any more")
        } finally {
            r.scene.close()
        }
    }

    @Test fun closingTheCardPutsTheArmingAwayToo() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.clickGroup("1.14.13") // the cross
            assertNull(r.where("1.14"), "the card is away")
            r.clickButton()          // and back
            r.pressDay(nov(20))
            assertNull(r.timer.pickedDate, "a day pressed now is only a day looked at: the arming did not wait behind")
        } finally {
            r.scene.close()
        }
    }

    // ---- the time box: floating, with the colon put in by itself ----

    @Test fun theTimeBoxTakesTheKeyboardAfterADayIsPressedSoTheTimeCanBeTypedAtOnce() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            r.pressDay(nov(14))
            r.type("1730") // nothing clicked or tabbed: the box already has the keyboard
            assertEquals(LocalTime.of(17, 30), r.timer.time, "typed 1730: the colon went in by itself and the whole time was used at once")
            assertEquals(nov(14), r.timer.pickedDate, "the date stays")
            r.shot("dayoff_card_time_typed")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theTimeCanBeTypedBeforeAnyDayIsPressedAndItIsTheTimeItCountsToOnTheDaysOff() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            r.clickGroup("1.14.10")
            r.type("0745")
            assertEquals(LocalTime.of(7, 45), r.timer.time)
            assertNull(r.timer.pickedDate, "no day was pressed: it is the time of day it counts to on the days off")
        } finally {
            r.scene.close()
        }
    }

    @Test fun clickingTheTimeBoxAndTypingWorksToo() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            r.clickGroup("1.14.10")
            r.type("2215")
            assertEquals(LocalTime.of(22, 15), r.timer.time)
        } finally {
            r.scene.close()
        }
    }

    @Test fun aNewTimeTypedOverAWholeOneStartsAgainInsteadOfBeingLostOffTheEnd() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            r.clickGroup("1.14.10")
            r.type("0830")
            r.type("945") // the box held a whole time: this is a new one, 9:45, not "0830" with digits lost
            assertEquals(LocalTime.of(9, 45), r.timer.time)
            r.type("2000")
            assertEquals(LocalTime.of(20, 0), r.timer.time)
        } finally {
            r.scene.close()
        }
    }

    @Test fun aBurstOfKeysTypedBetweenTwoFramesAllCountEvenOverAWholeTime() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            r.clickGroup("1.14.10")
            r.typeBurst("0830")
            assertEquals(LocalTime.of(8, 30), r.timer.time, "four keys at once into the selected time")
            r.typeBurst("1852")
            assertEquals(LocalTime.of(18, 52), r.timer.time, "and four more over the whole time that is now in the box: all four count, none is lost")
            r.typeBurst("945")
            assertEquals(LocalTime.of(9, 45), r.timer.time, "three keys make 9:45")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aShortTimeIsUsedWhenEnterIsPressed() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            r.clickGroup("1.14.10")
            r.type("17")
            assertEquals(LocalTime.of(8, 30), r.timer.time, "17 alone is not a whole time yet")
            r.press(java.awt.event.KeyEvent.VK_ENTER, '\n')
            assertEquals(LocalTime.of(17, 0), r.timer.time, "Enter makes it 17:00")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aShortTimeIsUsedWhenYouLeaveTheBoxToo() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            r.clickGroup("1.14.10")
            r.type("17")
            assertEquals(LocalTime.of(8, 30), r.timer.time, "17 alone is not a whole time yet")
            r.clickGroup("1.14.11") // the 123 button: the cursor leaves the box
            assertEquals(LocalTime.of(17, 0), r.timer.time, "leaving the box makes it 17:00")
        } finally {
            r.scene.close()
        }
    }

    @Test fun clickingIntoAWholeTimeAndTypingStartsANewOneNotATackedOnOne() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            r.clickGroup("1.14.10")
            r.typeBurst("1730")
            assertEquals(LocalTime.of(17, 30), r.timer.time)
            r.clickGroup("1.14.10")
            r.typeBurst("0615")
            assertEquals(LocalTime.of(6, 15), r.timer.time, "again over the whole time that is in the box")
        } finally {
            r.scene.close()
        }
    }

    @Test fun anImpossibleTimeIsNotUsed() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            r.clickGroup("1.14.10")
            r.type("1275")
            assertEquals(LocalTime.of(8, 30), r.timer.time, "12:75 is no time of day")
            r.type("1")
            r.type("200")
            assertEquals(LocalTime.of(12, 0), r.timer.time, "and a good one typed after it is used")
        } finally {
            r.scene.close()
        }
    }

    @Test fun anImpossibleTimeMakesTheBoxRedAndAGoodOneDoesNot() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            val box = r.where("1.14.10")!!
            fun reds(): Int {
                val bitmap = r.settle().toBitmap()
                var count = 0
                for (y in box.top.toInt() until box.bottom.toInt()) for (x in box.left.toInt() until box.right.toInt()) {
                    val c = bitmap.getColor(x, y)
                    val red = (c shr 16) and 0xFF; val green = (c shr 8) and 0xFF; val blue = c and 0xFF
                    if (red > 200 && red - green > 30 && red - blue > 30) count++ // Material3 error colour: a pale red (F2B8B5)
                }
                return count
            }
            r.clickGroup("1.14.10")
            r.typeBurst("1830")
            assertEquals(0, reds(), "18:30 is a time: no red")
            r.typeBurst("1275")
            assertTrue(reds() > 20, "12:75 is not a time: the box is outlined in red (${reds()} red pixels)")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theTimeBoxHasNoGreenNeonRoundItAndItsTextIsHalfTheSizeItWas() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            r.pointerAway()
            val box = r.where("1.14.10")!!
            val picture = r.settle().toBitmap()
            // The halo and the tube were the countdown's green; look in the band round the box where they were (the pad key to its right comes later, and the hint above is further off).
            val around = Rect(box.left - 14f, box.top - 10f, box.right + 14f, box.bottom + 8f)
            var green = 0
            for (y in around.top.toInt() until around.bottom.toInt()) for (x in around.left.toInt() until around.right.toInt()) {
                val c = picture.getColor(x, y)
                val red = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val blue = c and 0xFF
                if (g - red > 14 && g > 45 && g - blue > -10) green++
            }
            assertEquals(0, green, "no green neon round the time box any more ($green greenish pixels)")
            assertTrue(box.height < 26f, "the digits are about half the size (the box's line is ${box.height} dp high; it was 40)")
            assertEquals(17, com.example.a2desktop.ui.TIME_BOX_TEXT_SP, "17 sp, half of the 34 it was")
            r.shot("dayoff_card_time_box_small")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theTimeBoxShowsTheTimeItCountsTo() {
        val early = rig(open = true)
        val late = rig(open = true, timer = DayOffTimerStore(null).also { it.changeTime(LocalTime.of(19, 45)) })
        try {
            early.openTime(); late.openTime()
            early.pointerAway(); late.pointerAway()
            assertTrue(early.settle().toBitmap().pixelsDiffer(late.settle().toBitmap(), early.where("1.14.10")!!), "the box says 08:30 or 19:45")
        } finally {
            early.scene.close()
            late.scene.close()
        }
    }

    // ---- the number pad ----

    @Test fun theKeypadButtonDropsAnATMStyleNumberPadDownUnderTheTimeBoxAndPutsItAwayAgain() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            val box = r.where("1.14.10")!!
            r.clickGroup("1.14.11")
            val pad = assertNotNull(r.where("1.14.12"), "the number pad (PC1.14.12)")
            assertTrue(box.bottom <= pad.top, "under the time box")
            // 7 8 9 on top, 4 5 6, 1 2 3, then back, 0 and OK — like a cash machine or a calculator.
            fun key(id: String) = assertNotNull(r.where("1.14.12.$id"), "key $id (PC1.14.12.$id)")
            val rows = listOf(listOf("7", "8", "9"), listOf("4", "5", "6"), listOf("1", "2", "3"), listOf("10", "0", "11"))
            rows.forEach { row ->
                val keys = row.map(::key)
                keys.zipWithNext().forEach { (a, b) -> assertTrue(a.right <= b.left + 1f, "left to right: ${row.joinToString(" ")}") }
                keys.forEach { assertEquals(keys.first().top, it.top, 1f, "one row: ${row.joinToString(" ")}") }
            }
            rows.zipWithNext().forEach { (above, below) -> assertTrue(key(above[0]).bottom <= key(below[0]).top + 1f, "${above.joinToString(" ")} is above ${below.joinToString(" ")}") }
            assertEquals(12, (0..11).count { r.where("1.14.12.$it") != null }, "twelve keys: ten digits, back and OK")
            r.shot("dayoff_card_keypad")
            r.clickGroup("1.14.11")
            assertNull(r.where("1.14.12"), "put away again")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theKeypadButtonAndTheKeysCarryNumbersAndSignsOnlyNoWords() {
        assertEquals("123", KEYPAD_BUTTON_LABEL, "the button has numbers on it")
        listOf(KEYPAD_BUTTON_LABEL, KEYPAD_BACK_LABEL, KEYPAD_DONE_LABEL).forEach { label ->
            assertTrue(label.none { it.isLetter() }, "no words on the button or the pad: '$label'")
        }
    }

    @Test fun pressingTheKeysTypesTheTimeAndAWholeOneIsUsedAtOnce() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            r.clickGroup("1.14.11")
            listOf("1", "7", "3").forEach { r.clickGroup("1.14.12.$it") }
            assertEquals(LocalTime.of(8, 30), r.timer.time, "1 7 3 is not a whole time yet: nothing changed")
            r.clickGroup("1.14.12.0")
            assertEquals(LocalTime.of(17, 30), r.timer.time, "the fourth digit makes 17:30 and it is used at once")
            assertNull(r.timer.pickedDate, "no day picked: the time of day it counts to on the days off")
            r.shot("dayoff_card_keypad_typed")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theNextDigitAfterAWholeTimeStartsANewOneAndBackTakesTheLastOneOff() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            r.clickGroup("1.14.11")
            listOf("1", "7", "3", "0").forEach { r.clickGroup("1.14.12.$it") }
            assertEquals(LocalTime.of(17, 30), r.timer.time)
            listOf("2", "0", "4", "5").forEach { r.clickGroup("1.14.12.$it") } // not 17:30 + digits lost: a new time
            assertEquals(LocalTime.of(20, 45), r.timer.time)
            r.clickGroup("1.14.12.10") // back: 20:4
            r.clickGroup("1.14.12.11") // OK: 20:04
            assertEquals(LocalTime.of(20, 4), r.timer.time, "back took the 5 off and OK used what was left")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aShortTimeOnThePadIsUsedWhenOkIsPressed() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.openTime()
            r.clickGroup("1.14.11")
            r.clickGroup("1.14.12.1"); r.clickGroup("1.14.12.7")
            assertEquals(LocalTime.of(8, 30), r.timer.time, "17 alone is not a whole time yet")
            r.clickGroup("1.14.12.11")
            assertEquals(LocalTime.of(17, 0), r.timer.time)
        } finally {
            r.scene.close()
        }
    }

    @Test fun theTimeTypedOnThePadGoesWithTheDayThatIsPicked() {
        val r = rig(open = true)
        try {
            r.openPicker()
            r.pressDay(nov(14))
            r.openTime()
            r.clickGroup("1.14.11")
            listOf("0", "6", "4", "5").forEach { r.clickGroup("1.14.12.$it") }
            assertEquals(nov(14), r.timer.pickedDate, "the date stays")
            assertEquals(LocalTime.of(6, 45), r.timer.time)
        } finally {
            r.scene.close()
        }
    }

    // ---- picking, and keeping it ----

    @Test fun aPickedDateMakesTheCardCountToItAsIfItHadAlwaysBeenPicked() {
        val preset = rig(open = true, timer = DayOffTimerStore(null).also { it.pick(nov(14), LocalTime.of(8, 30)) })
        val byHand = rig(open = true)
        try {
            byHand.openPicker()
            byHand.pressDay(nov(14))
            byHand.openPicker() // stop picking (the calendar stays armed until then), so both cards are just counting to Sat 14
            byHand.pointerAway(); preset.pointerAway()
            val area = byHand.where("1.14.1")!!
            assertFalse(byHand.settle().toBitmap().pixelsDiffer(preset.settle().toBitmap(), area), "pressed Sat 14 = picked Sat 14 beforehand: the countdown reads the same")
            val automatic = rig(open = true)
            try {
                val bitmap = automatic.settle().toBitmap()
                assertTrue(bitmap.pixelsDiffer(preset.settle().toBitmap(), automatic.where("1.14.1")!!), "the countdown in the card changed")
            } finally {
                automatic.scene.close()
            }
        } finally {
            byHand.scene.close()
            preset.scene.close()
        }
    }

    @Test fun whatWasPickedIsKeptForNextTime() {
        val file = Files.createTempDirectory("a2-dayoff-ui").resolve("t.json").toFile()
        val r = rig(open = true, timer = DayOffTimerStore(file))
        try {
            r.openPicker()
            r.pressDay(nov(14))
            r.openTime()
            r.clickGroup("1.14.10")
            r.type("0915")
            val again = DayOffTimerStore(file)
            assertEquals(nov(14), again.pickedDate)
            assertEquals(LocalTime.of(9, 15), again.time)
        } finally {
            r.scene.close()
        }
    }

    @Test fun aPickedMomentThatHasPassedSaysSoOnTheCard() {
        val passed = DayOffTimerStore(null).also { it.pick(nov(10), LocalTime.of(8, 30)) }
        val r = rig(open = true, timer = passed)
        val automatic = rig(open = true)
        try {
            val bitmap = r.settle().toBitmap()
            val auto = automatic.settle().toBitmap()
            assertTrue(bitmap.pixelsDiffer(auto, r.where("1.14.1")!!), "the card says it has passed")
            r.pointerAway()
            assertTrue(r.settle().toBitmap().greenPixels(r.where("1.14.9")!!) > 20, "and Pick your own date is the lit button")
            r.shot("dayoff_card_passed")
        } finally {
            r.scene.close()
            automatic.scene.close()
        }
    }

    @Test fun theCardKeepsTimeByItselfWhileItIsOpen() {
        val r = rig(open = true)
        try {
            val area = r.where("1.14.1")!!
            val before = r.settle().toBitmap()
            r.clock.now = r.clock.now.plusMinutes(5)
            Thread.sleep(1_400) // it looks at the clock again every second
            val after = r.settle().toBitmap()
            assertTrue(before.pixelsDiffer(after, area), "five minutes on, the time left has changed")
        } finally {
            r.scene.close()
        }
    }
}
