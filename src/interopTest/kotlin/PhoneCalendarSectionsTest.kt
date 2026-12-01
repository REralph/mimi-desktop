package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2.care.DoseState
import com.example.a2.care.Slot
import com.example.a2.ui.calendar.CellWork
import com.example.a2.ui.calendar.DAY_CELL_SIDE_PADDING
import com.example.a2.ui.calendar.DayCellBody
import com.example.a2.vitality.CellPoints
import com.example.a2.ui.calendar.DayEmoji
import com.example.a2.ui.calendar.DoseView
import com.example.a2.ui.calendar.JournalChoreView
import com.example.a2.ui.calendar.JournalHabitView
import com.example.a2.ui.calendar.JournalSection
import com.example.a2.ui.calendar.LocalSectionRef
import com.example.a2.ui.calendar.SkinChoiceView
import com.example.a2.ui.calendar.SkinHalf
import com.example.a2.ui.calendar.SkinHalfView
import com.example.a2.ui.calendar.SupplementsSection
import com.example.a2.ui.calendar.TaskRowView
import com.example.a2.ui.calendar.TasksAndSkinRow
import com.example.a2.ui.calendar.TasksHalf
import com.example.a2.ui.theme.NEON_DIVIDER_HEIGHT_DP
import com.example.a2.ui.theme.NeonDivider
import com.example.a2.ui.theme.TODAY_WHITE_TUBE_DP
import com.example.a2.ui.theme.habitNeon
import com.example.a2.ui.theme.todayWhiteGlow
import com.example.a2.ui.theme.todayWhiteTube
import com.example.a2desktop.theme.A2Theme
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat

/**
 * The phone's Calendar page under the month, drawn at the phone's size (411 dp across, like a Galaxy S21): the day cells with their neon lines and emoji, and the stack of sections — Tasks beside Skin care, the Journal and
 * the Supplements drop-downs, a line of white neon between one and the next. The files are the phone's own (DayCellBody.kt, SectionsContent.kt, HabitNeon.kt), compiled here; the pictures are in build/test-shots.
 */
@OptIn(ExperimentalComposeUiApi::class)
class PhoneCalendarSectionsTest {
    private val green = Color(0xFF4CAF50)
    private val red = Color(0xFFF44336)
    private val purple = Color(0xFF9C27B0)
    private val amber = Color(0xFFFDD835)

    private class Rig(val scene: ImageComposeScene) {
        val bounds = mutableMapOf<String, Rect>()
        private var time = 0L
        fun frames(n: Int = 3): Bitmap {
            repeat(n) { time += 50_000_000; scene.render(time) }
            return Bitmap.makeFromImage(scene.render(time + 50_000_000))
        }
        fun at(id: String): Rect = assertNotNull(bounds[id], "number $id is on screen (have ${bounds.keys.sorted()})")
        /** A press and release at [at] (pixels). */
        fun tap(at: Offset) {
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time).close()
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            time += 16_000_000
            scene.render(time).close()
        }
        fun shot(name: String): Bitmap {
            val bitmap = frames(2)
            File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(org.jetbrains.skia.Image.makeFromBitmap(bitmap).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            return bitmap
        }
    }

    private fun rig(widthDp: Int, heightDp: Int, scale: Float = 2f, content: @Composable () -> Unit): Rig {
        lateinit var rig: Rig
        val scene = ImageComposeScene(width = (widthDp * scale).toInt(), height = (heightDp * scale).toInt(), density = Density(scale)) {
            A2Theme {
                CompositionLocalProvider(
                    LocalSectionRef provides { id -> Modifier.onGloballyPositioned { rig.bounds[id] = it.boundsInRoot() } },
                    androidx.compose.material3.LocalContentColor provides Color(0xFFF2F2F4),
                ) {
                    Box(Modifier.fillMaxSize().background(Color.Black)) { content() }
                }
            }
        }
        rig = Rig(scene)
        return rig
    }

    private fun Bitmap.rgb(x: Int, y: Int): Triple<Int, Int, Int> {
        val c = getColor(x.coerceIn(0, width - 1), y.coerceIn(0, height - 1))
        return Triple((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)
    }

    // ---- the day cells ----

    /** One cell as the month grid draws it (the frame and today's neon are the phone's own Android drawing and are not here): the neon lines at the edges and the words inside. */
    @Composable
    private fun Cell(day: Int, colors: List<Color>, work: CellWork? = null, emojis: List<DayEmoji> = emptyList(), isToday: Boolean = false, modifier: Modifier = Modifier) {
        Box(modifier.padding(1.5.dp).height(46.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF14151A)).habitNeon(colors, corner = 8.dp)) {
            DayCellBody(day = day, isToday = isToday, work = work, emojis = emojis)
        }
    }

    private fun cellsRow(): Rig = rig(411, 60) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(top = 6.dp)) {
            val w = Modifier.weight(1f)
            Cell(12, emptyList(), modifier = w.onGloballyPositioned { })
            Cell(13, listOf(green), modifier = w)
            Cell(14, listOf(red, green, purple), CellWork(start = "08:00", end = "16:30"), modifier = w)
            Cell(15, listOf(amber), emojis = listOf(DayEmoji("🧴", false), DayEmoji("💧", true)), modifier = w)
            Cell(16, listOf(red, purple), emojis = listOf(DayEmoji("🧴", false), DayEmoji("💧", false), DayEmoji("✂️", false)), modifier = w)
            Cell(17, listOf(green, amber), CellWork(off = true), modifier = w)
            Cell(18, listOf(red, green, purple), CellWork(start = "09:00", end = "17:30"), emojis = listOf(DayEmoji("🧴", false), DayEmoji("💧", true)), modifier = w)
        }
    }

    @Test fun aDayWithOneHabitHasTwoLinesOfItsColourDownItsEdgesAndNothingElseDoes() {
        val r = cellsRow()
        try {
            val pic = r.shot("phone_day_cells")
            // Cell 13 (the second): 411 dp over 7 columns of 8 dp padding each side... measure by scanning: the green must be near the left and right edges of that cell, not in the middle.
            val cell = 2f * (8f + 1.5f + 395f / 7f * 1) // left edge of the second cell, px (scale 2)
            val width = 2f * (395f / 7f - 3f)
            val y = (6f + 1.5f + 23f).times(2f).toInt()
            fun greenness(x: Float): Int = pic.rgb(x.toInt(), y).let { (rr, g, b) -> g - maxOf(rr, b) }
            val leftLine = (0..14).maxOf { greenness(cell + it) }
            val rightLine = (0..14).maxOf { greenness(cell + width - 1 - it) }
            val middle = greenness(cell + width / 2f)
            assertTrue(leftLine > 20, "a green line near the left edge ($leftLine)")
            assertTrue(rightLine > 20, "a green line near the right edge ($rightLine)")
            assertTrue(middle < 6, "none in the middle ($middle)")
            // The first cell has no habit: nothing coloured anywhere along its edges.
            val plain = (0..14).maxOf { pic.rgb((2f * (8f + 1.5f) + it).toInt(), y).let { (rr, g, b) -> maxOf(rr, g, b) - minOf(rr, g, b) } }
            assertTrue(plain < 12, "no coloured line on a day with no habit ($plain)")
        } finally {
            r.scene.close()
        }
    }

    // ---- the day's points in its cell (2026-11-30) ----

    private val cellScale = 4f

    /** One day's cell as the month grid draws its inside, drawn big (scale 4) in a box 53 dp wide — a cell on a 411 dp phone is about that — with the cell and the points label found by their bounds. */
    private fun pointsCell(points: CellPoints?, work: CellWork? = null, emojis: List<DayEmoji> = emptyList()): Rig {
        lateinit var r: Rig
        r = rig(75, 70, scale = cellScale) {
            Box(Modifier.padding(10.dp).width(53.dp).height(46.dp).onGloballyPositioned { r.bounds["cell"] = it.boundsInRoot() }.clip(RoundedCornerShape(8.dp)).background(Color(0xFF14151A))) {
                DayCellBody(day = 21, isToday = false, work = work, emojis = emojis, points = points, pointsModifier = Modifier.onGloballyPositioned { r.bounds["points"] = it.boundsInRoot() })
            }
        }
        r.frames(3)
        return r
    }

    private fun dp(value: Float) = value * cellScale

    private fun Bitmap.count(x0: Float, y0: Float, x1: Float, y1: Float, test: (r: Int, g: Int, b: Int) -> Boolean): Int {
        var n = 0
        for (x in x0.toInt().coerceAtLeast(0) until x1.toInt().coerceAtMost(width)) for (y in y0.toInt().coerceAtLeast(0) until y1.toInt().coerceAtMost(height)) {
            val c = getColor(x, y)
            if (test((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)) n++
        }
        return n
    }

    private fun Bitmap.differing(x0: Float, y0: Float, x1: Float, y1: Float, other: Bitmap): Int {
        var n = 0
        for (x in x0.toInt().coerceAtLeast(0) until x1.toInt().coerceAtMost(width)) for (y in y0.toInt().coerceAtLeast(0) until y1.toInt().coerceAtMost(height)) if (getColor(x, y) != other.getColor(x, y)) n++
        return n
    }

    private fun isGreen(r: Int, g: Int, b: Int) = g > 170 && r < 150 && b < 150
    private fun isRed(r: Int, g: Int, b: Int) = r > 200 && g < 130 && b < 140

    /** An emoji's ink (not the label's green or red, not the text's grey): the blue of the drop and the white of the bottle. */
    private fun isEmojiInk(r: Int, g: Int, b: Int) = (b > g + 12 && b > r + 12 && b > 90) || minOf(r, g, b) > 150

    /** The first and last rows (px) with emoji ink in the right-hand strip of the cell (where the emoji go), or null when there is none. */
    private fun Bitmap.emojiRows(cell: Rect): Pair<Int, Int>? {
        val rows = (cell.top.toInt() until cell.bottom.toInt()).filter { y -> count(cell.right - dp(22f), y.toFloat(), cell.right - dp(4f), y + 1f, ::isEmojiInk) > 0 }
        return if (rows.isEmpty()) null else rows.first() to rows.last()
    }

    private val shift = CellWork(start = "08:00", end = "16:30")
    private val twoEmoji = listOf(DayEmoji("🧴", true), DayEmoji("💧", true))

    @Test fun theDaysPointsAreAtTheTopRightOfItsCellThePlusInGreenAndTheMinusInRedUnderIt() {
        val r = pointsCell(CellPoints(85, 15), shift, twoEmoji)
        try {
            val pic = r.shot("phone_cell_points")
            val cell = r.at("cell")
            val label = r.at("points")
            assertTrue(kotlin.math.abs((cell.right - label.right) - dp(6.5f)) <= dp(1.5f), "the same 6.5 dp in from the right edge as the emoji: ${(cell.right - label.right) / cellScale} dp")
            assertTrue(kotlin.math.abs((label.top - cell.top) - dp(3f)) <= dp(1.5f), "3 dp down from the top: ${(label.top - cell.top) / cellScale} dp")
            assertTrue(label.height in dp(16f)..dp(20f), "two lines of 9 dp: ${label.height / cellScale} dp")
            val mid = (label.top + label.bottom) / 2f
            assertTrue(pic.count(label.left, label.top, label.right, mid, ::isGreen) > 20, "green in the first line")
            assertEquals(0, pic.count(label.left, label.top, label.right, mid - dp(0.5f), ::isRed), "and no red there")
            assertTrue(pic.count(label.left, mid, label.right, label.bottom, ::isRed) > 10, "red in the second line")
            assertEquals(0, pic.count(label.left, mid + dp(0.5f), label.right, label.bottom, ::isGreen), "and no green there")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aDayThatBankedAllHundredHasOnlyItsPlusLine() {
        val r = pointsCell(CellPoints(100, 0), shift) // (no emoji: some of them have a little red in them)
        try {
            val pic = r.frames(2)
            val label = r.at("points")
            assertTrue(label.height <= dp(11f), "one line: ${label.height / cellScale} dp")
            assertTrue(pic.count(label.left, label.top, label.right, label.bottom, ::isGreen) > 20, "the green plus")
            assertEquals(0, pic.count(0f, 0f, pic.width.toFloat(), pic.height.toFloat(), ::isRed), "and nothing red anywhere in the cell")
            // The two-line one is taller by the minus line.
            val short = pointsCell(CellPoints(85, 15), shift)
            try { assertTrue(short.at("points").height > label.height + dp(6f), "the minus line is the extra height") } finally { short.scene.close() }
        } finally {
            r.scene.close()
        }
    }

    @Test fun theEmojiMoveDownUnderThePointsAndStillFitInTheCell() {
        val without = pointsCell(null, shift, twoEmoji)
        val both = pointsCell(CellPoints(85, 15), shift, twoEmoji)
        val plusOnly = pointsCell(CellPoints(100, 0), shift, twoEmoji)
        try {
            val a = without.frames(2).let { without.at("cell") to it }
            val b = both.frames(2).let { both.at("cell") to it }
            val c = plusOnly.frames(2).let { plusOnly.at("cell") to it }
            val none = assertNotNull(a.second.emojiRows(a.first), "the emoji are drawn")
            val withBoth = assertNotNull(b.second.emojiRows(b.first), "and still are with the points")
            val withPlus = assertNotNull(c.second.emojiRows(c.first), "and with only the plus")
            assertTrue((none.first - a.first.top) in dp(2f)..dp(8f), "with no points they start where they always did, near the top: ${(none.first - a.first.top) / cellScale} dp")
            val labelBoth = both.at("points")
            val labelPlus = plusOnly.at("points")
            assertTrue(withBoth.first >= labelBoth.bottom - dp(1f), "under the two lines: they start at ${withBoth.first} px, the points end at ${labelBoth.bottom}")
            assertTrue(withPlus.first >= labelPlus.bottom - dp(1f), "under the one line: they start at ${withPlus.first} px, the points end at ${labelPlus.bottom}")
            assertTrue(withBoth.first - none.first in (labelBoth.height - dp(2f)).toInt()..(labelBoth.height + dp(2f)).toInt(), "moved down by the label's height: ${(withBoth.first - none.first) / cellScale} dp against ${labelBoth.height / cellScale}")
            assertTrue(withBoth.second <= b.first.bottom - dp(1f), "the last emoji is all inside the cell, not cut off at its edge: ends at ${withBoth.second}, the cell at ${b.first.bottom}")
        } finally {
            without.scene.close()
            both.scene.close()
            plusOnly.scene.close()
        }
    }

    @Test fun thePointsNeverTouchTheDayNumberOrTheShiftTimesOnTheLeft() {
        val without = pointsCell(null, shift, twoEmoji)
        try {
            val base = without.frames(2)
            val cell = without.at("cell")
            // The worst cases for width: "+100" (four characters) and "−100" (the same under it); and the usual one.
            listOf(CellPoints(100, 0), CellPoints(0, 100), CellPoints(85, 15), CellPoints(9, 91)).forEach { points ->
                val with = pointsCell(points, shift, twoEmoji)
                try {
                    val pic = with.frames(2)
                    val label = with.at("points")
                    assertEquals(0, base.differing(cell.left, cell.top, cell.left + dp(26f), cell.bottom, pic), "the number and the start of the times are exactly as before for $points")
                    assertEquals(0, base.differing(cell.left, label.bottom + dp(0.5f), cell.left + dp(33f), cell.bottom, pic), "so are the times under the points for $points")
                    assertTrue(label.left >= cell.left + dp(26f), "the label starts clear of the number: ${(label.left - cell.left) / cellScale} dp for $points")
                } finally {
                    with.scene.close()
                }
            }
        } finally {
            without.scene.close()
        }
    }

    @Test fun aDayWithNoPointsHasNoLabelAndNothingIsGreenOrRedInIt() {
        val r = pointsCell(null, shift)
        try {
            val pic = r.frames(2)
            assertTrue(r.bounds["points"] == null, "no label is drawn")
            assertEquals(0, pic.count(0f, 0f, pic.width.toFloat(), pic.height.toFloat(), ::isGreen) + pic.count(0f, 0f, pic.width.toFloat(), pic.height.toFloat(), ::isRed))
        } finally {
            r.scene.close()
        }
    }

    // ---- today's white frame ----

    /** Today's cell as the month grid draws it when the day has a habit colour (the same chain of drawing as CalendarDayCell: the glow before the clip, the habit lines, then the thin white line over the content). */
    @Composable
    private fun TodayWhiteCell(colors: List<Color>, white: Boolean = true) {
        Box(
            Modifier.padding(10.dp).padding(1.5.dp).width(53.dp).height(46.dp)
                .todayWhiteGlow(8.dp, enabled = white)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF14151A))
                .habitNeon(colors, corner = 8.dp, inset = 2.dp)
                .todayWhiteTube(8.dp, enabled = white),
        ) {
            DayCellBody(day = 27, isToday = true, work = CellWork(start = "08:00", end = "16:30"), emojis = listOf(DayEmoji("🧴", false)))
        }
    }

    @Test fun todaysWhiteFrameIsAThinLineOnTheVeryEdgeOfTheBorderWithTheHabitLinesInsideIt() {
        val scale = 4f
        val r = rig(75, 70, scale = scale) { TodayWhiteCell(listOf(amber, red)) }
        try {
            val pic = r.shot("phone_today_white_frame")
            val left = ((10f + 1.5f) * scale).toInt() // the cell's left edge, px
            val y = ((10f + 1.5f + 30f) * scale).toInt() // low in the cell, below the shift times: nothing but the lines is there
            fun min(c: Triple<Int, Int, Int>) = minOf(c.first, c.second, c.third)
            // The line: white, right on the edge, and thin — about 1.8 dp (7 px here), not the 4.5 dp frame it was.
            // (Since 2026-11-28 the line is about a third less bright: white at 62% over the dark cell, every channel above 120.)
            val white = (0..40).count { dx -> min(pic.rgb(left + dx, y)) >= 120 }
            val expected = TODAY_WHITE_TUBE_DP * scale
            assertTrue(white >= expected * 0.6f && white <= expected * 1.4f + 1, "about ${TODAY_WHITE_TUBE_DP} dp of white along the edge: $white px (${expected} expected)")
            assertTrue(min(pic.rgb(left + 1, y)) >= 120, "and it is the very edge of the cell: ${pic.rgb(left + 1, y)}")
            assertTrue(maxOf(pic.rgb(left + 1, y).first, pic.rgb(left + 1, y).second, pic.rgb(left + 1, y).third) < 215, "and not as bright as it was: ${pic.rgb(left + 1, y)}")
            assertTrue(min(pic.rgb(left + (3.2f * scale).toInt(), y)) < 110, "3 dp in it is no longer white: ${pic.rgb(left + (3.2f * scale).toInt(), y)}")
            // A soft glow beyond the edge: brighter than the black behind, much dimmer than the line.
            val outside = pic.rgb(left - (1.5f * scale).toInt(), y)
            assertTrue(min(outside) in 8..110, "a soft white glow just outside the edge: $outside")
            val far = pic.rgb(left - (9f * scale).toInt(), y)
            assertTrue(maxOf(far.first, far.second, far.third) < 12, "and none far away: $far")
            // The habit line is inside the frame, clear of the white (amber on top, red lower down: the first colour's share).
            val line = (2..14).map { dx -> pic.rgb(left + (dx * scale / 1.5f).toInt(), (10f + 1.5f + 14f).times(scale).toInt()) }.maxByOrNull { it.first - it.third }!!
            assertTrue(line.first - line.third > 50, "the habit's line is still there, in its colour: $line")
        } finally {
            r.scene.close()
        }
    }

    @Test fun withoutAHabitColourThereIsNoWhiteFrameAndNoLines() {
        val scale = 4f
        val r = rig(75, 70, scale = scale) { TodayWhiteCell(emptyList(), white = false) }
        try {
            val pic = r.shot("phone_today_no_white_frame")
            val left = ((10f + 1.5f) * scale).toInt()
            val y = ((10f + 1.5f + 30f) * scale).toInt()
            assertTrue((0..40).none { dx -> pic.rgb(left + dx, y).let { minOf(it.first, it.second, it.third) } >= 120 }, "no white line when the day has no habit colour (the red frame is the phone's own Android drawing)")
        } finally {
            r.scene.close()
        }
    }

    // ---- the stack of sections ----

    private val taskRows = listOf(
        TaskRowView("task-1", "🛏️", "Change Bed Cover", null, "in 2 days", false, 0.6f),
        TaskRowView("task-2", "💧", "10% Water Change", null, "4 days overdue", true, 1f),
        TaskRowView("event-3", "✂️", "Haircut", "10:00–11:00", "Tomorrow", false, 1f),
    )

    private fun skinView(rest: Boolean = false, done: Boolean = false, tickable: Boolean = true) = SkinHalfView(
        dayLabel = "Today", isToday = true, letter = if (rest) "R" else "NC", label = if (rest) "Rest night" else "Vit C + Niacinamide", color = Color(0xFFA3C77B),
        rest = rest, skipped = false, done = done, tickable = tickable && !rest,
        choices = listOf(SkinChoiceView("CALM", "N", "Niacinamide", Color(0xFF63C7C1), false), SkinChoiceView("BOTH", "NC", "Vit C + Niacinamide", Color(0xFFA3C77B), true)),
        picked = false,
    )

    private val habitViews = listOf(
        JournalHabitView(2, "☁️", Color(0xFF81D4FA), on = false, points = null),
        JournalHabitView(3, "🛑", red, on = true, points = -23),
        JournalHabitView(4, "🍃", green, on = true, points = -30),
        JournalHabitView(5, "🍄", purple, on = false, points = -15),
        JournalHabitView(6, "🏋️", amber, on = false, points = 15),
        JournalHabitView(7, "🥃", Color(0xFFFB8C00), on = false, points = -15),
    )
    private val choreViews = listOf(
        JournalChoreView("task-1", "🛏️", "Change Bed Cover", done = false, points = 9, label = "in 2 days"),
        JournalChoreView("task-2", "💧", "10% Water Change", done = true, points = null, label = "4 days overdue"),
        JournalChoreView("event-3", "✂️", "Haircut", done = false, points = 6, label = "Tomorrow"),
    )
    private val doseViews = listOf(
        DoseView("VITAMIN_D3", "Vitamin D3", Slot.MORNING, DoseState.TAKEN, 5),
        DoseView("VITAMIN_K2", "Vitamin K2", Slot.MORNING, DoseState.TAKEN, 3),
        DoseView("CREATINE", "Creatine", Slot.MORNING, DoseState.PLANNED, 3),
        DoseView("BEEF", "Beef organs", Slot.MIDDAY, DoseState.PLANNED, 3),
        DoseView("ZINC", "Zinc", Slot.MIDDAY, DoseState.PLANNED, 4),
        DoseView("MAGNESIUM", "Magnesium + B6", Slot.EVENING, DoseState.PLANNED, 3),
        DoseView("THEANINE", "L-Theanine + Lemon Balm", Slot.EVENING, DoseState.PLANNED, 2),
        DoseView("AMINO", "Amino acids", Slot.TRAINING, DoseState.NOT_TAKEN, 2),
    )

    @Composable
    private fun Stack(journalOpen: Boolean, supplementsOpen: Boolean, skin: SkinHalfView = skinView()) {
        Column(Modifier.fillMaxWidth()) {
            NeonDivider()
            // Since 2026-12-01 the To do box is the whole width and the Skin care is under it (each with its own padding, as the Calendar page gives them).
            Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
                TasksHalf(taskRows, doneNote = null, expanded = true, onToggleExpanded = {}, onAdd = {}, onRowClick = {}, onTick = {}, onEdit = {}, chores = choreViews, onChore = {}, onAddEvent = {})
            }
            NeonDivider()
            Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) { SkinHalf(skin, {}, {}, {}, {}, {}, {}) }
            NeonDivider()
            JournalSection(journalOpen, {}, "TODAY", true, habitViews, {})
            NeonDivider()
            SupplementsSection(supplementsOpen, {}, "TODAY", true, doseViews, tickable = true, onDose = {}, onSettings = {})
            NeonDivider()
        }
    }

    @Test fun theSectionsAreOneStackWithALineOfNeonBetweenThemAndNoGaps() {
        val r = rig(411, 560) { Stack(journalOpen = false, supplementsOpen = false) }
        try {
            r.shot("phone_sections_closed")
            // Closed, the Journal and the Supplements are each one thin row.
            val journal = r.at("0.35.1")
            val supplements = r.at("0.24.8")
            assertTrue(journal.height / 2f in 28f..44f, "the Journal's closed row is thin: ${journal.height / 2f} dp")
            assertTrue(supplements.height / 2f in 28f..44f, "and so is the Supplements': ${supplements.height / 2f} dp")
            // They sit one under the other with just the line of neon between: the gap from one's bottom to the next's top is the divider and the section's own small padding.
            val gap = (supplements.top - journal.bottom) / 2f
            assertTrue(gap in NEON_DIVIDER_HEIGHT_DP.toFloat()..(NEON_DIVIDER_HEIGHT_DP + 12f), "only the neon line between them: $gap dp")
            // The To do box is the whole width and the Skin care sits under it, not beside it.
            val todo = r.at("0.3.1")
            val product = r.at("0.23.1")
            assertTrue(product.top > todo.bottom, "the Skin care is under the To do box")
            assertTrue(r.at("0.14.7").width > 150f, "and the recurring row at the bottom of the To do box has the width of the page to run along: ${r.at("0.14.7").width}")
            assertNotNull(r.bounds["0.14.6"], "the pencil is at the right of the To do heading")
            assertNotNull(r.bounds["0.14.8"], "and the + for an event is at the bottom")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theJournalOpensToTheHabitsWithTheirPointsAndHasNoCopyOfTheRepeatingThings() {
        val r = rig(411, 640) { Stack(journalOpen = true, supplementsOpen = false) }
        try {
            r.shot("phone_sections_journal_open")
            assertNotNull(r.bounds["0.35.2"], "the habits")
            assertTrue(r.bounds["0.35.3"] == null, "the repeating things are in the To do box, not copied here")
            assertTrue(r.at("0.35.2").top > r.at("0.35.1").bottom - 2f, "under the Journal's title row")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theSupplementsOpenToTheTabletsCloseTogetherByTimeOfDay() {
        val r = rig(411, 620) { Stack(journalOpen = false, supplementsOpen = true) }
        try {
            r.shot("phone_sections_supplements_open")
            val list = r.at("0.24.12")
            // Eight tablets by four times of the day, side by side and wrapping: about 165 dp (the old full-size card, a line to each, was well over 220).
            assertTrue(list.height / 2f < 185f, "the open list is compact: ${list.height / 2f} dp")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theSupplementsRowHasAPlusForAddingYourOwnJustBeforeTheGearAndPressingItAsks() {
        var adds = 0
        val r = rig(411, 100) { SupplementsSection(false, {}, "TODAY", true, doseViews, tickable = true, onDose = {}, onSettings = {}, onAdd = { adds++ }) }
        try {
            r.shot("phone_supplements_plus")
            val plus = r.at("0.24.13")
            val gear = r.at("0.24.11")
            assertTrue(plus.right <= gear.left + 1f, "the + is just before the gear: $plus $gear")
            assertTrue(plus.left > r.at("0.24.8").left, "and after the title row's start")
            assertEquals(0, adds)
            r.tap(plus.center)
            assertEquals(1, adds, "pressing it asks to add a supplement")
        } finally {
            r.scene.close()
        }
    }

    @Test fun withoutAnAddActionTheSupplementsRowHasNoPlus() {
        val r = rig(411, 100) { SupplementsSection(false, {}, "TODAY", true, doseViews, tickable = true, onDose = {}, onSettings = {}) }
        try {
            r.frames()
            assertNotNull(r.bounds["0.24.11"], "the gear is there")
            assertTrue(r.bounds["0.24.13"] == null, "the + is not")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aRestNightIsAQuietLineWithNoTick() {
        val r = rig(411, 200) { Stack(journalOpen = false, supplementsOpen = false, skin = skinView(rest = true)) }
        try {
            r.shot("phone_skin_rest")
            assertTrue(r.bounds["0.23.2"] == null, "no tick on a rest night")
            assertNotNull(r.bounds["0.23.1"], "the evening is still there to hold and change")
        } finally {
            r.scene.close()
        }
    }
}
