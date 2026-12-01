package com.example.a2desktop

import com.example.a2desktop.data.CalendarEmojiStore
import com.example.a2desktop.logic.ALWAYS_LEAD_DAYS
import com.example.a2desktop.logic.ALWAYS_RESTING_STRENGTH
import com.example.a2desktop.logic.EVENT_FULL_DAYS
import com.example.a2desktop.logic.EVENT_SHOW_DAYS
import com.example.a2desktop.logic.LEAD_FLOOR_STRENGTH
import com.example.a2desktop.logic.eventStrength
import com.example.a2desktop.logic.leadStrength
import com.example.a2desktop.logic.liveDayOffTarget
import com.example.a2desktop.logic.upcomingShow
import com.example.a2desktop.model.UpcomingItem
import com.example.a2desktop.model.UpcomingKind
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The To do list's rules (2026-12-01): events dim from about two and a half weeks ahead and full from a week before, a recurring thing can be set to "always", and a day-off date that has gone has no ring. */
class TodoRulesTest {
    private val today = LocalDate.of(2026, 12, 1)
    private fun event(title: String, inDays: Long) = UpcomingItem("e-$title", title, today.plusDays(inDays), UpcomingKind.EVENT)
    private fun chore(title: String, inDays: Long) = UpcomingItem("c-$title", title, today.plusDays(inDays), UpcomingKind.TASK, repeat = "Every 6 weeks")

    @Test fun anEventIsOutOfTheListUntilSeventeenDaysAheadThenDimThenFullFromAWeekBefore() {
        assertEquals(17, EVENT_SHOW_DAYS)
        assertEquals(7, EVENT_FULL_DAYS)
        assertEquals(0f, eventStrength(18))
        assertEquals(LEAD_FLOOR_STRENGTH, eventStrength(17), 0.001f)
        assertEquals(1f, eventStrength(7))
        assertEquals(1f, eventStrength(-3), "once it is here it stays")
        assertTrue(eventStrength(15) < eventStrength(12) && eventStrength(12) < eventStrength(8), "brighter each day")
    }

    @Test fun theListHonoursItForEventsButNotForOneOffTasks() {
        assertNull(upcomingShow(event("Friends", 30), null, today.plusDays(30), today, 3), "an event a month off is not listed yet")
        val dim = assertNotNull(upcomingShow(event("Friends", 14), null, today.plusDays(14), today, 3))
        assertTrue(dim.strength < 1f, "two weeks off: dim (${dim.strength})")
        val full = assertNotNull(upcomingShow(event("Friends", 5), null, today.plusDays(5), today, 3))
        assertEquals(1f, full.strength)
        val task = UpcomingItem("t", "Pay rent", today.plusDays(60), UpcomingKind.TASK)
        assertEquals(1f, assertNotNull(upcomingShow(task, null, task.due, today, 3), "a one-off task is always listed").strength)
    }

    @Test fun aRecurringThingSetToAlwaysStaysInTheListDimlyAndBrightensInTheLastWeek() {
        assertEquals(ALWAYS_RESTING_STRENGTH, leadStrength(40, ALWAYS_LEAD_DAYS))
        assertEquals(ALWAYS_RESTING_STRENGTH, leadStrength(8, ALWAYS_LEAD_DAYS))
        assertTrue(leadStrength(3, ALWAYS_LEAD_DAYS) in ALWAYS_RESTING_STRENGTH..1f && leadStrength(3, ALWAYS_LEAD_DAYS) > ALWAYS_RESTING_STRENGTH)
        assertEquals(1f, leadStrength(0, ALWAYS_LEAD_DAYS))
        val water = chore("10% Water Change", 30)
        assertNull(upcomingShow(water, null, water.due, today, 3), "with the usual 3 days it is resting")
        assertEquals(ALWAYS_RESTING_STRENGTH, assertNotNull(upcomingShow(water, null, water.due, today, ALWAYS_LEAD_DAYS)).strength, "set to always it is there, dimly")
    }

    @Test fun theStoreKeepsAlwaysAndBringsTheUsualBack() {
        val store = CalendarEmojiStore(null)
        assertEquals(3, store.leadFor("10% Water Change"))
        store.setLead("10% Water Change", 9999)
        assertEquals(ALWAYS_LEAD_DAYS, store.leadFor("10% Water Change"))
        store.setLead("10% Water Change", 3)
        assertEquals(3, store.leadFor("10% Water Change"), "back to the usual")
        store.setLead("Bins", 12)
        assertEquals(12, store.leadFor("bins"))
        store.setLead("Bins", 400)
        assertEquals(ALWAYS_LEAD_DAYS, store.leadFor("Bins"), "anything past a month is 'always'")
    }

    @Test fun aDayOffDateThatHasGoneHasNoRingOrAlienButTodayAndLaterDo() {
        assertNull(liveDayOffTarget(today.minusDays(1), today), "yesterday: gone")
        assertEquals(today, liveDayOffTarget(today, today))
        assertEquals(today.plusDays(4), liveDayOffTarget(today.plusDays(4), today))
        assertNull(liveDayOffTarget(null, today))
    }
}
