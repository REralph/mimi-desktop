package com.example.a2desktop

import com.example.a2desktop.data.CalendarEmojiStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.VitalityStore
import com.example.a2desktop.logic.BONUS_LEAD_DAYS
import com.example.a2desktop.logic.BONUS_POINTS
import com.example.a2desktop.logic.BonusNeed
import com.example.a2desktop.logic.DoseOutcome
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.NeedKind
import com.example.a2desktop.logic.RecurringNeed
import com.example.a2desktop.logic.bonusNextDue
import com.example.a2desktop.logic.bonusWhen
import com.example.a2desktop.logic.bonusWhenIn
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.logic.describeDay
import com.example.a2desktop.logic.neededNow
import com.example.a2desktop.model.UpcomingItem
import com.example.a2desktop.model.UpcomingKind
import com.example.a2desktop.ui.bonusNeeds
import com.example.a2desktop.ui.bonusViews
import com.example.a2desktop.ui.recurringNeeds
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The bonus things (a massage, the sauna) and the "What's needed" list on the Vitality card. */
class VitalityBonusTest {
    private val today = LocalDate.of(2026, 11, 25)
    private val yesterday = today.minusDays(1)

    // ---- the points ----

    private fun day(date: LocalDate = yesterday, taken: Int = 0, missed: Int = 0, bonus: List<String> = emptyList(), gym: Boolean = false, bad: List<String> = emptyList()) =
        dayVitality(
            date, today,
            List(taken) { DoseOutcome("T$it", DoseState.TAKEN) } + List(missed) { DoseOutcome("M$it", DoseState.NOT_TAKEN) },
            bad, gym, bonus = bonus,
        )

    @Test fun eachBonusThingDoneAddsTenPointsToTheDay() {
        assertEquals(day(taken = 1, missed = 1).score!! + BONUS_POINTS, day(taken = 1, missed = 1, bonus = listOf("🧖 Sauna")).score)
        assertEquals(10, BONUS_POINTS)
    }

    @Test fun aBonusThingMakesUpForAMissAndTwoOfThemForMore() {
        assertEquals(50, day(taken = 1, missed = 1).score)
        assertEquals(60, day(taken = 1, missed = 1, bonus = listOf("🧖 Sauna")).score)
        assertEquals(70, day(taken = 1, missed = 1, bonus = listOf("🧖 Sauna", "💆 Massage")).score)
    }

    @Test fun theScoreNeverGoesAboveAHundredWhateverTheBonusAndTheGym() {
        assertEquals(100, day(taken = 4, bonus = listOf("🧖 Sauna", "💆 Massage"), gym = true).score)
    }

    @Test fun theBonusAddsToTheGymAndTheBadHabitsTakeAway() {
        val d = day(taken = 1, missed = 1, bonus = listOf("🧖 Sauna"), gym = true, bad = listOf("🍕 Takeaway"))
        assertEquals(50 - 15 + 10 + 10, d.score)
    }

    @Test fun aBonusThingDoesNotGiveADayARecordOfItsOwn() {
        val d = dayVitality(yesterday, today, emptyList(), emptyList(), false, bonus = listOf("🧖 Sauna"))
        assertFalse(d.hasRecord, "nothing was required that day, so there is nothing to score")
        assertNull(d.score)
        assertEquals(listOf("Tue 24 Nov", "No record for this day.", "⭐ 🧖 Sauna done"), describeDay(d, today), "but the day still says it was done")
    }

    @Test fun aBonusThingDoneOnADayStillToComeDoesNotCount() {
        val d = dayVitality(today.plusDays(2), today, emptyList(), emptyList(), false, bonus = listOf("🧖 Sauna"))
        assertTrue(d.bonus.isEmpty())
    }

    @Test fun theDayDetailListsEachBonusThingWithItsPoints() {
        val lines = describeDay(day(taken = 2, bonus = listOf("🧖 Sauna", "💆 Massage")), today)
        assertTrue(lines.contains("⭐ 🧖 Sauna · bonus +$BONUS_POINTS"), lines.toString())
        assertTrue(lines.contains("⭐ 💆 Massage · bonus +$BONUS_POINTS"), lines.toString())
    }

    // ---- when a bonus thing is next due ----

    @Test fun aScheduledBonusThingIsNextDueThatManyMonthsAfterItWasLastDoneOrAfterTheScheduleBegan() {
        assertEquals(LocalDate.of(2027, 1, 25), bonusNextDue(2, null, today, today), "never done: counted from when the schedule began")
        assertEquals(LocalDate.of(2027, 2, 10), bonusNextDue(2, LocalDate.of(2026, 12, 10), today, today), "done: counted from the day it was done")
        assertEquals(LocalDate.of(2027, 1, 25), bonusNextDue(2, null, null, today), "no start either: from today")
        assertNull(bonusNextDue(0, today, today, today), "no schedule: never due")
    }

    @Test fun whenABonusThingIsDueIsSaidInWords() {
        assertEquals("any day", bonusWhenIn(null))
        assertEquals("due now", bonusWhenIn(0))
        assertEquals("due now", bonusWhenIn(-12))
        assertEquals("tomorrow", bonusWhenIn(1))
        assertEquals("in 9 days", bonusWhenIn(9))
        assertEquals("in 5 weeks", bonusWhenIn(35))
        assertEquals("in 2 months", bonusWhenIn(70))
        assertEquals("in 5 weeks", bonusWhen(today.plusDays(35), today))
        assertEquals("any day", bonusWhen(null, today))
    }

    // ---- what is needed ----

    private fun todayWith(pending: Int = 0, skinTonight: Boolean = false) =
        dayVitality(
            today, today, List(pending) { DoseOutcome("V$it", DoseState.PLANNED) } + listOf(DoseOutcome("Done", DoseState.TAKEN)), emptyList(), false,
            skin = if (skinTonight) DoseState.PLANNED else null,
        )

    @Test fun theNeededListPutsTheOverdueThingsFirstThenVitaminsSkinCareAndWhatIsComing() {
        val needs = neededNow(
            todayWith(pending = 2, skinTonight = true),
            listOf(RecurringNeed("Haircut", "in 3 days", false, 3), RecurringNeed("10% Water Change", "44 days overdue", true, -44), RecurringNeed("Bed sheets", "1 day overdue", true, -1)),
            emptyList(),
        )
        assertEquals(
            listOf("🔁 10% Water Change — 44 days overdue", "🔁 Bed sheets — 1 day overdue", "💊 2 to take today: V0, V1", "🧴 Skin care tonight", "🔁 Haircut — in 3 days"),
            needs.map { it.text },
        )
        assertEquals(listOf(true, true, false, false, false), needs.map { it.urgent }, "only the overdue ones are urgent")
    }

    @Test fun manyVitaminsToTakeAreNamedAFewAtATime() {
        val text = neededNow(todayWith(pending = 6), emptyList(), emptyList()).single().text
        assertEquals("💊 6 to take today: V0, V1, V2 +3 more", text)
    }

    @Test fun theNeededListIsEmptyWhenThereIsNothingToDo() {
        assertTrue(neededNow(todayWith(), emptyList(), emptyList()).isEmpty())
        assertTrue(neededNow(null, emptyList(), emptyList()).isEmpty())
    }

    @Test fun bonusThingsAreOfferedLastAndOnlyWhenThereIsSomethingToDo() {
        val needs = neededNow(
            todayWith(pending = 1),
            emptyList(),
            listOf(
                BonusNeed("🧖", "Sauna", null, doneToday = false), // no schedule: always on offer
                BonusNeed("💆", "Massage", 40, doneToday = false), // two months away: not yet
                BonusNeed("💅", "Nails", BONUS_LEAD_DAYS.toLong(), doneToday = false), // inside the lead: on offer
                BonusNeed("🛁", "Bath", -3, doneToday = false), // due
                BonusNeed("🧘", "Stretch", null, doneToday = true), // done today: not offered
            ),
        )
        assertEquals(
            listOf("💊 1 to take today: V0", "⭐ 🧖 Sauna — any day · +$BONUS_POINTS", "⭐ 💅 Nails — in 2 weeks · +$BONUS_POINTS", "⭐ 🛁 Bath — due now · +$BONUS_POINTS"),
            needs.map { it.text },
        )
        assertEquals(NeedKind.BONUS, needs.last().kind)
        assertFalse(needs.any { it.urgent }, "a bonus is never urgent")
    }

    // ---- from the real data ----

    private fun storeWith(vararg items: UpcomingItem) = DesktopStore(today).also { s -> items.forEach { s.upcoming.add(it) } }

    @Test fun theRecurringThingsOnTheUpcomingListBecomeNeedsWithTheirOverdueDays() {
        val store = storeWith(
            UpcomingItem("t1", "10% Water Change", today.minusDays(44), UpcomingKind.TASK, "Every 1 week"),
            UpcomingItem("t2", "Haircut", today.plusDays(2), UpcomingKind.EVENT, "Every 6 weeks"), // inside its lead of four days
            UpcomingItem("t3", "Dentist", today.minusDays(3), UpcomingKind.TASK, "One-time"), // a one-off is not a recurring need
            UpcomingItem("t4", "Pay rent", today.plusDays(20), UpcomingKind.TASK, "Every 1 month"), // too far off
        )
        val needs = recurringNeeds(store, CalendarEmojiStore(null))
        assertEquals(setOf("10% Water Change", "Haircut"), needs.map { it.title }.toSet(), "the one-off and the one too far off are not needs")
        val water = needs.first { it.title == "10% Water Change" }
        assertTrue(water.overdue)
        assertEquals("44 days overdue", water.label)
        assertFalse(needs.first { it.title == "Haircut" }.overdue)
        assertEquals(2, needs.size)
    }

    // ---- the store ----

    @Test fun theStarterBonusThingsAreAMassageEveryTwoMonthsAndTheSaunaWithNoScheduleDoneOnThe20th() {
        val store = VitalityStore(null)
        assertTrue(store.bonus.isEmpty(), "an ordinary store starts empty (tests, previews, demo mode)")
        store.seedStarters(today)
        val massage = store.bonus.first { it.id == "massage" }
        assertEquals(2, massage.everyMonths)
        assertEquals(today.toEpochDay(), massage.startedOn, "counted from the day it was put in, as nothing says when the last one was")
        assertTrue(massage.doneOn.isEmpty())
        val sauna = store.bonus.first { it.id == "sauna" }
        assertEquals(0, sauna.everyMonths, "no schedule: any day")
        assertEquals(listOf(LocalDate.of(2026, 11, 20).toEpochDay()), sauna.doneOn)
        assertEquals(LocalDate.of(2026, 11, 20), store.lastDone(sauna))
    }

    @Test fun theStartersAreOnlyPutInOnceSoTakingOneAwayKeepsItAway() {
        val f = Files.createTempDirectory("a2-bonus").resolve("vitality.json").toFile()
        val first = VitalityStore(f).also { it.seedStarters(today) }
        first.removeBonus("massage")
        val again = VitalityStore(f).also { it.seedStarters(today.plusDays(9)) }
        assertEquals(listOf("sauna"), again.bonus.map { it.id }, "the massage is not put back")
        assertEquals(listOf(LocalDate.of(2026, 11, 20).toEpochDay()), again.bonus.single().doneOn, "and the sauna keeps its day")
    }

    @Test fun aBonusThingIsTickedOnAnyDayAndUntickedAgain() {
        val store = VitalityStore(null).also { it.seedStarters(today) }
        val sauna = { store.bonus.first { it.id == "sauna" } }
        store.toggleDone("sauna", today)
        assertTrue(store.isDone(sauna(), today))
        assertEquals(listOf("🧖 Sauna"), store.doneNames(today))
        assertEquals(listOf("🧖"), store.emojisOn(today).map { it.emoji })
        assertTrue(store.emojisOn(today).all { it.done }, "in full colour")
        store.toggleDone("sauna", today.minusDays(9))
        assertEquals(listOf(today.minusDays(9), LocalDate.of(2026, 11, 20), today).sorted().map { it.toEpochDay() }, sauna().doneOn, "kept in date order")
        assertEquals(today, store.lastDone(sauna()))
        store.toggleDone("sauna", today)
        assertFalse(store.isDone(sauna(), today), "pressed again it is taken back")
        assertTrue(store.emojisOn(today).isEmpty())
    }

    @Test fun howOftenABonusThingComesRoundIsChangedAndKeptBetweenZeroAndTwentyFourMonths() {
        val store = VitalityStore(null).also { it.seedStarters(today) }
        store.setEvery("massage", 3, today)
        assertEquals(3, store.bonus.first { it.id == "massage" }.everyMonths)
        store.setEvery("massage", 99, today)
        assertEquals(VitalityStore.MAX_BONUS_MONTHS, store.bonus.first { it.id == "massage" }.everyMonths)
        store.setEvery("massage", -4, today)
        assertEquals(0, store.bonus.first { it.id == "massage" }.everyMonths)
        store.setEvery("sauna", 1, today.plusDays(3))
        assertEquals(today.plusDays(3).toEpochDay(), store.bonus.first { it.id == "sauna" }.startedOn, "a schedule begun now counts from then")
    }

    @Test fun anotherBonusThingIsAddedOnceWithAnEmojiAndTakenAwayAgain() {
        val store = VitalityStore(null)
        assertTrue(store.addBonus("  Cold plunge ", "🧊"))
        assertFalse(store.addBonus("cold PLUNGE", "🥶"), "the same name, whatever the capitals, is not added twice")
        assertFalse(store.addBonus("   ", "🥶"), "and a blank name is not a thing")
        assertTrue(store.addBonus("Walk", ""))
        assertEquals(listOf("🧊", "⭐"), store.bonus.map { it.emoji }, "an empty emoji becomes a star")
        assertEquals(listOf("Cold plunge", "Walk"), store.bonus.map { it.name })
        assertEquals(2, store.bonus.map { it.id }.toSet().size, "each has its own id")
        store.removeBonus(store.bonus.first().id)
        assertEquals(listOf("Walk"), store.bonus.map { it.name })
        assertTrue(store.addBonus("Cold plunge", "🧊"), "gone, so it can be added again")
        assertEquals(2, store.bonus.map { it.id }.toSet().size)
    }

    @Test fun theBonusThingsAndTheirDaysAreKeptForNextTimeBesideTheOtherSettings() {
        val f = Files.createTempDirectory("a2-bonus2").resolve("vitality.json").toFile()
        val store = VitalityStore(f).also { it.seedStarters(today) }
        store.toggleDone("massage", today.minusDays(2))
        store.toggleCollapsed()
        val again = VitalityStore(f)
        assertTrue(again.collapsed, "the fold is kept")
        assertEquals(listOf("massage", "sauna"), again.bonus.map { it.id })
        assertEquals(listOf(today.minusDays(2).toEpochDay()), again.bonus.first().doneOn)
        assertNotNull(again.bonus.first().startedOn)
    }

    @Test fun theBonusButtonsSayWhenTheLastOneWasAndWhenTheNextIsDue() {
        val store = VitalityStore(null).also { it.seedStarters(today) }
        store.toggleDone("massage", today.minusDays(10))
        val views = bonusViews(store, doneDay = today, today = today)
        assertEquals(listOf("massage", "sauna"), views.map { it.id })
        assertEquals("Massage — last done 10 days ago · next in 7 weeks · +$BONUS_POINTS", views[0].tip)
        assertEquals("Sauna — last done 5 days ago · next any day · +$BONUS_POINTS", views[1].tip)
        assertFalse(views[0].done, "lit only for the day the tick goes to")
        assertTrue(bonusViews(store, doneDay = today.minusDays(10), today = today)[0].done)
        val needs = bonusNeeds(store, today)
        assertEquals(listOf<Long?>(51L, null), needs.map { it.daysAway }, "the massage is two months after the day it was done (51 days on); the sauna has no date")
    }
}
