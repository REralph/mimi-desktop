package com.example.a2desktop.logic

import java.time.LocalDate
import java.time.temporal.ChronoUnit

// How the recurring things (changing the bed sheets, the water change, a haircut ...) show up in the Vitality card's points: a thing ticked on or before the day it was due is "on time",
// one ticked after it "late", and one that went overdue with nothing ticked is "missed" on the first day it was overdue. Plain functions, unit-tested.

/** One tick made on a recurring thing: its [title], the day it was due when ticked ([judgedDue], null when that wasn't known) and the day it was done. */
data class ChoreTick(val title: String, val judgedDue: LocalDate?, val doneOn: LocalDate)

/** How a tick went: on time when it was made on or before the day it was due (or that is not known), else late by that many days. */
fun choreOutcomeOf(tick: ChoreTick): ChoreOutcome {
    val late = tick.judgedDue?.let { ChronoUnit.DAYS.between(it, tick.doneOn).toInt() } ?: 0
    return if (late <= 0) ChoreOutcome(tick.title, ChoreState.ON_TIME) else ChoreOutcome(tick.title, ChoreState.LATE, late)
}

/**
 * The recurring things settled on each day from [from] to [today]: every tick of a thing whose title is in [recurring] (their [titleKey]s) on the day it was made, and every thing in
 * [overdue] (its title and the day it was due, still not ticked) on the day after its due day. Ticks of one-off things, and of anything outside the days asked for, are left out.
 */
fun choreOutcomes(
    ticks: List<ChoreTick>,
    overdue: List<Pair<String, LocalDate>>,
    recurring: Set<String>,
    from: LocalDate,
    today: LocalDate,
): Map<LocalDate, List<ChoreOutcome>> {
    val byDay = mutableMapOf<LocalDate, MutableList<ChoreOutcome>>()
    fun inRange(day: LocalDate) = !day.isBefore(from) && !day.isAfter(today)
    ticks.filter { titleKey(it.title) in recurring && inRange(it.doneOn) }.forEach { byDay.getOrPut(it.doneOn) { mutableListOf() }.add(choreOutcomeOf(it)) }
    overdue.filter { (title, _) -> titleKey(title) in recurring }.forEach { (title, due) ->
        val day = due.plusDays(1)
        if (inRange(day)) byDay.getOrPut(day) { mutableListOf() }.add(ChoreOutcome(title, ChoreState.MISSED))
    }
    return byDay
}
