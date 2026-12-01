package com.example.a2desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2desktop.data.VitalityLevel
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.DoseOutcome
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.Need
import com.example.a2desktop.logic.NeedKind
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.LocalDevMode
import com.example.a2desktop.ui.VitalityView
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The Vitality card's new pieces drawn (2026-12-01): the block for the day selected on the Calendar (changes with the day), the Today / 3 days / 7 days tiles, the one "to do next" panel and the two small portraits in the
 * corners of the companion. The card is drawn from days handed to it, so each test makes up the weeks it wants.
 */
@OptIn(ExperimentalComposeUiApi::class)
class VitalityPanelsUiTest {
    private val today = LocalDate.of(2026, 12, 1)

    private fun doses(taken: Int, missed: Int) = List(taken) { DoseOutcome("T$it", DoseState.TAKEN) } + List(missed) { DoseOutcome("M$it", DoseState.NOT_TAKEN) }

    /** [n] days ending today: every day scores 100 except those [short] picks, which miss 20 of 100 doses (and log a bad habit when [bad] says so). */
    private fun days(n: Int, short: (Int) -> Boolean = { false }, bad: (Int) -> Boolean = { false }): List<DayVitality> = (0 until n).map { i ->
        val back = n - 1 - i
        val date = today.minusDays(back.toLong())
        if (short(back)) dayVitality(date, today, doses(80, 20), if (bad(back)) listOf("🍬 Sweets") else emptyList(), false)
        else dayVitality(date, today, doses(100, 0), emptyList(), false)
    }

    private class Rig(val scene: ImageComposeScene, val dev: DevMode) {
        var time = 0L
        fun settle() { repeat(6) { time += 50_000_000; scene.render(time).close() } }
        fun where(id: String): Rect? = dev.groups[id]?.bounds
    }

    private fun card(record: List<DayVitality>, selected: LocalDate = today, level: VitalityLevel = VitalityLevel.FULL, needs: List<Need> = emptyList()): Rig {
        val dev = DevMode().also { it.enabled = true }
        val scene = ImageComposeScene(width = 450, height = 2200, density = Density(1f)) {
            A2Theme {
                CompositionLocalProvider(LocalDevMode provides dev) {
                    Box(Modifier.padding(20.dp).width(410.dp)) {
                        VitalityView(record.takeLast(60), today, selected, onPick = {}, onSettings = {}, animate = false, level = level, needs = needs, record = record)
                    }
                }
            }
        }
        return Rig(scene, dev).also { it.settle() }
    }

    @Test fun theBlockAtTheTopShowsTheDaySelectedAndItChangesWhenAnotherDayIsSelected() {
        val record = days(30, short = { it == 5 }, bad = { it == 5 })
        val perfect = card(record, selected = today.minusDays(3))
        val short = card(record, selected = today.minusDays(5))
        try {
            val a = assertNotNull(perfect.where("1.15.30"), "the selected day's block")
            val b = assertNotNull(short.where("1.15.30"))
            assertTrue(b.height > a.height + 10f, "a day that lost points says more: ${a.height} dp for a perfect day, ${b.height} dp for the one with a miss and a bad habit")
            assertNotNull(perfect.where("1.15.30.2"), "the points the day banked")
            assertNull(perfect.where("1.15.30.3"), "a perfect day fell short of nothing")
            assertNotNull(short.where("1.15.30.3"), "the points the other day fell short by")
            assertNotNull(short.where("1.15.30.1"), "and the score up to that day")
            val companion = assertNotNull(short.where("1.15.1"))
            assertTrue(b.bottom <= companion.top + 1f, "the block is above the companion: the block ends at ${b.bottom}, the companion starts at ${companion.top}")
        } finally {
            perfect.scene.close()
            short.scene.close()
        }
    }

    @Test fun aDayStillToComeSaysSoAndADayBeforeTheRecordSaysThereIsNoneButNeitherHasPoints() {
        val record = days(30)
        val future = card(record, selected = today.plusDays(2))
        val old = card(record, selected = today.minusDays(200))
        try {
            assertNotNull(future.where("1.15.30"))
            assertNull(future.where("1.15.30.2"), "no points for a day that has not happened")
            assertNotNull(old.where("1.15.30"))
            assertNull(old.where("1.15.30.2"), "and none for a day before the record began")
        } finally {
            future.scene.close()
            old.scene.close()
        }
    }

    @Test fun fourTilesSitInARowInsideTheCardAndThereIsNoRankOrBlueDayOrSquaresAnyMore() {
        val r = card(days(40))
        try {
            val row = assertNotNull(r.where("1.15.31"))
            val tiles = (1..4).map { assertNotNull(r.where("1.15.31.$it"), "tile $it") }
            assertTrue(tiles.all { it.left >= row.left - 0.5f && it.right <= row.right + 0.5f })
            assertTrue(tiles.zipWithNext().all { (a, b) -> a.right <= b.left + 0.5f && kotlin.math.abs(a.top - b.top) < 0.5f })
            listOf("1.15.2", "1.15.10", "1.15.11", "1.15.17", "1.15.22", "1.15.27").forEach { assertNull(r.where(it), "$it is retired: the squares, the rank, the colour tally, the in-a-row tally, the fortnight and the period chips are gone") }
        } finally {
            r.scene.close()
        }
    }

    @Test fun theNextPanelHasNotTakenNeededAndWhatToChangeAndGrowsWithWhatIsNeeded() {
        val needs = listOf(Need(NeedKind.RECURRING, "🔁 10% Water Change — 44 days overdue", urgent = true), Need(NeedKind.VITAMINS, "💊 2 to take today: Zinc, K2", urgent = false))
        val record = days(30, short = { it % 2 == 0 }, bad = { it == 2 })
        val few = card(record, needs = needs.take(1))
        val many = card(record, needs = needs)
        try {
            listOf("1.15.32", "1.15.32.1", "1.15.32.2", "1.15.32.3").forEach { assertNotNull(many.where(it), "$it is in the panel") }
            assertTrue(many.where("1.15.32.2")!!.height > few.where("1.15.32.2")!!.height, "more things needed: a taller list")
            assertTrue(many.where("1.15.32.3")!!.height > 20f, "what to change lists the biggest losses of the week")
        } finally {
            few.scene.close()
            many.scene.close()
        }
    }

    @Test fun theTwoSmallPortraitsAreInTheCornersOfTheCompanionWhenThereIsAWeekToLookBackOnAndSomethingToChange() {
        val record = days(30, short = { it % 2 == 0 })
        val r = card(record)
        val fresh = card(days(5, short = { it == 1 }))
        try {
            val companion = assertNotNull(r.where("1.15.1"))
            val before = assertNotNull(r.where("1.15.33"), "how he was a week ago")
            val after = assertNotNull(r.where("1.15.34"), "how he could be")
            assertTrue(before.left <= companion.left + 12f && before.top <= companion.top + 12f, "the first at the top left: $before in $companion")
            assertTrue(after.right >= companion.right - 12f && after.bottom >= companion.bottom - 12f, "the second at the bottom right: $after in $companion")
            assertNull(fresh.where("1.15.33"), "five days of record: no week before to look back on")
        } finally {
            r.scene.close()
            fresh.scene.close()
        }
    }

    @Test fun aPerfectRecordHasNoFutureHimToShowAndNothingToChange() {
        val r = card(days(30))
        try {
            assertNull(r.where("1.15.34"), "nothing was lost, so nothing could be better")
            assertNotNull(r.where("1.15.32.3"), "but the panel's section says so")
        } finally {
            r.scene.close()
        }
    }
}
