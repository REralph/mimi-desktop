package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.DayTone
import com.example.a2desktop.ui.NeonDayOffPicker
import com.example.a2desktop.ui.NeonWheel
import com.example.a2desktop.ui.WHEEL_DAYS
import com.example.a2desktop.ui.WHEEL_MONTHS
import com.example.a2desktop.ui.WHEEL_ROWS
import com.example.a2desktop.ui.WHEEL_ROW_DP
import com.example.a2desktop.ui.WheelGreen
import com.example.a2desktop.ui.WheelNeutral
import com.example.a2desktop.ui.WheelRed
import com.example.a2desktop.ui.dateAt
import com.example.a2desktop.ui.dateIndex
import com.example.a2desktop.ui.dateLabel
import com.example.a2desktop.ui.dateWithMonthIndex
import com.example.a2desktop.ui.monthIndex
import com.example.a2desktop.ui.monthLabel
import com.example.a2desktop.ui.neonOf
import com.example.a2desktop.ui.twoDigits
import com.example.a2desktop.ui.wheelColor
import com.example.a2desktop.ui.wheelLook
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * The neon scroll wheels (ui/NeonWheelPicker.kt, the same file as on the phone): the plain functions behind them (which row is which date, how a row
 * looks at a distance from the middle), a single wheel driven with the mouse wheel, finger drags and taps, and the four-wheel picker — date, month,
 * hour, minute — with the colours the date wheel gives work days and days off. Pictures are saved in build/test-shots.
 */
@OptIn(ExperimentalComposeUiApi::class)
class NeonWheelTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)
    private val today = d(2026, 11, 11)

    // ---- the plain functions ----

    @Test fun theDateWheelStartsTodayAndGoesForward() {
        assertEquals(0, dateIndex(today, today))
        assertEquals(1, dateIndex(today, d(2026, 11, 12)))
        assertEquals(20, dateIndex(today, d(2026, 12, 1)))
        assertEquals(d(2026, 12, 1), dateAt(today, 20))
        assertEquals(today, dateAt(today, 0))
        for (i in listOf(0, 1, 19, 365, WHEEL_DAYS - 1)) assertEquals(i, dateIndex(today, dateAt(today, i)))
    }

    @Test fun aDateBeforeTodayOrBeyondTheWheelIsBroughtToTheNearestEnd() {
        assertEquals(0, dateIndex(today, d(2026, 11, 1)))
        assertEquals(0, dateIndex(today, d(2000, 1, 1)))
        assertEquals(WHEEL_DAYS - 1, dateIndex(today, d(2100, 1, 1)))
    }

    @Test fun theMonthWheelStartsThisMonth() {
        assertEquals(0, monthIndex(today, d(2026, 11, 30)))
        assertEquals(1, monthIndex(today, d(2026, 12, 1)))
        assertEquals(2, monthIndex(today, d(2027, 1, 31)))
        assertEquals(0, monthIndex(today, d(2026, 5, 5)), "an earlier month sits at the start")
        assertEquals(WHEEL_MONTHS - 1, monthIndex(today, d(2040, 1, 1)))
    }

    @Test fun movingTheMonthKeepsTheDayWhereTheMonthIsLongEnough() {
        assertEquals(d(2026, 12, 15), dateWithMonthIndex(today, d(2026, 11, 15), 1))
        assertEquals(d(2027, 2, 28), dateWithMonthIndex(today, d(2027, 1, 31), 3), "31 January + 1 month: February has 28")
        assertEquals(d(2026, 12, 30), dateWithMonthIndex(today, d(2026, 12, 30), 1), "already in that month")
        assertEquals(d(2027, 1, 1), dateWithMonthIndex(today, d(2026, 12, 1), 2), "into the next year")
        assertEquals(d(2026, 11, 30), dateWithMonthIndex(today, d(2026, 12, 30), 0), "back a month")
    }

    @Test fun movingTheMonthBackNeverGoesBeforeToday() {
        assertEquals(today, dateWithMonthIndex(today, d(2026, 12, 3), 0), "3 December back to November would be 3 November: before today")
        assertEquals(d(2026, 11, 20), dateWithMonthIndex(today, d(2026, 12, 20), 0))
    }

    @Test fun rowsAreWrittenAsTheDateAndMonthAndTwoFigureNumbers() {
        assertEquals("Wed 11", dateLabel(today))
        assertEquals("Thu 31", dateLabel(d(2026, 12, 31)))
        assertEquals("Nov", monthLabel(today, YearMonth.of(2026, 11)))
        assertEquals("Dec", monthLabel(today, YearMonth.of(2026, 12)))
        assertEquals("Jan ’27", monthLabel(today, YearMonth.of(2027, 1)), "a month of a later year says which")
        assertEquals("08", twoDigits(8))
        assertEquals("23", twoDigits(23))
        assertEquals("00", twoDigits(0))
    }

    @Test fun theMiddleRowBurnsBrighterWithAGlowThatIsNotTooMuch() {
        val middle = wheelLook(0f)
        val next = wheelLook(1f)
        val far = wheelLook(2f)
        assertEquals(1f, middle.emphasis)
        assertEquals(0f, next.emphasis, "from a whole row away it has none of the full colour")
        assertTrue(middle.glow > next.glow, "a stronger halo in the middle")
        assertTrue(next.glow > 0.2f, "the rows around it are already shining")
        assertTrue(middle.glow <= 1f, "and the middle one's is not too much")
        assertTrue(middle.alpha > next.alpha && next.alpha > far.alpha, "fading away from the middle")
        assertTrue(middle.scale > next.scale && next.scale > far.scale)
        assertEquals(wheelLook(-1.5f), wheelLook(1.5f), "the same either side")
        assertEquals(0.5f, wheelLook(0.5f).emphasis, 1e-6f, "half-way between two rows, half the colour")
    }

    @Test fun aRowIsShadedTowardsDarkUnlessItIsTheMiddleOne() {
        val tone = WheelRed
        assertEquals(tone, wheelColor(tone, 1f))
        val shaded = wheelColor(tone, 0f)
        assertTrue(shaded.red < tone.red && shaded.green < tone.green + 0.2f && shaded.blue < tone.blue, "shaded: $shaded")
        assertTrue(shaded.red > 0.3f, "but still red, not grey")
    }

    @Test fun workIsRedAndADayOffIsGreen() {
        assertEquals(WheelRed, neonOf(DayTone.WORK))
        assertEquals(WheelGreen, neonOf(DayTone.OFF))
        assertEquals(WheelNeutral, neonOf(DayTone.UNKNOWN))
        assertTrue(WheelRed.red > 0.9f && WheelRed.green < 0.3f)
        assertTrue(WheelGreen.green > 0.9f && WheelGreen.red < 0.4f)
    }

    // ---- driving a wheel ----

    private class Rig(val scene: ImageComposeScene) {
        var time = 0L
        fun settle(frames: Int = 14): Image {
            var image: Image? = null
            repeat(frames) {
                time += 50_000_000
                image?.close()
                image = scene.render(time)
            }
            return image!!
        }

        fun shot(name: String) {
            File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(settle().encodeToData(EncodedImageFormat.PNG)!!.bytes)
        }

        fun move(to: Offset) {
            time += 20_000_000
            scene.sendPointerEvent(PointerEventType.Move, to)
        }

        /** One notch of a mouse wheel at [at]: down (later rows) or up. Not settled: several can be sent before the wheel has finished the first. */
        fun notch(at: Offset, down: Boolean) {
            move(at)
            scene.sendPointerEvent(PointerEventType.Scroll, at, scrollDelta = Offset(0f, if (down) 1f else -1f))
            time += 16_000_000
            scene.render(time).close()
        }

        fun tap(at: Offset) {
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time).close()
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            time += 16_000_000
            scene.render(time).close()
            settle()
        }

        /** Drags from [from] by [dy] pixels (negative = up) in small moves with a finger, and lets go. */
        fun drag(from: Offset, dy: Float, pointer: PointerType = PointerType.Touch) {
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, from, type = pointer)
            scene.sendPointerEvent(PointerEventType.Press, from, type = pointer, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time).close()
            val steps = 20
            for (i in 1..steps) {
                time += 16_000_000
                scene.sendPointerEvent(PointerEventType.Move, from.copy(y = from.y + dy * i / steps), type = pointer, buttons = PointerButtons(isPrimaryPressed = true))
                scene.render(time).close()
            }
            scene.sendPointerEvent(PointerEventType.Release, from.copy(y = from.y + dy), type = pointer, button = PointerButton.Primary)
            time += 16_000_000
            scene.render(time).close()
            settle()
        }
    }

    private val rowPx = WHEEL_ROW_DP.toFloat()

    /** One wheel of [count] rows on black, 240 x 240; [selected] is kept as the caller would, and every report from the wheel is listed in [calls]. */
    private inner class Wheel(count: Int, circular: Boolean, start: Int, val tone: Color = WheelGreen) {
        var selected by mutableIntStateOf(start)
        val calls = mutableListOf<Int>()
        var bounds = Rect.Zero
        val rig = Rig(
            ImageComposeScene(width = 240, height = 240, density = Density(1f)) {
                A2Theme {
                    Box(Modifier.fillMaxSize().background(Color.Black).padding(20.dp)) {
                        NeonWheel(
                            count = count, selected = selected, circular = circular,
                            onSelect = { selected = it; calls += it },
                            label = { "r$it" }, tone = { tone },
                            modifier = Modifier.fillMaxWidth().onGloballyPositioned { bounds = it.boundsInRoot() },
                        )
                    }
                }
            },
        )
        init { rig.settle() }
        val centre get() = bounds.center
        fun rowCentre(rowsFromMiddle: Int) = Offset(bounds.center.x, bounds.center.y + rowsFromMiddle * rowPx)
        fun close() = rig.scene.close()
    }

    private fun wheel(count: Int, circular: Boolean = false, start: Int = 10, tone: Color = WheelGreen, block: Wheel.() -> Unit) {
        val w = Wheel(count, circular, start, tone)
        try { w.block() } finally { w.close() }
    }

    @Test fun theWheelIsFiveRowsTallWithTheChosenOneInTheMiddle() = wheel(40) {
        assertEquals(WHEEL_ROWS * rowPx, bounds.height, 1f)
        rig.shot("neon_wheel")
    }

    @Test fun oneNotchOfTheMouseWheelMovesOneRow() = wheel(40) {
        rig.notch(centre, down = true)
        rig.settle()
        assertEquals(11, selected, "down = the rows further on")
        assertEquals(listOf(11), calls)
        rig.notch(centre, down = false)
        rig.settle()
        assertEquals(10, selected)
        assertEquals(listOf(11, 10), calls)
    }

    @Test fun severalNotchesInARowAreNotLost() = wheel(40) {
        // Three notches before the wheel has finished turning for the first one: each is counted from where the wheel is heading.
        rig.notch(centre, down = true); rig.notch(centre, down = true); rig.notch(centre, down = true)
        rig.settle()
        assertEquals(13, selected)
        rig.notch(centre, down = false); rig.notch(centre, down = false)
        rig.settle()
        assertEquals(11, selected)
    }

    @Test fun aFlatWheelStopsAtItsEnds() = wheel(40, start = 0) {
        val before = Bitmap.makeFromImage(rig.settle())
        rig.notch(centre, down = false)
        rig.settle()
        assertEquals(0, selected, "nothing before the first row")
        assertTrue(calls.isEmpty(), "and nothing was reported")
        val after = Bitmap.makeFromImage(rig.settle())
        for (y in 0 until 240) for (x in 0 until 240) {
            if (before.getColor(x, y) != after.getColor(x, y)) error("the wheel moved past its first row (it differs at $x,$y)")
        }
    }

    @Test fun aFlatWheelStopsAtItsLastRow() = wheel(40, start = 39) {
        rig.notch(centre, down = true); rig.notch(centre, down = true)
        rig.settle()
        assertEquals(39, selected)
        assertTrue(calls.isEmpty())
    }

    @Test fun aWheelThatComesRoundGoesPastItsEnds() = wheel(24, circular = true, start = 23) {
        rig.notch(centre, down = true)
        rig.settle()
        assertEquals(0, selected, "23 then 0")
        rig.notch(centre, down = false); rig.notch(centre, down = false)
        rig.settle()
        assertEquals(22, selected, "back past 0 to 23 and 22")
        assertEquals(listOf(0, 23, 22), calls)
    }

    @Test fun tappingARowBringsItToTheMiddle() = wheel(40) {
        rig.tap(rowCentre(2))
        assertEquals(12, selected)
        rig.tap(rowCentre(-1))
        assertEquals(11, selected)
    }

    @Test fun tappingTheMiddleRowChangesNothing() = wheel(40) {
        rig.tap(rowCentre(0))
        assertEquals(10, selected)
        assertTrue(calls.isEmpty())
    }

    @Test fun draggingTheWheelUpMovesItOnAndDownMovesItBack() = wheel(40) {
        rig.drag(centre, -100f) // up: the rows further on. 18 px of touch slop first, then each 34 px is a row.
        assertTrue(selected in 12..13, "dragged up about two and a half rows: $selected")
        val after = selected
        rig.drag(centre, 100f)
        assertTrue(selected in (after - 3)..(after - 2), "and back down: $selected")
    }

    @Test fun aSmallDragDoesNotMoveTheWheel() = wheel(40) {
        rig.drag(centre, -10f)
        assertEquals(10, selected)
        assertTrue(calls.isEmpty())
    }

    @Test fun theMouseCanDragTheWheelToo() = wheel(40) {
        rig.drag(centre, -100f, pointer = PointerType.Mouse)
        assertTrue(selected in 12..13, "$selected")
    }

    @Test fun aChangeTheCallerMakesRollsTheWheelThereWithoutReportingEachRowOnTheWay() = wheel(60) {
        selected = 40
        rig.settle()
        assertTrue(calls.isEmpty(), "nothing the user did, so nothing reported: $calls")
        // It really is on row 40: it looks exactly like a wheel that started there.
        val a = Bitmap.makeFromImage(rig.settle())
        val fresh = Wheel(60, false, 40)
        try {
            val b = Bitmap.makeFromImage(fresh.rig.settle())
            for (y in 0 until 240) for (x in 0 until 240) {
                if (a.getColor(x, y) != b.getColor(x, y)) error("the rolled wheel differs from one that started on row 40 at $x,$y")
            }
        } finally {
            fresh.close()
        }
    }

    @Test fun aCircularWheelTakesTheShortWayRound() = wheel(24, circular = true, start = 23) {
        selected = 1 // 23 -> 0 -> 1: two rows on, not 22 back
        rig.settle()
        assertTrue(calls.isEmpty())
        rig.notch(centre, down = true)
        rig.settle()
        assertEquals(2, selected, "one more row from 1 (it did not end up somewhere else)")
    }

    // ---- how it looks ----

    private fun Bitmap.maxChannel(area: Rect, channel: (Int) -> Int): Int {
        var best = 0
        for (y in area.top.toInt() until area.bottom.toInt()) for (x in area.left.toInt() until area.right.toInt()) best = maxOf(best, channel(getColor(x, y)))
        return best
    }

    private val red = { c: Int -> (c shr 16) and 0xFF }
    private val green = { c: Int -> (c shr 8) and 0xFF }

    private fun Wheel.row(offset: Int) = Rect(bounds.left, bounds.center.y + offset * rowPx - rowPx / 2, bounds.right, bounds.center.y + offset * rowPx + rowPx / 2)

    @Test fun theMiddleRowIsFullNeonAndTheRowsAroundItAreShaded() = wheel(40, tone = WheelRed) {
        val image = Bitmap.makeFromImage(rig.settle())
        val middle = image.maxChannel(row(0), red)
        val above = image.maxChannel(row(-1), red)
        val below = image.maxChannel(row(1), red)
        val far = image.maxChannel(row(2), red)
        assertTrue(middle > 235, "the chosen row burns full red: $middle")
        assertTrue(above < 150 && below < 150, "the rows beside it are shaded: $above, $below")
        assertTrue(far < above && far > 10, "the next ones are fainter still but there: $far < $above")
        rig.shot("neon_wheel_red")
    }

    @Test fun aGreenWheelIsGreenInTheMiddle() = wheel(40, tone = WheelGreen) {
        val image = Bitmap.makeFromImage(rig.settle())
        assertTrue(image.maxChannel(row(0), green) > 235)
        assertTrue(image.maxChannel(row(-1), green) < 190)
    }

    @Test fun theRowsFurtherFromTheMiddleGiveOffLessLight() = wheel(40, tone = WheelGreen) {
        // Total green light of each row (letters and halo together): the rows beside the middle shine already, and less the further out they are.
        val image = Bitmap.makeFromImage(rig.settle())
        fun light(offset: Int): Long {
            val r = row(offset)
            var sum = 0L
            for (y in r.top.toInt() until r.bottom.toInt()) for (x in r.left.toInt() until r.right.toInt()) sum += green(image.getColor(x, y))
            return sum
        }
        assertTrue(light(-1) > 0 && light(1) > 0, "the rows beside the middle are already shining")
        assertTrue(light(-1) > light(-2) && light(1) > light(2), "and the further out, the fainter: ${light(-1)} > ${light(-2)}")
    }

    // ---- the four wheels together ----

    private inner class Picker(
        var date: LocalDate = d(2026, 11, 30),
        var time: LocalTime = LocalTime.of(8, 30),
        val tone: (LocalDate) -> DayTone = { DayTone.UNKNOWN },
    ) {
        var dateState by mutableStateOf(date)
        var timeState by mutableStateOf(time)
        val dates = mutableListOf<LocalDate>()
        val times = mutableListOf<LocalTime>()
        var dateBounds = Rect.Zero
        var monthBounds = Rect.Zero
        var hourBounds = Rect.Zero
        var minuteBounds = Rect.Zero
        val rig = Rig(
            ImageComposeScene(width = 420, height = 240, density = Density(1f)) {
                A2Theme {
                    Box(Modifier.fillMaxSize().background(Color.Black).padding(20.dp)) {
                        NeonDayOffPicker(
                            date = dateState, time = timeState, today = today, dayTone = tone,
                            onDate = { dateState = it; dates += it },
                            onTime = { timeState = it; times += it },
                            dateModifier = Modifier.onGloballyPositioned { dateBounds = it.boundsInRoot() },
                            monthModifier = Modifier.onGloballyPositioned { monthBounds = it.boundsInRoot() },
                            hourModifier = Modifier.onGloballyPositioned { hourBounds = it.boundsInRoot() },
                            minuteModifier = Modifier.onGloballyPositioned { minuteBounds = it.boundsInRoot() },
                        )
                    }
                }
            },
        )
        init { rig.settle() }
        fun close() = rig.scene.close()
    }

    private fun picker(date: LocalDate = d(2026, 11, 30), time: LocalTime = LocalTime.of(8, 30), tone: (LocalDate) -> DayTone = { DayTone.UNKNOWN }, block: Picker.() -> Unit) {
        val p = Picker(date, time, tone)
        try { p.block() } finally { p.close() }
    }

    @Test fun theFourWheelsSitSideBySideDateMonthHourMinuteInThatOrder() = picker {
        assertTrue(dateBounds.right <= monthBounds.left + 1f && monthBounds.right <= hourBounds.left + 1f && hourBounds.right <= minuteBounds.left + 1f)
        assertTrue(dateBounds.width > monthBounds.width && monthBounds.width > hourBounds.width, "the date is the widest, the month next")
        assertEquals(hourBounds.width, minuteBounds.width, 1f)
        rig.shot("neon_picker")
    }

    @Test fun scrollingTheDateWheelPastTheEndOfTheMonthMovesOnToTheNextOneAndTheMonthWheelFollowsQuietly() = picker(date = d(2026, 11, 30)) {
        rig.notch(dateBounds.center, down = true)
        rig.settle()
        assertEquals(listOf(d(2026, 12, 1)), dates, "one scroll, one report — the month wheel following it did not report back")
        rig.notch(dateBounds.center, down = true)
        rig.settle()
        assertEquals(listOf(d(2026, 12, 1), d(2026, 12, 2)), dates)
        assertTrue(times.isEmpty())
    }

    @Test fun scrollingTheMonthWheelMovesTheDateByAMonthKeepingTheDay() = picker(date = d(2027, 1, 31)) {
        rig.notch(monthBounds.center, down = true)
        rig.settle()
        assertEquals(listOf(d(2027, 2, 28)), dates, "31 January a month on is 28 February")
    }

    @Test fun theMonthWheelCannotGoBeforeToday() = picker(date = d(2026, 11, 20)) {
        rig.notch(monthBounds.center, down = false)
        rig.settle()
        assertTrue(dates.isEmpty(), "this month is the first row")
        // From December, back to November would be before today if the day is early: it lands on today.
        dateState = d(2026, 12, 3)
        rig.settle()
        rig.notch(monthBounds.center, down = false)
        rig.settle()
        assertEquals(listOf(today), dates)
    }

    @Test fun theHourAndMinuteWheelsChangeTheTimeAndComeRound() = picker(time = LocalTime.of(23, 59)) {
        rig.notch(hourBounds.center, down = true)
        rig.settle()
        assertEquals(listOf(LocalTime.of(0, 59)), times)
        rig.notch(minuteBounds.center, down = true)
        rig.settle()
        assertEquals(LocalTime.of(0, 0), times.last(), "59 -> 00 on the minute wheel")
        assertTrue(dates.isEmpty())
    }

    @Test fun anHourAndAMinuteTypedIntoNothingButScrolledGiveTheTimeSeenOnTheWheels() = picker(time = LocalTime.of(8, 30)) {
        rig.notch(hourBounds.center, down = true); rig.notch(hourBounds.center, down = true)
        rig.notch(minuteBounds.center, down = false)
        rig.settle()
        assertEquals(LocalTime.of(10, 29), timeState)
    }

    @Test fun theDateWheelTintsWorkDaysRedAndDaysOffGreen() {
        // Even days are days off, odd days are work.
        val tone = { date: LocalDate -> if (date.dayOfMonth % 2 == 0) DayTone.OFF else DayTone.WORK }
        picker(date = d(2026, 11, 12), tone = tone) {
            val off = Bitmap.makeFromImage(rig.settle())
            val middle = Rect(dateBounds.left, dateBounds.center.y - rowPx / 2, dateBounds.right, dateBounds.center.y + rowPx / 2)
            assertTrue(off.maxChannel(middle, green) > 235 && off.maxChannel(middle, red) < 150, "12 November is a day off: green in the middle")
            val above = Rect(dateBounds.left, dateBounds.center.y - 1.5f * rowPx, dateBounds.right, dateBounds.center.y - 0.5f * rowPx)
            assertTrue(off.maxChannel(above, red) > 60 && off.maxChannel(above, red) > off.maxChannel(above, green), "the 11th above it is a work day: shaded red")
            rig.notch(dateBounds.center, down = true)
            val work = Bitmap.makeFromImage(rig.settle())
            assertTrue(work.maxChannel(middle, red) > 235 && work.maxChannel(middle, green) < 150, "13 November is work: red in the middle")
            rig.shot("neon_picker_colours")
        }
    }

    @Test fun datesTheWorkTimesDoNotCoverAreAColdWhiteNeitherRedNorGreen() = picker(date = d(2026, 11, 12)) {
        val image = Bitmap.makeFromImage(rig.settle())
        val middle = Rect(dateBounds.left, dateBounds.center.y - rowPx / 2, dateBounds.right, dateBounds.center.y + rowPx / 2)
        assertTrue(image.maxChannel(middle, red) > 180 && image.maxChannel(middle, green) > 180, "white-ish: both channels high")
    }
}
