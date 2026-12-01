package com.example.a2desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.a2desktop.data.VitalityStore
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.DoseOutcome
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.Need
import com.example.a2desktop.logic.NeedKind
import com.example.a2desktop.logic.VITALITY_DAYS
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.logic.tallyOf
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.LocalDevMode
import com.example.a2desktop.ui.SUMMARY_NEEDS
import com.example.a2desktop.ui.VitalityView
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The Vitality card in three sizes (2026-11-26): one row, a summary (the selected day, the companion with its animation, the score tiles and what to do next in short) and the full card;
 * the arrow steps through them for a visit and the settings choose the one it opens as. (2026-12-01: the last fortnight's squares, the rank and the colour tally are gone; the numbers 1.15.2, .3, .10, .11, .12, .17, .21 and .22 are retired.)
 */
@OptIn(ExperimentalComposeUiApi::class)
class VitalityLevelsTest {
    private val today = LocalDate.of(2026, 11, 25)

    private fun doses(taken: Int, missed: Int) = List(taken) { DoseOutcome("T$it", DoseState.TAKEN) } + List(missed) { DoseOutcome("M$it", DoseState.NOT_TAKEN) }

    /** Sixty days, oldest first, each scoring [score]; the doses missed are named so "not taken lately" has something to say. */
    private fun sixty(score: Int = 80): List<DayVitality> = (0 until VITALITY_DAYS).map { i ->
        val date = today.minusDays((VITALITY_DAYS - 1 - i).toLong())
        dayVitality(date, today, doses(taken = score, missed = 100 - score), emptyList(), false)
    }

    private val needs = listOf(
        Need(NeedKind.RECURRING, "🔁 10% Water Change — 44 days overdue", urgent = true),
        Need(NeedKind.VITAMINS, "💊 2 to take today: Zinc, K2", urgent = false),
        Need(NeedKind.BONUS, "⭐ 🧖 Sauna — any day · +10", urgent = false),
        Need(NeedKind.RECURRING, "🔁 Haircut — due in 2 days", urgent = false),
        Need(NeedKind.RECURRING, "🔁 Bed sheets — due tomorrow", urgent = false),
    )

    private class Rig(val scene: ImageComposeScene, val dev: DevMode) {
        var time = 0L
        var arrow = 0
        fun settle(frames: Int = 8) = repeat(frames) { time += 50_000_000; scene.render(time).close() }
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
    }

    /** The card as a stateful rig: starts at [start] and the arrow steps it on (as the real card's does). */
    private fun card(start: VitalityLevel): Rig {
        val dev = DevMode().also { it.enabled = true }
        lateinit var rig: Rig
        val days = sixty()
        val scene = ImageComposeScene(width = 450, height = 1500, density = Density(1f)) {
            A2Theme {
                CompositionLocalProvider(LocalDevMode provides dev) {
                    var level by remember { mutableStateOf(start) }
                    Box(Modifier.padding(20.dp).width(410.dp)) {
                        VitalityView(
                            days, today, today, onPick = {}, onSettings = {}, animate = false,
                            level = level, onToggle = { rig.arrow++; level = level.next() },
                            tally = tallyOf(days), needs = needs,
                        )
                    }
                }
            }
        }
        rig = Rig(scene, dev)
        return rig.also { it.settle() }
    }

    private fun heightOf(level: VitalityLevel): Float {
        val r = card(level)
        try {
            return r.where("1.15")!!.height
        } finally {
            r.scene.close()
        }
    }

    // ---- what each size shows ----

    @Test fun oneRowIsJustTheTitleLineWithTheFaceAndTheScore() {
        val r = card(VitalityLevel.ONE_ROW)
        try {
            assertNotNull(r.where("1.15.7"), "the arrow")
            assertNotNull(r.where("1.15.4"), "the settings button")
            listOf("1.15.1", "1.15.30", "1.15.31", "1.15.32", "1.15.24", "1.15.25", "1.15.26").forEach { assertNull(r.where(it), "$it is not in the one-row card") }
            assertTrue(r.where("1.15")!!.height < 80f, "one line: ${r.where("1.15")!!.height} dp")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theSummaryHasTheSelectedDayTheCompanionTheTilesAndWhatToDoNext() {
        val r = card(VitalityLevel.SUMMARY)
        try {
            assertNotNull(r.where("1.15.1"), "the companion, with its animation")
            assertNotNull(r.where("1.15.30"), "the selected day: its points and what earned and lost them")
            assertNotNull(r.where("1.15.31"), "the score tiles: today, 3 days, 7 days and a longer stretch")
            listOf("1.15.24", "1.15.25").forEach { assertNotNull(r.where(it), "$it: how he has been and where he can go") }
            listOf("1.15.32.1", "1.15.32.2", "1.15.32.3").forEach { assertNotNull(r.where(it), "$it: what has not been taken, what is needed and what to change") }
            // What the full card has and the summary leaves out.
            listOf("1.15.6", "1.15.18", "1.15.19", "1.15.13", "1.15.26").forEach { assertNull(r.where(it), "$it is only in the full card") }
            // Only the first few things needed (the full card lists up to eight).
            val needed = r.where("1.15.32.2")!!
            assertTrue(needed.height < 90f, "${SUMMARY_NEEDS} of the ${needs.size} things needed: ${needed.height} dp tall")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theFullCardHasEverythingAndNotTheSummarysOwnLines() {
        val r = card(VitalityLevel.FULL)
        try {
            listOf("1.15.1", "1.15.6", "1.15.30", "1.15.31", "1.15.32", "1.15.24", "1.15.25", "1.15.26").forEach { assertNotNull(r.where(it), "$it is in the full card") }
        } finally {
            r.scene.close()
        }
    }

    @Test fun theThreeSizesGetTallerOneRowThenSummaryThenFull() {
        val one = heightOf(VitalityLevel.ONE_ROW)
        val summary = heightOf(VitalityLevel.SUMMARY)
        val full = heightOf(VitalityLevel.FULL)
        assertTrue(one < summary && summary < full, "one row $one < summary $summary < full $full")
        assertTrue(summary < full * 0.75f, "the summary is a real saving on the full card ($summary of $full dp)")
    }

    // ---- the arrow ----

    @Test fun theArrowStepsThroughOneRowSummaryFullAndRoundAgain() {
        val r = card(VitalityLevel.ONE_ROW)
        try {
            assertNull(r.where("1.15.31"))
            r.click(r.where("1.15.7")!!.center)
            assertNotNull(r.where("1.15.31"), "one press: the summary")
            assertNull(r.where("1.15.26"))
            r.click(r.where("1.15.7")!!.center)
            assertNotNull(r.where("1.15.26"), "two presses: everything")
            r.click(r.where("1.15.7")!!.center)
            assertNull(r.where("1.15.1"), "three: folded to one row again")
            assertEquals(3, r.arrow)
        } finally {
            r.scene.close()
        }
    }

    // ---- the level the card opens as ----

    @Test fun theCardOpensAsFullUntilTheUserChoosesAndTheChoiceIsKept() {
        val file = Files.createTempDirectory("a2-vitality-level").resolve("vitality.json").toFile()
        val store = VitalityStore(file)
        assertEquals(VitalityLevel.FULL, store.level, "everything, as the card always was")
        assertFalse(store.collapsed)
        store.chooseLevel(VitalityLevel.SUMMARY)
        assertEquals(VitalityLevel.SUMMARY, VitalityStore(file).level, "kept for next time")
        assertFalse(VitalityStore(file).collapsed)
        store.chooseLevel(VitalityLevel.ONE_ROW)
        assertTrue(VitalityStore(file).collapsed, "one row is the folded card")
        assertEquals(VitalityLevel.ONE_ROW, VitalityStore(file).level)
    }

    @Test fun anOlderFileThatSaidFoldedOpensAsOneRowAndTheOldToggleStillWorks() {
        val dir = Files.createTempDirectory("a2-vitality-old").toFile()
        val file = File(dir, "vitality.json")
        file.writeText("""{"collapsed":true}""")
        val store = VitalityStore(file)
        assertEquals(VitalityLevel.ONE_ROW, store.level, "folded in the old file = one row")
        store.toggleCollapsed()
        assertEquals(VitalityLevel.FULL, VitalityStore(file).level, "the old two-way fold opens it in full")
        store.toggleCollapsed()
        assertEquals(VitalityLevel.ONE_ROW, VitalityStore(file).level)
        // The next level is a cycle: one row -> summary -> full -> one row.
        assertEquals(VitalityLevel.SUMMARY, VitalityLevel.ONE_ROW.next())
        assertEquals(VitalityLevel.FULL, VitalityLevel.SUMMARY.next())
        assertEquals(VitalityLevel.ONE_ROW, VitalityLevel.FULL.next())
    }
}
