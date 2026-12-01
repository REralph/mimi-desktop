package com.example.a2desktop

import com.example.a2desktop.data.SkinCareStore
import com.example.a2desktop.link.LinkSkinCare
import com.example.a2desktop.logic.EveningKind
import com.example.a2desktop.logic.Product
import com.example.a2desktop.logic.REMOVABLE_PRODUCTS
import com.example.a2desktop.logic.SeasonalUv
import com.example.a2desktop.logic.SkinCareLog
import com.example.a2desktop.logic.WorkSchedule
import com.example.a2desktop.logic.availableKinds
import com.example.a2desktop.logic.insteadWithout
import com.example.a2desktop.logic.planRoutine
import com.example.a2desktop.logic.planSkinCare
import com.example.a2desktop.logic.possibleWithout
import com.example.a2desktop.logic.withoutProducts
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Taking a product off the skin-care list (the gear on the Skin care card): which evenings can still happen, what the others become, the whole plan with a product
 * gone, and that the removed products are kept on this PC in a file of their own that nothing else touches.
 */
class SkinProductsTest {
    private val dir: File = Files.createTempDirectory("a2-skin-products").toFile()
    private val file = File(dir, "skincare.json")
    private val removedFile = File(dir, "skincare-removed.json")

    @AfterTest fun cleanUp() {
        dir.deleteRecursively()
    }

    /** Forty nights from Mon 2 Nov 2026 (UV is low in November, so nothing holds back an exfoliating night) with nothing recorded and no work times. */
    private fun plan() = planSkinCare(LocalDate.of(2026, 11, 2), 40, SkinCareLog(), WorkSchedule.EMPTY, SeasonalUv)

    // ---- which evenings can happen ----

    @Test fun onlyTheFiveBuiltInProductsCanBeTakenOffAndTheSunscreenCannot() {
        assertEquals(setOf(Product.GLYCOLIC, Product.TONER, Product.NIACINAMIDE, Product.VITAMIN_C, Product.MOISTURISER), REMOVABLE_PRODUCTS.toSet())
        assertFalse(Product.SUNSCREEN in REMOVABLE_PRODUCTS, "the sunscreen is only advice, not one of the user's products")
    }

    @Test fun anEveningNeedsEveryProductItPutsOn() {
        assertTrue(EveningKind.entries.all { it.possibleWithout(emptySet()) }, "nothing removed: every evening is possible")
        assertFalse(EveningKind.GLYCOLIC.possibleWithout(setOf(Product.GLYCOLIC)))
        assertTrue(EveningKind.TONER.possibleWithout(setOf(Product.GLYCOLIC)))
        assertFalse(EveningKind.CALM.possibleWithout(setOf(Product.NIACINAMIDE)))
        assertFalse(EveningKind.BRIGHTEN.possibleWithout(setOf(Product.VITAMIN_C)))
        assertFalse(EveningKind.BOTH.possibleWithout(setOf(Product.VITAMIN_C)), "both serums needs both")
        assertFalse(EveningKind.BOTH.possibleWithout(setOf(Product.NIACINAMIDE)))
        assertTrue(EveningKind.REST.possibleWithout(REMOVABLE_PRODUCTS.toSet()), "a rest night needs nothing, and always happens")
        assertTrue(EveningKind.GLYCOLIC.possibleWithout(setOf(Product.MOISTURISER)), "the moisturiser is a last step, not a reason to lose an evening")
    }

    @Test fun anEveningThatCantHappenBecomesTheNearestOneThatCan() {
        assertEquals(EveningKind.TONER, EveningKind.GLYCOLIC.insteadWithout(setOf(Product.GLYCOLIC)))
        assertEquals(EveningKind.GLYCOLIC, EveningKind.TONER.insteadWithout(setOf(Product.TONER)))
        assertEquals(EveningKind.BRIGHTEN, EveningKind.CALM.insteadWithout(setOf(Product.NIACINAMIDE)))
        assertEquals(EveningKind.CALM, EveningKind.BRIGHTEN.insteadWithout(setOf(Product.VITAMIN_C)))
        assertEquals(EveningKind.BRIGHTEN, EveningKind.BOTH.insteadWithout(setOf(Product.NIACINAMIDE)))
        assertEquals(EveningKind.CALM, EveningKind.BOTH.insteadWithout(setOf(Product.VITAMIN_C)))
        assertEquals(EveningKind.REST, EveningKind.GLYCOLIC.insteadWithout(setOf(Product.GLYCOLIC, Product.TONER)), "no exfoliant left: a blank night")
        assertEquals(EveningKind.REST, EveningKind.BOTH.insteadWithout(setOf(Product.NIACINAMIDE, Product.VITAMIN_C)))
        assertEquals(EveningKind.GLYCOLIC, EveningKind.GLYCOLIC.insteadWithout(setOf(Product.TONER)), "an evening that can still happen stays as it is")
    }

    @Test fun theChoicesLeftOfferOnlyEveningsThatCanHappen() {
        assertEquals(EveningKind.entries, availableKinds(emptySet()))
        assertFalse(EveningKind.GLYCOLIC in availableKinds(setOf(Product.GLYCOLIC)))
        assertEquals(listOf(EveningKind.GLYCOLIC, EveningKind.TONER, EveningKind.BRIGHTEN, EveningKind.REST), availableKinds(setOf(Product.NIACINAMIDE)), "no niacinamide night and no both-serums night")
        assertTrue(EveningKind.REST in availableKinds(REMOVABLE_PRODUCTS.toSet()), "a rest night is always there")
    }

    // ---- the whole plan ----

    @Test fun withNothingRemovedThePlanIsExactlyAsItWas() {
        val base = plan()
        assertEquals(base, base.withoutProducts(emptySet()))
    }

    @Test fun theBasePlanUsesBothExfoliantsAndBothSerumsSoTheTestsBelowMeanSomething() {
        val kinds = plan().map { it.eveningKind }.toSet()
        assertTrue(EveningKind.GLYCOLIC in kinds && EveningKind.TONER in kinds, "both exfoliants: $kinds")
        assertTrue(EveningKind.CALM in kinds && EveningKind.BRIGHTEN in kinds && EveningKind.BOTH in kinds, "all three serum nights: $kinds")
        assertTrue(EveningKind.REST in kinds)
    }

    @Test fun withoutTheFindleyTreatmentEveryExfoliatingNightIsTheTonerOnTheSameNights() {
        val base = plan()
        val without = base.withoutProducts(setOf(Product.GLYCOLIC))
        assertTrue(without.none { it.eveningKind == EveningKind.GLYCOLIC }, "no Findley night is left")
        assertEquals(base.filter { it.eveningKind.exfoliation }.map { it.date }, without.filter { it.eveningKind.exfoliation }.map { it.date }, "the same nights are exfoliating nights: the spacing is untouched")
        without.filter { it.date in base.filter { b -> b.eveningKind == EveningKind.GLYCOLIC }.map { b -> b.date } }.forEach {
            assertEquals(EveningKind.TONER, it.eveningKind, "${it.date}: the toner goes where the Findley treatment was")
            assertEquals(listOf(Product.TONER, Product.MOISTURISER), it.evening)
            assertEquals(Product.TONER, it.exfoliant)
        }
        assertTrue(without.all { Product.GLYCOLIC !in it.evening })
        assertEquals(base.map { it.eveningKind }.filter { !it.exfoliation }, without.map { it.eveningKind }.filter { !it.exfoliation }, "serum and rest nights are as they were")
    }

    @Test fun withoutTheTonerEveryExfoliatingNightIsTheFindleyTreatment() {
        val without = plan().withoutProducts(setOf(Product.TONER))
        assertTrue(without.none { it.eveningKind == EveningKind.TONER })
        assertTrue(without.any { it.eveningKind == EveningKind.GLYCOLIC })
        assertTrue(without.all { Product.TONER !in it.evening })
    }

    @Test fun withNoExfoliantLeftThoseNightsAreBlankRestNights() {
        val base = plan()
        val without = base.withoutProducts(setOf(Product.GLYCOLIC, Product.TONER))
        assertTrue(without.none { it.eveningKind.exfoliation })
        base.filter { it.eveningKind.exfoliation }.forEach { b ->
            val day = without.first { it.date == b.date }
            assertEquals(EveningKind.REST, day.eveningKind, "${b.date} was exfoliating")
            assertEquals(listOf(Product.MOISTURISER), day.evening, "just the moisturiser")
            assertTrue(day.why.contains("off your list"), day.why)
        }
    }

    @Test fun withoutOneSerumTheOtherGoesOnItsNightsAndOnTheHeavierNight() {
        val base = plan()
        val without = base.withoutProducts(setOf(Product.NIACINAMIDE))
        assertTrue(without.none { it.eveningKind == EveningKind.CALM || it.eveningKind == EveningKind.BOTH })
        base.filter { it.eveningKind == EveningKind.CALM || it.eveningKind == EveningKind.BOTH }.forEach { b ->
            assertEquals(EveningKind.BRIGHTEN, without.first { it.date == b.date }.eveningKind, "${b.date}: Vitamin C instead")
        }
        assertTrue(without.all { Product.NIACINAMIDE !in it.evening })
    }

    @Test fun withoutBothSerumsTheirNightsAreRestNights() {
        val base = plan()
        val without = base.withoutProducts(setOf(Product.NIACINAMIDE, Product.VITAMIN_C))
        assertTrue(without.none { it.eveningKind.serum })
        base.filter { it.eveningKind.serum }.forEach { assertEquals(EveningKind.REST, without.first { d -> d.date == it.date }.eveningKind) }
        assertEquals(base.count { it.eveningKind.exfoliation }, without.count { it.eveningKind.exfoliation }, "exfoliating nights are untouched")
    }

    @Test fun withoutTheMoisturiserNoEveningPutsItOn() {
        val without = plan().withoutProducts(setOf(Product.MOISTURISER))
        assertTrue(without.all { Product.MOISTURISER !in it.evening })
        assertEquals(plan().map { it.eveningKind }, without.map { it.eveningKind }, "no evening changes: it is only a last step")
        assertTrue(without.first { it.eveningKind == EveningKind.REST }.evening.isEmpty(), "a rest night puts nothing on")
    }

    @Test fun withEveryProductRemovedEveryEveningIsABlankRestNight() {
        val without = plan().withoutProducts(REMOVABLE_PRODUCTS.toSet())
        assertTrue(without.all { it.eveningKind == EveningKind.REST && it.evening.isEmpty() })
    }

    @Test fun aNightThatBecomesARestNightIsNeverMissed() {
        val exfoliating = plan().first { it.eveningKind.exfoliation }.copy(missed = true)
        assertTrue(exfoliating.missed)
        assertFalse(exfoliating.withoutProducts(setOf(Product.GLYCOLIC, Product.TONER)).missed, "a rest night has nothing to put on, so nothing to miss")
        assertTrue(exfoliating.withoutProducts(setOf(Product.NIACINAMIDE)).missed, "but a night that still has something on stays missed")
    }

    @Test fun theLineSayingWhyNamesWhatWasSwapped() {
        val day = plan().first { it.eveningKind == EveningKind.GLYCOLIC }
        val swapped = day.withoutProducts(setOf(Product.GLYCOLIC))
        assertTrue(swapped.why.contains("Glycolic toner") && swapped.why.contains("Findley glycolic") && swapped.why.contains("off your list"), swapped.why)
        assertEquals(day.why, day.withoutProducts(setOf(Product.TONER)).why, "nothing swapped: the words are the plan's own")
    }

    // ---- what the store keeps ----

    @Test fun aRemovedProductIsKeptInItsOwnFileAndComesBackAfterARestart() {
        val first = SkinCareStore(file)
        first.retire(Product.GLYCOLIC)
        assertEquals(setOf(Product.GLYCOLIC), first.retired)
        assertTrue(removedFile.exists(), "kept in skincare-removed.json beside the record")
        assertFalse(file.exists(), "and the skin-care record itself, which the phone keeps in step, is not touched")
        assertEquals(setOf(Product.GLYCOLIC), SkinCareStore(file).retired, "still removed after a restart")
        first.restore(Product.GLYCOLIC)
        assertTrue(first.retired.isEmpty())
        assertTrue(SkinCareStore(file).retired.isEmpty(), "and put back for good")
    }

    @Test fun onlyBuiltInProductsCanBeRemovedAndRemovingTwiceChangesNothing() {
        val skin = SkinCareStore(file)
        skin.retire(Product.SUNSCREEN)
        assertTrue(skin.retired.isEmpty(), "the sunscreen is not a product of theirs")
        skin.retire(Product.TONER)
        skin.retire(Product.TONER)
        assertEquals(setOf(Product.TONER), skin.retired)
        skin.restore(Product.GLYCOLIC) // not removed: nothing happens
        assertEquals(setOf(Product.TONER), skin.retired)
    }

    @Test fun whatThePhoneSendsNeverBringsARemovedProductBack() {
        val skin = SkinCareStore(file)
        skin.retire(Product.GLYCOLIC)
        skin.applyRemote(LinkSkinCare(glycolicNights = listOf(LocalDate.of(2026, 11, 2).toEpochDay())))
        assertEquals(setOf(Product.GLYCOLIC), skin.retired, "the phone's own plan still has the Findley treatment; the PC keeps leaving it out")
        assertEquals(setOf(Product.GLYCOLIC), SkinCareStore(file).retired)
    }

    @Test fun anUnreadableRemovedFileJustMeansNothingIsRemoved() {
        removedFile.writeText("not json at all")
        assertTrue(SkinCareStore(file).retired.isEmpty())
        removedFile.writeText("""{"removed":["GLYCOLIC","NO_SUCH_PRODUCT","SUNSCREEN"]}""")
        assertEquals(setOf(Product.GLYCOLIC), SkinCareStore(file).retired, "unknown names and the sunscreen are ignored")
    }

    @Test fun theStoresPlanIsThePlanWithTheRemovedProductsLeftOut() {
        val skin = SkinCareStore(null)
        val today = LocalDate.of(2026, 11, 11)
        skin.ensureStarted(today)
        val before = skin.plan(today, 20, WorkSchedule.EMPTY, SeasonalUv)
        assertEquals(planRoutine(today, skin.startedOn, 20, skin.log, WorkSchedule.EMPTY, SeasonalUv, skin.confirmFrom), before, "nothing removed: the shared plan, untouched")
        skin.retire(Product.GLYCOLIC)
        val after = skin.plan(today, 20, WorkSchedule.EMPTY, SeasonalUv)
        assertNotEquals(before, after)
        assertTrue(after.none { it.eveningKind == EveningKind.GLYCOLIC })
        assertEquals(EveningKind.TONER, after.first { it.date == today }.eveningKind, "tonight, which was the Findley treatment, is the toner")
    }
}
