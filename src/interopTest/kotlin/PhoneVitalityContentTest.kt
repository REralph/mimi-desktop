package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2.care.DoseState
import com.example.a2.ui.vitality.BonusView
import com.example.a2.ui.vitality.HabitChoice
import com.example.a2.ui.vitality.LocalVitalityRef
import com.example.a2.ui.vitality.MoreInfo
import com.example.a2.ui.vitality.SupplementLine
import com.example.a2.ui.vitality.VitalityBonusDialog
import com.example.a2.ui.vitality.VitalityHabitsDialog
import com.example.a2.ui.vitality.VitalityPointsDialog
import com.example.a2.ui.vitality.VitalityView
import com.example.a2.vitality.BonusThing
import com.example.a2.vitality.DayVitality
import com.example.a2.vitality.DoseOutcome
import com.example.a2.vitality.LowItem
import com.example.a2.vitality.LowKind
import com.example.a2.vitality.LowSection
import com.example.a2.vitality.Need
import com.example.a2.vitality.NeedKind
import com.example.a2.vitality.dosePointsOf
import com.example.a2.vitality.insightsOf
import com.example.a2.vitality.recommendationsOf
import com.example.a2.vitality.supplementNote
import com.example.a2.vitality.VITALITY_DAYS
import com.example.a2.vitality.VitalityLevel
import com.example.a2.vitality.VitalityPeriod
import com.example.a2.vitality.dayVitality
import com.example.a2desktop.theme.A2Theme
import java.io.File
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat

/**
 * The phone's Vitality card — its own files (the ui/vitality files and the vitality rules), compiled here and drawn at phone size: the 15-across squares fit the width, the buttons are where the Reference-mode numbers say, a press
 * on a square or a button reaches the card's caller, and the three pop-up windows open and answer. The rules shared with the desktop (points, needs, where I'm low) are compared with the desktop's own copies.
 */
@OptIn(ExperimentalComposeUiApi::class)
class PhoneVitalityContentTest {
    private val today = LocalDate.of(2026, 11, 26)

    private fun doses(taken: Int, missed: Int) = List(taken) { DoseOutcome("T$it", DoseState.TAKEN) } + List(missed) { DoseOutcome("M$it", DoseState.NOT_TAKEN) }

    private fun sixty(score: (Int) -> Int?, gym: (Int) -> Boolean = { false }): List<DayVitality> = (0 until VITALITY_DAYS).map { i ->
        val date = today.minusDays((VITALITY_DAYS - 1 - i).toLong())
        val s = score(i)
        if (s == null) dayVitality(date, today, listOf(DoseOutcome("S", DoseState.PRESUMED)), emptyList(), false)
        else dayVitality(date, today, doses(s, 100 - s), emptyList(), gym(i))
    }

    private val needs = listOf(
        Need(NeedKind.RECURRING, "🔁 10% Water Change — 44 days overdue", urgent = true),
        Need(NeedKind.VITAMINS, "💊 2 to take today: Zinc, K2", urgent = false),
        Need(NeedKind.BONUS, "⭐ 🧖 Sauna — any day · +10", urgent = false),
    )
    private val bonus = listOf(
        BonusView("massage", "💆", "Massage", done = false, tip = "Massage — not done yet · next in 9 weeks · +10"),
        BonusView("sauna", "🧖", "Sauna", done = true, tip = "Sauna — last done today · next any day · +10"),
    )
    private val low = listOf(
        LowSection(
            LowKind.VITAMINS, "💊", "Vitamins & supplements", "62% of doses taken",
            listOf(LowItem("Zinc", "taken 9 of 30 days (30%)", "Helps your immune system, wound and skin healing, and taste and smell — low intake can mean more colds and slower healing.")),
        ),
    )

    private class Rig(val scene: ImageComposeScene) {
        var time = 0L
        val bounds = mutableMapOf<String, Rect>()
        val picked = mutableListOf<LocalDate>()
        val bonusTicked = mutableListOf<String>()
        var help = 0
        var gear = 0
        var manage = 0
        var folds = 0
        val pointsSet = mutableListOf<Pair<String, Int>>()
        var usual = 0
        val periods = mutableListOf<VitalityPeriod>()

        fun frames(n: Int = 5): Bitmap {
            repeat(n) { time += 50_000_000; scene.render(time) }
            return Bitmap.makeFromImage(scene.render(time + 50_000_000))
        }

        fun click(at: Offset) {
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time)
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            scene.render(time + 16_000_000)
            time += 16_000_000
        }

        fun at(id: String): Rect = assertNotNull(bounds[id], "number $id is on screen (have ${bounds.keys.sorted()})")
        fun shot(name: String) = File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(frames(2).let { org.jetbrains.skia.Image.makeFromBitmap(it) }.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    /** The card on a 360 x 1900 dp phone screen with the 16 dp page margin and 12 dp card padding the phone gives it (so it is 304 dp across). */
    private fun card(
        days: List<DayVitality>, needs: List<Need>? = this.needs, low: List<LowSection>? = this.low, collapsed: Boolean = false, selected: LocalDate = today, withMore: Boolean = false, startOpen: Boolean = false, level: VitalityLevel? = null,
        // The score is read over a stretch (2026-11-30): the whole record (null = just the days), the stretch chosen.
        record: List<DayVitality>? = null, period: VitalityPeriod = VitalityPeriod.DEFAULT,
    ): Rig {
        lateinit var rig: Rig
        val scene = ImageComposeScene(width = 360, height = 1900, density = Density(1f)) {
            A2Theme {
                CompositionLocalProvider(LocalVitalityRef provides { id -> Modifier.onGloballyPositioned { rig.bounds[id] = it.boundsInRoot() } }) {
                    Box(Modifier.fillMaxSize().background(Color.Black)) {
                        // (In the app the card's Surface gives the text its colour; here the test does.)
                        CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Color(0xFFF2F2F4)) {
                        Box(Modifier.padding(16.dp).width(328.dp).background(Color(0xFF18191C)).padding(12.dp)) {
                            var open by remember { mutableStateOf(startOpen) }
                            val more = if (!withMore) null else MoreInfo(
                                supplements = days.flatMap { it.taken + it.missed }.distinct().map { SupplementLine(it, dosePointsOf(it, emptyMap()), supplementNote(it)) },
                                insights = insightsOf(days, gymKnown = true),
                                suggestions = recommendationsOf(days),
                            )
                            VitalityView(
                                days = days, today = today, selected = selected, onPick = { rig.picked += it }, onSettings = { rig.gear++ }, animate = false, collapsed = collapsed, level = level,
                                onToggle = { rig.folds++ }, onHelp = { rig.help++ }, needs = needs, low = low,
                                more = more, moreOpen = open, onToggleMore = { open = !open },
                                onPoints = { name, v -> rig.pointsSet += name to v }, onUsualPoints = { rig.usual++ },
                                bonus = bonus, onBonusTick = { rig.bonusTicked += it }, onBonusManage = { rig.manage++ },
                                record = record, period = period, onPeriod = { rig.periods += it },
                            )
                        }
                        }
                    }
                }
            }
        }
        rig = Rig(scene)
        return rig.also { it.frames() }
    }

    @Test fun theFourScoreTilesSitSideBySideAndFitTheCardsWidth() {
        val r = card(sixty(score = { i -> when (i % 4) { 0 -> 95; 1 -> 80; 2 -> 55; else -> 20 } }))
        try {
            val tiles = r.at("0.33.31")
            assertTrue(tiles.width <= 304.5f, "the tiles are no wider than the card's 304 dp: ${tiles.width}")
            assertTrue(tiles.width > 250f, "and nearly fill it: ${tiles.width}")
            val each = (1..4).map { r.at("0.33.31.$it") }
            assertTrue(each.zipWithNext().all { (a, b) -> a.right <= b.left + 0.5f && kotlin.math.abs(a.top - b.top) < 0.5f }, "four tiles in a row, in order: today, 3 days, 7 days, the longer stretch")
            r.shot("phone_vitality_card")
        } finally {
            r.scene.close()
        }
    }

    @Test fun eachButtonReachesTheCaller() {
        val r = card(sixty(score = { 100 }))
        try {
            r.click(r.at("0.33.8").center)
            r.click(r.at("0.33.4").center)
            r.click(r.at("0.33.7").center)
            r.click(r.at("0.33.13.1").center)
            r.click(r.at("0.33.13.2").center)
            r.click(r.at("0.33.13.99").center)
            assertEquals(1, r.help)
            assertEquals(1, r.gear)
            assertEquals(1, r.folds)
            assertEquals(listOf("massage", "sauna"), r.bonusTicked)
            assertEquals(1, r.manage)
        } finally {
            r.scene.close()
        }
    }

    @Test fun theDayTheCompanionTheTilesWhatIsNeededTheBonusRowAndWhereImLowAreAllThereInOrderDownTheCard() {
        val r = card(sixty(score = { 100 }))
        try {
            val title = r.at("0.33.8")
            val day = r.at("0.33.30")
            val companion = r.at("0.33.1")
            val tiles = r.at("0.33.31")
            val needed = r.at("0.33.32.2")
            val bonusRow = r.at("0.33.13")
            val lowBlock = r.at("0.33.15")
            assertTrue(title.bottom <= day.top + 1f && day.bottom <= companion.top + 1f, "the title row, then the selected day, then the companion")
            assertTrue(companion.bottom <= tiles.top + 1f && tiles.bottom <= needed.top + 1f && needed.bottom <= bonusRow.top + 1f && bonusRow.bottom <= lowBlock.top, "then the tiles, what's needed, the bonus row and where I'm low at the end")
            listOf("0.33.32.1", "0.33.32.3").forEach { assertNotNull(r.bounds[it], "$it: not taken lately and what to change are in the same panel") }
        } finally {
            r.scene.close()
        }
    }

    @Test fun foldedDownTheCardIsJustItsTitleRow() {
        val open = card(sixty(score = { 100 }))
        val folded = card(sixty(score = { 100 }), collapsed = true)
        try {
            assertTrue(folded.bounds["0.33.31"] == null && folded.bounds["0.33.32.2"] == null && folded.bounds["0.33.15"] == null, "no tiles, needs or low section while folded")
            assertNotNull(folded.bounds["0.33.7"], "but the arrow to open it again")
            assertTrue(open.bounds["0.33.31"] != null)
        } finally {
            open.scene.close()
            folded.scene.close()
        }
    }

    // ---- the tally and More information ----

    /** Fourteen days, the last week missing the zinc, so there is something to say. */
    private fun fortnight(): List<DayVitality> = (13 downTo 0).map { back ->
        val outcomes = if (back < 7) listOf(DoseOutcome("Creatine", DoseState.TAKEN), DoseOutcome("Zinc", DoseState.NOT_TAKEN)) else listOf(DoseOutcome("Creatine", DoseState.TAKEN), DoseOutcome("Zinc", DoseState.TAKEN))
        dayVitality(today.minusDays(back.toLong()), today, outcomes, emptyList(), false, dosePoints = outcomes.associate { it.name to dosePointsOf(it.name, emptyMap()) })
    }

    @Test fun moreInformationIsLastAndClosedAndTheNextPanelIsAboveIt() {
        val r = card(fortnight(), withMore = true)
        try {
            val needed = r.at("0.33.32.2")
            val low = r.at("0.33.15")
            val more = r.at("0.33.16")
            assertTrue(needed.bottom <= low.top + 1f, "what's needed comes before where I'm low")
            assertTrue(low.bottom <= more.top + 1f, "More information comes last")
            assertTrue(needed.width <= 304.5f && more.width <= 304.5f, "both fit the card's 304 dp: ${needed.width}, ${more.width}")
            assertTrue(r.bounds["0.33.16.1"] == null, "and nothing is under it until it is opened")
            r.shot("phone_vitality_tally_closed")
        } finally {
            r.scene.close()
        }
    }

    @Test fun pressingMoreInformationOpensTheNotesWithPointsButtonsAndPressingItAgainClosesThem() {
        val r = card(fortnight(), withMore = true)
        try {
            r.click(r.at("0.33.16").center)
            r.frames(4)
            val first = r.at("0.33.16.1")
            assertTrue(first.width <= 304.5f, "the notes fit the card's width: ${first.width}")
            r.click(r.at("0.33.16.1.2").center) // + on the first supplement
            r.click(r.at("0.33.16.1.1").center) // − on it
            assertEquals(2, r.pointsSet.size)
            assertEquals(dosePointsOf(r.pointsSet[0].first, emptyMap()) + 1, r.pointsSet[0].second)
            assertEquals(dosePointsOf(r.pointsSet[1].first, emptyMap()) - 1, r.pointsSet[1].second)
            r.click(r.at("0.33.16.99").center)
            assertEquals(1, r.usual)
            r.shot("phone_vitality_more_open")
            val bar = r.at("0.33.16").center
            r.bounds.clear() // positions are only reported when they change, so forget the old ones and see what is still there
            r.click(bar)
            r.frames(4)
            assertTrue(r.bounds["0.33.16.1"] == null, "closed again: nothing under the bar")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theNotesAreLeftOutWhenTheCallerGivesNone() {
        val r = card(fortnight())
        try {
            assertTrue(r.bounds["0.33.16"] == null, "the card without them is as it was")
        } finally {
            r.scene.close()
        }
    }

    // ---- the windows ----

    private fun window(content: @androidx.compose.runtime.Composable () -> Unit): Rig {
        lateinit var rig: Rig
        val scene = ImageComposeScene(width = 360, height = 780, density = Density(1f)) {
            A2Theme { CompositionLocalProvider(LocalVitalityRef provides { id -> Modifier.onGloballyPositioned { rig.bounds[id] = it.boundsInRoot() } }) { content() } }
        }
        rig = Rig(scene)
        return rig.also { it.frames(8) }
    }

    @Test fun thePointsWindowOpensAndCloses() {
        var closed = 0
        val r = window { VitalityPointsDialog(onClose = { closed++ }) }
        try {
            assertTrue(r.at("0.33.9").height > 200f)
            r.shot("phone_vitality_points_window")
            r.click(r.at("0.33.9.100").center)
            assertEquals(1, closed)
        } finally {
            r.scene.close()
        }
    }

    @Test fun theBonusWindowChangesHowOftenAndAddsAndTakesAway() {
        val things = listOf(BonusThing("massage", "Massage", "💆", everyMonths = 2), BonusThing("sauna", "Sauna", "🧖"))
        val calls = mutableListOf<String>()
        val r = window { VitalityBonusDialog(things, onSetEvery = { id, m -> calls += "$id=$m" }, onRemove = { calls += "remove $it" }, onAdd = { n, e -> calls += "add $n $e"; true }, onClose = {}) }
        try {
            r.click(r.at("0.33.14.1.2").center)
            r.click(r.at("0.33.14.1.1").center)
            r.click(r.at("0.33.14.2.1").center)
            r.click(r.at("0.33.14.1.3").center)
            assertEquals(listOf("massage=3", "massage=1", "remove massage"), calls, "+ and − on the massage, nothing for − on the sauna (it is already any day), then ✕")
            assertNotNull(r.bounds["0.33.14.90"], "the row to add another")
            r.shot("phone_vitality_bonus_window")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theHabitsWindowGivesEachHabitItsPointsAndGoesBackToTheDefault() {
        val calls = mutableListOf<String>()
        val r = window {
            VitalityHabitsDialog(
                habits = listOf(HabitChoice(2, "🍕", "Takeaway", -15), HabitChoice(3, "🍬", "Sweets", 0)),
                onPoints = { id, signed -> calls += "$id=$signed" }, onUseDefault = { calls += "default" }, onClose = {},
            )
        }
        try {
            r.click(r.at("0.33.5.2.2").center) // + on the sweets: 0 to 1
            r.click(r.at("0.33.5.1.1").center) // − on the takeaway: −15 to −16
            r.click(r.at("0.33.5.99").center)
            assertEquals(listOf("3=1", "2=-16", "default"), calls)
            r.shot("phone_vitality_habit_points_window")
        } finally {
            r.scene.close()
        }
    }

    // ---- the three sizes (2026-11-26) ----

    @Test fun theSimpleFrontHasTheDayTheCompanionTheTilesWhatHeSaysAndWhatToDoNext() {
        val r = card(sixty(score = { 80 }), withMore = true, level = VitalityLevel.SUMMARY)
        try {
            listOf("0.33.30", "0.33.1", "0.33.31", "0.33.6", "0.33.32.1", "0.33.32.2", "0.33.32.3").forEach { assertNotNull(r.bounds[it], "$it is on the front (have ${r.bounds.keys.sorted()})") }
            listOf("0.33.13", "0.33.15", "0.33.16", "0.33.27").forEach { assertTrue(r.bounds[it] == null, "$it is behind \"More\", in the full card only") }
            r.shot("phone_vitality_summary")
        } finally {
            r.scene.close()
        }
    }

    @Test fun oneRowIsTheTitleLineAndTheFullCardHasEverything() {
        val one = card(sixty(score = { 80 }), level = VitalityLevel.ONE_ROW)
        val full = card(sixty(score = { 80 }), withMore = true, level = VitalityLevel.FULL)
        try {
            listOf("0.33.1", "0.33.30", "0.33.31", "0.33.32").forEach { assertTrue(one.bounds[it] == null, "$it is not in the one-row card") }
            listOf("0.33.1", "0.33.30", "0.33.31", "0.33.32", "0.33.27", "0.33.13").forEach { assertNotNull(full.bounds[it], "$it is in the full card") }
        } finally {
            one.scene.close()
            full.scene.close()
        }
    }

    @Test fun theSettingsWindowOffersTheThreeSizesAndTellsTheCallerWhichWasChosen() {
        val chosen = mutableListOf<VitalityLevel>()
        val r = window {
            VitalityHabitsDialog(
                habits = listOf(HabitChoice(2, "🍕", "Takeaway", -15)),
                onPoints = { _, _ -> }, onUseDefault = {}, onClose = {},
                level = VitalityLevel.FULL, onLevel = { chosen += it },
            )
        }
        try {
            listOf("0.33.5.91", "0.33.5.92", "0.33.5.93").forEach { assertNotNull(r.bounds[it], "$it (have ${r.bounds.keys.sorted()})") }
            r.click(r.at("0.33.5.92").center)
            r.click(r.at("0.33.5.91").center)
            assertEquals(listOf(VitalityLevel.SUMMARY, VitalityLevel.ONE_ROW), chosen, "the chips say which size the card should open as")
            r.shot("phone_vitality_settings_window")
        } finally {
            r.scene.close()
        }
    }

    // ---- the cheer ----

    private fun fortnightWith(todayTaken: Int): List<DayVitality> = (13 downTo 0).map { back ->
        val date = today.minusDays(back.toLong())
        if (back == 0) dayVitality(date, today, doses(todayTaken, 10 - todayTaken), emptyList(), false) else dayVitality(date, today, doses(5, 5), emptyList(), false)
    }

    private class CheerRig(val rig: Rig, val days: androidx.compose.runtime.MutableState<List<DayVitality>>)

    private fun cheerRig(start: List<DayVitality>): CheerRig {
        lateinit var rig: Rig
        val state = androidx.compose.runtime.mutableStateOf(start)
        val scene = ImageComposeScene(width = 360, height = 700, density = Density(1f)) {
            A2Theme {
                CompositionLocalProvider(LocalVitalityRef provides { id -> Modifier.onGloballyPositioned { rig.bounds[id] = it.boundsInRoot() } }) {
                    Box(Modifier.fillMaxSize().background(Color.Black)) {
                        CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Color(0xFFF2F2F4)) {
                            Box(Modifier.padding(16.dp).width(328.dp).background(Color(0xFF18191C)).padding(12.dp)) {
                                VitalityView(days = state.value, today = today, selected = today, onPick = {}, onSettings = {}, animate = false)
                            }
                        }
                    }
                }
            }
        }
        rig = Rig(scene)
        return CheerRig(rig, state).also { it.rig.frames(6) }
    }

    private fun differing(a: Bitmap, b: Bitmap, box: Rect): Int {
        var n = 0
        for (y in box.top.toInt() until box.bottom.toInt()) for (x in box.left.toInt() until box.right.toInt()) if (a.getColor(x, y) != b.getColor(x, y)) n++
        return n
    }

    @Test fun aTickThatLiftsTheScoreMakesTheCompanionCheerForAMomentAndThenItIsStillAgain() {
        val moving = cheerRig(fortnightWith(5))
        val control = cheerRig(fortnightWith(10))
        try {
            moving.days.value = fortnightWith(10)
            moving.rig.frames(2)
            control.rig.frames(2)
            val box = moving.rig.at("0.33.1")
            assertTrue(differing(moving.rig.frames(1), control.rig.frames(1), box) > 150, "the cheer is on the companion while it lasts")
            moving.rig.frames(30)
            control.rig.frames(30)
            assertEquals(0, differing(moving.rig.frames(1), control.rig.frames(1), box), "and when it is over it is exactly as the one that never cheered")
        } finally {
            moving.rig.scene.close()
            control.rig.scene.close()
        }
    }

    private fun greenShift(a: Bitmap, b: Bitmap, box: Rect): Long {
        var sum = 0L
        for (y in box.top.toInt() until box.bottom.toInt()) for (x in box.left.toInt() until box.right.toInt()) {
            val ca = a.getColor(x, y)
            val cb = b.getColor(x, y)
            sum += ((ca shr 8 and 0xFF) - (ca shr 16 and 0xFF)) - ((cb shr 8 and 0xFF) - (cb shr 16 and 0xFF))
        }
        return sum
    }

    @Test fun theCheerIsALightOfGreenAndBlueAndTheDroopIsNot() {
        val up = cheerRig(fortnightWith(5)); val upControl = cheerRig(fortnightWith(10))
        val down = cheerRig(fortnightWith(10)); val downControl = cheerRig(fortnightWith(5))
        try {
            up.days.value = fortnightWith(10); down.days.value = fortnightWith(5)
            listOf(up, upControl, down, downControl).forEach { it.rig.frames(2) }
            val cheerShift = greenShift(up.rig.frames(1), upControl.rig.frames(1), up.rig.at("0.33.1"))
            val droopShift = greenShift(down.rig.frames(1), downControl.rig.frames(1), down.rig.at("0.33.1"))
            assertTrue(cheerShift > 15_000, "the cheer is green: $cheerShift (the droop's: $droopShift)")
            assertTrue(droopShift < 5_000, "and the droop is not: $droopShift against $cheerShift")
        } finally {
            listOf(up, upControl, down, downControl).forEach { it.rig.scene.close() }
        }
    }

    @Test fun theTrendTheCoachLineAndTheGoodHabitsLineAreOnTheCardWhenThereIsSomethingToSay() {
        val days = (13 downTo 0).map { back ->
            val date = today.minusDays(back.toLong())
            val outcomes = if (back == 0) listOf(DoseOutcome("Zinc", DoseState.PLANNED), DoseOutcome("D3", DoseState.TAKEN)) else if (back < 7) doses(9, 1) else doses(5, 5)
            dayVitality(date, today, outcomes, emptyList(), false, dosePoints = if (back == 0) mapOf("Zinc" to 4, "D3" to 5) else emptyMap(), goodHabits = if (back == 1) listOf("📖 Reading") else emptyList(), habitPoints = mapOf("📖 Reading" to 5))
        }
        val r = card(days)
        try {
            assertNotNull(r.bounds["0.33.18"], "the trend: this week against the last")
            assertNotNull(r.bounds["0.33.19"], "the coach line: what would help most now")
            assertNotNull(r.bounds["0.33.20"], "and the good habits this week")
            r.shot("phone_vitality_trend_coach")
        } finally {
            r.scene.close()
        }
    }

    // ---- the score, out of what the stretch could have given (2026-11-30) ----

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

    @Test fun theTilesAndTheMoodAreInTheSummaryAndTheFullCardButTheWhereThePointsGoListIsInTheFullCardOnly() {
        val days = sixty(score = { 80 })
        fun groups(level: VitalityLevel): Map<String, Boolean> {
            val r = card(days, level = level)
            try { return listOf("0.33.31", "0.33.25", "0.33.26", "0.33.27").associateWith { r.bounds[it] != null } } finally { r.scene.close() }
        }
        assertTrue(groups(VitalityLevel.ONE_ROW).values.none { it }, "folded to one row there is only the title line")
        assertTrue(groups(VitalityLevel.SUMMARY).filterKeys { it != "0.33.27" }.values.all { it } && groups(VitalityLevel.SUMMARY)["0.33.27"] == false, "the summary: the tiles and the mood, not the lists")
        assertTrue(groups(VitalityLevel.FULL).values.all { it }, "everything in the full card")
    }

    @Test fun theTilesAreReadOutOfWhatEachStretchCouldHaveGivenAndTheFourthGoesThroughTheLongerOnes() {
        val record = days(120, 80)
        val r = card(record.takeLast(VITALITY_DAYS), record = record, period = VitalityPeriod.WEEK)
        try {
            (1..4).forEach { assertNotNull(r.bounds["0.33.31.$it"], "tile $it") }
            r.click(r.at("0.33.31.4").center)
            assertEquals(listOf(VitalityPeriod.THREE_MONTHS), r.periods, "the fourth tile starts on a month, so pressing it asks for 3 months")
            r.click(r.at("0.33.31.1").center)
            assertEquals(1, r.periods.size, "the first three tiles are only read, they ask for nothing")
        } finally {
            r.scene.close()
        }
    }

    @Test fun withNothingRecordedTheTilesAreStillThere() {
        val r = card(sixty(score = { null }))
        try {
            (1..4).forEach { assertNotNull(r.bounds["0.33.31.$it"], "tile $it is on the card (it says there is no record)") }
        } finally {
            r.scene.close()
        }
    }

    @Test fun theTrailGrowsFainterTheFurtherBackADayIsAndTodayIsTheStrongest() {
        val r = card(sixty(score = { 96 })) // the same face on every day, so only the fading differs
        try {
            val bmp = r.frames(2)
            val trail = r.at("0.33.25")
            val w = trail.width / 7f
            val ink = (0 until 7).map { i -> bmp.colourIn(Rect(trail.left + i * w, trail.top, trail.left + (i + 1) * w, trail.top + 30f)) }
            assertTrue(ink.zipWithNext().all { (a, b) -> a < b }, "each day is a little more visible than the one before it: $ink")
            assertTrue(ink.first() > 5.0, "but the oldest can still be seen: $ink")
            assertTrue(trail.width <= 304.5f && r.at("0.33.26").width <= 304.5f, "the trail and the ladder fit the card's 304 dp")
        } finally {
            r.scene.close()
        }
    }

    @Test fun hisOwnRungOfTheLadderIsRingedAndTheOthersAreNot() {
        val r = card(sixty(score = { 60 })) // an average of 60: the fourth rung from the worst (Steady)
        try {
            val bmp = r.frames(2)
            val ladder = r.at("0.33.26")
            val w = ladder.width / 6f
            fun ringAt(rung: Int): Float = (0..2).maxOf { dy -> hsb(bmp.getColor((ladder.left + (rung + 0.5f) * w).toInt(), ladder.top.toInt() + dy)).let { it[1] * it[2] } }
            val own = ringAt(3)
            assertTrue(own > 0.2f, "the ring is drawn round the rung of the mood he is in: $own")
            listOf(0, 1, 2, 4, 5).forEach { assertTrue(ringAt(it) < own / 2f, "rung $it has no ring: ${ringAt(it)} against $own") }
        } finally {
            r.scene.close()
        }
    }

    @Test fun theLosingListIsShortWhenNothingWasMissedAndLongerWhenThingsWere() {
        val clean = card(sixty(score = { 100 }))
        val messy = card(sixty(score = { 70 }))
        try {
            assertNotNull(clean.bounds["0.33.27.1"], "the list of what was gained")
            assertNotNull(clean.bounds["0.33.27.2"], "and of what was lost")
            assertTrue(messy.at("0.33.27.2").height > clean.at("0.33.27.2").height + 40f, "missed doses are listed under Losing: ${clean.at("0.33.27.2").height} against ${messy.at("0.33.27.2").height}")
            assertTrue(clean.bounds["0.33.27.3"] == null, "every dose of today is taken, so nothing is left to earn and that list is not drawn")
            assertTrue((clean.bounds["0.33.27.4"]?.width ?: 0f) > 120f && (messy.bounds["0.33.27.4"]?.width ?: 0f) > 120f, "and a line under the lists adds the week up")
            val moves = messy.at("0.33.27")
            assertTrue(moves.width <= 304.5f, "the lists fit the card: ${moves.width}")
            assertTrue(messy.at("0.33.32.2").top >= moves.bottom - 1f, "where the points go comes before what is needed")
            messy.shot("phone_vitality_where_the_points_go")
        } finally {
            clean.scene.close()
            messy.scene.close()
        }
    }

    @Test fun theSelectedDayBlockAddsUpTheScoreUpToAnyDayThatHasARecordAndSaysNothingForOneThatHasNot() {
        val withRecord = card(sixty(score = { 80 }))
        val withoutRecord = card(sixty(score = { i -> if (i < 30) null else 80 }), selected = today.minusDays(40))
        try {
            assertNotNull(withRecord.bounds["0.33.30.1"], "the score up to the day shown")
            assertTrue(withRecord.at("0.33.30.1").width > 100f)
            assertTrue(withoutRecord.bounds["0.33.30.1"] == null, "a day with no record has no running score")
            assertNotNull(withoutRecord.bounds["0.33.30"], "though the day block itself is there")
        } finally {
            withRecord.scene.close()
            withoutRecord.scene.close()
        }
    }

    @Test fun nothingIsWrittenAsAPercentage() {
        listOf("ui/vitality/VitalityContent.kt", "ui/vitality/VitalityPanels.kt", "ui/vitality/VitalityPointsDialog.kt", "vitality/Vitality.kt", "vitality/VitalityScore.kt", "vitality/VitalityProjection.kt").forEach { path ->
            val lines = File("build/phone-link/com/example/a2/$path").readLines().filterNot { it.trimStart().let { t -> t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") } }
            lines.forEachIndexed { i, line ->
                assertTrue(!Regex("""\$\{?\w+\}?%""").containsMatchIn(line), "$path line ${i + 1} writes a number as a percentage: ${line.trim()}")
                assertTrue(!line.contains("% and over") && !line.contains("%+"), "$path line ${i + 1}: ${line.trim()}")
            }
        }
    }

    // ---- the rules the two apps share ----

    private fun normalised(path: String): String = File(path).readText().replace("\r\n", "\n").lines()
        .filter { !it.startsWith("package ") && !it.startsWith("import ") }.joinToString("\n").trim()

    @Test fun theNewPanelsAreTheDesktopsOwnDrawingWordForWord() {
        assertEquals(
            normalised("src/main/kotlin/com/example/a2desktop/ui/VitalityPanels.kt").replace("NeonGreen", "NEON"),
            normalised("build/phone-link/com/example/a2/ui/vitality/VitalityPanels.kt").replace("NeonGreen", "NEON"),
            "VitalityPanels.kt differs between the desktop and the phone",
        )
    }

    @Test fun thePointsTheNeededListAndWhereImLowAreTheDesktopsOwnRulesWordForWord() {
        val desktop = "src/main/kotlin/com/example/a2desktop/logic"
        val phone = "build/phone-link/com/example/a2/vitality"
        listOf("VitalityPoints.kt", "Bonus.kt", "LowSpots.kt", "VitalityInsights.kt", "VitalityScore.kt", "Escalation.kt", "VitalityProjection.kt").forEach { name ->
            assertEquals(normalised("$desktop/$name"), normalised("$phone/$name"), "$name differs between the desktop and the phone")
        }
    }
}
