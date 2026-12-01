package com.example.a2desktop

import com.example.a2desktop.link.LinkAddedContent
import com.example.a2desktop.link.LinkAddedSupplement
import com.example.a2desktop.link.LinkCare
import com.example.a2desktop.link.LinkCareCommand
import com.example.a2desktop.link.LinkVitamins
import com.example.a2desktop.logic.ADDED_MAX_DOSES
import com.example.a2desktop.logic.AddedContent
import com.example.a2desktop.logic.AddedDose
import com.example.a2desktop.logic.AddedSupplement
import com.example.a2desktop.logic.CARD_NAME_MAX
import com.example.a2desktop.logic.CareState
import com.example.a2desktop.logic.Slot
import com.example.a2desktop.logic.VitaminState
import com.example.a2desktop.logic.addedDosesOn
import com.example.a2desktop.logic.cardName
import com.example.a2desktop.logic.careChangedKeys
import com.example.a2desktop.logic.careKeysOf
import com.example.a2desktop.logic.nextPhoneAddedId
import com.example.a2desktop.logic.toAdded
import com.example.a2desktop.logic.toWire
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

/**
 * The supplements the user adds with the + button, as the care record the phone keeps and the desktop shows holds them (2026-12-01, "any supplement added must sync to the phone and vice versa"): the supplements and what is
 * ticked on them travel in [VitaminState] like every other supplement, with the commands that change them, the merge, the wire form and the keys the phone stamps. (The same code is the phone's: the interop test checks the files
 * are the same.)
 */
class AddedSupplementsTest {
    private val today = LocalDate.of(2026, 12, 1)
    private fun day(back: Int) = today.minusDays(back.toLong())

    private val wellman = AddedSupplement("c1", "Vitabiotics Wellman Original", listOf("MORNING"), day(10), "WELLMAN_ORIGINAL", listOf(AddedContent("ZINC", "Zinc", 15.0)))
    private val omega = AddedSupplement("p1", "Cod liver oil", listOf("MORNING", "EVENING"), day(3))

    @Test fun aDoseIsOneTickAndTwoDosesADayAreNumbered() {
        assertEquals(1, wellman.doses)
        assertEquals(2, omega.doses)
        assertEquals("c1#0", wellman.doseKey(0))
        assertEquals("Vitabiotics Wellman Original", AddedDose(wellman, 0).rowText)
        assertEquals("Cod liver oil 1/2", AddedDose(omega, 0).rowText)
        assertEquals("Cod liver oil 2/2", AddedDose(omega, 1).rowText)
        assertEquals(Slot.EVENING, omega.slotOf(1))
        assertEquals(Slot.MORNING, omega.slotOf(7), "a dose that isn't there is the morning rather than a crash")
    }

    @Test fun anAddedSupplementIsOnThePlanFromTheDayItWasAddedAndNotBefore() {
        assertTrue(!wellman.scheduledOn(day(11)))
        assertTrue(wellman.scheduledOn(day(10)) && wellman.scheduledOn(today))
        assertEquals(listOf("c1#0"), addedDosesOn(listOf(wellman, omega), day(5)).map { it.key })
        assertEquals(listOf("c1#0", "p1#0", "p1#1"), addedDosesOn(listOf(wellman, omega), day(2)).map { it.key }, "in the order added, a dose each")
    }

    @Test fun aLongShopTitleIsCutForTheCardAtItsFirstCommaOrAtTheLimit() {
        assertEquals("Ashwagandha KSM 66®", cardName("Ashwagandha KSM 66®, Organic Root Extract with 5% Withanolides"))
        val long = cardName("Super Strength Omega 3 Fish Oil High Dose Triple Strength")
        assertTrue(long.length <= CARD_NAME_MAX && long.endsWith("…"), long)
    }

    @Test fun thePhoneHandsOutItsOwnIdsAndNeverOneTheDesktopDoes() {
        assertEquals("p1", nextPhoneAddedId(emptyList()))
        assertEquals("p1", nextPhoneAddedId(listOf(wellman)), "the desktop's c1 doesn't count")
        assertEquals("p2", nextPhoneAddedId(listOf(wellman, omega)))
        assertEquals("p8", nextPhoneAddedId(listOf(omega.copy(id = "p7"))))
    }

    @Test fun setAddsThenReplacesInPlaceAndRemoveTakesItsTicksAway() {
        var v = VitaminState().setAdded(wellman).setAdded(omega)
        assertEquals(listOf("c1", "p1"), v.added.map { it.id })
        v = v.setAdded(wellman.copy(slots = listOf("EVENING")))
        assertEquals(listOf("c1", "p1"), v.added.map { it.id }, "changing one keeps its place")
        assertEquals(listOf("EVENING"), v.added.first().slots)
        v = v.setAddedTaken(day(1), "c1#0", true).setAddedTaken(day(1), "p1#1", true).setAddedTaken(day(2), "c1#0", true)
        assertEquals(setOf("c1#0", "p1#1"), v.addedTaken[day(1)])
        v = v.removeAdded("c1")
        assertEquals(listOf("p1"), v.added.map { it.id })
        assertEquals(mapOf(day(1) to setOf("p1#1")), v.addedTaken, "its ticks went with it, the other's stayed")
        assertTrue(v.removeAdded("nothing") === v, "taking away what isn't there changes nothing")
    }

    @Test fun aTickIsSetNotFlippedSoARequestThatArrivesTwiceDoesNoHarm() {
        val once = VitaminState().setAdded(wellman).setAddedTaken(today, "c1#0", true)
        assertTrue(once.setAddedTaken(today, "c1#0", true) === once)
        val back = once.setAddedTaken(today, "c1#0", false)
        assertTrue(back.addedTaken.isEmpty(), "taken back, the day is empty again")
        assertTrue(back.setAddedTaken(today, "c1#0", false) === back)
    }

    @Test fun theCommandsMakeTheSameChangesAsTheFunctions() {
        var care = CareState()
        care = care.apply(listOf(LinkCareCommand("vit.addedSet", added = wellman.toWire()), LinkCareCommand("vit.addedSet", added = omega.toWire())))
        assertEquals(listOf("c1", "p1"), care.vitamins.added.map { it.id })
        care = care.apply(listOf(LinkCareCommand("vit.addedTake", today.toEpochDay(), name = "p1#0", flag = true)))
        assertEquals(setOf("p1#0"), care.vitamins.addedTaken[today])
        care = care.apply(listOf(LinkCareCommand("vit.addedTake", today.toEpochDay(), name = "p1#0", flag = false)))
        assertTrue(care.vitamins.addedTaken.isEmpty())
        care = care.apply(listOf(LinkCareCommand("vit.addedRemove", name = "c1")))
        assertEquals(listOf("p1"), care.vitamins.added.map { it.id })
        // Half-written commands change nothing.
        val same = care.apply(listOf(LinkCareCommand("vit.addedSet"), LinkCareCommand("vit.addedRemove"), LinkCareCommand("vit.addedTake", today.toEpochDay(), name = "p1#0")))
        assertEquals(care, same)
    }

    @Test fun theRecordTravelsAndComesBackTheSameAndAnUnknownTimeOfDayIsLeftOut() {
        val care = CareState(vitamins = VitaminState().setAdded(wellman).setAdded(omega).setAddedTaken(day(1), "c1#0", true).setAddedTaken(day(1), "p1#1", true))
        val wire = care.toWire()
        assertEquals(listOf("c1", "p1"), wire.vitamins.added.map { it.id })
        assertEquals(mapOf(day(1).toEpochDay() to listOf("c1#0", "p1#1")), wire.vitamins.addedTaken)
        val sent = json.encodeToString(LinkCare.serializer(), wire)
        assertEquals(care.vitamins, CareState.fromWire(json.decodeFromString(LinkCare.serializer(), sent)).vitamins)
        fun shopItem(id: String, name: String, vararg slots: String) = LinkAddedSupplement(id, name, slots.toList(), addedOn = 0)
        val odd = LinkVitamins(added = listOf(
            shopItem("x1", "Fine", "EVENING", "NOT_A_TIME"), shopItem("x2", "No times", "NOT_A_TIME"),
            shopItem("x3", "  ", "MORNING"), shopItem("x4", "Four", "MORNING", "MIDDAY", "EVENING", "TRAINING"), shopItem("x1", "Again", "MORNING"),
        ))
        val read = VitaminState.fromWire(odd).added
        assertEquals(listOf("x1", "x4"), read.map { it.id }, "one with no usable time, no name, or an id already seen is left out")
        assertEquals(listOf("EVENING"), read.first().slots, "a time of day this version doesn't know is dropped")
        assertEquals(ADDED_MAX_DOSES, read.last().doses, "at most three doses a day")
    }

    @Test fun anOlderRecordWithNoAddedSupplementsReadsAsNone() {
        val old = json.decodeFromString<LinkVitamins>("""{"zincEveryDay":true,"marks":{}}""")
        assertTrue(VitaminState.fromWire(old).added.isEmpty())
        assertNull(CareState.fromWire(LinkCare(vitamins = old)).vitamins.added.firstOrNull())
    }

    @Test fun joiningTwoRecordsKeepsEverythingAddedOnEitherSideAndTheOwnCopyOfOneBothHave() {
        val phone = VitaminState().setAdded(omega).setAdded(wellman.copy(name = "Phone's name for it")).setAddedTaken(day(1), "p1#0", true)
        val desktop = VitaminState().setAdded(wellman).setAddedTaken(day(1), "c1#0", true).setAddedTaken(day(2), "c1#0", true)
        val joined = phone.mergedWith(desktop)
        assertEquals(listOf("p1", "c1"), joined.added.map { it.id })
        assertEquals("Phone's name for it", joined.added.first { it.id == "c1" }.name, "the one that does the merging wins on a clash")
        assertEquals(setOf("p1#0", "c1#0"), joined.addedTaken[day(1)])
        assertEquals(setOf("c1#0"), joined.addedTaken[day(2)])
    }

    @Test fun eachSupplementAndEachTickIsAThingOfItsOwnForTheWhichChangeWinsRule() {
        assertEquals(listOf("vit:added:c1"), careKeysOf(LinkCareCommand("vit.addedSet", added = wellman.toWire())))
        assertEquals(listOf("vit:added:c1"), careKeysOf(LinkCareCommand("vit.addedRemove", name = "c1")))
        assertEquals(listOf("vit:atake:${day(1).toEpochDay()}:c1#0"), careKeysOf(LinkCareCommand("vit.addedTake", day(1).toEpochDay(), name = "c1#0", flag = true)))
        assertTrue(careKeysOf(LinkCareCommand("vit.addedTake", name = "c1#0")).isEmpty())
        val before = CareState(vitamins = VitaminState().setAdded(wellman).setAddedTaken(day(1), "c1#0", true))
        val after = CareState(vitamins = before.vitamins.setAdded(omega).setAdded(wellman.copy(slots = listOf("EVENING"))).setAddedTaken(day(1), "c1#0", false).setAddedTaken(day(2), "p1#0", true))
        assertEquals(
            setOf("vit:added:p1", "vit:added:c1", "vit:atake:${day(1).toEpochDay()}:c1#0", "vit:atake:${day(2).toEpochDay()}:p1#0"),
            careChangedKeys(before, after),
        )
        assertTrue(careChangedKeys(before, before).isEmpty())
    }

    @Test fun theNewFieldIsNeverSentToAnOlderPhoneUnlessItIsUsed() {
        val encoder = Json { encodeDefaults = true }
        val plain = encoder.encodeToString(LinkCareCommand.serializer(), LinkCareCommand("vit.setMark", 5, supplement = "ZINC", flag = true))
        assertTrue("added" !in plain, "an ordinary command carries no 'added' field: $plain")
        val withIt = encoder.encodeToString(LinkCareCommand.serializer(), LinkCareCommand("vit.addedSet", added = wellman.toWire()))
        assertTrue("\"added\"" in withIt && "Wellman" in withIt, withIt)
        assertEquals(wellman, json.decodeFromString(LinkCareCommand.serializer(), withIt).added?.toAdded())
    }

    @Test fun whatIsInASupplementTravelsWithItSoTheDesktopsSafetyCheckSurvivesTheTrip() {
        val back = wellman.toWire().toAdded()
        assertEquals(wellman, back)
        assertEquals(listOf(AddedContent("ZINC", "Zinc", 15.0)), back!!.contents)
        assertEquals(LinkAddedContent("ZINC", "Zinc", 15.0), wellman.toWire().contents.single())
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
}
