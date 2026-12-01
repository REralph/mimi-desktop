package com.example.a2desktop

import com.example.a2desktop.data.CareSender
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.link.EditResult
import com.example.a2desktop.link.LinkCareCommand
import com.example.a2desktop.link.LinkEditReply
import com.example.a2desktop.link.LinkVitamins
import com.example.a2desktop.logic.AddedContent
import com.example.a2desktop.logic.AddedSupplement
import com.example.a2desktop.logic.CustomContent
import com.example.a2desktop.logic.CustomDose
import com.example.a2desktop.logic.CustomSupplement
import com.example.a2desktop.logic.Ingredient
import com.example.a2desktop.logic.Slot
import com.example.a2desktop.logic.SupplementProduct
import com.example.a2desktop.logic.VitaminState
import com.example.a2desktop.logic.toWire
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The supplements added with the + button are the phone's too (2026-12-01): handed over once to a phone that keeps them, then one list — what is added, removed or ticked on either shows on the other. The phone's record is
 * the truth; a change made here is held on top of it until the record shows it, so a record that was already on its way can't undo it.
 */
class CustomSupplementSyncTest {
    private val today = LocalDate.of(2026, 12, 1)
    private var now = 5_000_000L
    private fun file(): File = Files.createTempDirectory("a2-mine").resolve("my-supplements.json").toFile()
    private fun store(f: File? = null) = CustomSupplementStore(f) { now }
    private fun vitaminC(daily: Double = 500.0) = listOf(CustomContent(Ingredient.VITAMIN_C, "Vitamin C", daily))
    private fun CustomSupplementStore.addC(slots: List<Slot> = listOf(Slot.MORNING)) = add("Vitamin C", vitaminC(), slots, today)

    /** The phone: takes whatever it is sent and answers [answer]. */
    private class FakePhone : CareSender {
        val sent = ArrayList<LinkCareCommand>()
        var answer: EditResult = EditResult.Done(LinkEditReply(ok = true))
        override fun send(commands: List<LinkCareCommand>, onDone: (EditResult) -> Unit) {
            sent += commands
            onDone(answer)
        }
    }

    private fun CustomSupplement.asAdded() = AddedSupplement(id, name, slots.map { it.name }, addedOn, product, contents.map { AddedContent(it.ingredient?.name, it.label, it.daily, it.amountText) })

    /** The phone's vitamins record with these supplements added and these doses ticked. */
    private fun record(vararg items: AddedSupplement, taken: Map<LocalDate, Set<String>> = emptyMap()): LinkVitamins {
        var v = VitaminState()
        items.forEach { v = v.setAdded(it) }
        taken.forEach { (day, keys) -> keys.forEach { v = v.setAddedTaken(day, it, true) } }
        return v.toWire()
    }

    /** The phone the list is shared with: the hand-over is remembered per phone, by its device name. */
    private val PHONE_NAME = "Test Phone"

    private val phoneMade = AddedSupplement("p1", "Cod liver oil", listOf("MORNING", "EVENING"), today.minusDays(2))

    // ---- not shared yet ----

    @Test fun aListThatIsNotSharedYetStaysOnThisPcAndSendsNothing() {
        val s = store()
        val phone = FakePhone()
        s.sender = phone // even with somewhere to send, nothing goes until the list has been handed over
        val c = s.addC()
        s.setTaken(today, CustomDose(c, 0), true)
        s.setSlot(c.id, Slot.EVENING)
        s.remove(c.id)
        assertTrue(phone.sent.isEmpty(), "sent: ${phone.sent}")
        val d = s.addC()
        s.applyRemote(record(phoneMade)) // a record that arrives is ignored too
        assertEquals(listOf(d.id), s.items.map { it.id })
    }

    // ---- the first contact ----

    @Test fun theFirstContactHandsOverWhatThePhoneLacksAndKeepsACopyOfTheFile() {
        val f = file()
        val s = store(f)
        val a = s.addC()
        val b = s.add("Fish oil", emptyList(), listOf(Slot.MORNING, Slot.EVENING), today.minusDays(3))
        s.setTaken(today, CustomDose(a, 0), true)
        s.setTaken(today.minusDays(1), CustomDose(b, 1), true)
        val phone = FakePhone()
        // The phone already holds the fish oil and its tick; it lacks the vitamin C and its tick.
        s.followPhone(record(b.asAdded(), taken = mapOf(today.minusDays(1) to setOf("c2#1"))), phone, PHONE_NAME)
        assertEquals(
            listOf(
                LinkCareCommand("vit.addedSet", added = a.asAdded().toWire()),
                LinkCareCommand("vit.addedTake", today.toEpochDay(), name = "c1#0", flag = true),
            ),
            phone.sent,
        )
        assertTrue(File(f.parentFile, "my-supplements.json.before-phone").exists(), "a copy of the file as it was before the phone")
        assertEquals(listOf("c2", "c1"), s.items.map { it.id }, "the phone's list, with what is on its way kept on top")
        assertTrue(s.isTaken(today, CustomDose(a, 0)) && s.isTaken(today.minusDays(1), CustomDose(b, 1)))
    }

    @Test fun theHandOverHappensOnceNotOnEveryStart() {
        val f = file()
        val s = store(f)
        val a = s.addC()
        val first = FakePhone()
        s.followPhone(record(), first, PHONE_NAME)
        assertEquals(1, first.sent.size)
        val reopened = store(f)
        val second = FakePhone()
        reopened.followPhone(record(a.asAdded()), second, PHONE_NAME)
        assertTrue(second.sent.isEmpty(), "sent again: ${second.sent}")
        assertEquals(listOf("c1"), reopened.items.map { it.id })
    }

    @Test fun aDifferentPhoneGetsTheListHandedOverInsteadOfWipingIt() {
        val s = store(file())
        val a = s.addC()
        s.followPhone(record(), FakePhone(), PHONE_NAME) // handed over to the first phone
        // A second phone with nothing on it is paired: it is the one that gets the list, not the other way round.
        val second = FakePhone()
        s.followPhone(record(), second, "Another Phone")
        assertEquals(listOf("vit.addedSet"), second.sent.map { it.op })
        assertEquals(listOf(a.id), s.items.map { it.id })
        // The first phone, back again, is still the one it was: nothing is handed over twice.
        val back = FakePhone()
        s.followPhone(record(a.asAdded()), back, PHONE_NAME)
        assertTrue(back.sent.isEmpty(), "sent again: ${back.sent}")
    }

    @Test fun aPhoneWithNothingToHandOverStillMakesTheListShared() {
        val s = store()
        val phone = FakePhone()
        s.followPhone(record(phoneMade), phone, PHONE_NAME)
        assertTrue(phone.sent.isEmpty())
        assertEquals(listOf("p1"), s.items.map { it.id }, "what the phone has is here")
        assertEquals(listOf(Slot.MORNING, Slot.EVENING), s.items.single().slots)
        // From now on a change made here goes across.
        s.addC()
        assertEquals(listOf("vit.addedSet"), phone.sent.map { it.op })
    }

    @Test fun aHandOverThePhoneRefusesLeavesTheListUnsharedAndStartsAgainNextTime() {
        val f = file()
        val s = store(f)
        val a = s.addC()
        val phone = FakePhone().apply { answer = EditResult.Failed("The phone said no.", phoneRefused = true) }
        s.followPhone(record(), phone, PHONE_NAME)
        assertEquals("The phone said no.", s.problem)
        s.applyRemote(record()) // not shared, so a record that lacks the supplement doesn't take it away
        assertEquals(listOf(a.id), s.items.map { it.id })
        // The next contact starts again, and this time it goes through.
        phone.answer = EditResult.Done(LinkEditReply(ok = true))
        s.followPhone(record(), phone, PHONE_NAME)
        assertEquals(2, phone.sent.count { it.op == "vit.addedSet" })
        assertNull(s.problem)
        assertEquals(listOf(a.id), s.items.map { it.id })
        // And a refusal is not remembered across a restart either.
        val g = file()
        val t = store(g).also { it.addC() }
        t.followPhone(record(), FakePhone().apply { answer = EditResult.Failed("No.") }, PHONE_NAME)
        val retry = FakePhone()
        store(g).followPhone(record(), retry, PHONE_NAME)
        assertEquals(listOf("vit.addedSet"), retry.sent.map { it.op })
    }

    // ---- after it: a change made here ----

    private fun shared(f: File? = null): Pair<CustomSupplementStore, FakePhone> {
        val s = store(f)
        val phone = FakePhone()
        s.followPhone(record(), phone, PHONE_NAME)
        return s to phone
    }

    @Test fun whatIsAddedTickedMovedAndRemovedHereGoesToThePhoneAsACommandEachTime() {
        val (s, phone) = shared()
        val c = s.addC()
        assertEquals(LinkCareCommand("vit.addedSet", added = c.asAdded().toWire()), phone.sent.single())
        phone.sent.clear()
        val dose = CustomDose(c, 0)
        s.setTaken(today, dose, true)
        s.setTaken(today, dose, true) // already ticked: nothing to say
        s.setTaken(today, dose, false)
        s.setTaken(today, dose, false)
        assertEquals(
            listOf(
                LinkCareCommand("vit.addedTake", today.toEpochDay(), name = "c1#0", flag = true),
                LinkCareCommand("vit.addedTake", today.toEpochDay(), name = "c1#0", flag = false),
            ),
            phone.sent,
        )
        phone.sent.clear()
        s.setSlot(c.id, Slot.EVENING)
        s.setSlot(c.id, Slot.EVENING) // already there
        assertEquals(listOf("EVENING"), phone.sent.single().added?.slots)
        assertEquals("vit.addedSet", phone.sent.single().op)
        phone.sent.clear()
        s.remove(c.id)
        assertEquals(listOf(LinkCareCommand("vit.addedRemove", name = "c1")), phone.sent)
        s.remove(c.id) // already gone
        assertEquals(1, phone.sent.size)
    }

    @Test fun aProductCarriesItsContentsSoTheSafetyCheckOnThePcStillKnowsThem() {
        val (s, phone) = shared()
        val wellman = SupplementProduct.WELLMAN_ORIGINAL
        s.add("Wellman Original", wellman.toContents(), listOf(Slot.MORNING), today, wellman)
        val sent = phone.sent.single().added!!
        assertEquals("WELLMAN_ORIGINAL", sent.product)
        assertEquals(wellman.toContents().size, sent.contents.size)
        assertEquals(wellman.toContents().map { it.ingredient?.name }, sent.contents.map { it.ingredient })
        // And back: what the phone holds comes out the same.
        s.applyRemote(record(AddedSupplement(sent.id, sent.name, sent.slots, LocalDate.ofEpochDay(sent.addedOn), sent.product, sent.contents.map { AddedContent(it.ingredient, it.label, it.daily, it.amountText) })))
        assertEquals(wellman.toContents(), s.items.single().contents)
    }

    @Test fun aChangeThePhoneRefusesIsSaidSoAndTheNextRecordClearsIt() {
        val (s, phone) = shared()
        val c = s.addC()
        phone.answer = EditResult.Failed("The phone said no.", phoneRefused = true)
        s.setTaken(today, CustomDose(c, 0), true)
        assertEquals("The phone said no.", s.problem)
        s.applyRemote(record(c.asAdded()))
        assertNull(s.problem)
    }

    // ---- after it: what the phone says ----

    @Test fun whatIsAddedOnThePhoneShowsHereInThePhonesOrderWithItsTicks() {
        val (s, _) = shared()
        val c = s.addC()
        s.applyRemote(record(phoneMade, c.asAdded(), taken = mapOf(today to setOf("p1#1", "c1#0"))))
        assertEquals(listOf("p1", "c1"), s.items.map { it.id })
        val cod = s.items.first()
        assertTrue(s.isTaken(today, CustomDose(cod, 1)))
        assertFalse(s.isTaken(today, CustomDose(cod, 0)))
        assertTrue(s.isTaken(today, CustomDose(s.items.last(), 0)))
        assertEquals(listOf(today), s.takenDaysOf("p1"))
    }

    @Test fun whatIsRemovedOnThePhoneGoesHereWithItsTicks() {
        val (s, _) = shared()
        s.applyRemote(record(phoneMade, taken = mapOf(today to setOf("p1#0"))))
        assertEquals(listOf("p1"), s.items.map { it.id })
        s.applyRemote(record())
        assertTrue(s.items.isEmpty())
        assertTrue(s.takenDaysOf("p1").isEmpty())
    }

    @Test fun aSupplementTheStartersPutInAndThePhoneRemovedStaysGone() {
        val f = file()
        val s = store(f).also { it.seedOnce(today) }
        val wellman = s.items.first { it.product == "WELLMAN_ORIGINAL" }
        val phone = FakePhone()
        s.followPhone(record(*s.items.map { it.asAdded() }.toTypedArray()), phone, PHONE_NAME)
        assertTrue(phone.sent.isEmpty(), "the phone already had them all")
        s.applyRemote(record(*s.items.filter { it.id != wellman.id }.map { it.asAdded() }.toTypedArray())) // removed on the phone
        assertTrue(s.items.none { it.product == "WELLMAN_ORIGINAL" })
        s.seedOnce(today.plusDays(1))
        assertTrue(s.items.none { it.product == "WELLMAN_ORIGINAL" }, "the starting entry is not put back")
    }

    @Test fun theNotesAndTheTakenWithLinesStayOnThisPcWhateverThePhoneSays() {
        val (s, _) = shared()
        val c = s.addC()
        s.setNote(CustomSupplementStore.noteKey(c.id), "for my immune system")
        s.setAlongside(CustomSupplementStore.noteKey(c.id), "orange juice")
        s.applyRemote(record(c.asAdded()))
        s.applyRemote(record(c.asAdded(), phoneMade))
        assertEquals("for my immune system", s.note(CustomSupplementStore.noteKey(c.id)))
        assertEquals("orange juice", s.alongsideOf(CustomSupplementStore.noteKey(c.id)))
    }

    @Test fun whatThePhoneSaidIsKeptForNextTime() {
        val f = file()
        val (s, _) = shared(f)
        s.applyRemote(record(phoneMade, taken = mapOf(today to setOf("p1#0"))))
        val reopened = store(f)
        assertEquals(listOf("p1"), reopened.items.map { it.id })
        assertTrue(reopened.isTaken(today, CustomDose(reopened.items.single(), 0)))
    }

    // ---- a record that was already on its way ----

    @Test fun aRecordOlderThanAnAddCannotUndoItUntilThePhoneShowsIt() {
        val (s, _) = shared()
        val c = s.addC()
        s.applyRemote(record()) // the record that was on its way when the supplement was added
        assertEquals(listOf("c1"), s.items.map { it.id }, "still there")
        s.applyRemote(record(c.asAdded())) // the phone now shows it: no longer held
        s.applyRemote(record()) // a later record without it: it was removed on the phone
        assertTrue(s.items.isEmpty())
    }

    @Test fun aRecordOlderThanAChangeOfTimeKeepsTheNewTime() {
        val (s, _) = shared()
        val c = s.addC()
        s.applyRemote(record(c.asAdded()))
        s.setSlot(c.id, Slot.EVENING)
        s.applyRemote(record(c.asAdded())) // still the morning on the phone's side of things
        assertEquals(listOf(Slot.EVENING), s.items.single().slots)
        s.applyRemote(record(c.copy(slots = listOf(Slot.EVENING)).asAdded()))
        s.applyRemote(record(c.asAdded())) // later the phone put it back to the morning
        assertEquals(listOf(Slot.MORNING), s.items.single().slots)
    }

    @Test fun aRecordOlderThanARemovalCannotBringTheSupplementBack() {
        val (s, _) = shared()
        val c = s.addC()
        s.applyRemote(record(c.asAdded()))
        s.remove(c.id)
        s.applyRemote(record(c.asAdded()))
        assertTrue(s.items.isEmpty(), "still gone")
        s.applyRemote(record()) // the phone shows the removal: no longer held
        s.applyRemote(record(c.asAdded())) // it was added again on the phone
        assertEquals(listOf("c1"), s.items.map { it.id })
    }

    @Test fun aRecordOlderThanATickCannotTakeItBackUntilThePhoneShowsIt() {
        val (s, _) = shared()
        val c = s.addC()
        val dose = CustomDose(c, 0)
        s.applyRemote(record(c.asAdded()))
        s.setTaken(today, dose, true)
        s.applyRemote(record(c.asAdded()))
        assertTrue(s.isTaken(today, dose), "still ticked")
        s.applyRemote(record(c.asAdded(), taken = mapOf(today to setOf("c1#0"))))
        s.applyRemote(record(c.asAdded())) // the phone took the tick back afterwards
        assertFalse(s.isTaken(today, dose))
    }

    @Test fun aRecordOlderThanATickTakenBackCannotPutItBack() {
        val (s, _) = shared()
        val c = s.addC()
        val dose = CustomDose(c, 0)
        val ticked = record(c.asAdded(), taken = mapOf(today to setOf("c1#0")))
        s.applyRemote(ticked)
        assertTrue(s.isTaken(today, dose))
        s.setTaken(today, dose, false)
        s.applyRemote(ticked)
        assertFalse(s.isTaken(today, dose), "still not ticked")
        s.applyRemote(record(c.asAdded())) // the phone shows it taken back
        s.applyRemote(ticked) // and then it was ticked on the phone
        assertTrue(s.isTaken(today, dose))
    }

    @Test fun aChangeThePhoneNeverShowsIsLetGoOfAfterAWhile() {
        val (s, _) = shared()
        val c = s.addC()
        s.applyRemote(record())
        assertEquals(listOf("c1"), s.items.map { it.id })
        now += 91_000L
        s.applyRemote(record()) // never confirmed: the phone's record wins
        assertTrue(s.items.isEmpty())
        assertEquals(emptyList(), s.takenDaysOf(c.id))
    }
}
