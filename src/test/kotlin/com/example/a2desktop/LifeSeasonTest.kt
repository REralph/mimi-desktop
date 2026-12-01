package com.example.a2desktop

import androidx.compose.ui.graphics.Color
import com.example.a2desktop.logic.LIFE_MONTHS
import com.example.a2desktop.logic.Season
import com.example.a2desktop.logic.lifeMonthSeason
import com.example.a2desktop.logic.lifeProgress
import com.example.a2desktop.logic.seasonOf
import com.example.a2desktop.ui.LIFE_SPIRAL_ARMS
import com.example.a2desktop.ui.drawLifeBlock
import com.example.a2desktop.ui.lifeSpiralArms
import com.example.a2desktop.ui.seasonTint
import java.awt.image.BufferedImage
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Life grid's seasons (which season each month is in) and how a block of the grid is painted: neon squares on season bands. */
class LifeSeasonTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    // ---- which season a month belongs to ----

    @Test fun theSeasonsAreTheUksMeteorologicalOnesWholeCalendarMonths() {
        assertEquals(Season.WINTER, seasonOf(d(2024, 12, 1)))
        assertEquals(Season.WINTER, seasonOf(d(2025, 1, 15)))
        assertEquals(Season.WINTER, seasonOf(d(2025, 2, 28)))
        assertEquals(Season.SPRING, seasonOf(d(2025, 3, 1)))
        assertEquals(Season.SPRING, seasonOf(d(2025, 5, 31)))
        assertEquals(Season.SUMMER, seasonOf(d(2025, 6, 1)))
        assertEquals(Season.SUMMER, seasonOf(d(2025, 8, 31)))
        assertEquals(Season.AUTUMN, seasonOf(d(2025, 9, 1)))
        assertEquals(Season.AUTUMN, seasonOf(d(2025, 11, 30)))
    }

    @Test fun aMonthTakesTheSeasonOfItsMiddleDayNotOfItsFirst() {
        val dob = d(1998, 3, 12) // month 0 runs 12 Mar – 11 Apr
        assertEquals(Season.SPRING, lifeMonthSeason(dob, 0))
        assertEquals(Season.SUMMER, lifeMonthSeason(dob, 3)) // 12 Jun
        assertEquals(Season.AUTUMN, lifeMonthSeason(dob, 6)) // 12 Sep
        assertEquals(Season.WINTER, lifeMonthSeason(dob, 9)) // 12 Dec – 11 Jan
        assertEquals(Season.WINTER, lifeMonthSeason(dob, 11)) // 12 Feb – 11 Mar: the middle is 25 Feb
        // A month that starts in one season but lies mostly in the next belongs to the next.
        assertEquals(Season.WINTER, seasonOf(d(2001, 2, 28)))
        assertEquals(Season.SPRING, lifeMonthSeason(d(2001, 2, 28), 0)) // 28 Feb – 27 Mar
        assertEquals(Season.SUMMER, seasonOf(d(2000, 8, 31)))
        assertEquals(Season.AUTUMN, lifeMonthSeason(d(2000, 8, 31), 0)) // 31 Aug – 29 Sep
    }

    @Test fun everyYearHasThreeMonthsOfEachSeasonWhateverTheDateOfBirth() {
        for (dob in listOf(d(2000, 1, 1), d(1998, 3, 12), d(2000, 2, 29), d(1999, 1, 31), d(1995, 8, 31), d(2003, 12, 15), d(1990, 5, 30))) {
            for (year in 0 until 80) {
                val counts = (0 until 12).groupingBy { lifeMonthSeason(dob, year * 12 + it) }.eachCount()
                assertEquals(Season.entries.associateWith { 3 }, counts, "dob $dob, age $year")
            }
        }
    }

    // ---- how a block is painted ----

    // dob 1 Jan 2000, 28 years 4 months 8 days old: months 0..339 are completed, 340 is the current one. In each year (row) the months run
    // Jan Feb (winter) | Mar Apr May (spring) | Jun Jul Aug (summer) | Sep Oct Nov (autumn) | Dec (winter). Five rows of 12 slots, 40 px each.
    private val dob = d(2000, 1, 1)
    private val seasons = Array(LIFE_MONTHS) { lifeMonthSeason(dob, it) }
    private fun block(today: LocalDate, selected: Int? = null): BufferedImage =
        renderCanvas(480, 200) { drawLifeBlock(0, 5, seasons, lifeProgress(dob, today), selected, 1f, Color.White) }

    private fun near(image: BufferedImage, x: Int, y: Int, color: Color, tolerance: Int): Boolean =
        abs(image.r(x, y) - (color.red * 255).toInt()) <= tolerance &&
            abs(image.g(x, y) - (color.green * 255).toInt()) <= tolerance &&
            abs(image.b(x, y) - (color.blue * 255).toInt()) <= tolerance

    private fun isRed(i: BufferedImage, x: Int, y: Int) = i.r(x, y) > 150 && i.g(x, y) < 120 && i.b(x, y) < 120 && i.r(x, y) - i.g(x, y) > 80
    private fun isWhite(i: BufferedImage, x: Int, y: Int) = i.r(x, y) > 200 && i.g(x, y) > 200 && i.b(x, y) > 200

    // Slot (row, column) is 40 x 40 px and its square 28 x 28, 6 px in from each side: square (index 3) spans x 126..154, y 6..34.
    private val today = dob.plusMonths(30).plusDays(5) // months 0..29 completed, 30 current

    @Test fun aCompletedMonthIsARedNeonFrameRoundADarkWindowCornersIncluded() {
        val image = block(today)
        // Months 0..29 are completed: a red frame (22% of the square's side, 6 px of 28) right into its corners, and inside it a window that is blackish, not red.
        // (A circle of the same size would leave the corners empty, with only the red glow there, which is much paler: red about 150 against 210 for the frame.)
        fun solidRed(x: Int, y: Int) = image.r(x, y) > 190 && image.g(x, y) < 100 && image.b(x, y) < 100
        for (index in listOf(3, 14, 29)) {
            val left = (index % 12) * 40 + 6
            val top = (index / 12) * 40 + 6
            assertTrue(solidRed(left + 3, top + 3), "top-left corner of month $index")
            assertTrue(solidRed(left + 24, top + 3), "top-right corner of month $index")
            assertTrue(solidRed(left + 3, top + 24), "bottom-left corner of month $index")
            assertTrue(solidRed(left + 24, top + 24), "bottom-right corner of month $index")
            assertTrue(solidRed(left + 14, top + 3) && solidRed(left + 14, top + 24) && solidRed(left + 3, top + 14) && solidRed(left + 24, top + 14), "all four sides of the frame, month $index")
            // The window: the corners of the middle are dark, nothing like the frame's red.
            for ((dx, dy) in listOf(8 to 8, 19 to 8, 8 to 19, 19 to 19)) {
                assertTrue(image.r(left + dx, top + dy) < 150 && !solidRed(left + dx, top + dy), "window of month $index at ($dx, $dy) is (${image.r(left + dx, top + dy)}, ${image.g(left + dx, top + dy)}, ${image.b(left + dx, top + dy)})")
            }
        }
    }

    // Slots of 80 px: the square is 56 px, its frame 12, the window 31 px across, the spiral a circle of about 14 px radius in the middle of it.
    private fun bigBlock(today: LocalDate, background: Color = Color.Black): BufferedImage =
        renderCanvas(960, 400, background) { drawLifeBlock(0, 5, seasons, lifeProgress(dob, today), null, 1f, Color.White) }

    private fun reddish(i: BufferedImage, x: Int, y: Int) = i.r(x, y) > 130 && i.r(x, y) > i.g(x, y) + 60

    @Test fun aCompletedMonthHasASmallFourArmedSpiralInItsWindow() {
        val image = bigBlock(today)
        javax.imageio.ImageIO.write(image, "png", java.io.File("build/test-shots").also { it.mkdirs() }.resolve("life_spiral.png"))
        val index = 14 // row 1, column 2
        val left = (index % 12) * 80 + 12
        val top = (index / 12) * 80 + 12
        val cx = left + 28
        val cy = top + 28
        // The window is the 31 px square in the middle; count the red pixels in each of its four quarters.
        val quarters = listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1).map { (qx, qy) ->
            var n = 0
            for (y in (cy - 15 + qy * 15)..(cy - 1 + qy * 15)) for (x in (cx - 15 + qx * 15)..(cx - 1 + qx * 15)) if (reddish(image, x, y)) n++
            n
        }
        val total = quarters.sum()
        assertTrue(total in 40..300, "the spiral's arms are red lines, not a solid body (and not missing): $total red pixels of 900 in the window, by quarter $quarters")
        assertTrue(quarters.max() <= quarters.min() * 1.6 + 6, "four arms turned a quarter from each other: the four quarters have alike amounts of red $quarters")
        assertTrue(image.r(cx, cy) > 200 && image.g(cx, cy) > 120, "a bright core at the centre: (${image.r(cx, cy)}, ${image.g(cx, cy)}, ${image.b(cx, cy)})")
        // Between the arms the window is dark.
        assertTrue((0 until 4).any { q -> image.r(cx - 14 + (q % 2) * 27, cy - 14 + (q / 2) * 27) < 60 }, "the corners of the window are dark")
    }

    @Test fun theSpiralIsFourArmsEachTheFirstTurnedAQuarterOfTheWayRoundAndGrowingFromTheCentreToTheRim() {
        val arms = lifeSpiralArms()
        assertEquals(4, arms.size)
        assertEquals(LIFE_SPIRAL_ARMS, arms.size)
        for (arm in arms) {
            val radii = arm.map { kotlin.math.hypot(it.x.toDouble(), it.y.toDouble()) }
            assertEquals(0.10, radii.first(), 1e-6, "starts near the centre")
            assertEquals(1.00, radii.last(), 1e-6, "ends on the rim")
            assertTrue(radii.zipWithNext().all { (a, b) -> b > a }, "always winding outwards")
        }
        // Arm k is arm 0 turned by k quarters.
        for (k in 1 until 4) {
            val angle = Math.PI / 2 * k
            arms[0].zip(arms[k]).forEach { (p, q) ->
                assertEquals(p.x * kotlin.math.cos(angle) - p.y * kotlin.math.sin(angle), q.x.toDouble(), 1e-5)
                assertEquals(p.x * kotlin.math.sin(angle) + p.y * kotlin.math.cos(angle), q.y.toDouble(), 1e-5)
            }
        }
        assertEquals(3, lifeSpiralArms(arms = 3).size)
        assertEquals(7, lifeSpiralArms(steps = 6)[0].size)
    }

    @Test fun theSeasonColoursAreTwentyPercentDarkerThanTheyWere() {
        val before = mapOf(Season.WINTER to 0x1E4478, Season.SPRING to 0x1F6138, Season.SUMMER to 0x7A6210, Season.AUTUMN to 0x80381A)
        for ((season, rgb) in before) {
            val tint = seasonTint(season)
            val old = listOf((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
            val now = listOf(tint.red, tint.green, tint.blue).map { (it * 255f).roundToInt() }
            old.zip(now).forEach { (o, n) -> assertTrue(abs(n - o * 0.8) <= 1.0, "$season: $o -> $n should be about 80% of it") }
        }
    }

    @Test fun theSeasonColourDoesNotShowBehindOrBetweenCompletedMonths() {
        // Row 0 with every month completed, and the same row with none: between March and April (x = 120) the spring band is there only when the months are ahead.
        val done = block(today)
        val ahead = block(dob.plusDays(1))
        // (Points in the gaps: beside the squares, between two of them and above them, where only the band can be.)
        for ((x, y) in listOf(3 * 40 to 20, 3 * 40 - 3 to 20, 3 * 40 + 3 to 20, 100 to 4, 140 to 4)) {
            assertTrue(done.g(x, y) < 50, "completed: no spring green at ($x, $y): (${done.r(x, y)}, ${done.g(x, y)}, ${done.b(x, y)})")
            assertTrue(ahead.g(x, y) > 60, "still ahead: the spring band is behind it at ($x, $y): (${ahead.r(x, y)}, ${ahead.g(x, y)}, ${ahead.b(x, y)})")
        }
    }

    @Test fun theWindowOfACompletedMonthIsSeeThroughSoWhatIsBehindShowsDimly() {
        val blue = Color(0xFF2060A0)
        val image = bigBlock(today, background = blue)
        val index = 14
        val left = (index % 12) * 80 + 12
        val top = (index / 12) * 80 + 12
        // In the window's corner (away from the spiral): the blue behind the grid, 55% darkened, not opaque black and not red.
        val x = left + 12 + 4
        val y = top + 12 + 4
        assertTrue(image.b(x, y) > image.r(x, y) + 15 && image.b(x, y) > 40, "blue still shows through the window: (${image.r(x, y)}, ${image.g(x, y)}, ${image.b(x, y)})")
        assertTrue(image.b(x, y) < 0xA0 * 0.8, "but dimmed: ${image.b(x, y)}")
        // And no season colour sits under the red months: the backing shows round the frame in the gap, not the band.
        val gap = image.b(index % 12 * 80 + 3, top + 28)
        assertTrue(gap > 80, "the blue behind shows between the squares, no band over it: $gap")
    }

    @Test fun aMonthStillAheadIsAWhiteSquareOutlineWithTheSeasonShowingInsideIt() {
        val image = block(today)
        val index = 40 // May 2003: spring
        val left = (index % 12) * 40 + 6
        val top = (index / 12) * 40 + 6
        // The outline is white on all four sides ...
        assertTrue(isWhite(image, left + 14, top) || isWhite(image, left + 14, top + 1), "top edge")
        assertTrue(isWhite(image, left + 14, top + 27) || isWhite(image, left + 14, top + 26), "bottom edge")
        assertTrue(isWhite(image, left, top + 14) || isWhite(image, left + 1, top + 14), "left edge")
        assertTrue(isWhite(image, left + 27, top + 14) || isWhite(image, left + 26, top + 14), "right edge")
        // ... and it is square: as wide as it is tall.
        val y = top + 14
        val x = left + 14
        val xs = (left - 5..left + 33).filter { isWhite(image, it, y) }
        val ys = (top - 5..top + 33).filter { isWhite(image, x, it) }
        assertTrue(abs((xs.max() - xs.min()) - (ys.max() - ys.min())) <= 2, "width ${xs.max() - xs.min()} vs height ${ys.max() - ys.min()}")
        assertTrue(abs((xs.max() - xs.min()) - 27) <= 3, "the square is about 28 px wide, was ${xs.max() - xs.min() + 1}")
        // In the gap between it and its neighbour is the season's colour (spring) at full strength; inside it the middle is blackish — the same
        // colour, but almost none of it showing (30%), neither black nor red nor the green of the band.
        assertTrue(near(image, left - 6, top + 14, seasonTint(Season.SPRING), 50), "in the gap to the square on its left")
        val middle = image.r(left + 14, top + 14) + image.g(left + 14, top + 14) + image.b(left + 14, top + 14)
        val band = seasonTint(Season.SPRING).let { ((it.red + it.green + it.blue) * 255f).toInt() }
        assertTrue(middle < band * 0.5 && middle > band * 0.1, "the middle is blackish but not black: $middle against the band's $band")
        assertEquals(Season.SPRING, nearestSeason(image, left + 14, top + 14), "still the season's hue, just dark")
    }

    /**
     * Which season's background colour a pixel is closest to, by hue. The squares' white haze lightens the band next to them, which changes
     * how pale a colour is but not which colour it is — mixing with white leaves the hue alone.
     */
    private fun nearestSeason(image: BufferedImage, x: Int, y: Int): Season {
        fun hue(r: Int, g: Int, b: Int) = java.awt.Color.RGBtoHSB(r, g, b, null)[0]
        val pixel = hue(image.r(x, y), image.g(x, y), image.b(x, y))
        return Season.entries.minBy { season ->
            val tint = seasonTint(season)
            val gap = abs(pixel - hue((tint.red * 255).toInt(), (tint.green * 255).toInt(), (tint.blue * 255).toInt()))
            minOf(gap, 1f - gap)
        }
    }

    @Test fun everySeasonHasItsOwnBackgroundColourBehindItsMonths() {
        val image = block(today)
        // Row 4 (months 48..59) is all still ahead and two rows clear of the red month in progress; probe the strip of band above each
        // square: Jan Feb winter, Mar-May spring, Jun-Aug summer, Sep-Nov autumn, Dec winter.
        val y = 4 * 40 + 3
        for (column in 0 until 12) {
            val x = column * 40 + 20
            assertEquals(seasons[48 + column], nearestSeason(image, x, y), "month ${48 + column} strip at ($x, $y) is (${image.r(x, y)}, ${image.g(x, y)}, ${image.b(x, y)})")
        }
        assertEquals(Season.entries.toSet(), (0 until 12).map { nearestSeason(image, it * 40 + 20, y) }.toSet())
        // Neighbours in the same season are one continuous band (no seam between March and April) ...
        assertEquals(Season.SPRING, nearestSeason(image, 3 * 40, y), "between March and April")
        assertTrue(image.r(3 * 40, y) + image.g(3 * 40, y) + image.b(3 * 40, y) > 150, "between March and April it is still the band, not a gap")
        // ... and a season change leaves a thin dark seam (between May and June).
        val seam = image.r(5 * 40, y) + image.g(5 * 40, y) + image.b(5 * 40, y)
        assertTrue(seam < 120, "between May and June the pixel is nearly black, sum $seam")
    }

    @Test fun theMonthInProgressIsARedOutlineWithAFaintRedFillOverItsSeason() {
        val image = block(today)
        val index = 30 // July 2002: summer
        val left = (index % 12) * 40 + 6
        val top = (index / 12) * 40 + 6
        val r = image.r(left + 14, top + 14)
        val g = image.g(left + 14, top + 14)
        assertTrue(r > g + 50, "the middle is red-tinted: r=$r g=$g")
        assertTrue(g < 40, "and blackish, with almost none of the summer band showing through: g=$g")
        assertTrue(image.r(left + 14, top) > 200 && image.g(left + 14, top) < 140, "its top edge is a bright red line")
    }

    @Test fun theSelectedMonthGetsALightRingAndOthersDoNot() {
        // The ring round month 3 (x 126..154) sits about 5 px outside the square, in the gap.
        val plain = block(today)
        val ringed = block(today, selected = 3)
        assertTrue((117..124).none { isWhite(plain, it, 20) }, "no ring without a selection")
        assertTrue((117..124).any { isWhite(ringed, it, 20) }, "a ring on the left of the selected square")
        assertTrue((156..163).any { isWhite(ringed, it, 20) }, "a ring on the right of the selected square")
    }

    @Test fun squaresStaySquareEvenInASlotThatIsWiderThanItIsTall() {
        // 12 slots of 40 x 30: the square is sized by the smaller side (30 -> 21 px) and centred in its slot.
        val image = renderCanvas(480, 150) { drawLifeBlock(0, 5, seasons, lifeProgress(dob, dob.plusMonths(30)), null, 1f, Color.White) }
        val index = 40 // row 3, column 4: still ahead
        val slotX = (index % 12) * 40
        val slotY = (index / 12) * 30
        val y = slotY + 15
        val x = slotX + 20
        val xs = (slotX..slotX + 39).filter { isWhite(image, it, y) }
        val ys = (slotY..slotY + 29).filter { isWhite(image, x, it) }
        assertTrue(abs((xs.max() - xs.min()) - (ys.max() - ys.min())) <= 2, "width ${xs.max() - xs.min()} vs height ${ys.max() - ys.min()}")
        assertTrue(abs((xs.max() + xs.min()) / 2 - x) <= 2, "centred in the slot")
        assertTrue(abs((xs.max() - xs.min()) - 20) <= 3, "about 21 px (70% of the slot's 30 px height), not sized by the wider side: ${xs.max() - xs.min() + 1}")
    }
}
