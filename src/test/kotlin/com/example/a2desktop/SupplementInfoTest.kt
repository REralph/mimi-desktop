package com.example.a2desktop

import com.example.a2desktop.logic.alongsideLine
import com.example.a2desktop.logic.mixNotes
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.logic.CustomContent
import com.example.a2desktop.logic.CustomSupplement
import com.example.a2desktop.logic.Ingredient
import com.example.a2desktop.logic.Slot
import com.example.a2desktop.logic.Supplement
import com.example.a2desktop.logic.SupplementInfo
import com.example.a2desktop.logic.SupplementProduct
import com.example.a2desktop.logic.UNKNOWN_SUPPLEMENT_INFO
import com.example.a2desktop.logic.infoFor
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** What the "!" popups say: that every supplement has a full one, and a few facts in them agree with the limits the safety check uses. */
class SupplementInfoTest {
    private fun SupplementInfo.allText(): String = (listOf(whatItIs) + main + other + goodToKnow).joinToString("\n")

    private fun assertComplete(name: String, info: SupplementInfo) {
        assertTrue(info.emoji.isNotBlank(), "$name has an emoji")
        assertTrue(info.whatItIs.length > 30, "$name says what it is")
        assertTrue(info.main.isNotEmpty(), "$name says why it is taken")
        assertTrue(info.goodToKnow.isNotEmpty(), "$name has something good to know")
        (info.main + info.other + info.goodToKnow).forEach { assertTrue(it.isNotBlank() && it.length < 420, "$name: a bullet is empty or runs on: \"$it\"") }
    }

    @Test fun everyBuiltInSupplementHasAFullPopup() {
        Supplement.entries.forEach { assertComplete(it.short, infoFor(it)) }
    }

    @Test fun everyIngredientHasAFullPopup() {
        Ingredient.entries.forEach { assertComplete(it.label, infoFor(it)) }
    }

    @Test fun wellmanHasAFullPopup() {
        SupplementProduct.entries.forEach { assertComplete(it.label, infoFor(it)) }
    }

    @Test fun thePopupsAreDifferentForDifferentThings() {
        val texts = Supplement.entries.map { infoFor(it).whatItIs }
        assertEquals(texts.size, texts.toSet().size, "no two built-in supplements share a description")
        val ingredientTexts = Ingredient.entries.map { infoFor(it).whatItIs }
        assertEquals(ingredientTexts.size, ingredientTexts.toSet().size)
    }

    @Test fun theLimitsThePopupsQuoteAreTheOnesTheSafetyCheckUses() {
        // The safety check's limits are the ones in the Ingredient/Nutrient tables; a popup that quotes a different number would contradict it.
        val quoted = mapOf(
            Supplement.ZINC to "25 mg", Supplement.MAGNESIUM_B6 to "400 mg", Supplement.VITAMIN_D3 to "100 µg", Supplement.VITAMIN_D3_4000 to "100 µg",
            Supplement.VITAMIN_K2 to "1,000 µg", Supplement.BEEF_ORGANS to "1,500 µg",
        )
        quoted.forEach { (supplement, text) -> assertTrue(infoFor(supplement).allText().contains(text), "${supplement.short} should quote $text") }
        mapOf(
            Ingredient.VITAMIN_C to "1,000 mg", Ingredient.VITAMIN_E to "540 mg", Ingredient.IRON to "17 mg", Ingredient.CALCIUM to "1,500 mg",
            Ingredient.SELENIUM to "350 µg", Ingredient.IODINE to "500 µg", Ingredient.VITAMIN_B12 to "2,000 µg", Ingredient.FOLIC_ACID to "1 mg",
            Ingredient.BIOTIN to "900 µg", Ingredient.THIAMIN to "100 mg", Ingredient.RIBOFLAVIN to "40 mg", Ingredient.PANTOTHENIC_ACID to "200 mg",
            Ingredient.MANGANESE to "4 mg", Ingredient.BETA_CAROTENE to "7 mg", Ingredient.VITAMIN_B6 to "10 mg", Ingredient.COPPER to "10 mg",
        ).forEach { (ingredient, text) -> assertTrue(infoFor(ingredient).allText().contains(text), "${ingredient.label} should quote $text") }
    }

    @Test fun theRiskyOnesCarryTheirWarnings() {
        assertTrue(infoFor(Supplement.VITAMIN_K2).allText().contains("warfarin"))
        assertTrue(infoFor(Ingredient.VITAMIN_K).allText().contains("warfarin"))
        assertTrue(infoFor(Supplement.OMEGA_3).allText().contains("blood thinner"))
        assertTrue(infoFor(Ingredient.BETA_CAROTENE).allText().contains("smokers", ignoreCase = true))
        assertTrue(infoFor(Ingredient.IRON).allText().contains("children"))
        assertTrue(infoFor(Ingredient.FOLIC_ACID).allText().contains("B12"))
        assertTrue(infoFor(Ingredient.BIOTIN).allText().contains("blood tests"))
        assertTrue(infoFor(Supplement.CREATINE).allText().contains("kidney"))
    }

    @Test fun ashwagandhaCarriesTheSafetyWarningsTheUkRegulatorAndTheTrialsGive() {
        listOf(infoFor(SupplementProduct.ASHWAGANDHA_KSM66), infoFor(Ingredient.ASHWAGANDHA)).forEach { info ->
            val text = info.allText()
            assertTrue(text.contains("Food Standards Agency") && text.contains("no safe level"), "the UK regulator's position: $text")
            assertTrue(text.contains("pregnant") && text.contains("liver condition"), "who is told to avoid it")
            assertTrue(text.contains("thyroid"), "thyroid hormones")
            assertTrue(text.contains("yellow skin"), "the sign of liver trouble to act on")
            assertTrue(text.contains("cortisol") && text.contains("sleep"), "what it is taken for")
            assertTrue(text.contains("paid for by the makers"), "the strength-training claims are flagged as maker-funded")
            assertTrue(info.goodToKnow.size >= 4)
        }
        assertTrue(infoFor(SupplementProduct.ASHWAGANDHA_KSM66).allText().contains("600 mg of extract"), "the dose worked out from 9,000 mg at 15:1")
        assertTrue(infoFor(SupplementProduct.ASHWAGANDHA_KSM66).allText().contains("check your pack", ignoreCase = true))
    }

    @Test fun wellmanSaysItAddsToTheSameThingsYourOtherTabletsGive() {
        val text = infoFor(SupplementProduct.WELLMAN_ORIGINAL).allText()
        assertTrue(text.contains("B6") && text.contains("zinc") && text.contains("safety check"), text)
    }

    @Test fun anAddedSupplementGetsItsProductsPopupElseItsIngredientsElseTheOneForUnknowns() {
        fun added(product: String?, vararg contents: CustomContent) = CustomSupplement("c1", "x", contents.toList(), listOf(Slot.MORNING), LocalDate.of(2026, 11, 16), product)
        assertEquals(infoFor(SupplementProduct.WELLMAN_ORIGINAL), infoFor(added("WELLMAN_ORIGINAL", CustomContent(Ingredient.VITAMIN_C, "Vitamin C", 60.0))), "the product's, not its first ingredient's")
        assertEquals(infoFor(Ingredient.IRON), infoFor(added(null, CustomContent(Ingredient.IRON, "Iron", 14.0))))
        assertEquals(infoFor(Ingredient.CALCIUM), infoFor(added(null, CustomContent(null, "?", 0.0), CustomContent(Ingredient.CALCIUM, "Calcium", 500.0))), "the first ingredient Mimi knows")
        assertSame(UNKNOWN_SUPPLEMENT_INFO, infoFor(added(null, CustomContent(null, "Ashwagandha", 0.0, "300 mg"))))
        assertNotEquals(UNKNOWN_SUPPLEMENT_INFO, infoFor(Ingredient.IRON))
        assertTrue(UNKNOWN_SUPPLEMENT_INFO.main.isEmpty() && UNKNOWN_SUPPLEMENT_INFO.goodToKnow.isNotEmpty())
    }

    // ---- the clove ones and what a supplement is taken with (2026-11-24) ----

    @Test fun bothCloveEntriesHaveAFullPopupThatSaysWholeClovesUpToThreeADayAndTheBloodThinnerWarning() {
        listOf(SupplementProduct.CLOVE_WATER, SupplementProduct.CLOVE_CHEWED).forEach { product ->
            val text = infoFor(product).allText()
            assertTrue(text.contains("three cloves a day"), "${product.short} says the user's own limit: up to three a day")
            assertTrue(text.contains("blood thinner"), "${product.short} warns about blood thinners")
            assertTrue(text.contains("whole cloves", ignoreCase = true), "${product.short} says to keep to whole cloves")
            assertTrue(text.contains("not a published limit"), "${product.short} doesn't pass the three-a-day off as an official limit")
        }
        assertTrue(infoFor(SupplementProduct.CLOVE_WATER).allText().contains("cold water"), "the water one is made with cold water the night before")
        assertNotEquals(infoFor(SupplementProduct.CLOVE_WATER).whatItIs, infoFor(SupplementProduct.CLOVE_CHEWED).whatItIs)
    }

    @Test fun anAddedCloveGetsItsOwnPopupNotTheUnknownOne() {
        val clove = CustomSupplement("c3", "Clove water", emptyList(), listOf(Slot.MORNING), LocalDate.of(2026, 11, 24), "CLOVE_WATER")
        assertEquals(infoFor(SupplementProduct.CLOVE_WATER), infoFor(clove))
    }

    @Test fun theMorningShotGetsANoteForTheVinegarAndTheTurmericAndOneAboutTheLimitAndNothingAboutGarlicOrCayenne() {
        val notes = mixNotes(CustomSupplementStore.MORNING_SHOT)
        val text = notes.joinToString("\n")
        assertTrue(text.contains("Apple cider vinegar is acidic") && text.contains("Dilute"), "vinegar: dilute it")
        assertTrue(text.contains("Turmeric") && text.contains("liver"), "turmeric")
        assertFalse(text.contains("Cayenne") || text.contains("garlic", ignoreCase = true), "the garlic and the cayenne are their own rows now, not in the shot")
        assertTrue(notes.last().contains("no limit for any of these"), "and that none of it is counted in the safety check")
        assertEquals(3, notes.size)
    }

    @Test fun aLineWithAllFourOfTheOldShotsThingsStillGetsANoteForEachAndOneAboutTheStomach() {
        val notes = mixNotes(CustomSupplementStore.FIRST_SHOT)
        val text = notes.joinToString("\n")
        assertTrue(text.contains("Apple cider vinegar is acidic") && text.contains("Dilute"), "vinegar: dilute it")
        assertTrue(text.contains("Turmeric") && text.contains("liver"), "turmeric")
        assertTrue(text.contains("Cayenne") && text.contains("reflux"), "cayenne")
        assertTrue(text.contains("garlic", ignoreCase = true) && text.contains("blood thinners"), "garlic")
        assertTrue(text.contains("a lot for an empty stomach"), "vinegar + cayenne + garlic together")
        assertTrue(notes.last().contains("no limit for any of these"), "and that none of it is counted in the safety check")
        assertEquals(6, notes.size)
    }

    @Test fun theGarlicAndTheCayenneEachHaveAFullPopupWithTheirOwnCautionsAndNoInventedLimit() {
        val garlic = infoFor(SupplementProduct.CHOPPED_GARLIC)
        val cayenne = infoFor(SupplementProduct.CAYENNE_POWDER)
        assertEquals("🧄", garlic.emoji)
        assertEquals("🌶️", cayenne.emoji)
        listOf(garlic, cayenne).forEach { info ->
            assertTrue(info.whatItIs.isNotBlank() && info.main.isNotEmpty() && info.goodToKnow.isNotEmpty(), "a real popup, not the unknown one")
            assertTrue(info.allText().contains("blood thinner"), "both warn about blood thinners")
            assertTrue(info.allText().contains("no limit for"), "both say Mimi has no limit and counts nothing")
            assertNotEquals(UNKNOWN_SUPPLEMENT_INFO, info)
        }
        assertTrue(garlic.allText().contains("allicin") && garlic.allText().contains("ten minutes"), "garlic: stand ten minutes so the allicin forms")
        assertTrue(garlic.allText().contains("saquinavir"), "garlic: the HIV medicine")
        assertTrue(cayenne.allText().contains("capsaicin") && cayenne.allText().contains("reflux"), "cayenne: it burns and can worsen reflux")
        assertTrue(cayenne.allText().contains("theophylline"), "cayenne: the asthma medicine")
        assertNotEquals(garlic.whatItIs, cayenne.whatItIs)
    }

    @Test fun anAddedGarlicOrCayenneGetsItsOwnPopupNotTheUnknownOne() {
        val garlic = CustomSupplement("c5", "Chopped garlic", emptyList(), listOf(Slot.EVENING), LocalDate.of(2026, 11, 26), "CHOPPED_GARLIC")
        val cayenne = CustomSupplement("c6", "Cayenne powder", emptyList(), listOf(Slot.EVENING), LocalDate.of(2026, 11, 26), "CAYENNE_POWDER")
        assertEquals(infoFor(SupplementProduct.CHOPPED_GARLIC), infoFor(garlic))
        assertEquals(infoFor(SupplementProduct.CAYENNE_POWDER), infoFor(cayenne))
    }

    @Test fun theLineUnderANameReadsWithUnlessItIsAlreadyALabelledLine() {
        assertEquals("with a glass of water", alongsideLine("a glass of water"))
        assertEquals("with raw garlic", alongsideLine("  raw garlic "), "spaces are trimmed")
        assertEquals("Morning shot: apple cider vinegar, turmeric, creatine", alongsideLine(CustomSupplementStore.MORNING_SHOT), "a labelled line is shown as written")
        assertEquals("", alongsideLine(""))
        assertEquals("", alongsideLine("   "))
    }

    @Test fun nothingIsSaidAboutWhatIsNotRecognisedOrNotThere() {
        assertEquals(emptyList(), mixNotes(""))
        assertEquals(emptyList(), mixNotes("a glass of water"))
        assertEquals(2, mixNotes("Turmeric").size, "the one note and the no-limit line")
        assertEquals(mixNotes("garlic"), mixNotes("GARLIC"), "capital letters don't matter")
        assertTrue(mixNotes("apple cider vinegar").none { it.contains("a lot for an empty stomach") }, "the stomach note needs two sharp ones")
    }
}
