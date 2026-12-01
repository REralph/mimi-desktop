package com.example.a2desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.SkinCareStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.SeasonalUv
import com.example.a2desktop.logic.Slot
import com.example.a2desktop.logic.StripDose
import com.example.a2desktop.logic.Supplement
import com.example.a2desktop.logic.WorkSchedule
import com.example.a2desktop.logic.openSlot
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.LocalDevMode
import com.example.a2desktop.ui.SKIN_PAST_ALPHA
import com.example.a2desktop.ui.SkinCareCard
import com.example.a2desktop.ui.VitaminsCard
import com.example.a2desktop.ui.skinRowLook
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat

/**
 * The minimised Skin care and Supplements cards (they always start minimised; the arrow opens them up): which part of the day the supplements row shows, the real cards drawn and pressed, and the ✓ drawing itself in.
 */
class MinimisedCardsTest {
    private val today = LocalDate.of(2026, 10, 15) // a Thursday

    private var before: String? = null

    @BeforeTest fun startMinimised() {
        before = System.getProperty("a2desktop.cards")
        System.setProperty("a2desktop.cards", "minimised")
    }

    @AfterTest fun putTheSwitchBack() {
        if (before == null) System.clearProperty("a2desktop.cards") else System.setProperty("a2desktop.cards", before!!)
    }

    // ---- which part of the day the row shows ----

    private fun d(slot: Slot, state: DoseState) = StripDose(slot, state)

    @Test fun theMorningStaysUntilItsDosesAreTickedThenTheRowMovesOnThroughTheDay() {
        val all = listOf(d(Slot.MORNING, DoseState.PLANNED), d(Slot.MORNING, DoseState.PLANNED), d(Slot.MIDDAY, DoseState.PLANNED), d(Slot.EVENING, DoseState.PLANNED))
        assertEquals(Slot.MORNING, openSlot(all))
        val oneMorning = listOf(d(Slot.MORNING, DoseState.TAKEN), d(Slot.MORNING, DoseState.PLANNED), d(Slot.MIDDAY, DoseState.PLANNED), d(Slot.EVENING, DoseState.PLANNED))
        assertEquals(Slot.MORNING, openSlot(oneMorning), "one morning dose still to take: still the morning")
        val morningDone = listOf(d(Slot.MORNING, DoseState.TAKEN), d(Slot.MORNING, DoseState.TAKEN), d(Slot.MIDDAY, DoseState.PLANNED), d(Slot.EVENING, DoseState.PLANNED))
        assertEquals(Slot.MIDDAY, openSlot(morningDone))
        val middayDone = listOf(d(Slot.MORNING, DoseState.TAKEN), d(Slot.MIDDAY, DoseState.TAKEN), d(Slot.EVENING, DoseState.PLANNED))
        assertEquals(Slot.EVENING, openSlot(middayDone))
    }

    @Test fun aMissedMorningDoseKeepsTheRowOnTheMorningSoItCanBeTickedLate() {
        assertEquals(Slot.MORNING, openSlot(listOf(d(Slot.MORNING, DoseState.NOT_TAKEN), d(Slot.EVENING, DoseState.PLANNED))))
    }

    @Test fun whenEverythingIsTakenItStaysOnTheLastPartOfTheDayAndWithNothingOnThePlanThereIsNoSlot() {
        assertEquals(Slot.EVENING, openSlot(listOf(d(Slot.MORNING, DoseState.TAKEN), d(Slot.EVENING, DoseState.TAKEN))))
        assertEquals(Slot.EVENING, openSlot(listOf(d(Slot.MORNING, DoseState.PRESUMED), d(Slot.EVENING, DoseState.PRESUMED))), "a day from before ticking began counts as taken")
        assertNull(openSlot(emptyList()))
        assertNull(openSlot(listOf(d(Slot.MORNING, DoseState.NONE))), "a dose that is not on the plan that day isn't there")
    }

    @Test fun theTrainingDosesComeLastAndOnlyWhenTheEarlierPartsAreDone() {
        val doses = listOf(d(Slot.MORNING, DoseState.TAKEN), d(Slot.EVENING, DoseState.TAKEN), d(Slot.TRAINING, DoseState.PLANNED))
        assertEquals(Slot.TRAINING, openSlot(doses))
    }

    // ---- the rows of the skin care card ----

    @Test fun theEveningsEitherSideOfTonightAreTinyWhenMinimisedAndTonightIsNot() {
        val tiny = skinRowLook(past = true, tiny = true)
        val normal = skinRowLook(past = false)
        val small = skinRowLook(past = true)
        assertEquals(SKIN_PAST_ALPHA, tiny.alpha)
        assertTrue(tiny.chip < small.chip && small.chip < normal.chip, "tiny < small < normal: ${tiny.chip}, ${small.chip}, ${normal.chip}")
        assertTrue(tiny.verticalPadding < normal.verticalPadding && tiny.tick < normal.tick)
        assertEquals(1f, normal.alpha)
    }

    // ---- the real cards ----

    private class Rig(val scene: ImageComposeScene, val dev: DevMode) {
        var time = 0L
        fun frames(n: Int = 6): Bitmap {
            repeat(n) { time += 50_000_000; scene.render(time) }
            return Bitmap.makeFromImage(scene.render(time + 50_000_000))
        }
        fun where(id: String): Rect? = dev.groups[id]?.bounds
        fun at(id: String): Rect = assertNotNull(where(id), "number $id is on screen (have ${dev.groups.keys.sorted()})")
        fun click(at: Offset) {
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time)
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            scene.render(time + 16_000_000)
            time += 16_000_000
        }
        fun shot(name: String) = File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(org.jetbrains.skia.Image.makeFromBitmap(frames(2)).encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    private fun rig(width: Int = 340, content: @androidx.compose.runtime.Composable () -> Unit): Rig {
        val dev = DevMode().also { it.enabled = true }
        val scene = ImageComposeScene(width = width, height = 700, density = Density(1f)) {
            A2Theme { CompositionLocalProvider(LocalDevMode provides dev) { Box(Modifier.padding(10.dp)) { content() } } }
        }
        return Rig(scene, dev).also { it.frames() }
    }

    private fun vitaminStore(): VitaminStore = VitaminStore(null).also { it.ensureStarted(today.minusDays(5)) }

    @Test fun theSupplementsCardStartsAsOneRowOfNamesForTheMorningAndTickingOneDrawsItsTick() {
        val vitamins = vitaminStore()
        val r = rig { VitaminsCard(vitamins, today, today, emptySet(), CustomSupplementStore()) }
        try {
            assertNotNull(r.where("1.8.13"), "the minimised row is there")
            assertNull(r.where("1.8.1"), "and the full list is not")
            assertNotNull(r.where("1.8.12"), "with its arrow")
            val morning = Supplement.entries.filter { it.slot == Slot.MORNING }
            assertTrue(morning.isNotEmpty())
            // The names of the morning's doses are buttons in the row; the evening's are not there yet.
            assertNotNull(r.where("1.8.13.3"), "vitamin K2 is a morning dose")
            assertNull(r.where("1.8.13.7"), "magnesium (evening) is not in the row yet")
            val chip = r.at("1.8.13.3")
            val greenBefore = r.frames(2).greenPixels(chip)
            r.click(chip.center)
            val greenAfterOneFrame = r.frames(1).greenPixels(chip)
            val greenAfterAWhile = r.frames(12).greenPixels(chip)
            assertEquals(true, vitamins.marksOn(today)[Supplement.VITAMIN_K2], "the dose is ticked off")
            assertTrue(greenAfterAWhile > greenBefore + 20, "its ✓ is neon green once drawn: $greenBefore -> $greenAfterAWhile")
            assertTrue(greenAfterOneFrame < greenAfterAWhile, "and it draws itself in, not all at once: $greenAfterOneFrame then $greenAfterAWhile")
            r.click(r.at("1.8.13.3").center)
            r.frames(8)
            assertNull(vitamins.marksOn(today)[Supplement.VITAMIN_K2], "pressed again it is taken back")
            r.shot("supplements_minimised")
        } finally {
            r.scene.close()
        }
    }

    private fun Bitmap.greenPixels(box: Rect): Int {
        var n = 0
        for (y in box.top.toInt() until box.bottom.toInt()) for (x in box.left.toInt() until box.right.toInt()) {
            val c = getColor(x, y)
            if (((c shr 8) and 0xFF) > 200 && ((c shr 16) and 0xFF) < 140 && (c and 0xFF) < 120) n++
        }
        return n
    }

    @Test fun theRowMovesOnToTheEveningOnceTheMorningIsTickedAndTheArrowOpensTheWholeList() {
        val vitamins = vitaminStore()
        val r = rig(width = 800) { VitaminsCard(vitamins, today, today, emptySet(), CustomSupplementStore()) } // wide enough that the whole row is on screen
        try {
            // Tick every morning dose that is on today's plan by pressing its name (each press ticks it; pressing it again would take it back, so each is pressed once).
            val numbers = mapOf(Supplement.VITAMIN_D3 to 1, Supplement.VITAMIN_D3_4000 to 2, Supplement.VITAMIN_K2 to 3, Supplement.CREATINE to 4, Supplement.BEEF_ORGANS to 5)
            val onThePlan = numbers.filter { (_, n) -> r.where("1.8.13.$n") != null }
            assertTrue(onThePlan.isNotEmpty(), "the morning row has doses: ${r.dev.groups.keys.sorted()}")
            for ((supplement, n) in onThePlan) {
                r.click(r.at("1.8.13.$n").center)
                r.frames(3)
                assertEquals(true, vitamins.marksOn(today)[supplement], "$supplement is ticked")
            }
            r.frames(6)
            val ids = r.dev.groups.keys.filter { it.startsWith("1.8.13.") }
            assertTrue(ids.isNotEmpty() && ids.none { it.removePrefix("1.8.13.").toInt() in onThePlan.values }, "the row has moved on to the next part of the day: $ids")
            r.click(r.at("1.8.12").center)
            r.frames(4)
            assertNotNull(r.where("1.8.1"), "the arrow opens the whole list")
            assertNull(r.where("1.8.13"), "and the row is gone")
            r.click(r.at("1.8.12").center)
            r.frames(4)
            assertNull(r.where("1.8.1"), "pressed again it folds down")
        } finally {
            r.scene.close()
        }
    }

    private fun skinStore(): SkinCareStore {
        val file = File(Files.createTempDirectory("a2-min-skin").toFile(), "skincare.json")
        file.writeText("""{"startedOn":${today.minusDays(10).toEpochDay()},"confirmFrom":${today.minusDays(10).toEpochDay()}}""")
        return SkinCareStore(file)
    }

    @Test fun theSkinCareCardStartsAsLastNightTonightAndTomorrowAndTheArrowOpensTheTwoAndTwo() {
        val skin = skinStore()
        val r = rig { SkinCareCard(skin, WorkSchedule.EMPTY, SeasonalUv, today, today) }
        try {
            (1..3).forEach { assertNotNull(r.where("1.5.7.$it"), "a pencil on row $it: last night, tonight, tomorrow") }
            assertNull(r.where("1.5.7.4"), "and no fourth row while minimised")
            assertNotNull(r.where("1.5.13"), "the arrow")
            r.shot("skincare_minimised")
            r.click(r.at("1.5.13").center)
            r.frames(4)
            (1..5).forEach { assertNotNull(r.where("1.5.7.$it"), "a pencil on row $it when opened up") }
            assertNull(r.where("1.5.7.6"))
            r.click(r.at("1.5.13").center)
            r.frames(4)
            assertNull(r.where("1.5.7.4"), "folded down again")
        } finally {
            r.scene.close()
        }
    }

    @Test fun tonightKeepsItsTickWhenMinimisedAndTheRowsEitherSideAreSmaller() {
        val skin = skinStore()
        val r = rig { SkinCareCard(skin, WorkSchedule.EMPTY, SeasonalUv, today, today) }
        try {
            val last = r.at("1.5.7.1")
            val tonight = r.at("1.5.7.2")
            val tomorrow = r.at("1.5.7.3")
            assertTrue(tonight.top > last.bottom - 1f && tomorrow.top > tonight.bottom - 1f, "in order down the card")
            assertNotNull(r.where("1.5.5"), "tonight can be ticked")
            assertFalse(r.where("1.5.5") == null)
        } finally {
            r.scene.close()
        }
    }
}
