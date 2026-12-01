package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.DoseOutcome
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.VITALITY_DAYS
import com.example.a2desktop.logic.VitalityBand
import com.example.a2desktop.logic.LowItem
import com.example.a2desktop.logic.LowKind
import com.example.a2desktop.logic.LowSection
import com.example.a2desktop.logic.Need
import com.example.a2desktop.logic.NeedKind
import com.example.a2desktop.data.VitalityStore
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.COMPANION_DP
import com.example.a2desktop.ui.CompanionEmoji
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.LocalDevMode
import com.example.a2desktop.ui.BonusView
import com.example.a2desktop.ui.VitalityBonusDialog
import com.example.a2desktop.ui.VitalityPointsDialog
import com.example.a2desktop.ui.VitalityView
import java.io.File
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * What the Vitality card looks like: the title row, the points window, what is needed, the bonus things, where I'm low, and the companion — its glow, its ring, its cracks,
 * its power-up bolt and its motion. The card is drawn from days handed to it, so each test makes up the week it wants. Pictures are saved in build/test-shots.
 * (2026-12-01: the 60 squares, the rank line and the colour tally are gone from the card; the day selected, the score tiles and "what to do next" are tested in VitalityPanelsUiTest.)
 */
@OptIn(ExperimentalComposeUiApi::class)
class VitalityUiTest {
    private val today = LocalDate.of(2026, 11, 25)

    private fun doses(taken: Int = 0, missed: Int = 0, planned: Int = 0, presumed: Int = 0) =
        List(taken) { DoseOutcome("T$it", DoseState.TAKEN) } + List(missed) { DoseOutcome("M$it", DoseState.NOT_TAKEN) } +
            List(planned) { DoseOutcome("P$it", DoseState.PLANNED) } + List(presumed) { DoseOutcome("S$it", DoseState.PRESUMED) }

    /** A day [back] days ago scoring exactly [score] (100 doses, [score] of them taken); null makes a day with no record. */
    private fun day(back: Int, score: Int?, gym: Boolean = false, bad: List<String> = emptyList()): DayVitality {
        val date = today.minusDays(back.toLong())
        return if (score == null) dayVitality(date, today, doses(presumed = 4), emptyList(), false)
        else dayVitality(date, today, doses(taken = score, missed = 100 - score), bad, gym)
    }

    /** Sixty days, oldest first, with [score] choosing each one's score by its index (0 = oldest). */
    private fun sixty(score: (Int) -> Int?, gym: (Int) -> Boolean = { false }, bad: (Int) -> List<String> = { emptyList() }): List<DayVitality> =
        (0 until VITALITY_DAYS).map { i -> day(VITALITY_DAYS - 1 - i, score(i), gym(i), bad(i)) }

    private class Rig(val scene: ImageComposeScene, val dev: DevMode) {
        var time = 0L
        val picked = mutableListOf<LocalDate>()
        var settingsPressed = 0
        var helpPressed = 0
        val bonusTicked = mutableListOf<String>()
        var bonusManage = 0

        fun settle(frames: Int = 6): Image {
            var image: Image? = null
            repeat(frames) {
                time += 50_000_000
                image = scene.render(time)
            }
            return image!!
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

        fun hover(at: Offset) {
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
        }

        fun group(id: String): Rect = assertNotNull(dev.groups[id], "group $id is on screen").bounds
    }

    private fun card(days: List<DayVitality>, selected: LocalDate = today, animate: Boolean = false, height: Int = 1500, startFolded: Boolean = false, needs: List<Need>? = null, bonus: List<BonusView> = emptyList(), low: List<LowSection>? = null, lowNote: String? = null, height2: Int = height): Rig {
        val dev = DevMode().also { it.enabled = true }
        lateinit var rig: Rig
        val scene = ImageComposeScene(width = 450, height = height, density = Density(1f)) {
            A2Theme {
                CompositionLocalProvider(LocalDevMode provides dev) {
                    var folded by remember { mutableStateOf(startFolded) }
                    Box(Modifier.padding(20.dp).width(410.dp)) {
                        VitalityView(days, today, selected, onPick = { rig.picked += it }, onSettings = { rig.settingsPressed++ }, onHelp = { rig.helpPressed++ }, animate = animate, collapsed = folded, onToggle = { folded = !folded }, needs = needs, low = low, lowNote = lowNote, bonus = bonus, onBonusTick = { rig.bonusTicked += it }, onBonusManage = { rig.bonusManage++ })
                    }
                }
            }
        }
        rig = Rig(scene, dev)
        return rig.also { it.settle() }
    }

    private fun Bitmap.rgb(x: Float, y: Float): Triple<Int, Int, Int> {
        val c = getColor(x.toInt(), y.toInt())
        return Triple((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)
    }

    private fun Rig.bitmap(): Bitmap = Bitmap.makeFromImage(settle())

    private fun Rig.shot(name: String) {
        val data = settle(2).encodeToData(EncodedImageFormat.PNG) ?: return
        File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(data.bytes)
    }

    private fun near(actual: Triple<Int, Int, Int>, r: Int, g: Int, b: Int, tolerance: Int = 8) =
        kotlin.math.abs(actual.first - r) <= tolerance && kotlin.math.abs(actual.second - g) <= tolerance && kotlin.math.abs(actual.third - b) <= tolerance

    @Test fun theArrowFoldsTheCardDownToOneLineAndOpensItAgain() {
        val r = card(sixty(score = { 100 }))
        try {
            val open = r.group("1.15").height
            assertTrue(open > 300f, "open, the card holds the companion and the figures ($open dp)")
            r.click(r.group("1.15.7").center)
            r.settle()
            assertTrue(r.dev.groups["1.15.31"] == null && r.dev.groups["1.15.1"] == null, "folded, the score tiles and the companion are gone")
            val folded = r.group("1.15").height
            assertTrue(folded < 90f && folded < open / 3f, "folded it is one line high: $folded dp against $open dp")
            assertNotNull(r.dev.groups["1.15.7"], "and the arrow is still there to open it")
            r.click(r.group("1.15.7").center)
            r.settle()
            assertEquals(open, r.group("1.15").height, 0.5f, "opened again it is the same size")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theGearOpensTheChoiceOfBadHabits() {
        val r = card(sixty(score = { 100 }))
        try {
            r.click(r.group("1.15.4").center)
            assertEquals(1, r.settingsPressed)
        } finally {
            r.scene.close()
        }
    }

    // ---- the points: the ? window ----

    @Test fun theQuestionMarkInTheTitleAsksHowPointsWork() {
        val r = card(sixty(score = { 100 }))
        try {
            val help = r.group("1.15.8")
            val gear = r.group("1.15.4")
            val fold = r.group("1.15.7")
            assertTrue(help.left > gear.right && help.left > fold.right, "the ? sits after the fold arrow and the gear")
            assertEquals(gear.top, help.top, 0.5f, "on the same line")
            r.click(help.center)
            assertEquals(1, r.helpPressed)
            assertEquals(0, r.settingsPressed, "and is not the gear")
        } finally {
            r.scene.close()
        }
    }

    @Test fun thePointsWindowOpensWithEveryWeightAndClosesWithItsButton() {
        val dev = DevMode().also { it.enabled = true }
        var closed = 0
        val scene = ImageComposeScene(width = 900, height = 800, density = Density(1f)) {
            A2Theme { CompositionLocalProvider(LocalDevMode provides dev) { VitalityPointsDialog(onClose = { closed++ }) } }
        }
        val r = Rig(scene, dev)
        try {
            r.settle(8)
            val window = r.group("1.15.9")
            assertTrue(window.width > 200f && window.height > 200f, "a real window: $window")
            r.shot("vitality_points_window")
            r.click(r.group("1.15.9.100").center)
            assertEquals(1, closed, "Close closes it")
        } finally {
            scene.close()
        }
    }

    // ---- where I'm low ----

    private val sampleLow = listOf(
        LowSection(
            LowKind.VITAMINS, "💊", "Vitamins & supplements", "62% of doses taken",
            listOf(
                LowItem("Zinc", "taken 9 of 30 days (30%)", "Helps your immune system, wound and skin healing, and taste and smell — low intake can mean more colds and slower healing."),
                LowItem("Vitamin K2", "taken 10 of 30 days (33%)", "Helps put calcium into your bones rather than your arteries — low intake over years may weaken bones and affect blood vessels."),
            ),
        ),
        LowSection(LowKind.UPKEEP, "🔁", "Upkeep", "1 overdue", listOf(LowItem("10% Water Change", "45 days overdue", "Waste builds up in the water, which stresses whatever lives in it and encourages algae."))),
    )

    @Test fun whereImLowListsEachSectionAndHowItCanAffectYouAtTheEndOfTheCardAndGrowsWithWhatIsLow() {
        val none = card(sixty(score = { 100 }), low = emptyList(), height = 1500)
        val some = card(sixty(score = { 100 }), low = sampleLow.take(1), height = 1500)
        val both = card(sixty(score = { 100 }), low = sampleLow, lowNote = "The gym and the habits come from the phone, whose last data is 8 days old — so they can't be judged yet.", height = 1500)
        try {
            val block = both.group("1.15.15")
            assertTrue(block.top >= both.group("1.15.31").bottom, "under the score tiles")
            assertTrue(block.bottom <= both.group("1.15").bottom, "inside the card")
            assertTrue(both.group("1.15.15").height > some.group("1.15.15").height, "another low section: a taller list")
            assertTrue(some.group("1.15.15").height > none.group("1.15.15").height, "something low: taller than 'nothing is running low'")
            both.shot("vitality_card_where_im_low")
        } finally {
            listOf(none, some, both).forEach { it.scene.close() }
        }
    }

    @Test fun theLowSectionsAreTitledInRedAndNotShownWhenTheCardIsNotGivenAny() {
        val r = card(sixty(score = { 100 }), low = sampleLow, height = 1500)
        val without = card(sixty(score = { 100 }), height = 1500)
        try {
            val block = r.group("1.15.15")
            val bmp = r.bitmap()
            var red = 0
            for (y in block.top.toInt() until block.bottom.toInt()) for (x in block.left.toInt() until block.right.toInt()) {
                val (rr, gg, bb) = bmp.rgb(x.toFloat(), y.toFloat())
                if (rr > 200 && gg < 120 && bb < 120) red++
            }
            assertTrue(red > 40, "the section titles are in red ($red pixels)")
            assertTrue(without.dev.groups["1.15.15"] == null, "an older caller that passes nothing sees no such block")
        } finally {
            r.scene.close()
            without.scene.close()
        }
    }

    // ---- what is needed and the bonus things ----

    private val sampleNeeds = listOf(
        Need(NeedKind.RECURRING, "🔁 10% Water Change — 44 days overdue", urgent = true),
        Need(NeedKind.VITAMINS, "💊 2 to take today: Zinc, K2", urgent = false),
        Need(NeedKind.BONUS, "⭐ 🧖 Sauna — any day · +10", urgent = false),
    )
    private val sampleBonus = listOf(
        BonusView("massage", "💆", "Massage", done = false, tip = "Massage — not done yet · next in 9 weeks · +10"),
        BonusView("sauna", "🧖", "Sauna", done = true, tip = "Sauna — last done today · next any day · +10"),
    )

    @Test fun theNeededListSitsUnderTheCompanionAndAboveTheBonusRowAndGrowsWithWhatIsNeeded() {
        val few = card(sixty(score = { 100 }), needs = listOf(sampleNeeds[0]), bonus = sampleBonus)
        val many = card(sixty(score = { 100 }), needs = sampleNeeds, bonus = sampleBonus)
        val none = card(sixty(score = { 100 }), needs = emptyList(), bonus = sampleBonus)
        try {
            val block = many.group("1.15.32.2")
            assertTrue(block.top >= many.group("1.15.1").bottom - 1f, "under the companion")
            assertTrue(block.bottom <= many.group("1.15.13").top + 1f, "above the bonus row")
            assertTrue(many.group("1.15.32.2").height > few.group("1.15.32.2").height, "more things needed: a taller list")
            assertTrue(few.group("1.15.32.2").height > none.group("1.15.32.2").height || none.group("1.15.32.2").height > 0f, "even nothing needed says so")
            many.shot("vitality_card_needed_and_bonus")
        } finally {
            listOf(few, many, none).forEach { it.scene.close() }
        }
    }

    @Test fun anUrgentNeedIsRedAndABonusOnOfferIsGold() {
        val r = card(sixty(score = { 100 }), needs = sampleNeeds)
        try {
            val block = r.group("1.15.32.2")
            val bmp = r.bitmap()
            var red = 0
            var gold = 0
            for (y in block.top.toInt() until block.bottom.toInt()) for (x in block.left.toInt() until block.right.toInt()) {
                val (rr, gg, bb) = bmp.rgb(x.toFloat(), y.toFloat())
                if (rr > 200 && gg < 120 && bb < 120) red++
                if (rr > 200 && gg > 170 && bb < 110) gold++
            }
            assertTrue(red > 20, "the overdue line is in red ($red pixels)")
            assertTrue(gold > 20, "the bonus line is in gold ($gold pixels)")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theBonusButtonsTickAndTheirPencilOpensTheWindow() {
        val r = card(sixty(score = { 100 }), needs = emptyList(), bonus = sampleBonus)
        try {
            val massage = r.group("1.15.13.1")
            val sauna = r.group("1.15.13.2")
            assertTrue(sauna.left > massage.right, "side by side in the order given")
            r.click(massage.center)
            r.click(sauna.center)
            assertEquals(listOf("massage", "sauna"), r.bonusTicked, "each press names its own bonus thing")
            r.click(r.group("1.15.13.99").center)
            assertEquals(1, r.bonusManage)
            // The done one is lit in gold, the other is plain.
            val bmp = r.bitmap()
            val lit = bmp.rgb(sauna.left + 1.5f, sauna.center.y)
            val plain = bmp.rgb(massage.left + 1.5f, massage.center.y)
            assertTrue(lit.first > 150 && lit.second > 120 && lit.third < 120, "the sauna's edge is gold: $lit")
            assertTrue(plain.first < 120, "the massage's is not: $plain")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theBonusWindowChangesHowOftenAndAddsAndTakesAway() {
        val vitality = VitalityStore(null).also { it.seedStarters(today) }
        val dev = DevMode().also { it.enabled = true }
        val scene = ImageComposeScene(width = 900, height = 800, density = Density(1f)) {
            A2Theme { CompositionLocalProvider(LocalDevMode provides dev) { VitalityBonusDialog(vitality, today, onClose = {}) } }
        }
        val r = Rig(scene, dev)
        try {
            r.settle(8)
            assertTrue(r.group("1.15.14").width > 200f, "the window is open")
            assertEquals(2, vitality.bonus.first { it.id == "massage" }.everyMonths)
            r.click(r.group("1.15.14.1.2").center) // + on the massage
            assertEquals(3, vitality.bonus.first { it.id == "massage" }.everyMonths)
            r.click(r.group("1.15.14.1.1").center) // −
            r.click(r.group("1.15.14.1.1").center) // −
            assertEquals(1, vitality.bonus.first { it.id == "massage" }.everyMonths)
            r.click(r.group("1.15.14.2.1").center) // − on the sauna, which has no schedule: nothing happens
            assertEquals(0, vitality.bonus.first { it.id == "sauna" }.everyMonths)
            r.shot("vitality_bonus_window")
            r.click(r.group("1.15.14.1.3").center) // ✕ on the massage
            assertEquals(listOf("sauna"), vitality.bonus.map { it.id })
            r.settle(4)
            assertTrue(r.group("1.15.14.90").width > 200f, "the row to add another is there")
        } finally {
            scene.close()
        }
    }

    // ---- the companion ----

    private class CompanionRig(val scene: ImageComposeScene) {
        var time = 0L
        fun draw(seconds: Float = 0f): Bitmap {
            time = (seconds * 1_000_000_000L).toLong()
            repeat(2) { scene.render(time) }
            return Bitmap.makeFromImage(scene.render(time + 1))
        }
    }

    /** The companion alone on black, in a 200 dp square, its middle at (100, 100). */
    private fun companion(
        band: VitalityBand? = VitalityBand.STRONG,
        progress: Float = 0f,
        showRing: Boolean = false,
        damage: Int = 0,
        charged: Boolean = false,
        animate: Boolean = false,
    ): CompanionRig = CompanionRig(
        ImageComposeScene(width = 200, height = 200, density = Density(1f)) {
            Box(Modifier.size(200.dp).background(Color.Black), contentAlignment = Alignment.Center) {
                CompanionEmoji(band, progress, showRing, damage, charged, animate)
            }
        },
    )

    @Test fun theGlowIsBlueWhenHealthyAndRedWhenDrained() {
        val healthy = companion(VitalityBand.RADIANT)
        val drained = companion(VitalityBand.DRAINED)
        try {
            val a = healthy.draw().rgb(66f, 100f)
            val b = drained.draw().rgb(66f, 100f)
            assertTrue(a.third - a.first >= 20, "a radiant companion glows blue: $a")
            assertTrue(b.first - b.third >= 6, "a drained one glows red: $b")
            val faint = companion(null).draw().rgb(66f, 100f)
            assertTrue(faint.first < 25 && faint.third < 25, "an asleep one hardly glows: $faint")
        } finally {
            healthy.scene.close(); drained.scene.close()
        }
    }

    @Test fun theRingFillsClockwiseFromTheTopAsTodaysDosesAreTaken() {
        val sixty = companion(progress = 0.6f, showRing = true)
        val none = companion(progress = 0f, showRing = true)
        val noRing = companion(progress = 0.6f, showRing = false)
        try {
            val bmp = sixty.draw()
            val c = COMPANION_DP / 2f
            val ringR = c - 6f
            val top = bmp.rgb(100f, 100f - ringR)
            val right = bmp.rgb(100f + ringR, 100f)
            val bottom = bmp.rgb(100f, 100f + ringR)
            val left = bmp.rgb(100f - ringR, 100f)
            assertTrue(top.third > 200 && right.third > 200 && bottom.third > 200, "the top, the right and the bottom are filled at 60% (216 of 360 degrees): $top $right $bottom")
            assertTrue(left.third < 100, "the left isn't: $left")
            assertTrue(none.draw().rgb(100f + ringR, 100f).third < 100, "with nothing taken only the faint track shows")
            assertTrue(noRing.draw().rgb(100f + ringR, 100f).third < 100, "no record, no ring")
        } finally {
            sixty.scene.close(); none.scene.close(); noRing.scene.close()
        }
    }

    @Test fun aGymDayShowsAGoldBoltAndOtherDaysDoNot() {
        val charged = companion(charged = true)
        val plain = companion(charged = false)
        try {
            val x = 100f - COMPANION_DP / 2f + COMPANION_DP * 0.80f
            val y = 100f - COMPANION_DP / 2f + COMPANION_DP * 0.20f
            val bolt = charged.draw().rgb(x, y)
            assertTrue(bolt.first > 235 && bolt.second > 215 && bolt.third in 120..230, "a pale-gold bolt where the power-up goes: $bolt")
            val none = plain.draw().rgb(x, y)
            assertTrue(none.first < 90 && none.second < 90, "nothing there without the gym: $none")
        } finally {
            charged.scene.close(); plain.scene.close()
        }
    }

    @Test fun badHabitsCrackItOneMoreCrackEachUpToThree() {
        fun redPixels(damage: Int): Int {
            val rig = companion(VitalityBand.STEADY, damage = damage)
            try {
                val bmp = rig.draw()
                var n = 0
                for (y in 0 until 200) for (x in 0 until 200) {
                    val (r, g, b) = bmp.rgb(x.toFloat(), y.toFloat())
                    if (r > 200 && g < 120 && b < 130) n++
                }
                return n
            } finally {
                rig.scene.close()
            }
        }
        val none = redPixels(0) // the face's own warm edges count too, so the rest is measured against this
        val one = redPixels(1) - none
        val two = redPixels(2) - none
        val three = redPixels(3) - none
        val ten = redPixels(10) - none
        assertTrue(one > 15, "one crack: $one more red pixels")
        assertTrue(two > one + 10 && three > two + 10, "each adds a crack: $one $two $three")
        assertEquals(three, ten, "three cracks is as bad as the picture gets")
    }

    @Test fun itBreathesWhenAnimatedAndStaysStillWhenNot() {
        fun frames(animate: Boolean): List<Int> {
            val rig = companion(VitalityBand.RADIANT, charged = true, animate = animate)
            try {
                return listOf(0f, 0.4f, 0.9f, 1.7f, 2.6f).map { t ->
                    val bmp = rig.draw(t)
                    var hash = 7
                    for (y in 0 until 200 step 2) for (x in 0 until 200 step 2) hash = hash * 31 + bmp.getColor(x, y)
                    hash
                }
            } finally {
                rig.scene.close()
            }
        }
        val moving = frames(true)
        val still = frames(false)
        assertTrue(moving.toSet().size >= 4, "it changes from moment to moment: $moving")
        assertEquals(1, still.toSet().size, "and a still one is the same picture every time: $still")
    }

    @Test fun aWholeCardShowsEveryStateTogether() {
        // For looking at: a tired week with a bad habit, a gym today and a mix of blue and red days.
        val days = sixty(score = { i -> if (i < 14) null else if (i % 7 == 3) 45 else if (i % 4 == 0) 78 else 96 }, gym = { it % 6 == 0 || it == 59 }, bad = { if (it in listOf(52, 55)) listOf("🍕 Takeaway") else emptyList() })
        val r = card(days, selected = today.minusDays(5), animate = false)
        try {
            r.shot("vitality_card_full")
            assertNotEquals(0, r.group("1.15").height.toInt())
            // The full card is long now (2026-11-30: it also holds the mood trail and ladder and the lists of where the points go); the arrow folds it to the summary or to one row. This only stops it growing without limit.
            assertTrue(r.group("1.15").height < 1300f, "the card stays within bounds (${r.group("1.15").height} dp)")
        } finally {
            r.scene.close()
        }
    }
}
