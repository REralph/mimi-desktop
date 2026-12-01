package com.example.a2desktop

import com.example.a2desktop.data.CalendarEmojiStore
import com.example.a2desktop.logic.DEFAULT_LEAD_DAYS
import com.example.a2desktop.logic.LEAD_FLOOR_STRENGTH
import com.example.a2desktop.logic.MAX_LEAD_DAYS
import com.example.a2desktop.logic.canCountNext
import com.example.a2desktop.logic.defaultLeadDays
import com.example.a2desktop.logic.doneAgo
import com.example.a2desktop.logic.dueLabel
import com.example.a2desktop.logic.leadStrength
import com.example.a2desktop.logic.nextDueDate
import com.example.a2desktop.logic.upcomingShow
import com.example.a2desktop.logic.recurringItems
import com.example.a2desktop.logic.recurs
import com.example.a2desktop.model.UpcomingItem
import com.example.a2desktop.model.UpcomingKind
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Journal card's date logic: which things recur, when each is next due once it has been done, how many days ahead a recurring thing first shows, and how the Upcoming list draws each row. */
class JournalTest {
    private val today = LocalDate.of(2026, 11, 11)

    private fun item(title: String, repeat: String?, dueInDays: Long = 0, id: String = "task-$title") =
        UpcomingItem(id, title, today.plusDays(dueInDays), UpcomingKind.TASK, repeat)

    // ---- which things recur ----

    @Test fun aThingRecursWhenThePhonesLabelSaysItComesRoundAgain() {
        assertTrue(item("Haircut", "Every 6 weeks").recurs())
        assertTrue(item("Water plants", "Weekly").recurs(), "a label the PC cant parse still means it comes round again")
        assertFalse(item("Renew gym", "One-time").recurs())
        assertFalse(item("Dentist", null).recurs())
        assertFalse(item("Blank", "  ").recurs())
    }

    @Test fun theRecurringRowHasEachTitleOnceSoonestDueFirstAndLeavesOutWhatDoesNotRecur() {
        val list = listOf(
            item("Pay rent", "Every 1 month", 6),
            item("Renew gym", "One-time", 12),
            item("Water plants", "Weekly", 0),
            item("Change sheets", "Every 2 weeks", 1),
            item("Water plants", "Weekly", 7, id = "task-water-2"),
            item("Dentist", null, 2),
        )
        val row = recurringItems(list) { it.due }
        assertEquals(listOf("Water plants", "Change sheets", "Pay rent"), row.map { it.title })
        assertEquals("task-Water plants", row.first().id, "of two with one name, the one due soonest")
    }

    @Test fun theTitleIsMatchedWhateverTheCapitalsAndSpacing() {
        val row = recurringItems(listOf(item("Water plants", "Weekly", 3), item("  water PLANTS ", "Weekly", 1, id = "x"))) { it.due }
        assertEquals(1, row.size)
        assertEquals("x", row.single().id)
    }

    @Test fun nothingRecurringGivesAnEmptyRow() {
        assertTrue(recurringItems(listOf(item("Dentist", null)), { it.due }).isEmpty())
        assertTrue(recurringItems(emptyList(), { it.due }).isEmpty())
    }

    // ---- when it is next due ----

    @Test fun beforeItIsDoneItIsDueWhereItIsListed() {
        assertEquals(today.plusDays(5), nextDueDate(item("Haircut", "Every 6 weeks"), null, today.plusDays(5)))
    }

    @Test fun onceDoneItIsDueOneRepeatAfterTheDayItWasDoneNotAfterTheDayItWasDue() {
        val haircut = item("Haircut", "Every 6 weeks", dueInDays = 0)
        assertEquals(LocalDate.of(2026, 12, 20), nextDueDate(haircut, LocalDate.of(2026, 11, 8), today), "done on the 8th: six weeks after the 8th")
        assertEquals(LocalDate.of(2026, 12, 27), nextDueDate(haircut, LocalDate.of(2026, 11, 15), today), "done late, on the 15th: six weeks after the 15th")
        assertEquals(LocalDate.of(2026, 11, 14), nextDueDate(item("Water", "Every 3 days"), LocalDate.of(2026, 11, 11), today))
        assertEquals(LocalDate.of(2026, 12, 11), nextDueDate(item("Rent", "Every 1 month"), LocalDate.of(2026, 11, 11), today))
        assertEquals(LocalDate.of(2027, 11, 3), nextDueDate(item("MOT", "Every 1 year"), LocalDate.of(2026, 11, 3), today))
    }

    @Test fun aRepeatThePcCantCountKeepsItsListedDayEvenOnceDone() {
        assertEquals(today.plusDays(2), nextDueDate(item("Water plants", "Weekly"), LocalDate.of(2026, 11, 10), today.plusDays(2)))
        assertEquals(today, nextDueDate(item("Renew gym", "One-time"), LocalDate.of(2026, 11, 10), today))
        assertEquals(today, nextDueDate(item("Dentist", null), LocalDate.of(2026, 11, 10), today))
    }

    @Test fun aWeeklyTaskPinnedToAWeekdayIsNextDueOnTheFirstSuchWeekdayAfterItWasDone() {
        val tuesday = item("Bins out", "Tuesday")
        assertEquals(LocalDate.of(2026, 11, 17), nextDueDate(tuesday, LocalDate.of(2026, 11, 12), today), "done on Thursday the 12th: next Tuesday is the 17th")
        assertEquals(LocalDate.of(2026, 11, 24), nextDueDate(tuesday, LocalDate.of(2026, 11, 17), today), "done on the Tuesday itself: the next one, a week on")
        assertEquals(today, nextDueDate(tuesday, null, today), "not done: where it is listed")
        assertTrue(canCountNext(tuesday) && canCountNext(item("Haircut", "Every 6 weeks")))
        assertFalse(canCountNext(item("Water plants", "Weekly")) || canCountNext(item("Dentist", null)))
    }

    // ---- how many days ahead a recurring thing first shows ----

    @Test fun theBedSheetsShowTwoDaysAheadTheWaterChangeThreeAndTheHaircutFour() {
        assertEquals(2, defaultLeadDays("Change bed sheets"))
        assertEquals(2, defaultLeadDays("Change bed cover"))
        assertEquals(3, defaultLeadDays("10% Water Change"))
        assertEquals(4, defaultLeadDays("Haircut"))
        assertEquals(4, defaultLeadDays("  HAIRCUT at the barber"))
        assertEquals(DEFAULT_LEAD_DAYS, defaultLeadDays("Pay rent"))
        assertEquals(DEFAULT_LEAD_DAYS, defaultLeadDays("Clean the bedroom"), "'bed' is a whole word, not the start of bedroom")
    }

    @Test fun theUsersOwnLeadDaysAreKeptAndTheDefaultNeedsNoEntry() {
        val store = CalendarEmojiStore(null)
        assertEquals(4, store.leadFor("Haircut"))
        store.setLead("Haircut", 6)
        assertEquals(6, store.leadFor("haircut "), "whatever the capitals and spacing")
        store.setLead("Haircut", 4)
        assertEquals(4, store.leadFor("Haircut"))
        assertTrue(store.leads.isEmpty(), "back to what the default already is: nothing is kept")
        store.setLead("Pay rent", 99)
        assertEquals(MAX_LEAD_DAYS, store.leadFor("Pay rent"), "never more than $MAX_LEAD_DAYS")
        store.setLead("Pay rent", -5)
        assertEquals(0, store.leadFor("Pay rent"), "and never less than none")
    }

    @Test fun theLeadDaysAreSavedForNextTime() {
        val f = java.nio.file.Files.createTempDirectory("a2-leads").resolve("calendar-emojis.json").toFile()
        CalendarEmojiStore(f).setLead("Pay rent", 7)
        assertEquals(7, CalendarEmojiStore(f).leadFor("Pay rent"))
        assertEquals(2, CalendarEmojiStore(f).leadFor("Change bed sheets"), "the rest keep their defaults")
    }

    // ---- how strongly a recurring row is drawn ----

    @Test fun aRecurringRowIsOutOfTheListUntilItsLeadThenDimAndBrighterEachDayThenFullOnTheDay() {
        val lead = 3
        assertEquals(0f, leadStrength(4, lead), "four days off with a lead of three: not shown")
        assertEquals(LEAD_FLOOR_STRENGTH, leadStrength(3, lead), 0.001f, "the first day it shows: dim")
        val steps = listOf(3L, 2L, 1L, 0L).map { leadStrength(it, lead) }
        steps.zipWithNext().forEach { (before, after) -> assertTrue(after > before, "brighter each day: $steps") }
        assertEquals(1f, leadStrength(0, lead), "full on the day it is due")
        assertEquals(1f, leadStrength(-6, lead), "and after it")
        assertTrue(LEAD_FLOOR_STRENGTH in 0.2f..0.5f, "dim but not gone")
        assertEquals(0f, leadStrength(1, 0), "a lead of none: nothing until the day itself")
        assertEquals(1f, leadStrength(0, 0))
    }

    // ---- what the Upcoming list does with a row ----

    private fun show(item: UpcomingItem, doneOn: LocalDate? = null, shownDue: LocalDate = item.due, reference: LocalDate = today, lead: Int = 3) =
        upcomingShow(item, doneOn, shownDue, reference, lead)

    @Test fun somethingThatDoesNotRecurIsAlwaysListedAtFullStrengthhowFarOffItIs() {
        val soon = show(item("Dentist", null, dueInDays = 2))!!
        val far = show(item("Passport", "One-time", dueInDays = 120))!!
        assertEquals(1f, soon.strength)
        assertEquals(1f, far.strength, "a one-off four months off is still at full brightness")
        assertEquals("in 120 days", far.label)
    }

    @Test fun somethingThatDoesNotRecurLeavesTheListOnceItIsTickedOff() {
        assertNull(show(item("Dentist", null, dueInDays = 2), doneOn = today))
        assertNull(show(item("Passport", "One-time", dueInDays = 120), doneOn = today))
    }

    @Test fun aRecurringThingFarFromDueIsNotListedAtAll() {
        assertNull(show(item("Haircut", "Every 6 weeks", dueInDays = 20), lead = 4))
        assertNull(show(item("Haircut", "Every 6 weeks", dueInDays = 5), lead = 4), "one day outside its lead")
    }

    @Test fun aRecurringThingAppearsDimOnItsFirstDayAndBrightensAsItComes() {
        val first = show(item("Haircut", "Every 6 weeks", dueInDays = 4), lead = 4)!!
        val next = show(item("Haircut", "Every 6 weeks", dueInDays = 2), lead = 4)!!
        val day = show(item("Haircut", "Every 6 weeks", dueInDays = 0), lead = 4)!!
        assertEquals(LEAD_FLOOR_STRENGTH, first.strength, 0.001f)
        assertTrue(next.strength > first.strength && day.strength > next.strength)
        assertEquals(1f, day.strength)
        assertEquals("in 4 days", first.label)
        assertEquals("Today", day.label)
        assertEquals("Tomorrow", show(item("Haircut", "Every 6 weeks", dueInDays = 1), lead = 4)!!.label)
        assertFalse(first.overdue || day.overdue)
    }

    @Test fun aRecurringThingPastItsDayIsFullStrengthAndSaysHowManyDaysOverdue() {
        val late = show(item("10% Water Change", "Every 1 week", dueInDays = -3))!!
        assertEquals(1f, late.strength)
        assertEquals("3 days overdue", late.label)
        assertTrue(late.overdue)
        assertEquals("1 day overdue", show(item("10% Water Change", "Every 1 week", dueInDays = -1))!!.label)
        assertEquals("44 days overdue", show(item("10% Water Change", "Every 1 week", dueInDays = -44))!!.label)
    }

    @Test fun tickingARecurringThingSendsItToItsNextDateAndItLeavesTheListUntilThatIsClose() {
        val water = item("10% Water Change", "Every 1 week", dueInDays = -3)
        assertNull(show(water, doneOn = today), "done today: next due a week on, outside its lead of three")
        val dim = show(water, doneOn = today.minusDays(4))
        assertEquals(today.plusDays(3), dim!!.due, "done four days ago: due again in three days")
        assertEquals(LEAD_FLOOR_STRENGTH, dim.strength, 0.001f, "which is the first day it shows, dimly")
        assertEquals("in 3 days", dim.label)
        val overdueAgain = show(water, doneOn = today.minusDays(10))!!
        assertTrue(overdueAgain.overdue, "done ten days ago on a weekly one: overdue again")
        assertEquals("3 days overdue", overdueAgain.label)
    }

    @Test fun aRecurringThingTickedOffWhoseNextDateCannotBeCountedLeavesTheList() {
        assertNull(show(item("Water plants", "Weekly", dueInDays = 0), doneOn = today), "nothing says when it is next due, so it is taken off")
        assertTrue(show(item("Water plants", "Weekly", dueInDays = 0)) != null, "but not done, it is listed on its day")
    }

    @Test fun theLeadDecidesWhenItAppearsAndTheReferenceDayMovesTheWindow() {
        val rent = item("Pay rent", "Every 1 month", dueInDays = 10)
        assertNull(show(rent, lead = 3))
        assertTrue(show(rent, lead = 10) != null, "a longer lead shows it sooner")
        assertTrue(show(rent, reference = today.plusDays(8), lead = 3) != null, "looking at a day nearer to it brings it into view")
        assertEquals("in 2 days", show(rent, reference = today.plusDays(8), lead = 3)!!.label)
    }

    // ---- how far off, in words ----

    @Test fun howFarOffADueDateIsIsSaidInWordsWithNoDates() {
        assertEquals("Today", dueLabel(today, today))
        assertEquals("Tomorrow", dueLabel(today.plusDays(1), today))
        assertEquals("in 9 days", dueLabel(today.plusDays(9), today))
        assertEquals("1 day overdue", dueLabel(today.minusDays(1), today))
        assertEquals("4 days overdue", dueLabel(today.minusDays(4), today))
        assertTrue(listOf(-40L, -1L, 0L, 1L, 30L).all { dueLabel(today.plusDays(it), today).none { c -> c == '/' } && !dueLabel(today.plusDays(it), today).contains("Oct") })
    }

    @Test fun whenSomethingWasLastDoneIsSaidInWords() {
        assertEquals("today", doneAgo(today, today))
        assertEquals("yesterday", doneAgo(today.minusDays(1), today))
        assertEquals("5 days ago", doneAgo(today.minusDays(5), today))
    }

    // ---- when it was last done ----

    @Test fun theStoreRemembersTheLatestDayAThingWasDone() {
        val store = CalendarEmojiStore(null)
        assertNull(store.lastDone("Haircut"))
        store.complete("Haircut", today.minusDays(40), LocalDate.of(2026, 10, 2))
        store.complete("haircut", today.minusDays(5), LocalDate.of(2026, 11, 6))
        store.complete("Haircut", today.plusDays(30), LocalDate.of(2026, 9, 1))
        assertEquals(LocalDate.of(2026, 11, 6), store.lastDone("  HAIRCUT "), "the latest, whatever the capitals and however the title was typed")
        assertNull(store.lastDone("Water plants"))
    }
}
