package com.example.a2desktop

import com.example.a2desktop.data.CalendarEmojiStore
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.logic.ChoreOutcome
import com.example.a2desktop.logic.ChoreState
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.SKIN_KEY
import com.example.a2desktop.logic.SeasonalUv
import com.example.a2desktop.logic.SkinCareLog
import com.example.a2desktop.logic.VITALITY_DAYS
import com.example.a2desktop.logic.WorkSchedule
import com.example.a2desktop.logic.planRoutine
import com.example.a2desktop.model.UpcomingItem
import com.example.a2desktop.model.UpcomingKind
import com.example.a2desktop.ui.choresRecord
import com.example.a2desktop.ui.skinStateOn
import com.example.a2desktop.ui.vitalityRecord
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Where the Vitality card's points come from in the real data: the evening's skin care from the routine and its ticks, the recurring things from the Upcoming list and the tick history. */
class VitalityRecordTest {
    private val today = LocalDate.of(2026, 11, 25)

    // ---- the evening's skin care ----

    @Test fun theSkinCareEveningIsDoneNotDoneStillToDoOrNotOnAtAll() {
        val start = today.minusDays(14)
        val confirm = today.minusDays(9)
        val empty = planRoutine(today, start, 0, SkinCareLog(), WorkSchedule.EMPTY, SeasonalUv, confirm).associateBy { it.date }
        val first = empty.values.first { !it.restTonight && !it.date.isBefore(confirm) && it.date.isBefore(today) }.date
        val log = SkinCareLog(eveningsDone = setOf(first))
        val plan = planRoutine(today, start, 0, log, WorkSchedule.EMPTY, SeasonalUv, confirm).associateBy { it.date }
        fun state(date: LocalDate) = skinStateOn(date, today, confirm, plan, log.eveningsDone)

        assertEquals(DoseState.TAKEN, state(first), "an evening with products that was ticked")
        val notDone = plan.values.first { !it.restTonight && it.date != first && !it.date.isBefore(confirm) && it.date.isBefore(today) }.date
        assertEquals(DoseState.NOT_TAKEN, state(notDone), "an evening with products from the day confirming began that was never ticked")
        val rest = plan.values.firstOrNull { it.restTonight && !it.date.isBefore(confirm) && it.date.isBefore(today) }
        if (rest != null) assertNull(state(rest.date), "a rest night has nothing to confirm")
        assertNull(state(confirm.minusDays(1)), "before confirming began there is no record")
        assertNull(state(today.plusDays(1)), "and a night still to come isn't on it")
        val tonight = plan.getValue(today)
        assertEquals(if (tonight.restTonight) null else DoseState.PLANNED, state(today), "tonight is still to do (or a rest night)")
        assertNull(skinStateOn(first, today, null, plan, log.eveningsDone), "with confirming never begun, nothing is on the record")
    }

    // ---- the recurring things ----

    private fun storeWith(vararg items: UpcomingItem) = DesktopStore(today).also { s -> items.forEach { s.upcoming.add(it) } }

    @Test fun aRecurringThingTickedLateAndAnotherOverdueBothShowOnTheirDays() {
        val haircutDue = today.minusDays(30)
        val store = storeWith(
            UpcomingItem("event-38", "Haircut", haircutDue, UpcomingKind.EVENT, "Every 6 weeks"),
            UpcomingItem("task-3", "10% Water Change", today.minusDays(10), UpcomingKind.TASK, "Every 1 week"),
            UpcomingItem("task-4", "Dentist", today.minusDays(4), UpcomingKind.TASK, "One-time"),
        )
        val emojis = CalendarEmojiStore(null)
        emojis.complete("Haircut", haircutDue, today.minusDays(28), judgedDue = haircutDue) // two days after its day
        emojis.complete("Dentist", today.minusDays(4), today.minusDays(3), judgedDue = today.minusDays(4)) // a one-off: not counted
        val byDay = choresRecord(store, emojis)
        assertEquals(listOf(ChoreOutcome("Haircut", ChoreState.LATE, 2)), byDay[today.minusDays(28)], "ticked 28 days ago, two days late")
        assertEquals(listOf(ChoreOutcome("10% Water Change", ChoreState.MISSED)), byDay[today.minusDays(9)], "went overdue 10 days ago, charged on the day after")
        assertTrue(byDay.values.flatten().none { it.name == "Dentist" }, "a one-off isn't a recurring thing")
        assertEquals(2, byDay.values.flatten().size)
    }

    @Test fun aRecurringThingTickedOnTimeIsOnTimeAndOneNotYetDueIsNotCharged() {
        val due = today.plusDays(3)
        val store = storeWith(UpcomingItem("event-1", "Change bed sheets", due, UpcomingKind.TASK, "Every 2 weeks"))
        val emojis = CalendarEmojiStore(null)
        assertTrue(choresRecord(store, emojis).isEmpty(), "not due yet: nothing to judge")
        emojis.complete("Change bed sheets", due, today, judgedDue = due)
        assertEquals(listOf(ChoreOutcome("Change bed sheets", ChoreState.ON_TIME)), choresRecord(store, emojis)[today])
    }

    // ---- the whole record ----

    @Test fun theRecordCarriesTheSkinCareAndTheRecurringThingsIntoEachDayAndAppliesTheAllowance() {
        val store = DesktopStore(today)
        val vitamins = VitaminStore(null)
        val days = vitalityRecord(
            store, vitamins, CustomSupplementStore(null), emptySet(), vitamins.zincPlan(today), emptySet(),
            skinOn = { date -> if (date.isBefore(today.minusDays(5))) null else if (date.dayOfMonth % 2 == 0) DoseState.TAKEN else DoseState.NOT_TAKEN },
            chores = mapOf(today.minusDays(2) to listOf(ChoreOutcome("Haircut", ChoreState.ON_TIME))),
        )
        assertEquals(VITALITY_DAYS, days.size)
        assertTrue(days.dropLast(6).none { it.skin != null }, "no skin care on the days before it was on")
        val recent = days.takeLast(6)
        assertTrue(recent.all { it.skin != null }, "and a record on each day after")
        assertEquals(listOf(ChoreOutcome("Haircut", ChoreState.ON_TIME)), days.first { it.date == today.minusDays(2) }.chores)
        val misses = recent.filter { it.skin == DoseState.NOT_TAKEN }
        assertTrue(misses.isNotEmpty())
        assertEquals(mapOf(SKIN_KEY to 1), misses.first().excused, "the first skin care miss is forgiven")
        if (misses.size >= 2) assertEquals(mapOf(SKIN_KEY to 2), misses[1].excused, "and the second")
        if (misses.size >= 3) assertTrue(misses[2].excused.isEmpty(), "the third is not")
    }

    @Test fun eachDayCarriesWhatTheCardGaveItsDosesAsPoints() {
        val store = DesktopStore(today)
        val vitamins = VitaminStore(null).also { it.ensureStarted(today.minusDays(5)) }
        val days = vitalityRecord(
            store, vitamins, CustomSupplementStore(null), emptySet(), vitamins.zincPlan(today), emptySet(),
            skinOn = { null }, chores = emptyMap(), pointsOf = { name -> name.length },
        )
        val withDoses = days.filter { it.due > 0 }
        assertTrue(withDoses.isNotEmpty(), "the days from when ticking began have doses")
        withDoses.forEach { day ->
            val names = (day.taken + day.missed + day.pending).toSet()
            assertEquals(names, day.dosePoints.keys, "every dose of ${day.date} has its points")
            day.dosePoints.forEach { (name, points) -> assertEquals(name.length, points, "$name on ${day.date}") }
        }
    }
}
