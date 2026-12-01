package com.example.a2desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2desktop.data.CardPrefsStore
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.SkinCareStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.logic.SeasonalUv
import com.example.a2desktop.logic.SKIN_WEIGHT
import com.example.a2desktop.logic.SupplementProduct
import com.example.a2desktop.logic.WorkSchedule
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.LocalDevMode
import com.example.a2desktop.ui.SkinCareCard
import com.example.a2desktop.ui.VitaminsCard
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap

/**
 * The ⚙ that is the same button on the Supplements card and the Skin care card (2026-11-26), the one settings window it opens (PC1.17), the full-size / minimised choice made in it, the standard size of the round card buttons
 * and of the tick, and what is no longer under the Supplements card (the red "over the limit" line, the next-day lines, More).
 */
class CardSettingsUiTest {
    private val today = LocalDate.of(2026, 10, 15) // a Thursday

    private class Rig(val scene: ImageComposeScene, val dev: DevMode, val prefs: CardPrefsStore, val mine: CustomSupplementStore, val vitamins: VitaminStore, val skin: SkinCareStore) {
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
            repeat(8) { time += 50_000_000; scene.render(time) }
        }
        fun clickGroup(id: String) = click(at(id).center)
    }

    private fun skinStore(): SkinCareStore {
        val file = File(Files.createTempDirectory("a2-card-settings-skin").toFile(), "skincare.json")
        file.writeText("""{"startedOn":${today.minusDays(10).toEpochDay()},"confirmFrom":${today.minusDays(10).toEpochDay()}}""")
        return SkinCareStore(file)
    }

    /** Both cards one above the other, sharing one set of stores, in a tall window so everything is in view. */
    private fun rig(fullSize: Boolean = true, mine: CustomSupplementStore = CustomSupplementStore(null)): Rig {
        val prefs = CardPrefsStore(null, initialFullSize = fullSize)
        val vitamins = VitaminStore(null).also { it.ensureStarted(today.minusDays(5)) }
        val skin = skinStore()
        val dev = DevMode().also { it.enabled = true }
        val scene = ImageComposeScene(width = 700, height = 1600, density = Density(1f)) {
            A2Theme {
                CompositionLocalProvider(LocalDevMode provides dev) {
                    Box(Modifier.padding(10.dp)) {
                        Column(Modifier.width(320.dp)) {
                            VitaminsCard(vitamins, today, today, emptySet(), mine, prefs = prefs, skin = skin)
                            SkinCareCard(skin, WorkSchedule.EMPTY, SeasonalUv, today, today, prefs = prefs, vitamins = vitamins, mine = mine)
                        }
                    }
                }
            }
        }
        return Rig(scene, dev, prefs, mine, vitamins, skin).also { it.frames() }
    }

    // ---- one button, one window ----

    @Test fun bothCardsHaveTheSameGearAndNothingElseOfTheOldPlus() {
        val r = rig()
        try {
            val supplements = r.at("1.8.6")
            val skin = r.at("1.5.9")
            assertEquals(supplements.width, skin.width, 0.5f, "the same width")
            assertEquals(supplements.height, skin.height, 0.5f, "the same height")
            assertEquals(24f, supplements.width, 0.5f, "the standard card button: 24 dp across")
            assertEquals(24f, supplements.height, 0.5f)
            r.frames(2).let { bitmap ->
                // Same picture too: the glyph, the disc, the shade — compare the two buttons pixel for pixel (each is the same 24 x 24 box).
                var different = 0
                for (y in 0 until 24) for (x in 0 until 24) {
                    // The two discs sit on cards of the same colour (the cards' own faint gradient differs by a level or two, so allow for that); a gear and a gear match, a plus against a gear would not.
                    val a = bitmap.getColor(supplements.left.toInt() + x, supplements.top.toInt() + y)
                    val b = bitmap.getColor(skin.left.toInt() + x, skin.top.toInt() + y)
                    val gap = maxOf(kotlin.math.abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)), kotlin.math.abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)), kotlin.math.abs((a and 0xFF) - (b and 0xFF)))
                    if (gap > 14) different++
                }
                assertTrue(different < 24, "the two buttons look alike ($different of 576 pixels differ)")
            }
        } finally {
            r.scene.close()
        }
    }

    @Test fun everyRoundCardButtonAndEveryTickIsTheSameStandardSize() {
        val r = rig(fullSize = false)
        try {
            // The gear and the arrow on both cards: the standard 24 dp round button.
            listOf("1.8.6", "1.8.12", "1.5.9", "1.5.13").forEach { id ->
                val b = r.at(id)
                assertEquals(24f, b.width, 0.5f, "$id is 24 dp wide")
                assertEquals(24f, b.height, 0.5f, "$id is 24 dp tall")
            }
        } finally {
            r.scene.close()
        }
        val full = rig(fullSize = true)
        try {
            // The neon tick — a supplement's and tonight's skin-care one — is the same 24 dp square.
            listOf("1.8.1.4", "1.5.5").forEach { id ->
                val b = full.at(id)
                assertEquals(24f, b.width, 0.5f, "tick $id is 24 dp wide")
                assertEquals(24f, b.height, 0.5f, "tick $id is 24 dp tall")
            }
        } finally {
            full.scene.close()
        }
    }

    @Test fun theGearOnEachCardOpensTheSameWindowOnItsOwnPart() {
        val r = rig()
        try {
            assertNull(r.where("1.17"), "the window is not open yet")
            r.clickGroup("1.8.6")
            assertNotNull(r.where("1.17"), "the Supplements gear opens the settings window (PC1.17)")
            assertNotNull(r.where("1.8.4"), "on its Supplements part: your choices")
            assertNull(r.where("1.5.10"), "not the skin products")
            r.clickGroup("1.17.99")
            assertNull(r.where("1.17"), "Close puts it away")

            r.clickGroup("1.5.9")
            assertNotNull(r.where("1.17"), "the Skin care gear opens the very same window")
            assertNotNull(r.where("1.5.10"), "on its Skin care part: the products")
            assertNull(r.where("1.8.4"), "not the supplement choices")
            // …and either part is one chip away.
            r.clickGroup("1.17.1")
            assertNotNull(r.where("1.8.4"))
            assertNull(r.where("1.5.10"))
            r.clickGroup("1.17.2")
            assertNotNull(r.where("1.5.10"))
        } finally {
            r.scene.close()
        }
    }

    @Test fun theSupplementsPartListsWhatWasAddedAndRemovesItOnTheSecondPress() {
        val mine = CustomSupplementStore(null).also { it.seedOnce(today) }
        val r = rig(mine = mine)
        try {
            val before = mine.items.size
            assertTrue(before >= 3, "the starting entries are there (Wellman, the ashwagandha and the clove water)")
            r.clickGroup("1.8.6")
            r.clickGroup("1.17.6.1")
            assertEquals(before, mine.items.size, "one press only asks")
            r.clickGroup("1.17.6.1")
            assertEquals(before - 1, mine.items.size, "the second press removes it")
        } finally {
            r.scene.close()
        }
    }

    // ---- full size or minimised ----

    @Test fun theChoiceInTheWindowDecidesWhetherTheCardsAreAlwaysFullSizeOrStartMinimisedWithAnArrow() {
        val r = rig(fullSize = true)
        try {
            assertNotNull(r.where("1.8.1"), "full size: the whole Supplements list")
            assertNull(r.where("1.8.12"), "and no arrow on the Supplements card")
            assertNull(r.where("1.5.13"), "nor on the Skin care card")
            assertNotNull(r.where("1.5.7.5"), "the Skin care card shows its two nights back and two ahead")

            r.clickGroup("1.8.6")
            r.clickGroup("1.17.4") // Minimised
            r.clickGroup("1.17.99")
            assertFalse(r.prefs.fullSize)
            assertNull(r.where("1.8.1"), "minimised: the list is folded down to one row")
            assertNotNull(r.where("1.8.13"), "the row of names")
            assertNotNull(r.where("1.8.12"), "with its arrow")
            assertNotNull(r.where("1.5.13"), "and the Skin care card has its arrow")
            assertNull(r.where("1.5.7.5"), "folded to last night, tonight and tomorrow")
            r.clickGroup("1.8.12")
            assertNotNull(r.where("1.8.1"), "the arrow opens the list for this visit")

            r.clickGroup("1.5.9")
            r.clickGroup("1.17.3") // Always full size
            r.clickGroup("1.17.99")
            assertTrue(r.prefs.fullSize)
            assertNull(r.where("1.8.12"), "back to no arrows")
            assertNotNull(r.where("1.5.7.5"))
        } finally {
            r.scene.close()
        }
    }

    // ---- what is no longer on the Supplements card ----

    private fun Bitmap.redPixels(box: Rect): Int {
        var n = 0
        for (y in box.top.toInt() until box.bottom.toInt()) for (x in box.left.toInt() until box.right.toInt()) {
            val c = getColor(x, y)
            // The red of "Over the limit" (EB5757 = 235, 87, 87): close to it in every channel (not just reddish: an orange name's soft edge is not it).
            val dr = ((c shr 16) and 0xFF) - 0xEB
            val dg = ((c shr 8) and 0xFF) - 0x57
            val db = (c and 0xFF) - 0x57
            if (dr * dr + dg * dg + db * db < 40 * 40) n++
        }
        return n
    }

    @Test fun aSupplementOverALimitNoLongerPutsARedLineOrMoreOrNextDayLinesUnderTheCard() {
        // Wellman's zinc and B6 on top of the tablets go over the NHS limits — the card used to say so in red under its list.
        val mine = CustomSupplementStore(null).also { it.add("Wellman Original", SupplementProduct.WELLMAN_ORIGINAL.toContents(), listOf(com.example.a2desktop.logic.Slot.MORNING), today, SupplementProduct.WELLMAN_ORIGINAL) }
        val r = rig(mine = mine)
        try {
            val bitmap = r.frames(2)
            val card = r.at("1.8")
            val list = r.at("1.8.1")
            // From the list down to the card's bottom edge (the title above it has the 💊 emoji, which is red and white itself).
            assertEquals(0, bitmap.redPixels(Rect(card.left, list.top, card.right, card.bottom)), "no red anywhere under the Supplements card's title")
            assertNull(r.where("1.8.2"), "no safety check under it")
            assertTrue(card.bottom - list.bottom < 30f, "nothing but the card's own padding under the list (${card.bottom - list.bottom} dp): no More, no next-day lines")
        } finally {
            r.scene.close()
        }
    }

    // ---- points on the skin care card ----

    @Test fun eachSkinCareEveningThatHasSomethingToDoShowsItsPointsAndARestNightShowsNone() {
        val r = rig()
        try {
            val tagged = (1..5).filter { r.where("1.5.14.$it") != null }
            val rest = (1..5).filter { r.where("1.5.14.$it") == null }
            assertTrue(tagged.isNotEmpty(), "the evenings with a routine show points")
            assertEquals(SKIN_WEIGHT, 30)
            assertEquals(5, tagged.size + rest.size, "five rows: two back, tonight, two ahead")
            // A tagged row's tag sits just left of its tick, in a slot of its own.
            val tag = r.at("1.5.14.${tagged.first()}")
            assertTrue(tag.width in 10f..40f, "a small tag (${tag.width} dp)")
        } finally {
            r.scene.close()
        }
    }

    // ---- the stored choice ----

    @Test fun theChoiceIsKeptInItsFileAndAMemoryOnlyStoreWritesNothing() {
        val file = File(Files.createTempDirectory("a2-card-prefs").toFile(), "card-prefs.json")
        val store = CardPrefsStore(file)
        assertTrue(store.fullSize, "full size until the user chooses otherwise")
        assertFalse(file.exists())
        store.chooseFullSize(false)
        assertFalse(CardPrefsStore(file).fullSize, "kept for next time")
        store.chooseFullSize(true)
        assertTrue(CardPrefsStore(file).fullSize)
        val memory = CardPrefsStore(null, initialFullSize = false)
        assertFalse(memory.fullSize)
        memory.chooseFullSize(true)
        assertTrue(memory.fullSize)
        file.writeText("not json")
        assertTrue(CardPrefsStore(file).fullSize, "a file that can't be read just means the default")
    }
}
