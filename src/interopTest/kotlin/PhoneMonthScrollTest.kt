package com.example.a2desktop

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.a2.ui.calendar.CALENDAR_ROW_DP
import com.example.a2.ui.calendar.GRID_VISIBLE_ROWS
import com.example.a2.ui.calendar.JUMP_ANIMATED_ROWS
import com.example.a2.ui.calendar.MonthJump
import com.example.a2.ui.calendar.ScrollingWeeks
import com.example.a2.ui.calendar.firstOfMonthColumn
import com.example.a2.ui.calendar.gridAnchor
import com.example.a2.ui.calendar.gridRowMonday
import com.example.a2.ui.calendar.gridWeeks
import com.example.a2.ui.calendar.monthShownAt
import com.example.a2.ui.theme.SELECT_FILL_ALPHA
import com.example.a2.ui.calendar.monthStartRow
import com.example.a2.ui.theme.selectedDay
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat

/**
 * The phone's month grid as a smooth scroll — the phone's own file (ui/calendar/MonthScroll.kt, `ScrollingWeeks`), compiled here and driven with real finger events inside a page that scrolls, as on the phone:
 * a finger moves the weeks by exactly the distance it travels (never a whole month at a swipe), both months stay in view together, the month name follows, a flick carries on and stops by itself, the arrows and
 * Today scroll to a month's first week, a finger that takes over on the way leaves the right name, a tap still reaches the day, and a line of white neon runs where a month begins.
 */
@OptIn(ExperimentalComposeUiApi::class)
class PhoneMonthScrollTest {
    private val today = LocalDate.of(2026, 11, 11)
    private val anchor = gridAnchor(today)
    private val november = YearMonth.of(2026, 11)
    private val december = YearMonth.of(2026, 12)
    private val rowPx = CALENDAR_ROW_DP.toFloat()
    private val topPx = 40f // what sits above the grid on the page (the top row and the weekday names)
    private val width = 360
    private val sideInset = 8f
    private val columnPx = (width - 2 * sideInset) / 7f

    private class Rig(val today: LocalDate, start: YearMonth) {
        var shown by mutableStateOf(start)
        var jump by mutableStateOf(MonthJump(start, 0))
        var present by mutableStateOf(true)
        /** The day pressed, if any: it rises with its light as on the Calendar (the tests' build switches that effect off; the pictures turn it on). */
        var selected by mutableStateOf<LocalDate?>(null)
        val reports = mutableListOf<YearMonth>()
        var jumpsDone = 0
        val taps = mutableListOf<LocalDate>()
        /** Where each composed week (by its Monday) and each day's slot really are on screen. */
        val rowBounds = mutableMapOf<LocalDate, Rect>()
        val cellBounds = mutableMapOf<LocalDate, Rect>()
        var list: LazyListState? = null
        var page: ScrollState? = null
        var bounds = Rect.Zero
        var time = 0L
        val scene = ImageComposeScene(width = 360, height = 640, density = Density(1f)) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                val pageState = rememberScrollState()
                page = pageState
                Column(Modifier.verticalScroll(pageState)) {
                    Spacer(Modifier.height(40.dp))
                    if (present) {
                        val state = rememberLazyListState(initialFirstVisibleItemIndex = monthStartRow(gridAnchor(today), shown))
                        list = state
                        ScrollingWeeks(
                            today = today,
                            month = shown,
                            jump = jump,
                            onMonthShown = { shown = it; reports += it },
                            onJumpDone = { jumpsDone++ },
                            state = state,
                            modifier = Modifier.onGloballyPositioned { bounds = it.boundsInRoot() },
                        ) { monday, rowModifier ->
                            // The week with the selected day is drawn above the others, as on the Calendar.
                            val hasSelected = selected?.let { it.toEpochDay() - monday.toEpochDay() in 0..6 } == true
                            Row(rowModifier.zIndex(if (hasSelected) 1f else 0f).onGloballyPositioned { rowBounds[monday] = it.boundsInRoot() }) {
                                repeat(7) { column ->
                                    val date = monday.plusDays(column.toLong())
                                    Box(
                                        Modifier.weight(1f).fillMaxHeight().onGloballyPositioned { cellBounds[date] = it.boundsInRoot() }.padding(1.5.dp)
                                            .selectedDay(date == selected, corner = 8.dp, gap = 3.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            // Faint white over the page, as the Calendar's cells are (an opaque fill would hide the light the selected day has inside it).
                                            .background(Color.White.copy(alpha = if (date == selected) SELECT_FILL_ALPHA else 0.06f))
                                            .clickable { taps += date },
                                    ) {
                                        BasicText(date.dayOfMonth.toString(), style = TextStyle(color = if (date.month.value % 2 == 0) Color(0xFFE0C080) else Color.White, fontSize = 12.sp))
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(900.dp))
                }
            }
        }

        init { frames(6) }

        fun frames(n: Int = 1) = repeat(n) { time += 16_000_000; scene.render(time).close() }

        /** Where the list is, in pixels from the very first row: whole rows plus how far the top one is scrolled. */
        val position: Float get() = list!!.let { it.firstVisibleItemIndex * CALENDAR_ROW_DP.toFloat() + it.firstVisibleItemScrollOffset }

        val top: Int get() = list!!.firstVisibleItemIndex

        private fun send(kind: PointerEventType, at: Offset, down: Boolean = true) {
            scene.sendPointerEvent(
                kind, at, timeMillis = time / 1_000_000, type = PointerType.Touch,
                buttons = if (down) PointerButtons(isPrimaryPressed = true) else null,
                button = if (kind == PointerEventType.Press || kind == PointerEventType.Release) PointerButton.Primary else null,
            )
        }

        /**
         * A finger drags from [from] by [dy] pixels (negative = up) in [steps] small moves, one a frame (the pointer events carry the simulated clock, so the speed is real), rests there a moment when [hold] so
         * that nothing is left over to fling, and lifts.
         */
        fun drag(from: Offset, dy: Float, steps: Int = 20, hold: Boolean = true) {
            time += 100_000_000
            send(PointerEventType.Move, from, down = false)
            send(PointerEventType.Press, from)
            scene.render(time).close()
            for (i in 1..steps) {
                time += 16_000_000
                send(PointerEventType.Move, from.copy(y = from.y + dy * i / steps))
                scene.render(time).close()
            }
            if (hold) frames(12)
            send(PointerEventType.Release, from.copy(y = from.y + dy), down = false)
            frames(4)
        }

        /** A quick flick: the finger is still moving when it lifts, so the list carries on by itself. */
        fun flick(from: Offset, dy: Float) = drag(from, dy, steps = 6, hold = false)

        fun settle(n: Int = 90) = frames(n)

        fun tap(at: Offset) {
            time += 100_000_000
            send(PointerEventType.Move, at, down = false)
            send(PointerEventType.Press, at)
            scene.render(time).close()
            time += 16_000_000
            send(PointerEventType.Release, at, down = false)
            frames(3)
        }

        /** Asks for a month the way the Calendar page does: the name is set at once and the grid is told to scroll. */
        fun request(month: YearMonth) {
            shown = month
            jump = MonthJump(month, jump.nonce + 1)
        }

        fun picture(name: String) {
            time += 16_000_000
            File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(scene.render(time).use { it.encodeToData(EncodedImageFormat.PNG)!!.bytes })
        }

        fun bitmap(): Bitmap {
            time += 16_000_000
            return scene.render(time).use { Bitmap.makeFromImage(it) }
        }

        fun close() = scene.close()
    }

    private fun rig(start: YearMonth = november, block: Rig.() -> Unit) {
        val r = Rig(today, start)
        try { r.block() } finally { r.close() }
    }

    /** The middle of the grid, where a finger goes down to scroll it. */
    private val gridMiddle = Offset(180f, topPx + 3 * rowPx)

    // ---- at rest ----

    @Test fun theGridIsSixRowsTallAtRestOnAMonthsFirstWeekWhateverTheMonth() {
        // November 2026 needs six rows, December five and February 2027 only four: the grid is the same height for all of them.
        listOf(november, december, YearMonth.of(2027, 2)).forEach { month ->
            rig(month) {
                assertEquals(GRID_VISIBLE_ROWS * rowPx, bounds.height, 0.5f, "$month: six rows of $rowPx")
                assertEquals(width.toFloat(), bounds.width, 0.5f)
                assertEquals(topPx, bounds.top, 0.5f)
                assertEquals(monthStartRow(anchor, month), top, "$month rests with its first week at the top")
                assertEquals(0, list!!.firstVisibleItemScrollOffset)
                assertTrue(reports.all { it == month }, "nothing but the month itself is reported at rest: $reports")
                val first = rowBounds.getValue(gridRowMonday(anchor, monthStartRow(anchor, month)))
                assertEquals(sideInset, first.left, 0.5f, "$month: the rows start 8 dp in from the left")
                assertEquals(width - sideInset, first.right, 0.5f, "$month: and stop 8 dp short of the right")
                assertEquals(rowPx, first.height, 0.5f, "$month: a row is 49 dp")
                assertEquals(topPx, first.top, 0.5f, "$month: the first row is at the top of the grid")
            }
        }
    }

    // ---- a finger ----

    @Test fun aFingerMovesTheGridByTheDistanceItTravelsNotAMonthAtATime() = rig {
        val start = position
        drag(gridMiddle, -100f)
        val moved = position - start
        assertTrue(moved in 60f..105f, "a 100 px drag moved the weeks about 100 px (a little is the finger's slop): $moved")
        assertTrue(top - monthStartRow(anchor, november) <= 2, "two rows on, no more: top row $top")
        assertEquals(november, shown, "still November: most of the six rows are still its")
        assertEquals(0, page!!.value, "the page under the grid did not move")
        // Keep going in small drags: the name changes exactly when the weeks have moved three rows (the third row in view is then December's), and not before.
        var before = position
        var guard = 0
        while (shown == november && guard++ < 8) {
            before = position
            drag(gridMiddle, -60f)
        }
        assertEquals(december, shown, "past the middle of the weeks: December")
        assertTrue(before - start < 3 * rowPx, "it was still November the drag before, at ${before - start} px")
        assertTrue(position - start >= 3 * rowPx, "and December once three rows had gone by: ${position - start} px")
        assertEquals(monthShownAt(anchor, top), shown)
        assertEquals(setOf(november, december), reports.toSet(), "only these two months were ever named: $reports")
    }

    @Test fun aFingerGoesBackAsEasilyAsOnAndTheNameFollowsBothWays() = rig {
        val start = position
        drag(gridMiddle, -220f)
        val onwards = position
        assertTrue(onwards - start in 160f..230f, "moved on about 220 px: ${onwards - start}")
        assertEquals(monthShownAt(anchor, top), shown)
        drag(gridMiddle, 220f)
        assertEquals(start, position, 12f, "and back to where it was")
        assertEquals(november, shown, "back on November")
        drag(gridMiddle, 150f)
        assertEquals(monthShownAt(anchor, top), shown, "scrolling the other way, towards earlier months, the name follows too")
        assertEquals(YearMonth.of(2026, 10), shown, "three rows back is October's")
    }

    @Test fun bothMonthsAreInViewTogetherWhileTheWeeksAreBetweenThem() = rig {
        drag(gridMiddle, -120f)
        val days = list!!.layoutInfo.visibleItemsInfo.flatMap { info -> (0..6).map { gridRowMonday(anchor, info.index).plusDays(it.toLong()) } }
        assertTrue(LocalDate.of(2026, 11, 20) in days && LocalDate.of(2026, 12, 10) in days, "the end of November and the start of December are on show at once")
        assertTrue(days.map { YearMonth.from(it) }.toSet().containsAll(listOf(november, december)))
        picture("phone_month_scroll_between")
    }

    @Test fun aFlickCarriesOnAfterTheFingerLiftsAndStopsByItself() = rig {
        val start = position
        flick(gridMiddle, -120f)
        val atLift = position
        assertTrue(atLift > start, "the grid moved with the finger: $atLift")
        settle(120)
        val carried = position
        assertTrue(carried > atLift + 40f, "it kept going after the finger lifted: $atLift then $carried")
        val later = position.also { settle(30) }
        assertEquals(later, position, 0.5f, "and came to rest on its own")
        assertEquals(monthShownAt(anchor, top), shown)
    }

    @Test fun aTapOnADayStillReachesThatDay() = rig {
        // The third row (Mon 9 Nov to Sun 15 Nov), the fourth column (Thursday): Thu 12 Nov.
        tap(Offset(sideInset + 3.5f * columnPx, topPx + 2.5f * rowPx))
        assertEquals(listOf(LocalDate.of(2026, 11, 12)), taps)
        drag(gridMiddle, -80f)
        assertEquals(listOf(LocalDate.of(2026, 11, 12)), taps, "a drag across the days is a scroll, not a press on any of them")
    }

    @Test fun aFingerOnTheGridScrollsTheGridAndAFingerBelowItScrollsThePage() = rig {
        val before = position
        drag(gridMiddle, -90f)
        assertTrue(position > before + 50f, "the grid moved")
        assertEquals(0, page!!.value, "and the page stayed")
        val gridAt = position
        drag(Offset(180f, topPx + GRID_VISIBLE_ROWS * rowPx + 120f), -100f)
        assertTrue(page!!.value > 50, "a finger below the grid scrolled the page: ${page!!.value}")
        assertEquals(gridAt, position, 0.5f, "and the weeks stayed where they were")
    }

    // ---- the buttons that name a month ----

    @Test fun anArrowSlidesToTheNextMonthsFirstWeekWithoutNamingTheMonthsInBetween() = rig {
        reports.clear()
        request(december)
        frames(2)
        assertTrue(jumpsDone == 0, "it is on its way, not there yet")
        settle()
        assertEquals(monthStartRow(anchor, december), top)
        assertEquals(0, list!!.firstVisibleItemScrollOffset, "December's first week is at the top, exactly")
        assertEquals(1, jumpsDone, "and it said so, once")
        assertTrue(reports.all { it == december }, "on the way it never named November again: $reports")
        assertEquals(december, shown)
    }

    @Test fun aSlideThroughAMonthDoesNotNameItOnTheWay() = rig {
        // By hand two rows on (still named November), then January is asked for: the weeks slide on through December (named for most of the way) but the name goes straight to the one asked for.
        drag(gridMiddle, -(2 * rowPx + 20f))
        assertEquals(november, shown, "two rows on is still November")
        val january = YearMonth.of(2027, 1)
        assertTrue(monthStartRow(anchor, january) - top <= JUMP_ANIMATED_ROWS, "close enough to slide: ${monthStartRow(anchor, january) - top} rows")
        reports.clear()
        request(january)
        val seen = mutableSetOf<YearMonth>()
        repeat(90) { frames(1); seen += monthShownAt(anchor, list!!.firstVisibleItemIndex) }
        assertTrue(december in seen, "the weeks really did pass through December: $seen")
        assertEquals(january, shown)
        assertEquals(listOf(january), reports.distinct(), "but December was never named on the way: $reports")
        assertEquals(monthStartRow(anchor, january), top)
    }

    @Test fun aLongWayGoesAtOnce() = rig {
        val far = YearMonth.of(2028, 5)
        assertTrue(abs(monthStartRow(anchor, far) - top) > JUMP_ANIMATED_ROWS)
        request(far)
        frames(2)
        assertEquals(monthStartRow(anchor, far), top, "no long ride: two frames and it is there")
        assertEquals(1, jumpsDone)
        assertEquals(far, shown)
        picture("phone_month_scroll_far")
    }

    @Test fun twoArrowsInARowEndOnTheSecondMonth() = rig {
        request(december)
        frames(3)
        request(YearMonth.of(2027, 1))
        settle()
        assertEquals(monthStartRow(anchor, YearMonth.of(2027, 1)), top)
        assertEquals(YearMonth.of(2027, 1), shown)
        assertEquals(1, jumpsDone, "only the second one got there")
    }

    @Test fun aFingerThatTakesTheGridOverOnTheWayLeavesTheNameRight() = rig {
        request(december) // the name says December at once
        frames(3)         // but the grid has hardly begun to move
        assertEquals(december, shown)
        drag(gridMiddle, 30f) // a finger takes over, pulling it back
        settle()
        assertEquals(0, jumpsDone, "it never got there")
        assertEquals(monthShownAt(anchor, top), shown, "the name is the month really in view, not the one that was asked for")
        assertEquals(november, shown)
    }

    @Test fun comingBackToTheGridDoesNotRepeatAnOldJump() = rig {
        request(december)
        settle()
        drag(gridMiddle, -400f) // by hand, on to later months
        val named = shown
        assertTrue(named != december, "the finger took it past December: $named")
        present = false
        frames(4)
        present = true
        frames(6)
        assertEquals(monthStartRow(anchor, shown), top, "it comes back on the month in view, not on the December that was asked for long ago")
        assertEquals(named, shown)
    }

    // ---- the white neon line ----

    private fun isLine(c: Int): Boolean {
        val red = (c shr 16) and 0xFF
        val green = (c shr 8) and 0xFF
        val blue = c and 0xFF
        return minOf(red, green, blue) >= 60 && maxOf(red, green, blue) - minOf(red, green, blue) <= 45
    }

    /** Whether the neon line passes through (x, y): one of the pixels within two either side of y is its white. */
    private fun Bitmap.lineAt(x: Float, y: Float): Boolean = (-2..2).any { d -> isLine(getColor(x.toInt().coerceIn(0, width - 1), (y + d).toInt().coerceIn(0, height - 1))) }

    private fun Bitmap.lineAcross(x: Float, y: Float): Boolean = (-2..2).any { d -> isLine(getColor((x + d).toInt().coerceIn(0, width - 1), y.toInt().coerceIn(0, height - 1))) }

    private fun columnX(column: Int) = sideInset + (column + 0.5f) * columnPx
    private fun rowTop(row: Int) = topPx + row * rowPx

    @Test fun whereANewMonthBeginsAWhiteNeonStaircaseRunsAlongTheCellEdges() = rig {
        val bitmap = bitmap()
        // The cells are where the line's formula puts them: 1 Nov in column 6 of the first row, Mon 30 Nov in column 0 and Tue 1 Dec in column 1 of the last row.
        fun slot(date: LocalDate) = cellBounds.getValue(date)
        assertEquals(sideInset + 6 * columnPx, slot(LocalDate.of(2026, 11, 1)).left, 1.5f, "1 Nov: column 6 (a column is a whole number of pixels, so up to a pixel off the line's own figure)")
        assertEquals(rowTop(0), slot(LocalDate.of(2026, 11, 1)).top, 0.5f, "1 Nov: the first row")
        assertEquals(sideInset, slot(LocalDate.of(2026, 11, 30)).left, 0.5f, "Mon 30 Nov: column 0")
        assertEquals(sideInset + 1 * columnPx, slot(LocalDate.of(2026, 12, 1)).left, 1.5f, "1 Dec: column 1")
        assertEquals(rowTop(5), slot(LocalDate.of(2026, 12, 1)).top, 0.5f, "1 Dec: the last row")
        // 1 Nov is a Sunday (column 6 of the first row, Mon 26 Oct to Sun 1 Nov): the line runs along the bottom of the October days to its left.
        (0..5).forEach { assertTrue(bitmap.lineAt(columnX(it), rowTop(1)), "under row 0, column $it: the end of the line below the October days") }
        assertFalse(bitmap.lineAt(columnX(6), rowTop(1)), "but not under the 1st itself, which is the first day of the new month")
        // 1 December is a Tuesday (column 1 of the last row, Mon 30 Nov to Sun 6 Dec): the line runs along the top of December's days, to the right of the 1st.
        (1..6).forEach { assertTrue(bitmap.lineAt(columnX(it), rowTop(5)), "above row 5, column $it: the top of the December days") }
        assertFalse(bitmap.lineAt(columnX(0), rowTop(5)), "but not above Mon 30 Nov, which is still November")
        // The step down between Mon 30 Nov and Tue 1 Dec, and nowhere else down that row.
        val edge = sideInset + 1 * columnPx
        assertTrue(bitmap.lineAcross(edge, rowTop(5) + rowPx / 2f), "the line goes down between Mon 30 Nov and Tue 1 Dec")
        assertFalse(bitmap.lineAcross(sideInset + 3 * columnPx, rowTop(5) + rowPx / 2f), "and not down the middle of the week")
        // And nowhere else between the rows.
        listOf(2, 3, 4).forEach { row -> (0..6).forEach { assertFalse(bitmap.lineAt(columnX(it), rowTop(row)), "no line between rows ${row - 1} and $row, column $it") } }
        picture("phone_month_scroll_rest")
    }

    @Test fun aMonthThatBeginsOnAMondayHasAStraightLineAcrossTheTopOfItsFirstRow() = rig(YearMonth.of(2027, 2)) {
        val bitmap = bitmap()
        // 1 Feb 2027 is a Monday: the grid rests with that row at the top, and the line runs along its top edge; 1 Mar is a Monday too, in the fifth row (Mon 1 Mar to Sun 7 Mar).
        (0..6).forEach { assertTrue(bitmap.lineAt(columnX(it), rowTop(0)), "along the top of February's first row, column $it") }
        (0..6).forEach { assertTrue(bitmap.lineAt(columnX(it), rowTop(4)), "straight across above March's first row, column $it") }
        listOf(1, 2, 3).forEach { row -> (0..6).forEach { assertFalse(bitmap.lineAt(columnX(it), rowTop(row)), "no line between rows ${row - 1} and $row") } }
    }

    @Test fun theLineIsCutOffAtTheGridsEdgesNotDrawnOverWhatIsAboveOrBelow() = rig {
        // Scrolled on by a row or more, the October/November boundary (the bottom of the first row) goes up past the top of the grid: none of its glow may show over the page above, at any of these places.
        repeat(4) {
            drag(gridMiddle, -40f)
            val bitmap = bitmap()
            val above = (0 until (topPx - 6f).toInt()).any { y -> (0 until width).any { x -> isLine(bitmap.getColor(x, y)) } }
            assertFalse(above, "nothing bright over the page above the grid, with the weeks moved ${position - monthStartRow(anchor, november) * rowPx} px")
        }
        // And the other way: scrolled back, the December line (the top of the last row) goes down past the bottom of the grid and must not show over what is under it.
        drag(gridMiddle, 300f)
        repeat(3) {
            drag(gridMiddle, 40f)
            val bitmap = bitmap()
            val below = ((topPx + GRID_VISIBLE_ROWS * rowPx + 6f).toInt() until 640).any { y -> (0 until width).any { x -> isLine(bitmap.getColor(x, y)) } }
            assertFalse(below, "nothing bright over the page under the grid")
        }
    }

    // ---- the selected day at the edges of the grid ----

    @Test fun aSelectedDayInTheTopMiddleAndBottomRowsIsPicturedWithItsLight() {
        val before = System.getProperty("a2desktop.select")
        System.setProperty("a2desktop.select", "on") // the tests' build switches the effect off; this one is about how it sits in the list
        try {
            listOf("top" to LocalDate.of(2026, 10, 28), "middle" to LocalDate.of(2026, 11, 11), "bottom" to LocalDate.of(2026, 12, 3)).forEach { (name, day) ->
                rig {
                    selected = day
                    settle(30) // the light takes a quarter of a second to come up
                    picture("phone_month_scroll_selected_$name")
                    val cell = cellBounds.getValue(day)
                    val bitmap = bitmap()
                    if (name == "middle") {
                        // The light is INSIDE the box (2026-11-29): just inside its bottom edge it is white and bright, and the gap under the box is dark.
                        val inside = bitmap.getColor(cell.center.x.toInt(), (cell.bottom - 4f).toInt())
                        val middle = bitmap.getColor(cell.center.x.toInt(), (cell.top + cell.height * 0.35f).toInt())
                        assertTrue(((inside shr 16) and 0xFF) > ((middle shr 16) and 0xFF) + 10, "the light shows inside the box, brightest along its bottom edge: ${Integer.toHexString(inside)} against ${Integer.toHexString(middle)} higher up")
                        val under = bitmap.getColor(cell.center.x.toInt(), (cell.bottom + 3f).toInt())
                        assertTrue(((under shr 16) and 0xFF) < 40, "and not under it: ${Integer.toHexString(under)}")
                    }
                }
            }
        } finally {
            if (before == null) System.clearProperty("a2desktop.select") else System.setProperty("a2desktop.select", before)
        }
    }

    // ---- the phone's dates are the desktop's dates ----

    @Test fun theDatesBehindTheGridAreTheSameAsTheDesktops() {
        val dates = listOf(LocalDate.of(2026, 11, 11), LocalDate.of(2027, 1, 1), LocalDate.of(2024, 2, 29), LocalDate.of(2026, 12, 31))
        dates.forEach { day ->
            assertEquals(com.example.a2desktop.ui.gridAnchor(day), gridAnchor(day), "first row for $day")
            assertEquals(com.example.a2desktop.ui.gridWeeks(day), gridWeeks(day), "rows for $day")
        }
        val a = gridAnchor(today)
        (0 until gridWeeks(today)).forEach { row ->
            assertEquals(com.example.a2desktop.ui.gridRowMonday(a, row), gridRowMonday(a, row))
            assertEquals(com.example.a2desktop.ui.monthShownAt(a, row), monthShownAt(a, row), "month shown with row $row on top")
            assertEquals(com.example.a2desktop.ui.firstOfMonthColumn(gridRowMonday(a, row)), firstOfMonthColumn(gridRowMonday(a, row)), "where a month begins in row $row")
        }
        var month = YearMonth.of(2021, 1)
        while (month.isBefore(YearMonth.of(2032, 1))) {
            assertEquals(com.example.a2desktop.ui.monthStartRow(a, month), monthStartRow(a, month), "the row $month rests on")
            month = month.plusMonths(1)
        }
    }
}
