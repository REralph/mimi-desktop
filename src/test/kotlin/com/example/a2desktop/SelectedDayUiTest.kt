package com.example.a2desktop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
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
import com.example.a2desktop.ui.Page
import com.example.a2desktop.ui.SELECT_MS
import com.example.a2desktop.ui.glowInwardFraction
import com.example.a2desktop.ui.glowRiseFraction
import com.example.a2desktop.ui.mondayOf
import com.example.a2desktop.ui.selectGrowDp
import com.example.a2desktop.ui.selectLiftDp
import com.example.a2desktop.ui.selectReachDp
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.IRect
import org.jetbrains.skia.Surface

/**
 * The day you press on the month grid (2026-11-28, reworked 2026-11-29): it was filled in a lilac blue with a lilac border; now it RISES — its box lifts and grows a very little and a soft white light comes up INSIDE it, from its
 * bottom edge — and it is not today's look (today is a thin white line round the edge; this has no line). Since 2026-11-29 the rise takes a quarter of a second, the box never reaches further than a third of the space between two
 * cells (so it touches neither the cell beside it nor the white month line) and nothing is lit outside the box. Drawn for real in a headless window with the effect switched on (the tests' build switches it off with
 * `a2desktop.select=off`, so the other pictures hold still).
 */
@OptIn(ExperimentalComposeUiApi::class)
class SelectedDayUiTest {
    private val today = LocalDate.of(2026, 10, 15)
    private val json = Json { encodeDefaults = true }

    private class Phone(val today: LocalDate, val json: Json) : SnapshotSource {
        override fun fetch(address: LinkAddress, pairingKey: String): LinkResult {
            val snapshot = sampleSnapshot(today).copy(deviceName = "Test Phone")
            return LinkResult.Ok(snapshot, json.encodeToString(snapshot))
        }
    }

    private class Rig(val store: DesktopStore, val scene: ImageComposeScene, val dev: DevMode) {
        var time = 0L
    }

    private fun <T> withEffect(mode: String, body: () -> T): T {
        val before = System.getProperty("a2desktop.select")
        System.setProperty("a2desktop.select", mode)
        try {
            return body()
        } finally {
            if (before == null) System.clearProperty("a2desktop.select") else System.setProperty("a2desktop.select", before)
        }
    }

    private fun rig(): Rig {
        val store = DesktopStore(today)
        val dir = Files.createTempDirectory("a2-selected-day").toFile()
        val storage = LinkStorage(dir).also { it.savePairing(StoredPairing("192.168.1.23:47321", "ABCDEFGHJKLMNPQRSTUV")) }
        val link = LinkController(store, storage, Phone(today, json), CoroutineScope(Job()), Dispatchers.Unconfined)
        val dev = DevMode()
        val scene = ImageComposeScene(width = 1360, height = 860, density = Density(1f)) { A2Theme { A2App(store, link, Page.CALENDAR, dev = dev) } }
        return Rig(store, scene, dev).also { it.frames(6) }
    }

    private fun Rig.frames(count: Int, step: Long = 50_000_000) = repeat(count) { time += step; scene.render(time).close() }

    private fun Rig.bitmap(): Bitmap {
        time += 16_000_000
        return scene.render(time).let { Bitmap.makeFromImage(it).also { _ -> it.close() } }
    }

    private fun Rig.gridBounds(): Rect {
        dev.enabled = true
        frames(4)
        val bounds = assertNotNull(dev.groups["1.2.1"]?.bounds, "the month grid's weeks (PC1.2.1)")
        dev.toggle()
        frames(3)
        return bounds
    }

    /** The cell of [date] while the grid rests on October 2026 (six rows, 6 dp apart) — where it is LAID OUT; a risen cell is drawn a little above and larger than this. */
    private fun Rig.cell(date: LocalDate): Rect {
        val grid = gridBounds()
        val rowHeight = (grid.height - 5 * 6f) / 6f
        val cellWidth = (grid.width - 6 * 6f) / 7f
        val row = ChronoUnit.WEEKS.between(mondayOf(LocalDate.of(2026, 10, 1)), mondayOf(date)).toInt()
        val left = grid.left + (date.dayOfWeek.value - 1) * (cellWidth + 6f)
        val top = grid.top + row * (rowHeight + 6f)
        return Rect(left, top, left + cellWidth, top + rowHeight)
    }

    private fun Rig.click(at: Offset) {
        time += 100_000_000
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
        scene.render(time).close()
        scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
        scene.render(time + 16_000_000).close()
        time += 16_000_000
    }

    private fun Int.ch(shift: Int) = (this shr shift) and 0xFF
    private fun Bitmap.brightness(x: Float, y: Float): Int = getColor(x.toInt().coerceIn(0, width - 1), y.toInt().coerceIn(0, height - 1)).let { it.ch(16) + it.ch(8) + it.ch(0) }

    /** A picture of [area] of [bitmap], three times as big, for looking at. */
    private fun save(name: String, bitmap: Bitmap, area: Rect) {
        val scale = 3
        val src = IRect.makeLTRB(area.left.toInt().coerceAtLeast(0), area.top.toInt().coerceAtLeast(0), area.right.toInt().coerceAtMost(bitmap.width), area.bottom.toInt().coerceAtMost(bitmap.height))
        val surface = Surface.makeRasterN32Premul(src.width * scale, src.height * scale)
        surface.canvas.drawImageRect(Image.makeFromBitmap(bitmap), org.jetbrains.skia.Rect.makeLTRB(src.left.toFloat(), src.top.toFloat(), src.right.toFloat(), src.bottom.toFloat()), org.jetbrains.skia.Rect.makeWH((src.width * scale).toFloat(), (src.height * scale).toFloat()))
        File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    private val oct21 = LocalDate.of(2026, 10, 21) // a Wednesday in the fourth row, with a shift on it in the sample data

    /** The x of the first pixel going [dx] (1 right, -1 left) from [fromX] along height [y] that is clearly lighter than the one it starts on — the edge of the box's fill. */
    private fun Bitmap.edgeAlongRow(y: Float, fromX: Float, dx: Int, steps: Int = 14, margin: Int = 8): Int? {
        val base = brightness(fromX, y)
        for (i in 1..steps) {
            val x = fromX + dx * i
            if (brightness(x, y) > base + margin) return x.toInt()
        }
        return null
    }

    /** The y of the first pixel going [dy] (1 down, -1 up) from [fromY] along column [x] that is clearly lighter than the one it starts on. */
    private fun Bitmap.edgeAlongColumn(x: Float, fromY: Float, dy: Int, steps: Int = 14, margin: Int = 8): Int? {
        val base = brightness(x, fromY)
        for (i in 1..steps) {
            val y = fromY + dy * i
            if (brightness(x, y) > base + margin) return y.toInt()
        }
        return null
    }

    @Test fun thePressedDayRisesALittleIsLitFromInsideAndNothingIsBlue() {
        withEffect("on") {
            val r = rig()
            try {
                val cell = r.cell(oct21)
                val beside = r.cell(oct21.plusDays(2)) // the same row, two columns on: not selected, for comparison
                val before = r.bitmap()
                r.click(cell.center)
                r.frames(8) // 0.4 seconds: the rise (a quarter of a second) is over
                val after = r.bitmap()
                save("selected_day_risen", after, Rect(cell.left - 60f, cell.top - 40f, cell.right + 60f, cell.bottom + 50f))
                save("selected_day_before", before, Rect(cell.left - 60f, cell.top - 40f, cell.right + 60f, cell.bottom + 50f))

                // 1. Nothing blue: the middle of the cell is a neutral dark grey now (it was lilac: blue well above red).
                val inside = after.getColor((cell.left + cell.width * 0.5f).toInt(), (cell.top + cell.height * 0.45f).toInt())
                assertTrue(kotlin.math.abs(inside.ch(0) - inside.ch(16)) < 22, "no blue in the selected cell (red ${inside.ch(16)}, green ${inside.ch(8)}, blue ${inside.ch(0)})")

                // 2. The light is INSIDE the box: just inside its bottom edge it is far brighter than in the cell beside (not selected), and it is white, not coloured.
                val litBottom = after.brightness(cell.center.x, cell.bottom - 4f)
                val besideBottom = after.brightness(beside.center.x, beside.bottom - 4f)
                assertTrue(litBottom > besideBottom + 60, "a white light inside the selected box, rising from its bottom edge ($litBottom) that the cell beside has not ($besideBottom)")
                val edgeColour = after.getColor((cell.left + 3f).toInt(), (cell.center.y + 20f).toInt())
                assertTrue(edgeColour.ch(16) + edgeColour.ch(8) + edgeColour.ch(0) > 60 && kotlin.math.abs(edgeColour.ch(16) - edgeColour.ch(0)) < 25, "and it is a white light, not a coloured one, just inside the side (red ${edgeColour.ch(16)}, green ${edgeColour.ch(8)}, blue ${edgeColour.ch(0)})")

                // 3. NOTHING outside the box is lit any more: in the space under it, beside it and above it the picture is as it is round the cell that is not selected.
                val gapBelow = after.brightness(cell.center.x, cell.bottom + 3f)
                val gapBelowBeside = after.brightness(beside.center.x, beside.bottom + 3f)
                assertTrue(kotlin.math.abs(gapBelow - gapBelowBeside) <= 6, "no light spilling under the box ($gapBelow against $gapBelowBeside under the cell beside)")
                val gapSide = after.brightness(cell.left - 3f, cell.center.y)
                val gapSideBeside = after.brightness(beside.left - 3f, beside.center.y)
                assertTrue(kotlin.math.abs(gapSide - gapSideBeside) <= 6, "none beside it ($gapSide against $gapSideBeside)")
                // (Above the box it reaches out a couple of pixels itself, so look a little further up, in the middle of the 6 px between the rows.)
                val gapAbove = after.brightness(cell.center.x, cell.top - 4.5f)
                val gapAboveBeside = after.brightness(beside.center.x, beside.top - 4.5f)
                assertTrue(kotlin.math.abs(gapAbove - gapAboveBeside) <= 6, "and none above it ($gapAbove against $gapAboveBeside)")

                // 4. Not today's look: no hard white line round the edge of the box (that is today's).
                val edge = after.getColor((cell.left + cell.width / 2f).toInt(), (cell.top + 1f).toInt())
                assertTrue(minOf(edge.ch(16), edge.ch(8), edge.ch(0)) < 150, "no hard white line round the selected box (red ${edge.ch(16)}, green ${edge.ch(8)}, blue ${edge.ch(0)})")
            } finally {
                r.scene.close()
            }
        }
    }

    @Test fun theRisenBoxReachesOutOnlyAFewPixelsSoItNeverTouchesTheCellsBesideItOrTheWhiteMonthLine() {
        withEffect("on") {
            val r = rig()
            try {
                val cell = r.cell(oct21)
                r.click(cell.center)
                r.frames(8)
                val after = r.bitmap()
                val reach = selectReachDp(6f)
                assertTrue(reach <= 2.2f, "the most it may reach beyond its place is about a third of the 6 dp between the cells: $reach")
                // Where the box's fill is drawn, side by side with where its place is (the cells are laid out 6 px apart, the window is at density 1).
                val top = after.edgeAlongColumn(cell.center.x, cell.top - 6f, +1)
                val left = after.edgeAlongRow(cell.center.y, cell.left - 6f, +1)
                val right = after.edgeAlongRow(cell.center.y, cell.right + 6f, -1)
                val bottom = after.edgeAlongColumn(cell.center.x, cell.bottom + 6f, -1)
                assertTrue(top != null && left != null && right != null && bottom != null, "the four edges of the box are found ($top, $left, $right, $bottom)")
                val up = cell.top - top!!
                val out = minOf(cell.left - left!!, right!! - cell.right)
                assertTrue(up in 1f..3.5f, "the top edge is a pixel or two higher than the cell's place, not more than a third of the gap ($up px)")
                assertTrue(cell.left - left in -1f..3f && right - cell.right in -1f..3f, "the sides are only a pixel or two outside it (${cell.left - left} and ${right - cell.right} px)")
                assertTrue(bottom!! - cell.bottom <= 2f, "and the bottom is hardly below it (${bottom - cell.bottom} px)")
                assertTrue(out <= 3f, "so it can never reach the white line that runs down the middle of the space between the cells, 3 px away ($out px)")
                // The pure numbers agree: 6 dp between the cells on the desktop, 3 dp on the phone.
                assertTrue(selectLiftDp(6f) + selectGrowDp(6f) <= selectReachDp(6f) + 0.001f)
                assertTrue(selectReachDp(3f) < 1.5f, "and on the phone, where the cells are 3 dp apart, it reaches out about a dp: ${selectReachDp(3f)}")
            } finally {
                r.scene.close()
            }
        }
    }

    @Test fun theLightComesUpInsideTheBoxAndGrowsBrighterAsItRisesAndTheRiseIsQuick() {
        withEffect("on") {
            val r = rig()
            try {
                val cell = r.cell(oct21)
                r.click(cell.center)
                val spot = Offset(cell.center.x, cell.bottom - 4f)
                r.frames(1, 40_000_000)
                val atStart = r.bitmap().brightness(spot.x, spot.y)
                r.frames(2, 30_000_000) // about 100 ms in: on its way
                val early = r.bitmap().brightness(spot.x, spot.y)
                r.frames(8) // 0.5 seconds in all
                val risen = r.bitmap().brightness(spot.x, spot.y)
                assertTrue(early > atStart, "the light has begun to come up ($atStart -> $early)")
                assertTrue(risen > early + 4, "and is brighter once it has risen ($early -> $risen)")
                assertTrue(SELECT_MS in 150..400, "the rise is quick, a normal speed (about a quarter of a second), not slow: $SELECT_MS ms")
                assertTrue(glowInwardFraction(0f) < glowInwardFraction(1f) && glowRiseFraction(0f) < glowRiseFraction(1f), "the light comes further in, and higher up, as the box rises")
            } finally {
                r.scene.close()
            }
        }
    }

    @Test fun pressingAnotherDayLowersTheFirstAndRaisesTheSecond() {
        withEffect("on") {
            val r = rig()
            try {
                val first = r.cell(oct21)
                val second = r.cell(LocalDate.of(2026, 10, 7))
                r.click(first.center)
                r.frames(8)
                val litFirst = r.bitmap().brightness(first.center.x, first.bottom - 4f)
                r.click(second.center)
                r.frames(8)
                val after = r.bitmap()
                val firstNow = after.brightness(first.center.x, first.bottom - 4f)
                val secondNow = after.brightness(second.center.x, second.bottom - 4f)
                val beside = after.brightness(r.cell(LocalDate.of(2026, 10, 9)).center.x, second.bottom - 4f)
                assertTrue(firstNow < litFirst - 40, "the first day's light has gone down again ($litFirst -> $firstNow)")
                assertTrue(secondNow > beside + 60, "and the second day's has come up ($secondNow against $beside beside it)")
                save("selected_day_second", after, Rect(second.left - 60f, second.top - 40f, second.right + 60f, second.bottom + 50f))
            } finally {
                r.scene.close()
            }
        }
    }

    @Test fun todayIsTheSelectedDayWhenTheAppOpensAndItIsAlreadyRisenWithItsWhiteLineAndItsLight() {
        withEffect("on") {
            val r = rig()
            try {
                val cell = r.cell(today)
                val picture = r.bitmap()
                save("selected_day_today_risen", picture, Rect(cell.left - 70f, cell.top - 40f, cell.right + 70f, cell.bottom + 50f))
                java.io.File("build/test-shots").resolve("selected_day_whole_window.png").writeBytes(Image.makeFromBitmap(picture).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                // Already up on the first frame (nothing to animate on opening), with the light inside it.
                val beside = r.cell(today.plusDays(2))
                assertTrue(picture.brightness(cell.center.x, cell.bottom - 4f) > picture.brightness(beside.center.x, beside.bottom - 4f) + 60, "today, the day selected when the app opens, is risen with its light inside it")
            } finally {
                r.scene.close()
            }
        }
    }

    @Test fun withTheSwitchOffNothingRisesAndNothingGlows() {
        withEffect("off") {
            val r = rig()
            try {
                val cell = r.cell(oct21)
                val before = r.bitmap()
                r.click(cell.center)
                r.frames(8)
                val after = r.bitmap()
                // With the effect on the light is brightest at the bottom edge and fades up the box; off, the box is one even faint white all the way down.
                val bottomMinusAbove = after.brightness(cell.center.x, cell.bottom - 4f) - after.brightness(cell.center.x, cell.bottom - 14f)
                assertTrue(kotlin.math.abs(bottomMinusAbove) < 25, "no light inside the selected day with the effect off, just its faint white fill (the bottom is $bottomMinusAbove brighter than a little higher up)")
                assertTrue(after.edgeAlongColumn(cell.center.x, cell.top - 6f, +1) == before.edgeAlongColumn(cell.center.x, cell.top - 6f, +1), "and the box has not moved")
            } finally {
                r.scene.close()
            }
        }
    }
}
