package com.example.a2desktop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.SkinCareStore
import com.example.a2desktop.link.LinkAddress
import com.example.a2desktop.link.LinkController
import com.example.a2desktop.link.LinkResult
import com.example.a2desktop.link.LinkSnapshot
import com.example.a2desktop.link.LinkStorage
import com.example.a2desktop.link.SnapshotSource
import com.example.a2desktop.logic.EveningKind
import com.example.a2desktop.logic.Product
import com.example.a2desktop.logic.SeasonalUv
import com.example.a2desktop.logic.WorkSchedule
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.A2App
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.Page
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * The gear at the right of the Calendar's Skin care card (PC1.5.9) and the window it opens (PC1.5.10): taking a product off the list, putting it back, adding one of
 * your own; the "!" beside each evening's product (PC1.5.11.n) and the window it opens (PC1.5.12); and that the card, the pencil's choices, the Calendar's markers and the
 * Skin care page all follow what was taken off. Found by Reference-mode numbers, so nothing depends on a pixel position.
 */
@OptIn(ExperimentalComposeUiApi::class)
class SkinCareItemsUiTest {
    private val today = LocalDate.of(2026, 11, 11) // a Wednesday; UV is low in November, so tonight is an exfoliating night: the Findley treatment, first of the two
    private val dummy = java.awt.Panel()

    private class NoPhone : SnapshotSource {
        override fun fetch(address: LinkAddress, pairingKey: String) = LinkResult.Failed("no phone in tests")
    }

    private class Rig(val scene: ImageComposeScene, val dev: DevMode, val skin: SkinCareStore) {
        var time = 0L
    }

    private fun rig(skin: SkinCareStore = SkinCareStore(null), page: Page = Page.CALENDAR): Rig {
        val store = DesktopStore(today)
        // The Calendar only shows its cards once the phone has sent something; a bare snapshot (no work times) is enough.
        store.applySnapshot(LinkSnapshot(generatedAtMillis = 1, todayEpochDay = today.toEpochDay(), deviceName = "Phone"))
        val dir = Files.createTempDirectory("a2-skin-items-ui").toFile()
        val link = LinkController(store, LinkStorage(dir), NoPhone(), CoroutineScope(Job()), Dispatchers.Unconfined)
        val dev = DevMode()
        val scene = ImageComposeScene(width = 1360, height = 1700, density = Density(1f)) {
            A2Theme { A2App(store, link, page, skinCare = skin, dev = dev) }
        }
        return Rig(scene, dev, skin).also { it.settle() }
    }

    private fun Rig.settle(frames: Int = 14): Image {
        var image: Image? = null
        repeat(frames) {
            time += 50_000_000
            image?.close()
            image = scene.render(time)
        }
        return image!!
    }

    private fun Rig.where(id: String): Rect? {
        dev.enabled = true
        settle(3)
        val bounds = dev.groups[id]?.bounds
        dev.toggle()
        settle(3)
        return bounds
    }

    private fun Rig.click(at: Offset) {
        time += 100_000_000
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
        scene.render(time).close()
        scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
        scene.render(time + 16_000_000).close()
        time += 16_000_000
        settle()
    }

    private fun Rig.clickGroup(id: String) = click(assertNotNull(where(id), "group $id").center)

    private fun Rig.pointerAway() {
        scene.sendPointerEvent(PointerEventType.Move, Offset(5f, 1650f))
        settle(2)
    }

    private fun composeKeyEvent(awt: java.awt.event.KeyEvent): KeyEvent {
        val internal = Class.forName("androidx.compose.ui.input.key.KeyEvent_desktopKt")
            .getMethod("toComposeEvent", java.awt.event.KeyEvent::class.java).invoke(null, awt)
        return KeyEvent::class.java.getMethod("box-impl", Any::class.java).invoke(null, internal) as KeyEvent
    }

    private fun Rig.type(text: String) {
        for (c in text) {
            scene.sendKeyEvent(composeKeyEvent(java.awt.event.KeyEvent(dummy, java.awt.event.KeyEvent.KEY_TYPED, time / 1_000_000, 0, java.awt.event.KeyEvent.VK_UNDEFINED, c)))
            time += 16_000_000
            scene.render(time).close()
        }
        settle(3)
    }

    private fun Rig.shot(name: String) {
        File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(settle().encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    private fun Image.toBitmap(): Bitmap = Bitmap.makeFromImage(this)

    /** How many pixels are close to the Findley treatment's pink chip (EF8FA8 at 90% over the dark card). */
    private fun Bitmap.pinkPixels(): Int = pinkAt().size

    private fun Bitmap.pinkAt(): List<Pair<Int, Int>> {
        val found = mutableListOf<Pair<Int, Int>>()
        for (y in 70 until height) for (x in 0 until width) { // below the top bar: its 🧴 icon has pink in it
            val c = getColor(x, y)
            val red = (c shr 16) and 0xFF
            val green = (c shr 8) and 0xFF
            val blue = c and 0xFF
            if (kotlin.math.abs(red - 217) < 22 && kotlin.math.abs(green - 131) < 22 && kotlin.math.abs(blue - 153) < 22) found += x to y
        }
        return found
    }

    /** Pixels in [area] the colour of the Findley treatment's pink code, solid or faded (a night still to come is drawn at about half strength): the same hue, a different brightness. */
    private fun Bitmap.pinkIn(area: Rect): Int {
        var count = 0
        for (y in area.top.toInt() until area.bottom.toInt()) for (x in area.left.toInt() until area.right.toInt()) {
            val c = getColor(x, y)
            val red = ((c shr 16) and 0xFF).toDouble()
            val green = ((c shr 8) and 0xFF).toDouble()
            val blue = (c and 0xFF).toDouble()
            if (red in 90.0..245.0 && green / red in 0.52..0.72 && blue / red in 0.60..0.88) count++
        }
        return count
    }

    private fun Bitmap.pinkWhere(area: Rect): String {
        val hits = mutableListOf<Triple<Int, Int, Int>>()
        for (y in area.top.toInt() until area.bottom.toInt()) for (x in area.left.toInt() until area.right.toInt()) {
            val c = getColor(x, y)
            val red = ((c shr 16) and 0xFF).toDouble(); val green = ((c shr 8) and 0xFF).toDouble(); val blue = (c and 0xFF).toDouble()
            if (red in 90.0..245.0 && green / red in 0.52..0.72 && blue / red in 0.60..0.88) hits += Triple(x, y, c and 0xFFFFFF)
        }
        return hits.take(8).joinToString { "(${it.first},${it.second}) #${it.third.toString(16)}" }
    }

    private fun Bitmap.differs(other: Bitmap, area: Rect): Boolean {
        for (y in area.top.toInt() until area.bottom.toInt()) for (x in area.left.toInt() until area.right.toInt()) if (getColor(x, y) != other.getColor(x, y)) return true
        return false
    }

    private fun plan(skin: SkinCareStore) = skin.plan(today, 40, WorkSchedule.EMPTY, SeasonalUv)

    // ---- the gear ----

    @Test fun theGearSitsAtTheRightOfTheSkinCareCardsTitleAndOpensTheItemsWindow() {
        val r = rig()
        try {
            val card = assertNotNull(r.where("1.5"), "the Skin care card (PC1.5)")
            val gear = assertNotNull(r.where("1.5.9"), "the gear (PC1.5.9)")
            assertTrue(gear.right <= card.right && gear.left > card.center.x, "at the right of the card: gear ${gear.left}..${gear.right}, card ${card.left}..${card.right}")
            assertTrue(gear.top - card.top < 40f, "in the title row: ${gear.top - card.top} dp below the card's top")
            assertNull(r.where("1.5.10"), "the window is not open yet")
            r.clickGroup("1.5.9")
            assertNotNull(r.where("1.5.10"), "the Skin care items window (PC1.5.10)")
            r.shot("skincare_items_window")
            r.clickGroup("1.17.99")
            assertNull(r.where("1.5.10"), "Close puts it away")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theGearIsDrawnAsAGearNotABlankBox() {
        val withGear = rig()
        try {
            val gear = withGear.where("1.5.9")!!
            withGear.pointerAway()
            val bitmap = withGear.settle().toBitmap()
            var bright = 0
            for (y in gear.top.toInt() until gear.bottom.toInt()) for (x in gear.left.toInt() until gear.right.toInt()) {
                val c = bitmap.getColor(x, y)
                if (((c shr 16) and 0xFF) > 170 && ((c shr 8) and 0xFF) > 170 && (c and 0xFF) > 170) bright++
            }
            assertTrue(bright in 15..250, "a light mark on the grey disc (not nothing, not a filled square): $bright bright pixels")
        } finally {
            withGear.scene.close()
        }
    }

    // ---- the items window ----

    @Test fun theWindowListsTheFiveProductsEachWithARemoveButtonAndAFormToAddOne() {
        val r = rig()
        try {
            r.clickGroup("1.5.9")
            (1..5).forEach { assertNotNull(r.where("1.5.10.$it"), "Remove for product $it (PC1.5.10.$it)") }
            (11..15).forEach { assertNull(r.where("1.5.10.$it"), "no Put back $it: nothing is taken off yet") }
            listOf("1.5.10.31", "1.5.10.32", "1.5.10.33", "1.17.99").forEach { assertNotNull(r.where(it), it) }
            assertNull(r.where("1.5.10.101"), "nothing added by you yet")
        } finally {
            r.scene.close()
        }
    }

    @Test fun removingTheFindleyTreatmentTakesItOffTheListAndTheWindowOffersToPutItBack() {
        val skin = SkinCareStore(null)
        val r = rig(skin)
        try {
            r.clickGroup("1.5.9")
            r.clickGroup("1.5.10.1") // Findley glycolic + Vitamin C
            assertEquals(setOf(Product.GLYCOLIC), skin.retired)
            assertNull(r.where("1.5.10.1"), "it has left the list of products")
            assertNotNull(r.where("1.5.10.11"), "and is under Taken off your list, with a Put back button")
            (2..5).forEach { assertNotNull(r.where("1.5.10.$it"), "the other products stay") }
            r.shot("skincare_items_window_findley_removed")
            r.clickGroup("1.5.10.11")
            assertTrue(skin.retired.isEmpty(), "Put back")
            assertNotNull(r.where("1.5.10.1"))
            assertNull(r.where("1.5.10.11"))
        } finally {
            r.scene.close()
        }
    }

    @Test fun removingAProductChangesNothingAlreadyRecorded() {
        val skin = SkinCareStore(null)
        skin.ensureStarted(today)
        skin.toggleEvening(today, EveningKind.GLYCOLIC)
        val before = skin.log
        val r = rig(skin)
        try {
            r.clickGroup("1.5.9")
            r.clickGroup("1.5.10.1")
            assertEquals(before, skin.log, "tonight was ticked as the Findley treatment: that stays what happened")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aProductYouAddIsListedAndCanBeRemoved() {
        val skin = SkinCareStore(null)
        val r = rig(skin)
        try {
            r.clickGroup("1.5.9")
            r.clickGroup("1.5.10.31")
            r.type("Sunscreen SPF 50")
            r.clickGroup("1.5.10.32")
            r.type("every morning")
            r.clickGroup("1.5.10.33")
            assertEquals(listOf("Sunscreen SPF 50"), skin.customProducts.map { it.name })
            assertEquals("every morning", skin.customProducts.single().note)
            val remove = assertNotNull(r.where("1.5.10.101"), "it is listed with its own Remove button")
            r.shot("skincare_items_window_added")
            r.click(remove.center)
            assertTrue(skin.customProducts.isEmpty(), "removed")
        } finally {
            r.scene.close()
        }
    }

    // ---- the plan follows ----

    @Test fun withTheFindleyTreatmentGoneTonightIsTheTonerEverywhere() {
        val skin = SkinCareStore(null)
        skin.ensureStarted(today)
        assertEquals(EveningKind.GLYCOLIC, plan(skin).first { it.date == today }.eveningKind, "to begin with, tonight is the Findley treatment")
        val full = rig(skin)
        try {
            full.pointerAway()
            assertTrue(full.settle().toBitmap().pinkPixels() > 40, "the Findley treatment's pink code is on the Skin care card and on the Calendar's days")
            // The rows after today's (Mon 16 onwards): today's own cell has a pink-red frame of its own, which is not a marker. Wed 18 and Wed 25 are Findley nights in the plan.
            val grid = assertNotNull(full.where("1.2"), "the month grid (PC1.2)").let { Rect(it.left, it.top + it.height * 0.58f, it.right, it.bottom) }
            assertTrue(full.settle().toBitmap().pinkIn(grid) > 15, "the month grid marks the Findley nights with its pink code (faded, as nights to come are)")
            full.clickGroup("1.5.9")
            full.clickGroup("1.5.10.1")
            full.clickGroup("1.17.99")
            full.pointerAway()
            // The Vitality card's companion emoji has some pink in it (its own colours, not a skin-care code), so that card is left out of the look.
            val vitality = full.where("1.15")
            val left = full.settle().toBitmap().pinkAt().filter { (x, y) -> vitality == null || !vitality.contains(androidx.compose.ui.geometry.Offset(x.toFloat(), y.toFloat())) }
            assertEquals(0, full.settle().toBitmap().pinkIn(grid), "and the month grid has moved on too: not one faded pink marker is left on any later day: ${full.settle().toBitmap().pinkWhere(grid)}")
            assertEquals(0, left.size, "after taking it off, no pink code is left anywhere: the card and the month grid have both moved on; left at ${left.take(12)}")
            assertTrue(plan(skin).none { it.eveningKind == EveningKind.GLYCOLIC })
            assertEquals(EveningKind.TONER, plan(skin).first { it.date == today }.eveningKind)
            full.clickGroup("1.5.5") // tick tonight
            assertEquals(setOf(today), skin.log.tonerNights, "ticked as the toner")
            assertEquals(setOf(today), skin.log.glycolicNights, "which is an exfoliating night, whichever product")
        } finally {
            full.scene.close()
        }
    }

    @Test fun thePencilOffersNoEveningThatNeedsAProductTakenOffTheList() {
        val skin = SkinCareStore(null)
        skin.retire(Product.GLYCOLIC)
        val r = rig(skin)
        try {
            r.clickGroup("1.5.7.1")
            // The choices are numbered by the evening's place in the list of all six: 1 = Findley, 2 = toner, 3 = niacinamide, 4 = Vitamin C, 5 = both, 6 = rest.
            assertNull(r.where("1.5.8.1"), "no Findley evening to choose")
            (2..6).forEach { assertNotNull(r.where("1.5.8.$it"), "choice $it is still there") }
        } finally {
            r.scene.close()
        }
    }

    @Test fun theSkinCarePageStopsListingAProductTakenOffAndSaysSo() {
        val kept = rig(page = Page.SKIN_CARE)
        val skin = SkinCareStore(null).also { it.retire(Product.GLYCOLIC) }
        val removed = rig(skin, page = Page.SKIN_CARE)
        try {
            assertNull(kept.where("4.2.1"), "nothing taken off: no note")
            val note = assertNotNull(removed.where("4.2.1"), "the page says what was taken off (PC4.2.1)")
            val products = assertNotNull(removed.where("4.2"))
            assertTrue(note.top >= products.top && note.bottom <= products.bottom, "inside the Your products card")
            kept.pointerAway(); removed.pointerAway()
            assertTrue(kept.settle().toBitmap().differs(removed.settle().toBitmap(), kept.where("4.2")!!), "the card itself is shorter by the Findley entry")
        } finally {
            kept.scene.close()
            removed.scene.close()
        }
    }

    @Test fun theSkinCarePagesEveningsListFollowsTheRemovedProductToo() {
        val kept = rig(page = Page.SKIN_CARE)
        val removed = rig(SkinCareStore(null).also { it.retire(Product.GLYCOLIC) }, page = Page.SKIN_CARE)
        try {
            kept.pointerAway(); removed.pointerAway()
            assertTrue(kept.settle().toBitmap().pinkPixels() > 20, "the page lists the Findley treatment: its pink code is on the page")
            val listed = assertNotNull(kept.where("4.6"), "the evenings list (PC4.6)")
            assertTrue(kept.settle().toBitmap().pinkIn(listed) > 15, "the evenings list marks the Findley nights with its pink code")
            assertEquals(0, removed.settle().toBitmap().pinkIn(removed.where("4.6")!!), "taken off: not one pink marker is left in the evenings list")
            assertEquals(0, removed.settle().toBitmap().pinkPixels(), "taken off: no pink code in the evenings list or the product list")
        } finally {
            kept.scene.close()
            removed.scene.close()
        }
    }

    /** A skin-care record whose routine began [days] days ago (so it has nights before tonight), with confirming from then. */
    private fun skinBeganDaysAgo(days: Long): SkinCareStore {
        val file = File(Files.createTempDirectory("a2-skin-window").toFile(), "skincare.json")
        file.writeText("""{"startedOn":${today.minusDays(days).toEpochDay()},"confirmFrom":${today.minusDays(days).toEpochDay()}}""")
        return SkinCareStore(file)
    }

    // ---- the window of evenings: the two nights before, tonight and the two after ----

    @Test fun theCardListsTheLastTwoNightsTonightAndTheNextTwoAndNoMore() {
        val skin = skinBeganDaysAgo(10)
        val r = rig(skin)
        try {
            (1..5).forEach { assertNotNull(r.where("1.5.7.$it"), "a pencil on row $it: the two nights before, tonight, then two more") }
            assertNull(r.where("1.5.7.6"), "and no sixth row: the card lists no more than that")
            val days = skin.plan(today, 2, WorkSchedule.EMPTY, SeasonalUv).filter { !it.date.isBefore(today.minusDays(2)) }
            assertEquals(listOf(today.minusDays(2), today.minusDays(1), today, today.plusDays(1), today.plusDays(2)), days.map { it.date }, "the five evenings the card is showing")
            // A night with something on has a tick from two nights ago to tonight: the night before last PC1.5.6.2, last night PC1.5.6, tonight PC1.5.5; a rest night has none, and nor has a night still to come.
            assertEquals(days[0].eveningKind != EveningKind.REST, r.where("1.5.6.2") != null, "the night before last's tick follows whether it was a rest night (${days[0].eveningKind})")
            assertEquals(days[1].eveningKind != EveningKind.REST, r.where("1.5.6") != null, "last night's tick follows whether it was a rest night (${days[1].eveningKind})")
            assertEquals(days[2].eveningKind != EveningKind.REST, r.where("1.5.5") != null, "and so does tonight's (${days[2].eveningKind})")
            val pencils = (1..5).map { r.where("1.5.7.$it")!! }
            pencils.zipWithNext().forEach { (above, below) -> assertTrue(above.bottom <= below.top, "the rows go down in order: last night first") }
            r.shot("skincare_card_window")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theTwoNightsBeforeAreSmallerAndFainterThanTonightAndTheNightsAfter() {
        val skin = skinBeganDaysAgo(10)
        val r = rig(skin)
        try {
            val days = skin.plan(today, 2, WorkSchedule.EMPTY, SeasonalUv).filter { !it.date.isBefore(today.minusDays(2)) }
            val rows = (1..5).map { assertNotNull(r.where("1.5.7.$it"), "row $it") }
            // Smaller: less padding, a smaller chip and a smaller ✓ than the rows from tonight on.
            val past = com.example.a2desktop.ui.skinRowLook(true)
            val now = com.example.a2desktop.ui.skinRowLook(false)
            assertTrue(past.verticalPadding < now.verticalPadding && past.chip < now.chip && past.tick < now.tick, "$past against $now")
            assertEquals(0.75f, past.alpha, "three quarters brightness for the nights before")
            assertEquals(1f, now.alpha, "full for tonight and the nights after")
            // Fainter: the brightest text on a past row is dimmer than on tonight's (75% against 100%), both being rows with a product on.
            val bmp = r.settle().toBitmap()
            fun brightest(row: Rect): Int {
                var best = 0
                for (y in (row.top - 6f).toInt()..(row.bottom + 6f).toInt()) for (x in (row.left - 230f).toInt() until (row.left - 30f).toInt()) {
                    val c = bmp.getColor(x, y)
                    // The date text is white-ish: ignore the coloured chip by taking the lowest channel.
                    best = maxOf(best, minOf((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF))
                }
                return best
            }
            val withProduct = days.indices.filter { days[it].eveningKind != EveningKind.REST }
            val pastRow = withProduct.firstOrNull { it < 2 }
            val tonightRow = withProduct.firstOrNull { it == 2 }
            if (pastRow != null && tonightRow != null) {
                val dim = brightest(rows[pastRow])
                val full = brightest(rows[tonightRow])
                assertTrue(dim < full - 20, "the past row's text is dimmer ($dim against $full)")
                assertTrue(dim > full * 0.55f, "but only to about three quarters, not gone ($dim against $full)")
            }
            r.shot("skincare_card_two_nights_before")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aRoutineThatBeganTodayHasNoLastNightYetSoTheCardStartsWithTonight() {
        val r = rig(SkinCareStore(null))
        try {
            (1..3).forEach { assertNotNull(r.where("1.5.7.$it"), "a pencil on row $it: tonight and the two after it") }
            assertNull(r.where("1.5.7.4"), "no fourth row: nothing before tonight to show")
            assertNull(r.where("1.5.6"), "and no tick for a last night that is not in the routine")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theSupplementsCardIsAtTheTopOfTheLeftColumnAndTheSkinCareCardUnderIt() {
        val r = rig()
        try {
            val supplements = assertNotNull(r.where("1.8"), "the Supplements card (PC1.8)")
            val skin = assertNotNull(r.where("1.5"), "the Skin care card (PC1.5)")
            assertTrue(supplements.bottom <= skin.top, "Supplements above, Skin care below: supplements ends ${supplements.bottom}, skin care starts ${skin.top}")
            assertEquals(supplements.left, skin.left, 1f, "the same column")
            val journal = assertNotNull(r.where("1.4"), "the Journal card (PC1.4)")
            assertTrue(journal.top < 100f && journal.bottom <= supplements.top, "the Journal card is right at the top, under the top bar, with the Supplements card under it: ${journal.top}, ${supplements.top}")
        } finally {
            r.scene.close()
        }
    }

    // ---- the "!" beside each evening ----

    @Test fun everyEveningWithAProductHasABangAfterItsNameAndARestNightHasNone() {
        val skin = SkinCareStore(null)
        skin.ensureStarted(today)
        val r = rig(skin)
        try {
            val week = plan(skin).filter { !it.date.isBefore(today) }.take(3) // tonight and the two evenings after it (a routine that began today has no night before yet)
            assertEquals(3, week.size)
            week.forEachIndexed { index, day ->
                val position = index + 1
                val bang = r.where("1.5.11.$position")
                if (day.eveningKind == EveningKind.REST) {
                    assertNull(bang, "${day.date} is a rest night: nothing to ask about")
                } else {
                    val b = assertNotNull(bang, "${day.date} (${day.eveningKind}): a ! (PC1.5.11.$position)")
                    val pencil = assertNotNull(r.where("1.5.7.$position"), "its pencil")
                    assertTrue(b.right <= pencil.left + 1f, "the ! is before the pencil, at the end of the name: ! ends ${b.right}, pencil starts ${pencil.left}")
                    assertEquals(pencil.center.y, b.center.y, 4f, "on the same line")
                }
            }
            r.shot("skincare_card_with_bangs")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theBangOpensAWindowAboutThatEveningsProductsAndDifferentEveningsSayDifferentThings() {
        val skin = SkinCareStore(null)
        skin.ensureStarted(today)
        val r = rig(skin)
        try {
            val week = plan(skin).filter { !it.date.isBefore(today) }.take(5)
            val serum = week.indexOfFirst { it.eveningKind.serum } + 1
            assertTrue(serum > 1, "a serum night follows the exfoliating one tonight")
            r.clickGroup("1.5.11.1")
            val findley = assertNotNull(r.where("1.5.12"), "the window about tonight's product (PC1.5.12)")
            r.pointerAway()
            val first = r.settle().toBitmap()
            r.shot("skincare_info_window")
            r.clickGroup("1.5.12.1")
            assertNull(r.where("1.5.12"), "Close puts it away")
            r.clickGroup("1.5.11.$serum")
            r.pointerAway()
            val second = r.settle().toBitmap()
            assertTrue(first.differs(second, findley), "the serum evening's window says other things than the Findley treatment's")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theBangIsJustAMarkLikeTheSupplementsOnesAndWhatItOpensLeavesOutATakenOffProduct() {
        val skin = SkinCareStore(null)
        skin.ensureStarted(today)
        val kept = rig(skin)
        val without = rig(SkinCareStore(null).also { it.ensureStarted(today); it.retire(Product.MOISTURISER) })
        try {
            kept.clickGroup("1.5.11.1"); without.clickGroup("1.5.11.1")
            val area = kept.where("1.5.12")!!
            kept.pointerAway(); without.pointerAway()
            assertTrue(kept.settle().toBitmap().differs(without.settle().toBitmap(), area), "with the moisturiser off the list, the window no longer describes it")
        } finally {
            kept.scene.close()
            without.scene.close()
        }
    }
}
