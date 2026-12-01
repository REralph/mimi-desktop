package com.example.a2desktop

import com.example.a2desktop.logic.CustomContent
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.link.LinkAddress
import com.example.a2desktop.link.LinkController
import com.example.a2desktop.link.LinkResult
import com.example.a2desktop.link.LinkStorage
import com.example.a2desktop.link.SnapshotSource
import com.example.a2desktop.logic.CustomDose
import com.example.a2desktop.logic.Ingredient
import com.example.a2desktop.logic.Slot
import com.example.a2desktop.logic.Supplement
import com.example.a2desktop.logic.SupplementProduct
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.A2App
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.Page
import com.example.a2desktop.ui.tint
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
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * The + and ! buttons on the Supplements card, on screen: a "!" beside every supplement that opens its popup (with the user's own note kept),
 * the + window that works out a dose and adds it, ticks for what was added, and its removal. Groups are found by developer-mode number
 * (PC1.8.1.n a tick, PC1.8.6 the + button, PC1.8.7.n a "!", PC1.8.9.x the + window, PC1.8.10.x the popup). Pictures of the states are saved
 * in build/test-shots so they can be looked at.
 */
@OptIn(ExperimentalComposeUiApi::class)
class SupplementsUiTest {
    private val today = LocalDate.of(2026, 11, 16) // a Monday in vitamin D season
    private val width = 1360
    private val height = 1000
    private val dummy = java.awt.Panel()

    private class NoPhone : SnapshotSource {
        override fun fetch(address: LinkAddress, pairingKey: String) = LinkResult.Failed("no phone in tests")
    }

    private class Rig(val scene: ImageComposeScene, val dev: DevMode, val mine: CustomSupplementStore, val vitamins: VitaminStore) {
        var time = 0L
    }

    private fun rig(mine: CustomSupplementStore = CustomSupplementStore(null)): Rig {
        val store = DesktopStore(today).also { it.loadSampleData() }
        val dir = Files.createTempDirectory("a2-supp-ui").toFile()
        val link = LinkController(store, LinkStorage(dir), NoPhone(), CoroutineScope(Job()), Dispatchers.Unconfined)
        val dev = DevMode()
        val vitamins = VitaminStore(null)
        val scene = ImageComposeScene(width = width, height = height, density = Density(1f)) {
            A2Theme { A2App(store, link, Page.CALENDAR, dev = dev, vitamins = vitamins, supplements = mine) }
        }
        return Rig(scene, dev, mine, vitamins).also { it.settle() }
    }

    private fun Rig.settle(frames: Int = 10): Image {
        var image: Image? = null
        repeat(frames) {
            time += 50_000_000
            image = scene.render(time)
        }
        return image!!
    }

    /** Where group [id] is, or null if it isn't on screen. Developer mode is only on while looking, so its labels never catch a click. */
    private fun Rig.where(id: String): Rect? {
        dev.enabled = true
        settle(3)
        val bounds = dev.groups[id]?.bounds
        dev.toggle()
        settle(3)
        return bounds
    }

    /** Every group number on screen. */
    private fun Rig.groups(): Set<String> {
        dev.enabled = true
        settle(3)
        val ids = dev.groups.keys.toSet()
        dev.toggle()
        settle(3)
        return ids
    }

    private fun Rig.click(at: Offset) {
        time += 100_000_000
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
        scene.render(time)
        scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
        scene.render(time + 16_000_000)
        time += 16_000_000
        settle()
    }

    private fun Rig.clickGroup(id: String) = click(assertNotNull(where(id), "group $id").center)

    /** Moves the pointer off every control, so no hover shading is in the picture. */
    private fun Rig.pointerAway() {
        scene.sendPointerEvent(PointerEventType.Move, Offset(5f, 400f))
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
            scene.render(time)
        }
        settle(3)
    }

    private fun Rig.shot(name: String) {
        val dir = File("build/test-shots").also { it.mkdirs() }
        val data = settle(2).encodeToData(EncodedImageFormat.PNG) ?: return
        File(dir, "$name.png").writeBytes(data.bytes)
    }

    private fun Rig.dose(item: com.example.a2desktop.logic.CustomSupplement, index: Int = 0) = CustomDose(item, index)

    /** The gear on the Supplements card, then "Add a vitamin or supplement" in the settings window it opens (the window that adds one used to open from the card's + button). */
    private fun Rig.openAddWindow() {
        clickGroup("1.8.6")
        clickGroup("1.17.5")
    }

    /** A list with just Wellman in it (the real app starts with Wellman and the ashwagandha; these tests want one thing to look at). */
    private fun wellmanOnly() = CustomSupplementStore(null).also {
        it.add("Wellman Original", SupplementProduct.WELLMAN_ORIGINAL.toContents(), listOf(Slot.MORNING), today, SupplementProduct.WELLMAN_ORIGINAL)
    }

    @Test fun theAppsStartingEntriesAreBothOnTheCardEachWithATickAndABang() {
        val mine = CustomSupplementStore(null).also { it.seedOnce(today) }
        val r = rig(mine)
        try {
            val ids = r.groups()
            listOf("1.8.1.101", "1.8.7.101", "1.8.1.102", "1.8.7.102").forEach { assertTrue(it in ids, "$it in ${ids.filter { id -> id.startsWith("1.8") }}") }
            val ashwagandha = mine.items.single { it.product == "ASHWAGANDHA_KSM66" }
            r.clickGroup("1.8.1.102")
            assertTrue(mine.isTaken(today, r.dose(ashwagandha)), "its tick works")
            r.clickGroup("1.8.7.102")
            assertTrue("1.8.10" in r.groups(), "and its ! opens its popup")
            r.shot("info_ashwagandha")
            r.clickGroup("1.8.10.4")
            r.shot("card_with_both_starters")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aWholeShopTitleAsANameStaysOnOneRowWithItsBangAndTick() {
        val mine = CustomSupplementStore(null)
        mine.add(
            "Ashwagandha KSM 66® 9000 mg (15:1), Organic Root Extract with 5% Withanolides, Ashwagandha High Strength, Only 1 Capsule Daily, Vegan, No Additives",
            SupplementProduct.ASHWAGANDHA_KSM66.toContents(), listOf(Slot.EVENING), today,
        )
        val r = rig(mine)
        try {
            val bang = r.where("1.8.7.101")!!
            val tick = r.where("1.8.1.101")!!
            assertEquals(bang.center.y, tick.center.y, 4f, "the ! and the tick are on the same row, not pushed apart by the name")
            assertTrue(tick.height < 40f && bang.right <= tick.left, "the ! first, then the tick at the end of the row")
            r.shot("card_with_long_name")
        } finally {
            r.scene.close()
        }
    }

    // ---- the "!" between the name and the tick ----

    @Test fun everySupplementOnTheCardHasABangThenATickAtTheEndOfItsRowAndNoTakeButton() {
        val r = rig()
        try {
            val ids = r.groups()
            val ticks = ids.filter { Regex("""1\.8\.1\.\d+""").matches(it) }
            assertTrue(ticks.size >= 7, "the day's supplements: $ticks")
            assertTrue(ids.none { it.startsWith("1.8.8.") }, "no Take button any more (PC1.8.8.n is retired): ${ids.filter { it.startsWith("1.8.8") }}")
            val group = r.where("1.8.11.1")!! // the morning group: the right-hand end of every row in it
            ticks.forEach { tick ->
                val bang = tick.replace("1.8.1.", "1.8.7.")
                assertTrue(bang in ids, "$tick has no ! ($bang)")
                val t = r.where(tick)!!
                val b = r.where(bang)!!
                assertTrue(b.right <= t.left, "the ! is before the tick, between it and the name")
                assertTrue(t.left - b.right <= 8f, "right beside the tick, not left behind by the name: ${t.left - b.right} dp apart")
                assertEquals(t.center.y, b.center.y, 4f, "on the same line")
            }
            val creatine = r.where("1.8.1.4")!!
            assertTrue(group.right - creatine.right <= 4f, "the tick is at the right-hand end of the row: ${group.right - creatine.right} dp from the edge")
            r.shot("card")
        } finally {
            r.scene.close()
        }
    }

    private fun org.jetbrains.skia.Bitmap.rgb(x: Float, y: Float): Int = getColor(x.toInt(), y.toInt()) and 0xFFFFFF

    private fun near(a: Int, b: Int) = listOf(16, 8, 0).all { kotlin.math.abs(((a shr it) and 0xFF) - ((b shr it) and 0xFF)) <= 4 } // the card has a faint gradient

    @Test fun theBangIsJustAnExclamationMarkWithNoCircleRoundIt() {
        val r = rig()
        try {
            val bang = r.where("1.8.7.4")!! // creatine
            r.pointerAway()
            val bitmap = r.settle().toBitmap()
            // With a circle round it the box's outermost pixels, level with its middle, were ring pixels; now they are the card's own, like the corner.
            val corner = bitmap.rgb(bang.left + 1f, bang.top + 1f)
            assertTrue(near(corner, bitmap.rgb(bang.left + 0.5f, bang.center.y)), "no ring at the left edge")
            assertTrue(near(corner, bitmap.rgb(bang.right - 0.5f, bang.center.y - 1f)), "no ring at the right edge")
            assertTrue(near(corner, bitmap.rgb(bang.center.x, bang.top + 0.5f)), "no ring along the top")
            val ink = (bang.left.toInt() until bang.right.toInt()).flatMap { x -> (bang.top.toInt() until bang.bottom.toInt()).map { y -> bitmap.getColor(x, y) and 0xFFFFFF } }
            assertTrue(ink.distinct().size > 2, "though the ! itself is drawn")
        } finally {
            r.scene.close()
        }
    }

    // ---- the tick: just a tick, neon green once it is ticked ----

    private fun neonPixels(bitmap: org.jetbrains.skia.Bitmap, box: Rect): Int {
        var count = 0
        for (y in box.top.toInt() until box.bottom.toInt()) for (x in box.left.toInt() until box.right.toInt()) {
            val c = bitmap.getColor(x, y)
            if (((c shr 8) and 0xFF) > 200 && ((c shr 16) and 0xFF) < 140 && (c and 0xFF) < 90) count++
        }
        return count
    }

    @Test fun aTickIsJustATickWithNoCircleAndItLightsNeonGreenOnceTicked() {
        val r = rig()
        try {
            val tick = r.where("1.8.1.4")!! // creatine
            r.pointerAway()
            val before = r.settle().toBitmap()
            assertEquals(0, neonPixels(before, tick), "not ticked: a plain tick, nothing lit")
            fun noCircle(bitmap: org.jetbrains.skia.Bitmap, what: String, glowAllowed: Boolean) {
                val corner = bitmap.rgb(tick.left + 1f, tick.top + 1f)
                // Where the round tick's ring and fill were — the middle of each side of its 24 dp square — is the card's own colour.
                assertTrue(near(corner, bitmap.rgb(tick.left + 0.5f, tick.center.y)), "$what: no ring at the left edge")
                assertTrue(near(corner, bitmap.rgb(tick.right - 0.5f, tick.center.y)), "$what: no ring at the right edge")
                assertTrue(near(corner, bitmap.rgb(tick.center.x, tick.top + 0.5f)), "$what: no ring along the top")
                assertTrue(near(corner, bitmap.rgb(tick.center.x, tick.bottom - 0.5f)), "$what: no ring along the bottom")
                if (!glowAllowed) assertTrue(near(corner, bitmap.rgb(tick.left + 3f, tick.center.y)), "$what: and no fill inside it") // (a lit tick has its soft glow there)
            }
            noCircle(before, "not ticked", glowAllowed = false)
            r.clickGroup("1.8.1.4")
            assertEquals(true, r.vitamins.markOn(today, Supplement.CREATINE))
            r.pointerAway()
            val after = r.settle().toBitmap()
            assertTrue(neonPixels(after, tick) > 20, "ticked: the tick is neon green (${neonPixels(after, tick)} pixels)")
            noCircle(after, "ticked", glowAllowed = true)
            r.shot("card_neon_tick")
            r.clickGroup("1.8.1.4")
            assertNull(r.vitamins.markOn(today, Supplement.CREATINE), "pressing it again takes the tick back")
            r.pointerAway()
            assertEquals(0, neonPixels(r.settle().toBitmap(), tick), "and it is a plain tick again")
        } finally {
            r.scene.close()
        }
    }

    @Test fun anAddedSupplementsTickLightsNeonGreenToo() {
        val mine = wellmanOnly()
        val r = rig(mine)
        try {
            val item = mine.items.single()
            val tick = r.where("1.8.1.101")!!
            r.clickGroup("1.8.1.101")
            assertTrue(mine.isTaken(today, r.dose(item)))
            r.pointerAway()
            assertTrue(neonPixels(r.settle().toBitmap(), tick) > 20, "ticked: neon green")
        } finally {
            r.scene.close()
        }
    }

    // ---- morning, afternoon and evening: their names in their own colours, nothing shaded behind ----

    @Test fun eachTimeOfDayHasItsOwnNameColourAndNoneIsTheGreenOfATick() {
        val tints = Slot.entries.map { it.tint() }
        assertEquals(Slot.entries.size, tints.distinct().size, "four different colours")
        assertTrue(tints.none { it == com.example.a2desktop.ui.GoodColor || it == com.example.a2desktop.ui.NeonGreen }, "none of them the green of a taken dose")
    }

    @Test fun theNamesAreInTheirColoursAndNothingIsShadedBehindTheGroups() {
        val mine = CustomSupplementStore(null)
        mine.add("Morning one", SupplementProduct.WELLMAN_ORIGINAL.toContents(), listOf(Slot.MORNING), today, SupplementProduct.WELLMAN_ORIGINAL)
        mine.add("Midday one", SupplementProduct.WELLMAN_ORIGINAL.toContents(), listOf(Slot.MIDDAY), today, SupplementProduct.WELLMAN_ORIGINAL)
        mine.add("Evening one", SupplementProduct.ASHWAGANDHA_KSM66.toContents(), listOf(Slot.EVENING), today, SupplementProduct.ASHWAGANDHA_KSM66)
        val r = rig(mine)
        try {
            r.pointerAway()
            val bitmap = r.settle().toBitmap()
            val morning = r.where("1.8.11.1")!!
            val midday = r.where("1.8.11.2")!!
            val evening = r.where("1.8.11.3")!!
            assertTrue(morning.bottom <= midday.top && midday.bottom <= evening.top, "morning, then midday, then evening, top to bottom")
            // No shade behind a group: just inside its left edge is the card's own colour, the same as just outside it.
            listOf(morning, midday, evening).forEach { g ->
                assertTrue(near(bitmap.rgb(g.left - 4f, g.center.y), bitmap.rgb(g.left + 2f, g.center.y)), "no shade behind the group at ${g.top}")
            }
            // The brightest pixel of each name: its colour. Morning is the yellow one (green close behind red), midday the orange one, evening the blue one.
            fun nameColour(g: Rect): Int {
                var best = 0
                var brightest = -1
                for (y in g.top.toInt() until (g.top + 22f).toInt()) for (x in g.left.toInt() until (g.left + 72f).toInt()) {
                    val c = bitmap.getColor(x, y) and 0xFFFFFF
                    val sum = ((c shr 16) and 0xFF) + ((c shr 8) and 0xFF) + (c and 0xFF)
                    if (sum > brightest) { brightest = sum; best = c }
                }
                return best
            }
            fun red(c: Int) = (c shr 16) and 0xFF
            fun green(c: Int) = (c shr 8) and 0xFF
            fun blue(c: Int) = c and 0xFF
            val (m, d, e) = Triple(nameColour(morning), nameColour(midday), nameColour(evening))
            assertTrue(red(m) > blue(m) + 60 && green(m).toFloat() / red(m) > green(d).toFloat() / red(d), "MORNING is the pale gold: ${m.toString(16)} against midday ${d.toString(16)}")
            assertTrue(red(d) > blue(d) + 60, "MIDDAY is the orange: ${d.toString(16)}")
            assertTrue(blue(e) > red(e) + 40, "EVENING is the blue: ${e.toString(16)}")
            r.shot("card_time_of_day_names")
        } finally {
            r.scene.close()
        }
    }

    private fun Image.toBitmap(): org.jetbrains.skia.Bitmap = org.jetbrains.skia.Bitmap.makeFromImage(this)

    @Test fun pressingABangOpensThePopupAndTheUsersNoteIsKept() {
        val r = rig()
        try {
            assertFalse("1.8.10" in r.groups())
            r.clickGroup("1.8.7.4") // creatine
            assertTrue("1.8.10" in r.groups(), "the popup")
            val box = r.where("1.8.10.1")!!
            r.click(Offset(box.left + 60f, box.center.y))
            r.type("for the gym")
            assertEquals("for the gym", r.mine.note("builtin:CREATINE"))
            r.shot("info_builtin")
            r.clickGroup("1.8.10.4")
            assertFalse("1.8.10" in r.groups(), "Close puts it away")
            assertEquals("for the gym", r.mine.note("builtin:CREATINE"), "and the note stays")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aBuiltInPopupHasNoDoseOrRemoveControls() {
        val r = rig()
        try {
            r.clickGroup("1.8.7.4")
            val ids = r.groups()
            assertTrue("1.8.10.1" in ids)
            assertFalse("1.8.10.2" in ids || "1.8.10.3" in ids, "nothing to change or remove on one of the ten")
        } finally {
            r.scene.close()
        }
    }

    // ---- what is added ----

    @Test fun wellmanIsOnTheCardWithATickAndABangAndTheTickIsKept() {
        val mine = wellmanOnly()
        val r = rig(mine)
        try {
            val item = mine.items.single()
            val ids = r.groups()
            assertTrue("1.8.1.101" in ids && "1.8.7.101" in ids, ids.filter { it.startsWith("1.8") }.toString())
            r.clickGroup("1.8.1.101")
            assertTrue(mine.isTaken(today, r.dose(item)))
            r.clickGroup("1.8.1.101")
            assertFalse(mine.isTaken(today, r.dose(item)), "pressing it again takes the tick back")
            r.shot("card_with_wellman")
        } finally {
            r.scene.close()
        }
    }

    @Test fun anAddedSupplementsPopupShowsItsDoseAndAskedToItCanBeMovedAndRemoved() {
        val mine = wellmanOnly()
        val r = rig(mine)
        try {
            r.clickGroup("1.8.7.101")
            val ids = r.groups()
            assertTrue("1.8.10.2" in ids && "1.8.10.3" in ids, "time of day and remove: $ids")
            r.shot("info_wellman")
            // The three time-of-day chips are Morning, Midday, Evening: press Midday (the middle one).
            val chips = r.where("1.8.10.2")!!
            r.click(Offset(chips.left + chips.width * 0.5f, chips.center.y))
            assertEquals(listOf(Slot.MIDDAY), mine.items.single().slots, "moved to midday")
            // Removing takes two presses.
            r.clickGroup("1.8.10.3")
            assertEquals(1, mine.items.size, "one press only asks")
            r.clickGroup("1.8.10.3")
            assertTrue(mine.items.isEmpty(), "the second removes it")
            assertFalse("1.8.10" in r.groups(), "and closes the popup")
            assertFalse("1.8.1.101" in r.groups(), "and its row is gone from the card")
        } finally {
            r.scene.close()
        }
    }

    // ---- the gear and the add window ----

    @Test fun theGearOpensTheSettingsWindowWhoseAddButtonOpensTheAddWindowAndCancelAddsNothing() {
        val r = rig()
        try {
            assertNotNull(r.where("1.8.6"), "the settings button (the gear that was the + button)")
            assertNull(r.where("1.17"), "the settings window is not open yet")
            r.clickGroup("1.8.6")
            assertNotNull(r.where("1.17"), "the gear opens the settings window (PC1.17)")
            assertNotNull(r.where("1.17.5"), "with the button that adds a supplement")
            r.clickGroup("1.17.5")
            assertNull(r.where("1.17"), "which puts the settings window away")
            val ids = r.groups()
            listOf("1.8.9", "1.8.9.1", "1.8.9.2", "1.8.9.3", "1.8.9.4", "1.8.9.5", "1.8.9.6", "1.8.9.7").forEach { assertTrue(it in ids, "$it in $ids") }
            r.shot("add_empty")
            assertTrue(r.mine.items.isEmpty())
        } finally {
            r.scene.close()
        }
    }

    @Test fun typingAVitaminAndAnAmountSplitsItAndAddsItWithATickPerDose() {
        val r = rig()
        try {
            r.openAddWindow()
            val name = r.where("1.8.9.1")!!
            r.click(Offset(name.left + 80f, name.center.y))
            r.type("Vitamin C")
            val amount = r.where("1.8.9.3")!!
            r.click(Offset(amount.left + 70f, amount.top + 28f)) // inside the 150 dp amount box
            r.type("1000")
            r.shot("add_vitamin_c_1000")
            r.clickGroup("1.8.9.7")

            val item = r.mine.items.single()
            assertEquals("Vitamin C", item.name)
            assertEquals(Ingredient.VITAMIN_C, item.contents.single().ingredient)
            assertEquals(1000.0, item.contents.single().daily)
            assertEquals(listOf(Slot.MORNING, Slot.EVENING), item.slots, "1,000 mg is split in two: morning and evening")
            assertEquals(today, item.addedOn)
            val ids = r.groups()
            assertFalse("1.8.9" in ids, "the window closed")
            assertTrue("1.8.1.101" in ids && "1.8.1.101.1" in ids, "a tick for each dose: ${ids.filter { it.startsWith("1.8.1") }}")
            assertTrue("1.8.7.101" in ids)
            r.shot("card_with_vitamin_c")
        } finally {
            r.scene.close()
        }
    }

    @Test fun anAmountInAnotherUnitIsConverted() {
        val r = rig()
        try {
            r.openAddWindow()
            val name = r.where("1.8.9.1")!!
            r.click(Offset(name.left + 80f, name.center.y))
            r.type("Vitamin B12")
            val amount = r.where("1.8.9.3")!!
            r.click(Offset(amount.left + 70f, amount.top + 28f))
            r.type("500") // µg is the first unit offered for B12
            r.clickGroup("1.8.9.7")
            assertEquals(500.0, r.mine.items.single().contents.single().daily)
            assertEquals(Ingredient.VITAMIN_B12, r.mine.items.single().contents.single().ingredient)
        } finally {
            r.scene.close()
        }
    }

    @Test fun somethingMimiDoesNotKnowCanStillBeAddedAndGetsNoLimit() {
        val r = rig()
        try {
            r.openAddWindow()
            val name = r.where("1.8.9.1")!!
            r.click(Offset(name.left + 80f, name.center.y))
            r.type("Rhodiola") // not one Mimi has limits for (ashwagandha is now)
            r.shot("add_unknown")
            r.clickGroup("1.8.9.7")
            val item = r.mine.items.single()
            assertEquals("Rhodiola", item.name)
            assertNull(item.contents.single().ingredient)
            assertEquals(listOf(Slot.MORNING), item.slots)
            // Its "!" says so rather than inventing something.
            r.clickGroup("1.8.7.101")
            assertTrue("1.8.10" in r.groups())
            r.shot("info_unknown")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theWellmanQuickAddPutsTheProductInAndOffersItOnlyOnce() {
        val r = rig()
        try {
            r.openAddWindow()
            val chips = r.where("1.8.9.2")!!
            r.click(Offset(chips.left + 40f, chips.top + 18f)) // the first quick-add choice is the Wellman product
            r.shot("add_wellman")
            r.clickGroup("1.8.9.7")
            val item = r.mine.items.single()
            assertEquals("WELLMAN_ORIGINAL", item.product)
            assertEquals(SupplementProduct.WELLMAN_ORIGINAL.toContents().size, item.contents.size)
            assertEquals(listOf(Slot.MORNING), item.slots)
            r.shot("card_wellman_over")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theAddButtonIsOffUntilThereIsAName() {
        val r = rig()
        try {
            r.openAddWindow()
            r.clickGroup("1.8.9.7") // nothing typed: nothing happens
            assertTrue(r.mine.items.isEmpty())
            assertTrue("1.8.9" in r.groups(), "the window is still open")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theOriginalTenKeepTheirTickNumbersAndTheCloveAndTheGarlicTakeTheNextTwo() {
        // PC1.8.1.1 to PC1.8.1.10 are the ten original built-in ticks and PC1.8.1.11 and PC1.8.1.12 the clove and the garlic (2026-11-29); the hand-added ones start at 101, so nothing built in is ever renumbered.
        val r = rig()
        try {
            val ticks = r.groups().filter { Regex("""1\.8\.1\.\d+""").matches(it) }.map { it.substringAfterLast('.').toInt() }
            assertTrue(ticks.all { it in 1..12 }, "$ticks")
            assertTrue(Supplement.entries.size == 12)
            assertTrue(11 !in ticks && 12 !in ticks, "the clove and the garlic are not on the card until they are begun: $ticks")
        } finally {
            r.scene.close()
        }
    }

    // ---- the clove entries and the creatine's "taken with" line (2026-11-24) ----

    /** The y of each of the day's ticks inside one time-of-day group, top to bottom: tick number -> y. */
    private fun Rig.ticksIn(groupId: String, ids: Set<String>): List<Pair<String, Float>> {
        val group = where(groupId)!!
        return ids.filter { Regex("""1\.8\.1\.\d+""").matches(it) }
            .mapNotNull { id -> where(id)?.let { id to it.center.y } }
            .filter { it.second in group.top..group.bottom }
            .sortedBy { it.second }
    }

    @Test fun theCloveWaterIsInTheMorningAsAHandAddedOneAndTheChewedCloveIsABuiltInEveningRowOnceItIsBegun() {
        val mine = CustomSupplementStore(null).also { it.seedOnce(today) }
        val r = rig(mine)
        try {
            assertTrue("1.8.1.11" !in r.groups(), "the clove is not on the card before it is begun")
            r.vitamins.begin(Supplement.CLOVE, today.minusDays(1))
            r.settle()
            val ids = r.groups()
            val water = mine.items.single { it.product == "CLOVE_WATER" }
            val waterTick = "1.8.1.${100 + water.id.removePrefix("c").toInt()}"
            val chewedTick = "1.8.1.11"
            listOf(waterTick, chewedTick, waterTick.replace("1.8.1.", "1.8.7."), chewedTick.replace("1.8.1.", "1.8.7.")).forEach { assertTrue(it in ids, "$it is on the card") }
            assertTrue(mine.items.none { it.product == "CLOVE_CHEWED" }, "the chewed clove is no longer a hand-added entry")
            assertTrue(waterTick in r.ticksIn("1.8.11.1", ids).map { it.first }, "the clove water sits in the Morning group")
            assertTrue(chewedTick in r.ticksIn("1.8.11.3", ids).map { it.first }, "the chewed clove sits in the Evening group")
            r.clickGroup(waterTick)
            assertTrue(mine.isTaken(today, r.dose(water)), "its tick works")
            r.clickGroup(chewedTick)
            assertEquals(true, r.vitamins.markOn(today, Supplement.CLOVE), "the clove's tick is a supplement tick, kept in the record the phone shares")
            r.clickGroup(chewedTick.replace("1.8.1.", "1.8.7."))
            assertTrue("1.8.10" in r.groups(), "and the ! opens its popup")
            r.shot("info_clove")
            r.clickGroup("1.8.10.4")
            r.shot("card_with_cloves_and_the_creatine_shot")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theGarlicIsItsOwnBuiltInRowInTheEveningWithATickAndABangOnceBegunAndTheCayenneIsInTheMorningShot() {
        val mine = CustomSupplementStore(null).also { it.seedOnce(today) }
        val r = rig(mine)
        try {
            r.vitamins.begin(Supplement.GARLIC, today)
            r.settle()
            val ids = r.groups()
            assertTrue(mine.items.none { it.product == "CAYENNE_POWDER" }, "the cayenne has no row of its own: it is mixed into the morning shot (2026-11-29)")
            assertTrue(mine.items.none { it.product == "CHOPPED_GARLIC" }, "and the garlic is no longer a hand-added entry")
            val garlicTick = "1.8.1.12"
            listOf(garlicTick, garlicTick.replace("1.8.1.", "1.8.7.")).forEach { assertTrue(it in ids, "$it is on the card") }
            val evening = r.ticksIn("1.8.11.3", ids).map { it.first }
            val morning = r.ticksIn("1.8.11.1", ids).map { it.first }
            assertTrue(garlicTick in evening, "the garlic sits in the Evening group: $evening")
            assertTrue(garlicTick !in morning, "and not in the Morning group, where the morning shot is: $morning")
            assertTrue("1.8.1.4" in morning, "the morning shot (the creatine's row, with the cayenne in it) is one row with one tick, in the Morning group")
            r.clickGroup(garlicTick)
            assertEquals(true, r.vitamins.markOn(today, Supplement.GARLIC), "the garlic's tick works and is kept in the record the phone shares")
            r.clickGroup(garlicTick.replace("1.8.1.", "1.8.7."))
            assertTrue("1.8.10" in r.groups(), "and the garlic's ! opens its popup")
            r.shot("info_garlic")
            r.clickGroup("1.8.10.4")
            r.shot("card_with_garlic_in_the_evening")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theMorningShotRowHasASecondLineSayingWhatItIsMixedWithAndNoOtherRowDoes() {
        val r = rig(CustomSupplementStore(null).also { it.seedOnce(today) })
        try {
            val group = assertNotNull(r.where("1.8.11.1"), "the Morning group")
            val rows = r.ticksIn("1.8.11.1", r.groups())
            // The rows sit 2 dp apart with each tick in the middle of its row, so every row's height follows from the ticks: the first row's is twice the way from the top of the group to its tick, and each
            // next one is twice the distance between the two ticks (less the 2 dp between the rows) minus the height of the row before it.
            val heights = mutableListOf(2f * (rows.first().second - group.top))
            for (i in 0 until rows.size - 1) heights += 2f * (rows[i + 1].second - rows[i].second - 2f) - heights[i]
            fun heightOf(id: String) = heights[rows.indexOfFirst { it.first == id }]
            val shot = "1.8.1.4"
            val k2 = "1.8.1.3"
            assertTrue(heightOf(shot) >= heightOf(k2) + 8f, "the morning shot row is taller than the vitamin K2 row by a line of text: ${heightOf(shot)} dp against ${heightOf(k2)} (rows $rows, heights $heights)")
            r.shot("card_morning_shot_with_its_mix")
        } finally {
            r.scene.close()
        }
    }

    @Test fun typingWhatItIsTakenWithInThePopupAddsTheLineToItsRowAndTheNotesAboutIt() {
        val mine = CustomSupplementStore(null).also { it.add("Vitamin C", listOf(CustomContent(Ingredient.VITAMIN_C, "Vitamin C", 500.0)), listOf(Slot.MORNING), today) }
        val r = rig(mine)
        try {
            val before = r.where("1.8.11.1")!!.height
            r.clickGroup("1.8.7.101")
            r.clickGroup("1.8.10.5")
            r.type("raw garlic")
            assertEquals("raw garlic", mine.alongsideOf(CustomSupplementStore.noteKey("c1")), "kept as it is typed")
            r.shot("info_taken_with_typed")
            r.clickGroup("1.8.10.4")
            val after = r.where("1.8.11.1")!!.height
            assertTrue(after >= before + 8f, "the new line makes the row, and so the morning group, taller: $before dp before, $after dp after")
        } finally {
            r.scene.close()
        }
    }
}
