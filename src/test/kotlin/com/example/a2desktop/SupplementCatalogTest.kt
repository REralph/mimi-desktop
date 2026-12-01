package com.example.a2desktop

import com.example.a2desktop.logic.BUILT_IN_ROUTINE
import com.example.a2desktop.logic.CARD_NAME_MAX
import com.example.a2desktop.logic.cardName
import com.example.a2desktop.logic.CustomContent
import com.example.a2desktop.logic.CustomDose
import com.example.a2desktop.logic.CustomSupplement
import com.example.a2desktop.logic.FoodAdvice
import com.example.a2desktop.logic.Ingredient
import com.example.a2desktop.logic.NoteLevel
import com.example.a2desktop.logic.Slot
import com.example.a2desktop.logic.SupplementProduct
import com.example.a2desktop.logic.VitaminSettings
import com.example.a2desktop.logic.Verdict
import com.example.a2desktop.logic.clashAtMeal
import com.example.a2desktop.logic.combinedChecks
import com.example.a2desktop.logic.customDosesOn
import com.example.a2desktop.logic.dosesOn
import com.example.a2desktop.logic.matchIngredient
import com.example.a2desktop.logic.planSlots
import com.example.a2desktop.logic.previewSupplement
import com.example.a2desktop.logic.suggestedDoses
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * What Mimi knows about the vitamins and minerals added with the + button: the limits (from the NHS pages, written out here from their
 * wording, not read back from the code), reading a typed name, splitting a daily amount over the day, choosing the times, and how an added
 * supplement counts in the day's safety check together with the built-in tablets.
 */
class SupplementCatalogTest {
    private val tuesday = LocalDate.of(2027, 1, 12) // a Tuesday in vitamin D season: not a softgel day
    private val settings = VitaminSettings()

    private fun custom(id: String, vararg contents: Pair<Ingredient, Double>, slots: List<Slot> = listOf(Slot.MORNING), on: LocalDate = tuesday.minusDays(30)) =
        CustomSupplement(id, id, contents.map { (i, d) -> CustomContent(i, i.label, d) }, slots, on)

    // ---- the limits ----

    @Test fun theLimitsAreTheOnesTheNhsPagesGive() {
        // (limit in the ingredient's own unit) written out from the NHS wording.
        val expected = mapOf(
            Ingredient.VITAMIN_C to 1000.0, // mg: less than 1,000 mg a day
            Ingredient.VITAMIN_E to 540.0, // mg: 540 mg (800 IU) or less
            Ingredient.THIAMIN to 100.0, // mg
            Ingredient.RIBOFLAVIN to 40.0, // mg
            Ingredient.PANTOTHENIC_ACID to 200.0, // mg
            Ingredient.VITAMIN_B12 to 2000.0, // µg: 2 mg or less
            Ingredient.FOLIC_ACID to 1000.0, // µg: 1 mg or less
            Ingredient.BIOTIN to 900.0, // µg: 0.9 mg or less
            Ingredient.IRON to 17.0, // mg
            Ingredient.CALCIUM to 1500.0, // mg
            Ingredient.IODINE to 500.0, // µg: 0.5 mg or less
            Ingredient.SELENIUM to 350.0, // µg
            Ingredient.MANGANESE to 4.0, // mg
            Ingredient.CHROMIUM to 10000.0, // µg: 10 mg or less
            Ingredient.BETA_CAROTENE to 7.0, // mg
            // the ones that share a built-in nutrient keep that nutrient's limit
            Ingredient.VITAMIN_D to 100.0, Ingredient.VITAMIN_K to 1000.0, Ingredient.VITAMIN_A to 1500.0, Ingredient.VITAMIN_B6 to 10.0,
            Ingredient.MAGNESIUM to 400.0, Ingredient.ZINC to 25.0, Ingredient.COPPER to 10.0, Ingredient.OMEGA_3 to 3.0,
        )
        expected.forEach { (ingredient, limit) -> assertEquals(limit, ingredient.limit, "${ingredient.label}'s limit") }
        assertNull(Ingredient.CREATINE.limit, "creatine has a usual dose, not a limit")
        assertEquals(5.0, Ingredient.CREATINE.usualMax)
        assertNull(Ingredient.ASHWAGANDHA.limit, "no limit exists for ashwagandha: the UK Food Standards Agency says no safe level has been established")
        assertTrue(Ingredient.ASHWAGANDHA.rule.contains("Food Standards Agency"))
        assertEquals(expected.size + 2, Ingredient.entries.size, "every ingredient is covered here (creatine and ashwagandha have no limit)")
        Ingredient.entries.forEach { assertTrue(it.rule.isNotBlank() || it == Ingredient.CREATINE, "${it.label} says where its limit comes from") }
    }

    @Test fun unitsConvertIntoTheIngredientsOwnUnit() {
        assertEquals(1000.0, Ingredient.VITAMIN_C.toBase(1.0, "g"))
        assertEquals(500.0, Ingredient.VITAMIN_C.toBase(500.0, "mg"))
        assertEquals(2000.0, Ingredient.VITAMIN_B12.toBase(2.0, "mg"))
        assertEquals(1000.0, Ingredient.VITAMIN_B12.toBase(1000.0, "mcg"), "mcg is µg")
        assertEquals(10.0, Ingredient.VITAMIN_D.toBase(400.0, "IU")!!, 1e-9, "400 IU is 10 µg")
        assertEquals(3.0, Ingredient.OMEGA_3.toBase(3000.0, "mg"))
        assertNull(Ingredient.VITAMIN_C.toBase(100.0, "IU"), "an IU only means something for vitamin D")
        assertNull(Ingredient.IRON.toBase(10.0, "tablets"))
    }

    // ---- reading a typed name ----

    @Test fun aTypedNameIsMatchedToTheIngredientItIsAbout() {
        val cases = mapOf(
            "Vitamin C 500mg" to Ingredient.VITAMIN_C, "vitamin c" to Ingredient.VITAMIN_C, "Ester-C" to Ingredient.VITAMIN_C,
            "Vitamin B12" to Ingredient.VITAMIN_B12, "B12" to Ingredient.VITAMIN_B12, "Methylcobalamin" to Ingredient.VITAMIN_B12,
            "Vitamin B1" to Ingredient.THIAMIN, "Thiamine" to Ingredient.THIAMIN, "Vitamin B2" to Ingredient.RIBOFLAVIN,
            "Vitamin B6" to Ingredient.VITAMIN_B6, "pyridoxine" to Ingredient.VITAMIN_B6,
            "Iron bisglycinate" to Ingredient.IRON, "Ferrous sulphate" to Ingredient.IRON, "Calcium citrate" to Ingredient.CALCIUM,
            "Vitamin D3" to Ingredient.VITAMIN_D, "Vitamin D3 1000 IU" to Ingredient.VITAMIN_D, "Vitamin K2 MK-7" to Ingredient.VITAMIN_K,
            "Zinc picolinate" to Ingredient.ZINC, "Magnesium glycinate" to Ingredient.MAGNESIUM, "Fish oil" to Ingredient.OMEGA_3,
            "Omega-3" to Ingredient.OMEGA_3, "Creatine monohydrate" to Ingredient.CREATINE, "Folic acid" to Ingredient.FOLIC_ACID,
            "Folate" to Ingredient.FOLIC_ACID, "Biotin 5000" to Ingredient.BIOTIN, "Selenium" to Ingredient.SELENIUM, "Iodine" to Ingredient.IODINE,
            "Vitamin E" to Ingredient.VITAMIN_E, "Beta-carotene" to Ingredient.BETA_CAROTENE, "Chromium picolinate" to Ingredient.CHROMIUM,
            "Ashwagandha" to Ingredient.ASHWAGANDHA, "Withania somnifera" to Ingredient.ASHWAGANDHA, "KSM-66" to Ingredient.ASHWAGANDHA,
            "Ashwagandha KSM 66® 9000 mg (15:1), Organic Root Extract with 5% Withanolides, Ashwagandha High Strength, Only 1 Capsule Daily, Vegan, No Additives" to Ingredient.ASHWAGANDHA,
        )
        cases.forEach { (name, ingredient) -> assertEquals(ingredient, matchIngredient(name), "\"$name\"") }
    }

    @Test fun aNameMimiDoesNotKnowMatchesNothing() {
        listOf("", "  ", "Rhodiola", "Collagen", "Probiotic", "Environment", "Ironman", "Vitamin Z").forEach { assertNull(matchIngredient(it), "\"$it\"") }
    }

    // ---- splitting a daily amount ----

    @Test fun anAmountOverTheMostWorthTakingAtOnceIsSplit() {
        assertEquals(1, suggestedDoses(Ingredient.VITAMIN_C, 400.0))
        assertEquals(1, suggestedDoses(Ingredient.VITAMIN_C, 500.0), "exactly the most at once is one dose")
        assertEquals(2, suggestedDoses(Ingredient.VITAMIN_C, 501.0))
        assertEquals(2, suggestedDoses(Ingredient.VITAMIN_C, 1000.0))
        assertEquals(3, suggestedDoses(Ingredient.VITAMIN_C, 1100.0))
        assertEquals(3, suggestedDoses(Ingredient.VITAMIN_C, 5000.0), "never more than three")
        assertEquals(3, suggestedDoses(Ingredient.CALCIUM, 1500.0))
        assertEquals(2, suggestedDoses(Ingredient.CALCIUM, 600.0))
        assertEquals(1, suggestedDoses(Ingredient.CREATINE, 5.0), "nothing to split for one with no such advice")
        assertEquals(1, suggestedDoses(null, 300.0))
    }

    // ---- choosing the times ----

    @Test fun eachIngredientGoesAtItsOwnTimeWhenNothingGetsInTheWay() {
        fun at(i: Ingredient) = planSlots(listOf(i), 1, null, emptyMap())
        assertEquals(listOf(Slot.MORNING), at(Ingredient.VITAMIN_C).slots)
        assertEquals(listOf(Slot.MORNING), at(Ingredient.IRON).slots)
        assertEquals(listOf(Slot.EVENING), at(Ingredient.CALCIUM).slots)
        assertEquals(listOf(Slot.EVENING), at(Ingredient.MAGNESIUM).slots)
        assertEquals(listOf(Slot.MIDDAY), at(Ingredient.ZINC).slots)
        assertTrue(at(Ingredient.CALCIUM).notes.isEmpty())
    }

    @Test fun twoOrThreeDosesAreSpreadOverTheDay() {
        assertEquals(listOf(Slot.MORNING, Slot.EVENING), planSlots(listOf(Ingredient.VITAMIN_C), 2, null, emptyMap()).slots)
        assertEquals(listOf(Slot.MORNING, Slot.MIDDAY, Slot.EVENING), planSlots(listOf(Ingredient.CALCIUM), 3, null, emptyMap()).slots)
        assertEquals(listOf(Slot.EVENING), planSlots(listOf(Ingredient.VITAMIN_C), 1, Slot.EVENING, emptyMap()).slots, "a time the user chose is kept")
    }

    @Test fun somethingThatClashesWithAMealMovesToTheNearestFreeOne() {
        assertTrue(clashAtMeal(Ingredient.IRON, Ingredient.CALCIUM) && clashAtMeal(Ingredient.CALCIUM, Ingredient.IRON), "either way round")
        assertTrue(clashAtMeal(Ingredient.IRON, Ingredient.ZINC))
        assertTrue(clashAtMeal(Ingredient.CALCIUM, Ingredient.ZINC))
        assertFalse(clashAtMeal(Ingredient.ZINC, Ingredient.COPPER), "that is a matter of weeks, not of one meal")
        assertFalse(clashAtMeal(Ingredient.VITAMIN_C, Ingredient.IRON), "vitamin C helps iron")

        // Iron wants the morning, calcium is already there: it goes to midday.
        val moved = planSlots(listOf(Ingredient.IRON), 1, null, mapOf(Slot.MORNING to setOf(Ingredient.CALCIUM)))
        assertEquals(listOf(Slot.MIDDAY), moved.slots)
        assertTrue(moved.notes.single().contains("Moved to midday"), moved.notes.toString())
        // With the real built-in routine (zinc at midday) a calcium that wants the evening, when iron is there, goes to the morning.
        val calcium = planSlots(listOf(Ingredient.CALCIUM), 1, null, BUILT_IN_ROUTINE + (Slot.EVENING to (BUILT_IN_ROUTINE.getValue(Slot.EVENING) + Ingredient.IRON)))
        assertEquals(listOf(Slot.MORNING), calcium.slots, "midday has the zinc tablet, evening has the iron")
    }

    @Test fun aChosenTimeIsNotMovedButTheClashIsSaid() {
        val plan = planSlots(listOf(Ingredient.IRON), 1, Slot.MORNING, mapOf(Slot.MORNING to setOf(Ingredient.CALCIUM)))
        assertEquals(listOf(Slot.MORNING), plan.slots)
        assertEquals(1, plan.notes.size)
        val spread = planSlots(listOf(Ingredient.IRON), 2, null, mapOf(Slot.MORNING to setOf(Ingredient.CALCIUM)))
        assertEquals(listOf(Slot.MORNING, Slot.EVENING), spread.slots, "a split can't move its doses")
        assertEquals(1, spread.notes.size)
    }

    @Test fun theSameIngredientIsNotAClashWithItself() {
        val plan = planSlots(listOf(Ingredient.ZINC), 1, null, BUILT_IN_ROUTINE)
        assertEquals(listOf(Slot.MIDDAY), plan.slots)
        assertTrue(plan.notes.isEmpty())
    }

    // ---- what is in Wellman ----

    @Test fun wellmanHasWhatTheListingSaysAndEverythingIsInItsOwnUnit() {
        val wellman = SupplementProduct.WELLMAN_ORIGINAL.contents.toMap()
        assertEquals(9.0, wellman[Ingredient.VITAMIN_B6])
        assertEquals(15.0, wellman[Ingredient.ZINC])
        assertEquals(10.0, wellman[Ingredient.VITAMIN_D])
        assertEquals(750.0, wellman[Ingredient.VITAMIN_A])
        assertEquals(60.0, wellman[Ingredient.MAGNESIUM])
        assertEquals(6.0, wellman[Ingredient.IRON])
        assertEquals(1.0, wellman[Ingredient.COPPER])
        assertEquals(150.0, wellman[Ingredient.SELENIUM])
        assertEquals(400.0, wellman[Ingredient.FOLIC_ACID])
        assertEquals(9.0, wellman[Ingredient.VITAMIN_B12])
        assertEquals(20, wellman.size)
        assertEquals(SupplementProduct.WELLMAN_ORIGINAL, SupplementProduct.fromName("WELLMAN_ORIGINAL"))
        assertNull(SupplementProduct.fromName("nothing"))
    }

    // ---- counting them in the day's check ----

    @Test fun addingWellmanPutsB6AndZincOverTheNhsLimitsAndLeavesOtherThingsAlone() {
        val lines = dosesOn(tuesday, settings, trained = false, zinc = true)
        val wellman = CustomSupplement("c1", "Wellman", SupplementProduct.WELLMAN_ORIGINAL.toContents(), listOf(Slot.MORNING), tuesday.minusDays(1), "WELLMAN_ORIGINAL")
        val before = combinedChecks(lines, emptyList(), tuesday).associateBy { it.label }
        val after = combinedChecks(lines, listOf(wellman), tuesday).associateBy { it.label }

        assertEquals(Verdict.CLOSE, before.getValue("Vitamin B6").verdict, "8.3 mg from the Solgar tablet alone is already 83% of the NHS 10 mg")
        assertEquals(25.0 / 3.0 + 9.0, after.getValue("Vitamin B6").amount, 1e-9)
        assertEquals(Verdict.OVER, after.getValue("Vitamin B6").verdict, "17.3 mg is over the NHS 10 mg")
        assertEquals(40.0, after.getValue("Zinc").amount, 1e-9)
        assertEquals(Verdict.OVER, after.getValue("Zinc").verdict, "25 mg tablet + 15 mg")
        assertEquals(20.0, after.getValue("Vitamin D").amount, 1e-9, "10 µg tablet + 10 µg")
        assertEquals(Verdict.WITHIN, after.getValue("Vitamin D").verdict)
        assertEquals(400.0 / 3.0 + 60.0, after.getValue("Magnesium").amount, 1e-9)
        assertEquals(Verdict.WITHIN, after.getValue("Magnesium").verdict)
        assertEquals(Verdict.WITHIN, after.getValue("Vitamin A").verdict, "750 µg + the organ capsules' 69 µg, under 1,500")
        // The nutrients only the added supplement has come after the built-in ones, each with its own limit.
        assertEquals(6.0, after.getValue("Iron").amount)
        assertEquals(Verdict.WITHIN, after.getValue("Iron").verdict)
        assertEquals(150.0, after.getValue("Selenium").amount)
        assertEquals(3.0, after.getValue("Manganese").amount)
        assertEquals(Verdict.WITHIN, after.getValue("Manganese").verdict, "3 of 4 mg is 75%")
        val labels = after.keys.toList()
        assertTrue(labels.indexOf("Zinc") < labels.indexOf("Iron"), "built-in nutrients first: $labels")
        // What the built-in tablets alone gave doesn't move.
        assertEquals(before.getValue("Creatine").amount, after.getValue("Creatine").amount)
    }

    @Test fun anAddedSupplementCountsOnlyFromTheDayItWasAdded() {
        val lines = dosesOn(tuesday, settings, trained = false, zinc = true)
        val vitaminC = custom("c1", Ingredient.VITAMIN_C to 500.0, on = tuesday)
        assertEquals(500.0, combinedChecks(lines, listOf(vitaminC), tuesday).first { it.label == "Vitamin C" }.amount)
        assertTrue(combinedChecks(lines, listOf(vitaminC), tuesday.minusDays(1)).none { it.label == "Vitamin C" }, "the day before it was added")
        assertTrue(combinedChecks(lines, listOf(vitaminC), tuesday.plusDays(40)).any { it.label == "Vitamin C" }, "and every day after")
    }

    @Test fun twoAddedSupplementsWithTheSameIngredientAreOneTotal() {
        val lines = dosesOn(tuesday, settings, trained = false, zinc = false)
        val total = combinedChecks(lines, listOf(custom("c1", Ingredient.IRON to 10.0), custom("c2", Ingredient.IRON to 9.0)), tuesday).first { it.label == "Iron" }
        assertEquals(19.0, total.amount)
        assertEquals(Verdict.OVER, total.verdict, "over the NHS 17 mg")
    }

    @Test fun somethingMimiDoesNotKnowIsNeverCounted() {
        val lines = dosesOn(tuesday, settings, trained = false, zinc = true)
        val unknown = CustomSupplement("c1", "Ashwagandha", listOf(CustomContent(null, "Ashwagandha", 0.0, "300 mg")), listOf(Slot.MORNING), tuesday)
        assertEquals(combinedChecks(lines, emptyList(), tuesday), combinedChecks(lines, listOf(unknown), tuesday))
    }

    // ---- the + button's calculation ----

    @Test fun aBigDailyAmountIsSplitAndTheTotalIsCheckedAgainstTheLimit() {
        val lines = dosesOn(tuesday, settings, trained = false, zinc = false)
        val p = previewSupplement(Ingredient.VITAMIN_C, null, 1000.0, null, null, emptyList(), lines, tuesday)
        assertEquals(2, p.doses)
        assertEquals(listOf(Slot.MORNING, Slot.EVENING), p.plan.slots)
        assertTrue(p.notes.any { it.level == NoteLevel.INFO && it.text.contains("500 mg") && it.text.contains("2 doses of 500 mg") }, p.notes.toString())
        val check = p.checks.single()
        assertEquals("Vitamin C", check.label)
        assertEquals(1000.0, check.amount)
        assertEquals(Verdict.CLOSE, check.verdict, "exactly the limit is at the limit, not over it")
        assertEquals(Verdict.OVER, previewSupplement(Ingredient.VITAMIN_C, null, 1200.0, null, null, emptyList(), lines, tuesday).checks.single().verdict)
        assertEquals(Verdict.WITHIN, previewSupplement(Ingredient.VITAMIN_C, null, 200.0, null, null, emptyList(), lines, tuesday).checks.single().verdict)
        assertEquals(FoodAdvice.ANY, p.food)
    }

    @Test fun theTotalIncludesWhatTheRoutineAlreadyGives() {
        val lines = dosesOn(tuesday, settings, trained = false, zinc = true)
        val p = previewSupplement(Ingredient.ZINC, null, 10.0, null, null, emptyList(), lines, tuesday)
        assertEquals(35.0, p.checks.single().amount, "25 mg from the zinc tablet + 10 mg")
        assertEquals(Verdict.OVER, p.checks.single().verdict)
        // ... and what was added before.
        val withVitaminC = previewSupplement(Ingredient.VITAMIN_C, null, 300.0, null, null, listOf(custom("c1", Ingredient.VITAMIN_C to 600.0)), lines, tuesday)
        assertEquals(900.0, withVitaminC.checks.single().amount)
        assertEquals(Verdict.CLOSE, withVitaminC.checks.single().verdict)
    }

    @Test fun aSplitTheUserChoseIsRespectedButAnOversizedDoseIsSaid() {
        val lines = dosesOn(tuesday, settings, trained = false, zinc = false)
        val one = previewSupplement(Ingredient.VITAMIN_C, null, 1000.0, 1, null, emptyList(), lines, tuesday)
        assertEquals(1, one.doses)
        assertTrue(one.notes.any { it.level == NoteLevel.CAUTION && it.text.contains("more than the 500 mg") }, one.notes.toString())
        val two = previewSupplement(Ingredient.VITAMIN_C, null, 1000.0, 2, null, emptyList(), lines, tuesday)
        assertTrue(two.notes.none { it.level == NoteLevel.CAUTION }, "two doses of 500 mg is fine")
    }

    @Test fun somethingMimiDoesNotKnowGetsPlainDefaultsAndNoCheck() {
        val p = previewSupplement(null, null, 0.0, null, null, emptyList(), emptyList(), tuesday)
        assertEquals(listOf(Slot.MORNING), p.plan.slots)
        assertEquals(FoodAdvice.WITH_MEAL, p.food)
        assertTrue(p.checks.isEmpty())
    }

    @Test fun aProductPreviewShowsOnlyTheTotalsThatAreCloseToOrOverTheirLimits() {
        val lines = dosesOn(tuesday, settings, trained = false, zinc = true)
        val p = previewSupplement(null, SupplementProduct.WELLMAN_ORIGINAL, 0.0, null, null, emptyList(), lines, tuesday)
        assertEquals(listOf("Vitamin B6", "Zinc"), p.checks.map { it.label }.sorted(), p.checks.toString())
        assertTrue(p.checks.all { it.verdict == Verdict.OVER })
        assertEquals(1, p.doses)
        assertEquals(listOf(Slot.MORNING), p.plan.slots, "nothing in the morning clashes with it")
        // On a day without the zinc tablet only B6 is over.
        val noZinc = previewSupplement(null, SupplementProduct.WELLMAN_ORIGINAL, 0.0, null, null, emptyList(), dosesOn(tuesday, settings, false, zinc = false), tuesday)
        assertEquals(listOf("Vitamin B6"), noZinc.checks.map { it.label })
    }

    // ---- ashwagandha: something with no limit ----

    @Test fun somethingWithNoLimitHasNoRowInTheSafetyCheck() {
        val lines = dosesOn(tuesday, settings, trained = false, zinc = true)
        val ksm = CustomSupplement("c2", "Ashwagandha KSM-66", SupplementProduct.ASHWAGANDHA_KSM66.toContents(), listOf(Slot.EVENING), tuesday.minusDays(1), "ASHWAGANDHA_KSM66")
        assertEquals(combinedChecks(lines, emptyList(), tuesday), combinedChecks(lines, listOf(ksm), tuesday), "nothing to check it against, so no green bar that says well within")
    }

    @Test fun ashwagandhaGoesInTheEveningWithAMealAndSaysItHasNoLimit() {
        val lines = dosesOn(tuesday, settings, trained = false, zinc = false)
        val p = previewSupplement(Ingredient.ASHWAGANDHA, null, 600.0, null, null, emptyList(), lines, tuesday)
        assertEquals(listOf(Slot.EVENING), p.plan.slots)
        assertEquals(FoodAdvice.WITH_MEAL, p.food)
        assertTrue(p.checks.isEmpty())
        assertTrue(p.notes.any { it.level == NoteLevel.CAUTION && it.text.contains("Food Standards Agency") }, p.notes.toString())
        val product = previewSupplement(null, SupplementProduct.ASHWAGANDHA_KSM66, 0.0, null, null, emptyList(), lines, tuesday)
        assertEquals(listOf(Slot.EVENING), product.plan.slots)
        assertTrue(product.checks.isEmpty())
        assertTrue(product.notes.any { it.text.contains("Food Standards Agency") })
    }

    @Test fun somethingWithALimitOrAUsualDoseGetsNoNoLimitNote() {
        val lines = dosesOn(tuesday, settings, trained = false, zinc = false)
        assertTrue(previewSupplement(Ingredient.VITAMIN_C, null, 500.0, null, null, emptyList(), lines, tuesday).notes.none { it.text.contains("Food Standards Agency") })
        assertTrue(previewSupplement(Ingredient.CREATINE, null, 5.0, null, null, emptyList(), lines, tuesday).notes.none { it.level == NoteLevel.CAUTION })
    }

    @Test fun theKsm66ProductIsAboutSixHundredMilligramsOfExtract() {
        // 9,000 mg at 15:1 is 9,000 / 15 = 600 mg of extract (5% = 30 mg withanolides): worked out from the pack's wording, and said to be checked.
        val contents = SupplementProduct.ASHWAGANDHA_KSM66.contents.single()
        assertEquals(Ingredient.ASHWAGANDHA, contents.first)
        assertEquals(9000.0 / 15.0, contents.second)
        assertTrue(SupplementProduct.ASHWAGANDHA_KSM66.directions.contains("check your pack"))
    }

    // ---- the name on the card ----

    @Test fun aLongNameIsCutShortOnTheCard() {
        val title = "Ashwagandha KSM 66® 9000 mg (15:1), Organic Root Extract with 5% Withanolides, Ashwagandha High Strength, Only 1 Capsule Daily, Vegan, No Additives"
        assertEquals("Ashwagandha KSM 66® 9000 mg…", cardName(title), "what comes before the first comma, cut at a space")
        assertEquals("Vitamin C", cardName("Vitamin C"))
        assertEquals("Wellman Original", cardName("  Wellman Original  "))
        assertEquals("Iron", cardName("Iron, 14 mg"), "only what comes before the first comma")
        assertEquals(", x", cardName(", x"), "a name that starts with a comma keeps all of it (there is nothing before the comma to keep)")
        listOf(title, "A".repeat(80), "word ".repeat(30)).forEach { assertTrue(cardName(it).length <= CARD_NAME_MAX, "\"${cardName(it)}\" is ${cardName(it).length}") }
        assertTrue(cardName("A".repeat(80)).endsWith("…"))
    }

    @Test fun theRowTextUsesTheShortName() {
        val s = CustomSupplement("c2", "Ashwagandha KSM 66® 9000 mg (15:1), Organic Root Extract", emptyList(), listOf(Slot.EVENING), tuesday)
        assertEquals("Ashwagandha KSM 66® 9000 mg…", CustomDose(s, 0).rowText)
        assertEquals("Ashwagandha KSM 66® 9000 mg… 1/2", CustomDose(s.copy(slots = listOf(Slot.MORNING, Slot.EVENING)), 0).rowText)
    }

    // ---- the doses on the card ----

    @Test fun eachDoseOfAnAddedSupplementHasItsOwnTickKeyAndRowText() {
        val two = CustomSupplement("c7", "Vitamin C", listOf(CustomContent(Ingredient.VITAMIN_C, "Vitamin C", 1000.0)), listOf(Slot.MORNING, Slot.EVENING), tuesday)
        val one = custom("c8", Ingredient.IRON to 14.0, on = tuesday)
        val doses = customDosesOn(listOf(two, one), tuesday)
        assertEquals(listOf("c7#0", "c7#1", "c8#0"), doses.map { it.key })
        assertEquals(listOf("Vitamin C 1/2", "Vitamin C 2/2", "c8"), doses.map { it.rowText })
        assertEquals(listOf(Slot.MORNING, Slot.EVENING, Slot.MORNING), doses.map { it.slot })
        assertEquals("500 mg", two.perDoseText())
        assertEquals("14 mg", one.perDoseText())
        assertNull(CustomSupplement("p", "p", SupplementProduct.WELLMAN_ORIGINAL.toContents(), listOf(Slot.MORNING), tuesday).perDoseText(), "a product has no single amount")
        assertTrue(customDosesOn(listOf(two), tuesday.minusDays(1)).isEmpty(), "nothing before it was added")
        assertNotNull(CustomDose(two, 1))
    }
}
