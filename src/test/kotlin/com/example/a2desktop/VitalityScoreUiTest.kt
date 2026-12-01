package com.example.a2desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2desktop.data.VitalityLevel
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.DoseOutcome
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.VITALITY_DAYS
import com.example.a2desktop.logic.VitalityPeriod
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.logic.tallyOf
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.LocalDevMode
import com.example.a2desktop.ui.VitalityView
import java.io.File
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap

/**
 * The Vitality card's score, its trail and ladder of moods and its list of where the points go, drawn (2026-11-30): the score is a plain number that grows with its digits and the card writes no percentage, the
 * trail fades into the past, his own rung of the ladder is ringed, and the lists of gains and losses are in the full card only.
 */
@OptIn(ExperimentalComposeUiApi::class)
class VitalityScoreUiTest {
    private val today = LocalDate.of(2026, 11, 25)

    private fun doses(taken: Int, missed: Int) = List(taken) { DoseOutcome("T$it", DoseState.TAKEN) } + List(missed) { DoseOutcome("M$it", DoseState.NOT_TAKEN) }

    /** Sixty days, every one scoring [score] of 100 (that many of 100 doses taken). */
    private fun sixty(score: Int): List<DayVitality> = (0 until VITALITY_DAYS).map { i -> dayVitality(today.minusDays((VITALITY_DAYS - 1 - i).toLong()), today, doses(score, 100 - score), emptyList(), false) }

    private class Rig(val scene: ImageComposeScene, val dev: DevMode) {
        var time = 0L
        fun settle() { repeat(6) { time += 50_000_000; scene.render(time).close() } }
        fun where(id: String): Rect? = dev.groups[id]?.bounds
        fun click(at: Offset) {
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time).close()
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            scene.render(time + 16_000_000).close()
            time += 16_000_000
            settle()
        }
        fun bitmap(): Bitmap { settle(); time += 50_000_000; return Bitmap.makeFromImage(scene.render(time)) }
    }

    private fun card(days: List<DayVitality>, level: VitalityLevel = VitalityLevel.FULL, record: List<DayVitality>? = null, period: VitalityPeriod = VitalityPeriod.WEEK, onPeriod: (VitalityPeriod) -> Unit = {}): Rig {
        val dev = DevMode().also { it.enabled = true }
        val scene = ImageComposeScene(width = 450, height = 1600, density = Density(1f)) {
            A2Theme {
                CompositionLocalProvider(LocalDevMode provides dev) {
                    Box(Modifier.padding(20.dp).width(410.dp)) {
                        VitalityView(days, today, today, onPick = {}, onSettings = {}, animate = false, level = level, tally = tallyOf(days), record = record, period = period, onPeriod = onPeriod)
                    }
                }
            }
        }
        return Rig(scene, dev).also { it.settle() }
    }

    /** [n] days ending today, every one scoring [score] of 100. */
    private fun days(n: Int, score: Int = 100): List<DayVitality> = (0 until n).map { i -> dayVitality(today.minusDays((n - 1 - i).toLong()), today, doses(score, 100 - score), emptyList(), false) }

    private fun hsb(argb: Int): FloatArray = java.awt.Color.RGBtoHSB((argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF, null)

    /** How much colour there is in [r]: saturation times brightness added up over its pixels — an emoji drawn fainter has less. */
    private fun Bitmap.colourIn(r: Rect): Double {
        var sum = 0.0
        for (x in r.left.toInt() until r.right.toInt()) for (y in r.top.toInt() until r.bottom.toInt()) {
            val v = hsb(getColor(x, y))
            sum += v[1] * v[2]
        }
        return sum
    }

    // ---- the score ----

    @Test fun thereAreFourTilesSideBySideInsideTheCardAndEachSaysWhatItCouldHaveBeenOutOf() {
        val r = card(sixty(80))
        try {
            val row = assertNotNull(r.where("1.15.31"), "the row of tiles")
            val tiles = (1..4).map { assertNotNull(r.where("1.15.31.$it"), "tile $it") }
            assertTrue(tiles.all { it.left >= row.left - 0.5f && it.right <= row.right + 0.5f }, "inside the row: $tiles in $row")
            assertTrue(tiles.zipWithNext().all { (a, b) -> a.right <= b.left + 0.5f && kotlin.math.abs(a.top - b.top) < 0.5f }, "four tiles in a row, in order: today, 3 days, 7 days, the longer stretch")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theTilesAreReadOutOfWhatTheStretchCouldHaveGivenSoTheLongerOneIsTheWidestFigure() {
        // 120 days of 80: Today 80 of 100, 3 days 240 of 300, 7 days 560 of 700 and the longer stretch (a month: 2,400 of 3,000, three months, or all 9,600 of 12,000).
        val record = days(120, 80)
        fun widths(period: VitalityPeriod): List<Float> {
            val r = card(record.takeLast(VITALITY_DAYS), record = record, period = period)
            try { return (1..4).map { r.where("1.15.31.$it")!!.width } } finally { r.scene.close() }
        }
        assertEquals(4, widths(VitalityPeriod.WEEK).size)
        assertEquals(4, widths(VitalityPeriod.ALL).size, "all four tiles are there whichever longer stretch is chosen")
    }

    @Test fun theFourthTileGoesThroughAMonthThreeMonthsAndAllWhenPressedAndTheOthersAskForNothing() {
        val chosen = mutableListOf<VitalityPeriod>()
        val r = card(sixty(80), period = VitalityPeriod.WEEK, onPeriod = { chosen += it })
        try {
            r.click(assertNotNull(r.where("1.15.31.4"), "the fourth tile").center)
            assertEquals(listOf(VitalityPeriod.THREE_MONTHS), chosen, "it starts on a month, so a press asks for 3 months")
            r.click(assertNotNull(r.where("1.15.31.1"), "the first tile").center)
            r.click(assertNotNull(r.where("1.15.31.2"), "the second tile").center)
            r.click(assertNotNull(r.where("1.15.31.3"), "the third tile").center)
            assertEquals(1, chosen.size, "today, 3 days and 7 days are only read")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theCardsOwnFilesNeverWriteAScoreAsAPercentage() {
        listOf("ui/VitalityCard.kt", "ui/VitalityPanels.kt", "ui/VitalityPointsDialog.kt", "logic/Vitality.kt", "logic/VitalityScore.kt", "logic/VitalityProjection.kt").forEach { path ->
            val lines = File("src/main/kotlin/com/example/a2desktop/$path").readLines().filterNot { it.trimStart().let { t -> t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") } }
            lines.forEachIndexed { i, line ->
                assertFalse(Regex("""\$\{?\w+\}?%""").containsMatchIn(line), "$path line ${i + 1} writes a number as a percentage: ${line.trim()}")
                assertFalse(line.contains("% and over") || line.contains("%+"), "$path line ${i + 1}: ${line.trim()}")
            }
        }
    }

    // ---- what each size shows ----

    @Test fun theScoreAndTheMoodAreInTheSummaryAndTheFullCardButTheWhereThePointsGoListIsInTheFullCardOnly() {
        val days = sixty(80)
        fun groups(level: VitalityLevel): Map<String, Boolean> {
            val r = card(days, level)
            try { return listOf("1.15.31", "1.15.24", "1.15.25", "1.15.26").associateWith { r.where(it) != null } } finally { r.scene.close() }
        }
        assertTrue(groups(VitalityLevel.ONE_ROW).values.none { it }, "folded to one row there is only the title line")
        assertTrue(groups(VitalityLevel.SUMMARY).filterKeys { it != "1.15.26" }.values.all { it } && groups(VitalityLevel.SUMMARY)["1.15.26"] == false, "the summary: the tiles and the mood, not the lists")
        assertTrue(groups(VitalityLevel.FULL).values.all { it }, "everything in the full card")
    }

    // ---- the trail and the ladder ----

    @Test fun theTrailGrowsFainterTheFurtherBackADayIsAndTodayIsTheStrongest() {
        val r = card(sixty(96)) // the same face on every day, so only the fading differs
        try {
            val bmp = r.bitmap()
            val trail = r.where("1.15.24")!!
            val w = trail.width / 7f
            val ink = (0 until 7).map { i -> bmp.colourIn(Rect(trail.left + i * w, trail.top, trail.left + (i + 1) * w, trail.top + 30f)) }
            assertTrue(ink.zipWithNext().all { (a, b) -> a < b }, "each day is a little more visible than the one before it: $ink")
            assertTrue(ink.first() > 5.0, "but the oldest can still be seen: $ink")
        } finally {
            r.scene.close()
        }
    }

    @Test fun hisOwnRungOfTheLadderIsRingedAndTheOthersAreNot() {
        val r = card(sixty(60)) // an average of 60: the fourth rung from the worst (Steady)
        try {
            val bmp = r.bitmap()
            val ladder = r.where("1.15.25")!!
            val w = ladder.width / 6f
            fun ringAt(rung: Int): Float = (0..2).maxOf { dy -> hsb(bmp.getColor((ladder.left + (rung + 0.5f) * w).toInt(), ladder.top.toInt() + dy)).let { it[1] * it[2] } }
            val own = ringAt(3)
            assertTrue(own > 0.2f, "the ring is drawn round the rung of the mood he is in: $own")
            listOf(0, 1, 2, 4, 5).forEach { assertTrue(ringAt(it) < own / 2f, "rung $it has no ring: ${ringAt(it)} against $own") }
        } finally {
            r.scene.close()
        }
    }

    // ---- where the points go ----

    @Test fun theLosingListIsShortWhenNothingWasMissedAndLongerWhenThingsWere() {
        val clean = card(sixty(100))
        val messy = card(sixty(70))
        try {
            assertNotNull(clean.where("1.15.26.1"), "the list of what was gained")
            assertNotNull(clean.where("1.15.26.2"), "and of what was lost")
            assertTrue(messy.where("1.15.26.2")!!.height > clean.where("1.15.26.2")!!.height + 40f, "missed doses are listed under Losing: ${clean.where("1.15.26.2")!!.height} against ${messy.where("1.15.26.2")!!.height}")
            assertNull(clean.where("1.15.26.3"), "every dose of today is taken, so nothing is left to earn and that list is not drawn")
            assertTrue((clean.where("1.15.26.4")?.width ?: 0f) > 120f && (messy.where("1.15.26.4")?.width ?: 0f) > 120f, "and a line under the lists adds the week up")
        } finally {
            clean.scene.close()
            messy.scene.close()
        }
    }
}
