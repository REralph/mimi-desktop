package com.example.a2desktop

import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.logic.CustomContent
import com.example.a2desktop.logic.CustomDose
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.Ingredient
import com.example.a2desktop.logic.Slot
import com.example.a2desktop.logic.Supplement
import com.example.a2desktop.logic.SupplementProduct
import com.example.a2desktop.logic.mix
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What is added with the + button, ticked and noted down: kept on this PC, ticked like the built-in doses, and never lost or doubled. */
class CustomSupplementStoreTest {
    private val today = LocalDate.of(2026, 11, 16)
    private fun file(): File = Files.createTempDirectory("a2-mine").resolve("my-supplements.json").toFile()
    private fun vitaminC(daily: Double = 500.0) = listOf(CustomContent(Ingredient.VITAMIN_C, "Vitamin C", daily))

    private fun CustomSupplementStore.addC(slots: List<Slot> = listOf(Slot.MORNING), on: LocalDate = today) = add("Vitamin C", vitaminC(), slots, on)

    // ---- adding and keeping ----

    @Test fun aNewStoreHasNothingAndWritesNothingUntilSomethingIsAdded() {
        val f = file()
        val store = CustomSupplementStore(f)
        assertTrue(store.items.isEmpty())
        assertFalse(f.exists())
    }

    @Test fun whatIsAddedIsKeptForNextTime() {
        val f = file()
        val store = CustomSupplementStore(f)
        val item = store.add("Vitamin C", vitaminC(1000.0), listOf(Slot.MORNING, Slot.EVENING), today)
        val back = CustomSupplementStore(f).items.single()
        assertEquals(item, back)
        assertEquals("Vitamin C", back.name)
        assertEquals(listOf(Slot.MORNING, Slot.EVENING), back.slots)
        assertEquals(Ingredient.VITAMIN_C, back.contents.single().ingredient)
        assertEquals(1000.0, back.contents.single().daily)
        assertEquals(today, back.addedOn)
    }

    @Test fun somethingMimiDoesNotKnowIsKeptWithTheAmountAsTyped() {
        val f = file()
        CustomSupplementStore(f).add("Ashwagandha", listOf(CustomContent(null, "Ashwagandha", 0.0, "300 mg")), listOf(Slot.MORNING), today)
        val back = CustomSupplementStore(f).items.single().contents.single()
        assertNull(back.ingredient)
        assertEquals("300 mg", back.amountText)
    }

    @Test fun aProductIsKeptWithItsMarker() {
        val f = file()
        CustomSupplementStore(f).add("Wellman Original", SupplementProduct.WELLMAN_ORIGINAL.toContents(), listOf(Slot.MORNING), today, SupplementProduct.WELLMAN_ORIGINAL)
        val back = CustomSupplementStore(f).items.single()
        assertEquals("WELLMAN_ORIGINAL", back.product)
        assertEquals(20, back.contents.size)
    }

    @Test fun anIdIsNeverUsedTwiceEvenAfterARemoval() {
        val f = file()
        val store = CustomSupplementStore(f)
        val a = store.addC()
        val b = store.addC()
        store.remove(b.id)
        val c = store.addC()
        assertEquals(listOf("c1", "c2", "c3"), listOf(a.id, b.id, c.id), "c2 is gone but not handed out again")
        assertEquals("c4", CustomSupplementStore(f).also { it.remove(c.id) }.addC().id, "nor after the app is reopened")
    }

    @Test fun anUnreadableFileMeansNothingAddedNotACrash() {
        val dir = Files.createTempDirectory("a2-mine").toFile()
        listOf("", "not json", "{", """{"items":[{"id":"c1"}]}""", """{"items":[{"id":"c1","name":"x","addedOn":1,"slots":["NOWHERE"]}]}""").forEach { text ->
            val f = dir.resolve("m.json").also { it.writeText(text) }
            assertTrue(CustomSupplementStore(f).items.isEmpty(), "file: $text")
        }
    }

    @Test fun aMemoryOnlyStoreWritesNothing() {
        val store = CustomSupplementStore(null)
        store.addC()
        store.setNote("custom:c1", "x")
        assertEquals(1, store.items.size)
    }

    // ---- the starting entries ----

    @Test fun theFirstRunPutsWellmanAshwagandhaAndTheCloveWaterInAndOnlyOnce() {
        val f = file()
        val first = CustomSupplementStore(f)
        first.seedOnce(today)
        // (The chewed clove and the garlic are supplements of their own now, kept by the phone too: they are not added by hand any more.)
        assertEquals(listOf("Wellman Original", "Ashwagandha KSM-66", "Clove water"), first.items.map { it.name })
        val (wellman, ashwagandha) = first.items
        assertEquals("WELLMAN_ORIGINAL", wellman.product)
        assertEquals(listOf(Slot.MORNING), wellman.slots)
        assertEquals("ASHWAGANDHA_KSM66", ashwagandha.product)
        assertEquals(listOf(Slot.EVENING), ashwagandha.slots, "in the evening, with the other calming ones")
        assertEquals(Ingredient.ASHWAGANDHA, ashwagandha.contents.single().ingredient)
        assertEquals(600.0, ashwagandha.contents.single().daily)
        assertEquals(today, ashwagandha.addedOn, "taken from the day it is added, so earlier days show nothing")
        assertEquals(3, CustomSupplementStore(f).also { it.seedOnce(today.plusDays(5)) }.items.size, "a second start doesn't add more")
    }

    @Test fun theGarlicIsASupplementOfItsOwnInTheEveningAndTheCayenneHasNoRowBecauseItIsInTheMorningShot() {
        val store = CustomSupplementStore(file()).also { it.seedOnce(today) }
        assertEquals(Slot.EVENING, Supplement.GARLIC.slot, "garlic goes in the evening")
        assertEquals("Garlic", Supplement.GARLIC.short, "just garlic (2026-11-29)")
        assertTrue(store.items.none { it.product == "CHOPPED_GARLIC" || it.product == "CLOVE_CHEWED" }, "and it is no longer a hand-added entry: the phone keeps it too")
        assertTrue(store.items.none { it.product == "CAYENNE_POWDER" }, "the cayenne is mixed into the morning shot (2026-11-29), not a row of its own")
        assertFalse(SupplementProduct.CAYENNE_POWDER in CustomSupplementStore.STARTERS)
        val line = store.alongsideOf(CustomSupplementStore.noteKey(Supplement.CREATINE))
        assertEquals("", line, "the morning shot's own line (the same on the phone) shows instead of a hand-written one")
        assertTrue("cayenne" in Supplement.CREATINE.mix.lowercase() && "garlic" !in Supplement.CREATINE.mix.lowercase(), "the shot has the cayenne in it, the garlic stays its own row: ${Supplement.CREATINE.mix}")
    }

    @Test fun theCloveWaterIsAMorningDoseWithNothingCountedAndTheChewedCloveIsASupplementOfItsOwnInTheEvening() {
        val store = CustomSupplementStore(file()).also { it.seedOnce(today) }
        val water = store.items.single { it.product == "CLOVE_WATER" }
        assertEquals(listOf(Slot.MORNING), water.slots, "cold water with cloves, left overnight, is drunk in the morning")
        assertEquals(Slot.EVENING, Supplement.CLOVE.slot, "the chewed clove is for the evening (and, since 2026-11-29, kept by the phone too)")
        assertTrue(store.items.none { it.product == "CLOVE_CHEWED" }, "so it is no longer a hand-added entry")
        assertTrue(water.contents.isEmpty(), "no ingredient with a limit: nothing is counted in the safety check")
        assertEquals(today, water.addedOn)
        assertEquals(1, water.doses)
    }

    @Test fun theMorningShotsLineComesFromTheGroupItselfAndAnythingTheUserWritesStaysWhateverTheyDoToIt() {
        val f = file()
        val key = CustomSupplementStore.noteKey(Supplement.CREATINE)
        val first = CustomSupplementStore(f)
        assertEquals("", first.alongsideOf(key), "nothing until the first start sets it up")
        first.seedOnce(today)
        assertEquals("", first.alongsideOf(key), "the group's own line (Supplement.mix) shows; nothing is written for it")
        assertEquals("Mix: creatine, apple cider vinegar, turmeric, cayenne powder", Supplement.CREATINE.mix)
        first.setAlongside(key, "water only")
        assertEquals("water only", CustomSupplementStore(f).also { it.seedOnce(today.plusDays(1)) }.alongsideOf(key), "an edit is not written over by the start")
        first.setAlongside(key, "")
        assertEquals("", CustomSupplementStore(f).also { it.seedOnce(today.plusDays(2)) }.alongsideOf(key), "and clearing it stays cleared")
    }

    @Test fun theOneOffTidyDropsTheOldLineRemovesTheCayenneRowAndRenamesTheCloveAndTheGarlicKeepingTheirTicks() {
        val f = file()
        f.writeText(
            """{"nextId":7,"seeded":true,"starters":["ASHWAGANDHA_KSM66","CAYENNE_POWDER","CHOPPED_GARLIC","CLOVE_CHEWED","CLOVE_WATER","WELLMAN_ORIGINAL","alongside:creatine-shot","alongside:morning-shot"],""" +
                """"items":[{"id":"c4","name":"Chewed clove","contents":[],"slots":["EVENING"],"addedOn":20782,"product":"CLOVE_CHEWED"},""" +
                """{"id":"c5","name":"Chopped garlic","contents":[],"slots":["EVENING"],"addedOn":20784,"product":"CHOPPED_GARLIC"},""" +
                """{"id":"c6","name":"Cayenne powder","contents":[],"slots":["EVENING"],"addedOn":20784,"product":"CAYENNE_POWDER"}],""" +
                """"taken":{"20782":["c4#0"],"20785":["c6#0","c5#0"]},"alongside":{"builtin:CREATINE":"Morning shot: apple cider vinegar, turmeric, creatine"}}""",
        )
        val key = CustomSupplementStore.noteKey(Supplement.CREATINE)
        val store = CustomSupplementStore(f)
        store.seedOnce(today)
        assertEquals(listOf("Clove", "Garlic"), store.items.map { it.name }, "renamed, and the cayenne row is gone")
        assertEquals(listOf("c4", "c5"), store.items.map { it.id }, "by id, so nothing else moves")
        assertTrue(store.isTaken(LocalDate.ofEpochDay(20782), CustomDose(store.items.first(), 0)), "the clove's tick is kept")
        assertTrue(store.isTaken(LocalDate.ofEpochDay(20785), CustomDose(store.items.last(), 0)), "and the garlic's")
        assertEquals("", store.alongsideOf(key), "the old hand-written line is dropped: the group's own line shows")
        val again = CustomSupplementStore(f).also { it.seedOnce(today.plusDays(1)) }
        assertEquals(listOf("Clove", "Garlic"), again.items.map { it.name }, "and it happens once only (the cayenne is not brought back by the start)")
    }

    @Test fun aClovePlantedOrALineWrittenByTheUserIsLeftAloneByTheOneOffTidy() {
        val f = file()
        f.writeText(
            """{"nextId":6,"seeded":true,"starters":["CLOVE_CHEWED","CHOPPED_GARLIC","ASHWAGANDHA_KSM66","CLOVE_WATER","WELLMAN_ORIGINAL","CAYENNE_POWDER","alongside:morning-shot","alongside:creatine-shot"],""" +
                """"items":[{"id":"c5","name":"My garlic","contents":[],"slots":["EVENING"],"addedOn":20784,"product":"CHOPPED_GARLIC"}],""" +
                """"alongside":{"builtin:CREATINE":"my own words"}}""",
        )
        val store = CustomSupplementStore(f).also { it.seedOnce(today) }
        assertEquals(listOf("My garlic"), store.items.map { it.name }, "a name the user chose is theirs")
        assertEquals("my own words", store.alongsideOf(CustomSupplementStore.noteKey(Supplement.CREATINE)))
    }

    /** What the app wrote between 2026-11-24 and 2026-11-26: the first version of the creatine's line, its marker, and the other four starting entries. */
    private fun fileFromTheFirstShotVersion(line: String?, marker: Boolean = true): File {
        val f = file()
        val items = """[{"id":"c1","name":"Wellman Original","contents":[],"slots":["MORNING"],"addedOn":20000,"product":"WELLMAN_ORIGINAL"},""" +
            """{"id":"c2","name":"Ashwagandha KSM-66","contents":[],"slots":["EVENING"],"addedOn":20000,"product":"ASHWAGANDHA_KSM66"},""" +
            """{"id":"c3","name":"Clove water","contents":[],"slots":["MORNING"],"addedOn":20000,"product":"CLOVE_WATER"},""" +
            """{"id":"c4","name":"Chewed clove","contents":[],"slots":["EVENING"],"addedOn":20000,"product":"CLOVE_CHEWED"}]"""
        val starters = listOf("WELLMAN_ORIGINAL", "ASHWAGANDHA_KSM66", "CLOVE_WATER", "CLOVE_CHEWED") + (if (marker) listOf("alongside:creatine-shot") else emptyList())
        val alongside = if (line == null) "{}" else """{"builtin:CREATINE":${'"'}$line${'"'}}"""
        f.writeText("""{"nextId":5,"seeded":true,"starters":[${starters.joinToString(",") { "\"$it\"" }}],"items":$items,"alongside":$alongside}""")
        return f
    }

    @Test fun anExistingFileWithTheFirstVersionOfTheLineGetsTheMorningShotAndTheGarlicAndCayenneAsTheirOwnEveningRows() {
        val f = fileFromTheFirstShotVersion("apple cider vinegar shot, turmeric, cayenne powder, chopped garlic")
        val key = CustomSupplementStore.noteKey(Supplement.CREATINE)
        val store = CustomSupplementStore(f)
        store.seedOnce(today)
        assertEquals("", store.alongsideOf(key), "the line is swapped, and then dropped for the group's own line (2026-11-29)")
        assertEquals(listOf("Wellman Original", "Ashwagandha KSM-66", "Clove water", "Clove"), store.items.map { it.name }, "the chewed clove is renamed; no garlic row comes (it is a supplement of its own now)")
        assertEquals(listOf("c1", "c2", "c3", "c4"), store.items.map { it.id }, "the next ids, none reused")
        assertEquals(LocalDate.ofEpochDay(20000), store.items.first().addedOn, "what was there is untouched")
        val again = CustomSupplementStore(f).also { it.seedOnce(today.plusDays(2)) }
        assertEquals(4, again.items.size, "and it happens once only")
        assertEquals("", again.alongsideOf(key))
    }

    @Test fun aLineTheUserHasChangedOrClearedIsNotSwappedForTheMorningShot() {
        val key = CustomSupplementStore.noteKey(Supplement.CREATINE)
        val edited = CustomSupplementStore(fileFromTheFirstShotVersion("just water")).also { it.seedOnce(today) }
        assertEquals("just water", edited.alongsideOf(key), "their own words stay")
        val cleared = CustomSupplementStore(fileFromTheFirstShotVersion(null)).also { it.seedOnce(today) }
        assertEquals("", cleared.alongsideOf(key), "a line they cleared stays cleared")
        assertEquals(4, cleared.items.size, "and what was there is all still there")
    }

    @Test fun theCayenneIsStillOnlyInTheShotAfterAnotherStart() {
        val f = file()
        CustomSupplementStore(f).also { it.seedOnce(today) }
        val back = CustomSupplementStore(f).also { it.seedOnce(today.plusDays(1)) }
        assertTrue(back.items.none { it.product == "CAYENNE_POWDER" }, "the cayenne is only in the shot")
        assertTrue(back.items.none { it.product == "CHOPPED_GARLIC" || it.product == "CLOVE_CHEWED" }, "and the garlic and the chewed clove are not brought back as hand-added entries")
    }

    @Test fun whatAnAddedSupplementIsTakenWithGoesWhenItIsRemoved() {
        val f = file()
        val store = CustomSupplementStore(f)
        val item = store.addC()
        val key = CustomSupplementStore.noteKey(item.id)
        store.setAlongside(key, "a glass of water")
        assertEquals("a glass of water", CustomSupplementStore(f).alongsideOf(key))
        store.remove(item.id)
        assertEquals("", CustomSupplementStore(f).alongsideOf(key))
    }

    @Test fun removingAStartingEntryMakesItStayGoneAndLeavesTheOther() {
        val f = file()
        val store = CustomSupplementStore(f)
        store.seedOnce(today)
        store.remove(store.items.first { it.product == "ASHWAGANDHA_KSM66" }.id)
        val back = CustomSupplementStore(f).also { it.seedOnce(today.plusDays(1)) }
        assertEquals(listOf("Wellman Original", "Clove water"), back.items.map { it.name }, "the ashwagandha stays gone")
        back.items.map { it.id }.forEach { back.remove(it) }
        assertTrue(CustomSupplementStore(f).also { it.seedOnce(today.plusDays(2)) }.items.isEmpty(), "and so do the rest")
    }

    @Test fun aFileFromBeforeTheAshwagandhaGetsItAddedOnceAndWellmanIsNotAddedAgain() {
        // What the app wrote when Wellman was the only starting entry: "seeded": true, no list of starters, Wellman in the items.
        val f = file()
        f.writeText(
            """{"nextId":2,"seeded":true,"items":[{"id":"c1","name":"Wellman Original","contents":[],"slots":["MORNING"],"addedOn":20000,"product":"WELLMAN_ORIGINAL"}],""" +
                """"taken":{"20001":["c1#0"]},"notes":{"custom:c1":"for general health"}}""",
        )
        val store = CustomSupplementStore(f)
        store.seedOnce(today)
        assertEquals(listOf("Wellman Original", "Ashwagandha KSM-66", "Clove water"), store.items.map { it.name })
        assertEquals(listOf("c1", "c2", "c3"), store.items.map { it.id }, "the next ids, none reused")
        assertEquals(LocalDate.ofEpochDay(20000), store.items.first().addedOn, "what was there is untouched")
        assertTrue(store.isTaken(LocalDate.ofEpochDay(20001), CustomDose(store.items.first(), 0)), "and its ticks")
        assertEquals("for general health", store.note("custom:c1"), "and its note")
        assertEquals(3, CustomSupplementStore(f).also { it.seedOnce(today.plusDays(3)) }.items.size, "added once only")
    }

    @Test fun anOlderFileWhereWellmanWasRemovedDoesNotGetWellmanBack() {
        // The old app wrote "seeded": true once Wellman had been put in; this user then removed it, so the list is empty. An update that brings
        // the ashwagandha must add only that, not bring Wellman back.
        val f = file()
        f.writeText("""{"nextId":2,"seeded":true,"items":[]}""")
        val store = CustomSupplementStore(f)
        store.seedOnce(today)
        val expected = listOf("Ashwagandha KSM-66", "Clove water")
        assertEquals(expected, store.items.map { it.name })
        assertEquals(expected, CustomSupplementStore(f).also { it.seedOnce(today.plusDays(1)) }.items.map { it.name })
    }

    @Test fun aStarterTheUserAlreadyAddedThemselvesIsNotAddedTwice() {
        val store = CustomSupplementStore(file())
        store.add("My ashwagandha", SupplementProduct.ASHWAGANDHA_KSM66.toContents(), listOf(Slot.MORNING), today, SupplementProduct.ASHWAGANDHA_KSM66)
        store.seedOnce(today)
        assertEquals(listOf("My ashwagandha", "Wellman Original", "Clove water"), store.items.map { it.name })
    }

    @Test fun somethingTheUserAddedThatIsNotAStarterIsLeftAloneByTheStarters() {
        val store = CustomSupplementStore(file())
        store.addC()
        store.seedOnce(today)
        assertEquals(listOf("Vitamin C", "Wellman Original", "Ashwagandha KSM-66", "Clove water"), store.items.map { it.name })
    }

    // ---- ticking ----

    @Test fun aDoseIsTickedAndUntickedAndTheTickIsKept() {
        val f = file()
        val store = CustomSupplementStore(f)
        val dose = CustomDose(store.addC(), 0)
        assertFalse(store.isTaken(today, dose))
        store.setTaken(today, dose, true)
        assertTrue(store.isTaken(today, dose))
        assertFalse(store.isTaken(today.plusDays(1), dose), "only that day")
        assertTrue(CustomSupplementStore(f).isTaken(today, dose), "kept for next time")
        store.setTaken(today, dose, false)
        assertFalse(CustomSupplementStore(f).isTaken(today, dose))
    }

    @Test fun eachDoseOfASplitSupplementIsTickedOnItsOwn() {
        val store = CustomSupplementStore(null)
        val item = store.addC(listOf(Slot.MORNING, Slot.EVENING))
        store.setTaken(today, CustomDose(item, 0), true)
        assertTrue(store.isTaken(today, CustomDose(item, 0)))
        assertFalse(store.isTaken(today, CustomDose(item, 1)))
    }

    @Test fun aDoseStandsWhereTheBuiltInTicksDo() {
        val store = CustomSupplementStore(null)
        val added = today.minusDays(3)
        val dose = CustomDose(store.addC(on = added), 0)
        assertEquals(DoseState.NONE, store.stateOf(added.minusDays(1), today, dose), "nothing before it was added")
        assertEquals(DoseState.NOT_TAKEN, store.stateOf(added, today, dose), "a day gone with no tick is not taken")
        store.setTaken(added, dose, true)
        assertEquals(DoseState.TAKEN, store.stateOf(added, today, dose))
        assertEquals(DoseState.PLANNED, store.stateOf(today, today, dose), "today is still to be ticked")
        assertEquals(DoseState.PLANNED, store.stateOf(today.plusDays(2), today, dose))
        store.setTaken(today, dose, true)
        assertEquals(DoseState.TAKEN, store.stateOf(today, today, dose))
    }

    // ---- changing and removing ----

    @Test fun removingOneTakesItsTicksAndNoteButNotAnotherOnes() {
        val f = file()
        val store = CustomSupplementStore(f)
        val a = store.addC()
        val b = store.addC()
        store.setTaken(today, CustomDose(a, 0), true)
        store.setTaken(today, CustomDose(b, 0), true)
        store.setNote(CustomSupplementStore.noteKey(a.id), "for skin")
        store.setNote(CustomSupplementStore.noteKey(b.id), "for colds")
        store.remove(a.id)
        val back = CustomSupplementStore(f)
        assertEquals(listOf(b.id), back.items.map { it.id })
        assertFalse(back.isTaken(today, CustomDose(a, 0)), "its tick went with it")
        assertTrue(back.isTaken(today, CustomDose(b, 0)))
        assertEquals("", back.note(CustomSupplementStore.noteKey(a.id)))
        assertEquals("for colds", back.note(CustomSupplementStore.noteKey(b.id)))
    }

    @Test fun aOneDoseSupplementCanMoveToAnotherTimeButASplitOneStaysPut() {
        val f = file()
        val store = CustomSupplementStore(f)
        val one = store.addC()
        val two = store.addC(listOf(Slot.MORNING, Slot.EVENING))
        store.setSlot(one.id, Slot.EVENING)
        store.setSlot(two.id, Slot.MIDDAY)
        val back = CustomSupplementStore(f).items.associateBy { it.id }
        assertEquals(listOf(Slot.EVENING), back.getValue(one.id).slots)
        assertEquals(listOf(Slot.MORNING, Slot.EVENING), back.getValue(two.id).slots)
    }

    // ---- the user's own notes ----

    @Test fun aNoteIsKeptAndABlankOneIsForgotten() {
        val f = file()
        val store = CustomSupplementStore(f)
        val key = CustomSupplementStore.noteKey(Supplement.CREATINE)
        assertEquals("builtin:CREATINE", key)
        store.setNote(key, "for the gym")
        assertEquals("for the gym", CustomSupplementStore(f).note(key))
        store.setNote(key, "   ")
        assertEquals("", store.note(key))
        assertEquals("", CustomSupplementStore(f).note(key))
        assertEquals("", store.note("custom:never"))
    }
}
