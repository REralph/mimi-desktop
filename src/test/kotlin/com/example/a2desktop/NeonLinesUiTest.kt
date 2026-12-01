package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.sampleSnapshot
import com.example.a2desktop.link.LinkAddress
import com.example.a2desktop.link.LinkController
import com.example.a2desktop.link.LinkResult
import com.example.a2desktop.link.LinkStorage
import com.example.a2desktop.link.SnapshotSource
import com.example.a2desktop.link.StoredPairing
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.A2App
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.HABIT_NEON_BRIGHTNESS
import com.example.a2desktop.ui.HABIT_CORE_DP
import com.example.a2desktop.ui.HABIT_CORE_WHITENESS
import com.example.a2desktop.ui.HABIT_NEON_MAX
import com.example.a2desktop.ui.habitCoreStops
import com.example.a2desktop.ui.Page
import com.example.a2desktop.ui.NEON_TODAY_WHITE_GLOW_BRIGHTNESS
import com.example.a2desktop.ui.NEON_TODAY_WHITE_TUBE_BRIGHTNESS
import com.example.a2desktop.ui.PULSE_EVERY_MAX_MILLIS
import com.example.a2desktop.ui.PULSE_EVERY_MIN_MILLIS
import com.example.a2desktop.ui.PULSE_GROW_MILLIS
import com.example.a2desktop.ui.PULSE_HOLD_MILLIS
import com.example.a2desktop.ui.PULSE_NEIGHBOUR_SHRINK_X
import com.example.a2desktop.ui.PULSE_SETTLE_MILLIS
import com.example.a2desktop.ui.PULSE_SHAKE_STEP_MILLIS
import com.example.a2desktop.ui.PULSE_SHAKE_STEPS
import com.example.a2desktop.ui.PULSE_TODAY_GROW_X
import com.example.a2desktop.ui.PULSE_TODAY_GROW_Y
import com.example.a2desktop.ui.PulseRole
import com.example.a2desktop.ui.TODAY_REST_GROW_X
import com.example.a2desktop.ui.TODAY_REST_GROW_Y
import com.example.a2desktop.ui.TodayPulse
import com.example.a2desktop.ui.habitLineStops
import com.example.a2desktop.ui.mondayOf
import com.example.a2desktop.ui.nextPulseWaitMillis
import com.example.a2desktop.ui.pulseRole
import com.example.a2desktop.ui.todayPulse
import java.nio.file.Files
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.skia.Bitmap

/**
 * The Calendar's day cells (2026-11-27): a day's habits are two thin neon lines INSIDE the cell, one near each side, in the habit's colour — shared out equally between the colours when there are several —
 * instead of a ring round the border; today's cell is framed in thick WHITE neon when it has habits (red when it has none), and every ten to fifteen seconds it grows a little, the cells beside it give way and
 * it shakes. Drawn for real in a headless window; the days' colours are looked for by hue (a neon line is the habit's colour at about half strength over the dark cell).
 */
@OptIn(ExperimentalComposeUiApi::class)
class NeonLinesUiTest {
    private val today = LocalDate.of(2026, 10, 15)
    private val json = Json { encodeDefaults = true }

    // The sample habits that are shown on the calendar, by id: a blue one, a yellow one, an orange one and a red one (see data/SampleData.kt).
    private val streak = 1L
    private val gym = 2L
    private val lateNight = 6L

    private class Phone(val today: LocalDate, val json: Json) : SnapshotSource {
        override fun fetch(address: LinkAddress, pairingKey: String): LinkResult {
            val snapshot = sampleSnapshot(today).copy(deviceName = "Test Phone")
            return LinkResult.Ok(snapshot, json.encodeToString(snapshot))
        }
    }

    private class Rig(val store: DesktopStore, val scene: ImageComposeScene, val dev: DevMode) {
        var time = 0L
    }

    private fun rig(): Rig {
        val store = DesktopStore(today)
        val dir = Files.createTempDirectory("a2-neon-lines").toFile()
        val storage = LinkStorage(dir).also { it.savePairing(StoredPairing("192.168.1.23:47321", "ABCDEFGHJKLMNPQRSTUV")) }
        val link = LinkController(store, storage, Phone(today, json), CoroutineScope(Job()), Dispatchers.Unconfined)
        val dev = DevMode()
        val scene = ImageComposeScene(width = 1360, height = 860, density = Density(1f)) { A2Theme { A2App(store, link, Page.CALENDAR, dev = dev) } }
        return Rig(store, scene, dev).also { it.frames(6) }
    }

    private fun Rig.frames(count: Int) = repeat(count) { time += 50_000_000; scene.render(time).close() }

    /** The phone has no habits at all (so no day has any colour in it — not even the streak habit that shows by itself on a day with nothing else). */
    private fun Rig.withoutHabits() {
        store.applySnapshot(sampleSnapshot(today).copy(deviceName = "Test Phone", habits = emptyList(), habitLogs = emptyList()))
        frames(4)
    }

    /** What is on screen now. */
    private fun Rig.bitmap(): Bitmap {
        frames(3)
        time += 50_000_000
        return scene.render(time).let { Bitmap.makeFromImage(it).also { _ -> it.close() } }
    }

    /** Where the month grid's weeks are (Reference mode is only on for a moment, so its labels never tint a picture). */
    private fun Rig.gridBounds(): Rect {
        dev.enabled = true
        frames(4)
        val bounds = assertNotNull(dev.groups["1.2.1"]?.bounds, "the month grid's weeks (PC1.2.1)")
        dev.toggle()
        frames(3)
        return bounds
    }

    /** The cell of [date] while the grid rests on October 2026 (six rows, 6 dp apart). */
    private fun Rig.cell(date: LocalDate): Rect {
        val grid = gridBounds()
        val rowHeight = (grid.height - 5 * 6f) / 6f
        val cellWidth = (grid.width - 6 * 6f) / 7f
        val row = ChronoUnit.WEEKS.between(mondayOf(LocalDate.of(2026, 10, 1)), mondayOf(date)).toInt()
        val left = grid.left + (date.dayOfWeek.value - 1) * (cellWidth + 6f)
        val top = grid.top + row * (rowHeight + 6f)
        return Rect(left, top, left + cellWidth, top + rowHeight)
    }

    /** The colours of the habits on [date] as the grid shows them (the same list it draws its lines from). */
    private fun DesktopStore.colorsOn(date: LocalDate): List<Int> =
        habits.filter { it.linkedToCalendar && it.id in habitsOn(date) }.map { it.colorArgb }

    private fun Int.ch(shift: Int) = (this shr shift) and 0xFF

    /**
     * How many pixels of [area] look like [color] shown at some strength over [background]: not the colour itself (the lines are at about half strength) but the same hue — the pixel's difference from the background
     * points the same way as the colour's does (cosine over 0.97) and is big enough to be there at all.
     */
    private fun Bitmap.tinted(area: Rect, color: Int, background: Int, brightest: IntArray? = null): Int {
        val tr = (color.ch(16) - background.ch(16)).toDouble()
        val tg = (color.ch(8) - background.ch(8)).toDouble()
        val tb = (color.ch(0) - background.ch(0)).toDouble()
        val tn = sqrt(tr * tr + tg * tg + tb * tb)
        var count = 0
        for (y in area.top.toInt().coerceAtLeast(0) until area.bottom.toInt().coerceAtMost(height)) {
            for (x in area.left.toInt().coerceAtLeast(0) until area.right.toInt().coerceAtMost(width)) {
                val c = getColor(x, y)
                val dr = (c.ch(16) - background.ch(16)).toDouble(); val dg = (c.ch(8) - background.ch(8)).toDouble(); val db = (c.ch(0) - background.ch(0)).toDouble()
                val dn = sqrt(dr * dr + dg * dg + db * db)
                if (dn < 30 || (dr * tr + dg * tg + db * tb) / (dn * tn) < 0.97) continue
                count++
                if (brightest != null) brightest[0] = maxOf(brightest[0], c.ch(16), c.ch(8), c.ch(0))
            }
        }
        return count
    }

    /** The colour of the empty bottom middle of [cell] (clear of the habit dots on the left and the chips on the right), the dark of the cell itself. */
    private fun Bitmap.backgroundOf(cell: Rect): Int = getColor((cell.center.x + 8f).toInt(), (cell.bottom - 10f).toInt())

    // The strips the two lines are in: from the cell's edge to 7 dp in (where the cell's own writing begins), clear of the rounded corners and of the habit dots at the bottom left.
    private fun leftBand(cell: Rect) = Rect(cell.left + 1f, cell.top + 14f, cell.left + 7f, cell.bottom - 20f)
    private fun rightBand(cell: Rect) = Rect(cell.right - 7f, cell.top + 14f, cell.right - 1f, cell.bottom - 20f)

    // ---- the lines ----

    @Test fun aDayWithOneHabitWearsTwoNeonLinesInsideItsCellInThatHabitsColourAndNothingRoundItsEdge() {
        val r = rig()
        try {
            val day = LocalDate.of(2026, 10, 6)
            r.store.applyHabitDay(day, setOf(gym))
            val expected = r.store.colorsOn(day)
            assertEquals(1, expected.size, "one habit on that day: ${r.store.habitsOn(day)}")
            val cell = r.cell(day)
            val picture = r.bitmap()
            val bg = picture.backgroundOf(cell)
            val brightest = intArrayOf(0)
            val left = picture.tinted(leftBand(cell), expected.single(), bg, brightest)
            val right = picture.tinted(rightBand(cell), expected.single(), bg, brightest)
            assertTrue(left > 40, "a line near the left edge in the habit's colour ($left pixels)")
            assertTrue(right > 40, "and one near the right edge ($right pixels)")
            assertTrue(abs(left - right) < maxOf(left, right) / 2, "the same on both sides ($left against $right)")
            // Nothing round the border any more: the top and bottom edges, between the two lines, are free of the colour (the old ring ran along them).
            val top = picture.tinted(Rect(cell.left + 16f, cell.top, cell.right - 16f, cell.top + 4f), expected.single(), bg)
            val bottom = picture.tinted(Rect(cell.left + 16f, cell.bottom - 4f, cell.right - 16f, cell.bottom), expected.single(), bg)
            assertTrue(top < 3 && bottom < 3, "no ring along the top ($top) or bottom ($bottom) edge")
            assertTrue(brightest[0] < 200, "and quiet: the brightest channel on the lines is ${brightest[0]} (the habit's own colour is not glaring)")
            assertTrue(HABIT_NEON_BRIGHTNESS < 0.5f + 1e-6f, "shown at half strength or less")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aDayWithNoHabitHasNoLines() {
        val r = rig()
        try {
            r.withoutHabits()
            val day = LocalDate.of(2026, 10, 7)
            assertEquals(emptyList(), r.store.colorsOn(day))
            val cell = r.cell(day)
            val picture = r.bitmap()
            val bg = picture.backgroundOf(cell)
            listOf(0xFF6EC6F5.toInt(), 0xFFF2C94C.toInt(), 0xFFF2994A.toInt(), 0xFFEB5757.toInt()).forEach { color ->
                assertTrue(picture.tinted(leftBand(cell), color, bg) < 5 && picture.tinted(rightBand(cell), color, bg) < 5, "no line in the sample habits' colours on a day without habits")
            }
        } finally {
            r.scene.close()
        }
    }

    /** The colour of the brightest pixel in the strip [band] on row [y] (the tube's core: where a neon line is, that is it). */
    private fun Bitmap.brightestIn(band: Rect, y: Int): Int {
        var best = 0; var bestSum = -1
        for (x in band.left.toInt().coerceAtLeast(0) until band.right.toInt().coerceAtMost(width)) {
            val c = getColor(x, y)
            val sum = c.ch(16) + c.ch(8) + c.ch(0)
            if (sum > bestSum) { bestSum = sum; best = c }
        }
        return best
    }

    /** How far [seen] is from the straight line between the colours [from] and [to] in RGB: a pixel part way between the faded line and its hot core (the core is thinner than a pixel, so the pixel is a mix) sits on it. */
    private fun distanceToSegment(seen: Int, from: Int, to: Int): Double {
        val v = doubleArrayOf((to.ch(16) - from.ch(16)).toDouble(), (to.ch(8) - from.ch(8)).toDouble(), (to.ch(0) - from.ch(0)).toDouble())
        val w = doubleArrayOf((seen.ch(16) - from.ch(16)).toDouble(), (seen.ch(8) - from.ch(8)).toDouble(), (seen.ch(0) - from.ch(0)).toDouble())
        val length = v[0] * v[0] + v[1] * v[1] + v[2] * v[2]
        val t = if (length == 0.0) 0.0 else ((w[0] * v[0] + w[1] * v[1] + w[2] * v[2]) / length).coerceIn(0.0, 1.0)
        return sqrt((w[0] - t * v[0]).let { it * it } + (w[1] - t * v[1]).let { it * it } + (w[2] - t * v[2]).let { it * it })
    }

    /**
     * Puts [ids] on [day] and checks that each of the habits' colours holds an equal share of both lines, top to bottom in the order they are listed: in the middle of each share the brightest pixel across the
     * line is that habit's colour — at half strength over the cell (the faded line), brightened toward white where the thin hot core is (2026-11-28): somewhere on the way between the two — and nearer to that
     * habit's than to the other habits'.
     */
    private fun assertLinesShared(day: LocalDate, ids: Set<Long>, expectedCount: Int) {
        val r = rig()
        try {
            r.store.applyHabitDay(day, ids)
            val colors = r.store.colorsOn(day)
            assertEquals(expectedCount, colors.size, "$expectedCount habits: ${r.store.habitsOn(day)}")
            val cell = r.cell(day)
            val picture = r.bitmap()
            val bg = picture.backgroundOf(cell)
            // The line runs from 0.9 of the corner radius (14 dp) down from the top to the same distance from the bottom; each colour holds an equal share of it.
            val top = cell.top + 12.6f
            val length = cell.height - 25.2f
            for (band in listOf(leftBand(cell), rightBand(cell))) {
                colors.forEachIndexed { i, color ->
                    val y = (top + length * (i + 0.5f) / colors.size).toInt()
                    val seen = picture.brightestIn(band, y)
                    fun half(shift: Int, of: Int) = (of.ch(shift) + bg.ch(shift)) / 2 // the faded line is the colour at half strength over the cell
                    fun faded(of: Int) = (0xFF shl 24) or (half(16, of) shl 16) or (half(8, of) shl 8) or half(0, of)
                    fun hot(of: Int) = habitCoreStops(listOf(Color(of))).first().second.toArgb()
                    fun distance(of: Int) = distanceToSegment(seen, faded(of), hot(of))
                    val nearest = colors.indices.minByOrNull { distance(colors[it]) }
                    assertEquals(i, nearest, "in share ${i + 1} of ${colors.size} the colour is habit ${i + 1}'s (seen red ${seen.ch(16)}, green ${seen.ch(8)}, blue ${seen.ch(0)})")
                    assertTrue(distance(colors[i]) < 45, "and on the way from its faded colour to its hot core (${distance(colors[i])})")
                }
            }
        } finally {
            r.scene.close()
        }
    }

    // gym is yellow, 3 (takeaway) orange, lateNight red: the warm ones, told apart by how much green is in each.
    @Test fun twoHabitsShareTheLinesInHalvesEachInItsOwnColour() = assertLinesShared(LocalDate.of(2026, 10, 8), setOf(gym, lateNight), 2)

    @Test fun threeHabitsShareTheLinesInThirdsEachInItsOwnColour() = assertLinesShared(LocalDate.of(2026, 10, 9), setOf(gym, 3L, lateNight), 3)

    @Test fun theColoursAreLaidOutInEqualSharesWithOnlyASmallBlendBetween() {
        val a = Color.Red; val b = Color.Green; val c = Color.Blue
        assertEquals(emptyList(), habitLineStops(emptyList()))
        assertEquals(listOf(0f to a, 1f to a), habitLineStops(listOf(a)), "one habit: a plain line")
        val two = habitLineStops(listOf(a, b))
        assertEquals(listOf(a, a, b, b), two.map { it.second })
        assertEquals(0f, two.first().first); assertEquals(1f, two.last().first)
        val three = habitLineStops(listOf(a, b, c))
        // Each colour's plateau (from its first stop to its last) is the same length, bar the two ends, which have no neighbour to blend with on one side.
        val plateau = three.chunked(2).map { (from, to) -> to.first - from.first }
        assertEquals(plateau[0] - 0.05f, plateau[1], 0.001f, "the middle one blends on both sides (a little shorter), the ends on one")
        assertEquals(plateau[0], plateau[2], 0.001f)
        assertTrue(three.map { it.first }.zipWithNext().all { (x, y) -> y >= x }, "in order down the line")
        assertEquals(HABIT_NEON_MAX, habitLineStops(List(HABIT_NEON_MAX + 4) { a }).size / 2, "a crowd of habits is cut down to the most that can be told apart")
    }

    // ---- the hot core down the middle of each line (2026-11-28) ----

    /** The sum of the three channels: a plain measure of how bright a pixel is. */
    private fun Int.glow() = ch(16) + ch(8) + ch(0)

    /** The habit's colour at half strength over the cell, as a sum of channels: how bright the faded line is. */
    private fun fadedGlow(habit: Int, bg: Int) = (habit.ch(16) + bg.ch(16)) / 2 + (habit.ch(8) + bg.ch(8)) / 2 + (habit.ch(0) + bg.ch(0)) / 2

    @Test fun eachLineHasAThinHotCoreDownItsMiddleBrighterThanTheFadedLineAroundIt() {
        val r = rig()
        try {
            val day = LocalDate.of(2026, 10, 6)
            r.store.applyHabitDay(day, setOf(gym))
            val habit = r.store.colorsOn(day).single()
            val cell = r.cell(day)
            val picture = r.bitmap()
            val tube = fadedGlow(habit, picture.backgroundOf(cell))
            // Look across the left line at several heights: the brightest pixel is far brighter than the faded line, and only a pixel or two are anywhere near it.
            for (fraction in listOf(0.25f, 0.5f, 0.75f)) {
                val y = (cell.top + cell.height * fraction).toInt()
                val across = (cell.left.toInt() until cell.left.toInt() + 7).map { x -> picture.getColor(x, y).glow() }
                val hottest = across.max()
                assertTrue(hottest > tube * 1.3, "at ${(fraction * 100).toInt()}% down the line has a hot middle: brightest $hottest against the faded line's $tube")
                // Only a pixel or two are anywhere near the hottest one (the hairline may fall across two pixels); the faded line and its haze round it are well below.
                val hotWidth = across.count { it >= hottest * 0.8 }
                assertTrue(hotWidth in 1..3, "and it is a hairline, $hotWidth px wide (a pixel or two) - the line round it is faded: $across")
            }
        } finally {
            r.scene.close()
        }
    }

    @Test fun theLineAroundTheCoreIsStillTheFadedColour() {
        val r = rig()
        try {
            val day = LocalDate.of(2026, 10, 6)
            r.store.applyHabitDay(day, setOf(gym))
            val habit = r.store.colorsOn(day).single()
            val cell = r.cell(day)
            val picture = r.bitmap()
            val ceiling = fadedGlow(habit, picture.backgroundOf(cell))
            val y = (cell.top + cell.height / 2f).toInt()
            val across = (cell.left.toInt() until cell.left.toInt() + 7).map { x -> picture.getColor(x, y).glow() }
            val core = across.indices.maxByOrNull { across[it] }!!
            val beside = across.filterIndexed { index, _ -> abs(index - core) >= 2 }.max()
            assertTrue(beside <= ceiling + 40, "two pixels from the core nothing is brighter than the faded line ($beside against $ceiling)")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theCoreIsAHairlineAndItsColoursAreTheHabitsBrightenedTowardWhite() {
        assertTrue(HABIT_CORE_DP in 0.4f..1.2f, "ever so thin: $HABIT_CORE_DP dp")
        assertTrue(HABIT_CORE_WHITENESS in 0.4f..0.8f, "well on the way to white: $HABIT_CORE_WHITENESS")
        val green = Color(0xFF3DDC84)
        val stops = habitCoreStops(listOf(green, Color.Red))
        assertEquals(habitLineStops(listOf(green, Color.Red)).map { it.first }, stops.map { it.first }, "laid along the line exactly as the line's own colours are")
        val core = stops.first().second
        assertTrue(core.red >= green.red && core.green >= green.green && core.blue >= green.blue, "brighter than the habit's colour in every channel")
        assertTrue(core.green >= core.red && core.green >= core.blue, "but still greenish")
        assertEquals(emptyList(), habitCoreStops(emptyList()))
    }

    @Test fun aDayWithNoHabitHasNoCoreEither() {
        val r = rig()
        try {
            r.withoutHabits()
            val day = LocalDate.of(2026, 10, 7)
            val cell = r.cell(day)
            val picture = r.bitmap()
            val bg = picture.backgroundOf(cell)
            val y = (cell.top + cell.height / 2f).toInt()
            val across = (cell.left.toInt() until cell.left.toInt() + 7).map { x -> picture.getColor(x, y).glow() }
            assertTrue(across.max() <= bg.glow() + 60, "nothing bright by the cell's left edge (${across.max()} against ${bg.glow()})")
        } finally {
            r.scene.close()
        }
    }

    /** For looking at: a picture of the month grid with one, two and three habits on its days, today with a habit (white frame) and the red-framed today of a day with none. */
    @Test fun aPictureOfTheGridWithTheLines() {
        val r = rig()
        try {
            r.store.applyHabitDay(LocalDate.of(2026, 10, 6), setOf(gym))
            r.store.applyHabitDay(LocalDate.of(2026, 10, 7), setOf(gym, lateNight))
            r.store.applyHabitDay(LocalDate.of(2026, 10, 8), setOf(gym, 3L, lateNight))
            r.store.applyHabitDay(LocalDate.of(2026, 10, 13), setOf(gym))
            r.store.applyHabitDay(today, setOf(gym))
            val grid = r.gridBounds()
            val picture = r.bitmap()
            java.io.File("build/test-shots").also { it.mkdirs() }.resolve("neon_lines_grid_today_white.png").writeBytes(
                org.jetbrains.skia.Image.makeFromBitmap(picture).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes,
            )
            r.store.applyHabitDay(today, emptySet())
            val without = r.bitmap()
            java.io.File("build/test-shots").resolve("neon_lines_grid_today_red.png").writeBytes(
                org.jetbrains.skia.Image.makeFromBitmap(without).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes,
            )
            assertTrue(grid.width > 300f)
        } finally {
            r.scene.close()
        }
    }

    // ---- today ----

    @Test fun todayWithAHabitHasAThinWhiteLineAroundItsEdgeWithTheHabitLinesInsideIt() {
        val r = rig()
        try {
            r.store.applyHabitDay(today, setOf(gym))
            val yellow = r.store.colorsOn(today).single()
            val cell = r.cell(today)
            val picture = r.bitmap()
            val y = cell.center.y.toInt()
            // The tube: white (every channel high) and THIN, right on the edge of the border — the red one is 3 dp and pink, the white one was 5.4 dp until 2026-11-28 (5 or 6 pixels in a row at this scale), now 1.8.
            // (Since 2026-11-28 the white is about a third less bright: white at 62% over the dark cell is a pale grey-white, every channel above 120 and close together.)
            fun pale(c: Int) = minOf(c.ch(16), c.ch(8), c.ch(0)) >= 120 && maxOf(c.ch(16), c.ch(8), c.ch(0)) - minOf(c.ch(16), c.ch(8), c.ch(0)) < 40
            val whitePixels = (0..9).count { dx -> pale(picture.getColor(cell.left.toInt() + dx, y)) }
            assertTrue(whitePixels in 1..3, "a thin white line along today's edge, not the thick frame it was ($whitePixels white pixels in a row)")
            val first = picture.getColor(cell.left.toInt(), y)
            assertTrue(pale(first), "and it is the very edge of the cell that is white, not a line further in (red ${first.ch(16)}, green ${first.ch(8)}, blue ${first.ch(0)})")
            assertTrue(maxOf(first.ch(16), first.ch(8), first.ch(0)) < 215, "and not as bright as it was (red ${first.ch(16)}, green ${first.ch(8)}, blue ${first.ch(0)})")
            val glow = picture.getColor(cell.left.toInt() - 4, y)
            assertTrue(maxOf(glow.ch(16), glow.ch(8), glow.ch(0)) - minOf(glow.ch(16), glow.ch(8), glow.ch(0)) < 45 && glow.ch(8) > 30, "a white glow spills into the gap beside it (red ${glow.ch(16)}, green ${glow.ch(8)}, blue ${glow.ch(0)})")
            // The habit's lines are still there, inside the frame and clear of it: low in the cell, below the work times, the brightest pixel across the line is the habit's colour at half strength over the
            // cell's own colour beside it.
            val row = (cell.top + 76f).toInt()
            val line = picture.brightestIn(Rect(cell.left + 4f, 0f, cell.left + 12f, 1f), row)
            val beside = picture.getColor((cell.left + 32f).toInt(), row)
            fun half(shift: Int) = (yellow.ch(shift) + beside.ch(shift)) / 2
            // The brightest pixel is somewhere between the faded line (the habit's colour at half strength) and the hot core down its middle (the colour brightened toward white, 2026-11-28).
            val faded = (0xFF shl 24) or (half(16) shl 16) or (half(8) shl 8) or half(0)
            val hot = habitCoreStops(listOf(Color(yellow))).first().second.toArgb()
            val distance = distanceToSegment(line, faded, hot)
            assertTrue(distance < 45, "the habit's line is inside the frame, in the habit's colour (off by $distance: red ${line.ch(16)}, green ${line.ch(8)}, blue ${line.ch(0)})")
            val frame = picture.getColor(cell.left.toInt(), row)
            assertTrue(minOf(frame.ch(16), frame.ch(8), frame.ch(0)) >= 120, "and the frame itself, outside it, is white (red ${frame.ch(16)}, green ${frame.ch(8)}, blue ${frame.ch(0)})")
        } finally {
            r.scene.close()
        }
    }

    @Test fun todayWithNoHabitKeepsItsRedFrame() {
        val r = rig()
        try {
            r.withoutHabits()
            assertEquals(emptyList(), r.store.colorsOn(today), "no habit today")
            val cell = r.cell(today)
            val picture = r.bitmap()
            val y = cell.center.y.toInt()
            val tube = (0..4).map { picture.getColor(cell.left.toInt() + it, y) }.maxByOrNull { it.ch(8) }!!
            assertTrue(tube.ch(16) - tube.ch(8) > 30, "still the pink-red tube (red ${tube.ch(16)}, green ${tube.ch(8)})")
            val glow = picture.getColor(cell.left.toInt() - 4, y)
            assertTrue(glow.ch(16) - glow.ch(8) in 40..80, "and the red glow (red ${glow.ch(16)}, green ${glow.ch(8)})")
        } finally {
            r.scene.close()
        }
    }

    @Test fun todayWithOnlyTheStreakHabitThatShowsByItselfIsWhiteToo() {
        // With nothing recorded today the phone's streak habit (the blue one in the sample) shows on the day by itself: that is a habit's colour in the cell, so today is white.
        val r = rig()
        try {
            r.store.applyHabitDay(today, emptySet())
            assertEquals(1, r.store.colorsOn(today).size, "the streak habit's colour")
            val cell = r.cell(today)
            val picture = r.bitmap()
            val c = picture.getColor(cell.left.toInt(), cell.center.y.toInt())
            assertTrue(minOf(c.ch(16), c.ch(8), c.ch(0)) >= 120, "white (red ${c.ch(16)}, green ${c.ch(8)}, blue ${c.ch(0)})")
        } finally {
            r.scene.close()
        }
    }

    // ---- the pulse ----

    @Test fun whichCellsTakePartInThePulse() {
        assertEquals(PulseRole.TODAY, pulseRole(3, 3))
        assertEquals(PulseRole.BEFORE, pulseRole(2, 3))
        assertEquals(PulseRole.AFTER, pulseRole(4, 3))
        assertEquals(PulseRole.NONE, pulseRole(0, 3))
        assertEquals(PulseRole.NONE, pulseRole(6, 3))
        assertEquals(PulseRole.NONE, pulseRole(3, null), "today is not in this week")
        assertEquals(listOf(PulseRole.TODAY, PulseRole.AFTER, PulseRole.NONE), (0..2).map { pulseRole(it, 0) }, "on a Monday there is only a cell after")
        assertEquals(listOf(PulseRole.NONE, PulseRole.BEFORE, PulseRole.TODAY), (4..6).map { pulseRole(it, 6) }, "on a Sunday only a cell before")
    }

    @Test fun thePulseComesEveryTenToFifteenSecondsAndNeverTheSameGapTwice() {
        val random = Random(5)
        val gaps = List(60) { nextPulseWaitMillis(random) }
        assertTrue(gaps.all { it in PULSE_EVERY_MIN_MILLIS..PULSE_EVERY_MAX_MILLIS }, "between 10 and 15 seconds: ${gaps.min()}..${gaps.max()}")
        assertEquals(10_000L, PULSE_EVERY_MIN_MILLIS)
        assertEquals(15_000L, PULSE_EVERY_MAX_MILLIS)
        assertTrue(gaps.toSet().size > 40, "a different wait each time")
        assertTrue(gaps.min() < 11_500 && gaps.max() > 13_500, "using the whole range")
    }

    @Test fun thePulseIsSlowAndSoftAndTodayIsAlwaysABitBigger() {
        // 2026-11-28: "the animation should be much slower, not too intrusive to the eye" and "it should already be slightly bigger".
        val total = PULSE_GROW_MILLIS + PULSE_SHAKE_STEPS.size * PULSE_SHAKE_STEP_MILLIS + PULSE_HOLD_MILLIS + PULSE_SETTLE_MILLIS
        assertTrue(total in 3_000..6_500, "a pulse takes several seconds, not a flick (it was about 1.1): $total ms")
        assertTrue(PULSE_GROW_MILLIS >= 1_000 && PULSE_SETTLE_MILLIS >= 1_000, "and it swells and settles slowly")
        assertTrue(PULSE_SHAKE_STEP_MILLIS >= 150, "the sway is slow, a step every ${PULSE_SHAKE_STEP_MILLIS} ms (it was 45)")
        assertTrue(PULSE_TODAY_GROW_X <= 0.05f && PULSE_TODAY_GROW_Y <= 0.04f && PULSE_NEIGHBOUR_SHRINK_X <= 0.03f, "the swell is small (it was 10%, 7% and 6%)")
        assertTrue(PULSE_SHAKE_STEPS.maxOf { abs(it) } <= 2f, "and the sway is a dp or two")
        assertTrue(TODAY_REST_GROW_X in 0.02f..0.07f && TODAY_REST_GROW_Y in 0.015f..0.06f, "today's cell is a little bigger than the others all the time")
        assertTrue(NEON_TODAY_WHITE_TUBE_BRIGHTNESS <= 0.7f && NEON_TODAY_WHITE_GLOW_BRIGHTNESS <= 0.4f, "and its white light is less bright than it was (0.95 and 0.5)")
    }

    @Test fun theShakeDiesAwayAndEndsAtRest() {
        assertEquals(0f, PULSE_SHAKE_STEPS.last(), "back where it started")
        val swings = PULSE_SHAKE_STEPS.dropLast(1).map { abs(it) }
        assertTrue(swings.zipWithNext().all { (a, b) -> b <= a }, "each swing smaller than the one before: $swings")
        assertTrue(PULSE_SHAKE_STEPS.dropLast(1).zipWithNext().all { (a, b) -> a * b < 0 }, "to and fro")
        assertTrue(swings.max() <= 4f, "a little shake, not a rattle")
    }

    /** A row of three coloured boxes, as a week's three cells: the one before today (blue), today (red) and the one after (green). */
    private fun threeBoxes(pulse: TodayPulse): ImageComposeScene = ImageComposeScene(width = 330, height = 140, density = Density(1f)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(PulseRole.BEFORE to Color.Blue, PulseRole.TODAY to Color.Red, PulseRole.AFTER to Color.Green).forEach { (role, color) ->
                Box(Modifier.weight(1f).fillMaxHeight().todayPulse(pulse, role).background(color))
            }
        }
    }

    private fun Bitmap.countRow(y: Int, color: Color): Int = (0 until width).count { x -> getColor(x, y) == color.toArgbInt() }

    /** How much of pixel ([x], [y]) a box of a pure [color] covers, 0..1: the pixel's own alpha when it is that colour (an edge pixel the box only partly covers is partly transparent), else 0. */
    private fun Bitmap.cover(x: Int, y: Int, color: Color): Float {
        val c = getColor(x, y)
        val shift = if (color == Color.Red) 16 else if (color == Color.Green) 8 else 0
        val others = listOf(16, 8, 0).filter { it != shift }
        return if (c.ch(shift) > 200 && others.all { c.ch(it) < 60 }) c.ch(24) / 255f else 0f
    }

    /** How wide a box of a pure [color] is along row [y], in pixels and parts of a pixel (an edge pixel counts for the part of it the box covers). */
    private fun Bitmap.coverageRow(y: Int, color: Color): Float = (0 until width).sumOf { x -> cover(x, y, color).toDouble() }.toFloat()

    /** The same down column [x]. */
    private fun Bitmap.coverageColumn(x: Int, color: Color): Float = (0 until height).sumOf { y -> cover(x, y, color).toDouble() }.toFloat()
    private fun Bitmap.countColumn(x: Int, color: Color): Int = (0 until height).count { y -> getColor(x, y) == color.toArgbInt() }
    private fun Bitmap.firstX(y: Int, color: Color): Int = (0 until width).first { x -> getColor(x, y) == color.toArgbInt() }
    private fun Color.toArgbInt(): Int = toArgb()

    private fun ImageComposeScene.picture(at: Long): Bitmap = render(at).let { Bitmap.makeFromImage(it).also { _ -> it.close() } }

    @Test fun atItsBiggestTodayIsWiderAndTallerTheTwoBesideItAreNarrowerAndAtRestNothingMoved() {
        val pulse = TodayPulse()
        val scene = threeBoxes(pulse)
        try {
            scene.render(0).close()
            val rest = scene.picture(50_000_000)
            val width = rest.coverageRow(70, Color.Red)
            val blueWidth = rest.coverageRow(70, Color.Blue)
            assertTrue(abs(blueWidth - rest.coverageRow(70, Color.Green)) <= 1.1f, "the two beside it are equal at rest (give or take a pixel: the boxes snap to whole pixels): blue $blueWidth, green ${rest.coverageRow(70, Color.Green)}, today $width")
            assertEquals(blueWidth * (1 + TODAY_REST_GROW_X), width, 1.5f, "and today is already ${TODAY_REST_GROW_X * 100}% wider than they are, pulse or no pulse")
            runBlocking { pulse.grow.snapTo(1f) }
            scene.render(100_000_000).close()
            val big = scene.picture(150_000_000)
            assertEquals(blueWidth * (1 + TODAY_REST_GROW_X + PULSE_TODAY_GROW_X), big.coverageRow(70, Color.Red), 1.5f, "at its biggest it swells ${PULSE_TODAY_GROW_X * 100}% more")
            assertEquals(rest.coverageRow(70, Color.Blue) * (1 - PULSE_NEIGHBOUR_SHRINK_X), big.coverageRow(70, Color.Blue), 1.5f, "the cell before it is narrower")
            assertEquals(rest.coverageRow(70, Color.Green) * (1 - PULSE_NEIGHBOUR_SHRINK_X), big.coverageRow(70, Color.Green), 1.5f, "and the cell after it")
            val middleX = 165
            val restHeight = rest.coverageColumn(middleX, Color.Red)
            assertEquals(restHeight * (1 + TODAY_REST_GROW_Y + PULSE_TODAY_GROW_Y) / (1 + TODAY_REST_GROW_Y), big.coverageColumn(middleX, Color.Red), 1.5f, "today is taller too")
            // The two beside it keep their far edges: they give way towards today, they don't slide away.
            assertEquals(rest.firstX(70, Color.Blue), big.firstX(70, Color.Blue), "the first cell's far edge stays")
            runBlocking { pulse.grow.snapTo(0f) }
            scene.render(200_000_000).close()
            val back = scene.picture(250_000_000)
            assertEquals(rest.countRow(70, Color.Red), back.countRow(70, Color.Red), "settled back to its size")
            assertTrue((0 until back.height).all { y -> (0 until back.width).all { x -> back.getColor(x, y) == rest.getColor(x, y) } }, "and the picture is exactly the one it was before")
        } finally {
            scene.close()
        }
    }

    @Test fun theShakeMovesTodaySidewaysByThatManyPixels() {
        val pulse = TodayPulse()
        val scene = threeBoxes(pulse)
        try {
            scene.render(0).close()
            val rest = scene.picture(50_000_000)
            runBlocking { pulse.shake.snapTo(3f) }
            scene.render(100_000_000).close()
            val right = scene.picture(150_000_000)
            assertTrue(abs(rest.firstX(70, Color.Red) + 3 - right.firstX(70, Color.Red)) <= 1, "3 to the right (give or take the blended edge pixel): ${rest.firstX(70, Color.Red)} -> ${right.firstX(70, Color.Red)}")
            runBlocking { pulse.shake.snapTo(-3f) }
            scene.render(200_000_000).close()
            val left = scene.picture(250_000_000)
            assertTrue(abs(rest.firstX(70, Color.Red) - 3 - left.firstX(70, Color.Red)) <= 1, "3 to the left (give or take the blended edge pixel): ${rest.firstX(70, Color.Red)} -> ${left.firstX(70, Color.Red)}")
            assertEquals(rest.firstX(70, Color.Blue), left.firstX(70, Color.Blue), "the cells beside it do not shake")
        } finally {
            scene.close()
        }
    }

    /** Adds up every pixel of [area] (a number that changes when anything in it moves). */
    private fun Bitmap.signature(area: Rect): Long {
        var sum = 0L
        for (y in area.top.toInt().coerceAtLeast(0) until area.bottom.toInt().coerceAtMost(height)) for (x in area.left.toInt().coerceAtLeast(0) until area.right.toInt().coerceAtMost(width)) {
            val c = getColor(x, y)
            sum += (c.ch(16) * 3 + c.ch(8) * 5 + c.ch(0) * 7) * (1 + (x + 3 * y) % 11)
        }
        return sum
    }

    private fun movesToday(mode: String?): Boolean {
        val before = System.getProperty("a2desktop.pulse")
        if (mode != null) System.setProperty("a2desktop.pulse", mode)
        val r = rig()
        try {
            val cell = r.cell(today)
            val area = Rect(cell.left - 14f, cell.top - 10f, cell.right + 14f, cell.bottom + 10f)
            val first = r.bitmap().signature(area)
            var moved = false
            repeat(90) { // about a second and a half of real time, six seconds of the window's own time: more than a whole pulse
                r.time += 50_000_000
                val image = r.scene.render(r.time)
                val sig = Bitmap.makeFromImage(image).signature(area)
                image.close()
                if (sig != first) moved = true
                Thread.sleep(16)
            }
            return moved
        } finally {
            r.scene.close()
            if (before == null) System.clearProperty("a2desktop.pulse") else System.setProperty("a2desktop.pulse", before)
        }
    }

    /** For looking at: the grid at the moment today's cell is biggest in a pulse (the frame of the pulse that differs most from the resting one), saved beside the resting picture. */
    @Test fun aPictureOfTheGridAtThePulsesPeak() {
        val before = System.getProperty("a2desktop.pulse")
        System.setProperty("a2desktop.pulse", "fast")
        val r = rig()
        try {
            val cell = r.cell(today)
            val area = Rect(cell.left - 24f, cell.top - 12f, cell.right + 24f, cell.bottom + 12f)
            val resting = r.bitmap()
            val restSignature = resting.signature(area)
            var best: Bitmap? = null
            var bestDifference = 0L
            repeat(120) {
                r.time += 50_000_000
                val image = r.scene.render(r.time)
                val frame = Bitmap.makeFromImage(image)
                image.close()
                val difference = abs(frame.signature(area) - restSignature)
                if (difference > bestDifference) { bestDifference = difference; best = frame }
                Thread.sleep(16)
            }
            val peak = assertNotNull(best, "a pulse happened")
            val dir = java.io.File("build/test-shots").also { it.mkdirs() }
            dir.resolve("neon_pulse_peak.png").writeBytes(org.jetbrains.skia.Image.makeFromBitmap(peak).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes)
            dir.resolve("neon_pulse_rest.png").writeBytes(org.jetbrains.skia.Image.makeFromBitmap(resting).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes)
        } finally {
            r.scene.close()
            if (before == null) System.clearProperty("a2desktop.pulse") else System.setProperty("a2desktop.pulse", before)
        }
    }

    @Test fun inTheMonthGridTodaysCellReallyPulsesWhenItIsOnAndStandsStillWhenItIsOff() {
        assertTrue(!movesToday("off"), "switched off (as in the other tests): nothing moves")
        assertTrue(movesToday("fast"), "switched on: today's cell and the ones beside it move")
    }
}
