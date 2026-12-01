package com.example.a2desktop

import com.example.a2desktop.data.CareSender
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.data.promoteToSharedSupplements
import com.example.a2desktop.data.sampleSnapshot
import com.example.a2desktop.link.EditResult
import com.example.a2desktop.link.LINK_FEATURE_BEGUN_SUPPLEMENTS
import com.example.a2desktop.link.LinkCare
import com.example.a2desktop.link.LinkCareCommand
import com.example.a2desktop.link.LinkEditReply
import com.example.a2desktop.link.LinkVitamins
import com.example.a2desktop.logic.BEGUN_SUPPLEMENTS
import com.example.a2desktop.logic.CareState
import com.example.a2desktop.logic.CustomDose
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.Slot
import com.example.a2desktop.logic.Supplement
import com.example.a2desktop.logic.SupplementProduct
import com.example.a2desktop.logic.VitaminSettings
import com.example.a2desktop.logic.VitaminState
import com.example.a2desktop.logic.careChangedKeys
import com.example.a2desktop.logic.careKeysOf
import com.example.a2desktop.logic.checkDay
import com.example.a2desktop.logic.dosesOn
import com.example.a2desktop.logic.infoFor
import com.example.a2desktop.logic.planZinc
import com.example.a2desktop.logic.vitaminEntries
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The clove and the garlic as supplements both apps keep (2026-11-29, "sync the clove and garlic to the phone too"): on the card only from the day they were begun, every evening, nothing counted in the safety check; begun and
 * un-begun by a command in the shared care record; and the hand-over of the PC's own entries to a phone that keeps them.
 */
class BegunSupplementsTest {
    private val clove = Supplement.CLOVE
    private val garlic = Supplement.GARLIC
    private val tickFrom = LocalDate.of(2026, 11, 5)
    private val today = LocalDate.of(2026, 11, 29)
    private val cloveDay = LocalDate.of(2026, 11, 25)
    private val garlicDay = LocalDate.of(2026, 11, 27)
    private val begun = VitaminSettings(began = mapOf(clove to cloveDay, garlic to garlicDay))

    private fun entries(date: LocalDate, settings: VitaminSettings, marks: Map<Supplement, Boolean> = emptyMap()) =
        vitaminEntries(date, today, settings, trained = false, zinc = planZinc(today, tickFrom, emptySet(), settings, tickFrom = tickFrom), marks = marks, tickFrom = tickFrom)

    private fun stateOf(date: LocalDate, supplement: Supplement, settings: VitaminSettings, marks: Map<Supplement, Boolean> = emptyMap()) =
        entries(date, settings, marks).single { it.supplement == supplement }.state

    // ---- on the card from the day they were begun ----

    @Test fun theCloveAndTheGarlicAreNotOnTheCardUntilTheyAreBegun() {
        listOf(today.minusDays(10), today, today.plusDays(3)).forEach { day ->
            assertEquals(DoseState.NONE, stateOf(day, clove, VitaminSettings()), "no clove on $day before it is begun")
            assertEquals(DoseState.NONE, stateOf(day, garlic, VitaminSettings()), "no garlic on $day before it is begun")
        }
        assertTrue(BEGUN_SUPPLEMENTS == setOf(clove, garlic), "only these two are begun")
        assertTrue(Supplement.entries.size >= 12 && Supplement.entries.indexOf(clove) < Supplement.entries.indexOf(Supplement.AMINO_ACIDS), "they sit with the evening ones, before the training one")
    }

    @Test fun fromItsDayEachIsAnEveningDoseAndBeforeItNothing() {
        assertEquals(DoseState.NONE, stateOf(cloveDay.minusDays(1), clove, begun), "the day before the clove began")
        assertEquals(DoseState.NOT_TAKEN, stateOf(cloveDay, clove, begun), "its first day, unticked, now past: not taken (ticking has begun)")
        assertEquals(DoseState.PLANNED, stateOf(today, clove, begun), "today, unticked, is still to come")
        assertEquals(DoseState.PLANNED, stateOf(today.plusDays(2), clove, begun), "a day to come is planned")
        assertEquals(DoseState.NONE, stateOf(garlicDay.minusDays(1), garlic, begun), "the day before the garlic began (the clove had begun two days earlier)")
        assertEquals(DoseState.NOT_TAKEN, stateOf(garlicDay, garlic, begun))
        assertEquals(Slot.EVENING, clove.slot)
        assertEquals(Slot.EVENING, garlic.slot)
        assertEquals("Clove", clove.short)
        assertEquals("Garlic", garlic.short)
    }

    @Test fun aTickMakesItTakenAndANoMakesItNotTaken() {
        assertEquals(DoseState.TAKEN, stateOf(cloveDay, clove, begun, mapOf(clove to true)))
        assertEquals(DoseState.TAKEN, stateOf(today, garlic, begun, mapOf(garlic to true)))
        assertEquals(DoseState.NOT_TAKEN, stateOf(today, clove, begun, mapOf(clove to false)))
    }

    @Test fun nothingOfTheTwoIsCountedInTheSafetyCheckAndTheOthersAreUnchanged() {
        val before = dosesOn(today, VitaminSettings(), trained = false).filter { it.supplement != clove && it.supplement != garlic }
        val after = dosesOn(today, begun, trained = false)
        assertEquals(before, after.filter { it.supplement != clove && it.supplement != garlic }, "every other supplement reads exactly as before")
        val lines = after.filter { it.supplement == clove || it.supplement == garlic }
        assertEquals(2, lines.size)
        assertTrue(lines.all { it.taken && it.nutrients.isEmpty() && it.amount.isNotBlank() }, "taken, with an amount to read, and no nutrient")
        assertEquals(checkDay(before), checkDay(after), "the day's totals against the limits don't move")
    }

    @Test fun theInfoPopupsSayWhatTheyAre() {
        assertTrue("clove" in infoFor(clove).whatItIs.lowercase())
        assertTrue("garlic" in infoFor(garlic).whatItIs.lowercase())
    }

    // ---- begun and un-begun by a command in the record ----

    private fun begin(supplement: Supplement, day: LocalDate?) =
        if (day != null) LinkCareCommand("vit.begin", day.toEpochDay(), supplement = supplement.name) else LinkCareCommand("vit.begin", supplement = supplement.name, flag = false)

    @Test fun aCommandBeginsASupplementOnADayAndAnotherClearsIt() {
        val started = VitaminState().apply(begin(clove, cloveDay))
        assertEquals(mapOf(clove to cloveDay), started.settings.began)
        assertEquals(started, started.apply(begin(clove, cloveDay)), "sent twice does the same as once")
        assertEquals(mapOf(clove to cloveDay, garlic to garlicDay), started.apply(begin(garlic, garlicDay)).settings.began)
        assertTrue(started.apply(begin(clove, null)).settings.began.isEmpty(), "flag false stops it")
        assertEquals(mapOf(clove to garlicDay), started.apply(begin(clove, garlicDay)).settings.began, "begun again on another day: the day is set, not added")
    }

    @Test fun onlyTheTwoCanBeBegunAndABadCommandChangesNothing() {
        val v = VitaminState()
        assertEquals(v, v.apply(begin(Supplement.ZINC, cloveDay)), "zinc is not begun by a day")
        assertEquals(v, v.apply(LinkCareCommand("vit.begin", cloveDay.toEpochDay(), supplement = "UNOBTAINIUM")))
        assertEquals(v, v.apply(LinkCareCommand("vit.begin", cloveDay.toEpochDay())), "no supplement named")
        assertEquals(v, v.apply(LinkCareCommand("vit.begin", supplement = clove.name)), "no day and no flag")
        assertEquals(v, CareState().apply(listOf(LinkCareCommand("vit.begin", cloveDay.toEpochDay(), supplement = "ZINC"))).vitamins)
    }

    @Test fun theDaysSurviveTheTripToTheWireAndBack() {
        val v = VitaminState(settings = begun).ensureStarted(tickFrom)
        val wire = v.toWire()
        assertEquals(mapOf("CLOVE" to cloveDay.toEpochDay(), "GARLIC" to garlicDay.toEpochDay()), wire.began)
        assertEquals(v.settings.began, VitaminState.fromWire(wire).settings.began)
        // A name this version doesn't know, or one that can't be begun, is skipped.
        val odd = LinkVitamins(began = mapOf("UNOBTAINIUM" to 5L, "ZINC" to 6L, "CLOVE" to cloveDay.toEpochDay()))
        assertEquals(mapOf(clove to cloveDay), VitaminState.fromWire(odd).settings.began)
        assertTrue(LinkVitamins().began.isEmpty(), "an older phone's record has none")
    }

    @Test fun whenTwoRecordsAreJoinedADayTheFirstOneHoldsWins() {
        val mine = VitaminState(settings = VitaminSettings(began = mapOf(clove to cloveDay)))
        val theirs = VitaminState(settings = VitaminSettings(began = mapOf(clove to garlicDay, garlic to garlicDay)))
        assertEquals(mapOf(clove to cloveDay, garlic to garlicDay), mine.mergedWith(theirs).settings.began)
    }

    @Test fun aBeginIsOneThingToTheLaterChangeWinsRule() {
        assertEquals(listOf("vit:setting:began:CLOVE"), careKeysOf(begin(clove, cloveDay)))
        assertEquals(setOf("vit:setting:began:CLOVE"), careChangedKeys(CareState(), CareState(vitamins = VitaminState(settings = VitaminSettings(began = mapOf(clove to cloveDay))))))
        assertTrue(careChangedKeys(CareState(vitamins = VitaminState(settings = begun)), CareState(vitamins = VitaminState(settings = begun))).isEmpty())
        // Clearing a day touches the new supplements' ticks too.
        assertTrue(careKeysOf(LinkCareCommand("vit.resetDay", cloveDay.toEpochDay())).contains("vit:mark:${cloveDay.toEpochDay()}:CLOVE"))
    }

    // ---- the hand-over of the PC's own entries ----

    private val dir: File = Files.createTempDirectory("a2-promote").toFile()

    @AfterTest fun cleanUp() {
        dir.deleteRecursively()
    }

    /** A phone: holds a record, applies what it is sent (when it is the new app), answers with the record — like the app's own link. */
    private inner class FakePhone(val knowsBegun: Boolean = true) {
        var record = VitaminState().ensureStarted(tickFrom)
        var requests = 0
        var unreachable = false
        lateinit var store: VitaminStore

        val sender = CareSender { commands, onDone ->
            requests++
            if (unreachable) {
                onDone(EditResult.Failed("The phone can't be reached.", unreachable = true))
            } else {
                val usable = if (knowsBegun) commands else commands.filter { it.supplement != clove.name && it.supplement != garlic.name }
                record = usable.fold(record) { state, command -> state.apply(command) }
                val answer = record.toWire()
                onDone(EditResult.Done(LinkEditReply(ok = true, care = LinkCare(vitamins = answer))))
                store.applyRemote(answer)
            }
        }
    }

    private class Rig(val phone: FakePhone, val store: DesktopStore, val vitamins: VitaminStore, val mine: CustomSupplementStore) {
        fun promote() = promoteToSharedSupplements(store, vitamins, mine)
    }

    private fun rig(announces: Boolean = true, phone: FakePhone = FakePhone()): Rig {
        val store = DesktopStore(today).also { it.applySnapshot(sampleSnapshot(today).copy(features = if (announces) listOf(LINK_FEATURE_BEGUN_SUPPLEMENTS) else emptyList())) }
        val vitamins = VitaminStore(File(dir, "vitamins.json")).also {
            phone.store = it
            it.sender = phone.sender
            it.applyRemote(phone.record.toWire())
        }
        val mine = CustomSupplementStore(File(dir, "my-supplements.json"))
        return Rig(phone, store, vitamins, mine)
    }

    /** The user's real situation: Clove and Garlic added by hand on their days, Clove ticked once, the others (Clove water, Ashwagandha) beside them. */
    private fun Rig.addTheHandAddedOnes() {
        mine.add("Ashwagandha KSM-66", SupplementProduct.ASHWAGANDHA_KSM66.toContents(), listOf(Slot.EVENING), LocalDate.of(2026, 11, 17), SupplementProduct.ASHWAGANDHA_KSM66)
        mine.add("Clove water", emptyList(), listOf(Slot.MORNING), cloveDay, SupplementProduct.CLOVE_WATER)
        val c = mine.add("Clove", emptyList(), listOf(Slot.EVENING), cloveDay, SupplementProduct.CLOVE_CHEWED)
        mine.add("Garlic", emptyList(), listOf(Slot.EVENING), garlicDay, SupplementProduct.CHOPPED_GARLIC)
        mine.setTaken(cloveDay, CustomDose(c, 0), true)
        mine.setTaken(today.minusDays(1), CustomDose(c, 0), true)
        mine.setNote(CustomSupplementStore.noteKey(c.id), "after dinner")
    }

    @Test fun nothingIsHandedOverUntilThePhoneSaysItKeepsThem() {
        val r = rig(announces = false).also { it.addTheHandAddedOnes() }
        repeat(3) { r.promote() }
        assertEquals(0, r.phone.requests, "the phone was not troubled")
        assertEquals(5 - 1, r.mine.items.size, "all four stay as they were")
        assertTrue(r.vitamins.settings.began.isEmpty())
    }

    @Test fun nothingIsHandedOverWhileThePhonesRecordIsNotBeingFollowed() {
        val r = rig().also { it.addTheHandAddedOnes() }
        r.vitamins.sender = null
        r.promote()
        assertEquals(4, r.mine.items.size)
        assertEquals(0, r.phone.requests)
    }

    @Test fun theFirstStepBeginsThemOnTheDaysTheyWereAddedAndTheEntriesStayUntilThePhoneHoldsEverything() {
        val r = rig().also { it.addTheHandAddedOnes() }
        r.promote()
        assertEquals(mapOf(clove to cloveDay, garlic to garlicDay), r.phone.record.settings.began, "begun in the phone's record on the days they were added here")
        assertEquals(mapOf(clove to cloveDay, garlic to garlicDay), r.vitamins.settings.began, "and shown here from the phone's answer")
        assertEquals(4, r.mine.items.size, "the entries stay until the ticks are across")
        r.promote()
        assertEquals(true, r.phone.record.marks[cloveDay]?.get(clove), "the first tick is ticked on the supplement")
        assertEquals(true, r.phone.record.marks[today.minusDays(1)]?.get(clove), "and the second")
        assertNull(r.phone.record.marks.values.firstNotNullOfOrNull { it[garlic] }, "nothing was ticked for the garlic, so nothing is invented")
    }

    @Test fun inTheEndTheEntriesAreGoneTheOthersAreUntouchedAndTheNoteFollows() {
        val r = rig().also { it.addTheHandAddedOnes() }
        repeat(4) { r.promote() }
        assertEquals(listOf("Ashwagandha KSM-66", "Clove water"), r.mine.items.map { it.name }, "the clove and the garlic are gone from the hand-added list; the clove water and the ashwagandha stay")
        assertEquals("after dinner", r.mine.note(CustomSupplementStore.noteKey(clove)), "the clove's note went with it")
        assertEquals(DoseState.TAKEN, stateIn(r, cloveDay, clove))
        assertEquals(DoseState.NOT_TAKEN, stateIn(r, today.minusDays(2), clove), "an unticked day since it began reads as not taken, as it did before")
        assertEquals(DoseState.NONE, stateIn(r, cloveDay.minusDays(1), clove), "nothing before it began")
        assertEquals(DoseState.PLANNED, stateIn(r, today, garlic))
    }

    private fun stateIn(r: Rig, date: LocalDate, supplement: Supplement) =
        vitaminEntries(date, today, r.vitamins.settings, false, planZinc(today, tickFrom, emptySet(), r.vitamins.settings, tickFrom = tickFrom), r.vitamins.marksOn(date), tickFrom).single { it.supplement == supplement }.state

    @Test fun doingItAgainWhenThereIsNothingLeftChangesNothing() {
        val r = rig().also { it.addTheHandAddedOnes() }
        repeat(4) { r.promote() }
        val requests = r.phone.requests
        val items = r.mine.items
        repeat(3) { r.promote() }
        assertEquals(requests, r.phone.requests, "no more requests")
        assertEquals(items, r.mine.items)
    }

    @Test fun aPhoneThatCannotBeReachedLosesNothing() {
        val phone = FakePhone().also { it.unreachable = true }
        val r = rig(phone = phone).also { it.addTheHandAddedOnes() }
        repeat(3) { r.promote() }
        assertEquals(4, r.mine.items.size, "every hand-added entry is still here")
        assertTrue(r.mine.takenDaysOf(r.mine.items.first { it.name == "Clove" }.id).size == 2, "with its ticks")
        phone.unreachable = false
        repeat(4) { r.promote() }
        assertEquals(2, r.mine.items.size, "and when the phone answers again the hand-over completes")
        assertEquals(true, phone.record.marks[cloveDay]?.get(clove))
    }

    @Test fun anOlderPhoneThatIgnoresTheBeginKeepsEverythingWhereItWas() {
        val phone = FakePhone(knowsBegun = false)
        val r = rig(announces = true, phone = phone).also { it.addTheHandAddedOnes() } // (it would not announce it; this checks the entry is not removed even if it were asked)
        repeat(3) { r.promote() }
        assertEquals(4, r.mine.items.size, "the entries are not taken away because the phone never began them")
        assertTrue(r.vitamins.settings.began.isEmpty())
    }

    @Test fun anEntryTheUserRemovedByHandIsNotBroughtBack() {
        val r = rig()
        r.mine.add("Clove water", emptyList(), listOf(Slot.MORNING), cloveDay, SupplementProduct.CLOVE_WATER)
        repeat(3) { r.promote() }
        assertTrue(r.phone.record.settings.began.isEmpty(), "no hand-added clove: nothing to begin")
        assertFalse(r.mine.items.isEmpty())
    }

    @Test fun theyAreNoLongerStartersOrOfferedByThePlusButton() {
        assertFalse(SupplementProduct.CLOVE_CHEWED in CustomSupplementStore.STARTERS)
        assertFalse(SupplementProduct.CHOPPED_GARLIC in CustomSupplementStore.STARTERS)
        assertEquals(mapOf(SupplementProduct.CLOVE_CHEWED to clove, SupplementProduct.CHOPPED_GARLIC to garlic), CustomSupplementStore.PROMOTED)
        val fresh = CustomSupplementStore(File(dir, "fresh.json")).also { it.seedOnce(today) }
        assertEquals(listOf("Wellman Original", "Ashwagandha KSM-66", "Clove water"), fresh.items.map { it.name }, "a first run puts in only the ones that stay hand-added")
    }
}
